package eu.w0x7ce.bledebugger.core.protocol

import eu.w0x7ce.bledebugger.core.model.DecodedFrame
import eu.w0x7ce.bledebugger.core.model.FieldType
import eu.w0x7ce.bledebugger.core.model.ProtocolSchema
import eu.w0x7ce.bledebugger.core.model.SchemaField
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Dual-mode protocol decoder:
 * - Mode A: VOFA+ FireWater / Arduino Serial Plotter text streams ("pitch:12.3,roll:-4.5\n" or "12.3,-4.5\n")
 * - Mode B: Declarative Binary Struct Schema (frame header, CRC check, LE/BE typed extraction, scale/offset, bitfield8)
 */
object BinaryProtocolDecoder {

    val defaultFocSchema = ProtocolSchema(
        name = "FOC Motor Telemetry",
        transport = "ble_notify",
        headerHex = "AA 55",
        checksum = "crc16_modbus",
        frameLength = 15,
        fields = listOf(
            SchemaField("seq", offset = 2, type = FieldType.U16_LE, unit = "pkt", colorHex = 0xFF8B9BB4),
            SchemaField("rpm", offset = 4, type = FieldType.I16_LE, unit = "RPM", scale = 1.0, colorHex = 0xFF22C55E),
            SchemaField("temp", offset = 6, type = FieldType.I16_LE, unit = "°C", scale = 0.01, colorHex = 0xFFF59E0B),
            SchemaField("angle", offset = 8, type = FieldType.F32_LE, unit = "deg", scale = 1.0, colorHex = 0xFF38BDF8),
            SchemaField(
                name = "flags",
                offset = 12,
                type = FieldType.BITFIELD8,
                colorHex = 0xFFEF4444,
                bitLabels = mapOf(
                    0 to "ENABLED",
                    1 to "OVER_VOLT",
                    2 to "OVER_CURR",
                    3 to "OVER_TEMP"
                )
            )
        )
    )

    /**
     * Mode A: Parse VOFA+ FireWater / Arduino Serial Plotter text line.
     * Supports both "pitch:12.3,roll:-4.5,yaw:0.8" and "12.3,-4.5,0.8".
     */
    fun parseTextLine(line: String, timestampNs: Long = System.nanoTime()): Map<String, Double> {
        val cleaned = line.trim()
        if (cleaned.isEmpty()) return emptyMap()
        val tokens = cleaned.split(",", ";", " ", "\t").filter { it.isNotBlank() }
        val result = linkedMapOf<String, Double>()
        tokens.forEachIndexed { index, token ->
            if (":" in token) {
                val parts = token.split(":", limit = 2)
                val key = parts[0].trim()
                val value = parts[1].trim().toDoubleOrNull()
                if (key.isNotEmpty() && value != null) result[key] = value
            } else {
                val value = token.toDoubleOrNull()
                if (value != null) result["ch${index + 1}"] = value
            }
        }
        return result
    }

    /**
     * Mode B: Decode a single binary frame according to the declared ProtocolSchema.
     */
    fun decodeBinaryFrame(
        rawBytes: ByteArray,
        schema: ProtocolSchema,
        timestampNs: Long = System.nanoTime()
    ): DecodedFrame? {
        val header = ChecksumEngine.parseHex(schema.headerHex)
        val startOffset = if (header.isEmpty()) 0 else findHeader(rawBytes, header)
        if (startOffset < 0) return null
        val frameEnd = startOffset + schema.frameLength
        val frame = if (schema.frameLength > 0 && frameEnd <= rawBytes.size) {
            rawBytes.copyOfRange(startOffset, frameEnd)
        } else {
            rawBytes.copyOfRange(startOffset, rawBytes.size)
        }

        val crcOk = ChecksumEngine.verifyChecksum(frame, schema.checksum)
        val values = linkedMapOf<String, Double>()
        val bitfields = linkedMapOf<String, Int>()

        schema.fields.forEach { field ->
            if (field.type == FieldType.BITFIELD8) {
                if (field.offset < frame.size) {
                    bitfields[field.name] = frame[field.offset].toInt() and 0xFF
                }
            } else {
                extractNumeric(frame, field)?.let { v ->
                    values[field.name] = v * field.scale + field.valueOffset
                }
            }
        }

        return DecodedFrame(
            timestampNs = timestampNs,
            rawBytes = frame,
            checksumValid = crcOk,
            values = values,
            bitfields = bitfields
        )
    }

    /**
     * Encodes a realistic FOC Motor Telemetry frame matching [defaultFocSchema]
     * (used by both the zero-hardware Demo Generator and the GATT Server Simulator).
     */
    fun encodeFocFrame(
        seq: Int,
        rpm: Int,
        tempC: Float,
        angleDeg: Float,
        flags: Int
    ): ByteArray {
        val body = ByteArray(13)
        val buf = ByteBuffer.wrap(body).order(ByteOrder.LITTLE_ENDIAN)
        buf.put(0xAA.toByte())
        buf.put(0x55.toByte())
        buf.putShort(seq.toShort())
        buf.putShort(rpm.toShort())
        buf.putShort((tempC * 100f).toInt().toShort())
        buf.putFloat(angleDeg)
        buf.put(flags.toByte())
        val crc = ChecksumEngine.crc16Modbus(body)
        return body + byteArrayOf((crc and 0xFF).toByte(), ((crc ushr 8) and 0xFF).toByte())
    }

    private fun extractNumeric(frame: ByteArray, field: SchemaField): Double? {
        val o = field.offset
        return when (field.type) {
            FieldType.U8 -> if (o + 1 <= frame.size) (frame[o].toInt() and 0xFF).toDouble() else null
            FieldType.I8 -> if (o + 1 <= frame.size) frame[o].toDouble() else null
            FieldType.U16_LE -> if (o + 2 <= frame.size) {
                ((frame[o].toInt() and 0xFF) or ((frame[o + 1].toInt() and 0xFF) shl 8)).toDouble()
            } else null
            FieldType.I16_LE -> if (o + 2 <= frame.size) {
                ByteBuffer.wrap(frame, o, 2).order(ByteOrder.LITTLE_ENDIAN).short.toDouble()
            } else null
            FieldType.U16_BE -> if (o + 2 <= frame.size) {
                (((frame[o].toInt() and 0xFF) shl 8) or (frame[o + 1].toInt() and 0xFF)).toDouble()
            } else null
            FieldType.I16_BE -> if (o + 2 <= frame.size) {
                ByteBuffer.wrap(frame, o, 2).order(ByteOrder.BIG_ENDIAN).short.toDouble()
            } else null
            FieldType.U32_LE -> if (o + 4 <= frame.size) {
                (ByteBuffer.wrap(frame, o, 4).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL).toDouble()
            } else null
            FieldType.I32_LE -> if (o + 4 <= frame.size) {
                ByteBuffer.wrap(frame, o, 4).order(ByteOrder.LITTLE_ENDIAN).int.toDouble()
            } else null
            FieldType.F32_LE -> if (o + 4 <= frame.size) {
                ByteBuffer.wrap(frame, o, 4).order(ByteOrder.LITTLE_ENDIAN).float.toDouble()
            } else null
            FieldType.F32_BE -> if (o + 4 <= frame.size) {
                ByteBuffer.wrap(frame, o, 4).order(ByteOrder.BIG_ENDIAN).float.toDouble()
            } else null
            FieldType.BITFIELD8 -> null
        }
    }

    private fun findHeader(data: ByteArray, header: ByteArray): Int {
        if (header.size > data.size) return -1
        for (i in 0..(data.size - header.size)) {
            var matched = true
            for (j in header.indices) {
                if (data[i + j] != header[j]) {
                    matched = false
                    break
                }
            }
            if (matched) return i
        }
        return -1
    }
}
