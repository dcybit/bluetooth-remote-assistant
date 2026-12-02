# Bluetooth Remote Assistant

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
- 传输类型识别：设备名关键词（HC-05/HM-10/JDY…）+ 上次成功记录 + 设备类型 三级判定，双模设备不再直接判为 BLE
- 自动模式双向回退：BLE 失败转经典 SPP，经典失败转 BLE
- 设备列表稳定排序（已配对 → 名称 → 地址），扫描过程中不再因 RSSI 变化反复跳动
- Android 12+ 蓝牙权限与低版本定位权限均已适配

### 多模块适配
| 模块 / 协议 | 传输类型 | UUID |
| --- | --- | --- |
| HC-05 / HC-06 | 经典 SPP | `00001101-0000-1000-8000-00805F9B34FB` |
| HM-10 / CC2541 / AT-09 / HC-08 / JDY-31/31B/33 | BLE | `FFE0` / `FFE1` |
| JDY-23/24 | BLE | `FFB0` / `FFB2` / `FFB3` |
| Nordic UART Service | BLE | `6E400001...` / `6E400002` / `6E400003` |
| 其他未知 BLE 模块 | BLE | 自动遍历服务，选取首个可写特征 + 首个可通知特征 |

在「设置 → 蓝牙模块」中可固定模块类型，或保持「自动识别」。

### 串口调试
- 实时收发日志，带毫秒时间戳，区分发送 / 接收 / 系统消息，并统计 TX/RX 条数与字节数
- 支持按「全部 / 发送 / 接收 / 系统」筛选，点击任意日志行即可复制，一键复制全部或分享日志
- 十六进制显示可对历史记录即时切换；十六进制发送支持 `41 54 0D 0A`、`0x41,0x54` 等写法并校验格式
- 自动滚动跟随可在上滑查看历史时暂停，回到底部或点「最新」自动恢复
- 无换行结尾的透传模块（部分 BLE）会在空闲后自动刷新，避免数据一直不显示
- 快捷指令可增删改并持久化，一键发送；内置发送历史，可快速回填
- 支持循环发送（200ms / 500ms / 1s / 2s），换行符可选 `无` / `\n` / `\r` / `\r\n`
- 切换页签或旋转屏幕时日志与控制台状态不丢失

### 遥控器
- 遥控页按「竖屏模式 / 横屏模式」分组管理多套用户配置，默认竖屏
- 竖屏模式显示底部导航栏；横屏模式为沉浸式全屏（自动横屏、隐藏导航栏与系统栏）
- 内置 4 套默认配置（竖屏/横屏 × 双摇杆/十字按键），可复制自定义
- 自定义编辑器：点击空白处添加组件，点击组件配置名称/指令/尺寸，左侧（竖屏）或顶部抽屉管理组件
- 组件类型：按钮（单击/长按）、开关（开/关指令）、摇杆（360°）、拖动条（横/竖，0~100）、横向摇杆（水平/垂直回中）
- 指令模板支持占位符：摇杆 `{x}`/`{y}`（-100~100），拖动条 `{v}`（0~100）

### 指令录制与宏
- 遥控页一键「宏录制」，操作任意组件时记录指令与时间间隔
- 「停止录制」后命名保存为宏，可在主页快速回放

## 界面结构

| 页面 | 说明 |
| --- | --- |
| 主页 | 连接状态、功能入口、已录制的宏快捷执行、设置入口 |
| 遥控 | 竖屏/横屏配置列表、自定义组件编辑器、宏录制 |
| 蓝牙 | 设备扫描、配对状态、连接与断开 |
| 调试 | AT 指令收发、日志、快捷指令 |
| 设置 | 模块类型、换行符、摇杆模板与死区、按键映射、额外按钮、宏管理 |

## 下载安装

前往 [Releases](https://github.com/dcybit/bluetooth-remote-assistant/releases) 下载最新 APK 安装。

首次使用需授予「附近的设备」（Android 12+）或「位置信息」（Android 11 及以下）权限，并开启手机蓝牙。

## 编译

### 环境要求
- JDK 17 及以上（项目 toolchain 配置为 JDK 21，已用 JDK 21 验证构建；AGP 8.7.x 要求 JDK 17+）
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

> 为保证可复现构建，建议加 `--no-build-cache`（全局 Gradle 构建缓存可能残留与当前源码
> 不一致的陈旧产物，极端情况下会导致单测出现 `NoSuchMethodError`）：
> ```bash
> ./gradlew clean testDebugUnitTest --no-build-cache
> ./gradlew assembleRelease --no-build-cache
> ```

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
│   ├── BluetoothManager.kt  # 编排：扫描、连接、状态机、数据通道
│   ├── ModuleProfile.kt     # 模块档案注册表（名称识别 + UUID 参数）
│   ├── DeviceClassifier.kt  # 设备识别器（名称/系统类型/历史/预设）
│   ├── Transport.kt         # 统一传输抽象（接口 + 回调）
│   ├── TransportFactory.kt  # 传输工厂
│   ├── ClassicTransport.kt  # 经典蓝牙 SPP 传输
│   ├── ClassicServerTransport.kt # SPP 服务端
│   ├── BleTransport.kt      # BLE 传输（MTU 分片、通知、写队列）
│   └── BleUuidResolver.kt   # BLE 服务/特征解析与通用兜底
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
