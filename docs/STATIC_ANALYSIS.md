# 静态分析报告

> 对整个项目（`app/src/main/java/com/bluetooth/carremote`）进行的系统性静态分析，覆盖代码结构、模块依赖、数据流，以及空指针/异常、边界、资源、并发、错误处理、状态一致性等缺陷排查。

## 1. 结构、依赖与数据流（摘要）

分层架构：`ui` → `viewmodel` → `bluetooth` / `data`，详见 `docs/ARCHITECTURE.md`。

- **连接流**：`BluetoothViewModel/RemoteViewModel/HomeScreen` → `BluetoothManager.startConnect` → `DeviceClassifier` → `TransportFactory` → `Transport`，状态经 `BluetoothManager.state(StateFlow)` 回传 UI。
- **数据收发流**：发送 `BluetoothManager.send/sendRaw` → `Transport.write`；接收 `Transport.onData` → `BluetoothManager.rawData(SharedFlow)` → `DebugConsole`（字节级分帧）/`WaveScreen`。
- **设置流**：`SettingsScreen` → `SettingsViewModel` → `SettingsRepo`（SharedPreferences + StateFlow），被 `BluetoothManager`、`DebugConsole` 读取。
- **遥控流**：`RemoteScreen` → `RemoteViewModel` → `BluetoothManager.send`；组件由 `ControlCanvas` 渲染，配置经 `ProfileRepo` 持久化，宏经 `MacroRepo` 持久化。

## 2. 冗余 / 耦合 / 逻辑断裂

以下为发现的死代码或未接通的功能链路（均不影响现有功能，建议清理或补全，本次未删改以规避回归风险）：

| 位置 | 问题 |
| --- | --- |
| `ui/remote/Joystick.kt` | `Joystick` 组件未被任何页面引用；实际使用 `ControlCanvas.RuntimeJoystick` |
| `ui/common/Components.kt` `KeyValue` | 未被引用 |
| 十字键：`DpadKey`/`DpadConfig`/`SettingsRepo.dpad1,dpad2`/`RemoteViewModel.pressDpad`/`SettingsViewModel.saveDpad1/2` | 整条链路无 UI 调用（README 提及十字键，但当前 UI 未实现） |
| `ExtraButton`：`SettingsRepo.extraButtons`/`RemoteViewModel.executeExtra`/`SettingsViewModel.removeExtraButton` | 录制宏既写 `ExtraButton`（无 UI 展示），又通过 `ControlComponent(MACRO)` 生效，属遗留双轨 |
| `LogFileRepo.list`、`BluetoothManager.getAdapter()` | 未被引用 |

## 3. 缺陷清单与修复

### 已修复

**3.1 开关组件状态被重置（状态不一致）**
`ControlCanvas.RuntimeToggle` 中 `var on by mutableStateOf(false)` 缺少 `remember`，每次重组都新建状态并复位为 `false`，导致开关永远只发"开"指令、视觉无法停留在"开"。
→ 改为 `remember(c.id) { mutableStateOf(false) }`。

**3.2 宏按钮按下高亮丢失（状态不一致）**
`RuntimeMacroButton` 同样缺少 `remember`。
→ 改为 `remember(c.id) { mutableStateOf(false) }`。

**3.3 按钮只能拖拽触发（逻辑断裂）**
`RuntimeButton` 使用 `detectDragGestures`，其 `onDragStart` 仅在手势超过 touch slop（实际移动）后触发，导致普通点按、静止长按均不发送指令。
→ 重写为 `awaitEachGesture` 检测按下/抬起 + `LaunchedEffect` 节流循环，实现"按下立即发送、持续按住按 `rateMs` 重复发送、松手停止"。

**3.4 设备列表并发写竞态（并发）**
`BluetoothManager` 的 `deviceMap`（`LinkedHashMap`）被 BLE `ScanCallback`（binder 线程）与经典广播 `BroadcastReceiver`（主线程）并发写入，无同步，可能丢失设备或抛并发修改异常。
→ 对 `deviceMap` 的 `clear`、`put`、读取排序统一 `synchronized(deviceMap)`。

**3.5 连接状态字段跨线程可见性（并发）**
`currentTransport`、`pendingAddress`、`triedFallback`、`forceTransport`、`allowCrossFallback`、`reconnectAddress` 在 UI 线程与传输回调线程间读写，无可见性保证。
→ 加 `@Volatile`。

### 建议后续处理（低风险，未改动以控制影响面）

| 类别 | 位置 | 说明 |
| --- | --- | --- |
| 未处理异常 | `LogFileRepo.save` | `file.writeText` 未捕获 `IOException`，磁盘异常会导致崩溃；建议 `runCatching` 或在调用点 try |
| 边界/编码 | `WaveScreen` | 每个 chunk 独立 `String(data, charset)`，多字节字符跨 chunk 会乱码（仅用于数值解析，影响小）；建议复用字节级缓冲 |
| 错误处理缺失 | `RemoteViewModel.runMacro` | 发送步骤未检查 `isConnected()`，断开时静默失败 |
| 数据一致性 | `ProfileRepo.importJson` | 导入时保留原 `macroId`，跨设备导入后宏按钮指向本地不存在的宏 |
| 数据一致性 | `MacroRepo.delete` | 删除宏后，引用它的 `MACRO` 组件成悬空引用（`runMacro` 已用 toast 优雅兜底） |
| 持久化 | `SettingsRepo`/`MacroRepo`/`ProfileRepo` | 使用 `apply()` 异步写，极端情况进程被杀可能丢失最后一次写入 |

## 4. 验证

- `read_lints`：0 error（仅历史遗留 deprecation 警告）。
- `./gradlew testDebugUnitTest assembleDebug`：**BUILD SUCCESSFUL**（含既有 `ModelsTest`、`ControlModelsTest`、`DeviceClassifierTest` 全部通过）。

修复仅涉及 `ControlCanvas.kt` 与 `BluetoothManager.kt` 内部实现，未改变任何公开接口与 UI 结构，不影响既有功能。
