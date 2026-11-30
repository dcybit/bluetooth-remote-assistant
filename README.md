# 蓝牙遥控车 (BluetoothCarRemote)

一款纯黑简约风格的 Android 蓝牙遥控与串口调试应用，用于控制麦轮小车或普通轮式小车。
支持经典蓝牙 SPP 与多种 BLE 串口透传模块，并能在未知模块下自动识别可用的 GATT 特征。

- 包名：`com.bluetooth.carremote`
- 最低版本：Android 8.0（API 26）
- 目标版本：Android 16（API 36）
- 技术栈：Kotlin + Jetpack Compose + Material 3

## 功能特性

### 蓝牙连接
- 同时扫描经典蓝牙与 BLE 设备，显示设备类型、信号强度与配对状态
- 经典 SPP 连接（含 `createRfcommSocket` 反射回退，兼容部分国产模块）
- BLE 连接自动发现服务，按 MTU 自动分片写入，自动启用通知
- 类型未知时先尝试 BLE，失败后自动回退到经典 SPP
- Android 12+ 蓝牙权限与低版本定位权限均已适配

### 多模块适配
| 模块 / 协议 | 传输类型 | UUID |
| --- | --- | --- |
| HC-05 / HC-06 | 经典 SPP | `00001101-0000-1000-8000-00805F9B34FB` |
| HM-10 / CC2541 / AT-09 / HC-08 / JDY-31/33 | BLE | `FFE0` / `FFE1` |
| JDY-23/24 | BLE | `FFB0` / `FFB2` / `FFB3` |
| Nordic UART Service | BLE | `6E400001...` / `6E400002` / `6E400003` |
| 其他未知 BLE 模块 | BLE | 自动遍历服务，选取首个可写特征 + 首个可通知特征 |

在「设置 → 蓝牙模块」中可固定模块类型，或保持「自动识别」。

### 串口调试
- 实时收发日志，区分发送 / 接收 / 系统消息
- 常用 AT 指令一键发送（`AT`、`AT+NAME?`、`AT+BAUD?`、`AT+PSWD?`、`AT+RESET` 等）
- 支持自定义内容发送，换行符可选 `无` / `\n` / `\r` / `\r\n`

### 遥控器
- **摇杆模式**：双虚拟摇杆，输出范围 -100 ~ 100，可配置死区与发送频率
- **按键模式**：两组十字键（上/下/左/右/中），长按任意按键即可编辑该键指令
- 指令模板支持 `{x}`、`{y}` 占位符，例如 `J1,{x},{y}`
- 顶部「额外按钮」区域可展开，点击即发送指令或执行宏

### 指令录制与宏
- 一键「开始录制」，操作遥控按键时自动记录指令内容与时间间隔
- 「停止」后命名保存为宏，并自动生成一个可执行的额外按钮
- 宏可在主页、遥控页额外按钮区回放，也可在设置页重命名或删除

## 界面结构

| 页面 | 说明 |
| --- | --- |
| 主页 | 连接状态、功能入口、已录制的宏快捷执行、设置入口 |
| 遥控 | 摇杆 / 按键双模式、额外按钮、录制控制 |
| 蓝牙 | 设备扫描、配对状态、连接与断开 |
| 调试 | AT 指令收发、日志、快捷指令 |
| 设置 | 模块类型、换行符、摇杆模板与死区、按键映射、额外按钮、宏管理 |

## 下载安装

前往 [Releases](https://github.com/dcybit/bluetooth-car-remote/releases) 下载最新 APK 安装。

首次使用需授予「附近的设备」（Android 12+）或「位置信息」（Android 11 及以下）权限，并开启手机蓝牙。

## 编译

### 环境要求
- JDK 17（Android Gradle Plugin 8.7.x 不支持 JDK 21+ 的完整构建链）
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

# 发布包
./gradlew assembleRelease
```

产物输出：
- `app/build/outputs/apk/debug/app-debug.apk`
- `app/build/outputs/apk/release/app-release.apk`

### 签名说明
`app/build.gradle.kts` 中 release 变体当前使用 `debug` 密钥签名，便于直接安装测试：

```kotlin
signingConfig = signingConfigs.getByName("debug")
```

正式分发前请替换为自有 keystore，并移除上述配置。

## 项目结构

```
app/src/main/java/com/bluetooth/carremote/
├── MainActivity.kt          # 应用入口
├── BluetoothCarApp.kt       # Application，初始化配置与蓝牙管理器
├── bluetooth/               # 蓝牙核心层
│   ├── BluetoothManager.kt  # 扫描、连接、收发、状态统一管理
│   ├── ClassicTransport.kt  # 经典蓝牙 SPP 传输
│   ├── BleTransport.kt      # BLE 传输（MTU 分片、通知、写队列）
│   ├── BleUuidResolver.kt   # 多模块 UUID 解析与通用兜底
│   └── Transport.kt         # 传输层接口
├── data/                    # 数据层
│   ├── Models.kt            # 数据模型
│   ├── SettingsRepo.kt      # 设置持久化
│   └── MacroRepo.kt         # 宏（录制指令）持久化
├── viewmodel/               # 状态管理层
└── ui/                      # Compose 界面层
    ├── Navigation.kt        # 底部导航
    ├── home/                # 主页
    ├── remote/              # 遥控器与虚拟摇杆
    ├── devices/             # 蓝牙设备列表
    ├── debug/               # 串口调试
    ├── settings/            # 设置
    ├── common/              # 公共组件
    └── theme/               # 纯黑主题
```

## 权限说明

| 权限 | 用途 |
| --- | --- |
| `BLUETOOTH_SCAN` / `BLUETOOTH_CONNECT` | Android 12+ 扫描与连接蓝牙设备 |
| `BLUETOOTH` / `BLUETOOTH_ADMIN` | Android 11 及以下的经典蓝牙操作 |
| `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` | Android 11 及以下 BLE 扫描所需 |

## 使用流程

1. 打开手机蓝牙，进入「蓝牙」页点击「扫描」
2. 在设备列表中点击目标模块完成连接（连接成功后显示绿色状态）
3. 在「调试」页发送 AT 指令验证通讯，或在「遥控」页开始操作
4. 如需固定动作序列，使用「开始录制」→ 操作按键 → 「停止」保存为宏
5. 录制生成的额外按钮会在遥控页顶部展开区中，点击即可回放

## 许可

本项目基于 [MIT License](LICENSE) 开源，可自由使用、修改与分发，请保留原始版权声明。
