package com.bluetooth.carremote.gamepad

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import com.bluetooth.carremote.data.AxisRole
import com.bluetooth.carremote.data.ButtonRole
import com.bluetooth.carremote.data.ComponentCommand
import com.bluetooth.carremote.data.ControlComponent
import com.bluetooth.carremote.data.ControlKind
import com.bluetooth.carremote.data.GamepadAxis
import com.bluetooth.carremote.data.GamepadButton
import com.bluetooth.carremote.data.RemoteProfile
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 蓝牙手柄输入层（进程级单例）。
 *
 * 职责边界：
 * - 设备检测：枚举 [InputDevice]，维护连接状态，监听即插即用；
 * - 输入采集：由 [MainActivity] 重写的 dispatchKeyEvent / dispatchGenericMotionEvent 转发进来；
 * - 映射执行：[attach] 时按当前遥控配置构建「输入 → 组件」索引，手柄输入经归一化后
 *   生成与触摸一致的指令文本，经回调发送（最终走 BluetoothManager.send → Transport.write）；
 * - 学习模式：捕获下一次按键/摇杆动作，用于组件绑定配置。
 *
 * 关键点：
 * - 手柄按键/轴事件均来自主线程（Activity 分发），学习超时也调度在主线程，因此内部可变状态
 *   无需额外加锁；
 * - 手柄与蓝牙模块是两条独立链路，本层不感知蓝牙连接，只产出指令文本。
 */
object GamepadManager {

    private const val TAG = "GamepadManager"
    /** 扳机轴判定为「按下」的阈值（0~1 量程） */
    private const val TRIGGER_PRESS_THRESHOLD = 0.5f

    // ---------------- 设备检测 ----------------
    private var inputManager: InputManager? = null

    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected

    private val _deviceName = MutableStateFlow("")
    val deviceName: StateFlow<String> = _deviceName

    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(deviceId: Int) = refresh()
        override fun onInputDeviceRemoved(deviceId: Int) = refresh()
        override fun onInputDeviceChanged(deviceId: Int) = refresh()
    }

    fun init(context: Context) {
        val im = context.applicationContext.getSystemService(Context.INPUT_SERVICE) as? InputManager ?: return
        if (inputManager == null) {
            inputManager = im
            im.registerInputDeviceListener(deviceListener, null)
        }
        refresh()
        Log.d(TAG, "初始化完成，手柄${if (_connected.value) "已连接：${_deviceName.value}" else "未连接"}")
    }

    private fun refresh() {
        val im = inputManager ?: return
        val devices = im.inputDeviceIds.map { im.getInputDevice(it) }.filterNotNull()
        val dev = devices.firstOrNull { isGamepadDevice(it) }
        devices.forEach {
            Log.d(TAG, "输入设备：${it.name} sources=0x${it.sources.toString(16)} virtual=${it.isVirtual} 判为手柄=${isGamepadDevice(it)}")
        }
        val wasConnected = _connected.value
        _connected.value = dev != null
        _deviceName.value = dev?.name.orEmpty()
        if (wasConnected != (dev != null)) {
            Log.d(TAG, if (dev != null) "手柄已连接：${dev.name}" else "手柄已断开")
        }
    }

    /**
     * 严格判定手柄设备：`SOURCE_GAMEPAD` / `SOURCE_JOYSTICK` 必须**完整匹配**。
     *
     * 注意：`SOURCE_GAMEPAD = 0x4001` 含有 `SOURCE_CLASS_BUTTON (0x1)` 位，若用
     * `sources and (GAMEPAD or JOYSTICK) != 0` 判断，会把耳机按键（Button Jack）等
     * CLASS_BUTTON 设备误判为手柄，导致「显示已连接但按键无响应」。因此必须用 `==`。
     */
    private fun isGamepadDevice(device: InputDevice): Boolean {
        if (device.isVirtual) return false
        val sources = device.sources
        val isGamepad = (sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD
        val isJoystick = (sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
        return isGamepad || isJoystick
    }

    // ---------------- 运行时绑定与状态 ----------------
    private var attached = false
    private var onSend: ((String) -> Unit)? = null
    private var onRunMacro: ((String) -> Unit)? = null
    private var componentById: Map<String, ControlComponent> = emptyMap()

    private val buttonIndex = mutableMapOf<Int, MutableList<ButtonRef>>()
    private val axisIndex = mutableMapOf<Int, MutableList<AxisRef>>()

    private val joystickStates = mutableMapOf<String, JoystickState>()
    /** 每个回中摇杆的合成输出值（-100~100），仅用于 UI 反馈 */
    private val springStates = mutableMapOf<String, Int>()
    /** 每个回中摇杆的摇杆单轴值（-100~100），与扳机合成值独立存储后再合并输出 */
    private val stickValues = mutableMapOf<String, Int>()
    private val triggerPairStates = mutableMapOf<String, TriggerPairState>()
    private val toggleStates = mutableMapOf<String, Boolean>()
    /** 连续量发送闸门：节流 + 回中/松开后的中立值抑制 */
    private val sendGate = ContinuousSendGate()
    private val pressed = mutableSetOf<String>()
    /** 单次 MotionEvent 中状态发生变化、待统一输出的回中摇杆 */
    private val pendingSprings = mutableSetOf<String>()
    /** 十字键 HAT 轴的上次状态：把 HAT 轴变化转换为虚拟 DPAD 按下/松开 */
    private var hatX = 0
    private var hatY = 0
    /** 按钮类组件长按重复发送（扳机轴按下 = 长按） */
    private val buttonRepeatHandler = Handler(Looper.getMainLooper())
    private val buttonRepeatJobs = mutableMapOf<String, Runnable>()

    private class ButtonRef(val componentId: String, val role: ButtonRole)
    private class AxisRef(val componentId: String, val role: AxisRole, val axis: GamepadAxis)
    private class JoystickState(var x: Int = 0, var y: Int = 0)
    /**
     * 回中摇杆的正/反向合成状态。按键与扳机轴共用，取两者较大值，互不覆盖：
     * - keyPos/keyNeg：非线性按键是否按下（按下=满量程）
     * - axisPos/axisNeg：扳机轴量程 0~1
     */
    private class TriggerPairState(
        var keyPos: Boolean = false,
        var keyNeg: Boolean = false,
        var axisPos: Float = 0f,
        var axisNeg: Float = 0f,
    )

    /** 供 UI 消费的高亮状态：被按下的组件 id 集合 + 各摇杆瞬时值 */
    data class ActiveInputState(
        val pressedComponents: Set<String> = emptySet(),
        val joystickValues: Map<String, Pair<Int, Int>> = emptyMap(),
        /** 回中摇杆/扳机合成轴的瞬时值（-100~100），供 RuntimeSpring 显示把手位置 */
        val springValues: Map<String, Int> = emptyMap(),
        /** 开关组件的当前状态，触摸与手柄共用同一份状态 */
        val toggleStates: Map<String, Boolean> = emptyMap(),
    )

    private val _activeInput = MutableStateFlow(ActiveInputState())
    val activeInput: StateFlow<ActiveInputState> = _activeInput

    fun attach(profile: RemoteProfile, onSend: (String) -> Unit, onRunMacro: (String) -> Unit) {
        detach()
        attached = true
        this.onSend = onSend
        this.onRunMacro = onRunMacro
        componentById = profile.components.associateBy { it.id }

        profile.components.forEach { c ->
            c.gamepadButtons.forEach { b ->
                buttonIndex.getOrPut(b.button.keyCode) { mutableListOf() }
                    .add(ButtonRef(c.id, b.role))
            }
            c.gamepadAxes.forEach { a ->
                val ref = AxisRef(c.id, a.role, a.axis)
                a.axis.axisCodes.forEach { code ->
                    axisIndex.getOrPut(code) { mutableListOf() }.add(ref)
                }
            }
            when (c.kind) {
                ControlKind.JOYSTICK -> joystickStates[c.id] = JoystickState()
                ControlKind.SPRING_H, ControlKind.SPRING_V -> {
                    triggerPairStates[c.id] = TriggerPairState()
                    springStates[c.id] = 0
                    stickValues[c.id] = 0
                }
                else -> {}
            }
        }
        Log.d(TAG, "attach 完成：${profile.components.size} 组件，${buttonIndex.size} 个按键绑定，${axisIndex.size} 个轴绑定 codes=${axisIndex.keys.joinToString()}")
    }

    /** 触摸开关与手柄开关共用状态：更新后发布给 UI，发送指令仍由调用方负责 */
    fun setToggleState(componentId: String, on: Boolean) {
        toggleStates[componentId] = on
        publish()
    }

    fun detach() {
        attached = false
        onSend = null
        onRunMacro = null
        componentById = emptyMap()
        buttonIndex.clear()
        axisIndex.clear()
        joystickStates.clear()
        springStates.clear()
        stickValues.clear()
        triggerPairStates.clear()
        toggleStates.clear()
        sendGate.clear()
        pendingSprings.clear()
        pressed.clear()
        buttonRepeatJobs.values.forEach { buttonRepeatHandler.removeCallbacks(it) }
        buttonRepeatJobs.clear()
        hatX = 0
        hatY = 0
        _activeInput.value = ActiveInputState()
    }

    // ---------------- 输入分发 ----------------
    /** @return true 表示该事件已被消费，调用方应停止继续分发 */
    fun handleKeyEvent(event: KeyEvent): Boolean {
        val gamepadBack = event.keyCode == KeyEvent.KEYCODE_BACK && isFromGamepad(event)

        if (learnTarget != null) {
            // 学习模式下也不让手柄 B 键（部分 ROM 上报为 BACK）关闭配置对话框
            if (gamepadBack) {
                Log.d(TAG, "学习模式下拦截手柄返回键（B 键）")
                return true
            }
            return handleLearnKey(event)
        }
        if (!attached) return false

        if (event.keyCode == KeyEvent.KEYCODE_BACK) {
            Log.d(TAG, "控制页收到 BACK：source=0x${event.source.toString(16)} device=${event.device?.name} gamepad=$gamepadBack")
        }

        // 控制页内：所有手柄按键（含未绑定）一律消费。否则未绑定的 B 键会继续传递，
        // 被系统当作返回键处理，触发 BackHandler 退出控制页。
        if (GamepadButton.fromKeyCode(event.keyCode) != null) {
            // 忽略系统按键重复（长按产生的 repeatCount>0 的 ACTION_DOWN）：
            // 按住重复发送由映射层按组件 rateMs 节流控制，否则会被系统重复事件反复触发
            // （开关类组件会被连续按下反复切换）。
            if (event.action == KeyEvent.ACTION_DOWN && event.repeatCount > 0) return true
            buttonIndex[event.keyCode]?.let { refs ->
                when (event.action) {
                    KeyEvent.ACTION_DOWN -> refs.forEach { fireButtonDown(it) }
                    KeyEvent.ACTION_UP -> refs.forEach { fireButtonUp(it) }
                }
            }
            return true
        }

        // 部分手柄/ROM 把 B 键上报为 KEYCODE_BACK：只拦截来自手柄设备的返回键，
        // 真正的系统返回键（无手柄 device）仍放行，保证其他输入设备正常使用。
        if (gamepadBack) {
            Log.d(TAG, "已拦截手柄返回键（B 键），避免退出控制页")
            return true
        }
        return false
    }

    private fun isFromGamepad(event: KeyEvent): Boolean {
        // 优先用事件 source（手柄事件为 GAMEPAD/JOYSTICK）；部分转换后 device 可能丢失
        val sources = event.source
        if ((sources and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD) return true
        if ((sources and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK) return true
        val dev = event.device ?: return false
        return isGamepadDevice(dev)
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if (learnTarget != null) return handleLearnAxis(event)
        if (!attached) return false
        val device = event.device ?: return false

        // 十字键：Xbox 等手柄的 D-pad 走 HAT 轴，不发 DPAD KeyCode，这里转换为虚拟方向键触发
        val hatConsumed = handleHatAxis(event)

        if (axisIndex.isEmpty()) return hatConsumed
        var consumed = hatConsumed
        // 同一逻辑轴可能有多个候选物理轴（如 LT 候选 AXIS_LTRIGGER/AXIS_Z/AXIS_BRAKE），
        // 取绝对值最大者的值，避免未使用候选轴的 0 值覆盖真实扳机值。
        val bestByRef = mutableMapOf<AxisRef, Triple<Float, Float, Float>>()
        axisIndex.forEach { (code, refs) ->
            val mr = device.getMotionRange(code)
            val raw = event.getAxisValue(code)
            // 不再因 getMotionRange 为 null 而跳过绑定轴；按轴类型给默认量程兜底。
            val min = mr?.min ?: if (isAbsoluteAxis(code)) 0f else -1f
            val max = mr?.max ?: 1f
            if (raw != 0f) consumed = true
            refs.forEach { ref ->
                // AXIS_Z/RZ 在部分手柄是右摇杆（-1~1），在另一些是扳机（0~1），
                // 用 MotionRange 量程区分，避免摇杆被当扳机或扳机被当摇杆。
                val isStickRole = ref.role == AxisRole.X || ref.role == AxisRole.Y || ref.role == AxisRole.STICK
                val isTriggerBinding = ref.axis == GamepadAxis.L_TRIGGER || ref.axis == GamepadAxis.R_TRIGGER
                // 回中摇杆绑定扳机时 VALUE 角色也必须按扳机过滤：否则共用轴码 AXIS_Z/RZ
                // 上的右摇杆数据会被当成单个扳机值，导致未绑定右摇杆的回中摇杆被误触发。
                // TRIGGER 角色（非线性按键组件绑扳机轴）同理，且其 axis 必为 L/R_TRIGGER。
                val isTriggerRole = ref.role == AxisRole.POSITIVE || ref.role == AxisRole.NEGATIVE ||
                    ref.role == AxisRole.TRIGGER ||
                    (isTriggerBinding && ref.role == AxisRole.VALUE)
                if (isStickRole && min >= 0f) return@forEach
                if (isTriggerRole && min < 0f) return@forEach
                // 共享轴码缺少 MotionRange 时无法确认是扳机，禁止当成扳机使用（避免误触发）；
                // 专用扳机轴 LTRIGGER/RTRIGGER/GAS/BRAKE 仍可按 0~1 兜底量程工作。
                if (isTriggerRole && mr == null && (code == MotionEvent.AXIS_Z || code == MotionEvent.AXIS_RZ)) return@forEach
                val prev = bestByRef[ref]
                if (prev == null || abs(raw) > abs(prev.first)) {
                    bestByRef[ref] = Triple(raw, min, max)
                }
            }
        }
        bestByRef.forEach { (ref, best) -> updateAxis(ref, best.first, best.second, best.third) }
        // 回中摇杆可能同时绑定摇杆轴与扳机轴：所有轴状态更新完后统一合并输出一次，
        // 避免每个 ref 各自发送导致的节流吞值与相互覆盖。
        pendingSprings.forEach { id -> componentById[id]?.let { publishSpring(it) } }
        pendingSprings.clear()
        publish()
        return consumed
    }

    /** 十字键（HAT 轴）→ 虚拟方向键：触发已绑定的 DPAD_* 动作 */
    private fun handleHatAxis(event: MotionEvent): Boolean {
        val hx = event.getAxisValue(MotionEvent.AXIS_HAT_X).roundToInt().coerceIn(-1, 1)
        val hy = event.getAxisValue(MotionEvent.AXIS_HAT_Y).roundToInt().coerceIn(-1, 1)
        var changed = false
        if (hx != hatX) {
            setDpad(KeyEvent.KEYCODE_DPAD_LEFT, hatX < 0, false)
            setDpad(KeyEvent.KEYCODE_DPAD_RIGHT, hatX > 0, false)
            setDpad(KeyEvent.KEYCODE_DPAD_LEFT, hx < 0, true)
            setDpad(KeyEvent.KEYCODE_DPAD_RIGHT, hx > 0, true)
            hatX = hx
            changed = true
        }
        if (hy != hatY) {
            setDpad(KeyEvent.KEYCODE_DPAD_UP, hatY < 0, false)
            setDpad(KeyEvent.KEYCODE_DPAD_DOWN, hatY > 0, false)
            setDpad(KeyEvent.KEYCODE_DPAD_UP, hy < 0, true)
            setDpad(KeyEvent.KEYCODE_DPAD_DOWN, hy > 0, true)
            hatY = hy
            changed = true
        }
        return changed
    }

    private fun setDpad(keyCode: Int, pressedNow: Boolean, down: Boolean) {
        if (!pressedNow) return
        val refs = buttonIndex[keyCode] ?: return
        refs.forEach { if (down) fireButtonDown(it) else fireButtonUp(it) }
    }

    private fun fireButtonDown(ref: ButtonRef) {
        val c = componentById[ref.componentId] ?: return
        when (ref.role) {
            ButtonRole.TRIGGER -> {
                val alreadyPressed = c.id in pressed
                pressed.add(c.id); publish()
                // 按住持续发送：首次立即发送，之后由 startButtonRepeat 按 rateMs 节流重发；
                // 已按下（重复事件或第二个键绑定同一组件）不重复启动，避免重置节流计时。
                if (!alreadyPressed) startButtonRepeat(c)
            }
            ButtonRole.TOGGLE -> {
                val nextOn = !toggleStates.getOrDefault(c.id, false)
                toggleStates[c.id] = nextOn
                pressed.add(c.id); publish()
                val text = if (nextOn) c.cmd else c.cmdLong
                if (text.isNotEmpty()) send(text)
            }
            ButtonRole.ON -> { toggleStates[c.id] = true; publish(); val t = c.cmd; if (t.isNotEmpty()) send(t) }
            ButtonRole.OFF -> { toggleStates[c.id] = false; publish(); val t = c.cmdLong; if (t.isNotEmpty()) send(t) }
            ButtonRole.MACRO -> {
                pressed.add(c.id); publish()
                if (!c.macroId.isNullOrEmpty()) onRunMacro?.invoke(c.macroId)
            }
            ButtonRole.POSITIVE -> {
                triggerPairStates[c.id]?.keyPos = true
                pressed.add(c.id)
                publishSpring(c, force = true)
                publish()
            }
            ButtonRole.NEGATIVE -> {
                triggerPairStates[c.id]?.keyNeg = true
                pressed.add(c.id)
                publishSpring(c, force = true)
                publish()
            }
        }
    }

    private fun fireButtonUp(ref: ButtonRef) {
        val c = componentById[ref.componentId]
        // 松手停止长按重复发送（按钮/扳机轴长按共用同一组定时器）
        stopButtonRepeat(ref.componentId)
        when (ref.role) {
            ButtonRole.POSITIVE -> {
                triggerPairStates[c?.id]?.keyPos = false
                if (c != null) publishSpring(c, force = true)
            }
            ButtonRole.NEGATIVE -> {
                triggerPairStates[c?.id]?.keyNeg = false
                if (c != null) publishSpring(c, force = true)
            }
            else -> {}
        }
        if (ref.componentId in pressed) {
            pressed.remove(ref.componentId)
            publish()
        }
    }

    private fun updateAxis(ref: AxisRef, raw: Float, min: Float, max: Float) {
        val c = componentById[ref.componentId] ?: return
        // 非线性按键组件绑定扳机轴：按下=点击/长按（边沿触发），不走连续量逻辑
        if (ref.role == AxisRole.TRIGGER) {
            updateTriggerAxis(c, min, max, raw)
            return
        }
        // 归一化后统一套死区：手柄物理回中后原始值仍有微小残余偏移，死区内一律视为 0，
        // 死区外再线性重映射回满量程，保证推到边缘仍是 ±100（手感与灵敏度不受影响）。
        val signed = GamepadAxisMath.applyDeadzone(GamepadAxisMath.signedValue(min, max, raw))
        val zeroOne = GamepadAxisMath.applyDeadzoneAbsolute(GamepadAxisMath.zeroOneValue(min, max, raw))
        when (c.kind) {
            ControlKind.JOYSTICK -> {
                val st = joystickStates[c.id] ?: return
                if (ref.role == AxisRole.X) st.x = GamepadAxisMath.toPercent(signed)
                else st.y = GamepadAxisMath.toPercent(-signed)
                sendThrottled(c, ComponentCommand.joystick(c, st.x, st.y), st.x == 0 && st.y == 0)
            }
            ControlKind.SLIDER_H, ControlKind.SLIDER_V -> {
                val pct = GamepadAxisMath.toPercentAbsolute(zeroOne)
                sendThrottled(c, ComponentCommand.value(c, pct), pct == 0)
            }
            ControlKind.SPRING_H, ControlKind.SPRING_V -> {
                when (ref.role) {
                    // 双扳机合成（能力迁移自「扳机合成轴」）：左扳机为正、右扳机为负，合成 -100~100。
                    // 两扳机松开时 pos=neg=0 → 输出 0，与回中行为一致。
                    AxisRole.POSITIVE, AxisRole.NEGATIVE -> {
                        val st = triggerPairStates[c.id]
                        if (st != null) {
                            if (ref.role == AxisRole.POSITIVE) st.axisPos = zeroOne else st.axisNeg = zeroOne
                            pendingSprings.add(c.id)
                        }
                    }
                    // 摇杆单轴回中：横向读 X（右正左负）、竖向读 Y（上正下负，Y 轴向下为正需取反）
                    AxisRole.STICK -> {
                        val v = GamepadAxisMath.toPercent(signed)
                        val pct = if (c.kind == ControlKind.SPRING_V) -v else v
                        stickValues[c.id] = pct
                        pendingSprings.add(c.id)
                    }
                    // 单轴回中：回中轴用 signed（-100~100）；绝对值轴（如单个扳机）用 0~100。
                    else -> {
                        val pct = if (min >= 0f) {
                            GamepadAxisMath.toPercentAbsolute(zeroOne)
                        } else {
                            GamepadAxisMath.toPercent(signed)
                        }
                        springStates[c.id] = pct
                        sendThrottled(c, ComponentCommand.value(c, pct), pct == 0)
                    }
                }
            }
            else -> {}
        }
        publish()
    }

    /**
     * 回中摇杆统一输出：摇杆单轴值（STICK）与扳机合成值（POSITIVE/NEGATIVE）取绝对值较大者，
     * 避免两个来源互相覆盖——例如未使用的扳机轴恒为 0，若直接覆盖会把摇杆值清零。
     */
    private fun publishSpring(c: ControlComponent, force: Boolean = false) {
        val st = triggerPairStates[c.id]
        val pos = if (st != null) maxOf(if (st.keyPos) 1f else 0f, st.axisPos) else 0f
        val neg = if (st != null) maxOf(if (st.keyNeg) 1f else 0f, st.axisNeg) else 0f
        val vPair = ((pos - neg) * 100f).roundToInt().coerceIn(-100, 100)
        val vStick = stickValues[c.id] ?: 0
        val v = if (abs(vStick) >= abs(vPair)) vStick else vPair
        springStates[c.id] = v
        val text = ComponentCommand.value(c, v)
        if (force) forceSend(c, text, v == 0) else sendThrottled(c, text, v == 0)
    }

    /** 非线性按键组件（BUTTON/TOGGLE/MACRO）绑定扳机轴的边沿触发 */
    private fun updateTriggerAxis(c: ControlComponent, min: Float, max: Float, raw: Float) {
        val pressedNow = GamepadAxisMath.zeroOneValue(min, max, raw) >= TRIGGER_PRESS_THRESHOLD
        val wasPressed = c.id in pressed
        if (pressedNow && !wasPressed) {
            pressed.add(c.id)
            when (c.kind) {
                ControlKind.BUTTON -> startButtonRepeat(c)
                ControlKind.TOGGLE -> {
                    val nextOn = !toggleStates.getOrDefault(c.id, false)
                    toggleStates[c.id] = nextOn
                    val text = if (nextOn) c.cmd else c.cmdLong
                    if (text.isNotEmpty()) send(text)
                }
                ControlKind.MACRO -> if (!c.macroId.isNullOrEmpty()) onRunMacro?.invoke(c.macroId)
                else -> {}
            }
            publish()
        } else if (!pressedNow && wasPressed) {
            pressed.remove(c.id)
            stopButtonRepeat(c.id)
            publish()
        }
    }

    private fun startButtonRepeat(c: ControlComponent) {
        val cmdText = c.cmdLong.ifEmpty { c.cmd }
        if (cmdText.isEmpty()) return
        send(cmdText)
        stopButtonRepeat(c.id)
        val interval = c.rateMs.coerceAtLeast(20L)
        val runnable = object : Runnable {
            override fun run() {
                send(cmdText)
                buttonRepeatHandler.postDelayed(this, interval)
            }
        }
        buttonRepeatJobs[c.id] = runnable
        buttonRepeatHandler.postDelayed(runnable, interval)
    }

    private fun stopButtonRepeat(id: String) {
        buttonRepeatJobs.remove(id)?.let { buttonRepeatHandler.removeCallbacks(it) }
    }

    /**
     * 连续量（JOYSTICK / SLIDER / SPRING）发送策略：
     * - 非中立值：按组件 [ControlComponent.rateMs] 节流持续发送，保持推杆期间的连续控制；
     * - 中立值（回中 0）：只在「从非中立回到中立」时补发一次，之后完全静默。
     *   手柄静止时系统仍可能持续派发带微小抖动的 MotionEvent，若不做中立判定，
     *   会按节流间隔不停发送偏移指令，造成车辆漂移、日志刷屏。
     *
     * @param neutral 本次输出是否为中立值（由调用方按归一化后的实际值判断，与指令模板无关）
     */
    private fun sendThrottled(c: ControlComponent, text: String, neutral: Boolean) {
        if (text.isEmpty()) return
        if (!sendGate.allow(c.id, neutral, c.rateMs, System.currentTimeMillis())) return
        send(text)
    }

    /** 边沿事件（按键按下/松开）使用的强制发送：不受节流限制 */
    private fun forceSend(c: ControlComponent, text: String, neutral: Boolean) {
        if (text.isEmpty()) return
        sendGate.markSent(c.id, neutral, System.currentTimeMillis())
        send(text)
    }

    private fun send(text: String) {
        if (text.isNotEmpty()) onSend?.invoke(text)
    }

    private fun publish() {
        _activeInput.value = ActiveInputState(
            pressedComponents = pressed.toSet(),
            joystickValues = joystickStates.mapValues { (_, v) -> v.x to v.y },
            springValues = springStates.toMap(),
            toggleStates = toggleStates.toMap(),
        )
    }

    // ---------------- 轴量程归一化 ----------------
    // 归一化 / 死区 / 百分比换算集中在 [GamepadAxisMath]（纯逻辑，可单元测试）。

    /** 是否为绝对值轴（扳机/油门）：系统未上报 MotionRange 时用 0~1 兜底 */
    private fun isAbsoluteAxis(code: Int): Boolean = when (code) {
        MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_RTRIGGER,
        MotionEvent.AXIS_Z, MotionEvent.AXIS_RZ,
        MotionEvent.AXIS_GAS, MotionEvent.AXIS_BRAKE -> true
        else -> false
    }

    // ---------------- 学习模式 ----------------
    sealed interface LearnTarget {
        object Button : LearnTarget
        object Axis : LearnTarget
    }

    private var learnTarget: LearnTarget? = null
    private var learnCallback: ((Any?) -> Unit)? = null
    private val axisAccum = mutableMapOf<GamepadAxis, Float>()
    private val mainHandler = Handler(Looper.getMainLooper())
    private val learnTimeout = Runnable { finishAxisLearn() }

    /** 开始学习：捕获下一次按键（Button）或推杆（Axis）动作 */
    fun startLearn(target: LearnTarget, onLearned: (Any?) -> Unit) {
        cancelLearn()
        learnCallback = onLearned
        learnTarget = target
        axisAccum.clear()
        if (target == LearnTarget.Axis) {
            mainHandler.postDelayed(learnTimeout, 1500L)
        }
        val name = if (target == LearnTarget.Button) "Button" else "Axis"
        Log.d(TAG, "开始学习：$name（手柄${if (_connected.value) "已连接" else "未连接"}）")
    }

    fun cancelLearn() {
        mainHandler.removeCallbacks(learnTimeout)
        learnTarget = null
        learnCallback = null
        axisAccum.clear()
    }

    fun isLearning(): Boolean = learnTarget != null

    private fun handleLearnKey(event: KeyEvent): Boolean {
        if (learnTarget != LearnTarget.Button) return false
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val btn = GamepadButton.fromKeyCode(event.keyCode) ?: return false
        Log.d(TAG, "学习到按键：${btn.label}（keyCode=${event.keyCode}）")
        finishLearn(btn)
        return true
    }

    private fun handleLearnAxis(event: MotionEvent): Boolean {
        if (learnTarget != LearnTarget.Axis) return false
        val device = event.device ?: return false
        GamepadAxis.entries.forEach { logical ->
            logical.axisCodes.forEach { code ->
                val mr = device.getMotionRange(code) ?: return@forEach
                val v = abs(GamepadAxisMath.signedValue(mr.min, mr.max, event.getAxisValue(code)))
                if (v > 0f) axisAccum[logical] = (axisAccum[logical] ?: 0f) + v
            }
        }
        return true
    }

    private fun finishAxisLearn() {
        val best = axisAccum.maxByOrNull { it.value }?.takeIf { it.value > 0.3f }?.key
        finishLearn(best)
    }

    private fun finishLearn(result: Any?) {
        mainHandler.removeCallbacks(learnTimeout)
        learnTarget = null
        val cb = learnCallback
        learnCallback = null
        axisAccum.clear()
        Log.d(TAG, "学习结束，结果=$result")
        cb?.invoke(result)
    }
}
