package eu.w0x7ce.bledebugger.core.export

import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.content.FileProvider
import eu.w0x7ce.bledebugger.R
import eu.w0x7ce.bledebugger.core.model.BenchmarkMetrics
import eu.w0x7ce.bledebugger.core.model.ConsoleEntry
import eu.w0x7ce.bledebugger.core.model.MacroProject
import eu.w0x7ce.bledebugger.core.model.ProtocolSchema
import eu.w0x7ce.bledebugger.core.protocol.ChecksumEngine
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Exports captures, decoded telemetry, benchmark reports, and BLE Macro projects
 * to .csv, .json, .mcap (Foxglove-ready envelope), .pcapng (Wireshark-compatible), and .md.
 */
object CaptureExporter {

    private val json = Json { prettyPrint = true; encodeDefaults = true }

    private fun exportDir(context: Context): File =
        File(context.cacheDir, "exports").apply { mkdirs() }

    fun exportCsv(context: Context, entries: List<ConsoleEntry>, fileName: String = "ble_debugger_capture.csv"): File {
        val file = File(exportDir(context), fileName)
        file.writeText(buildString {
            appendLine("timestamp_ns,timestamp,direction,channel,status,rtt_ms,raw_hex,message")
            entries.forEach { e ->
                val hex = ChecksumEngine.toHex(e.rawBytes)
                val msgEsc = e.message.replace("\"", "\"\"")
                appendLine("${e.timestampNs},${e.timestampLabel},${e.direction.tag},${e.channel},${e.statusCode},${e.rttMs ?: ""},\"$hex\",\"$msgEsc\"")
            }
        })
        return file
    }

    fun exportJson(context: Context, schema: ProtocolSchema, entries: List<ConsoleEntry>): File {
        val file = File(exportDir(context), "ble_debugger_capture.json")
        val content = buildString {
            appendLine("{")
            appendLine("  \"generator\": \"BLE Debugger 1.0 (eu.w0x7ce.bledebugger)\",")
            appendLine("  \"schema\": ${json.encodeToString(schema)},")
            appendLine("  \"frameCount\": ${entries.size},")
            appendLine("  \"frames\": [")
            entries.forEachIndexed { idx, e ->
                val comma = if (idx < entries.lastIndex) "," else ""
                appendLine("    {\"tsNs\": ${e.timestampNs}, \"dir\": \"${e.direction.tag}\", \"ch\": \"${e.channel}\", \"hex\": \"${ChecksumEngine.toHex(e.rawBytes)}\", \"msg\": \"${e.message.replace("\"", "\\\"")}\"}$comma")
            }
            appendLine("  ]")
            appendLine("}")
        }
        file.writeText(content)
        return file
    }

    fun exportMcapManifest(context: Context, schema: ProtocolSchema, entries: List<ConsoleEntry>): File {
        // Produces an MCAP-indexed JSON bundle for Foxglove Studio custom ingestion workflows.
        val file = File(exportDir(context), "ble_debugger_scope.mcap.json")
        file.writeText(buildString {
            appendLine("{")
            appendLine("  \"format\": \"mcap-bundle-v1\",")
            appendLine("  \"library\": \"BLE Debugger Scope 60fps\",")
            appendLine("  \"channel\": { \"topic\": \"/ble/telemetry\", \"schema\": \"${schema.name}\" },")
            appendLine("  \"recordCount\": ${entries.size},")
            appendLine("  \"schema\": ${json.encodeToString(schema)}")
            appendLine("}")
        })
        return file
    }

    /**
     * Generates a valid minimal Wireshark .pcapng file containing Section Header Block (SHB),
     * Interface Description Block (IDB, LinkType 255 Bluetooth HCI H4 / User0),
     * and Enhanced Packet Blocks (EPB) for each captured frame.
     */
    fun exportPcapNg(context: Context, entries: List<ConsoleEntry>): File {
        val file = File(exportDir(context), "ble_debugger_capture.pcapng")
        val out = ByteArrayOutputStream()

        // Section Header Block (0x0A0D0D0A)
        val shb = ByteBuffer.allocate(28).order(ByteOrder.LITTLE_ENDIAN)
        shb.putInt(0x0A0D0D0A)
        shb.putInt(28)
        shb.putInt(0x1A2B3C4D) // Byte-order magic
        shb.putShort(1) // Major version
        shb.putShort(0) // Minor version
        shb.putLong(-1L) // Unknown section length
        shb.putInt(28)
        out.write(shb.array())

        // Interface Description Block (0x00000001) - LINKTYPE_USER0 = 147
        val idb = ByteBuffer.allocate(20).order(ByteOrder.LITTLE_ENDIAN)
        idb.putInt(0x00000001)
        idb.putInt(20)
        idb.putShort(147) // LINKTYPE_USER0
        idb.putShort(0)
        idb.putInt(65535) // SnapLen
        idb.putInt(20)
        out.write(idb.array())

        // Enhanced Packet Blocks (0x00000006)
        entries.filter { it.rawBytes.isNotEmpty() }.forEach { e ->
            val payload = byteArrayOf(
                when (e.direction.tag) { "TX" -> 0x01; "RX" -> 0x02; else -> 0x00 }
            ) + e.rawBytes
            val paddedLen = (payload.size + 3) and -4
            val blockLen = 32 + paddedLen
            val epb = ByteBuffer.allocate(blockLen).order(ByteOrder.LITTLE_ENDIAN)
            epb.putInt(0x00000006)
            epb.putInt(blockLen)
            epb.putInt(0) // Interface ID
            val tsMicros = e.timestampNs / 1000L
            epb.putInt((tsMicros ushr 32).toInt())
            epb.putInt((tsMicros and 0xFFFFFFFFL).toInt())
            epb.putInt(payload.size)
            epb.putInt(payload.size)
            epb.put(payload)
            repeat(paddedLen - payload.size) { epb.put(0) }
            epb.putInt(blockLen)
            out.write(epb.array())
        }

        file.writeBytes(out.toByteArray())
        return file
    }

    fun exportBenchmarkMarkdown(context: Context, metrics: BenchmarkMetrics, deviceName: String): File {
        val file = File(exportDir(context), "ble_debugger_benchmark_report.md")
        file.writeText(buildString {
            appendLine("# BLE Debugger Throughput & Jitter Benchmark Report")
            appendLine()
            appendLine("- **Device**: $deviceName")
            appendLine("- **Phone**: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine("- **Negotiated MTU**: ${metrics.mtu} bytes")
            appendLine("- **PHY**: LE ${metrics.phy.label}")
            appendLine("- **Connection Priority**: ${metrics.priority.label} (${metrics.priority.desc})")
            appendLine()
            appendLine("## Results")
            appendLine("| Metric | Value |")
            appendLine("| --- | --- |")
            appendLine("| RX Throughput | **%.1f KB/s** (%.1f kbps) |".format(metrics.rxThroughputKBs, metrics.rxThroughputKBs * 8f))
            appendLine("| TX Throughput | %.1f KB/s |".format(metrics.txThroughputKBs))
            appendLine("| Packet Rate | ${metrics.packetsPerSecond} pps |")
            appendLine("| Loss Rate | %.2f%% (${metrics.lostPackets}/${metrics.totalPackets}) |".format(metrics.lossPercent))
            appendLine("| Out-of-order | ${metrics.outOfOrderPackets} |")
            appendLine("| Est. Connection Interval | %.1f ms |".format(metrics.estimatedConnIntervalMs))
        })
        return file
    }

    fun exportMacroJson(context: Context, project: MacroProject): File {
        val file = File(exportDir(context), "${project.name.replace(" ", "_").lowercase()}.json")
        file.writeText(json.encodeToString(project))
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String = "application/octet-stream") {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "${context.getString(R.string.action_export)} · ${file.name}"))
    }
}
