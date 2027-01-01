package eu.w0x7ce.bledebugger.core.ble

import eu.w0x7ce.bledebugger.core.model.AddressType
import eu.w0x7ce.bledebugger.core.model.BlePhy
import eu.w0x7ce.bledebugger.core.model.ConnectedSession
import eu.w0x7ce.bledebugger.core.model.ConnectionPriorityMode
import eu.w0x7ce.bledebugger.core.model.DeviceTransport
import eu.w0x7ce.bledebugger.core.model.GattCharacteristicInfo
import eu.w0x7ce.bledebugger.core.model.GattProperty
import eu.w0x7ce.bledebugger.core.model.GattServiceInfo
import eu.w0x7ce.bledebugger.core.model.MacroProject
import eu.w0x7ce.bledebugger.core.model.MacroStep
import eu.w0x7ce.bledebugger.core.model.MacroStepStatus
import eu.w0x7ce.bledebugger.core.model.MacroStepType
import eu.w0x7ce.bledebugger.core.model.QuickCommand
import eu.w0x7ce.bledebugger.core.model.ScannedDevice
import eu.w0x7ce.bledebugger.core.model.TrailerMode
import eu.w0x7ce.bledebugger.core.protocol.AdRecordParser
import eu.w0x7ce.bledebugger.core.protocol.BinaryProtocolDecoder
import eu.w0x7ce.bledebugger.core.protocol.ChecksumEngine
import kotlin.math.cos
import kotlin.math.sin

/**
 * Built-in zero-hardware sandbox generator so first-time users can immediately experience
 * BLE 5.0 RAW AD byte inspection, GATT serial transactions, 60fps Oscilloscope,
 * Benchmark jitter histograms, BLE Macros, and AI protocol reverse engineering with no ESP32 on hand.
 */
object DemoSignalGenerator {

    fun initialDemoDevices(): List<ScannedDevice> {
        val espAd = ChecksumEngine.parseHex(
            "02 01 06 03 03 10 FF 10 09 45 53 50 33 32 2D 53 33 5F 46 4F 43 5F 56 32 07 FF E5 02 01 F4 01 00"
        )
        val nrfAd = ChecksumEngine.parseHex(
            "02 01 06 11 07 9E CA DC 24 0E E5 A9 E0 93 F3 A3 B5 01 00 40 6E"
        )
        val airPodsAd = ChecksumEngine.parseHex(
            "1B FF 4C 00 07 19 01 14 20 75 AA 30 01 00 00 45 00 00 00 00 00 00 00 00 00 00 00 00"
        )
        val ruuviAd = ChecksumEngine.parseHex(
            "1B FF 99 04 05 13 10 4B 90 C8 7C 00 04 FF FC 04 0C 00 00 00 00 00 00 00 00 00 00 00"
        )

        val espParsed = AdRecordParser.parse(espAd)
        val nrfParsed = AdRecordParser.parse(nrfAd)
        val apParsed = AdRecordParser.parse(airPodsAd)
        val ruuviParsed = AdRecordParser.parse(ruuviAd)

        return listOf(
            ScannedDevice(
                address = "EC:62:60:9A:14:F2",
                name = "ESP32-S3_FOC_V2",
                transport = DeviceTransport.BLE,
                addressType = AddressType.RANDOM_STATIC,
                vendor = "Espressif Systems",
                rawRssi = -46,
                smoothedRssi = -46.2f,
                estimatedDistanceMeters = 0.8f,
                advIntervalMs = 20,
                connectable = true,
                isExtended = true,
                primaryPhy = BlePhy.PHY_1M,
                secondaryPhy = BlePhy.PHY_2M,
                txPowerDbm = 4,
                advertisingSid = 2,
                serviceUuids = listOf("0xFF10"),
                decodedSummary = "FOC Telemetry v2 · Service 0xFF10",
                rawAdBytes = espAd,
                adBlocks = espParsed.blocks,
                isFavorite = true,
                isDemo = true,
                rssiHistory = List(48) { i -> -46f + sin(i * 0.3).toFloat() * 2.4f },
                rawRssiHistory = List(48) { i -> -46f + sin(i * 0.3).toFloat() * 2.4f + ((i % 5) - 2) * 1.4f }
            ),
            ScannedDevice(
                address = "D4:81:CA:3F:09:11",
                name = "nRF54L15_IMU_Node",
                transport = DeviceTransport.BLE,
                addressType = AddressType.PUBLIC,
                vendor = "Nordic Semiconductor",
                rawRssi = -58,
                smoothedRssi = -58.0f,
                estimatedDistanceMeters = 2.1f,
                advIntervalMs = 100,
                connectable = true,
                isExtended = true,
                primaryPhy = BlePhy.CODED_S8,
                txPowerDbm = 8,
                advertisingSid = 1,
                serviceUuids = listOf("6E400001-B5A3-F393-E0A9-E50E24DCCA9E"),
                decodedSummary = "Nordic UART (NUS) · Long Range Coded S8",
                rawAdBytes = nrfAd,
                adBlocks = nrfParsed.blocks,
                isFavorite = true,
                isDemo = true,
                rssiHistory = List(48) { i -> -58f + cos(i * 0.25).toFloat() * 3.0f },
                rawRssiHistory = List(48) { i -> -58f + cos(i * 0.25).toFloat() * 3.0f + ((i % 4) - 1.5f) * 1.6f }
            ),
            ScannedDevice(
                address = "5A:21:E4:B0:7C:88",
                name = "AirPods Pro (2nd Gen)",
                transport = DeviceTransport.BLE,
                addressType = AddressType.RPA,
                vendor = "Apple, Inc. (0x004C)",
                rawRssi = -64,
                smoothedRssi = -64.1f,
                estimatedDistanceMeters = 3.4f,
                advIntervalMs = 40,
                connectable = false,
                isExtended = false,
                primaryPhy = BlePhy.PHY_1M,
                txPowerDbm = 12,
                decodedSummary = apParsed.decodedSummary.ifEmpty { "Apple Continuity · Proximity Pairing" },
                rawAdBytes = airPodsAd,
                adBlocks = apParsed.blocks,
                isDemo = true,
                rssiHistory = List(48) { i -> -64f + sin(i * 0.18 + 1.0).toFloat() * 2.5f },
                rawRssiHistory = List(48) { i -> -64f + sin(i * 0.18 + 1.0).toFloat() * 2.5f + ((i % 3) - 1) * 1.8f }
            ),
            ScannedDevice(
                address = "E1:9F:33:01:4A:1C",
                name = "RuuviTag_4A1C",
                transport = DeviceTransport.BLE,
                addressType = AddressType.RANDOM_STATIC,
                vendor = "Ruuvi Innovations (0x0499)",
                rawRssi = -71,
                smoothedRssi = -71.0f,
                estimatedDistanceMeters = 5.6f,
                advIntervalMs = 1285,
                connectable = false,
                isExtended = false,
                primaryPhy = BlePhy.PHY_1M,
                txPowerDbm = 4,
                decodedSummary = ruuviParsed.decodedSummary.ifEmpty { "Ruuvi RAWv2 · 24.38°C · 48.5%RH" },
                rawAdBytes = ruuviAd,
                adBlocks = ruuviParsed.blocks,
                isDemo = true,
                rssiHistory = List(48) { i -> -71f + sin(i * 0.22 + 2.1).toFloat() * 2.8f },
                rawRssiHistory = List(48) { i -> -71f + sin(i * 0.22 + 2.1).toFloat() * 2.8f + ((i % 5) - 2) * 1.5f }
            ),
            ScannedDevice(
                address = "98:D3:31:FB:42:01",
                name = "HC-05_RobotArm_SPP",
                transport = DeviceTransport.CLASSIC,
                addressType = AddressType.BR_EDR,
                vendor = "Cambridge Silicon Radio",
                rawRssi = -52,
                smoothedRssi = -52.0f,
                estimatedDistanceMeters = 1.4f,
                advIntervalMs = 0,
                connectable = true,
                primaryPhy = BlePhy.BR_EDR,
                classOfDevice = "CoD: Serial (0x001F00)",
                decodedSummary = "Classic SPP (00001101-0000-1000-8000-00805F9B34FB)",
                isFavorite = true,
                isDemo = true
            )
        )
    }

    fun initialDemoSessions(): List<ConnectedSession> = listOf(
        ConnectedSession(
            sessionId = "demo-esp32",
            deviceAddress = "EC:62:60:9A:14:F2",
            deviceName = "ESP32-FOC",
            transport = DeviceTransport.BLE,
            isDemo = true,
            mtu = 247,
            txPhy = BlePhy.PHY_2M,
            rxPhy = BlePhy.PHY_2M,
            priority = ConnectionPriorityMode.HIGH,
            rssiDbm = -46,
            boundTxChar = "0xFF12",
            boundRxChar = "0xFF11",
            lastStatusText = "✓ MOTOR_EN · 0xFF11 ← AA 55 00 OK",
            lastStatusRttMs = 8.1f,
            services = listOf(
                GattServiceInfo(
                    uuid = "0000FF10-0000-1000-8000-00805F9B34FB",
                    shortCode = "0xFF10",
                    name = "FOC Motor Control",
                    tag = "PRIMARY",
                    characteristics = listOf(
                        GattCharacteristicInfo(
                            uuid = "0000FF11-0000-1000-8000-00805F9B34FB",
                            shortCode = "0xFF11",
                            name = "Telemetry Stream",
                            serviceUuid = "0000FF10-0000-1000-8000-00805F9B34FB",
                            properties = setOf(GattProperty.NOTIFY, GattProperty.READ),
                            isNotifyEnabled = true,
                            cccdValue = "0x0001",
                            lastValue = BinaryProtocolDecoder.encodeFocFrame(842, 1512, 37.4f, 184.2f, 0x01),
                            lastUpdateHz = 100f,
                            isBoundRx = true
                        ),
                        GattCharacteristicInfo(
                            uuid = "0000FF12-0000-1000-8000-00805F9B34FB",
                            shortCode = "0xFF12",
                            name = "Command Input",
                            serviceUuid = "0000FF10-0000-1000-8000-00805F9B34FB",
                            properties = setOf(GattProperty.WRITE, GattProperty.WRITE_NO_RESPONSE, GattProperty.AUTH_SIGNED),
                            isBoundTx = true
                        )
                    )
                ),
                GattServiceInfo(
                    uuid = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E",
                    shortCode = "6E400001",
                    name = "Nordic UART (NUS)",
                    tag = "SERIAL",
                    characteristics = listOf(
                        GattCharacteristicInfo(
                            uuid = "6E400002-B5A3-F393-E0A9-E50E24DCCA9E",
                            shortCode = "6E400002",
                            name = "NUS RX Write",
                            serviceUuid = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E",
                            properties = setOf(GattProperty.WRITE, GattProperty.WRITE_NO_RESPONSE)
                        ),
                        GattCharacteristicInfo(
                            uuid = "6E400003-B5A3-F393-E0A9-E50E24DCCA9E",
                            shortCode = "6E400003",
                            name = "NUS TX Notify",
                            serviceUuid = "6E400001-B5A3-F393-E0A9-E50E24DCCA9E",
                            properties = setOf(GattProperty.NOTIFY),
                            lastValue = "pitch:12.4,roll:-3.2,yaw:0.8\n".toByteArray()
                        )
                    )
                ),
                GattServiceInfo(
                    uuid = "0000180A-0000-1000-8000-00805F9B34FB",
                    shortCode = "0x180A",
                    name = "Device Information",
                    tag = "SIG STD",
                    characteristics = listOf(
                        GattCharacteristicInfo(
                            uuid = "00002A26-0000-1000-8000-00805F9B34FB",
                            shortCode = "0x2A26",
                            name = "Firmware Revision",
                            serviceUuid = "0000180A-0000-1000-8000-00805F9B34FB",
                            properties = setOf(GattProperty.READ),
                            lastValue = "v2.4.1-foc-esp32s3".toByteArray()
                        )
                    )
                )
            )
        ),
        ConnectedSession(
            sessionId = "demo-nrf54",
            deviceAddress = "D4:81:CA:3F:09:11",
            deviceName = "nRF54L15",
            transport = DeviceTransport.BLE,
            isDemo = true,
            mtu = 517,
            txPhy = BlePhy.CODED_S8,
            rxPhy = BlePhy.CODED_S8,
            priority = ConnectionPriorityMode.BALANCED,
            rssiDbm = -58,
            boundTxChar = "6E400002",
            boundRxChar = "6E400003"
        ),
        ConnectedSession(
            sessionId = "demo-spp",
            deviceAddress = "98:D3:31:FB:42:01",
            deviceName = "HC-05 SPP",
            transport = DeviceTransport.CLASSIC,
            isDemo = true,
            mtu = 128,
            txPhy = BlePhy.BR_EDR,
            rxPhy = BlePhy.BR_EDR,
            rssiDbm = -52,
            boundTxChar = "SPP_TX",
            boundRxChar = "SPP_RX"
        )
    )

    fun defaultQuickCommands(): List<QuickCommand> = listOf(
        QuickCommand("cmd-en", "MOTOR_EN", "AA 55 01 01", TrailerMode.CRC16_MODBUS, 0xFF22C55E),
        QuickCommand("cmd-rpm", "RPM 1500", "AA 55 02 DC 05", TrailerMode.CRC16_MODBUS, 0xFF38BDF8),
        QuickCommand("cmd-temp", "READ_TEMP", "AA 55 03 00", TrailerMode.CRC16_MODBUS, 0xFFF59E0B),
        QuickCommand("cmd-stop", "E_STOP", "AA 55 FF 00", TrailerMode.CRC16_MODBUS, 0xFFEF4444),
        QuickCommand("cmd-ping", "PING", "50 49 4E 47", TrailerMode.CRLF, 0xFF94A3B8),
        QuickCommand("cmd-timeout", "TIMEOUT_SIM", "AA 55 FF EE", TrailerMode.CRC16_MODBUS, 0xFFEF4444, simulateTimeout = true)
    )

    fun defaultMacroProject(): MacroProject = MacroProject(
        name = "foc_v2_regression",
        version = "1.0",
        targetFilter = "name ~= \"ESP32-S3_FOC\" && rssi >= -70",
        steps = listOf(
            MacroStep(1, MacroStepType.SCAN_MATCH, "Scan & Match", "name ~= \"ESP32-S3_FOC\" && rssi >= -70", status = MacroStepStatus.PASS, elapsedMs = 142, evidence = "Matched EC:62:60:9A:14:F2 (-46dBm)"),
            MacroStep(2, MacroStepType.CONNECT, "Connect GATT", "autoConnect = false · TRANSPORT_LE", status = MacroStepStatus.PASS, elapsedMs = 218, evidence = "STATE_CONNECTED (status=0)"),
            MacroStep(3, MacroStepType.NEGOTIATE_LINK, "Negotiate Link", "MTU 247 · PHY LE_2M · PRIORITY_HIGH", status = MacroStepStatus.PASS, elapsedMs = 46, evidence = "MTU=247, TX=2M, RX=2M"),
            MacroStep(4, MacroStepType.ENABLE_NOTIFY, "Enable Notify", "0xFF11 CCCD <- 0x01 0x00", status = MacroStepStatus.PASS, elapsedMs = 18, evidence = "GATT_SUCCESS"),
            MacroStep(5, MacroStepType.WRITE, "Write Command", "0xFF12 <- AA 55 01 01 + CRC16", status = MacroStepStatus.PASS, elapsedMs = 12, evidence = "TX: AA 55 01 01 7A 3C"),
            MacroStep(6, MacroStepType.WAIT_NOTIFY, "Wait For Notify", "timeout = 500ms · header AA 55", status = MacroStepStatus.PASS, elapsedMs = 15, evidence = "RX: AA 55 4A 03 DC 05 84 0E ..."),
            MacroStep(7, MacroStepType.ASSERT, "Assert Telemetry", "20.0 <= temp <= 45.0 && flags.ENABLED == 1", status = MacroStepStatus.PASS, elapsedMs = 2, evidence = "temp=37.4°C ✓ · ENABLED=1 ✓")
        )
    )
}
