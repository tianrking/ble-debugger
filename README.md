# BleDeck — Android 硬核蓝牙协议分析与调试台

> **Play 商店标题**：`BleDeck: BLE & BT Protocol Lab`
> **Application ID**：`eu.w0x7ce.bledeck`（测试包：`eu.w0x7ce.bledeck.tests`）
> **内购商品 ID**：`eu.w0x7ce.bledeck.pro.lifetime` / `eu.w0x7ce.bledeck.pro.yearly`
> **目标系统**：Android 8.0+（`minSdk = 26`，`targetSdk = 35`，`compileSdk = 35`）

## 核心架构与功能
- **Precision Lab Dark UI**（Jetpack Compose Material 3）：高对比度等宽排版（`tnum`），统一方向色彩编码（TX 蓝 `#38BDF8` / RX 绿 `#22C55E` / SYS 琥珀 `#F59E0B` / ERR 红 `#EF4444` / CRC·AI 紫 `#A78BFA`）。
- **Scan（双模扫描雷达）**：BLE 5.0 扩展广播（`setLegacy(false)` + `PHY_LE_ALL_SUPPORTED` + `SCAN_MODE_LOW_LATENCY`）+ Classic BT 扫描、API 31+ `neverForLocation` 免定位权限、离线 SIG Company ID / IEEE OUI / 标准 UUID 字典、Kalman RSSI 滤波与实时多设备追踪曲线、TLV 逐字节高亮 **RAW AD Inspector**（内置 iBeacon / Eddystone / Apple Continuity / BTHome v2 / RuuviTag RAWv2 解码）。
- **Debug（最优双模工作台）**：
  - **控制台 Terminal**：绑定 `TX⇄RX` 通道指示条 + 大屏实时滚动方向色日志 + 内联最新 TX→RX RTT/超时状态条 + 可折叠快捷指令矩阵（含 1Hz 循环）+ 底部常驻单行发包栏（`W/WNR`、`+CRC16/+CCITT/+CRC8/+SUM8/+XOR8/+CRLF/Raw`）。
  - **GATT 服务树**：标准 UUID 翻译、紧凑权限徽章（`R W WNR N I AUTH`）、多格式切换（`HEX/TXT/i16/f32`）、一键 `★ 设为控制台通道`，底部常驻 3 行 **Mini Trace** 实时回显，无需切页确认回包。
  - **防踩坑内核**：`Coroutines Channel` 串行化 GATT 操作队列、反射 `refresh()` 清缓存、Error `8/19/22/62/133/137/257` 中英文原因诊断弹窗、Classic SPP (`00001101-...`) 串口复用。
- **Scope（60fps 协议示波器）**：
  - 预分配 `FloatArray` 无锁环形缓冲区（`LockFreeRingBuffer`）直驱 Compose `Canvas`，零 GC 抖动。
  - 支持 VOFA+ FireWater / Arduino 文本流 + 声明式二进制结构体 Schema（帧头同步、CRC 校验、字节序、缩放与 `bitfield8` 状态灯）。
  - 自由滚动 / 边沿触发、Freeze 冻结抓帧、**双游标 A/B 测 `Δt` / `1/Δt Hz` / `Δy`**、故障尖峰注入、全屏大屏与横屏自适应、导出 `.csv` / `.json` / `.mcap.json`。
- **Lab（测试实验室）**：
  - **Benchmark**：MTU (`23/128/247/517`)、PHY (`1M/2M/Coded S8`)、Priority (`HIGH/BALANCED/LOW_POWER`) 调优 + 吞吐/丢包率 + **Jitter 抖动直方图** + Markdown 报告导出。
  - **BLE Macro**：7 步可视化回归流水线 + JSON 导出 + 实时 PASS/FAIL/耗时回显。
  - **GATT Server 虚拟外设模拟器**：真实 `BluetoothGattServer` + `BluetoothLeAdvertiser`（FOC 电机 / NUS / 心率 / 电池 4 套模板）+ 内置零硬件演示信号源。
  - **AI 协议逆向 & 抓包**：本地字节熵热力图、固定帧头与 CRC16/CRC8 自动暴力匹配、BYOK LLM Prompt 生成、一键导入 Scope、Wireshark `.pcapng` 导出。

## 本地构建与测试
```bash
export JAVA_HOME=/opt/homebrew/opt/openjdk@17
./gradlew assembleDebug testDebugUnitTest --no-daemon \
  -Dhttp.proxyHost= -Dhttp.proxyPort= -Dhttps.proxyHost= -Dhttps.proxyPort=
```
（若 `~/.gradle/gradle.properties` 中的代理已恢复正常，无需附加 `-Dhttp.proxy*` 参数。）

## 安装到已连接设备
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -n eu.w0x7ce.bledeck/.MainActivity
```
