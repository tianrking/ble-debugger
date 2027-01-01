<div align="center">

<img src="docs/ble_debugger_logo.png" alt="BLE Debugger Logo" width="128" />

# BLE Debugger

**Android 原生 BLE 5.0 & 经典蓝牙协议分析仪、60fps 示波器与 GATT 调试工作台**

<p>
  <a href="README.md">English</a> &nbsp;|&nbsp; <strong>简体中文</strong>
</p>

<p>
  <img src="https://img.shields.io/badge/Platform-Android%208.0%E2%80%9315-30D158?style=flat-square&logo=android&logoColor=white" alt="Android 8.0–15" />
  <img src="https://img.shields.io/badge/Kotlin-2.1.0-7F52FF?style=flat-square&logo=kotlin&logoColor=white" alt="Kotlin 2.1.0" />
  <img src="https://img.shields.io/badge/UI-Jetpack%20Compose%20M3-2997FF?style=flat-square&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose M3" />
  <img src="https://img.shields.io/badge/Package-eu.w0x7ce.bledebugger-161D28?style=flat-square" alt="eu.w0x7ce.bledebugger" />
  <img src="https://img.shields.io/badge/BLE%20Scan-neverForLocation-32D2C4?style=flat-square" alt="neverForLocation" />
  <img src="https://img.shields.io/badge/i18n-EN%20%7C%20zh--CN-BF5AF2?style=flat-square" alt="i18n EN | zh-CN" />
</p>

</div>

---

## 简介

**BLE Debugger**（`eu.w0x7ce.bledebugger`）是一款面向嵌入式固件工程师、机器人开发者与蓝牙协议研究者的 **免 Root、100% 本地离线 Android 原生蓝牙协议分析与调试台**。

融合 **nRF Connect 底层透视 + VOFA+ 60fps 实时示波器 + 二进制协议拆包器 + 自动化固件回归测试宏 + GATT 虚拟外设模拟器**，并采用克制精密的 **Apple × Nordic Precision Dark** 设计系统。

> 与 iOS 端 3D 数字孪生工作台（`TwinDeck`）定位完全不同，**BLE Debugger** 专注于 Android 端的底层射频/GATT 协议调试、多设备 RSSI 监控、二进制帧剖析、吞吐压测与协议逆向工程。

---

## 真机实拍预览（Apple × Nordic 精密暗黑设计系统）

| Scanner · 双模雷达与 4 槽位 RSSI 曲线 | Debug · 实时 TX/RX/NTF 灯与双模控制台 | Scope · 60fps 渐变示波器与双游标 | Lab · 压测 / 宏 / 模拟器 / AI 逆向 |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_scan.png" width="210" alt="Scan Radar" /> | <img src="docs/screenshots/02_debug.png" width="210" alt="Debug Terminal" /> | <img src="docs/screenshots/03_scope.png" width="210" alt="Scope Oscilloscope" /> | <img src="docs/screenshots/04_lab.png" width="210" alt="Protocol Lab" /> |

---

## 产品标识与技术栈

| 项目 | 定义 |
| --- | --- |
| 产品名称 | **BLE Debugger**（Google Play 标题：`BLE Debugger: BLE & BT Protocol Lab`） |
| 仓库名称 | `ble-debugger` |
| Application ID | `eu.w0x7ce.bledebugger`（测试目标：`eu.w0x7ce.bledebugger.tests`） |
| 内购商品前缀 | `eu.w0x7ce.bledebugger.pro.*`（买断：`lifetime` / 年付：`yearly`，预留给 v1.1） |
| 系统与编译 | `minSdk = 26` · `targetSdk = 35` · `compileSdk = 35` · Gradle `8.11.1` · AGP `8.7.3` |
| 核心技术栈 | Kotlin `2.1.0` · Jetpack Compose BOM `2025.01.01` (Material 3) · Coroutines/Flow `1.10.1` · Kotlinx Serialization `1.8.0` |
| 视觉系统 | **Precision Dark UI（Apple × Nordic）** — `#090C11` 黑曜石基底、`0.75dp` 半透明发丝描边、等宽 `tnum` 排版、方向语义色（`TX #2997FF` / `RX #30D158` / `NTF #32D2C4` / `SYS #FF9F0A` / `ERR #FF453A` / `AI·CRC #BF5AF2`） |
| 国际化 | Android `localeConfig` 标准注册 + 零闪烁热切换（`跟随系统` / `English` / `简体中文`） |

---

## 总体架构设计

```mermaid
flowchart TB
    subgraph UI["UI Layer (Jetpack Compose Material 3)"]
        Scan["ScanScreen<br/>BLE 5.0 + Classic / 4-Slot RSSI / RAW AD TLV"]
        Debug["DebugScreen<br/>TX·RX·NTF LEDs / Terminal / GATT Tree"]
        Scope["ScopeScreen<br/>60fps Canvas / Cursors A·B / Bitfield LEDs"]
        Lab["LabScreen<br/>Benchmark / Macro / Virtual GATT / AI Reverse"]
    end

    subgraph State["Presentation & State (Unidirectional MVI)"]
        VM["BleDebuggerViewModel<br/>StateFlow · Pre-allocated RingBuffers · Demo/Real Switch"]
    end

    subgraph I18N["Localization Registry (core/i18n)"]
        Lang["LanguageManager<br/>Android 13+ LocaleManager + CompositionLocal Hot-Swap"]
    end

    subgraph Engines["Hardware & Sandbox Engines (core/ble)"]
        Scanner["BleScannerController<br/>setLegacy(false) · PHY_LE_ALL"]
        Gatt["SerialGattEngine<br/>Coroutines Channel Queue · refresh()"]
        SPP["ClassicSppClient<br/>RFCOMM Socket Stream"]
        Server["GattServerSimulator<br/>BluetoothGattServer + Advertiser"]
        Demo["DemoSignalGenerator<br/>Zero-Hardware Sandbox"]
    end

    subgraph Protocol["Protocol, DSP & Export Pipeline (core/protocol · dict · export)"]
        Dict["BluetoothDictionaries<br/>SIG Company · IEEE OUI · GATT 133 Diag"]
        Ad["AdRecordParser<br/>TLV · iBeacon · Eddystone · Ruuvi · Continuity"]
        Dec["BinaryProtocolDecoder<br/>VOFA+ Text + Struct/Bitfield Schema"]
        Crc["ChecksumEngine<br/>CRC8 / CRC16-Modbus·CCITT / SUM8 / XOR8"]
        Ring["LockFreeRingBuffer<br/>Zero-GC FloatArray (60fps)"]
        AI["AiProtocolAnalyzer<br/>Byte Heatmap · Header & CRC Matcher"]
        Exp["CaptureExporter<br/>CSV · JSON · MCAP · PCAPNG · MD"]
    end

    subgraph Storage["Offline Local Storage (core/storage)"]
        Store["BleDebuggerStore<br/>Favorites · QuickCommands · Schemas · Macros · Language"]
    end

    UI --> VM
    UI --> Lang
    VM --> Engines
    VM --> Protocol
    VM --> Storage
    Gatt --> Ring
    Demo --> Ring
    Ring -. "Zero-GC Copy" .-> Scope
    Dict --> Scanner
    Ad --> Scanner
    Crc --> Dec
    Dec --> AI
```

---

## 目录结构

```text
ble-debugger/
├── app/src/main/java/eu/w0x7ce/bledebugger/
│   ├── BleDebuggerApplication.kt          # 应用级依赖容器（Scanner / SerialGatt / Server / Store）
│   ├── MainActivity.kt                    # Edge-to-Edge 深色状态栏 + API 31+ neverForLocation 权限流
│   ├── core/
│   │   ├── ble/
│   │   │   ├── BleScannerController.kt    # BLE 5.0 扩展广播 + Classic BT 双模扫描
│   │   │   ├── SerialGattEngine.kt        # Coroutines Channel 串行化 GATT 状态机 + refresh()
│   │   │   ├── ClassicSppClient.kt        # Classic BT SPP / RFCOMM 协程流
│   │   │   ├── GattServerSimulator.kt     # 虚拟外设模拟器（BluetoothGattServer + Advertiser）
│   │   │   └── DemoSignalGenerator.kt     # 零硬件沙盒演示信号源（FOC 波形 / RSSI / ACK·超时）
│   │   ├── dict/
│   │   │   └── BluetoothDictionaries.kt   # 离线 SIG Company ID / IEEE OUI / UUID / GATT 错误码诊断
│   │   ├── i18n/
│   │   │   └── LanguageManager.kt         # 与 res/xml/locales_config.xml 对齐的语言注册表与热切换
│   │   ├── model/
│   │   │   └── Models.kt                  # 全量不可变状态模型与 @Serializable 协议结构
│   │   ├── protocol/
│   │   │   ├── AdRecordParser.kt          # TLV 原始广播逐字节解析 + 主流信标解码插件
│   │   │   ├── ChecksumEngine.kt          # CRC8 / CRC16-Modbus / CCITT / SUM8 / XOR8 + 多格式编解码
│   │   │   ├── BinaryProtocolDecoder.kt   # 双模解析（VOFA+ FireWater 文本流 + 二进制 Struct Schema）
│   │   │   ├── LockFreeRingBuffer.kt      # 预分配 FloatArray 环形缓冲区（60fps 零 GC）
│   │   │   ├── KalmanRssiFilter.kt        # 1D 卡尔曼 RSSI 滤波与路径损耗测距
│   │   │   └── AiProtocolAnalyzer.kt      # 本地字节熵热力图 + 帧头/CRC 自动推断 + BYOK Prompt
│   │   ├── export/
│   │   │   └── CaptureExporter.kt         # CSV / JSON / MCAP / PCAPNG / Markdown / Macro + ShareSheet
│   │   └── storage/
│   │       └── BleDebuggerStore.kt        # 100% 本地离线持久化（零埋点、零广告）
│   └── ui/
│       ├── theme/BleDebuggerTheme.kt      # Apple × Nordic 色彩与等宽排版令牌
│       ├── components/PrecisionComponents.kt  # SegmentedControl / SignalBars / ActivityLedPill / TerminalRow
│       ├── BleDebuggerApp.kt              # 4-Tab 极简底部导航 + 横屏全屏示波器自适应 + Toast 胶囊
│       ├── BleDebuggerViewModel.kt        # 单向数据流状态中枢（Demo ↔ 实机 BLE / 速率统计 / 宏执行）
│       └── screens/
│           ├── ScanScreen.kt              # 4 槽位 RSSI 追踪雷达 / 寻物声呐 / Sparkline / RAW AD Sheet
│           ├── DebugScreen.kt             # 最优双模工作台（控制台 Terminal ⇄ GATT 服务树 + Mini Trace）
│           ├── ScopeScreen.kt             # 60fps 示波器 / 双游标 A·B / 边沿触发 / Bitfield 状态灯
│           └── LabScreen.kt               # 吞吐抖动 Benchmark / BLE Macro / 模拟器 / AI 逆向
├── app/src/main/res/
│   ├── values/strings.xml                 # 默认英文资源目录
│   ├── values-zh-rCN/strings.xml          # 简体中文资源目录（单元测试强制 1:1 键值校验）
│   └── xml/locales_config.xml             # Android 13+ 系统级应用语言注册表
├── app/src/test/java/eu/w0x7ce/bledebugger/
│   ├── ChecksumEngineTest.kt              # 校验和与组帧单元测试
│   ├── ProtocolAndParserTest.kt           # TLV / 解码 / RingBuffer / AI / 字典单元测试
│   └── I18nRegistryTest.kt                # 语言注册表与中英文 1:1 键值一致性校验
└── docs/
    ├── ble_debugger_logo.png              # 品牌图标（512×512 PNG）
    └── screenshots/                       # 真机实拍截图（Scan / Debug / Scope / Lab）
```

---

## 核心特性亮点

### 1. Scanner — 双模全透视雷达（解决多 BLE 密集干扰）
- 正式使用直接进入纯净的 **真实 BLE 5.0 + 经典蓝牙** 扫描模式（走 API 31+ `neverForLocation` 免定位权限流程，主界面无任何 Demo 切换条）。
- **4 步交互式演示引导**（`扫描雷达 → 调试台 → 示波器 → 实验室`）仅在全新安装首次打开时出现，也可随时从右上角 **`⚙ 设置`** 重进。
- **4 槽位固定色 RSSI 追踪雷达**（绿 / 蓝 / 琥珀 / 紫）：只有点击卡片 **`追踪`** 的设备才上曲线，避免密集环境中 30–50 台设备时曲线糊成一团；显式 `-30/-50/-70/-90 dBm` 刻度、淡色原始抖动散点 + Kalman 平滑曲线 + 右端发光实时点。
- 支持 **`趋势曲线` / `寻物雷达`** 切换、一键收起、每张卡片自带 **4 格 RF 信号图标**与 **Mini Sparkline**、稳定排序（`固定优先 / 信号强度 / 最近活跃`）。
- 点击 `AD xxB` 弹出 **RAW AD TLV 逐字节剖析 Sheet**，按字节段染色并同步高亮语义字段与 ASCII。

### 2. Debug — 最优双模调试工作台（发包即见回包，零切页）
- 顶部并行多设备 Tab（BLE + Classic SPP）+ **硬件级 `TX / RX / NTF` 实时活动 LED 条**（精确计数、`RTT ms`、`Hz`、`B/s`）。
- **控制台 Terminal**：`ALL / TX / RX / NTF / ERR` 过滤 + **`冻结` 滚动** + 彩色方向徽章（`TX/RX/NTF/IND/RD/SYS/ERR`）+ 单行日志点击即复制 + 可折叠快捷指令（支持 **`+ 指令`** 本地持久化与 `1Hz` 循环）+ 底部常驻单行发包栏（`W/WNR`、`+CRC16/+CCITT/+CRC8/+SUM8/+XOR8/+CRLF/Raw`）。
- **GATT 服务树**：标准 UUID 翻译、紧凑权限徽章（`R W WNR N I AUTH`）、实时多格式解码（`HEX/TXT/i16/f32`）、一键 **`★ 绑到控制台`**；底部常驻 **3 行实时回显 Mini Trace**。
- 内置反射 `refresh()` 清除 Android GATT 脏缓存与 Error `8/19/22/62/133/137/257` 中英文诊断弹窗。

### 3. Scope — 60fps 可编程协议示波器
- `LockFreeRingBuffer` + Jetpack Compose `Canvas` 零 GC 渲染，带渐变填充阴影、边沿触发、冻结抓帧、**双游标 A/B（`Δt` / `1/Δt Hz` / `Δy`）**、故障尖峰注入、`bitfield8` 状态灯与全屏模式。
- 一键导出 `.csv` / `.json` / `.mcap.json` 并通过 `FileProvider` 调起 Android 系统 ShareSheet。

### 4. Lab — 压测、自动化宏、虚拟外设与 AI 逆向
- **Benchmark**：MTU (`23/128/247/517`) / PHY (`1M/2M/Coded S8`) / Priority (`HIGH/BALANCED/LOW_POWER`) 调优 + 吞吐/丢包 KPI + 渐变 **Jitter 抖动直方图** + Markdown 报告导出。
- **BLE Macro**：7 步可视化回归测试流水线 + JSON 导出分享。
- **Virtual GATT Server**：真实 `BluetoothGattServer` + `BluetoothLeAdvertiser`（FOC 电机 / NUS / 心率 / 电池 4 套模板）+ 实时 Central 客户端计数。
- **AI Protocol Reverse**：本地字节变化热力图、固定帧头与 CRC16/CRC8 自动暴力匹配、一键复制 BYOK LLM 分析 Prompt、一键导入 Scope，支持 Wireshark `.pcapng` 导出。

### 5. 注册式 i18n 国际化架构（`localeConfig` + 零闪烁热切换）
- 在 `AndroidManifest.xml` 中通过 `android:localeConfig="@xml/locales_config"` 标准注册，Android 13+ 系统设置里直接支持 **BLE Debugger** 应用独立语言选项。
- 通过 `LanguageManager.wrapContext` + `CompositionLocalProvider` 实现 `跟随系统 / English / 简体中文` 零闪烁即时切换，并同步系统 `LocaleManager.applicationLocales`。
- `I18nRegistryTest` 自动化强制校验 `values/strings.xml` 与 `values-zh-rCN/strings.xml` 的 key 集合 **1:1 完全一致**。

**后续新增任意语言仅需 3 步**（例如日语 `ja`）：
1. 新增 `app/src/main/res/values-ja/strings.xml`
2. 在 `app/src/main/res/xml/locales_config.xml` 加入 `<locale android:name="ja" />`
3. 在 `core/i18n/LanguageManager.kt` 的 `AppLanguage` 枚举追加 1 行

---

## 权限与隐私声明

完整中英双语隐私政策见 [隐私政策 (`PRIVACY.md`)](PRIVACY.md)，Google Play 上架物料见 [`docs/play_store/PLAY_LISTING.md`](docs/play_store/PLAY_LISTING.md)。

- **Android 12+（API 31+）**：`BLUETOOTH_SCAN` 声明 `android:usesPermissionFlags="neverForLocation"`，**免定位权限即可完整扫描 BLE 5.0 广播**。
- **Android 8.0–11（API 26–30）**：按需申请 `ACCESS_FINE_LOCATION`（`maxSdkVersion="30"`）。
- **100% 本地离线**：零广告 SDK、零埋点追踪、零强制登录，所有抓包与指令仅保存在用户设备本地。

---

## 本地构建、测试与安装

```bash
# 环境要求：JDK 17 + Android SDK 35 (build-tools 35.0.0)
export JAVA_HOME=/opt/homebrew/opt/openjdk@17

# 清理编译 Debug APK 并运行全部单元测试（14/14 PASS）
./gradlew clean assembleDebug testDebugUnitTest --no-daemon

# 若本地 ~/.gradle/gradle.properties 存在失效代理，可附加：
# -Dhttp.proxyHost= -Dhttp.proxyPort= -Dhttps.proxyHost= -Dhttps.proxyPort=

# 安装并启动到已连接的 Android 真机
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n eu.w0x7ce.bledebugger/.MainActivity
```

---

## 路线图

- [x] **v1.0**：BLE 5.0 + Classic 双模扫描、4 槽位 RSSI 雷达、RAW AD TLV、串行 GATT 内核、双模 Debug 控制台、60fps Scope、Lab 套件、Apple × Nordic UI、真机实测与导出、注册式 `localeConfig` 国际化（`EN` / `zh-CN`）
- [ ] **v1.1**：接入 Google Play Billing 真内购（`eu.w0x7ce.bledebugger.pro.*`）、Room 持久化迁移、自定义 YAML Schema 编辑器
- [ ] **v1.2**：BLE Macro 条件分支与产线 CSV 报表、原生二进制 `.mcap` 编码器、BYOK LLM 直连（OpenAI / Gemini / DeepSeek）
