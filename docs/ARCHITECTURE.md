# 架构说明

> 本文梳理 Bluetooth Remote Assistant 的整体架构、模块划分、数据流与依赖关系，并说明蓝牙核心层的设计。

## 1. 项目概述

一款纯黑简约风格的 Android 蓝牙遥控与串口调试应用，用于控制麦轮小车或普通轮式小车。核心能力是
**同时兼容经典蓝牙 SPP（HC-05/HC-06）与多种 BLE 串口透传模块（HM-10/JDY-31B/HC-08/Nordic UART 等）**，
并在此基础上提供串口调试、可配置遥控器、宏录制等功能。

- 包名：`com.bluetooth.carremote`
- 技术栈：Kotlin + Jetpack Compose + Material 3
- 最低版本：Android 8.0（API 26），目标版本：Android 16（API 36）
- 构建：Gradle 8.14.7 / AGP 8.7.3 / Kotlin 2.0.21

## 2. 分层架构与模块划分

应用采用经典 MVVM + 分层架构，自顶向下分为四层：

```
ui/          Compose 界面层（按页面划分，持有 ViewModel 状态）
viewmodel/   状态管理层（ViewModel + 进程级单例控制台）
data/        数据层（模型、持久化、更新检查）
bluetooth/   蓝牙核心层（传输抽象、识别、连接编排）
```

### 2.1 `ui/` 界面层

| 目录 | 职责 |
| --- | --- |
| `Navigation.kt` | 底部导航（主页/遥控/蓝牙/调试/设置/帮助/波形） |
| `home/` | 主页：连接状态、功能入口、宏快捷执行 |
| `remote/` | 遥控器：竖屏/横屏配置、自定义组件编辑器、宏录制 |
| `devices/` | 设备扫描、配对状态、手动 MAC 直连、收藏/别名 |
| `debug/` | 串口调试：AT 指令收发、日志、HEX、循环发送 |
| `settings/` | 模块类型、换行符、编码、摇杆模板、宏管理 |
| `wave/` | 波形显示（消费 `rawData` 字节流） |
| `common/`、`theme/` | 公共组件与纯黑主题 |

### 2.2 `viewmodel/` 状态管理层

| 类 | 职责 |
| --- | --- |
| `BluetoothViewModel` | 桥接 `BluetoothManager`，向设备页暴露设备/扫描/连接状态 |
| `RemoteViewModel` | 遥控指令发送、组件映射、宏录制 |
| `SettingsViewModel` | 设置项读写 |
| `DebugConsole` | **进程级单例**，串口日志/计数/发送历史，消费 `rawData` 做字节级分帧 |

### 2.3 `data/` 数据层

| 文件 | 职责 |
| --- | --- |
| `Models.kt` | 数据模型：`TransportType`、`BleDeviceInfo`、`ConnectionState`、`Macro`、`DpadConfig` 等 |
| `ControlModels.kt` | 遥控组件模型（`ControlComponent`、`RemoteProfile`） |
| `SettingsRepo` | 全局设置（SharedPreferences + StateFlow 响应式暴露） |
| `ProfileRepo` / `MacroRepo` | 遥控配置与宏的持久化 |
| `LogFileRepo` | 日志文件导出 |
| `UpdateRepository` / `UpdateManager` | GitHub 更新检查与 APK 下载安装 |
| `L10n.kt` | 中英文案 |

### 2.4 `bluetooth/` 蓝牙核心层（重构后）

| 文件 | 职责 |
| --- | --- |
| `Transport.kt` | **统一传输抽象**：`Transport` 接口 + `TransportCallback` 回调 |
| `ModuleProfile.kt` | **模块档案注册表** `ModuleRegistry`：统一描述已知模块的名称特征与连接参数 |
| `DeviceClassifier.kt` | **设备识别器**：名称/系统类型/历史/预设 → 传输类型 |
| `TransportFactory.kt` | **传输工厂**：按类型创建 `Transport` 实例 |
| `BluetoothManager.kt` | **编排层**：扫描、连接状态机、跨类型回退、自动重连、数据通道 |
| `ClassicTransport.kt` | 经典 SPP 传输（HC-05/HC-06） |
| `ClassicServerTransport.kt` | SPP 服务端（手机作为串口服务端） |
| `BleTransport.kt` | BLE 传输（服务发现、MTU 分片、通知、写队列） |
| `BleUuidResolver.kt` | BLE 服务/特征解析（复用 `ModuleRegistry`） |

## 3. 蓝牙核心层设计

### 3.1 统一连接抽象（`Transport`）

经典与 BLE 统一实现同一接口，向上层屏蔽底层差异：

```
Transport
├── type: TransportType       // 当前通道类型（用于回退判断）
├── connect(address)
├── disconnect()
├── write(data): Boolean
└── close()

TransportCallback
├── onState(state, msg)      // CONNECTING → CONNECTED / FAILED / DISCONNECTED
└── onData(data)             // 原始字节
```

**生命周期约定**：连接建立失败只上报 `FAILED`；已连接后断开上报 `DISCONNECTED`（用于区分
「失败」与「掉线」，避免把掉线误判为需要跨类型回退的失败）。

### 3.2 模块档案注册表（`ModuleRegistry`）

把「名称识别」与「BLE UUID 解析」收敛到同一个 `ModuleProfile` 列表，避免两处规则漂移：

```kotlin
data class ModuleProfile(
    val id, val displayName, val transport,
    val nameTokens: List<String>,        // 名称关键词（忽略大小写）
    val classicSppUuid: UUID?,           // 经典模块
    val bleService / bleWrite / bleNotify // BLE 模块
)
```

覆盖模块：

| 模块 | 类型 | 识别关键词 | UUID |
| --- | --- | --- | --- |
| HC-05 / HC-06 / 通用 SPP | 经典 | `HC-05`、`HC-06`、`SPP`、`OBD`… | `00001101-...` |
| HM-10 / CC2541 / AT-09 | BLE | `HM-10`、`CC2541`、`AT-09`… | `FFE0/FFE1` |
| HC-08 | BLE | `HC-08` | `FFE0/FFE1` |
| **JDY-31 / 31B / 33** | BLE | `JDY-31B`、`JDY-31`、`JDY-33`、`JDY` | `FFE0/FFE1` |
| JDY-23 / 24 | BLE | `JDY-23`、`JDY-24` | `FFB0/FFB2/FFB3` |
| Nordic UART | BLE | `NUS`、`UART`、`NORDIC` | `6E400001...` |
| MLT-BT05 | BLE | `MLT-BT05`、`BT05` | `FFE0/FFE1` |
| 未知 BLE | BLE | `BLE`、`HM-11` | 通用兜底 |

### 3.3 设备识别（`DeviceClassifier`）

识别优先级（从高到低）：

1. **用户预设**（设置页固定模块类型）
2. **名称关键词**（强信号，命中即锁定传输类型，禁止跨类型回退）
3. **系统设备类型**（`CLASSIC` 直接采用；`LE/BLE` 可能被双模模块误报，交下一步）
4. **历史成功记录**（`SettingsRepo.transportHint`）
5. **兜底**：返回系统类型

关键决策——**名称强信号 `byName`**：当名称明确指向经典（HC-05）或 BLE（HM-10）时，禁止跨类型回退，
避免经典模块误连到「伪 BLE GATT」（HC-05 会接受 GATT 连接但发不出数据）。

### 3.4 连接状态机与编排（`BluetoothManager`）

`BluetoothManager` 只做编排，具体通道由 `TransportFactory` 创建：

```
连接请求 connect/connectByAddress
   └─ startConnect → DeviceClassifier.classify
        ├─ CLASSIC → TransportFactory.create(CLASSIC) → ClassicTransport
        └─ BLE     → TransportFactory.create(BLE)     → BleTransport

失败回退（仅手动连接、非强制类型、允许跨类型时）：
   BLE 失败 → 经典 SPP；经典失败 → BLE（各回退一次）

断开自动重连：2/4/8/16/30s 指数退避，仅按历史成功类型重试（不跨类型）
```

状态流转：`DISCONNECTED ↔ CONNECTING ↔ CONNECTED`，`CONNECTING → FAILED`，`CONNECTED → DISCONNECTED`。

### 3.5 数据收发通道

- **下行（发送）**：`BluetoothManager.send / sendRaw` → 当前 `Transport.write`。
  - 经典：同步写入 socket 输出流。
  - BLE：入队 → 按 MTU 分片 → 串行 `writeCharacteristic`（回调驱动出队）。
- **上行（接收）**：`Transport.onData` → `BluetoothManager.rawData`（`SharedFlow<ByteArray>`）。
  - `DebugConsole` 订阅 `rawData`，做字节级分帧（`\n` 换行、无换行模块空闲刷新、GBK/UTF-8 解码）。
  - `WaveScreen` 订阅 `rawData` 绘制波形。

> 统一以 `rawData`（字节流）作为唯一上行通道，分帧/解码下沉到消费方，避免在管理器层按字符串
> 分帧导致多字节 UTF-8 字符被切片乱码。

## 4. 数据流

### 4.1 连接流

```
用户点击设备 → BluetoothViewModel.connect → BluetoothManager.startConnect
   → DeviceClassifier（预设/名称/类型/历史）→ TransportFactory → Transport.connect
   → TransportCallback.onState → BluetoothManager.state (StateFlow)
   → HomeScreen / DevicesScreen 等 collectAsState 刷新 UI
```

### 4.2 数据收发流

```
发送：DebugScreen/RemoteScreen → ViewModel → BluetoothManager.send/sendRaw → Transport.write
接收：Transport.onData → BluetoothManager.rawData (SharedFlow)
   → DebugConsole.feed（分帧/解码/统计/日志）
   → WaveScreen（波形）
```

### 4.3 设置流

```
SettingsScreen → SettingsViewModel → SettingsRepo（SharedPreferences + StateFlow）
   → 被 BluetoothManager（换行符/编码/预设）、DebugConsole（HEX/快捷指令）等读取
```

## 5. 依赖关系

```
ui 层  ──依赖──▶ viewmodel 层 ──依赖──▶ bluetooth 层 / data 层
                                      │
                                      └──▶ data 层（SettingsRepo、Models）
```

- UI 层通过 ViewModel 访问 `BluetoothManager`，仅少数页面（`HomeScreen`、`WaveScreen`）直接引用
  `BluetoothManager` 的 `StateFlow`/`SharedFlow`。
- `bluetooth` 层依赖 `data` 层的 `SettingsRepo`、`Models`（`TransportType`/`ConnectionState`/`BleDeviceInfo`）。
- `DebugConsole` 是进程级单例，横跨 `viewmodel` 与 `bluetooth`/`data`，保证切换页签/旋转屏幕时
  日志与计数不丢失。
- 蓝牙核心层无 UI 依赖（`ModuleRegistry`/`DeviceClassifier` 为纯逻辑，可独立单元测试）。

## 6. 可扩展性

- **新增蓝牙模块**：在 `ModuleRegistry.PROFILES` 增加一条 `ModuleProfile`（名称关键词 + UUID）即可，
  识别与 BLE 解析自动生效。
- **新增传输方式**：实现 `Transport` 接口，并在 `TransportFactory.create` 增加分支。
- **串口调试/遥控扩展**：均通过统一的 `send/sendRaw` 与 `rawData` 通道，无需感知底层是经典还是 BLE。
