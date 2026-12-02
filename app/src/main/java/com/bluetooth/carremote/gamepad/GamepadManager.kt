package com.bluetooth.carremote.gamepad

import android.content.Context
import android.hardware.input.InputManager
import android.os.Handler
import android.os.Looper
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
    }

    private fun refresh() {
        val im = inputManager ?: return
        val dev = im.inputDeviceIds
            .map { im.getInputDevice(it) }
            .filterNotNull()
            .firstOrNull {
                !it.isVirtual &&
                    (it.sources and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK)) != 0
            }
        _connected.value = dev != null
        _deviceName.value = dev?.name.orEmpty()
    }

    // ---------------- 运行时绑定与状态 ----------------
    private var attached = false
    private var onSend: ((String) -> Unit)? = null
    private var onRunMacro: ((String) -> Unit)? = null
    private var componentById: Map<String, ControlComponent> = emptyMap()

    private val buttonIndex = mutableMapOf<Int, MutableList<ButtonRef>>()
    private val axisIndex = mutableMapOf<Int, MutableList<AxisRef>>()

    private val joystickStates = mutableMapOf<String, JoystickState>()
    private val triggerPairStates = mutableMapOf<String, TriggerPairState>()
    private val toggleStates = mutableMapOf<String, Boolean>()
    private val lastSendAt = mutableMapOf<String, Long>()
    private val pressed = mutableSetOf<String>()

    private class ButtonRef(val componentId: String, val role: ButtonRole)
    private class AxisRef(val componentId: String, val role: AxisRole)
    private class JoystickState(var x: Int = 0, var y: Int = 0)
    private class TriggerPairState(var pos: Float = 0f, var neg: Float = 0f)

    /** 供 UI 消费的高亮状态：被按下的组件 id 集合 + 各摇杆瞬时值 */
    data class ActiveInputState(
        val pressedComponents: Set<String> = emptySet(),
        val joystickValues: Map<String, Pair<Int, Int>> = emptyMap(),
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
                a.axis.axisCodes.forEach { code ->
                    axisIndex.getOrPut(code) { mutableListOf() }
                        .add(AxisRef(c.id, a.role))
                }
            }
            when (c.kind) {
                ControlKind.JOYSTICK -> joystickStates[c.id] = JoystickState()
                ControlKind.TRIGGER_PAIR -> triggerPairStates[c.id] = TriggerPairState()
                else -> {}
            }
        }
    }

    fun detach() {
        attached = false
        onSend = null
        onRunMacro = null
        componentById = emptyMap()
        buttonIndex.clear()
        axisIndex.clear()
        joystickStates.clear()
        triggerPairStates.clear()
        toggleStates.clear()
        lastSendAt.clear()
        pressed.clear()
        _activeInput.value = ActiveInputState()
    }

    // ---------------- 输入分发 ----------------
    /** @return true 表示该事件已被消费，调用方应停止继续分发 */
    fun handleKeyEvent(event: KeyEvent): Boolean {
        if (learnTarget != null) return handleLearnKey(event)
        if (!attached) return false
        val refs = buttonIndex[event.keyCode] ?: return false
        when (event.action) {
            KeyEvent.ACTION_DOWN -> refs.forEach { fireButtonDown(it) }
            KeyEvent.ACTION_UP -> refs.forEach { fireButtonUp(it) }
        }
        return true
    }

    fun handleMotionEvent(event: MotionEvent): Boolean {
        if (learnTarget != null) return handleLearnAxis(event)
        if (!attached || axisIndex.isEmpty()) return false
        val device = event.device ?: return false
        var consumed = false
        axisIndex.forEach { (code, refs) ->
            val mr = device.getMotionRange(code) ?: return@forEach
            val raw = event.getAxisValue(code)
            refs.forEach { updateAxis(it, mr, raw) }
            if (raw != 0f) consumed = true
        }
        return consumed
    }

    private fun fireButtonDown(ref: ButtonRef) {
        val c = componentById[ref.componentId] ?: return
        when (ref.role) {
            ButtonRole.TRIGGER -> {
                pressed.add(c.id); publish()
                val text = c.cmdLong.ifEmpty { c.cmd }
                if (text.isNotEmpty()) send(text)
            }
            ButtonRole.TOGGLE -> {
                val nextOn = !toggleStates.getOrDefault(c.id, false)
                toggleStates[c.id] = nextOn
                pressed.add(c.id); publish()
                val text = if (nextOn) c.cmd else c.cmdLong
                if (text.isNotEmpty()) send(text)
            }
            ButtonRole.ON -> { val t = c.cmd; if (t.isNotEmpty()) send(t) }
            ButtonRole.OFF -> { val t = c.cmdLong; if (t.isNotEmpty()) send(t) }
            ButtonRole.MACRO -> {
                pressed.add(c.id); publish()
                if (!c.macroId.isNullOrEmpty()) onRunMacro?.invoke(c.macroId)
            }
        }
    }

    private fun fireButtonUp(ref: ButtonRef) {
        if (ref.componentId in pressed) {
            pressed.remove(ref.componentId)
            publish()
        }
    }

    private fun updateAxis(ref: AxisRef, mr: InputDevice.MotionRange, raw: Float) {
        val c = componentById[ref.componentId] ?: return
        val signed = signedValue(mr, raw)
        val zeroOne = zeroOneValue(mr, raw)
        when (c.kind) {
            ControlKind.JOYSTICK -> {
                val st = joystickStates[c.id] ?: return
                if (ref.role == AxisRole.X) st.x = (signed * 100f).roundToInt().coerceIn(-100, 100)
                else st.y = (-signed * 100f).roundToInt().coerceIn(-100, 100)
                throttleSend(c) { send(ComponentCommand.joystick(c, st.x, st.y)) }
            }
            ControlKind.SLIDER_H, ControlKind.SLIDER_V -> {
                val pct = (zeroOne * 100f).roundToInt().coerceIn(0, 100)
                throttleSend(c) { send(ComponentCommand.value(c, pct)) }
            }
            ControlKind.SPRING_H, ControlKind.SPRING_V -> {
                val pct = (signed * 100f).roundToInt().coerceIn(-100, 100)
                throttleSend(c) { send(ComponentCommand.value(c, pct)) }
            }
            ControlKind.TRIGGER_PAIR -> {
                val st = triggerPairStates[c.id] ?: return
                if (ref.role == AxisRole.POSITIVE) st.pos = zeroOne
                else if (ref.role == AxisRole.NEGATIVE) st.neg = zeroOne
                val v = ((st.pos - st.neg) * 100f).roundToInt().coerceIn(-100, 100)
                throttleSend(c) { send(ComponentCommand.value(c, v)) }
            }
            else -> {}
        }
        publish()
    }

    private inline fun throttleSend(c: ControlComponent, block: () -> Unit) {
        val now = System.currentTimeMillis()
        val last = lastSendAt[c.id] ?: 0L
        if (now - last < c.rateMs.coerceAtLeast(20L)) return
        lastSendAt[c.id] = now
        block()
    }

    private fun send(text: String) {
        if (text.isNotEmpty()) onSend?.invoke(text)
    }

    private fun publish() {
        _activeInput.value = ActiveInputState(
            pressedComponents = pressed.toSet(),
            joystickValues = joystickStates.mapValues { (_, v) -> v.x to v.y },
        )
    }

    // ---------------- 轴量程归一化 ----------------
    private fun signedValue(mr: InputDevice.MotionRange, raw: Float): Float {
        val range = mr.max - mr.min
        if (range == 0f) return 0f
        return ((raw - mr.min) / range * 2f - 1f).coerceIn(-1f, 1f)
    }

    private fun zeroOneValue(mr: InputDevice.MotionRange, raw: Float): Float {
        val range = mr.max - mr.min
        if (range == 0f) return 0f
        return ((raw - mr.min) / range).coerceIn(0f, 1f)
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
    }

    fun cancelLearn() {
        mainHandler.removeCallbacks(learnTimeout)
        learnTarget = null
        learnCallback = null
        axisAccum.clear()
    }

    private fun handleLearnKey(event: KeyEvent): Boolean {
        if (learnTarget != LearnTarget.Button) return false
        if (event.action != KeyEvent.ACTION_DOWN) return false
        val btn = GamepadButton.fromKeyCode(event.keyCode) ?: return false
        finishLearn(btn)
        return true
    }

    private fun handleLearnAxis(event: MotionEvent): Boolean {
        if (learnTarget != LearnTarget.Axis) return false
        val device = event.device ?: return false
        GamepadAxis.entries.forEach { logical ->
            logical.axisCodes.forEach { code ->
                val mr = device.getMotionRange(code) ?: return@forEach
                val v = abs(signedValue(mr, event.getAxisValue(code)))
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
        cb?.invoke(result)
    }
}
