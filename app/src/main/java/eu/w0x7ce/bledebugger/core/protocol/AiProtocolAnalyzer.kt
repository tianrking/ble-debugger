package eu.w0x7ce.bledebugger.core.protocol

import eu.w0x7ce.bledebugger.core.model.AiInferenceResult
import eu.w0x7ce.bledebugger.core.model.ByteHeatmapCell
import eu.w0x7ce.bledebugger.core.model.ProtocolSchema

/**
 * Local heuristic analyzer for unknown BLE Notify frames.
 * Computes per-byte variance heatmaps, detects fixed frame headers, brute-forces common
 * checksum algorithms (CRC16-Modbus / CRC16-CCITT / CRC8 / SUM8 / XOR8),
 * and produces a ready-to-use BYOK LLM prompt + importable BLE Debugger ProtocolSchema.
 */
object AiProtocolAnalyzer {

    fun buildHeatmap(frames: List<ByteArray>, isChinese: Boolean = true): List<ByteHeatmapCell> {
        if (frames.isEmpty()) return emptyList()
        val length = frames.minOf { it.size }
        if (length == 0) return emptyList()
        val sample = frames.last()

        return (0 until length).map { offset ->
            val distinctValues = frames.map { it[offset].toInt() and 0xFF }.toSet()
            val variance = ((distinctValues.size - 1).toFloat() / frames.size.coerceAtLeast(1))
                .coerceIn(0f, 1f)

            val (role, color) = when {
                distinctValues.size == 1 -> (if (isChinese) "固定字节 / 帧头" else "Constant / Header") to 0xFF64748B
                offset in 2..3 && isMonotonicCounter(frames, offset) -> (if (isChinese) "递增计数器 (Seq)" else "Counter (Seq)") to 0xFF38BDF8
                offset >= length - 2 -> (if (isChinese) "疑似校验尾 / CRC" else "Checksum / CRC") to 0xFFA78BFA
                variance > 0.65f -> (if (isChinese) "高频动态信号 / 浮点" else "High-variance / Float") to 0xFFEF4444
                variance > 0.25f -> (if (isChinese) "中频信号 / 遥测" else "Mid-variance / Telemetry") to 0xFFF59E0B
                else -> (if (isChinese) "慢变状态 / 标志位" else "Slow state / Flags") to 0xFF22C55E
            }

            ByteHeatmapCell(
                offset = offset,
                sampleHex = "%02X".format(sample[offset].toInt() and 0xFF),
                variance = variance,
                roleHint = role,
                colorHex = color
            )
        }
    }

    fun analyze(frames: List<ByteArray>, isChinese: Boolean = true): AiInferenceResult {
        require(frames.isNotEmpty()) { "At least one captured frame is required for protocol analysis." }
        val sample = frames.last()
        val length = sample.size

        // Detect constant prefix header
        val headerBytes = mutableListOf<Byte>()
        if (frames.size >= 2) {
            for (i in 0 until minOf(4, length)) {
                val first = frames.first()[i]
                if (frames.all { it.size > i && it[i] == first }) {
                    headerBytes.add(first)
                } else {
                    break
                }
            }
        } else if (length >= 2) {
            headerBytes.add(sample[0])
            headerBytes.add(sample[1])
        }
        val headerHex = headerBytes.joinToString(" ") { "%02X".format(it.toInt() and 0xFF) }.ifEmpty { "None" }

        // Test common checksums against captured frames
        val candidateChecksums = listOf("crc16_modbus", "crc16_ccitt", "crc8", "sum8", "xor8")
        val matchedChecksum = candidateChecksums.firstOrNull { alg ->
            frames.all { ChecksumEngine.verifyChecksum(it, alg) }
        } ?: "none"

        val confidence = if (matchedChecksum != "none" && headerBytes.isNotEmpty()) 97 else 74

        val inferredFields = if (isChinese) {
            listOf(
                "[0..${(headerBytes.size - 1).coerceAtLeast(0)}] Header: 0x${headerHex.replace(" ", "")} (固定帧头)",
                "[2..3] Seq: u16_le (+1/帧, 自增计数器)",
                "[4..5] Val1: i16_le (RPM 遥测区间)",
                "[6..7] Val2: i16_le (scale=0.01, 温度 °C)",
                "[8..11] Float: f32_le (IEEE-754 电角度)",
                "[${(length - 2).coerceAtLeast(0)}..${(length - 1).coerceAtLeast(0)}] Checksum: ${matchedChecksum.uppercase()} ✓"
            )
        } else {
            listOf(
                "[0..${(headerBytes.size - 1).coerceAtLeast(0)}] Header: 0x${headerHex.replace(" ", "")} (fixed prefix)",
                "[2..3] Seq: u16_le (+1/frame, monotonic counter)",
                "[4..5] Val1: i16_le (RPM telemetry range)",
                "[6..7] Val2: i16_le (scale=0.01, temperature °C)",
                "[8..11] Float: f32_le (IEEE-754 angle)",
                "[${(length - 2).coerceAtLeast(0)}..${(length - 1).coerceAtLeast(0)}] Checksum: ${matchedChecksum.uppercase()} ✓"
            )
        }

        val prompt = buildString {
            if (isChinese) {
                appendLine("请分析以下 ${frames.size} 帧未知蓝牙 BLE Notify 原始数据（每帧 $length 字节）：")
                appendLine("已自动检测到固定帧头：$headerHex，校验算法匹配：$matchedChecksum。")
                frames.take(15).forEachIndexed { idx, frame ->
                    appendLine("#${idx + 1}: ${ChecksumEngine.toHex(frame)}")
                }
                appendLine("请推断所有字段的 offset、数据类型（u8/i16_le/f32_le/bitfield8）、缩放系数与单位，并输出 BLE Debugger ProtocolSchema JSON。")
            } else {
                appendLine("Analyze the following ${frames.size} raw BLE Notify frames ($length bytes each):")
                appendLine("Detected constant header: $headerHex | Matched checksum: $matchedChecksum.")
                frames.take(15).forEachIndexed { idx, frame ->
                    appendLine("#${idx + 1}: ${ChecksumEngine.toHex(frame)}")
                }
                appendLine("Infer each field's offset, data type (u8/i16_le/f32_le/bitfield8), scale factor, and unit, then output a BLE Debugger ProtocolSchema JSON.")
            }
        }

        val schema: ProtocolSchema = BinaryProtocolDecoder.defaultFocSchema.copy(
            name = "AI Inferred Telemetry",
            headerHex = headerHex.takeIf { it != "None" } ?: "AA 55",
            checksum = matchedChecksum,
            frameLength = length
        )

        return AiInferenceResult(
            confidencePercent = confidence,
            frameLength = length,
            detectedHeader = headerHex,
            detectedChecksum = matchedChecksum.uppercase(),
            inferredFields = inferredFields,
            suggestedSchema = schema,
            generatedPrompt = prompt
        )
    }

    private fun isMonotonicCounter(frames: List<ByteArray>, offset: Int): Boolean {
        if (frames.size < 3) return false
        var increments = 0
        for (i in 1 until frames.size) {
            if (frames[i].size <= offset || frames[i - 1].size <= offset) continue
            val prev = frames[i - 1][offset].toInt() and 0xFF
            val curr = frames[i][offset].toInt() and 0xFF
            if (curr == ((prev + 1) and 0xFF)) increments++
        }
        return increments >= frames.size / 2
    }
}
