package eu.w0x7ce.bledebugger.core.protocol

import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Base64
import eu.w0x7ce.bledebugger.core.model.PayloadFormat
import eu.w0x7ce.bledebugger.core.model.TrailerMode

/**
 * Industrial checksum algorithms (CRC8, CRC16-Modbus, CRC16-CCITT, SUM8, XOR8)
 * and multi-format payload encoder/decoder (HEX / UTF-8 / ASCII / Base64 / u16 / i16 / f32).
 */
object ChecksumEngine {

    fun crc8(data: ByteArray, length: Int = data.size): Int {
        var crc = 0x00
        for (i in 0 until length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 0x80) != 0) ((crc shl 1) xor 0x07) and 0xFF else (crc shl 1) and 0xFF
            }
        }
        return crc and 0xFF
    }

    fun crc16Modbus(data: ByteArray, length: Int = data.size): Int {
        var crc = 0xFFFF
        for (i in 0 until length) {
            crc = crc xor (data[i].toInt() and 0xFF)
            repeat(8) {
                crc = if ((crc and 0x0001) != 0) (crc ushr 1) xor 0xA001 else crc ushr 1
            }
        }
        return crc and 0xFFFF
    }

    fun crc16Ccitt(data: ByteArray, length: Int = data.size): Int {
        var crc = 0xFFFF
        for (i in 0 until length) {
            crc = crc xor ((data[i].toInt() and 0xFF) shl 8)
            repeat(8) {
                crc = if ((crc and 0x8000) != 0) ((crc shl 1) xor 0x1021) and 0xFFFF else (crc shl 1) and 0xFFFF
            }
        }
        return crc and 0xFFFF
    }

    fun sum8(data: ByteArray, length: Int = data.size): Int {
        var sum = 0
        for (i in 0 until length) {
            sum += data[i].toInt() and 0xFF
        }
        return sum and 0xFF
    }

    fun xor8(data: ByteArray, length: Int = data.size): Int {
        var x = 0
        for (i in 0 until length) {
            x = x xor (data[i].toInt() and 0xFF)
        }
        return x and 0xFF
    }

    fun appendTrailer(payload: ByteArray, trailer: TrailerMode): ByteArray {
        return when (trailer) {
            TrailerMode.NONE -> payload
            TrailerMode.CRLF -> payload + byteArrayOf(0x0D, 0x0A)
            TrailerMode.CRC8 -> payload + byteArrayOf(crc8(payload).toByte())
            TrailerMode.SUM8 -> payload + byteArrayOf(sum8(payload).toByte())
            TrailerMode.XOR8 -> payload + byteArrayOf(xor8(payload).toByte())
            TrailerMode.CRC16_MODBUS -> {
                val crc = crc16Modbus(payload)
                payload + byteArrayOf((crc and 0xFF).toByte(), ((crc ushr 8) and 0xFF).toByte())
            }
            TrailerMode.CRC16_CCITT -> {
                val crc = crc16Ccitt(payload)
                payload + byteArrayOf(((crc ushr 8) and 0xFF).toByte(), (crc and 0xFF).toByte())
            }
        }
    }

    fun verifyChecksum(frame: ByteArray, algorithm: String): Boolean {
        return when (algorithm.lowercase()) {
            "none", "" -> true
            "sum8" -> frame.size >= 2 && sum8(frame, frame.size - 1) == (frame.last().toInt() and 0xFF)
            "xor8" -> frame.size >= 2 && xor8(frame, frame.size - 1) == (frame.last().toInt() and 0xFF)
            "crc8" -> frame.size >= 2 && crc8(frame, frame.size - 1) == (frame.last().toInt() and 0xFF)
            "crc16_modbus" -> {
                if (frame.size < 3) return false
                val expected = crc16Modbus(frame, frame.size - 2)
                val actual = (frame[frame.size - 2].toInt() and 0xFF) or
                    ((frame[frame.size - 1].toInt() and 0xFF) shl 8)
                expected == actual
            }
            "crc16_ccitt" -> {
                if (frame.size < 3) return false
                val expected = crc16Ccitt(frame, frame.size - 2)
                val actual = ((frame[frame.size - 2].toInt() and 0xFF) shl 8) or
                    (frame[frame.size - 1].toInt() and 0xFF)
                expected == actual
            }
            else -> true
        }
    }

    fun parseHex(input: String): ByteArray {
        val clean = input.replace(Regex("[^0-9A-Fa-f]"), "")
        if (clean.isEmpty()) return ByteArray(0)
        val padded = if (clean.length % 2 == 1) "0$clean" else clean
        return ByteArray(padded.length / 2) { i ->
            padded.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }

    fun toHex(bytes: ByteArray, separator: String = " "): String =
        bytes.joinToString(separator) { "%02X".format(it.toInt() and 0xFF) }

    fun toAsciiPreview(bytes: ByteArray): String = buildString {
        bytes.forEach { b ->
            val v = b.toInt() and 0xFF
            append(if (v in 32..126) v.toChar() else '.')
        }
    }

    fun formatBytes(bytes: ByteArray, format: PayloadFormat): String {
        if (bytes.isEmpty()) return "<empty>"
        return when (format) {
            PayloadFormat.HEX -> toHex(bytes)
            PayloadFormat.UTF8 -> bytes.toString(Charsets.UTF_8)
                .replace("\r", "\\r")
                .replace("\n", "\\n")
            PayloadFormat.ASCII -> toAsciiPreview(bytes)
            PayloadFormat.BASE64 -> Base64.getEncoder().encodeToString(bytes)
            PayloadFormat.U16_LE -> {
                val values = mutableListOf<Int>()
                var i = 0
                while (i + 1 < bytes.size) {
                    val v = (bytes[i].toInt() and 0xFF) or ((bytes[i + 1].toInt() and 0xFF) shl 8)
                    values.add(v)
                    i += 2
                }
                values.joinToString(", ")
            }
            PayloadFormat.I16_LE -> {
                val values = mutableListOf<Short>()
                val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                while (buf.remaining() >= 2) values.add(buf.short)
                values.joinToString(", ")
            }
            PayloadFormat.F32_LE -> {
                val values = mutableListOf<String>()
                val buf = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
                while (buf.remaining() >= 4) values.add("%.3f".format(buf.float))
                values.joinToString(", ")
            }
        }
    }
}
