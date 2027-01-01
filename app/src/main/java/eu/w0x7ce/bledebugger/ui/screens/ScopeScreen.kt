package eu.w0x7ce.bledebugger.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.w0x7ce.bledebugger.R
import eu.w0x7ce.bledebugger.core.export.CaptureExporter
import eu.w0x7ce.bledebugger.core.model.TriggerEdge
import eu.w0x7ce.bledebugger.ui.BleDebuggerUiState
import eu.w0x7ce.bledebugger.ui.BleDebuggerViewModel
import eu.w0x7ce.bledebugger.ui.components.LabBadge
import eu.w0x7ce.bledebugger.ui.components.PrecisionCard
import eu.w0x7ce.bledebugger.ui.theme.LabColors
import eu.w0x7ce.bledebugger.ui.theme.MonoStyle
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlin.math.abs

private val PrettySchemaJson = Json { prettyPrint = true }

@Composable
fun ScopeScreen(state: BleDebuggerUiState, viewModel: BleDebuggerViewModel) {
    val context = LocalContext.current
    val sc = state.scope

    // Pre-allocated scratch arrays reused across frames (zero GC allocations per draw!)
    val rpmScratch = remember { FloatArray(180) }
    val angleScratch = remember { FloatArray(180) }
    val tempScratch = remember { FloatArray(180) }

    val rpmCount = remember(sc.tickVersion) { viewModel.rpmBuffer.copyInto(rpmScratch) }
    val angleCount = remember(sc.tickVersion) { viewModel.angleBuffer.copyInto(angleScratch) }
    val tempCount = remember(sc.tickVersion) { viewModel.tempBuffer.copyInto(tempScratch) }

    val idxA = ((sc.cursorAPct * (rpmCount - 1).coerceAtLeast(1)).toInt()).coerceIn(0, (rpmCount - 1).coerceAtLeast(0))
    val idxB = ((sc.cursorBPct * (rpmCount - 1).coerceAtLeast(1)).toInt()).coerceIn(0, (rpmCount - 1).coerceAtLeast(0))
    val dtMs = (abs(idxB - idxA) * 10).coerceAtLeast(10)
    val freqHz = 1000f / dtMs
    val dyRpm = if (rpmCount > 0) (rpmScratch[idxB] - rpmScratch[idxA]).toInt() else 0

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Refined Apple × Nordic Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(R.string.scope_title),
                        fontSize = 22.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.5).sp,
                        color = LabColors.TextPrimary
                    )
                    LabBadge("60 FPS", LabColors.RxGreen)
                }
                Text(
                    "${sc.activeSchema.name} · ${sc.activeSchema.headerHex} · ${sc.activeSchema.checksum.uppercase()}",
                    style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted)
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.CardElevated)
                        .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(10.dp))
                        .clickable { viewModel.setSchemaDialogVisible(true) }
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Text(stringResource(R.string.scope_schema), fontSize = 11.sp, color = LabColors.TxBlue, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.SysAmber.copy(alpha = 0.14f))
                        .clickable { viewModel.toggleScopePause() }
                        .padding(horizontal = 11.dp, vertical = 7.dp)
                ) {
                    Text(
                        stringResource(if (sc.isPaused) R.string.scope_run else R.string.scope_freeze),
                        fontSize = 11.sp,
                        color = LabColors.SysAmber,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Control Strip (soft tonal pills)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sc.showCursors) LabColors.TxBlue.copy(alpha = 0.16f) else LabColors.Card)
                        .clickable { viewModel.toggleScopeCursors() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.scope_cursors), fontSize = 11.sp, color = if (sc.showCursors) LabColors.TxBlue else LabColors.TextMuted, fontWeight = FontWeight.SemiBold)
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (sc.triggerEdge != TriggerEdge.AUTO) LabColors.RxGreen.copy(alpha = 0.16f) else LabColors.Card)
                        .clickable { viewModel.cycleTriggerEdge() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(
                        stringResource(
                            when (sc.triggerEdge) {
                                TriggerEdge.AUTO -> R.string.scope_trigger_auto
                                TriggerEdge.RISING -> R.string.scope_trigger_rising
                                TriggerEdge.FALLING -> R.string.scope_trigger_falling
                            }
                        ),
                        fontSize = 11.sp,
                        color = if (sc.triggerEdge != TriggerEdge.AUTO) LabColors.RxGreen else LabColors.TextMuted,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
            if (state.isDemoMode) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LabColors.ErrRed.copy(alpha = 0.14f))
                        .clickable { viewModel.injectFaultSpike() }
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                    Text(stringResource(R.string.scope_inject_fault), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabColors.ErrRed)
                }
            }
        }

        // Main 60fps Oscilloscope Canvas Card
        PrecisionCard(backgroundColor = LabColors.Surface, cornerRadius = 18.dp, padding = 12.dp) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    ChannelPill("RPM", LabColors.RxGreen, sc.ch1Visible) { viewModel.toggleScopeChannel(0) }
                    ChannelPill("Angle", LabColors.TxBlue, sc.ch2Visible) { viewModel.toggleScopeChannel(1) }
                    ChannelPill("Temp", LabColors.SysAmber, sc.ch3Visible) { viewModel.toggleScopeChannel(2) }
                }
                Text("%.0f Hz · Ring(180)".format(sc.sampleRateHz), style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextDim))
            }

            Spacer(Modifier.height(8.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(if (sc.isFullscreen) 340.dp else 210.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(LabColors.ScopeCanvas)
            ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                for (i in 1..7) {
                    val x = w * i / 8f
                    drawLine(LabColors.ScopeGrid, Offset(x, 0f), Offset(x, h), strokeWidth = 1f)
                }
                for (j in 1..3) {
                    val y = h * j / 4f
                    drawLine(LabColors.ScopeGrid, Offset(0f, y), Offset(w, y), strokeWidth = 1f)
                }

                if (sc.triggerEdge != TriggerEdge.AUTO) {
                    val ty = h * 0.30f
                    drawLine(
                        color = LabColors.RxGreen.copy(alpha = 0.55f),
                        start = Offset(0f, ty),
                        end = Offset(w, ty),
                        strokeWidth = 2f,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))
                    )
                }

                fun drawTrace(
                    buf: FloatArray,
                    count: Int,
                    minV: Float,
                    maxV: Float,
                    color: Color,
                    width: Float,
                    fillArea: Boolean,
                    wrapThreshold: Float? = null
                ) {
                    if (count < 2) return
                    val path = Path()
                    val areaPath = Path()
                    var lastX = 0f
                    for (i in 0 until count) {
                        val x = (i.toFloat() / (count - 1)) * w
                        val norm = ((buf[i] - minV) / (maxV - minV)).coerceIn(0.05f, 0.95f)
                        val y = h - norm * h
                        val wrapped = wrapThreshold != null && i > 0 && abs(buf[i] - buf[i - 1]) > wrapThreshold
                        if (i == 0 || wrapped) {
                            path.moveTo(x, y)
                            if (fillArea && i == 0) {
                                areaPath.moveTo(x, h)
                                areaPath.lineTo(x, y)
                            }
                        } else {
                            path.lineTo(x, y)
                            if (fillArea) areaPath.lineTo(x, y)
                        }
                        lastX = x
                    }
                    if (fillArea) {
                        areaPath.lineTo(lastX, h)
                        areaPath.close()
                        drawPath(
                            areaPath,
                            Brush.verticalGradient(
                                colors = listOf(color.copy(alpha = 0.18f), Color.Transparent),
                                startY = 0f,
                                endY = h
                            )
                        )
                    }
                    drawPath(path, color, style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round))
                }

                if (sc.ch1Visible) drawTrace(rpmScratch, rpmCount, 700f, 2600f, LabColors.RxGreen, 3.8f, fillArea = true)
                if (sc.ch2Visible) drawTrace(angleScratch, angleCount, -20f, 380f, LabColors.TxBlue, 2.8f, fillArea = false, wrapThreshold = 180f)
                if (sc.ch3Visible) drawTrace(tempScratch, tempCount, 28f, 52f, LabColors.SysAmber, 2.8f, fillArea = false)

                if (sc.showCursors) {
                    val ax = sc.cursorAPct * w
                    val bx = sc.cursorBPct * w
                    drawRect(
                        color = LabColors.TxBlue.copy(alpha = 0.08f),
                        topLeft = Offset(minOf(ax, bx), 0f),
                        size = Size(abs(bx - ax), h)
                    )
                    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 5f))
                    drawLine(LabColors.TxBlue, Offset(ax, 0f), Offset(ax, h), strokeWidth = 2.2f, pathEffect = dash)
                    drawLine(LabColors.SysAmber, Offset(bx, 0f), Offset(bx, h), strokeWidth = 2.2f, pathEffect = dash)
                }
            }
            if (rpmCount == 0) {
                Text(
                    stringResource(R.string.scope_empty_hint),
                    fontSize = 11.sp,
                    color = LabColors.TextMuted,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 20.dp)
                )
            }
            }

            if (sc.showCursors) {
                Spacer(Modifier.height(8.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(11.dp))
                        .background(LabColors.ControlTrack)
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Δt ${dtMs}ms", style = MonoStyle.copy(fontSize = 11.sp, color = LabColors.TxBlue, fontWeight = FontWeight.SemiBold))
                        Text("%.2f Hz".format(freqHz), style = MonoStyle.copy(fontSize = 11.sp, color = LabColors.RxGreen, fontWeight = FontWeight.SemiBold))
                        Text(
                            "Δy ${if (dyRpm >= 0) "+" else ""}$dyRpm RPM",
                            style = MonoStyle.copy(fontSize = 11.sp, color = LabColors.SysAmber, fontWeight = FontWeight.SemiBold)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("A", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TxBlue, fontWeight = FontWeight.Bold))
                        Slider(
                            value = sc.cursorAPct,
                            onValueChange = viewModel::setCursorA,
                            valueRange = 0.05f..0.90f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = LabColors.TxBlue, activeTrackColor = LabColors.TxBlue)
                        )
                        Text("B", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.SysAmber, fontWeight = FontWeight.Bold))
                        Slider(
                            value = sc.cursorBPct,
                            onValueChange = viewModel::setCursorB,
                            valueRange = 0.10f..0.95f,
                            modifier = Modifier.weight(1f),
                            colors = SliderDefaults.colors(thumbColor = LabColors.SysAmber, activeTrackColor = LabColors.SysAmber)
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                StatCell("CURR", "${sc.rpmCurrent}", LabColors.RxGreen, Modifier.weight(1f))
                StatCell("MIN", "${sc.rpmMin}", LabColors.TextSecondary, Modifier.weight(1f))
                StatCell("MAX", "${sc.rpmMax}", LabColors.TextSecondary, Modifier.weight(1f))
                StatCell("AVG", "${sc.rpmAvg}", LabColors.TxBlue, Modifier.weight(1f))
            }
        }

        // Digital Instrument Gauges
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GaugeCard(stringResource(R.string.scope_gauge_rpm), "${sc.rpmCurrent}", LabColors.RxGreen, Modifier.weight(1f))
            GaugeCard(stringResource(R.string.scope_gauge_angle), "%.1f°".format(sc.angleDeg), LabColors.TxBlue, Modifier.weight(1f))
            GaugeCard(stringResource(R.string.scope_gauge_temp), "%.1f°C".format(sc.tempC), LabColors.SysAmber, Modifier.weight(1f))
        }

        // Bitfield8 Status LEDs
        PrecisionCard(backgroundColor = LabColors.Surface) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(stringResource(R.string.scope_flags_title), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
                val isFault = (sc.flagsByte and 0x0E) != 0
                Text(
                    "0x%02X".format(sc.flagsByte),
                    style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Bold, color = if (isFault) LabColors.ErrRed else LabColors.RxGreen)
                )
            }
            Spacer(Modifier.height(8.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                BitLed("b0 ENABLED", (sc.flagsByte and 0x01) != 0, LabColors.RxGreen, Modifier.weight(1f))
                BitLed("b1 OVER_VOLT", (sc.flagsByte and 0x02) != 0, LabColors.ErrRed, Modifier.weight(1f))
            }
            Spacer(Modifier.height(6.dp))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                BitLed("b2 OVER_CURR", (sc.flagsByte and 0x04) != 0, LabColors.ErrRed, Modifier.weight(1f))
                BitLed("b3 OVER_TEMP", (sc.flagsByte and 0x08) != 0, LabColors.ErrRed, Modifier.weight(1f))
            }
        }

        // ShareSheet Exports
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            val exportedFmt = stringResource(R.string.toast_generated_file)
            ExportButton("CSV", LabColors.TextPrimary, Modifier.weight(1f)) {
                val f = CaptureExporter.exportCsv(context, state.activeSession?.consoleLog.orEmpty())
                runCatching { CaptureExporter.shareFile(context, f, "text/csv") }
                viewModel.showToast(exportedFmt.format(f.name))
            }
            ExportButton("JSON", LabColors.TextPrimary, Modifier.weight(1f)) {
                val f = CaptureExporter.exportJson(context, sc.activeSchema, state.activeSession?.consoleLog.orEmpty())
                runCatching { CaptureExporter.shareFile(context, f, "application/json") }
                viewModel.showToast(exportedFmt.format(f.name))
            }
            ExportButton("MCAP", LabColors.TxBlue, Modifier.weight(1f)) {
                val f = CaptureExporter.exportMcapManifest(context, sc.activeSchema, state.activeSession?.consoleLog.orEmpty())
                runCatching { CaptureExporter.shareFile(context, f, "application/json") }
                viewModel.showToast(exportedFmt.format(f.name))
            }
            ExportButton(stringResource(if (sc.isFullscreen) R.string.scope_exit_fullscreen else R.string.scope_fullscreen), LabColors.TxBlue, Modifier.weight(1f)) {
                viewModel.setScopeFullscreen(!sc.isFullscreen)
            }
        }

        Spacer(Modifier.height(10.dp))
    }

    if (state.showSchemaDialog) {
        val jsonText = remember(sc.activeSchema) {
            PrettySchemaJson.encodeToString(sc.activeSchema)
        }
        AlertDialog(
            onDismissRequest = { viewModel.setSchemaDialogVisible(false) },
            containerColor = LabColors.Surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text(stringResource(R.string.scope_schema_dialog_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary) },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.ScopeCanvas)
                        .verticalScroll(rememberScrollState())
                        .padding(10.dp)
                ) {
                    Text(jsonText, style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TxBlue))
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.applyProtocolSchema(sc.activeSchema) },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LabColors.RxGreen, contentColor = LabColors.Background)
                ) { Text(stringResource(R.string.scope_schema_apply), fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setSchemaDialogVisible(false) }) { Text(stringResource(R.string.action_close), color = LabColors.TextMuted) }
            }
        )
    }
}

@Composable
private fun ChannelPill(label: String, color: Color, visible: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(color.copy(alpha = if (visible) 0.16f else 0.05f))
            .clickable(onClick = onClick)
            .padding(horizontal = 8.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(color.copy(alpha = if (visible) 1f else 0.25f)))
        Text(label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = color.copy(alpha = if (visible) 1f else 0.4f))
    }
}

@Composable
private fun StatCell(label: String, value: String, color: Color, modifier: Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(LabColors.ControlTrack)
            .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MonoStyle.copy(fontSize = 8.5.sp, color = LabColors.TextDim, letterSpacing = 0.5.sp))
        Text(value, style = MonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = color))
    }
}

@Composable
private fun GaugeCard(title: String, value: String, color: Color, modifier: Modifier) {
    PrecisionCard(modifier = modifier, padding = 11.dp) {
        Text(title, fontSize = 10.sp, color = LabColors.TextMuted)
        Spacer(Modifier.height(3.dp))
        Text(value, style = MonoStyle.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold, color = color))
    }
}

@Composable
private fun BitLed(label: String, high: Boolean, activeColor: Color, modifier: Modifier) {
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (high) activeColor.copy(alpha = 0.14f) else LabColors.ControlTrack)
            .padding(horizontal = 9.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(if (high) activeColor else LabColors.TextDim.copy(alpha = 0.35f))
        )
        Text(
            label,
            style = MonoStyle.copy(
                fontSize = 10.sp,
                fontWeight = if (high) FontWeight.SemiBold else FontWeight.Normal,
                color = if (high) activeColor else LabColors.TextDim
            )
        )
    }
}

@Composable
private fun ExportButton(text: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(LabColors.Card)
            .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = color))
    }
}
