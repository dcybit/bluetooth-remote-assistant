# 蓝牙遥控助手 · Bluetooth Remote Assistant

一款纯黑简约风格的 Android 蓝牙遥控与串口调试应用，用于控制麦轮小车或普通轮式小车或其他蓝牙设备。
支持经典蓝牙 SPP 与多种 BLE 串口透传模块，并能在未知模块下自动识别可用的 GATT 特征。

- **包名**：`com.bluetooth.carremote`
- **当前版本**：v2.3.1（versionCode 10）
- **最低版本**：Android 8.0（API 26）
- **目标版本**：Android 16（API 36）
- **技术栈**：Kotlin + Jetpack Compose + Material 3 + DataStore
- **构建**：Gradle 8.14.7 · AGP 8.7.x · JDK toolchain 21

---

## 应用截图

<div align="center">
  <img width="270" height="600" alt="IMG_20261207_100220" src="https://github.com/user-attachments/assets/fd7a362d-35a7-4359-980a-92df44d8be5c" />
  <img width="270" height="600" alt="IMG_20261207_100333" src="https://github.com/user-attachments/assets/7c3e2937-4c8b-45b3-aeda-0ded3727bf59" />
</div>
<div align="center">
  <img width="270" height="600" alt="IMG_20261207_100027" src="https://github.com/user-attachments/assets/87126af2-b4fc-4617-98e3-baf41181f705" />
  <img width="270" height="600" alt="IMG_20261207_095927" src="https://github.com/user-attachments/assets/4e952312-5532-42a1-a472-d7d5cb4473f9" />
</div>
<div align="center">
  <img width="270" height="600" alt="Screenshot_20261207_092024" src="https://github.com/user-attachments/assets/943cd7c1-2727-43ee-ac90-3b0464e388a5" />
  <img width="270" height="600" alt="IMG_20261207_095759" src="https://github.com/user-attachments/assets/915af8d7-9cc1-4764-9694-91b84b9fe82c" />
</div>
<div align="center">
  <img width="600" height="270" alt="Screenshot_20261207_092052" src="https://github.com/user-attachments/assets/77b4b62f-d582-46b2-8e31-3a2ebd172b7a" />
  <img width="600" height="270" alt="Screenshot_20261207_092107" src="https://github.com/user-attachments/assets/edae1bef-cf8c-4851-813d-fc1d1f3594b2" />
</div>

## 功能特性

### 🔵 蓝牙连接
- 同时扫描经典蓝牙与 BLE 设备，显示设备类型、信号强度、配对状态与收藏标记
- 经典 SPP 连接（含 `createRfcommSocket` 反射回退，兼容部分国产模块）
- 支持 SPP 服务端模式（本机等待外部设备连入）
- 设备别名与 MAC 手动直连

### 📡 多模块适配

| 模块 / 协议 | 传输类型 | UUID |
| --- | --- | --- |
| HC-05 / HC-06 | 经典 SPP | `00001101-0000-1000-8000-00805F9B34FB` |
| HC-08 / HC-09 / JDY-31/33 / HM-10 / CC2541 / AT-09 | BLE | `FFE0` / `FFE1` |
| JDY-23/24 | BLE | `FFB0` / `FFB2` / `FFB3` |
| Nordic UART Service | BLE | `6E400001...` / `6E400002` / `6E400003` |
| 其他未知 BLE 模块 | BLE | 自动遍历服务，选取首个可写特征 + 首个可通知特征 |

在「设置 → 蓝牙模块」中可固定模块类型，或保持「自动识别」。也支持自定义 UUID。

### 🛠 串口调试
- 实时收发日志，带毫秒时间戳，区分发送 / 接收 / 系统消息，并统计 TX/RX 条数与字节数
- 快捷指令可增删改并持久化，一键发送；内置发送历史，可快速回填
- 支持循环发送（200ms / 500ms / 1s / 2s / 自定义间隔与次数）
- 批量脚本发送：每行一条指令，可设间隔

### 🎮 遥控器
- 遥控页按「竖屏模式 / 横屏模式」分组管理多套用户配置，默认竖屏
- 自定义编辑器：点击空白处添加组件，点击组件配置名称/指令/尺寸，左侧（竖屏）或顶部抽屉管理组件
- **8 种组件类型**：
  - 按钮（单击/长按持续发送，长按重复间隔可配）
  - 开关（开/关各一条指令）
  - 摇杆（360°，可固定/悬浮，可设死区与发送节流）
  - 横向摇杆（水平回中 -100↔100）
  - 竖向摇杆（垂直回中 -100↔100）
  - 横向拖动条（递增 0→100）
  - 竖向拖动条（递增 0→100）
  - 宏按钮（点击执行已录制宏）
- 遥控配置支持导入/导出 JSON，便于备份与分享

### 🕹 蓝牙手柄映射
- 系统蓝牙配对连接的手柄（Xbox/PS/Switch Pro/安卓通用）可直接作为遥控输入
- 支持绑定手柄按键（A/B/X/Y/L1/R1/L2/R2/DPAD/SELECT/START/摇杆按下键）
- 支持绑定手柄轴（左右摇杆 X/Y、左右扳机、方向键）
- 组件配置中可设置手柄角色：触发 / 切换 / 开 / 关 / 宏 / 正向 / 反向 / X轴 / Y轴 / 摇杆
- 摇杆类组件自动读取对应手柄轴值并发送模板指令


### 🎬 指令录制与宏
- 遥控页一键「宏录制」，操作任意组件时记录指令与时间间隔
- 「停止录制」后命名保存为宏，自动作为宏按钮添加到当前配置
- 已录制宏可在主页快速执行
- 宏步骤可编辑：调整各步指令与延时，添加/删除步骤

### 🌐 多语言
- 中文 / English 双语
- 设置中可切换，或跟随系统语言

### ⚙️ 其他能力
- **后台保活**：前台服务 + 持续通知，降低系统回收导致的断连概率
- **中文编码切换**：UTF-8 / GBK，收发两端需一致
- **自动更新**：设置中开启后，GitHub Release 出现新版本含 APK 时自动下载并提示安装
- **帮助页**：图标说明与 FAQ 排错

---

## 目录结构

```
app/src/main/java/com/bluetooth/carremote/
├── MainActivity.kt              # 应用入口（单 Activity + Compose 导航）
├── BluetoothCarApp.kt           # Application，初始化配置与蓝牙管理器
│
├── bluetooth/                   # 蓝牙核心层
│   ├── BluetoothManager.kt      # 编排：扫描、连接、状态机、数据通道
│   ├── ModuleProfile.kt         # 模块档案注册表（名称识别 + UUID 参数）
│   ├── DeviceClassifier.kt      # 设备识别器（名称/系统类型/历史/预设）
│   ├── Transport.kt             # 统一传输抽象（接口 + 回调）
│   ├── TransportFactory.kt     # 传输工厂（按设备类型创建 Classic/BLE）
│   ├── ClassicTransport.kt      # 经典蓝牙 SPP 传输
│   ├── ClassicServerTransport.kt# SPP 服务端传输
│   ├── BleTransport.kt          # BLE 传输（MTU 分片、通知、写队列）
│   └── BleUuidResolver.kt       # BLE 服务/特征解析与通用兜底
│
├── data/                        # 数据层（DataStore 持久化 + 枚举/模型）
│   ├── Models.kt                # 核心数据模型（遥控组件、配置等）
│   ├── ControlModels.kt         # 组件模型（Button/Joystick/Slider/Macro 等）
│   ├── GamepadModels.kt         # 手柄按键/轴/角色枚举与绑定模型
│   ├── ComponentCommand.kt      # 指令模板与占位符解析
│   ├── L10n.kt                  # 中/英双语字典
│   ├── SettingsRepo.kt          # 设置持久化
│   ├── ProfileRepo.kt           # 遥控配置持久化
│   ├── MacroRepo.kt             # 宏（录制指令）持久化
│   ├── LogFileRepo.kt           # 日志文件保存
│   └── UpdateRepository.kt      # GitHub Release 更新检测与下载
│
├── gamepad/
│   └── GamepadManager.kt        # 手柄输入事件分发与轴值处理
│
├── service/
│   └── ConnectionService.kt     # 前台服务（后台保活）
│
├── viewmodel/                   # 状态管理层
│   ├── BluetoothViewModel.kt    # 蓝牙状态
│   ├── RemoteViewModel.kt       # 遥控配置与组件状态
│   ├── SettingsViewModel.kt    # 设置状态
│   └── DebugConsole.kt          # 调试页日志与输入状态
│
└── ui/                          # Compose 界面层
    ├── Navigation.kt            # 底部导航
    ├── UiState.kt               # 全局 UI 状态聚合
    ├── common/Components.kt     # 公共 Compose 组件
    ├── home/HomeScreen.kt      # 主页
    ├── remote/                 # 遥控页与画布
    │   ├── RemoteScreen.kt
    │   └── ControlCanvas.kt
    ├── devices/DevicesScreen.kt # 蓝牙设备列表
    ├── debug/DebugScreen.kt     # 串口调试
    ├── settings/SettingsScreen.kt# 设置
    ├── help/HelpScreen.kt      # 帮助页
    ├── wave/WaveScreen.kt      # 实时波形页
    └── theme/Theme.kt          # 纯黑主题 + 类型排版
```

---

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` | Android 12+ 扫描与连接蓝牙设备 |
| `BLUETOOTH` / `BLUETOOTH_ADMIN` | Android 11 及以下的经典蓝牙操作 |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Android 11 及以下 BLE 扫描所需 |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_CONNECTED_DEVICE` | 后台保活，降低断连概率 |
| `POST_NOTIFICATIONS` | 前台服务通知（Android 13+） |
| `REQUEST_INSTALL_PACKAGES` | 应用内下载安装 APK 更新 |
| `INTERNET` | GitHub Release 更新检测 |

---

## 下载安装

前往 [Releases](https://github.com/dcybit/bluetooth-remote-assistant/releases) 下载最新 APK 安装。

仓库 CI 会在每次推送到 main 分支时自动构建 release APK 并发布到 `auto` tag，供应用内自动更新下载。

首次使用需授予「附近的设备」（Android 12+）或「位置信息」（Android 11 及以下）权限，并开启手机蓝牙。

---

## 编译

### 环境要求
- **JDK 17+**（项目 Gradle toolchain 自动下载 JDK 21）
- Android SDK Platform 36、Build-Tools 34.0.0 及以上
- Gradle 8.14.7（随仓库自带 Wrapper）

### 配置 SDK 路径
在项目根目录创建 `local.properties`：

```properties
sdk.dir=D\:\\env\\Android\\Sdk
```

### 构建命令

```bash
# 调试包
./gradlew assembleDebug

# 发布包（debug 密钥签名，可直接安装测试）
./gradlew assembleRelease

# 单元测试
./gradlew testDebugUnitTest --no-build-cache
```

> 建议加 `--no-build-cache`：全局 Gradle 构建缓存可能残留与当前源码不一致的陈旧产物。

产物输出：
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

### 签名说明
`app/build.gradle.kts` 使用仓库内置的固定签名 `keystore/bluetooth-remote-assistant.jks`（别名 `bluetoothremote`）同时签名 debug 与 release 变体，保证本地、CI 与不同机器构建出的 APK 签名一致，可直接覆盖安装与在线升级，避免“签名冲突”。

正式分发时建议改用自有 keystore 或 CI 密钥托管（GitHub Secret），并在 `app/build.gradle.kts` 的 `signingConfigs` 中替换 `storeFile` / `storePassword` / `keyAlias` / `keyPassword`。

---

## 测试

当前单元测试覆盖：
- `DeviceClassifierTest` — 设备类型识别逻辑
- `ModelsTest` — 数据模型序列化
- `ControlModelsTest` — 遥控组件模型与指令模板解析
- `GamepadAxisMathTest` / `ContinuousSendGateTest` — 手柄轴死区、回中与节流逻辑

运行：
```bash
./gradlew testDebugUnitTest --no-build-cache
```

---

## 辅助工具

`tools/com7_listener.py` — 用于在电脑侧监听 HC-05 UART 数据（COM7，9600 波特），调试时验证手机发出的指令是否正确到达模块。

```bash
pip install pyserial
python tools/com7_listener.py
```

---

## 许可

本项目基于 [MIT License](LICENSE) 开源，可自由使用、修改与分发，请保留原始版权声明。
