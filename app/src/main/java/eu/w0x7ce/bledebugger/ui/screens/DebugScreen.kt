package eu.w0x7ce.bledebugger.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.w0x7ce.bledebugger.R
import eu.w0x7ce.bledebugger.core.i18n.LanguageManager
import eu.w0x7ce.bledebugger.core.model.ConnectedSession
import eu.w0x7ce.bledebugger.core.model.ConsoleFilter
import eu.w0x7ce.bledebugger.core.model.DeviceTransport
import eu.w0x7ce.bledebugger.core.model.GattCharacteristicInfo
import eu.w0x7ce.bledebugger.core.model.GattServiceInfo
import eu.w0x7ce.bledebugger.core.model.LogDirection
import eu.w0x7ce.bledebugger.core.model.MainTab
import eu.w0x7ce.bledebugger.core.model.PayloadFormat
import eu.w0x7ce.bledebugger.core.model.TrailerMode
import eu.w0x7ce.bledebugger.core.model.WriteMode
import eu.w0x7ce.bledebugger.core.protocol.ChecksumEngine
import eu.w0x7ce.bledebugger.ui.BleDebuggerUiState
import eu.w0x7ce.bledebugger.ui.BleDebuggerViewModel
import eu.w0x7ce.bledebugger.ui.DebugViewMode
import eu.w0x7ce.bledebugger.ui.components.ActivityLedPill
import eu.w0x7ce.bledebugger.ui.components.GattPropertyBadge
import eu.w0x7ce.bledebugger.ui.components.LabBadge
import eu.w0x7ce.bledebugger.ui.components.LivePulseDot
import eu.w0x7ce.bledebugger.ui.components.PrecisionCard
import eu.w0x7ce.bledebugger.ui.components.SegmentedControl
import eu.w0x7ce.bledebugger.ui.components.TerminalLogRow
import eu.w0x7ce.bledebugger.ui.theme.LabColors
import eu.w0x7ce.bledebugger.ui.theme.MonoStyle

@Composable
fun DebugScreen(state: BleDebuggerUiState, viewModel: BleDebuggerViewModel) {
    val session = state.activeSession
    if (session == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(LabColors.Background)
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            PrecisionCard(backgroundColor = LabColors.Surface, cornerRadius = 20.dp, padding = 22.dp) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        stringResource(R.string.debug_empty_title),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LabColors.TextPrimary
                    )
                    Text(
                        stringResource(R.string.debug_empty_subtitle),
                        fontSize = 12.sp,
                        color = LabColors.TextMuted
                    )
                    Spacer(Modifier.height(4.dp))
                    Button(
                        onClick = { viewModel.selectTab(MainTab.SCAN) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = LabColors.TxBlue, contentColor = Color.White)
                    ) {
                        Text(stringResource(R.string.debug_go_scanner), fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            }
        }
        return
    }
    val nowNs = System.nanoTime()
    val txHot = nowNs - session.lastTxNs < 600_000_000L
    val rxHot = nowNs - session.lastRxNs < 600_000_000L
    val ntfHot = nowNs - session.lastNtfNs < 600_000_000L
    var showAddCmdDialog by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(LabColors.Background)) {
        // Refined Apple × Nordic Fixed Top Chrome
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabColors.NavBackground)
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Parallel Multi-device Session Tabs
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                state.sessions.forEach { s ->
                    val active = s.sessionId == session.sessionId
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (active) LabColors.CardElevated else LabColors.Surface)
                            .border(
                                0.75.dp,
                                if (active) LabColors.TxBlue.copy(alpha = 0.55f) else LabColors.Hairline,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable { viewModel.selectDebugSession(s.sessionId) }
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (s.transport == DeviceTransport.CLASSIC) LabColors.SysAmber
                                    else if (s.isConnected) LabColors.RxGreen else LabColors.ErrRed
                                )
                        )
                        Text(
                            s.deviceName,
                            fontSize = 12.sp,
                            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            color = if (active) LabColors.TextPrimary else LabColors.TextMuted
                        )
                        Text(
                            s.txPhy.label,
                            style = MonoStyle.copy(fontSize = 9.5.sp, color = if (active) LabColors.TxBlue else LabColors.TextDim)
                        )
                        Text(
                            "×",
                            style = MonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.Bold, color = LabColors.TextDim),
                            modifier = Modifier
                                .clickable { viewModel.disconnectSession(s.sessionId) }
                                .padding(start = 2.dp)
                        )
                    }
                }
            }

            // Live Hardware Activity LED Strip (calm when idle, glows on live traffic!)
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                ActivityLedPill(
                    label = "TX",
                    countText = "${session.txCount}",
                    subText = session.boundTxChar,
                    color = LabColors.TxBlue,
                    isActive = txHot || state.isTxSending,
                    modifier = Modifier.weight(1f)
                )
                ActivityLedPill(
                    label = "RX",
                    countText = "${session.rxCount}",
                    subText = session.lastStatusRttMs?.let { "RTT %.1fms".format(it) } ?: stringResource(R.string.debug_led_waiting),
                    color = LabColors.RxGreen,
                    isActive = rxHot,
                    modifier = Modifier.weight(1f)
                )
                ActivityLedPill(
                    label = "NTF",
                    countText = "${session.ntfCount}",
                    subText = if (session.ntfRateHz > 0f) "%.0fHz · %dB/s".format(session.ntfRateHz, session.rxRateBytesPerSec) else stringResource(R.string.debug_led_off),
                    color = LabColors.NtfTeal,
                    isActive = ntfHot && session.ntfRateHz > 0f,
                    modifier = Modifier.weight(1.15f)
                )
            }

            // Compact Link Strip (soft tonal pills)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LabBadge(if (session.transport == DeviceTransport.CLASSIC) "RFCOMM" else "MTU ${session.mtu}", LabColors.TxBlue)
                    LabBadge("${session.txPhy.label} PHY", LabColors.RxGreen)
                    LabBadge("${session.rssiDbm} dBm", LabColors.TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.debug_refresh_cache),
                        fontSize = 11.sp,
                        color = LabColors.TextMuted,
                        modifier = Modifier.clickable { viewModel.refreshGattCache() }
                    )
                    Text(
                        "⚠ 133",
                        style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabColors.ErrRed),
                        modifier = Modifier.clickable { viewModel.showErrorDiagnostic(133) }
                    )
                }
            }

            // Apple-style Segmented Switch
            val termLbl = stringResource(R.string.debug_mode_terminal)
            val gattLbl = stringResource(R.string.debug_mode_gatt)
            SegmentedControl(
                items = DebugViewMode.entries,
                selectedItem = state.debugViewMode,
                labelProvider = { if (it == DebugViewMode.TERMINAL) termLbl else gattLbl },
                onSelect = { viewModel.setDebugViewMode(it) }
            )
        }

        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(LabColors.Hairline))

        when (state.debugViewMode) {
            DebugViewMode.TERMINAL -> TerminalWorkbenchMode(
                state = state,
                session = session,
                viewModel = viewModel,
                onOpenAddCommand = { showAddCmdDialog = true },
                modifier = Modifier.weight(1f)
            )
            DebugViewMode.GATT_TREE -> GattTreeExploreMode(state, session, viewModel, Modifier.weight(1f))
        }
    }

    if (showAddCmdDialog) {
        AddQuickCommandDialog(
            onDismiss = { showAddCmdDialog = false },
            onAdd = { label, hex, trailer ->
                viewModel.addQuickCommand(label, hex, trailer)
                showAddCmdDialog = false
            }
        )
    }

    state.activeErrorDiagnostic?.let { diag ->
        val ctx = LocalContext.current
        val isZh = LanguageManager.isChineseActive(ctx)
        AlertDialog(
            onDismissRequest = { viewModel.dismissErrorDiagnostic() },
            containerColor = LabColors.Surface,
            shape = RoundedCornerShape(18.dp),
            title = { Text("${diag.name} (${diag.code})", style = MonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = LabColors.ErrRed)) },
            text = {
                val causes = if (isZh) diag.causes else diag.causesEn.ifEmpty { diag.causes }
                val action = if (isZh) diag.recommendedAction else diag.recommendedActionEn.ifEmpty { diag.recommendedAction }
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isZh) diag.summaryZh else diag.summaryEn, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = LabColors.TextPrimary)
                    causes.forEachIndexed { idx, cause -> Text("${idx + 1}. $cause", fontSize = 12.sp, color = LabColors.TextMuted) }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LabColors.Card)
                            .padding(10.dp)
                    ) { Text(stringResource(R.string.debug_diag_suggestion, action), fontSize = 11.sp, color = LabColors.TxBlue) }
                }
            },
            confirmButton = {
                Button(
                    onClick = { viewModel.dismissErrorDiagnostic(); viewModel.refreshGattCache() },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = LabColors.TxBlue, contentColor = Color.White)
                ) { Text(stringResource(R.string.debug_diag_retry), fontWeight = FontWeight.SemiBold) }
            },
            dismissButton = { TextButton(onClick = { viewModel.dismissErrorDiagnostic() }) { Text(stringResource(R.string.action_close), color = LabColors.TextMuted) } }
        )
    }
}

@Composable
private fun TerminalWorkbenchMode(
    state: BleDebuggerUiState,
    session: ConnectedSession,
    viewModel: BleDebuggerViewModel,
    onOpenAddCommand: () -> Unit,
    modifier: Modifier
) {
    val clipboard = LocalClipboardManager.current
    var quickPadExpanded by remember { mutableStateOf(true) }
    val listState = rememberLazyListState()
    val visibleLogs = remember(session.consoleLog, state.consoleFilter) {
        when (state.consoleFilter) {
            ConsoleFilter.ALL -> session.consoleLog
            ConsoleFilter.TX -> session.consoleLog.filter { it.direction == LogDirection.TX }
            ConsoleFilter.RX -> session.consoleLog.filter { it.direction == LogDirection.RX || it.direction == LogDirection.RD }
            ConsoleFilter.NTF -> session.consoleLog.filter { it.direction == LogDirection.NTF || it.direction == LogDirection.IND }
            ConsoleFilter.ERR -> session.consoleLog.filter { it.direction == LogDirection.ERR }
        }
    }

    LaunchedEffect(visibleLogs.size, state.isConsolePaused) {
        if (!state.isConsolePaused && visibleLogs.isNotEmpty()) {
            listState.animateScrollToItem(visibleLogs.lastIndex)
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        // Direction Filter Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabColors.Surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                ConsoleFilter.entries.forEach { filter ->
                    val sel = state.consoleFilter == filter
                    val fColor = when (filter) {
                        ConsoleFilter.ALL -> LabColors.TextPrimary
                        ConsoleFilter.TX -> LabColors.TxBlue
                        ConsoleFilter.RX -> LabColors.RxGreen
                        ConsoleFilter.NTF -> LabColors.NtfTeal
                        ConsoleFilter.ERR -> LabColors.ErrRed
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) fColor.copy(alpha = 0.16f) else Color.Transparent)
                            .clickable { viewModel.setConsoleFilter(filter) }
                            .padding(horizontal = 7.dp, vertical = 2.5.dp)
                    ) {
                        Text(filter.label, style = MonoStyle.copy(fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold, color = if (sel) fColor else LabColors.TextDim))
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(if (state.isConsolePaused) R.string.debug_unfreeze else R.string.debug_freeze),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = if (state.isConsolePaused) LabColors.SysAmber else LabColors.TextMuted,
                    modifier = Modifier.clickable { viewModel.toggleConsolePause() }
                )
                Text(
                    stringResource(R.string.action_clear),
                    fontSize = 11.sp,
                    color = LabColors.TextMuted,
                    modifier = Modifier.clickable { viewModel.clearActiveConsole() }
                )
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(LabColors.Hairline))

        // Live Log Stream (tap any row to copy!)
        val copiedMsg = stringResource(R.string.toast_copied_log)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .background(LabColors.TerminalBg)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            items(visibleLogs, key = { it.id }) { entry ->
                TerminalLogRow(
                    entry = entry,
                    onClick = {
                        clipboard.setText(AnnotatedString("[${entry.direction.tag}] ${entry.channel} ${entry.message}"))
                        viewModel.showToast(copiedMsg)
                    }
                )
            }
        }

        // Inline Last TX->RX Transaction Status Strip
        val statusColor = when {
            session.lastStatusError -> LabColors.ErrRed
            state.isTxSending -> LabColors.SysAmber
            else -> LabColors.RxGreen
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabColors.NavBackground)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                session.lastStatusText.ifBlank { stringResource(R.string.debug_ready_status) },
                style = MonoStyle.copy(fontSize = 10.sp, color = statusColor),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            session.lastStatusRttMs?.let {
                Spacer(Modifier.width(8.dp))
                Text("%.1f ms".format(it), style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LabColors.RxGreen))
            }
        }
        Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(LabColors.Hairline))

        // Quick Command Matrix + Persistent Single-Line TX Input
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabColors.Surface)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(
                    modifier = Modifier.clickable { quickPadExpanded = !quickPadExpanded },
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Text(if (quickPadExpanded) "▾" else "▸", color = LabColors.TextSecondary, fontSize = 11.sp)
                    Text(stringResource(R.string.debug_quick_cmds, session.boundTxChar), fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextSecondary)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(R.string.debug_add_cmd),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = LabColors.TxBlue,
                        modifier = Modifier.clickable(onClick = onOpenAddCommand)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { viewModel.toggleLoopSend() }) {
                        Checkbox(
                            checked = state.isLoopSending,
                            onCheckedChange = { viewModel.toggleLoopSend() },
                            colors = CheckboxDefaults.colors(checkedColor = LabColors.TxBlue),
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("1Hz", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted))
                    }
                }
            }

            if (quickPadExpanded) {
                state.quickCommands.chunked(3).forEach { rowItems ->
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        rowItems.forEach { cmd ->
                            val c = Color(cmd.accentColorHex)
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.copy(alpha = 0.11f))
                                    .clickable {
                                        viewModel.sendCommand(
                                            label = cmd.label,
                                            payloadHex = cmd.payloadHex,
                                            trailerOverride = cmd.trailer,
                                            simulateTimeout = cmd.simulateTimeout
                                        )
                                    }
                                    .padding(horizontal = 8.dp, vertical = 7.dp)
                            ) {
                                Text(cmd.label, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold, color = c, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(cmd.payloadHex, style = MonoStyle.copy(fontSize = 8.5.sp, color = LabColors.TextMuted), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }
                        repeat(3 - rowItems.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }

            // Persistent Single-Line TX Bar
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                val isW = state.writeMode == WriteMode.WITH_RESPONSE
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background((if (isW) LabColors.TxBlue else LabColors.SysAmber).copy(alpha = 0.14f))
                        .clickable { viewModel.toggleWriteMode() }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(state.writeMode.shortLabel, style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = if (isW) LabColors.TxBlue else LabColors.SysAmber))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(9.dp))
                        .background(LabColors.AiViolet.copy(alpha = 0.14f))
                        .clickable { viewModel.cycleTrailerMode() }
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    Text(state.trailerMode.label, style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.AiViolet, fontWeight = FontWeight.SemiBold))
                }
                BasicTextField(
                    value = state.quickCommandInput,
                    onValueChange = viewModel::setQuickCommandInput,
                    singleLine = true,
                    textStyle = MonoStyle.copy(fontSize = 11.5.sp, color = LabColors.TextPrimary),
                    cursorBrush = SolidColor(LabColors.TxBlue),
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.ControlTrack)
                        .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 8.dp)
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (state.isTxSending) LabColors.SysAmber else LabColors.TxBlue)
                        .clickable { viewModel.sendCommand("CUSTOM", state.quickCommandInput) }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(if (state.isTxSending) "…" else stringResource(R.string.action_send), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                }
            }
        }
    }
}

@Composable
private fun GattTreeExploreMode(
    state: BleDebuggerUiState,
    session: ConnectedSession,
    viewModel: BleDebuggerViewModel,
    modifier: Modifier
) {
    Column(modifier = modifier.fillMaxWidth()) {
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                Spacer(Modifier.height(8.dp))
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.debug_gatt_bind_hint), fontSize = 11.sp, color = LabColors.TextMuted)
                    Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                        listOf(PayloadFormat.HEX, PayloadFormat.UTF8, PayloadFormat.I16_LE, PayloadFormat.F32_LE).forEach { fmt ->
                            val active = state.payloadFormat == fmt
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) LabColors.TxBlue else LabColors.Card)
                                    .clickable { viewModel.setPayloadFormat(fmt) }
                                    .padding(horizontal = 7.dp, vertical = 3.5.dp)
                            ) {
                                Text(fmt.label, style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (active) Color.White else LabColors.TextMuted))
                            }
                        }
                    }
                }
            }
            if (session.services.isEmpty()) {
                item {
                    PrecisionCard(backgroundColor = LabColors.Surface) {
                        Text(
                            stringResource(if (session.transport == DeviceTransport.CLASSIC) R.string.debug_gatt_empty_classic else R.string.debug_gatt_empty_ble),
                            fontSize = 12.sp,
                            color = LabColors.TextMuted
                        )
                    }
                }
            }
            items(session.services, key = { it.uuid }) { service ->
                GattServiceCard(service, state.payloadFormat, viewModel)
            }
            item { Spacer(Modifier.height(8.dp)) }
        }

        // Compact 3-line Mini Trace Footer
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(LabColors.TerminalBg)
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    LivePulseDot(LabColors.NtfTeal, size = 6.dp)
                    Text(stringResource(R.string.debug_mini_trace), style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted))
                }
                Text(
                    stringResource(R.string.debug_open_terminal),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = LabColors.TxBlue,
                    modifier = Modifier.clickable { viewModel.setDebugViewMode(DebugViewMode.TERMINAL) }
                )
            }
            session.consoleLog.takeLast(3).forEach { entry -> TerminalLogRow(entry, compact = true) }
        }
    }
}

@Composable
private fun GattServiceCard(
    service: GattServiceInfo,
    format: PayloadFormat,
    viewModel: BleDebuggerViewModel
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(LabColors.Card)
            .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(16.dp))
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().background(LabColors.CardElevated.copy(alpha = 0.7f)).padding(horizontal = 12.dp, vertical = 9.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(service.name, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
                Text(service.shortCode, style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted))
            }
            val writeChar = service.characteristics.firstOrNull { ch -> ch.properties.any { it.badge == "W" || it.badge == "WNR" } }
            val notifyChar = service.characteristics.firstOrNull { ch -> ch.properties.any { it.badge == "N" || it.badge == "I" } }
            if (writeChar != null && notifyChar != null) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(LabColors.TxBlue.copy(alpha = 0.14f))
                        .clickable { viewModel.bindConsoleChannel(writeChar.shortCode, notifyChar.shortCode) }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) { Text(stringResource(R.string.debug_gatt_bind_btn), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TxBlue) }
            } else {
                LabBadge(service.tag, LabColors.TextMuted)
            }
        }
        service.characteristics.forEachIndexed { idx, ch ->
            if (idx > 0) Box(modifier = Modifier.fillMaxWidth().height(0.5.dp).background(LabColors.Divider))
            GattCharacteristicRow(ch, format, viewModel)
        }
    }
}

@Composable
private fun GattCharacteristicRow(
    ch: GattCharacteristicInfo,
    format: PayloadFormat,
    viewModel: BleDebuggerViewModel
) {
    Column(modifier = Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${ch.name} (${ch.shortCode})", fontSize = 12.sp, fontWeight = FontWeight.Medium, color = LabColors.TextPrimary)
                    if (ch.isNotifyEnabled && ch.lastUpdateHz > 0f) {
                        LivePulseDot(LabColors.NtfTeal, size = 5.5.dp)
                        Text("%.0fHz".format(ch.lastUpdateHz), style = MonoStyle.copy(fontSize = 9.sp, fontWeight = FontWeight.SemiBold, color = LabColors.NtfTeal))
                    }
                }
                Spacer(Modifier.height(4.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    ch.properties.forEach { GattPropertyBadge(it) }
                    if (ch.isBoundTx) Text("★TX", style = MonoStyle.copy(fontSize = 9.5.sp, color = LabColors.TxBlue, fontWeight = FontWeight.Bold))
                    if (ch.isBoundRx) Text("★RX", style = MonoStyle.copy(fontSize = 9.5.sp, color = LabColors.RxGreen, fontWeight = FontWeight.Bold))
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                if (ch.properties.any { it.badge == "R" }) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(LabColors.ReadCyan.copy(alpha = 0.14f))
                            .clickable { viewModel.readCharacteristic(ch.serviceUuid, ch.shortCode, ch.uuid) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) { Text("READ", style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LabColors.ReadCyan)) }
                }
                if (ch.properties.any { it.badge == "N" }) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(if (ch.isNotifyEnabled) LabColors.NtfTeal else LabColors.CardElevated)
                            .clickable { viewModel.toggleNotify(ch.serviceUuid, ch.shortCode, ch.uuid) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) {
                        Text(if (ch.isNotifyEnabled) "N:ON" else "N:OFF", style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = if (ch.isNotifyEnabled) LabColors.Background else LabColors.TextMuted))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(LabColors.RxGreen.copy(alpha = 0.14f))
                            .clickable { viewModel.selectTab(MainTab.SCOPE) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) { Text(stringResource(R.string.debug_char_scope), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LabColors.RxGreen) }
                }
                if (ch.properties.any { it.badge == "W" || it.badge == "WNR" }) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(7.dp))
                            .background(LabColors.TxBlue)
                            .clickable { viewModel.sendCommand("TEST_${ch.shortCode}", "AA 55 01 01", targetCharOverride = ch.shortCode) }
                            .padding(horizontal = 8.dp, vertical = 5.dp)
                    ) { Text(stringResource(R.string.debug_char_test), fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = Color.White) }
                }
            }
        }
        if (ch.lastValue.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(LabColors.ControlTrack)
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    ChecksumEngine.formatBytes(ch.lastValue, format),
                    style = MonoStyle.copy(fontSize = 10.sp, color = if (ch.isNotifyEnabled) LabColors.NtfTeal else LabColors.RxGreen),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun AddQuickCommandDialog(
    onDismiss: () -> Unit,
    onAdd: (String, String, TrailerMode) -> Unit
) {
    var label by remember { mutableStateOf("") }
    var hex by remember { mutableStateOf("AA 55 04 01") }
    var trailer by remember { mutableStateOf(TrailerMode.CRC16_MODBUS) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LabColors.Surface,
        shape = RoundedCornerShape(18.dp),
        title = { Text(stringResource(R.string.debug_add_cmd_title), fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val fieldColors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = LabColors.TxBlue,
                    unfocusedBorderColor = LabColors.Hairline,
                    focusedTextColor = LabColors.TextPrimary,
                    unfocusedTextColor = LabColors.TextPrimary
                )
                OutlinedTextField(
                    value = label,
                    onValueChange = { label = it },
                    label = { Text(stringResource(R.string.debug_add_cmd_label), fontSize = 12.sp) },
                    placeholder = { Text(stringResource(R.string.debug_add_cmd_label_hint), fontSize = 12.sp) },
                    singleLine = true,
                    colors = fieldColors
                )
                OutlinedTextField(
                    value = hex,
                    onValueChange = { hex = it },
                    label = { Text(stringResource(R.string.debug_add_cmd_hex), fontSize = 12.sp) },
                    singleLine = true,
                    textStyle = MonoStyle.copy(fontSize = 12.sp),
                    colors = fieldColors
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
                    listOf(TrailerMode.CRC16_MODBUS, TrailerMode.CRC8, TrailerMode.CRLF, TrailerMode.NONE).forEach { m ->
                        val sel = trailer == m
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(7.dp))
                                .background(if (sel) LabColors.AiViolet.copy(alpha = 0.2f) else LabColors.Card)
                                .clickable { trailer = m }
                                .padding(horizontal = 8.dp, vertical = 5.dp)
                        ) { Text(m.label, style = MonoStyle.copy(fontSize = 10.sp, color = if (sel) LabColors.AiViolet else LabColors.TextMuted)) }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(label, hex, trailer) },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = LabColors.TxBlue, contentColor = Color.White)
            ) { Text(stringResource(R.string.action_save), fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel), color = LabColors.TextMuted) } }
    )
}
