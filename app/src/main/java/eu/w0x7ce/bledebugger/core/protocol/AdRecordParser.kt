package eu.w0x7ce.bledebugger.core.protocol

import eu.w0x7ce.bledebugger.core.dict.BluetoothDictionaries
import eu.w0x7ce.bledebugger.core.model.AdBlock
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Parses BLE raw scanRecord bytes into color-coded TLV blocks (Length | AD Type | Payload)
 * and runs built-in protocol decoders: iBeacon, Eddystone, Apple Continuity, BTHome v2,
 * RuuviTag RAWv2 (Data Format 5), and Nordic UART (NUS).
 */
object AdRecordParser {

    data class ParsedAdResult(
        val blocks: List<AdBlock>,
        val decodedSummary: String,
        val vendorName: String? = null
    )

    fun parse(rawBytes: ByteArray): ParsedAdResult {
        val blocks = mutableListOf<AdBlock>()
        var summary = ""
        var vendorName: String? = null
        var i = 0

        while (i < rawBytes.size) {
            val len = rawBytes[i].toInt() and 0xFF
            if (len == 0) break
            val end = (i + 1 + len).coerceAtMost(rawBytes.size)
            if (i + 1 >= rawBytes.size) break

            val adType = rawBytes[i + 1].toInt() and 0xFF
            val payloadStart = i + 2
            val payload = if (payloadStart < end) rawBytes.copyOfRange(payloadStart, end) else ByteArray(0)
            val fullSlice = rawBytes.copyOfRange(i, end)

            val (typeName, desc, color) = when (adType) {
                0x01 -> Triple("Flags", describeFlags(payload), 0xFF38BDF8)
                0x02, 0x03 -> Triple("16-bit Service UUIDs", describeUuid16List(payload), 0xFF22C55E)
                0x06, 0x07 -> Triple("128-bit Service UUIDs", describeUuid128List(payload), 0xFF22C55E)
                0x08, 0x09 -> Triple("Local Name", "\"${payload.toString(Charsets.UTF_8)}\"", 0xFFF59E0B)
                0x0A -> Triple(
                    "TX Power Level",
                    "${payload.firstOrNull()?.toInt() ?: 0} dBm",
                    0xFFF59E0B
                )
                0x16 -> {
                    val decoded = decodeServiceData(payload)
                    if (summary.isEmpty() && decoded.second.isNotEmpty()) summary = decoded.second
                    Triple("Service Data (16-bit)", decoded.first, 0xFF22C55E)
                }
                0xFF -> {
                    val mfg = decodeManufacturerData(payload)
                    if (mfg.vendor != null) vendorName = mfg.vendor
                    if (mfg.summary.isNotEmpty()) summary = mfg.summary
                    Triple("Manufacturer Specific", mfg.description, 0xFFA78BFA)
                }
                else -> Triple(
                    "AD 0x${adType.toString(16).uppercase().padStart(2, '0')}",
                    "${payload.size} bytes payload",
                    0xFF8B9BB4
                )
            }

            blocks.add(
                AdBlock(
                    length = len,
                    adType = adType,
                    typeName = typeName,
                    bytesHex = fullSlice.map { "%02X".format(it.toInt() and 0xFF) },
                    description = desc,
                    asciiPreview = ChecksumEngine.toAsciiPreview(payload),
                    colorHex = color
                )
            )
            i = end
        }

        return ParsedAdResult(blocks = blocks, decodedSummary = summary, vendorName = vendorName)
    }

    private fun describeFlags(payload: ByteArray): String {
        val f = payload.firstOrNull()?.toInt()?.and(0xFF) ?: return "Empty"
        val items = mutableListOf<String>()
        if ((f and 0x01) != 0) items.add("LE Limited")
        if ((f and 0x02) != 0) items.add("LE General Discoverable")
        if ((f and 0x04) != 0) items.add("BR/EDR Not Supported")
        return items.joinToString(", ").ifEmpty { "0x%02X".format(f) }
    }

    private fun describeUuid16List(payload: ByteArray): String {
        val names = mutableListOf<String>()
        var idx = 0
        while (idx + 1 < payload.size) {
            val uuid = (payload[idx].toInt() and 0xFF) or ((payload[idx + 1].toInt() and 0xFF) shl 8)
            val hex = "0x%04X".format(uuid)
            val name = BluetoothDictionaries.standardServices16[uuid]
            names.add(if (name != null) "$hex ($name)" else hex)
            idx += 2
        }
        return names.joinToString(", ")
    }

    private fun describeUuid128List(payload: ByteArray): String {
        if (payload.size < 16) return ChecksumEngine.toHex(payload)
        val rev = payload.copyOfRange(0, 16).reversedArray()
        val hex = rev.joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        val uuidStr = "${hex.substring(0, 8)}-${hex.substring(8, 12)}-${hex.substring(12, 16)}-${hex.substring(16, 20)}-${hex.substring(20, 32)}"
        val name = BluetoothDictionaries.lookupServiceName(uuidStr)
        return "$name ($uuidStr)"
    }

    private fun decodeServiceData(payload: ByteArray): Pair<String, String> {
        if (payload.size < 2) return ChecksumEngine.toHex(payload) to ""
        val uuid16 = (payload[0].toInt() and 0xFF) or ((payload[1].toInt() and 0xFF) shl 8)
        val data = payload.copyOfRange(2, payload.size)
        return when (uuid16) {
            0xFEAA -> {
                val frameType = data.firstOrNull()?.toInt()?.and(0xFF) ?: -1
                val frameName = when (frameType) {
                    0x00 -> "Eddystone-UID"
                    0x10 -> "Eddystone-URL"
                    0x20 -> "Eddystone-TLM"
                    else -> "Eddystone (0x%02X)".format(frameType)
                }
                "$frameName · ${ChecksumEngine.toHex(data)}" to frameName
            }
            0xFCD2 -> "BTHome v2 · ${ChecksumEngine.toHex(data)}" to "BTHome v2 Sensor"
            0xFE95 -> "Xiaomi MiBeacon · ${ChecksumEngine.toHex(data)}" to "MiBeacon"
            else -> "0x%04X · ${ChecksumEngine.toHex(data)}".format(uuid16) to ""
        }
    }

    private data class MfgDecoded(val vendor: String?, val description: String, val summary: String)

    private fun decodeManufacturerData(payload: ByteArray): MfgDecoded {
        if (payload.size < 2) return MfgDecoded(null, ChecksumEngine.toHex(payload), "")
        val companyId = (payload[0].toInt() and 0xFF) or ((payload[1].toInt() and 0xFF) shl 8)
        val vendor = BluetoothDictionaries.lookupCompanyId(companyId)
        val body = payload.copyOfRange(2, payload.size)

        // Apple iBeacon (0x004C, 0x02, 0x15)
        if (companyId == 0x004C && body.size >= 23 && body[0] == 0x02.toByte() && body[1] == 0x15.toByte()) {
            val major = ((body[18].toInt() and 0xFF) shl 8) or (body[19].toInt() and 0xFF)
            val minor = ((body[20].toInt() and 0xFF) shl 8) or (body[21].toInt() and 0xFF)
            val txPwr = body[22].toInt()
            val summary = "iBeacon · Major $major / Minor $minor · TX ${txPwr}dBm"
            return MfgDecoded(vendor, summary, summary)
        }

        // Apple Continuity Proximity Pairing / AirPods (0x004C, 0x07)
        if (companyId == 0x004C && body.isNotEmpty() && body[0] == 0x07.toByte()) {
            val summary = "Apple Continuity · Proximity Pairing (AirPods)"
            return MfgDecoded(vendor, summary, summary)
        }

        // RuuviTag RAWv2 (Data Format 5, Company ID 0x0499)
        if (companyId == 0x0499 && body.size >= 15 && body[0] == 0x05.toByte()) {
            val buf = ByteBuffer.wrap(body).order(ByteOrder.BIG_ENDIAN)
            val tempRaw = buf.getShort(1)
            val humRaw = buf.getShort(3).toInt() and 0xFFFF
            val pressRaw = buf.getShort(5).toInt() and 0xFFFF
            val tempC = tempRaw * 0.005
            val humPct = humRaw * 0.0025
            val pressHpa = (pressRaw + 50000) / 100.0
            val summary = "Ruuvi RAWv2 · %.2f°C · %.1f%%RH · %.1fhPa".format(tempC, humPct, pressHpa)
            return MfgDecoded(vendor, summary, summary)
        }

        return MfgDecoded(
            vendor = vendor,
            description = "Company 0x%04X (%s) · %s".format(companyId, vendor, ChecksumEngine.toHex(body)),
            summary = ""
        )
    }
}
