package eu.w0x7ce.bledebugger.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.w0x7ce.bledebugger.R
import eu.w0x7ce.bledebugger.core.model.DeviceTransport
import eu.w0x7ce.bledebugger.core.model.RadarViewMode
import eu.w0x7ce.bledebugger.core.model.ScanSortMode
import eu.w0x7ce.bledebugger.core.model.ScannedDevice
import eu.w0x7ce.bledebugger.ui.BleDebuggerUiState
import eu.w0x7ce.bledebugger.ui.BleDebuggerViewModel
import eu.w0x7ce.bledebugger.ui.ScanFilterMode
import eu.w0x7ce.bledebugger.ui.components.LabBadge
import eu.w0x7ce.bledebugger.ui.components.LivePulseDot
import eu.w0x7ce.bledebugger.ui.components.PrecisionCard
import eu.w0x7ce.bledebugger.ui.components.SegmentedControl
import eu.w0x7ce.bledebugger.ui.components.SignalBarsIcon
import eu.w0x7ce.bledebugger.ui.theme.LabColors
import eu.w0x7ce.bledebugger.ui.theme.MonoStyle
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScanScreen(
    state: BleDebuggerUiState,
    viewModel: BleDebuggerViewModel,
    onRequestRealBleScan: () -> Unit = {}
) {
    var showFilterPanel by remember { mutableStateOf(false) }

    val pinnedDevices = remember(state.devices, state.pinnedRssiAddresses) {
        state.pinnedRssiAddresses.mapNotNull { addr ->
            state.devices.firstOrNull { it.address == addr }
        }
    }

    val filteredDevices = remember(
        state.devices, state.scanSearchQuery, state.scanFilterMode,
        state.rssiThresholdDbm, state.onlyConnectable, state.onlyFavorites,
        state.scanSortMode, state.pinnedRssiAddresses
    ) {
        val q = state.scanSearchQuery.trim().lowercase()
        val base = state.devices.filter { d ->
            if (state.scanFilterMode == ScanFilterMode.BLE && d.transport != DeviceTransport.BLE) return@filter false
            if (state.scanFilterMode == ScanFilterMode.CLASSIC && d.transport != DeviceTransport.CLASSIC) return@filter false
            if (state.scanFilterMode == ScanFilterMode.DECODED && d.decodedSummary.isBlank()) return@filter false
            if (d.smoothedRssi < state.rssiThresholdDbm) return@filter false
            if (state.onlyConnectable && !d.connectable) return@filter false
            if (state.onlyFavorites && !d.isFavorite) return@filter false
            if (q.isNotEmpty()) {
                val match = d.name.lowercase().contains(q) ||
                    d.address.lowercase().contains(q) ||
                    d.vendor.lowercase().contains(q) ||
                    d.decodedSummary.lowercase().contains(q)
                if (!match) return@filter false
            }
            true
        }
        when (state.scanSortMode) {
            ScanSortMode.PINNED_FIRST -> base.sortedWith(
                compareByDescending<ScannedDevice> { it.address in state.pinnedRssiAddresses }
                    .thenByDescending { it.smoothedRssi }
            )
            ScanSortMode.RSSI -> base.sortedByDescending { it.smoothedRssi }
            ScanSortMode.RECENT -> base.sortedByDescending { it.lastSeenNs }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(LabColors.Background)
            .padding(horizontal = 14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Refined Apple × Nordic Top Header
        item {
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            stringResource(R.string.scan_title),
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp,
                            color = LabColors.TextPrimary
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background((if (state.isScanning) LabColors.RxGreen else LabColors.SysAmber).copy(alpha = 0.14f))
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            LivePulseDot(
                                if (state.isScanning) LabColors.RxGreen else LabColors.SysAmber,
                                active = state.isScanning,
                                size = 6.dp
                            )
                            Text(
                                if (state.isScanning) stringResource(R.string.scan_count_badge, state.devices.size)
                                else stringResource(R.string.scan_paused_badge),
                                style = MonoStyle.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (state.isScanning) LabColors.RxGreen else LabColors.SysAmber
                                )
                            )
                        }
                    }
                    Text(
                        stringResource(if (state.isDemoMode) R.string.scan_subtitle_demo else R.string.scan_subtitle_live),
                        fontSize = 11.sp,
                        color = LabColors.TextMuted
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LabColors.Surface)
                            .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable { viewModel.setLanguageDialogVisible(true) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Default.Language, contentDescription = stringResource(R.string.action_language), tint = LabColors.TextSecondary, modifier = Modifier.size(14.dp))
                        Text(state.appLanguage.shortBadge, style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextSecondary))
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LabColors.Surface)
                            .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(10.dp))
                            .clickable { viewModel.setSettingsDialogVisible(true) }
                            .padding(horizontal = 8.dp, vertical = 7.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = stringResource(R.string.cd_settings),
                            tint = LabColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(LabColors.CardElevated)
                            .border(0.75.dp, LabColors.HairlineStrong, RoundedCornerShape(10.dp))
                            .clickable {
                                if (!state.isDemoMode && !state.isScanning) {
                                    onRequestRealBleScan()
                                } else {
                                    viewModel.toggleScanning()
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 7.dp)
                    ) {
                        Text(
                            stringResource(if (state.isScanning) R.string.action_pause else R.string.scan_btn_scan),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = LabColors.TxBlue
                        )
                    }
                }
            }
        }

        // 4-Slot Pinned Multi-Device RSSI Tracker
        item {
            PinnedRssiRadarCard(
                pinnedDevices = pinnedDevices,
                radarViewMode = state.radarViewMode,
                expanded = state.isRssiChartExpanded,
                onModeChange = viewModel::setRadarViewMode,
                onToggleExpand = viewModel::toggleRssiChartExpanded,
                onUnpin = viewModel::togglePinRssi
            )
        }

        // Clean Apple-style Search Bar + Filter Button
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(LabColors.Surface)
                        .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(12.dp))
                        .padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(Icons.Default.Search, contentDescription = null, tint = LabColors.TextDim, modifier = Modifier.size(16.dp))
                    BasicTextField(
                        value = state.scanSearchQuery,
                        onValueChange = viewModel::setScanSearch,
                        singleLine = true,
                        textStyle = MonoStyle.copy(fontSize = 12.sp, color = LabColors.TextPrimary),
                        cursorBrush = SolidColor(LabColors.TxBlue),
                        modifier = Modifier.fillMaxWidth(),
                        decorationBox = { inner ->
                            if (state.scanSearchQuery.isEmpty()) {
                                Text(stringResource(R.string.scan_search_placeholder), fontSize = 12.sp, color = LabColors.TextDim)
                            }
                            inner()
                        }
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (showFilterPanel) LabColors.TxBlue.copy(alpha = 0.16f) else LabColors.Surface)
                        .border(0.75.dp, if (showFilterPanel) LabColors.TxBlue.copy(alpha = 0.5f) else LabColors.Hairline, RoundedCornerShape(12.dp))
                        .clickable { showFilterPanel = !showFilterPanel }
                        .padding(horizontal = 11.dp, vertical = 9.dp)
                ) {
                    Icon(Icons.Default.FilterList, contentDescription = stringResource(R.string.cd_filter), tint = if (showFilterPanel) LabColors.TxBlue else LabColors.TextMuted, modifier = Modifier.size(18.dp))
                }
            }
        }

        // Filter & Sort Chips (soft tonal pills, zero box clutter)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ScanFilterMode.entries.forEach { mode ->
                    val selected = state.scanFilterMode == mode
                    val count = when (mode) {
                        ScanFilterMode.ALL -> state.devices.size
                        ScanFilterMode.BLE -> state.devices.count { it.transport == DeviceTransport.BLE }
                        ScanFilterMode.CLASSIC -> state.devices.count { it.transport == DeviceTransport.CLASSIC }
                        ScanFilterMode.DECODED -> state.devices.count { it.decodedSummary.isNotBlank() }
                    }
                    val modeLbl = stringResource(
                        when (mode) {
                            ScanFilterMode.ALL -> R.string.scan_filter_all
                            ScanFilterMode.BLE -> R.string.scan_filter_ble
                            ScanFilterMode.CLASSIC -> R.string.scan_filter_classic
                            ScanFilterMode.DECODED -> R.string.scan_filter_decoded
                        }
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) LabColors.TxBlue else LabColors.Card)
                            .clickable { viewModel.setScanFilterMode(mode) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            "$modeLbl $count",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (selected) Color.White else LabColors.TextMuted
                        )
                    }
                }
                Box(modifier = Modifier.width(1.dp).height(14.dp).background(LabColors.Hairline))
                ScanSortMode.entries.forEach { sort ->
                    val selected = state.scanSortMode == sort
                    val sortLbl = stringResource(
                        when (sort) {
                            ScanSortMode.PINNED_FIRST -> R.string.scan_sort_pinned
                            ScanSortMode.RSSI -> R.string.scan_sort_rssi
                            ScanSortMode.RECENT -> R.string.scan_sort_recent
                        }
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(9.dp))
                            .background(if (selected) LabColors.RxGreen.copy(alpha = 0.14f) else Color.Transparent)
                            .clickable { viewModel.setScanSortMode(sort) }
                            .padding(horizontal = 9.dp, vertical = 6.dp)
                    ) {
                        Text(
                            sortLbl,
                            fontSize = 11.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) LabColors.RxGreen else LabColors.TextDim
                        )
                    }
                }
            }
        }

        if (showFilterPanel) {
            item {
                PrecisionCard(backgroundColor = LabColors.Surface) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(stringResource(R.string.scan_rssi_threshold), fontSize = 12.sp, color = LabColors.TextSecondary)
                        Text("≥ ${state.rssiThresholdDbm} dBm", style = MonoStyle.copy(fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TxBlue))
                    }
                    Slider(
                        value = state.rssiThresholdDbm.toFloat(),
                        onValueChange = { viewModel.setRssiThreshold(it.roundToInt()) },
                        valueRange = -95f..-35f,
                        colors = SliderDefaults.colors(thumbColor = LabColors.TxBlue, activeTrackColor = LabColors.TxBlue, inactiveTrackColor = LabColors.HairlineStrong)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { viewModel.toggleOnlyConnectable() }) {
                            Checkbox(checked = state.onlyConnectable, onCheckedChange = { viewModel.toggleOnlyConnectable() }, colors = CheckboxDefaults.colors(checkedColor = LabColors.TxBlue))
                            Text(stringResource(R.string.scan_only_connectable), fontSize = 12.sp, color = LabColors.TextPrimary)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { viewModel.toggleOnlyFavorites() }) {
                            Checkbox(checked = state.onlyFavorites, onCheckedChange = { viewModel.toggleOnlyFavorites() }, colors = CheckboxDefaults.colors(checkedColor = LabColors.SysAmber))
                            Text(stringResource(R.string.scan_only_favorites), fontSize = 12.sp, color = LabColors.TextPrimary)
                        }
                    }
                }
            }
        }

        if (filteredDevices.isEmpty()) {
            item {
                PrecisionCard(backgroundColor = LabColors.Surface) {
                    val emptyRes = when {
                        state.isDemoMode -> R.string.scan_empty_demo
                        state.isScanning -> R.string.scan_empty_live
                        else -> R.string.scan_empty_live_idle
                    }
                    Text(
                        stringResource(emptyRes),
                        fontSize = 12.sp,
                        color = LabColors.TextMuted
                    )
                }
            }
        }

        items(filteredDevices, key = { it.address }) { dev ->
            val pinSlotIndex = state.pinnedRssiAddresses.indexOf(dev.address)
            val pinColor = if (pinSlotIndex >= 0) LabColors.PinSlots[pinSlotIndex % LabColors.PinSlots.size] else null
            ScannedDeviceCard(
                device = dev,
                pinSlotIndex = pinSlotIndex,
                pinColor = pinColor,
                onTogglePin = { viewModel.togglePinRssi(dev.address) },
                onToggleFav = { viewModel.toggleFavorite(dev.address) },
                onInspectRaw = { viewModel.inspectRawAd(dev) },
                onConnect = { viewModel.connectToDevice(dev) }
            )
        }

        item { Spacer(Modifier.height(14.dp)) }
    }

    state.inspectedDevice?.let { dev ->
        ModalBottomSheet(
            onDismissRequest = { viewModel.inspectRawAd(null) },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = LabColors.Surface,
            contentColor = LabColors.TextPrimary
        ) {
            RawAdInspectorSheet(device = dev, onClose = { viewModel.inspectRawAd(null) })
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PinnedRssiRadarCard(
    pinnedDevices: List<ScannedDevice>,
    radarViewMode: RadarViewMode,
    expanded: Boolean,
    onModeChange: (RadarViewMode) -> Unit,
    onToggleExpand: () -> Unit,
    onUnpin: (String) -> Unit
) {
    PrecisionCard(backgroundColor = LabColors.Surface, cornerRadius = 18.dp, padding = 13.dp) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Text(stringResource(R.string.scan_rssi_title), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
                LabBadge("${pinnedDevices.size}/4", LabColors.TxBlue)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                RadarViewMode.entries.forEach { m ->
                    val sel = radarViewMode == m
                    Text(
                        stringResource(if (m == RadarViewMode.CURVE) R.string.scan_radar_curve else R.string.scan_radar_sonar),
                        fontSize = 11.sp,
                        fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (sel) LabColors.TxBlue else LabColors.TextDim,
                        modifier = Modifier.clickable { onModeChange(m) }
                    )
                }
                Text(
                    stringResource(if (expanded) R.string.action_collapse else R.string.action_expand),
                    fontSize = 11.sp,
                    color = LabColors.TextMuted,
                    modifier = Modifier.clickable(onClick = onToggleExpand)
                )
            }
        }

        Spacer(Modifier.height(8.dp))
        if (pinnedDevices.isEmpty()) {
            Text(
                stringResource(R.string.scan_rssi_empty_hint),
                fontSize = 11.sp,
                color = LabColors.TextDim
            )
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                pinnedDevices.forEachIndexed { idx, dev ->
                    val slotColor = LabColors.PinSlots[idx % LabColors.PinSlots.size]
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .background(slotColor.copy(alpha = 0.13f))
                            .clickable { onUnpin(dev.address) }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(slotColor))
                        Text(dev.name.take(9), fontSize = 10.sp, fontWeight = FontWeight.Medium, color = LabColors.TextPrimary)
                        Text("${dev.smoothedRssi.roundToInt()}", style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold, color = slotColor))
                        Text("×", fontSize = 10.sp, color = LabColors.TextMuted)
                    }
                }
            }
        }

        if (expanded && pinnedDevices.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            if (radarViewMode == RadarViewMode.CURVE) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(114.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxHeight().padding(vertical = 2.dp),
                        verticalArrangement = Arrangement.SpaceBetween,
                        horizontalAlignment = Alignment.End
                    ) {
                        listOf("-30", "-50", "-70", "-90").forEach { lbl ->
                            Text(lbl, style = MonoStyle.copy(fontSize = 9.sp, color = LabColors.TextDim))
                        }
                    }
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(10.dp))
                            .background(LabColors.ScopeCanvas)
                    ) {
                        val w = size.width
                        val h = size.height
                        listOf(0.333f, 0.666f).forEach { frac ->
                            drawLine(LabColors.ScopeGrid, Offset(0f, h * frac), Offset(w, h * frac), strokeWidth = 1f)
                        }
                        pinnedDevices.forEachIndexed { idx, dev ->
                            val color = LabColors.PinSlots[idx % LabColors.PinSlots.size]
                            val rawHist = dev.rawRssiHistory
                            val smoothHist = dev.rssiHistory

                            if (rawHist.size > 1) {
                                rawHist.forEachIndexed { i, v ->
                                    val x = (i.toFloat() / (rawHist.size - 1).coerceAtLeast(1)) * (w - 10f)
                                    val norm = ((v - (-90f)) / (-30f - (-90f))).coerceIn(0.05f, 0.95f)
                                    drawCircle(color.copy(alpha = 0.22f), radius = 2.0f, center = Offset(x, h - norm * h))
                                }
                            }

                            if (smoothHist.size > 1) {
                                val linePath = Path()
                                val areaPath = Path()
                                var lastX = 0f
                                var lastY = 0f
                                smoothHist.forEachIndexed { i, v ->
                                    val x = (i.toFloat() / (smoothHist.size - 1).coerceAtLeast(1)) * (w - 10f)
                                    val norm = ((v - (-90f)) / (-30f - (-90f))).coerceIn(0.05f, 0.95f)
                                    val y = h - norm * h
                                    if (i == 0) {
                                        linePath.moveTo(x, y)
                                        areaPath.moveTo(x, h)
                                        areaPath.lineTo(x, y)
                                    } else {
                                        linePath.lineTo(x, y)
                                        areaPath.lineTo(x, y)
                                    }
                                    lastX = x
                                    lastY = y
                                }
                                areaPath.lineTo(lastX, h)
                                areaPath.close()
                                if (idx == 0) {
                                    drawPath(
                                        areaPath,
                                        Brush.verticalGradient(
                                            colors = listOf(color.copy(alpha = 0.16f), Color.Transparent),
                                            startY = 0f,
                                            endY = h
                                        )
                                    )
                                }
                                drawPath(
                                    linePath,
                                    color,
                                    style = Stroke(width = 3.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                                drawCircle(color.copy(alpha = 0.30f), radius = 8.5f, center = Offset(lastX, lastY))
                                drawCircle(color, radius = 3.8f, center = Offset(lastX, lastY))
                            }
                        }
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    pinnedDevices.forEachIndexed { idx, dev ->
                        val color = LabColors.PinSlots[idx % LabColors.PinSlots.size]
                        val strengthPct = ((dev.smoothedRssi - (-95f)) / (-30f - (-95f))).coerceIn(0.06f, 1f)
                        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(dev.name, fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LabColors.TextPrimary)
                                Text(
                                    "${dev.smoothedRssi.roundToInt()} dBm · ~%.1fm".format(dev.estimatedDistanceMeters),
                                    style = MonoStyle.copy(fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = color)
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(LabColors.ScopeCanvas)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(strengthPct)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.55f), color)))
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ScannedDeviceCard(
    device: ScannedDevice,
    pinSlotIndex: Int,
    pinColor: Color?,
    onTogglePin: () -> Unit,
    onToggleFav: () -> Unit,
    onInspectRaw: () -> Unit,
    onConnect: () -> Unit
) {
    val isPinned = pinSlotIndex >= 0
    val rssiColor = when {
        device.smoothedRssi >= -55f -> LabColors.RxGreen
        device.smoothedRssi >= -70f -> LabColors.SysAmber
        else -> LabColors.ErrRed
    }

    PrecisionCard(borderColor = pinColor?.copy(alpha = 0.45f) ?: LabColors.Hairline) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    if (isPinned && pinColor != null) {
                        Box(modifier = Modifier.size(7.dp).clip(CircleShape).background(pinColor))
                    }
                    Text(
                        device.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = (-0.2).sp,
                        color = LabColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Icon(
                        imageVector = if (device.isFavorite) Icons.Default.Star else Icons.Outlined.StarOutline,
                        contentDescription = stringResource(R.string.cd_favorite),
                        tint = if (device.isFavorite) LabColors.SysAmber else LabColors.TextDim,
                        modifier = Modifier.size(16.dp).clickable(onClick = onToggleFav)
                    )
                }
                Text(
                    "${device.address}  ·  ${device.addressType.displayName}",
                    style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted)
                )
                Text(device.vendor, fontSize = 11.sp, color = LabColors.TxBlue.copy(alpha = 0.9f))
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    SignalBarsIcon(device.smoothedRssi, rssiColor)
                    Text(
                        "${device.smoothedRssi.roundToInt()}",
                        style = MonoStyle.copy(fontSize = 15.sp, fontWeight = FontWeight.Bold, color = rssiColor)
                    )
                }
                val intervalText = if (device.advIntervalMs > 0) " · ${device.advIntervalMs}ms" else ""
                Text(
                    "dBm · ~%.1fm%s".format(device.estimatedDistanceMeters, intervalText),
                    style = MonoStyle.copy(fontSize = 9.5.sp, color = LabColors.TextMuted)
                )
                if (device.rssiHistory.size >= 4) {
                    Canvas(modifier = Modifier.width(66.dp).height(14.dp)) {
                        val h = size.height
                        val w = size.width
                        val hist = device.rssiHistory.takeLast(20)
                        val p = Path()
                        hist.forEachIndexed { i, v ->
                            val x = (i.toFloat() / (hist.size - 1).coerceAtLeast(1)) * w
                            val norm = ((v - (-92f)) / (-32f - (-92f))).coerceIn(0.08f, 0.92f)
                            val y = h - norm * h
                            if (i == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        drawPath(p, (pinColor ?: rssiColor).copy(alpha = 0.85f), style = Stroke(width = 2.0f, cap = StrokeCap.Round))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            when {
                device.transport == DeviceTransport.CLASSIC -> LabBadge("CLASSIC", LabColors.SysAmber)
                device.isExtended -> LabBadge("BLE 5 EXT", LabColors.TxBlue)
                else -> LabBadge("LEGACY", LabColors.TextMuted)
            }
            LabBadge(device.phyLabel, LabColors.RxGreen)
            device.txPowerDbm?.let { LabBadge("TX +${it}dBm", LabColors.TextSecondary) }
            device.advertisingSid?.let { LabBadge("SID 0x0$it", LabColors.TextMuted) }
        }

        if (device.decodedSummary.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(9.dp))
                    .background(LabColors.ControlTrack)
                    .padding(horizontal = 9.dp, vertical = 6.dp)
            ) {
                Text(
                    device.decodedSummary,
                    style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextSecondary),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (isPinned && pinColor != null) pinColor.copy(alpha = 0.16f) else LabColors.Surface)
                    .border(0.75.dp, pinColor?.copy(alpha = 0.55f) ?: LabColors.Hairline, RoundedCornerShape(10.dp))
                    .clickable(onClick = onTogglePin)
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = if (isPinned) Icons.Default.PushPin else Icons.Outlined.PushPin,
                    contentDescription = stringResource(R.string.scan_pin_track),
                    tint = pinColor ?: LabColors.TextMuted,
                    modifier = Modifier.size(13.dp)
                )
                Text(
                    if (isPinned) stringResource(R.string.scan_pin_slot, pinSlotIndex + 1) else stringResource(R.string.scan_pin_track),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium,
                    color = pinColor ?: LabColors.TextMuted
                )
            }
            if (device.adBlocks.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.Surface)
                        .border(0.75.dp, LabColors.Hairline, RoundedCornerShape(10.dp))
                        .clickable(onClick = onInspectRaw)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        "AD ${device.rawAdBytes.size}B",
                        style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.Medium, color = LabColors.TextSecondary)
                    )
                }
            }
            if (device.connectable) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.TxBlue)
                        .clickable(onClick = onConnect)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        stringResource(if (device.transport == DeviceTransport.CLASSIC) R.string.scan_open_spp else R.string.scan_connect),
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(LabColors.ControlTrack)
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(stringResource(R.string.scan_non_connectable), fontSize = 11.sp, color = LabColors.TextDim)
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RawAdInspectorSheet(device: ScannedDevice, onClose: () -> Unit) {
    var selectedIdx by remember { mutableIntStateOf(0) }
    val blocks = device.adBlocks
    val selected = blocks.getOrNull(selectedIdx)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Column {
                Text(stringResource(R.string.scan_raw_ad_title), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = LabColors.TextPrimary)
                Text(device.name, style = MonoStyle.copy(fontSize = 11.sp, color = LabColors.TextMuted))
            }
            IconButton(onClick = onClose) { Icon(Icons.Default.Close, contentDescription = stringResource(R.string.action_close), tint = LabColors.TextMuted) }
        }
        Text(stringResource(R.string.scan_raw_ad_hint), fontSize = 12.sp, color = LabColors.TextMuted)
        FlowRow(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(LabColors.ScopeCanvas)
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            blocks.forEachIndexed { idx, blk ->
                val color = Color(blk.colorHex)
                val isSel = idx == selectedIdx
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(7.dp))
                        .background(color.copy(alpha = if (isSel) 0.28f else 0.12f))
                        .let { if (isSel) it.border(1.dp, color, RoundedCornerShape(7.dp)) else it }
                        .clickable { selectedIdx = idx }
                        .padding(horizontal = 6.dp, vertical = 3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    blk.bytesHex.forEachIndexed { bi, b ->
                        Text(
                            text = b,
                            style = MonoStyle.copy(
                                fontSize = 11.sp,
                                fontWeight = if (bi < 2) FontWeight.Bold else FontWeight.Normal,
                                textDecoration = if (bi < 2) TextDecoration.Underline else TextDecoration.None,
                                color = color
                            )
                        )
                    }
                }
            }
        }
        selected?.let {
            val c = Color(it.colorHex)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(LabColors.Card)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("ASCII  \"${it.asciiPreview}\"", style = MonoStyle.copy(fontSize = 11.sp, color = LabColors.TextSecondary))
                Text("${it.bytesHex.size} bytes", style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c))
            }
        }
        blocks.forEachIndexed { idx, blk ->
            val c = Color(blk.colorHex)
            val isSel = idx == selectedIdx
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (isSel) LabColors.CardElevated else LabColors.Card)
                    .let { if (isSel) it.border(0.75.dp, c.copy(alpha = 0.55f), RoundedCornerShape(12.dp)) else it }
                    .clickable { selectedIdx = idx }
                    .padding(11.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("[0x%02X] %s".format(blk.adType, blk.typeName), style = MonoStyle.copy(fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = c))
                    Text("Len ${blk.length}", style = MonoStyle.copy(fontSize = 10.sp, color = LabColors.TextMuted))
                }
                Spacer(Modifier.height(3.dp))
                Text(blk.description, fontSize = 12.sp, color = LabColors.TextPrimary)
            }
        }
        Button(
            onClick = onClose,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(containerColor = LabColors.TxBlue, contentColor = Color.White)
        ) { Text(stringResource(R.string.action_done), fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(16.dp))
    }
}
