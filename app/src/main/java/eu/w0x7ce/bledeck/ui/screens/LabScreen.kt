package eu.w0x7ce.bledeck.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.w0x7ce.bledeck.core.export.CaptureExporter
import eu.w0x7ce.bledeck.core.model.BlePhy
import eu.w0x7ce.bledeck.core.model.ConnectionPriorityMode
import eu.w0x7ce.bledeck.core.model.MacroStepStatus
import eu.w0x7ce.bledeck.core.model.ProProductIds
import eu.w0x7ce.bledeck.core.model.VirtualPeripheralTemplate
import eu.w0x7ce.bledeck.ui.BleDeckUiState
import eu.w0x7ce.bledeck.ui.BleDeckViewModel
import eu.w0x7ce.bledeck.ui.LabSubTab
import eu.w0x7ce.bledeck.ui.components.LabBadge
import eu.w0x7ce.bledeck.ui.components.PrecisionCard
import eu.w0x7ce.bledeck.ui.components.SegmentedControl
import eu.w0x7ce.bledeck.ui.theme.LabColors
import eu.w0x7ce.bledeck.ui.theme.MonoStyle

@Composable
fun LabScreen(state: BleDeckUiState, viewModel: BleDeckViewModel) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    "Lab",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.5).sp,
                    color = LabColors.TextPrimary
                )
                Text("Benchmark · Macro · Virtual GATT · AI Reverse", fontSize = 11.sp, color = LabColors.TextMuted)
            }
            LabBadge("PRO SUITE", LabColors.SysAmber)
        }

        SegmentedControl(
            items = LabSubTab.entries,
            selectedItem = state.labSubTab,
            labelProvider = { it.label },
            onSelect = { viewModel.selectLabSubTab(it) }
        )

        when (state.labSubTab) {
            LabSubTab.BENCHMARK -> BenchmarkPanel(state, viewModel)
            LabSubTab.MACRO -> MacroPanel(state, viewModel)
            LabSubTab.SERVER -> VirtualServerPanel(state, viewModel)
            LabSubTab.AI_REVERSE -> AiReversePanel(state, viewModel)
        }

        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun BenchmarkPanel(state: BleDeckUiState, viewModel: BleDeckViewModel) {
    val context = LocalContext.current
    val b = state.benchmark

    PrecisionCard(backgroundColor = LabColors.Surface) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("链路调优参数", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
            Text(
                "MTU ${b.mtu} · ${b.phy.label} · ${b.priority.label}",
                style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TxBlue)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(23, 128, 247, 517).forEach { mtu ->
                val active = b.mtu == mtu
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) LabColors.TxBlue.copy(alpha = 0.16f) else LabColors.ControlTrack)
                        .clickable { viewModel.setBenchmarkMtu(mtu) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("$mtu", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) LabColors.TxBlue else LabColors.TextMuted))
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(BlePhy.PHY_1M, BlePhy.PHY_2M, BlePhy.CODED_S8).forEach { phy ->
                val active = b.phy == phy
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) LabColors.RxGreen.copy(alpha = 0.16f) else LabColors.ControlTrack)
                        .clickable { viewModel.setBenchmarkPhy(phy) }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text("LE ${phy.label}", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = if (active) LabColors.RxGreen else LabColors.TextMuted))
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ConnectionPriorityMode.entries.forEach { mode ->
                val active = b.priority == mode
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(9.dp))
                        .background(if (active) LabColors.SysAmber.copy(alpha = 0.15f) else LabColors.ControlTrack)
                        .clickable { viewModel.setBenchmarkPriority(mode) }
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(mode.label, style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (active) LabColors.SysAmber else LabColors.TextMuted))
                }
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PrecisionCard(modifier = Modifier.weight(1f)) {
            Text("RX 实测吞吐", fontSize = 11.sp, color = LabColors.TextMuted)
            Spacer(Modifier.height(2.dp))
            Text("%.1f KB/s".format(b.rxThroughputKBs), style = MonoStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = LabColors.RxGreen))
            Text("%.0f kbps · %d pps".format(b.rxThroughputKBs * 8f, b.packetsPerSecond), style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextDim))
        }
        PrecisionCard(modifier = Modifier.weight(1f)) {
            Text("Seq 丢包率", fontSize = 11.sp, color = LabColors.TextMuted)
            Spacer(Modifier.height(2.dp))
            Text("%.2f%%".format(b.lossPercent), style = MonoStyle.copy(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = LabColors.TxBlue))
            Text("${b.lostPackets} / ${b.totalPackets} pkts", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextDim))
        }
    }

    PrecisionCard(backgroundColor = LabColors.Surface) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("帧间隔抖动直方图 (Jitter)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
            Text("CI ≈ %.1f ms".format(b.estimatedConnIntervalMs), style = MonoStyle.copy(fontSize = 11.sp, color = LabColors.SysAmber))
        }
        Spacer(Modifier.height(8.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(124.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LabColors.ScopeCanvas)
        ) {
            val bins = b.jitterHistogramBins
            if (bins.isEmpty()) return@Canvas
            val barSlot = (size.width - 24f) / bins.size
            val maxVal = bins.maxOrNull()?.coerceAtLeast(1f) ?: 1f
            bins.forEachIndexed { idx, v ->
                val bh = (v / maxVal) * (size.height - 24f)
                val x = 12f + idx * barSlot + 4f
                val y = size.height - bh - 6f
                val color = when (idx) {
                    3 -> LabColors.RxGreen
                    7 -> LabColors.SysAmber
                    else -> LabColors.TxBlue
                }
                drawRoundRect(
                    brush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.45f)), startY = y, endY = size.height),
                    topLeft = Offset(x, y),
                    size = Size((barSlot - 8f).coerceAtLeast(2f), bh),
                    cornerRadius = CornerRadius(6f, 6f)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("0ms", style = MonoStyle.copy(fontSize = 9.sp, color = LabColors.TextDim))
            Text("7.5ms (91%)", style = MonoStyle.copy(fontSize = 9.sp, color = LabColors.RxGreen))
            Text("15ms (8%)", style = MonoStyle.copy(fontSize = 9.sp, color = LabColors.SysAmber))
            Text("30ms+", style = MonoStyle.copy(fontSize = 9.sp, color = LabColors.TextDim))
        }
    }

    if (b.isRunning) {
        LinearProgressIndicator(
            progress = { b.progress },
            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(999.dp)),
            color = LabColors.RxGreen,
            trackColor = LabColors.Card
        )
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = { viewModel.runBenchmarkTest() },
            enabled = !b.isRunning,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.RxGreen, contentColor = LabColors.Background)
        ) {
            Text(if (b.isRunning) "压测中 ${(b.progress * 100).toInt()}%…" else "开始吞吐压测", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
        }
        Button(
            onClick = {
                val f = CaptureExporter.exportBenchmarkMarkdown(context, b, state.activeSession?.deviceName ?: "ESP32-S3_FOC_V2")
                runCatching { CaptureExporter.shareFile(context, f, "text/markdown") }
                viewModel.showToast("已生成 ${f.name}")
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.Card, contentColor = LabColors.TextPrimary)
        ) { Text("分享 MD", fontSize = 12.sp) }
    }
}

@Composable
private fun MacroPanel(state: BleDeckUiState, viewModel: BleDeckViewModel) {
    val context = LocalContext.current
    val project = state.macroProject

    PrecisionCard(backgroundColor = LabColors.Surface) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("${project.name}.json", style = MonoStyle.copy(fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary))
                Text("${project.steps.size} 步 · 可纳入 Git 的回归脚本", fontSize = 11.sp, color = LabColors.TextMuted)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(LabColors.CardElevated)
                        .clickable {
                            val f = CaptureExporter.exportMacroJson(context, project)
                            runCatching { CaptureExporter.shareFile(context, f, "application/json") }
                            viewModel.showToast("已导出 ${f.name}")
                        }
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                ) { Text("导出", fontSize = 11.sp, color = LabColors.TextSecondary) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(LabColors.TxBlue)
                        .clickable { viewModel.runMacroRegression() }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) { Text(if (state.isMacroRunning) "执行中…" else "执行回归", fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
            }
        }
    }

    project.steps.forEach { step ->
        val (badgeText, badgeColor) = when (step.status) {
            MacroStepStatus.PASS -> "PASS" to LabColors.RxGreen
            MacroStepStatus.FAIL -> "FAIL" to LabColors.ErrRed
            MacroStepStatus.RUNNING -> "RUN" to LabColors.TxBlue
            MacroStepStatus.IDLE -> "WAIT" to LabColors.TextDim
        }
        PrecisionCard(
            borderColor = if (step.status == MacroStepStatus.RUNNING) LabColors.TxBlue.copy(alpha = 0.6f) else LabColors.Hairline,
            padding = 11.dp
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("${step.id}. ${step.title}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("${step.elapsedMs}ms", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted))
                    LabBadge(badgeText, badgeColor)
                }
            }
            Text(step.detail, style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted))
            if (step.evidence.isNotBlank()) {
                Text(step.evidence, style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.RxGreen))
            }
        }
    }
}

@Composable
private fun VirtualServerPanel(state: BleDeckUiState, viewModel: BleDeckViewModel) {
    PrecisionCard(backgroundColor = LabColors.Surface) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("GATT Server 虚拟外设", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
                Text(
                    if (state.serverAdvertising) "广播中 · BLE 5.0 Extended" else "已停止 · 点击右侧启动",
                    fontSize = 11.sp,
                    color = if (state.serverAdvertising) LabColors.RxGreen else LabColors.TextMuted
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (state.serverAdvertising) LabColors.RxGreen else LabColors.CardElevated)
                    .clickable { viewModel.toggleVirtualServer() }
                    .padding(horizontal = 15.dp, vertical = 8.dp)
            ) {
                Text(
                    if (state.serverAdvertising) "停止" else "开启",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (state.serverAdvertising) LabColors.Background else LabColors.TextPrimary
                )
            }
        }
    }

    VirtualPeripheralTemplate.entries.chunked(2).forEach { pair ->
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            pair.forEach { tpl ->
                val active = state.serverTemplate == tpl
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(if (active) LabColors.TxBlue.copy(alpha = 0.14f) else LabColors.Card)
                        .border(0.75.dp, if (active) LabColors.TxBlue.copy(alpha = 0.55f) else LabColors.Hairline, RoundedCornerShape(14.dp))
                        .clickable { viewModel.selectServerTemplate(tpl) }
                        .padding(12.dp)
                ) {
                    Text(tpl.title, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (active) LabColors.TxBlue else LabColors.TextPrimary)
                    Text(tpl.subtitle, fontSize = 10.sp, color = LabColors.TextMuted)
                }
            }
        }
    }

    PrecisionCard(backgroundColor = LabColors.Surface) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("推送频率 (${state.serverTemplate.title})", fontSize = 11.sp, color = LabColors.TextSecondary)
            Text("${state.serverFrequencyHz} Hz", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TxBlue))
        }
        Slider(
            value = state.serverFrequencyHz.toFloat(),
            onValueChange = { viewModel.setServerFrequency(it.toInt()) },
            valueRange = 10f..200f,
            colors = SliderDefaults.colors(thumbColor = LabColors.TxBlue, activeTrackColor = LabColors.TxBlue)
        )
        Text(
            if (state.serverConnectedClients.isEmpty()) "当前连入 Central：等待连接…"
            else "已连入 Central (${state.serverConnectedClients.size})：${state.serverConnectedClients.joinToString(", ")}",
            style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiReversePanel(state: BleDeckUiState, viewModel: BleDeckViewModel) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    PrecisionCard(backgroundColor = LabColors.Surface) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("字节变化热力图 (24 帧)", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
            LabBadge("BYOK", LabColors.AiViolet)
        }
        Spacer(Modifier.height(8.dp))
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(LabColors.ScopeCanvas)
                .padding(9.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            state.aiHeatmap.forEach { cell ->
                val c = Color(cell.colorHex)
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(5.dp))
                        .background(c.copy(alpha = 0.18f))
                        .padding(horizontal = 6.dp, vertical = 3.5.dp)
                ) {
                    Text(cell.sampleHex, style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = c))
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("灰=帧头常量 · 蓝=自增计数器 · 橙/红=动态遥测 · 紫=CRC", fontSize = 10.sp, color = LabColors.TextMuted)
        Spacer(Modifier.height(10.dp))
        Button(
            onClick = { viewModel.runAiReverseAnalysis() },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.AiViolet, contentColor = Color.White)
        ) { Text("推断二进制结构并生成 Schema", fontWeight = FontWeight.SemiBold, fontSize = 12.sp) }
    }

    state.aiInference?.let { inf ->
        PrecisionCard(borderColor = LabColors.AiViolet.copy(alpha = 0.4f), backgroundColor = LabColors.Surface) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("推断结果 · 置信度 ${inf.confidencePercent}%", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LabColors.AiViolet)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(LabColors.CardElevated)
                            .clickable {
                                clipboard.setText(AnnotatedString(inf.generatedPrompt))
                                viewModel.showToast("已复制 BYOK 分析 Prompt")
                            }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("复制 Prompt", fontSize = 10.sp, color = LabColors.TextSecondary) }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(LabColors.RxGreen.copy(alpha = 0.16f))
                            .clickable { viewModel.importAiSchemaToScope() }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) { Text("导入 Scope", fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LabColors.RxGreen) }
                }
            }
            Spacer(Modifier.height(8.dp))
            inf.inferredFields.forEach { line ->
                Text("• $line", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextSecondary))
            }
        }
    }

    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
            onClick = {
                val f = CaptureExporter.exportPcapNg(context, state.activeSession?.consoleLog.orEmpty())
                runCatching { CaptureExporter.shareFile(context, f, "application/octet-stream") }
                viewModel.showToast("已导出 ${f.name}")
            },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.Card, contentColor = LabColors.TextPrimary)
        ) { Text("导出 .pcapng", fontSize = 11.sp) }
        Button(
            onClick = { viewModel.showToast("系统设置 → 开发者选项 → 开启蓝牙 HCI 监听日志") },
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.weight(1f),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.Card, contentColor = LabColors.TextMuted)
        ) { Text("btsnoop 指南", fontSize = 11.sp) }
    }

    PrecisionCard(borderColor = LabColors.SysAmber.copy(alpha = 0.25f), backgroundColor = LabColors.NavBackground) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text("BleDeck Pro", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.SysAmber)
                Text("一次买断 · 无广告 · 100% 本地离线隐私", fontSize = 10.sp, color = LabColors.TextMuted)
            }
            LabBadge("Lifetime / Yearly", LabColors.SysAmber)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "${ProProductIds.LIFETIME}  ·  ${ProProductIds.YEARLY}",
            style = MonoStyle.copy(fontSize = 8.5.sp, color = LabColors.TextDim)
        )
    }
}
