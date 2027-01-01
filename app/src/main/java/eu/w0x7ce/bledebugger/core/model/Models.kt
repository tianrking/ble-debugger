package eu.w0x7ce.bledebugger.core.model

import kotlinx.serialization.Serializable

enum class MainTab(val label: String) {
    SCAN("Scan"),
    DEBUG("Debug"),
    SCOPE("Scope"),
    LAB("Lab")
}

enum class DeviceTransport {
    BLE,
    CLASSIC
}

enum class AddressType(val displayName: String) {
    PUBLIC("Public"),
    RANDOM_STATIC("Random Static"),
    RPA("RPA"),
    NRPA("NRPA"),
    BR_EDR("BR/EDR Public")
}

enum class BlePhy(val label: String) {
    PHY_1M("1M"),
    PHY_2M("2M"),
    CODED_S2("Coded S2"),
    CODED_S8("Coded S8"),
    BR_EDR("BR/EDR")
}

enum class ConnectionPriorityMode(val label: String, val desc: String) {
    HIGH("HIGH", "7.5–15ms"),
    BALANCED("BALANCED", "30–50ms"),
    LOW_POWER("LOW_POWER", "100–125ms")
}

enum class GattProperty(val badge: String) {
    READ("R"),
    WRITE("W"),
    WRITE_NO_RESPONSE("WNR"),
    NOTIFY("N"),
    INDICATE("I"),
    AUTH_SIGNED("AUTH")
}

enum class LogDirection(val tag: String) {
    TX("TX"),
    RX("RX"),
    NTF("NTF"),
    IND("IND"),
    RD("RD"),
    SYS("SYS"),
    ERR("ERR")
}

enum class ConsoleFilter(val label: String) {
    ALL("ALL"),
    TX("TX"),
    RX("RX"),
    NTF("NTF"),
    ERR("ERR")
}

enum class ScanSortMode(val label: String) {
    RSSI("RSSI"),
    PINNED_FIRST("Pinned"),
    RECENT("Recent")
}

enum class RadarViewMode(val label: String) {
    CURVE("Curve"),
    SONAR("Sonar")
}

enum class PayloadFormat(val label: String) {
    HEX("HEX"),
    UTF8("TXT"),
    ASCII("ASCII"),
    BASE64("B64"),
    U16_LE("u16"),
    I16_LE("i16"),
    F32_LE("f32")
}

enum class TrailerMode(val label: String) {
    CRC16_MODBUS("+CRC16"),
    CRC16_CCITT("+CCITT"),
    CRC8("+CRC8"),
    SUM8("+SUM8"),
    XOR8("+XOR8"),
    CRLF("+CRLF"),
    NONE("Raw")
}

enum class WriteMode(val shortLabel: String, val description: String) {
    WITH_RESPONSE("W", "WRITE_TYPE_DEFAULT (ACK)"),
    WITHOUT_RESPONSE("WNR", "WRITE_TYPE_NO_RESPONSE")
}

@Serializable
data class AdBlock(
    val length: Int,
    val adType: Int,
    val typeName: String,
    val bytesHex: List<String>,
    val description: String,
    val asciiPreview: String = "",
    val colorHex: Long = 0xFF38BDF8
)

data class ScannedDevice(
    val address: String,
    val name: String,
    val transport: DeviceTransport,
    val addressType: AddressType,
    val vendor: String,
    val rawRssi: Int,
    val smoothedRssi: Float,
    val estimatedDistanceMeters: Float,
    val advIntervalMs: Long,
    val connectable: Boolean,
    val scannable: Boolean = true,
    val isExtended: Boolean = false,
    val primaryPhy: BlePhy = BlePhy.PHY_1M,
    val secondaryPhy: BlePhy? = null,
    val txPowerDbm: Int? = null,
    val advertisingSid: Int? = null,
    val periodicIntervalMs: Int? = null,
    val classOfDevice: String? = null,
    val serviceUuids: List<String> = emptyList(),
    val decodedSummary: String = "",
    val rawAdBytes: ByteArray = ByteArray(0),
    val adBlocks: List<AdBlock> = emptyList(),
    val isFavorite: Boolean = false,
    val isDemo: Boolean = false,
    val lastSeenNs: Long = System.nanoTime(),
    val rssiHistory: List<Float> = emptyList(),
    val rawRssiHistory: List<Float> = emptyList()
) {
    val phyLabel: String
        get() = if (transport == DeviceTransport.CLASSIC) {
            "BR/EDR"
        } else if (secondaryPhy != null && secondaryPhy != primaryPhy) {
            "${primaryPhy.label} → ${secondaryPhy.label}"
        } else {
            primaryPhy.label
        }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ScannedDevice) return false
        return address == other.address &&
            rawRssi == other.rawRssi &&
            smoothedRssi == other.smoothedRssi &&
            isFavorite == other.isFavorite &&
            lastSeenNs == other.lastSeenNs &&
            rawAdBytes.contentEquals(other.rawAdBytes)
    }

    override fun hashCode(): Int {
        var result = address.hashCode()
        result = 31 * result + rawRssi
        result = 31 * result + lastSeenNs.hashCode()
        return result
    }
}

data class GattCharacteristicInfo(
    val uuid: String,
    val shortCode: String,
    val name: String,
    val serviceUuid: String,
    val properties: Set<GattProperty>,
    val isNotifyEnabled: Boolean = false,
    val cccdValue: String = "0x0000",
    val lastValue: ByteArray = ByteArray(0),
    val lastUpdateHz: Float = 0f,
    val isBoundTx: Boolean = false,
    val isBoundRx: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GattCharacteristicInfo) return false
        return uuid == other.uuid &&
            serviceUuid == other.serviceUuid &&
            isNotifyEnabled == other.isNotifyEnabled &&
            isBoundTx == other.isBoundTx &&
            isBoundRx == other.isBoundRx &&
            lastValue.contentEquals(other.lastValue)
    }

    override fun hashCode(): Int = uuid.hashCode() * 31 + lastValue.contentHashCode()
}

data class GattServiceInfo(
    val uuid: String,
    val shortCode: String,
    val name: String,
    val isPrimary: Boolean = true,
    val tag: String = "PRIMARY",
    val characteristics: List<GattCharacteristicInfo> = emptyList()
)

data class ConsoleEntry(
    val id: Long,
    val timestampNs: Long,
    val timestampLabel: String,
    val direction: LogDirection,
    val channel: String,
    val message: String,
    val rawBytes: ByteArray = ByteArray(0),
    val statusCode: Int = 0,
    val rttMs: Float? = null,
    val isHighlighted: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ConsoleEntry) return false
        return id == other.id
    }

    override fun hashCode(): Int = id.hashCode()
}

@Serializable
data class QuickCommand(
    val id: String,
    val label: String,
    val payloadHex: String,
    val trailer: TrailerMode = TrailerMode.CRC16_MODBUS,
    val accentColorHex: Long = 0xFF38BDF8,
    val simulateTimeout: Boolean = false
)

data class ConnectedSession(
    val sessionId: String,
    val deviceAddress: String,
    val deviceName: String,
    val transport: DeviceTransport,
    val isConnected: Boolean = true,
    val isDemo: Boolean = false,
    val mtu: Int = 247,
    val txPhy: BlePhy = BlePhy.PHY_2M,
    val rxPhy: BlePhy = BlePhy.PHY_2M,
    val priority: ConnectionPriorityMode = ConnectionPriorityMode.HIGH,
    val rssiDbm: Int = -46,
    val boundTxChar: String = "0xFF12",
    val boundRxChar: String = "0xFF11",
    val services: List<GattServiceInfo> = emptyList(),
    val consoleLog: List<ConsoleEntry> = emptyList(),
    val txCount: Int = 0,
    val rxCount: Int = 0,
    val ntfCount: Int = 0,
    val ntfRateHz: Float = 0f,
    val txRateBytesPerSec: Int = 0,
    val rxRateBytesPerSec: Int = 0,
    val lastTxNs: Long = 0L,
    val lastRxNs: Long = 0L,
    val lastNtfNs: Long = 0L,
    val lastStatusText: String = "",
    val lastStatusRttMs: Float? = null,
    val lastStatusError: Boolean = false
)

@Serializable
enum class FieldType {
    U8,
    I8,
    U16_LE,
    I16_LE,
    U16_BE,
    I16_BE,
    U32_LE,
    I32_LE,
    F32_LE,
    F32_BE,
    BITFIELD8
}

@Serializable
data class SchemaField(
    val name: String,
    val offset: Int,
    val type: FieldType,
    val unit: String = "",
    val scale: Double = 1.0,
    val valueOffset: Double = 0.0,
    val colorHex: Long = 0xFF22C55E,
    val bitLabels: Map<Int, String> = emptyMap()
)

@Serializable
data class ProtocolSchema(
    val name: String,
    val transport: String = "ble_notify",
    val headerHex: String = "AA 55",
    val checksum: String = "crc16_modbus",
    val frameLength: Int = 15,
    val fields: List<SchemaField> = emptyList()
)

data class DecodedFrame(
    val timestampNs: Long,
    val rawBytes: ByteArray,
    val checksumValid: Boolean,
    val values: Map<String, Double>,
    val bitfields: Map<String, Int> = emptyMap()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodedFrame) return false
        return timestampNs == other.timestampNs && rawBytes.contentEquals(other.rawBytes)
    }

    override fun hashCode(): Int = timestampNs.hashCode()
}

data class ChannelStats(
    val name: String,
    val unit: String,
    val colorHex: Long,
    val visible: Boolean = true,
    val current: Float = 0f,
    val min: Float = 0f,
    val max: Float = 0f,
    val avg: Float = 0f,
    val hz: Float = 100f
)

enum class TriggerEdge(val label: String) {
    AUTO("Auto Roll"),
    RISING("↗ Rising"),
    FALLING("↘ Falling")
}

data class BenchmarkMetrics(
    val isRunning: Boolean = false,
    val progress: Float = 0f,
    val mtu: Int = 247,
    val phy: BlePhy = BlePhy.PHY_2M,
    val priority: ConnectionPriorityMode = ConnectionPriorityMode.HIGH,
    val txThroughputKBs: Float = 62.5f,
    val rxThroughputKBs: Float = 78.4f,
    val packetsPerSecond: Int = 324,
    val totalPackets: Int = 5000,
    val lostPackets: Int = 1,
    val outOfOrderPackets: Int = 0,
    val estimatedConnIntervalMs: Float = 7.5f,
    val jitterHistogramBins: List<Float> = listOf(2f, 6f, 18f, 92f, 24f, 5f, 3f, 14f, 6f, 2f, 1f, 2f)
) {
    val lossPercent: Float
        get() = if (totalPackets == 0) 0f else (lostPackets * 100f) / totalPackets
}

@Serializable
enum class MacroStepType {
    SCAN_MATCH,
    CONNECT,
    NEGOTIATE_LINK,
    ENABLE_NOTIFY,
    WRITE,
    WAIT_NOTIFY,
    ASSERT,
    DELAY
}

enum class MacroStepStatus {
    IDLE,
    RUNNING,
    PASS,
    FAIL
}

@Serializable
data class MacroStep(
    val id: Int,
    val type: MacroStepType,
    val title: String,
    val detail: String,
    val expectedHex: String = "",
    val timeoutMs: Long = 1000L,
    @kotlinx.serialization.Transient
    val status: MacroStepStatus = MacroStepStatus.IDLE,
    @kotlinx.serialization.Transient
    val elapsedMs: Long = 0L,
    @kotlinx.serialization.Transient
    val evidence: String = ""
)

@Serializable
data class MacroProject(
    val name: String,
    val version: String = "1.0",
    val targetFilter: String,
    val steps: List<MacroStep>
)

enum class VirtualPeripheralTemplate(val title: String, val subtitle: String, val serviceUuid: String) {
    FOC_MOTOR("FOC Motor", "Multi-ch binary stream", "0000FF10-0000-1000-8000-00805F9B34FB"),
    NORDIC_UART("Nordic UART", "Virtual serial (NUS)", "6E400001-B5A3-F393-E0A9-E50E24DCCA9E"),
    HEART_RATE("Heart Rate", "0x180D HR monitor", "0000180D-0000-1000-8000-00805F9B34FB"),
    BATTERY_INFO("Battery & Info", "0x180F standard", "0000180F-0000-1000-8000-00805F9B34FB")
}

data class ByteHeatmapCell(
    val offset: Int,
    val sampleHex: String,
    val variance: Float, // 0.0 = constant, 1.0 = high entropy
    val roleHint: String,
    val colorHex: Long
)

data class AiInferenceResult(
    val confidencePercent: Int,
    val frameLength: Int,
    val detectedHeader: String,
    val detectedChecksum: String,
    val inferredFields: List<String>,
    val suggestedSchema: ProtocolSchema,
    val generatedPrompt: String
)

data class GattErrorDiagnostic(
    val code: Int,
    val name: String,
    val summaryZh: String,
    val summaryEn: String,
    val causes: List<String>,
    val causesEn: List<String> = emptyList(),
    val recommendedAction: String,
    val recommendedActionEn: String = ""
)

object ProProductIds {
    const val LIFETIME = "eu.w0x7ce.bledebugger.pro.lifetime"
    const val YEARLY = "eu.w0x7ce.bledebugger.pro.yearly"
}
