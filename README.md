<div align="center">

<img src="docs/ble_debugger_logo.png" alt="BLE Debugger Logo" width="128" />

# BLE Debugger

**Native Android BLE 5.0 & Classic BT Protocol Analyzer, 60fps Oscilloscope & GATT Workbench**

<p>
  <strong>English</strong> &nbsp;|&nbsp; <a href="README.zh-CN.md">简体中文</a>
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

## Overview

**BLE Debugger** (`eu.w0x7ce.bledebugger`) is a **root-free, 100% offline, native Android Bluetooth protocol analyzer and debugging console** built for embedded firmware engineers, robotics developers, and BLE protocol researchers.

It combines **nRF Connect-style low-level GATT inspection + VOFA+ 60fps real-time oscilloscope + binary protocol decoder + automated regression macros + virtual GATT peripheral simulator** into a restrained **Apple × Nordic Precision Dark** interface.

> Distinct from the iOS 3D digital-twin workbench (`TwinDeck`), **BLE Debugger** focuses strictly on low-level radio/GATT debugging, live signal telemetry, binary frame inspection, throughput benchmarking, and protocol reverse engineering on Android.

---

## Real-Device Preview (Apple × Nordic Precision Dark UI)

| Scanner · Dual-Mode Radar & 4-Slot RSSI | Debug · Live TX/RX/NTF LEDs & GATT Tree | Scope · 60fps Oscilloscope & Cursors A/B | Lab · Bench / Macro / Server / AI Rev |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/01_scan.png" width="210" alt="Scan Radar" /> | <img src="docs/screenshots/02_debug.png" width="210" alt="Debug Terminal" /> | <img src="docs/screenshots/03_scope.png" width="210" alt="Scope Oscilloscope" /> | <img src="docs/screenshots/04_lab.png" width="210" alt="Protocol Lab" /> |

---

## Product & Stack Identity

| Item | Specification |
| --- | --- |
| Product Name | **BLE Debugger** (Google Play Title: `BLE Debugger: BLE & BT Protocol Lab`) |
| Repository | `ble-debugger` |
| Application ID | `eu.w0x7ce.bledebugger` (Tests: `eu.w0x7ce.bledebugger.tests`) |
| In-App Product Prefix | `eu.w0x7ce.bledebugger.pro.*` (`lifetime` / `yearly` reserved for v1.1) |
| SDK & Build | `minSdk = 26` · `targetSdk = 35` · `compileSdk = 35` · Gradle `8.11.1` · AGP `8.7.3` |
| Core Stack | Kotlin `2.1.0` · Jetpack Compose BOM `2025.01.01` (Material 3) · Coroutines/Flow `1.10.1` · Kotlinx Serialization `1.8.0` |
| Design System | **Precision Dark UI (Apple × Nordic)** — `#090C11` obsidian base, `0.75dp` translucent hairlines, tabular monospace (`tnum`), semantic direction colors (`TX #2997FF` / `RX #30D158` / `NTF #32D2C4` / `SYS #FF9F0A` / `ERR #FF453A` / `AI·CRC #BF5AF2`) |
| Localization | Android `localeConfig` registry + zero-flicker hot switching (`Follow System` / `English` / `简体中文`) |

---

## Architecture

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

## Project Structure

```text
ble-debugger/
├── app/src/main/java/eu/w0x7ce/bledebugger/
│   ├── BleDebuggerApplication.kt          # App-level DI container (Scanner / SerialGatt / Server / Store)
│   ├── MainActivity.kt                    # Edge-to-edge dark bars + API 31+ neverForLocation permissions
│   ├── core/
│   │   ├── ble/
│   │   │   ├── BleScannerController.kt    # BLE 5.0 extended + Classic BT dual-mode scanner
│   │   │   ├── SerialGattEngine.kt        # Coroutines Channel serialized GATT engine + refresh()
│   │   │   ├── ClassicSppClient.kt        # Classic BT SPP / RFCOMM coroutine stream
│   │   │   ├── GattServerSimulator.kt     # Virtual peripheral (BluetoothGattServer + Advertiser)
│   │   │   └── DemoSignalGenerator.kt     # Zero-hardware sandbox (FOC waves / RSSI / ACK·timeout)
│   │   ├── dict/
│   │   │   └── BluetoothDictionaries.kt   # Offline SIG Company ID / IEEE OUI / UUID / GATT error diag
│   │   ├── i18n/
│   │   │   └── LanguageManager.kt         # AppLanguage registry matching res/xml/locales_config.xml
│   │   ├── model/
│   │   │   └── Models.kt                  # Immutable UI state & @Serializable protocol models
│   │   ├── protocol/
│   │   │   ├── AdRecordParser.kt          # Byte-level TLV parser + beacon decoders
│   │   │   ├── ChecksumEngine.kt          # CRC8 / CRC16-Modbus / CCITT / SUM8 / XOR8 + codecs
│   │   │   ├── BinaryProtocolDecoder.kt   # Dual-mode parser (VOFA+ FireWater + Binary Struct Schema)
│   │   │   ├── LockFreeRingBuffer.kt      # Pre-allocated FloatArray ring buffer (60fps zero-GC)
│   │   │   ├── KalmanRssiFilter.kt        # 1D Kalman RSSI smoothing & path-loss estimation
│   │   │   └── AiProtocolAnalyzer.kt      # Byte variance heatmap + header/CRC matcher + BYOK prompt
│   │   ├── export/
│   │   │   └── CaptureExporter.kt         # CSV / JSON / MCAP / PCAPNG / Markdown / Macro + ShareSheet
│   │   └── storage/
│   │       └── BleDebuggerStore.kt        # 100% offline local storage (zero telemetry, zero ads)
│   └── ui/
│       ├── theme/BleDebuggerTheme.kt      # Apple × Nordic color & monospace typography tokens
│       ├── components/PrecisionComponents.kt  # SegmentedControl / SignalBars / ActivityLedPill / TerminalRow
│       ├── BleDebuggerApp.kt              # 4-tab navigation + landscape full-screen Scope + Toast pill
│       ├── BleDebuggerViewModel.kt        # Unidirectional MVI state hub (Demo ↔ Live BLE / metrics / macros)
│       └── screens/
│           ├── ScanScreen.kt              # 4-slot RSSI radar / Sonar / Sparkline / RAW AD TLV sheet
│           ├── DebugScreen.kt             # Dual-mode console (Terminal ⇄ GATT Tree + Mini Trace)
│           ├── ScopeScreen.kt             # 60fps oscilloscope / A·B cursors / triggers / bitfield8 LEDs
│           └── LabScreen.kt               # Benchmark / BLE Macro / Virtual GATT Server / AI Reverse
├── app/src/main/res/
│   ├── values/strings.xml                 # Default English string catalog
│   ├── values-zh-rCN/strings.xml          # Simplified Chinese catalog (1:1 key parity verified by test)
│   └── xml/locales_config.xml             # Android 13+ system per-app language registration
├── app/src/test/java/eu/w0x7ce/bledebugger/
│   ├── ChecksumEngineTest.kt              # Checksum & framing unit tests
│   ├── ProtocolAndParserTest.kt           # TLV, decoder, RingBuffer, AI & dictionary tests
│   └── I18nRegistryTest.kt                # Locale registry & EN/zh-CN 1:1 key parity test
└── docs/
    ├── ble_debugger_logo.png              # Brand logo (512×512 PNG)
    └── screenshots/                       # Real-device screenshots (Scan / Debug / Scope / Lab)
```

---

## Core Features

### 1. Scanner — Dual-Mode Radar for Crowded RF Environments
- Opens directly in pure **Real Live BLE 5.0 + Classic** mode using API 31+ `neverForLocation` permissions (zero demo clutter in daily use).
- A **4-step Guided Demo Walkthrough** (`Scanner → Debug → Scope → Lab`) appears only on first install and can be re-entered anytime from **`⚙ Settings`**.
- **4-Slot Fixed-Color RSSI Monitor** (Green / Blue / Amber / Violet): only pinned devices (`Track` → Slot 1–4) appear on the plot, keeping traces readable even with 30–50 nearby broadcasters.
- Explicit `-30 / -50 / -70 / -90 dBm` gridlines, faded raw jitter dots + Kalman-smoothed curve + glowing live endpoint, **`Curve` / `Sonar`** toggle, collapsible panel, 4-bar RF signal icon, Mini Sparkline per card, and stable sorting (`Pinned` / `RSSI` / `Recent`).
- Tap `AD xxB` to open the **RAW AD Byte Inspector (TLV)** with color-coded `Length | AD Type | Payload` byte segments synced to semantic field cards.

### 2. Debug — Dual-Mode GATT & Terminal Workbench
- Multi-device session tabs (BLE + Classic SPP) + persistent **TX / RX / NTF hardware activity LEDs** displaying exact counts, live `RTT ms`, `Hz`, and `B/s`.
- **Terminal Mode**: `ALL / TX / RX / NTF / ERR` filter pills + **`Freeze`** auto-scroll (without dropping packets or pausing metrics) + color-coded direction badges (`[TX] [RX] [NTF] [IND] [RD] [SYS] [ERR]`) + tap-to-copy log rows + collapsible persistent Quick Commands (**`+ Cmd`** & `1Hz` repeat) + single-line sender (`W/WNR`, `+CRC16/+CCITT/+CRC8/+SUM8/+XOR8/+CRLF/Raw`).
- **GATT Tree Mode**: standard UUID translation, compact permission pills (`R W WNR N I AUTH`), live multi-format decode (`HEX/TXT/i16/f32`), one-tap **`★ Bind`** to Terminal, plus a persistent 3-line **Live Trace** footer.
- Reflection-based `refresh()` GATT cache clearer and bilingual diagnostics modal for Error `8 / 19 / 22 / 62 / 133 / 137 / 257`.

### 3. Scope — 60fps Programmable Protocol Oscilloscope
- Zero-GC rendering backed by `LockFreeRingBuffer` + Compose `Canvas` with vertical gradient fills, edge triggers (`Auto Roll` / `Rising` / `Falling`), Freeze capture, **dual A/B cursors (`Δt` / `1/Δt Hz` / `Δy`)**, fault spike injection, `bitfield8` LEDs, and landscape full-screen mode.
- One-tap export to `.csv`, `.json`, and `.mcap.json` via `FileProvider` + Android ShareSheet.

### 4. Lab — Benchmark, Macros, Virtual Peripheral & AI Reverse
- **Benchmark**: MTU (`23/128/247/517`) / PHY (`1M/2M/Coded S8`) / Priority (`HIGH/BALANCED/LOW_POWER`) tuning, RX throughput & packet-loss KPIs, gradient **Jitter Histogram**, and Markdown report sharing.
- **BLE Macro**: 7-step visual regression suite with JSON export.
- **Virtual GATT Server**: real `BluetoothGattServer` + `BluetoothLeAdvertiser` (FOC Motor / NUS / Heart Rate / Battery templates) with live connected Central counter.
- **AI Protocol Reverse**: byte variance heatmap across 24 frames, automatic header & CRC16/CRC8 matcher, one-tap BYOK LLM prompt copy, direct Scope schema import, and Wireshark `.pcapng` export.

### 5. Registered i18n Architecture (`localeConfig` + Hot-Swap)
- Registered in `AndroidManifest.xml` via `android:localeConfig="@xml/locales_config"` so Android 13+ System Settings shows **BLE Debugger** per-app language options natively.
- Instant flicker-free hot switching (`Follow System` / `English` / `简体中文`) via `LanguageManager.wrapContext` + `CompositionLocalProvider`, synced with `LocaleManager.applicationLocales`.
- `I18nRegistryTest` enforces **1:1 identical string key parity** between `values/strings.xml` and `values-zh-rCN/strings.xml`.

**Adding a new locale takes 3 steps** (e.g., Japanese `ja`):
1. Add `app/src/main/res/values-ja/strings.xml`
2. Add `<locale android:name="ja" />` to `app/src/main/res/xml/locales_config.xml`
3. Add one enum entry to `AppLanguage` in `core/i18n/LanguageManager.kt`

---

## Permissions & Privacy

See the full bilingual [Privacy Policy (`PRIVACY.md`)](PRIVACY.md) and [Google Play Listing Kit (`docs/play_store/PLAY_LISTING.md`)](docs/play_store/PLAY_LISTING.md).

- **Android 12+ (API 31+)**: `BLUETOOTH_SCAN` uses `android:usesPermissionFlags="neverForLocation"` — full BLE 5.0 scanning **without requesting Location permission**.
- **Android 8.0–11 (API 26–30)**: `ACCESS_FINE_LOCATION` scoped with `android:maxSdkVersion="30"`.
- **100% Offline**: zero ad SDKs, zero analytics/telemetry, zero mandatory accounts. All captures, schemas, and quick commands remain on-device.

---

## Build, Test & Install

```bash
# Requirements: JDK 17 + Android SDK 35 (build-tools 35.0.0)
export JAVA_HOME=/opt/homebrew/opt/openjdk@17

# Clean build Debug APK and run all unit tests (14/14 PASS)
./gradlew clean assembleDebug testDebugUnitTest --no-daemon

# If your local ~/.gradle/gradle.properties contains an inactive proxy, append:
# -Dhttp.proxyHost= -Dhttp.proxyPort= -Dhttps.proxyHost= -Dhttps.proxyPort=

# Install & launch on a connected Android device
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n eu.w0x7ce.bledebugger/.MainActivity
```

---

## Roadmap

- [x] **v1.0**: Dual-mode BLE 5.0 + Classic scanning, 4-slot RSSI monitor, RAW AD TLV inspector, serialized GATT engine, dual-mode Debug console, 60fps Scope, Lab suite, Apple × Nordic UI, real-device exports, and registered `localeConfig` i18n (`EN` / `zh-CN`)
- [ ] **v1.1**: Google Play Billing integration (`eu.w0x7ce.bledebugger.pro.*`), Room persistence migration, custom YAML Schema editor
- [ ] **v1.2**: BLE Macro conditional branching & production CSV reports, native binary `.mcap` writer, direct BYOK LLM API connectors (OpenAI / Gemini / DeepSeek)
