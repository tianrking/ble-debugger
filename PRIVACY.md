# Privacy Policy — BLE Debugger

**Effective Date:** January 1, 2027  
**Application:** BLE Debugger (`eu.w0x7ce.bledebugger`)  
**Developer:** w0x7ce  
**Contact:** tian.r.king@gmail.com

---

## English

### 1. Summary
**BLE Debugger** is a **100% offline, local-first** Android developer utility for analyzing Bluetooth Low Energy (BLE 5.0) and Classic Bluetooth protocols.

- **We do NOT collect any personal data.**
- **We do NOT sell, share, or transmit any data to external servers.**
- **We do NOT include ads, analytics SDKs, crash-reporting trackers, or mandatory accounts.**

### 2. Permissions & Why They Are Used
All Bluetooth permissions are used strictly on your device for local hardware debugging:

| Permission | Android Version | Purpose |
| --- | --- | --- |
| `BLUETOOTH_SCAN` (`neverForLocation`) | Android 12+ (API 31+) | Scans nearby BLE 5.0 advertisements **without requesting or deriving physical location**. |
| `BLUETOOTH_CONNECT` | Android 12+ (API 31+) | Connects to user-selected BLE/Classic Bluetooth devices, reads/writes GATT characteristics, and negotiates MTU/PHY. |
| `BLUETOOTH_ADVERTISE` | Android 12+ (API 31+) | Used only when the user manually starts the Virtual GATT Server peripheral simulator in the **Lab** tab. |
| `ACCESS_FINE_LOCATION` (`maxSdkVersion="30"`) | Android 8.0–11 (API 26–30) | Required solely by legacy Android OS versions to allow Bluetooth LE scanning. BLE Debugger never reads, stores, or transmits GPS coordinates. |

### 3. Local Storage & Exports
- Favorite device addresses, custom quick commands, protocol schemas, regression macros, and language preferences are stored **exclusively inside the app's private local directory** on your device.
- Log and report exports (`.csv`, `.json`, `.mcap.json`, `.pcapng`, `.md`) are created only when you tap **Export / Share** and handed directly to the Android system ShareSheet under your control.

### 4. Data Deletion
You can clear all stored data at any time by clearing app storage in Android Settings or uninstalling **BLE Debugger**.

### 5. Contact
If you have questions about this Privacy Policy, please contact: **tian.r.king@gmail.com**

---

## 简体中文

### 1. 核心声明
**BLE Debugger**（`eu.w0x7ce.bledebugger`）是一款 **100% 本地离线** 的 Android 原生蓝牙（BLE 5.0 与经典蓝牙）协议分析与调试工具。

- **不收集任何个人身份信息。**
- **不向任何外部服务器上传、共享或出售任何数据。**
- **不含广告、不含统计埋点 SDK、不含强制登录账号。**

### 2. 权限用途说明
应用申请的蓝牙权限仅用于在您的手机本地执行调试操作：

| 权限 | 适用系统 | 用途 |
| --- | --- | --- |
| `BLUETOOTH_SCAN`（声明 `neverForLocation`） | Android 12+ (API 31+) | 扫描周边 BLE 5.0 广播，**不请求也不推断地理位置**。 |
| `BLUETOOTH_CONNECT` | Android 12+ (API 31+) | 连接您主动选中的 BLE / 经典蓝牙设备、读写 GATT 特征值、协商 MTU/PHY。 |
| `BLUETOOTH_ADVERTISE` | Android 12+ (API 31+) | 仅在您于「实验室」手动开启虚拟 GATT Server 模拟器时广播测试服务。 |
| `ACCESS_FINE_LOCATION`（`maxSdkVersion="30"`） | Android 8.0–11 (API 26–30) | 仅因旧版 Android 系统要求扫描 BLE 必须持有该权限；本应用从不读取、存储或传输 GPS 位置。 |

### 3. 本地存储与导出
- 收藏设备、自定义快捷指令、协议 Schema、宏配置与语言偏好均**仅保存在您设备的私有本地目录**。
- 抓包与报告文件（`.csv` / `.json` / `.mcap.json` / `.pcapng` / `.md`）仅在您主动点击「导出 / 分享」时生成，并通过 Android 系统分享面板交由您自行处理。

### 4. 数据删除
您可以随时在系统设置中「清除应用存储空间」或直接卸载 **BLE Debugger** 以彻底删除所有本地数据。

### 5. 联系方式
如对本隐私政策有任何疑问，请联系：**tian.r.king@gmail.com**
