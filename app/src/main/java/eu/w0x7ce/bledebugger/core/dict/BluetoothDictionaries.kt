package eu.w0x7ce.bledebugger.core.dict

import eu.w0x7ce.bledebugger.core.model.GattErrorDiagnostic

/**
 * Offline lookup dictionaries for Bluetooth SIG Company IDs, IEEE OUI vendor prefixes,
 * standard 16-bit Service/Characteristic UUIDs, and human-readable GATT error diagnostics.
 */
object BluetoothDictionaries {

    val companyIds: Map<Int, String> = mapOf(
        0x004C to "Apple, Inc.",
        0x0006 to "Microsoft",
        0x000F to "Broadcom Corporation",
        0x001D to "Qualcomm",
        0x0059 to "Nordic Semiconductor ASA",
        0x0075 to "Samsung Electronics",
        0x0087 to "Garmin International",
        0x00E0 to "Google LLC",
        0x0157 to "Anhui Huami (Xiaomi/Amazfit)",
        0x02E5 to "Espressif Systems",
        0x038F to "Xiaomi Inc.",
        0x0499 to "Ruuvi Innovations Ltd.",
        0x000D to "Texas Instruments",
        0x0030 to "STMicroelectronics",
        0x0131 to "Cypress Semiconductor",
        0x02B0 to "Telink Semiconductor",
        0x05D6 to "Zhuhai Jieli Technology (杰理)",
        0x0822 to "Shenzhen Goodix",
        0x091A to "Beken Corporation (博通集成)"
    )

    val ouiVendors: Map<String, String> = mapOf(
        "EC:62:60" to "Espressif Systems",
        "24:6F:28" to "Espressif Systems",
        "30:AE:A4" to "Espressif Systems",
        "7C:DF:A1" to "Espressif Systems",
        "A0:B7:65" to "Espressif Systems",
        "D4:81:CA" to "Nordic Semiconductor",
        "C0:98:E5" to "Nordic Semiconductor",
        "F4:CE:36" to "Nordic Semiconductor",
        "E1:9F:33" to "Ruuvi Innovations",
        "98:D3:31" to "Cambridge Silicon Radio (HC-05)",
        "00:14:03" to "CSR / Classic SPP Module",
        "A4:C1:38" to "Telink Semiconductor",
        "58:2D:34" to "Xiaomi / ClearGrass",
        "AC:23:3F" to "Minew Technologies"
    )

    val standardServices16: Map<Int, String> = mapOf(
        0x1800 to "Generic Access",
        0x1801 to "Generic Attribute",
        0x180A to "Device Information",
        0x180D to "Heart Rate",
        0x180F to "Battery Service",
        0x1810 to "Blood Pressure",
        0x1812 to "Human Interface Device (HID)",
        0x1816 to "Cycling Speed and Cadence",
        0x1818 to "Cycling Power",
        0x181A to "Environmental Sensing",
        0x181C to "User Data",
        0x1826 to "Fitness Machine",
        0xFEAA to "Eddystone",
        0xFE95 to "Xiaomi MiBeacon",
        0xFCD2 to "BTHome v2",
        0xFF10 to "FOC Motor Control (Custom)"
    )

    val standardCharacteristics16: Map<Int, String> = mapOf(
        0x2A00 to "Device Name",
        0x2A01 to "Appearance",
        0x2A19 to "Battery Level",
        0x2A24 to "Model Number String",
        0x2A25 to "Serial Number String",
        0x2A26 to "Firmware Revision String",
        0x2A27 to "Hardware Revision String",
        0x2A29 to "Manufacturer Name String",
        0x2A37 to "Heart Rate Measurement",
        0x2A38 to "Body Sensor Location",
        0x2A6E to "Temperature",
        0x2A6F to "Humidity",
        0xFF11 to "Telemetry Stream",
        0xFF12 to "Command Input"
    )

    val wellKnownUuids128: Map<String, String> = mapOf(
        "6E400001-B5A3-F393-E0A9-E50E24DCCA9E" to "Nordic UART Service (NUS)",
        "6E400002-B5A3-F393-E0A9-E50E24DCCA9E" to "NUS RX Write",
        "6E400003-B5A3-F393-E0A9-E50E24DCCA9E" to "NUS TX Notify",
        "00001101-0000-1000-8000-00805F9B34FB" to "Serial Port Profile (SPP)",
        "00002902-0000-1000-8000-00805F9B34FB" to "Client Characteristic Config (CCCD)"
    )

    fun lookupVendorByMac(mac: String): String {
        val prefix = mac.uppercase().take(8)
        return ouiVendors[prefix] ?: "Unknown OUI"
    }

    fun lookupCompanyId(id: Int): String =
        companyIds[id] ?: "Company 0x${id.toString(16).uppercase().padStart(4, '0')}"

    fun lookupServiceName(uuid: String): String {
        val upper = uuid.uppercase()
        wellKnownUuids128[upper]?.let { return it }
        extractShortUuid16(upper)?.let { code ->
            standardServices16[code]?.let { return it }
        }
        return "Custom Service"
    }

    fun lookupCharacteristicName(uuid: String): String {
        val upper = uuid.uppercase()
        wellKnownUuids128[upper]?.let { return it }
        extractShortUuid16(upper)?.let { code ->
            standardCharacteristics16[code]?.let { return it }
        }
        return "Custom Characteristic"
    }

    fun extractShortUuid16(uuid: String): Int? {
        val upper = uuid.uppercase()
        if (upper.length == 4) return upper.toIntOrNull(16)
        if (upper.startsWith("0000") && upper.endsWith("-0000-1000-8000-00805F9B34FB")) {
            return upper.substring(4, 8).toIntOrNull(16)
        }
        return null
    }

    fun formatShortCode(uuid: String): String {
        extractShortUuid16(uuid)?.let {
            return "0x${it.toString(16).uppercase().padStart(4, '0')}"
        }
        return uuid.take(8).uppercase()
    }

    fun diagnoseGattStatus(status: Int): GattErrorDiagnostic = when (status) {
        0 -> GattErrorDiagnostic(
            code = 0,
            name = "GATT_SUCCESS",
            summaryZh = "操作成功",
            summaryEn = "Operation succeeded",
            causes = emptyList(),
            causesEn = emptyList(),
            recommendedAction = "无需处理",
            recommendedActionEn = "No action needed."
        )
        8 -> GattErrorDiagnostic(
            code = 8,
            name = "GATT_CONN_TIMEOUT",
            summaryZh = "连接超时断开（射频信号丢失或外设未响应 Supervision Timeout）",
            summaryEn = "Connection supervision timeout",
            causes = listOf(
                "外设断电、重启、复位或超出蓝牙通信距离。",
                "高密度发包或固件阻塞导致未能及时回复 LL Ping。"
            ),
            causesEn = listOf(
                "The peripheral powered off, reset, or moved out of RF range.",
                "Heavy traffic or firmware stalls prevented timely LL Ping responses."
            ),
            recommendedAction = "检查外设供电与距离，或将 PHY 切换为 Coded S8 拉距测试。",
            recommendedActionEn = "Check peripheral power and range, or switch PHY to Coded S8 for long-range testing."
        )
        19 -> GattErrorDiagnostic(
            code = 19,
            name = "GATT_CONN_TERMINATE_PEER_USER",
            summaryZh = "远端外设主动断开连接",
            summaryEn = "Disconnected by remote device",
            causes = listOf(
                "外设固件鉴权超时、配对拒绝或主动调用 disconnect()。",
                "电池供电外设触发低功耗休眠。"
            ),
            causesEn = listOf(
                "Peripheral auth timeout, pairing rejection, or explicit disconnect() call.",
                "Battery-powered peripheral entered low-power sleep."
            ),
            recommendedAction = "查看串口固件日志，确认是否触发了安全配对或超时断开逻辑。",
            recommendedActionEn = "Inspect peripheral UART logs for pairing failures or inactivity timeouts."
        )
        22 -> GattErrorDiagnostic(
            code = 22,
            name = "GATT_CONN_TERMINATE_LOCAL_HOST",
            summaryZh = "手机本机协议栈主动断开连接",
            summaryEn = "Terminated by local host",
            causes = listOf(
                "应用层或系统蓝牙设置主动发起断开。",
                "Bond 密钥不匹配导致 Android 栈终止链路。"
            ),
            causesEn = listOf(
                "App or system Bluetooth settings initiated disconnection.",
                "Mismatched bond keys caused the Android stack to terminate the link."
            ),
            recommendedAction = "若已配对，请在系统蓝牙设置中取消配对后重新连接。",
            recommendedActionEn = "If bonded, forget the device in system Bluetooth settings and reconnect."
        )
        62 -> GattErrorDiagnostic(
            code = 62,
            name = "GATT_CONN_FAIL_ESTABLISH",
            summaryZh = "连接建立失败（未收到外设首帧 LL 响应）",
            summaryEn = "Connection failed to establish",
            causes = listOf(
                "广播包刚好切换或外设正在连接其他主机。",
                "2.4GHz Wi-Fi 强干扰环境下偶发丢包。"
            ),
            causesEn = listOf(
                "Advertising interval switched or the peripheral connected to another central.",
                "Packet loss caused by heavy 2.4 GHz Wi-Fi interference."
            ),
            recommendedAction = "退避 300ms 后重试连接。",
            recommendedActionEn = "Back off 300 ms and retry connecting."
        )
        133 -> GattErrorDiagnostic(
            code = 133,
            name = "GATT_ERROR",
            summaryZh = "Android 蓝牙协议栈通用错误 (0x85)",
            summaryEn = "Generic Android BLE stack failure (0x85)",
            causes = listOf(
                "外设达到最大连接数上限，或旧连接句柄未 close() 释放。",
                "固件增删了 Service / Characteristic 后 Android GATT 缓存脏数据冲突。",
                "并发发起多个 GATT 操作（BLE Debugger 串行状态机已隔离此风险）。"
            ),
            causesEn = listOf(
                "Peripheral reached its max connection limit or a previous handle was not closed.",
                "Stale Android GATT cache conflicted after firmware added/removed services.",
                "Concurrent GATT operations (already mitigated by BLE Debugger's serial queue)."
            ),
            recommendedAction = "点击一键清除 GATT 缓存 (refresh())，重启外设广播后以 autoConnect=false 重连。",
            recommendedActionEn = "Tap Refresh Cache (refresh()), restart peripheral advertising, and reconnect with autoConnect=false."
        )
        137 -> GattErrorDiagnostic(
            code = 137,
            name = "GATT_INSUFFICIENT_AUTH",
            summaryZh = "权限不足 / 需要加密配对认证",
            summaryEn = "Insufficient authentication",
            causes = listOf(
                "目标特征值设置了 ENC_MITM / AUTHEN 权限，当前链路未加密。"
            ),
            causesEn = listOf(
                "The target characteristic requires ENC_MITM/AUTHEN, but the link is unencrypted."
            ),
            recommendedAction = "先完成 Bond 配对或核对固件 characteristic 安全属性。",
            recommendedActionEn = "Complete pairing/bonding first or verify the characteristic security permissions in firmware."
        )
        257 -> GattErrorDiagnostic(
            code = 257,
            name = "GATT_FAILURE",
            summaryZh = "底层 GATT 栈未知错误",
            summaryEn = "Internal GATT stack failure",
            causes = listOf("Android BluetoothManager 服务异常或未完成上一条回调。"),
            causesEn = listOf("Android BluetoothManager service fault or pending callback."),
            recommendedAction = "关闭并重新开启手机蓝牙，或清理 GATT 缓存重试。",
            recommendedActionEn = "Toggle phone Bluetooth off/on or clear the GATT cache and retry."
        )
        else -> GattErrorDiagnostic(
            code = status,
            name = "STATUS_$status (0x${status.toString(16).uppercase()})",
            summaryZh = "GATT/HCI 返回状态码 $status",
            summaryEn = "HCI/GATT error code $status",
            causes = listOf("请结合 Wireshark .pcapng 或系统 btsnoop_hci.log 核查具体 ATT/HCI 响应。"),
            causesEn = listOf("Inspect Wireshark .pcapng or system btsnoop_hci.log for the exact ATT/HCI response."),
            recommendedAction = "尝试清除 GATT 缓存并重新建立连接。",
            recommendedActionEn = "Try clearing the GATT cache and reconnecting."
        )
    }
}
