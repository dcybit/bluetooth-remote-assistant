# Bluetooth Remote Assistant 代码审查与修复报告

- 审查范围：`app/src` 全部 Kotlin 源码（44 个文件）、`AndroidManifest.xml`、Gradle 构建脚本与资源配置
- 审查方式：核心逻辑逐文件精读 + UI 大文件交叉核对（Data / ViewModel / Bluetooth / Gamepad 层与 Compose 界面）
- 修复结果：修复高/中/低危问题共 29 处，单元测试 29/29 通过，`assembleRelease` 构建成功

---

## 一、问题清单与修复说明

### 🔴 高危（会导致错误行为 / 状态错乱）

| # | 文件 | 问题 | 修复 |
|---|------|------|------|
| 1 | `DevicesScreen.kt` | `btEnabled = remember { vm.isBluetoothEnabled() }` 只在首次组合读取一次，蓝牙开关变化后「蓝牙未开启」提示永久过期 | 在 `BluetoothManager` 新增 `bluetoothEnabled` StateFlow 并注册 `ACTION_STATE_CHANGED` 广播，界面改为 `collectAsState()` 响应式读取 |
| 2 | `DevicesScreen.kt` | `isCurrent` 只判断「是否已连接」而**不比较设备地址**，连上任意设备后所有条目都被高亮为当前设备 | 新增 `BluetoothManager.connectedAddress` StateFlow，改为 `dev.address == connectedAddress` 精确匹配 |
| 3 | `RemoteScreen.kt` | 空录制（无步骤）时，`stopRecording` 提前返回但仍用 `MacroRepo.macros.lastOrNull()?.id` 取到**上一个已存在的宏**，导致新建的宏按钮绑定到错误宏 | `RemoteViewModel.stopRecording` 改为返回新创建的 `Macro?`，界面仅在有返回值时用其 id 创建宏按钮 |

### 🟠 中危（功能缺陷 / 潜在崩溃 / 线程问题）

| # | 文件 | 问题 | 修复 |
|---|------|------|------|
| 4 | `ControlCanvas.kt` | 编辑模式拖动闭包用 `pointerInput(c.id)` 捕获旧 `compSize/canvasW/canvasH`，改尺寸后拖动归一化坐标错误 | 改用 `rememberUpdatedState` 持有最新画布与组件尺寸 |
| 5 | `ControlCanvas.kt` | 回中摇杆 `LaunchedEffect` 未把 `dragging` 纳入 key，松手后手柄位置不恢复 | key 加入 `dragging`，松手后重新对齐手柄值 |
| 6 | `ControlCanvas.kt` | 摇杆手柄输入在手指拖动时直接覆盖把手位置，与触摸冲突 | 新增 `dragging` 状态，拖动期间忽略手柄值 |
| 7 | `RemoteScreen.kt` | 离开控制页不取消录制，录制状态跨页面残留 | `ControlPage` 的 `DisposableEffect.onDispose` 同时调用 `cancelRecording()` |
| 8 | `DevicesScreen.kt` | `enableBtLauncher` 开启蓝牙后不再继续权限检查/扫描，流程中断；权限被拒无提示 | 抽出 `startScanIfReady()`，开启蓝牙/授权后统一续走流程；拒绝授权时 Toast 提示 |
| 9 | `DebugScreen.kt` | 文件选择回调在**主线程**读取文件且无大小上限，大文件导致 ANR/OOM | 移到 `Dispatchers.IO`，并加 5MB 上限 |
| 10 | `DebugScreen.kt` | 保存日志在**主线程**做磁盘写入 | 移到 `Dispatchers.IO`，`startActivity` 用 `runCatching` 兜底 |
| 11 | `DebugScreen.kt` | 循环间隔未做范围约束，出现「持久化 50ms 但按 10ms 循环」的不一致 | 与 `SettingsRepo` 对齐 `coerceIn(50, 3600000)` |
| 12 | `DebugScreen.kt` | `loopDraft/timesDraft` 用无 key 的 `remember`，重开对话框显示旧值 | 改为 `remember(showLoopDialog)` |
| 13 | `SettingsScreen.kt` | `downloadUpdate` 在 IO 线程内 `startActivity` 安装 APK（后台线程启动 Activity 不可靠） | 下载留 IO 线程，`install`（含 startActivity）回到主线程 |
| 14 | `SettingsScreen.kt` | 直接开启自定义 UUID 时不校验格式，空/非法 UUID 会使 BLE 连接失效 | 新增 `isValidUuid`（支持 4 位十六进制或完整 UUID），开启/保存前校验并 Toast |
| 15 | `SettingsScreen.kt` | 重命名宏对话框 `remember` 未按 `m.id` 区分，切换宏时残留旧名称 | 改为 `remember(m.id)` |
| 16 | `ClassicTransport.kt` | `socket.connect()` 阻塞无法被打断，超时后底层线程泄漏 | 超时时 `socket.close()` 使 `connect()` 抛异常退出，释放线程 |
| 17 | `Service/App` | `ConnectionService.start` 后台启动前台服务可能抛 `ForegroundServiceStartNotAllowedException` 崩溃 | `BluetoothCarApp` / `SettingsScreen` 均用 `runCatching` 兜底 |

### 🟡 低危（健壮性 / 状态一致性 / 性能）

| # | 文件 | 问题 | 修复 |
|---|------|------|------|
| 18 | `RemoteScreen.kt` | 宏保存对话框「取消」不停止录制 | 取消按钮调用 `cancelRecording()` |
| 19 | `ControlCanvas.kt` | 按钮空指令时仍进入 `while(isActive) delay` 空转 | 空指令直接 `return@LaunchedEffect` |
| 20 | `ControlCanvas.kt` | `RuntimeJoystick.lastSend` 未按组件隔离，组件重排时节流时间戳复用 | 改为 `remember(c.id)` |
| 21 | `ControlCanvas.kt` | 组件列表未用 `key(c.id)`，组合身份按位置复用导致状态泄漏 | 为每个组件包裹 `key(c.id)` |
| 22 | `DevicesScreen.kt` | `isServerMode()` 非响应式读取 | 新增 `serverMode` StateFlow 供界面观察 |
| 23 | `LogFileRepo.kt` | 日志文件名精确到秒，同秒保存互相覆盖 | 时间戳加毫秒 `-SSS` |
| 24 | `Joystick.kt` | `maxR` 无下限保护，极小尺寸可能除零 | `coerceAtLeast(1f)` |
| 25 | `DebugScreen.kt` | 脚本间隔允许负数被静默当作无间隔 | `coerceAtLeast(0L)` |
| 26 | `UpdateRepository.kt` | 自动更新未授权「安装未知应用」时也把版本标记为「已见」，之后不再提示 | `install` 改为返回是否真正拉起安装器，仅在成功后标记已见 |
| 27 | `Joystick.kt` | 独立摇杆组件为死代码（控制页已用 `RuntimeJoystick`），且拖动起点处理有缺陷 | 删除整个文件，消除死代码 |
| 28 | `DebugScreen.kt` | 自动滚动 `LaunchedEffect` 未把搜索词纳入 key，闭包可能引用过期列表 | key 加入 `keyword` |
| 29 | `README.md` | JDK 要求说明与构建配置（toolchain 21）不一致 | 修正为「JDK 17 及以上」，并补充 `--no-build-cache` 可复现构建指引 |

### 构建 / 可复现性说明

- 环境 JDK 为 21，`build.gradle.kts` 的 `jvmToolchain(21)` / `java.toolchain(21)` 与之匹配，但 `README.md` 仍写着「JDK 17」，已属过期说明。
- **关键发现**：全局 Gradle 构建缓存中存在与当前源码不一致的陈旧产物（导致 `ControlModelsTest` 首次出现 `NoSuchMethodError`）。为保证可复现构建，应使用 `--no-build-cache`（或先 `clean`）构建。

---

## 二、测试与构建结果

```bash
# 干净构建 + 单元测试（禁用构建缓存以规避陈旧产物）
./gradlew.bat clean testDebugUnitTest --no-build-cache --rerun-tasks
# => 29 个测试全部通过

# 发布包构建
./gradlew.bat assembleRelease --no-build-cache
# => BUILD SUCCESSFUL
```

产物：`app/build/outputs/apk/release/app-release.apk`（约 11.8 MB，debug 密钥签名，便于直接安装）。

---

## 三、仍需人工关注的事项（未改动，避免扩大范围）

1. `BleTransport.processNext`：`writeCharacteristic` 返回 true 但 `onCharacteristicWrite` 不回调时写队列会停摆。属 BLE 协议层固有限制（连接断开时会触发 `onConnectionStateChange` 收尾），若需更激进的处理可加写超时看门狗，但需在真机上验证避免重复写入。
2. 仓库根目录存在未跟踪的调试脚本 `tools/com7_listener.py`（非应用源码），如属有意保留的工具可自行决定是否纳入版本管理。
