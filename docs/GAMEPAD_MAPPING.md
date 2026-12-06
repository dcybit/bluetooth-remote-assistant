# 蓝牙手柄映射（Gamepad Mapping）功能设计方案

> 本文在《架构说明》（`docs/ARCHITECTURE.md`）基础上，给出「蓝牙手柄输入 → 遥控组件 → 蓝牙模块」的完整设计方案。

## 0. 结论速览

- **技术路线**：手柄作为 HID 设备由 Android 系统托管连接，输入经 `KeyEvent` / `MotionEvent` 管线分发到应用；应用新增一层 **`GamepadManager`（手柄输入层）**，把手柄按键/摇杆轴翻译成与现有触摸操作**完全相同的遥控指令文本**，再走现有 `BluetoothManager.send()` → `Transport.write()` 发送到蓝牙模块。
- **零侵入蓝牙核心**：蓝牙模块侧（SPP/BLE `Transport`、`BluetoothManager`）**无需任何改动**；手柄链路与蓝牙模块链路相互独立、可并存。
- **最小必要新增**：1 个手柄输入采集器 + 1 套绑定数据结构 + 组件配置入口 + 1 个「扳机合成轴」新组件（覆盖双扳机油门/刹车场景）。
- **适配性**：按键统一走 HID 标准 `KeyCode`，摇杆/扳机用「逻辑轴 → 候选物理轴」兼容映射，适配 Xbox / PS / Switch Pro / 安卓通用手柄。

---

## 1. 现状架构分析

### 1.1 技术栈与分层

| 项 | 内容 |
| --- | --- |
| 语言 / UI | Kotlin + Jetpack Compose + Material 3 |
| 架构 | MVVM + 分层（`ui` → `viewmodel` → `data` / `bluetooth`） |
| 异步 | Kotlin Coroutines + `StateFlow`/`SharedFlow`（响应式） |
| 持久化 | `SharedPreferences`（JSON 文本序列化） |
| 版本 | minSdk 26（Android 8.0），targetSdk 36，AGP 8.7.3，Kotlin 2.0.21 |

现有四层职责见 `ARCHITECTURE.md`，与本次改动直接相关的是 `ui/remote/`（遥控界面）、`data/ControlModels.kt` + `data/ProfileRepo.kt`（组件模型与持久化）、`viewmodel/RemoteViewModel.kt`（指令发送）、`bluetooth/`（传输层）。

### 1.2 遥控组件的定义与配置机制

组件类型由 `ControlKind` 枚举定义（`data/ControlModels.kt:4-13`）：

```kotlin
enum class ControlKind(val label: String) {
    BUTTON("按钮"),        // 单击/长按
    TOGGLE("开关"),        // 开/关指令
    JOYSTICK("摇杆（360°）"),
    SLIDER_H("拖动条（横向，递增 0→100）"),
    SLIDER_V("拖动条（竖向，递增 0→100）"),
    SPRING_H("横向回中摇杆（-100 ↔ 100）"),
    SPRING_V("竖向回中摇杆（-100 ↔ 100）"),
    MACRO("宏按钮"),
}
```

单个组件由 `ControlComponent` 描述（`data/ControlModels.kt:28-44`），核心字段：

- `cmd` / `cmdLong`：指令模板，支持占位符 `{x}` `{y}`（-100~100）、`{v}`（0~100 或 -100~100，视类型）。
- `x/y/size`：画布相对位置与边长，同时决定触摸命中区。
- `deadzone`（摇杆死区）、`rateMs`（连续量发送节流）、`fixed`（固定摇杆）、`macroId`（宏绑定）。

多套组件组成 `RemoteProfile`（竖屏/横屏分组），由 `ProfileRepo` 以 JSON 持久化到 `SharedPreferences`（`carremote_profiles`）。

> **关键点**：组件「如何产生指令」已经内聚在 `cmd` 模板 + 类型语义中——`JOYSTICK` 用 `{x},{y}`，`SLIDER/SPRING` 用 `{v}`，`BUTTON/TOGGLE` 用 `cmd/cmdLong`。这为「手柄驱动复用同一套指令」提供了天然基础。

### 1.3 自定义界面结构

`RemoteScreen.kt` 用 `RemotePage`（`LIST` → `CONTROL` → `EDITOR`）管理三态：

- **控制页 `ControlPage`**：调用 `ControlCanvas(editable=false)`，每个组件由 `ControlItemRuntime`（`ControlCanvas.kt:364-375`）分派到 `RuntimeButton / RuntimeToggle / RuntimeJoystick / RuntimeSlider / RuntimeSpring / RuntimeMacroButton`，手势经 `onSend(text)` 回调。
- **编辑页 `EditorPage`**：`ControlCanvas(editable=true)` + 左侧组件抽屉 + `ComponentConfigDialog`（`RemoteScreen.kt:876-1008`）配置 `label/cmd/cmdLong/size/deadzone/rateMs/fixed/macroId`。
- 所有组件交互都通过 `onSend: (String) -> Unit` 汇入 `RemoteViewModel.sendCommand`。

### 1.4 蓝牙通信协议与数据发送流程

- **抽象**：`Transport` 接口（`connect/disconnect/write/close`），`ClassicTransport`（SPP socket）与 `BleTransport`（GATT，MTU 分片 + 写队列）分别实现。
- **发送链**：
  ```
  组件手势 → onSend(text)
     → RemoteViewModel.sendCommand → doSend（录制宏 + 发送）
       → BluetoothManager.send(text)
         → 拼换行符 suffix + 编码 → Transport.write(ByteArray)
  ```
- **核心入口**：`BluetoothManager.send(text)`（`BluetoothManager.kt:458-465`）统一负责「文本 + 换行 + 编码」；`RemoteViewModel.sendCommand` 是遥控层的统一入口。

### 1.5 关键结论（对新功能的影响）

1. 手柄映射**最终要做的只是「生成一段指令文本并调用 `sendCommand`」**，与触摸操作殊途同归。
2. 组件指令语义已内聚，映射引擎只需复现 `{x}/{y}/{v}` 的替换逻辑。
3. 手柄与蓝牙模块是两条独立蓝牙链路，无资源冲突，蓝牙核心层零改动。

---

## 2. 需求拆解

| # | 需求 | 落地要点 |
| --- | --- | --- |
| 1 | 手机连接蓝牙手柄后，输入映射到自定义组件 | 手柄由系统托管（HID），应用监听 `KeyEvent/MotionEvent` |
| 2 | 组件自定义界面提供「手柄输入配置」入口 | `ComponentConfigDialog` 增加「手柄绑定」区块 + 学习按钮 |
| 3 | 映射输入转遥控指令发送至蓝牙模块 | `GamepadManager` 生成指令 → 复用 `sendCommand` → 蓝牙模块 |
| 4 | 现有组件覆盖不足时开发新组件 | 新增 `TRIGGER_PAIR`（扳机合成轴）等 |
| 5 | 适配主流蓝牙手柄 | HID 标准 KeyCode + 逻辑轴→物理轴兼容表 |

---

## 3. 整体设计思路

### 3.1 双链路模型

```
┌──────────────┐    HID（系统托管）     ┌──────────────┐
│ 蓝牙手柄      │ ───────────────────▶ │  Android 系统 │──KeyEvent/MotionEvent──▶ MainActivity
└──────────────┘                       └──────────────┘                              │
                                                                                       ▼
┌──────────────┐    SPP / BLE           ┌──────────────┐      GamepadManager（新增）
│ 蓝牙模块(车)  │ ◀──────────────────── │  BluetoothManager │◀── 生成遥控指令 ──────────┘
└──────────────┘   Transport.write      └──────────────┘
```

- **手柄侧**：Android 将手柄识别为 HID 输入设备，配对/重连由系统负责，应用**不**自行实现 HID 连接（这是关键决策，避免重复造轮子且 HID 握手极复杂）。
- **模块侧**：完全复用现有 `Transport`，不改动。

### 3.2 新增「手柄输入层」

引入进程级单例 `GamepadManager`，职责：

1. **设备检测**：枚举 `InputDevice`（`SOURCE_GAMEPAD`/`SOURCE_JOYSTICK`），维护连接状态，监听即插即用。
2. **输入采集**：`MainActivity` 重写 `dispatchKeyEvent` / `dispatchGenericMotionEvent`，转发给 `GamepadManager`。
3. **绑定索引**：进入控制页时 `attach(profile)`，按组件构建「输入 → 组件」索引。
4. **映射执行**：输入事件 → 查索引 → 生成指令 → 回调 `onSend` / `onRunMacro`。
5. **学习模式**：捕获下一次按键/摇杆动作，用于配置绑定。

### 3.3 组件动作抽象（指令生成与手势解耦）

现有指令生成逻辑散落在 `ControlCanvas.kt`（`buildJoystickCmd`、`RuntimeSlider`/`RuntimeSpring` 内的模板替换）。为让手柄与触摸共用，抽出一个纯函数对象 `ComponentCommand`：

```kotlin
object ComponentCommand {
    fun joystick(c: ControlComponent, x: Int, y: Int): String =
        c.cmd.ifEmpty { "{x},{y}" }.replace("{x}", x.toString()).replace("{y}", y.toString())

    fun value(c: ControlComponent, v: Int): String =          // SLIDER / SPRING 共用
        c.cmd.ifEmpty { "{v}" }.replace("{v}", v.toString())
}
```

触摸运行时与手柄映射都调用它，保证两侧行为一致。

### 3.4 端到端数据流

```
手柄按键按下 / 摇杆推动
  → MainActivity.dispatchKeyEvent / dispatchGenericMotionEvent
  → GamepadManager.handleKeyEvent / handleMotionEvent
  → 归一化（死区 + 量程 + 节流）
  → 绑定索引 → 目标 ControlComponent
  → ComponentCommand 生成指令文本
  → onSend → RemoteViewModel.sendCommand → BluetoothManager.send → Transport.write
```

---

## 4. 涉及改动的模块与文件（清单）

| 文件 | 改动类型 | 内容 |
| --- | --- | --- |
| `data/ControlModels.kt` | 修改 | 新增手柄输入/绑定枚举与数据结构；`ControlComponent` 增加绑定字段 |
| `data/ProfileRepo.kt` | 修改 | JSON 序列化/反序列化增加手柄绑定字段（`toJson`/`parse`） |
| `bluetooth/` 目录 | **无改动** | 复用现有 `Transport` / `BluetoothManager.send` |
| `service/`、`data/SettingsRepo.kt` | 可选 | 如需全局手柄开关/死区，可增设置项（本方案默认不做全局项） |
| `viewmodel/RemoteViewModel.kt` | 轻改 | 暴露 `sendCommand`/`runMacro`（已存在），无需改动或仅透传 |
| `data/ComponentCommand.kt`（新增） | 新增 | 指令生成纯函数（触摸与手柄共用） |
| `gamepad/GamepadManager.kt`（新增） | 新增 | 输入采集、设备检测、绑定索引、映射执行、学习模式 |
| `data/GamepadModels.kt`（新增） | 新增 | 手柄按键/轴枚举、绑定模型（并入 data 包，避免 gamepad→data 循环依赖） |
| `MainActivity.kt` | 修改 | 重写 `dispatchKeyEvent` / `dispatchGenericMotionEvent`，转发给 `GamepadManager` |
| `ui/remote/RemoteScreen.kt` | 修改 | `ControlPage` 挂载 `GamepadManager.attach`；`ComponentConfigDialog` 增加「手柄输入配置」入口与学习对话框 |
| `ui/remote/ControlCanvas.kt` | 修改 | 运行时组件订阅手柄状态做高亮；`ControlItemRuntime` 支持外部输入状态 |
| `AndroidManifest.xml` | 修改 | 声明 `<uses-feature android:name="android.hardware.gamepad" android:required="false"/>`；`configChanges` 补 `keyboard`（可选） |
| `data/L10n.kt` | 修改 | 新增手柄相关文案（中/英） |

---

## 5. 新增数据结构与配置项

### 5.1 手柄按键枚举（HID 标准 KeyCode）

```kotlin
enum class GamepadButton(val keyCode: Int, val label: String) {
    A(KeyEvent.KEYCODE_BUTTON_A, "A"),
    B(KeyEvent.KEYCODE_BUTTON_B, "B"),
    X(KeyEvent.KEYCODE_BUTTON_X, "X"),
    Y(KeyEvent.KEYCODE_BUTTON_Y, "Y"),
    L1(KeyEvent.KEYCODE_BUTTON_L1, "L1"),
    R1(KeyEvent.KEYCODE_BUTTON_R1, "R1"),
    L2(KeyEvent.KEYCODE_BUTTON_L2, "L2"),
    R2(KeyEvent.KEYCODE_BUTTON_R2, "R2"),
    L3(KeyEvent.KEYCODE_BUTTON_THUMBL, "L3"),
    R3(KeyEvent.KEYCODE_BUTTON_THUMBR, "R3"),
    SELECT(KeyEvent.KEYCODE_BUTTON_SELECT, "SELECT"),
    START(KeyEvent.KEYCODE_BUTTON_START, "START"),
    DPAD_UP(KeyEvent.KEYCODE_DPAD_UP, "上"),
    DPAD_DOWN(KeyEvent.KEYCODE_DPAD_DOWN, "下"),
    DPAD_LEFT(KeyEvent.KEYCODE_DPAD_LEFT, "左"),
    DPAD_RIGHT(KeyEvent.KEYCODE_DPAD_RIGHT, "右"),
    DPAD_CENTER(KeyEvent.KEYCODE_DPAD_CENTER, "中"),
}
```

### 5.2 手柄轴枚举（逻辑轴 → 候选物理轴兼容表）

```kotlin
enum class GamepadAxis(val axisCodes: IntArray, val label: String) {
    LEFT_X(intArrayOf(MotionEvent.AXIS_X), "左摇杆 X"),
    LEFT_Y(intArrayOf(MotionEvent.AXIS_Y), "左摇杆 Y"),
    RIGHT_X(intArrayOf(MotionEvent.AXIS_RX, MotionEvent.AXIS_Z), "右摇杆 X"),
    RIGHT_Y(intArrayOf(MotionEvent.AXIS_RY, MotionEvent.AXIS_RZ), "右摇杆 Y"),
    L_TRIGGER(intArrayOf(MotionEvent.AXIS_LTRIGGER, MotionEvent.AXIS_BRAKE), "左扳机"),
    R_TRIGGER(intArrayOf(MotionEvent.AXIS_RTRIGGER, MotionEvent.AXIS_GAS), "右扳机"),
    HAT_X(intArrayOf(MotionEvent.AXIS_HAT_X), "方向键 X"),
    HAT_Y(intArrayOf(MotionEvent.AXIS_HAT_Y), "方向键 Y"),
}
```

> 候选物理轴数组用于兼容不同厂商轴编号（如右摇杆 X 有的报 `AXIS_RX`、有的报 `AXIS_Z`）。

### 5.3 绑定模型

```kotlin
enum class ButtonRole { TRIGGER, TOGGLE, ON, OFF, MACRO }   // 按键语义
enum class AxisRole  { X, Y, VALUE }                        // 轴语义

data class GamepadButtonBinding(val button: GamepadButton, val role: ButtonRole = ButtonRole.TRIGGER)
data class GamepadAxisBinding(val axis: GamepadAxis, val role: AxisRole = AxisRole.VALUE)
```

`ControlComponent` 扩展两个字段：

```kotlin
data class ControlComponent(
    // ...原有字段...
    val gamepadButtons: List<GamepadButtonBinding> = emptyList(),
    val gamepadAxes: List<GamepadAxisBinding> = emptyList(),
)
```

**绑定语义与组件类型对应**：

| 组件 | 典型绑定 |
| --- | --- |
| `BUTTON` | 1 个 `Button(TRIGGER)`：按下发 `cmdLong.ifEmpty{cmd}`，松开停止 |
| `TOGGLE` | 1 个 `Button(TOGGLE)`（交替），或 `Button(ON)` + `Button(OFF)` 两个 |
| `MACRO` | 1 个 `Button(MACRO)`：按下触发 `runMacro` |
| `JOYSTICK` | 2 个轴：`Axis(X)` + `Axis(Y)` |
| `SLIDER_H/V` | 1 个 `Axis(VALUE)`：轴值 → 0~100 |
| `SPRING_H/V` | 1 个 `Axis(VALUE)`：回中轴 → -100~100 |
| `TRIGGER_PAIR`（新） | 2 个扳机轴：`L_TRIGGER` + `R_TRIGGER` 合成 -100~100 |

### 5.4 持久化变更（`ProfileRepo`）

在 `toJson` 的组件对象中追加：

```kotlin
put("gamepadButtons", JSONArray().apply {
    c.gamepadButtons.forEach { put(JSONObject().put("b", it.button.name).put("r", it.role.name)) }
})
put("gamepadAxes", JSONArray().apply {
    c.gamepadAxes.forEach { put(JSONObject().put("a", it.axis.name).put("r", it.role.name)) }
})
```

`parse` 侧对称解析（`runCatching { GamepadButton.valueOf(...) }` 兜底忽略非法值，保证旧配置向前兼容）。旧版本导出的 JSON 因缺字段自然解析为空列表，**无需迁移逻辑**。

### 5.5 配置项

本方案**默认不新增全局设置项**（绑定随组件/配置走，天然可导出导入）。可选增强：全局「手柄摇杆死区」「轴节流」，后续可放入 `SettingsRepo`，本文不展开。

---

## 6. 蓝牙通信适配方式

核心结论：**蓝牙模块侧完全复用，零改动；手柄侧走系统 HID，应用不碰 HID 握手。**

1. **连接独立性**：Android 允许「HID 手柄」与「SPP/BLE 串口模块」同时连接，互不占用对方通道。
2. **手柄连接**：系统蓝牙设置中配对后，系统自动完成 HID 连接，输入进入 `InputManager` 管线。应用通过 `InputDevice` 检测、通过事件分发消费，**不需要** `BLUETOOTH_CONNECT` 之类的新权限，也**不**新增 `Transport` 实现。
3. **桥接点**：`GamepadManager` 生成与触摸一致的指令文本，调用 `RemoteViewModel.sendCommand(text)`，内部仍走 `BluetoothManager.send(text)` → 换行/编码 → `Transport.write(byte[])`，与手柄无关。
4. **Manifest**：只需声明 `android.hardware.gamepad`（`required="false"`，表示可选），并建议在 `MainActivity` 的 `configChanges` 补 `keyboard`，避免手柄插拔引发不必要的 Activity 重建。

```xml
<uses-feature android:name="android.hardware.gamepad" android:required="false" />
```

---

## 7. 实现方案（分阶段）

### 阶段一：手柄设备检测与输入采集

新增 `gamepad/GamepadManager.kt`：

```kotlin
object GamepadManager {
    private val im by lazy { context.getSystemService(Context.INPUT_SERVICE) as InputManager }
    private val _connected = MutableStateFlow(false)
    val connected: StateFlow<Boolean> = _connected
    private val _deviceName = MutableStateFlow("")
    val deviceName: StateFlow<String> = _deviceName

    // 设备即插即用监听
    private val deviceListener = object : InputManager.InputDeviceListener {
        override fun onInputDeviceAdded(id: Int) = refresh()
        override fun onInputDeviceRemoved(id: Int) = refresh()
        override fun onInputDeviceChanged(id: Int) = refresh()
    }

    fun init(context: Context) {
        im.registerInputDeviceListener(deviceListener, null)
        refresh()
    }

    private fun refresh() {
        val dev = im.inputDeviceIds.map { im.getInputDevice(it) }
            .firstOrNull {
                it != null && !it.isVirtual &&
                    (it.sources and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK)) != 0
            }
        _connected.value = dev != null
        _deviceName.value = dev?.name.orEmpty()
    }
}
```

`MainActivity` 转发输入（只拦截手柄相关，其余放行，避免吞掉 BACK 键）：

```kotlin
override fun dispatchKeyEvent(event: KeyEvent): Boolean {
    if (GamepadManager.handleKeyEvent(event)) return true
    return super.dispatchKeyEvent(event)
}

override fun dispatchGenericMotionEvent(event: MotionEvent): Boolean {
    if (GamepadManager.handleMotionEvent(event)) return true
    return super.dispatchGenericMotionEvent(event)
}
```

> **拦截范围控制**：`handleKeyEvent` 内部先判定 `keyCode` 是否在 `GamepadButton` 集合内；DPAD 四向/中心键因可能被 `LazyColumn` 等焦点滚动消费，需在 `super` 之前拦截（仅当进入控制页且存在 DPAD 绑定时）。

### 阶段二：映射数据模型与持久化

按第 5 节定义枚举与绑定模型，扩展 `ControlComponent`，同步改 `ProfileRepo.toJson/parse`。新增 `ControlKind.TRIGGER_PAIR`（见阶段六）时同步在 `ControlKind` 枚举、`shapeFor`、`StaticPreview`、`ComponentSpecCard`、`cmdHintFor` 中补齐分支。

### 阶段三：指令生成抽象与映射执行引擎

新增 `ui/remote/ComponentCommand.kt`（纯函数），`GamepadManager` 内建索引与执行：

```kotlin
// —— attach 时按 profile 构建索引 ——
private data class AxisBindingRef(val componentId: String, val role: AxisRole, val axis: GamepadAxis)
private data class ButtonBindingRef(val componentId: String, val role: ButtonRole)

fun attach(profile: RemoteProfile, onSend: (String) -> Unit, onRunMacro: (String) -> Unit) {
    // 按 axis.code / button.keyCode 建立 Map<Int, List<Ref>>
    // 缓存 onSend/onRunMacro
}

fun detach() { /* 清空索引与缓存 */ }
```

**按键处理**（`ACTION_DOWN` 触发，`ACTION_UP` 用于 `TRIGGER` 停止）：

```kotlin
fun handleKeyEvent(event: KeyEvent): Boolean {
    val btn = GamepadButton.entries.firstOrNull { it.keyCode == event.keyCode } ?: return false
    val refs = buttonIndex[event.keyCode] ?: return true // 已识别但未绑定，也消费
    when (event.action) {
        KeyEvent.ACTION_DOWN -> refs.forEach { fireButtonDown(it) }
        KeyEvent.ACTION_UP   -> refs.forEach { fireButtonUp(it) }
    }
    return true
}
```

**轴处理**（含死区 + 归一化 + 节流，节流复用组件 `rateMs`）：

```kotlin
fun handleMotionEvent(event: MotionEvent): Boolean {
    if (event.source and (InputDevice.SOURCE_GAMEPAD or InputDevice.SOURCE_JOYSTICK) == 0) return false
    val device = event.device ?: return false
    var consumed = false
    axisIndex.forEach { (axisCode, refs) ->
        val v = readAxis(device, event, axisCode)         // 兼容读取，见阶段八
        if (v != 0f) consumed = true
        refs.forEach { updateAxis(it, v) }
    }
    return consumed
}
```

**组件级状态与发送**（以 `JOYSTICK` 为例，量程换算与触摸一致：X 右正、Y 上正）：

```kotlin
private fun updateAxis(ref: AxisBindingRef, raw: Float) {
    val c = componentById(ref.componentId) ?: return
    val v = applyDeadzone(c, raw)
    when (c.kind) {
        ControlKind.JOYSTICK -> {
            val st = joystickState(c)          // 缓存当前 x/y
            if (ref.role == AxisRole.X) st.x = (v * 100).roundToInt() else st.y = (-v * 100).roundToInt()
            throttleSend(c) { onSend(ComponentCommand.joystick(c, st.x, st.y)) }
        }
        ControlKind.SLIDER_H, ControlKind.SLIDER_V -> {
            val pct = ((v + 1f) / 2f * 100f).roundToInt().coerceIn(0, 100)  // 扳机 0~1 → 0~100
            throttleSend(c) { onSend(ComponentCommand.value(c, pct)) }
        }
        ControlKind.SPRING_H, ControlKind.SPRING_V -> {
            val pct = (v * 100f).roundToInt().coerceIn(-100, 100)
            throttleSend(c) { onSend(ComponentCommand.value(c, pct)) }
        }
        else -> {}
    }
}
```

> 轴归零（摇杆回中/扳机松开）通过「连续事件中值为 0」自然触发；若手柄事件在回中后停止派发，可加一个短暂的「归零重发」定时器兜底（复用 `rateMs`）。

### 阶段四：自定义界面「手柄输入配置」入口

`ComponentConfigDialog`（`RemoteScreen.kt:876`）新增「手柄输入」区块，展示当前绑定 + 「绑定按键」/「绑定摇杆」按钮：

```kotlin
// 仅在控制页运行时、且手柄已连接时显示入口（可选：始终显示但置灰提示）
Text("手柄输入", ...)
c.gamepadButtons.forEach { Row { Text("${it.button.label} · ${roleLabel(it.role)}"); IconButton(清除) } }
c.gamepadAxes.forEach   { Row { Text("${it.axis.label} · ${roleLabel(it.role)}"); IconButton(清除) } }
OutlinedButton("绑定按键") { GamepadManager.startLearn(Learn.Button) { binding -> ... } }
OutlinedButton("绑定摇杆/轴") { GamepadManager.startLearn(Learn.Axis) { binding -> ... } }
```

学习模式实现（`GamepadManager`）：

- **按键学习**：进入监听，捕获下一个 `ACTION_DOWN` 的 `keyCode`，映射为 `GamepadButton` 后回调；若干秒无输入自动取消。
- **轴学习**：进入监听，累积若干帧 `MotionEvent`，比较各候选轴 `|Δvalue|`，返回变化最大的 `GamepadAxis`。

保存时把绑定写回 `ControlComponent`（与现有 `onSave` 流程一致，随 `ProfileRepo.save` 持久化）。

### 阶段五：运行时手柄驱动与 UI 高亮

- `ControlPage` 进入时 `GamepadManager.attach(profile, onSend, onRunMacro)`，退出/切页时 `detach`（可用 `DisposableEffect`）。
- `GamepadManager` 暴露一个 `StateFlow<ActiveInputState>`（记录当前被手柄驱动的组件 id 与瞬时值），`ControlCanvas` 的运行时组件订阅它，实现「手柄按键高亮、摇杆把手随轴移动」的视觉反馈（复用现有 `pressed`/`knob` 状态，把手柄态与触摸态合并）。

```kotlin
// ControlPage
DisposableEffect(profile.id) {
    GamepadManager.attach(profile, onSend = vm::sendCommand, onRunMacro = vm::runMacro)
    onDispose { GamepadManager.detach() }
}
```

### 阶段六：新增组件（需求 4）

现有 8 类组件 + 绑定机制已覆盖绝大多数输入；唯一明显缺口是**双扳机合成回中轴**（L2 前进 / R2 后退 → 单一 `-100~100` 输出），用于差速小车油门/刹车。新增：

```kotlin
enum class ControlKind {
    // ...原有...
    TRIGGER_PAIR("扳机合成轴（-100 ↔ 100）"),
}
```

- 绑定 2 个扳机轴（`L_TRIGGER`、`R_TRIGGER`，角色分别记为 `POSITIVE`/`NEGATIVE`，或沿用 `AxisRole` 扩展两个枚举值）。
- 输出 `{v}` = `(L2 - R2) * 100`，`-100~100`。
- 编辑页 `addComponent` 默认 `cmd = "T,{v}"`；`StaticPreview` 用 SPRING 样式占位；`cmdHintFor`/`ComponentSpecCard` 补说明。

> 若后续需「左摇杆+右摇杆四轴坦克驱动」，可再加 `TANK_DRIVE` 组件（绑 4 轴，输出双通道差速），本方案不强制实现，仅预留扩展点。

### 阶段七：Manifest 与多语言

- `AndroidManifest.xml`：加 `<uses-feature android:name="android.hardware.gamepad" android:required="false"/>`；`MainActivity.configChanges` 追加 `keyboard`（防手柄插拔重建）。
- `L10n.kt`：新增手柄文案（「手柄输入」「绑定按键」「绑定摇杆」「学习中，请操作手柄…」「未检测到手柄」等）中英对照。

---

## 8. 主流手柄兼容策略

1. **按键**：Xbox / PS / Switch Pro / 安卓通用手柄均上报 HID 标准 `KEYCODE_BUTTON_*` 与 `KEYCODE_DPAD_*`，枚举即覆盖。
2. **摇杆轴**：用「逻辑轴 → 候选物理轴」读取（第 5.2 节），取第一个非零值：
   ```kotlin
   private fun readAxis(device: InputDevice, event: MotionEvent, axisCode: Int): Float {
       val mr = device.getMotionRange(axisCode) ?: return 0f
       return event.getAxisValue(axisCode)
   }
   // 逻辑轴多候选时：
   fun readLogical(device: InputDevice, event: MotionEvent, axis: GamepadAxis): Float =
       axis.axisCodes.firstNotNullOfOrNull { code ->
           event.getAxisValue(code).takeIf { it != 0f }
       } ?: 0f
   ```
3. **扳机兼容**：`AXIS_LTRIGGER/RTRIGGER` 为主，回退 `AXIS_BRAKE/GAS`（部分手柄将扳机映射到刹车/油门轴）；少数手柄扳机占用 `AXIS_Z/RZ`，纳入候选表。
4. **量程归一化**：以 `MotionRange.flat/min/max` 归一化到 `-1..1` 或 `0..1`，兼容非标准量程。
5. **死区与节流**：摇杆套用组件 `deadzone`，连续量套用 `rateMs`，避免漂移与刷屏。
6. **即插即用**：`InputDeviceListener` 监听热插拔；`detach` 时停止映射，避免手柄拔掉后残留状态。

---

## 9. 测试与验证

- **单元测试**：`ComponentCommand` 占位符替换；`GamepadAxis` 候选轴读取；绑定 JSON 序列化往返。
- **设备测试**：至少覆盖 Xbox One/Series、PS4/5、Switch Pro、安卓廉价 HID 手柄各一台，验证按键、左/右摇杆、扳机、方向键四类输入。
- **端到端**：连接 HC-05（SPP）与 JDY-31（BLE）各一套，验证手柄输入 → 模块收到正确指令帧，以及触摸与手柄混用不互相干扰。
- **边界**：手柄热插拔、摇杆回中归零、双扳机同时按、`rateMs` 节流下连续推杆不丢末值。

---

## 10. 风险与注意事项

1. **事件拦截与 BACK/焦点冲突**：`dispatchKeyEvent` 必须「白名单拦截」，只消费手柄按键；DPAD 与系统焦点导航、列表滚动的冲突需谨慎处理（控制页无 focusable 列表可规避大部分）。
2. **部分系统拦截手柄键**：某些厂商 ROM 会拦截 `KEYCODE_BUTTON_*` 或音量联动，需在真机验证 `dispatchKeyEvent` 是否收到事件，必要时用 `OnKeyListener` 兜底。
3. **沉浸式控制页的输入焦点**：横屏沉浸模式下需确认 Activity 仍能收到事件（通常可以，因为事件投递给 focused window）。
4. **轴事件停止派发导致不归零**：回中后若系统不再派发 `MotionEvent`，需「超时归零重发」兜底。
5. **配置向前兼容**：`parse` 对缺失字段、非法枚举一律兜底为空，旧配置/旧 APK 互通。
6. **并发与线程**：`GamepadManager` 事件来自 UI 线程，映射执行与发送应轻量；连续量发送建议走协程或复用现有节流，避免阻塞主线程。

---

## 11. 实施记录（2026-12-02）

实际落地与本文档设计存在以下实现决策与偏差，均已在代码中体现：

| 项 | 设计 | 实际实现 | 原因 |
| --- | --- | --- | --- |
| 手柄模型位置 | `gamepad/GamepadModels.kt` | `data/GamepadModels.kt` | 并入 data 包，避免 gamepad→data 循环依赖，符合「gamepad 层类比 bluetooth 层依赖 data 层」分层原则 |
| 指令生成函数位置 | `ui/remote/ComponentCommand.kt` | `data/ComponentCommand.kt` | 纯函数被 gamepad 与 ui 共用，置于 data 层 |
| 轴量程类型 | `android.view.MotionRange` | `android.view.InputDevice.MotionRange` | MotionRange 实为 InputDevice 的嵌套类 |
| 枚举伴生对象 | — | 条目后加 `;` | Kotlin 枚举条目后跟 companion object 必须分号分隔 |
| 设备 id 遍历 | `IntArray.mapNotNull` | `map` + `filterNotNull` | `IntArray` 无 `mapNotNull` 扩展 |
| TRIGGER_PAIR 触摸交互 | 独立组件 | 复用 `RuntimeSpring`（横向回中） | 语义一致，减少重复代码 |

**其余关键决策**：
- 手柄按键/轴事件与学习超时均调度在主线程（`Handler(Looper.getMainLooper())`），`GamepadManager` 内部可变状态无需加锁。
- 按钮角色 `TRIGGER` 已与触摸按钮对齐：按下立即发送，按住按组件 `rateMs` 节流重复发送，松开停止（`startButtonRepeat` / `stopButtonRepeat`）。系统按键重复事件（`repeatCount > 0`）一律忽略，避免开关/宏类组件被反复触发。
- 摇杆把手跟随通过 `LaunchedEffect` 订阅 `ActiveInputState.joystickValues` 注入外部值，与触摸共用同一 `knob` 状态。

**验证结果**：`./gradlew :app:compileDebugKotlin` 通过（BUILD SUCCESSFUL）。真机多手柄（Xbox/PS/Switch Pro/安卓 HID）的按键/摇杆/扳机/方向键四类输入，以及 SPP/BLE 模块端到端发送，需在设备环境进一步验证。

### 11.1 手柄摇杆回中漂移修复（2026-12-06）

**现象**：手柄已连接、摇杆已回中（中立位置）时，手机端 360° 虚拟摇杆仍有轻微偏移，并持续向蓝牙模块发送摇杆指令。

**根因**（与第 8.5 节「摇杆套用死区」的设计不符）：
1. `GamepadManager.updateAxis` 直接把归一化值乘 100 输出，**没有应用死区**。手柄摇杆是电位器/霍尔元件，物理回中后原始值仍有 ±1%~5% 的残余偏移，被原样放大成 ±1~5；
2. 连续量发送只做了 `rateMs` 节流、**没有中立值判定**。手柄静止时系统仍可能持续派发带微小抖动的 `MotionEvent`，于是按节流间隔反复重发同一帧偏移值。

**修复**：
- 新增 `GamepadAxisMath`（纯逻辑）：原始值 → 按 MotionRange 归一化 → 死区 → 百分比。摇杆/回中轴死区 8%，死区外线性重映射，推到边缘仍是 ±100（不损失最大幅度）；扳机等绝对量死区 5%；
- 新增 `ContinuousSendGate`：非中立值按 `rateMs` 节流持续发送（保持推杆手感）；中立值仅在「从非中立回落」时补发一次，之后完全静默；
- `updateAxis / publishSpring` 统一走上述两层；`detach` 时重置闸门状态。

**验证**：`GamepadAxisMathTest`（9 项）覆盖静止偏移归零、满量程保持、方向与单调性、非对称量程、异常量程、扳机松开偏移；`ContinuousSendGateTest`（8 项）覆盖静止事件零发送、回中只补发一次、回中后再次推动仍响应、组件间隔离。`./gradlew :app:testDebugUnitTest --no-build-cache` 全部通过。

### 11.2 按钮长按持续发送修复（2026-12-06）

**现象**：自定义遥控页的按钮按住不动只发送一次指令，不会持续发送；手柄按键（角色 `TRIGGER`）同样只在按下瞬间发送一次。

**根因**：
1. `60dc334` 为规避部分 ROM 上自定义手势不触发的问题，把 `RuntimeButton` 改成了 `clickable`——`clickable` 的 `onClick` 只在抬手时回调一次，无法表达“按住持续发送”；
2. `GamepadManager.fireButtonDown` 的 `ButtonRole.TRIGGER` 只有一次性 `send()`，未使用已有的 `startButtonRepeat` 长按定时器。

**修复**：
- `RuntimeButton` 改用 `detectTapGestures(onPress)`（与宏按钮同款、本机 Compose 可用）记录按下/松开，`LaunchedEffect(pressed)` 在按下时立即发送并按组件 `rateMs` 循环重复，松手/取消即取消协程；同时恢复按下态高亮；
- `GamepadManager`：`ButtonRole.TRIGGER` 复用 `startButtonRepeat`（按下立即发送 + `rateMs` 定时重发），`fireButtonUp` 统一 `stopButtonRepeat`；`handleKeyEvent` 忽略系统 `repeatCount > 0` 的重复按下事件，避免开关/宏组件被反复触发；
- 配置面板为 `BUTTON` 增加「发送节流间隔」滑块（20~300 ms，默认 60 ms，复用已持久化的 `rateMs`，旧配置无需迁移）；组件说明文案同步更新。

**验证**：`./gradlew :app:compileDebugKotlin :app:testDebugUnitTest --no-build-cache` 通过；长按重复间隔与松手停止需在真机触摸/手柄环境确认。


