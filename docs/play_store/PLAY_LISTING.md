# Google Play Store Listing & Submission Kit

> **Package Name:** `eu.w0x7ce.bledebugger`  
> **Version:** `1.0.0` (`versionCode = 1`)  
> **Category:** Tools  
> **Price:** Free (no ads, no tracking, 100% offline in v1.0)  
> **Contact Email:** `tian.r.king@gmail.com`  
> **Privacy Policy URL:** `https://github.com/tianrking/ble-debugger/blob/main/PRIVACY.md`  
> **Source Repo:** `https://github.com/tianrking/ble-debugger`

---

## 1. Ready-to-Upload Artifacts & Graphics

| Play Console Field | Spec | File Path |
| --- | --- | --- |
| **App Bundle (AAB)** | Signed R8 release | `app/build/outputs/bundle/release/app-release.aab` |
| **App Icon** | `512 × 512` PNG | `docs/ble_debugger_logo.png` |
| **Feature Graphic** | `1024 × 500` PNG | `docs/play_store/feature_graphic_1024x500.png` |
| **Phone Screenshot 1** | `1116 × 2480` PNG | `docs/screenshots/01_scan.png` |
| **Phone Screenshot 2** | `1116 × 2480` PNG | `docs/screenshots/02_debug.png` |
| **Phone Screenshot 3** | `1116 × 2480` PNG | `docs/screenshots/03_scope.png` |
| **Phone Screenshot 4** | `1116 × 2480` PNG | `docs/screenshots/04_lab.png` |

> **Upload Keystore Backup (CRITICAL — DO NOT COMMIT):**  
> `/Users/w0x7ce/.android/keystores/ble-debugger-upload.jks`  
> `/Users/w0x7ce/.gemini/antigravity/scratch/ble-debugger/keystore.properties`

---

## 2. English Listing (`en-US` — Default)

**App name** (≤ 30 chars):
```text
BLE Debugger: BLE & BT Lab
```

**Short description** (≤ 80 chars):
```text
Offline BLE 5.0 & BT protocol analyzer, GATT console & 60fps oscilloscope.
```

**Full description** (≤ 4000 chars):
```text
BLE Debugger is a root-free, 100% offline native Android protocol analyzer and debugging workbench built for embedded firmware engineers, robotics developers, and Bluetooth researchers.

Core Workbenches:
• Scanner — Real BLE 5.0 Extended + Classic BT dual-mode scanner with API 31+ neverForLocation support (no location permission required on Android 12+). Pin up to 4 devices to the fixed-color RSSI Signal Monitor with Kalman smoothing, switch between Curve and Sonar modes, and inspect raw TLV advertisement bytes with color-coded semantic highlighting.
• Debug — Multi-session BLE & Classic SPP workbench with real-time TX / RX / NTF hardware activity LEDs, RTT timing, Hz and B/s rate counters, direction-colored terminal logs with freeze & tap-to-copy, persistent custom quick commands (+CRC16 / CCITT / CRC8 / SUM8 / XOR8 / CRLF), GATT Service Tree with live multi-format decoding, reflection-based cache refresh(), and bilingual GATT error diagnostics (including Error 133).
• Scope — Zero-GC 60fps oscilloscope backed by a pre-allocated ring buffer. Decode binary struct schemas or VOFA+ FireWater text streams in real time, measure Δt / Hz / Δy with dual A/B cursors, inspect bitfield8 status LEDs, and export .csv, .json, or .mcap.json via Android ShareSheet.
• Lab — Negotiate MTU (23–517), PHY (1M / 2M / Coded S8) and connection priority; run live 3-second throughput & jitter histograms; execute sequential live GATT macro checks; launch a real Virtual GATT Server peripheral simulator (FOC Motor / NUS / Heart Rate / Battery); analyze captured frames with the byte-variance heatmap & CRC matcher; export Wireshark .pcapng captures.

Privacy & Design:
• 100% local & offline: zero ads, zero analytics, zero mandatory accounts.
• Native Android localeConfig registration with instant English & Simplified Chinese switching.
• Precision Dark UI inspired by Apple & Nordic engineering tools.
```

---

## 3. Simplified Chinese Listing (`zh-CN`)

**应用名称**（≤ 30 字符）:
```text
BLE Debugger: 蓝牙协议调试台
```

**简短说明**（≤ 80 字符）:
```text
100% 离线 BLE 5.0 与经典蓝牙协议分析仪、GATT 控制台与 60fps 示波器。
```

**完整说明**（≤ 4000 字符）:
```text
BLE Debugger 是一款免 Root、100% 本地离线的 Android 原生蓝牙协议分析与调试工作台，专为嵌入式固件工程师、机器人开发者与蓝牙协议研究者打造。

四大核心工作台：
• 扫描雷达（Scanner）：原生支持 BLE 5.0 扩展广播与经典蓝牙双模扫描（Android 12+ 使用 neverForLocation 免定位扫描）。支持最多 4 槽位固定色 RSSI 趋势曲线与寻物声呐切换、卡尔曼平滑滤波、Mini Sparkline，以及 RAW AD TLV 逐字节剖析器。
• 调试工作台（Debug）：支持 BLE 与 Classic SPP 多会话并行调试。顶部常驻 TX / RX / NTF 活动 LED 与实时 RTT、Hz、B/s 速率条；控制台支持按方向过滤、冻结滚动、点击复制与持久化自定义快捷指令（自动附加 CRC16/CCITT/CRC8/SUM8/XOR8/CRLF）；GATT 服务树支持一键绑定、多格式实时解码、反射 refresh() 清缓存与 Error 133 等常见错误码中英文诊断。
• 示波器（Scope）：基于预分配环形缓冲区的 60fps 零 GC 波形渲染，支持二进制 Struct Schema 与 VOFA+ 文本流解码、双游标 A/B（Δt / Hz / Δy）、边沿触发、bitfield8 状态位与一键导出 .csv / .json / .mcap.json。
• 实验室（Lab）：支持 MTU（23–517）/ PHY（1M / 2M / Coded S8）/ 连接优先级调优、真实 3 秒吞吐与抖动直方图、实机 GATT 自动化检查宏、真实 BluetoothGattServer 虚拟外设模拟器（FOC 电机 / NUS / 心率 / 电池）、字节变化热力图与 CRC 自动匹配逆向，并支持导出 Wireshark .pcapng。

隐私与体验：
• 100% 本地离线：无广告、无埋点追踪、无需登录账号。
• 原生 Android localeConfig 注册式国际化，支持跟随系统、English 与简体中文即时切换。
• 首次安装提供 4 步交互式演示引导，正式使用直接进入纯净实机模式（可随时从设置重进引导）。
```

---

## 4. Play Console App Content Declarations

| Section | Answer |
| --- | --- |
| **Ads** | No, my app does not contain ads. |
| **App access** | All functionality is available without login or credentials. |
| **Data safety — Data collected** | **No** — App collects no user data. |
| **Data safety — Data shared** | **No** — App shares no data with third parties. |
| **Content rating** | Utility / Productivity / Developer Tool — Everyone (no violence/UGC/gambling). |
| **Target audience** | Ages 18+ (developer/engineering tool; not designed for children). |
| **Government / Financial / Health apps** | No. |
| **Foreground service declaration** | Not required (`FOREGROUND_SERVICE` permissions removed in v1.0). |
| **Location permission justification** | Android 12+ uses `BLUETOOTH_SCAN` with `neverForLocation`; `ACCESS_FINE_LOCATION` is strictly capped at `maxSdkVersion="30"` for legacy OS BLE scanning only. |

---

## 5. First-Time Release Notes (`v1.0.0`)

```text
<en-US>
Initial v1.0.0 release of BLE Debugger:
- Dual-mode BLE 5.0 Extended + Classic BT scanner (neverForLocation on Android 12+)
- Multi-session Terminal & GATT Tree with TX/RX/NTF live LEDs and Error 133 diagnostics
- 60fps oscilloscope with A/B cursors, bitfield8 status LEDs & CSV/JSON/MCAP exports
- Lab suite: live throughput/jitter benchmark, GATT macros, virtual GATT server & AI heatmap
- Instant English & Simplified Chinese switching via Android localeConfig
</en-US>
<zh-CN>
BLE Debugger v1.0.0 首发版本：
- 支持 BLE 5.0 扩展广播与经典蓝牙双模扫描（Android 12+ 免定位扫描）
- 支持多会话控制台与 GATT 服务树、TX/RX/NTF 实时灯与 Error 133 诊断
- 60fps 示波器（双游标 A/B、状态位指示与 CSV/JSON/MCAP 导出）
- 实验室套件：实机吞吐抖动压测、GATT 检查宏、虚拟外设模拟器与热力图逆向
- 支持原生 Android localeConfig 中英文即时切换与首次 4 步演示引导
</zh-CN>
```
