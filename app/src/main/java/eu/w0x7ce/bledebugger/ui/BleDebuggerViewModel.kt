package eu.w0x7ce.bledebugger.ui

import android.app.Application
import android.content.Context
import androidx.annotation.StringRes
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import eu.w0x7ce.bledebugger.BleDebuggerApplication
import eu.w0x7ce.bledebugger.R
import eu.w0x7ce.bledebugger.core.ble.ClassicSppClient
import eu.w0x7ce.bledebugger.core.ble.DemoSignalGenerator
import eu.w0x7ce.bledebugger.core.ble.SerialGattEngine
import eu.w0x7ce.bledebugger.core.dict.BluetoothDictionaries
import eu.w0x7ce.bledebugger.core.i18n.AppLanguage
import eu.w0x7ce.bledebugger.core.i18n.LanguageManager
import eu.w0x7ce.bledebugger.core.model.AiInferenceResult
import eu.w0x7ce.bledebugger.core.model.BenchmarkMetrics
import eu.w0x7ce.bledebugger.core.model.BlePhy
import eu.w0x7ce.bledebugger.core.model.ByteHeatmapCell
import eu.w0x7ce.bledebugger.core.model.ConnectedSession
import eu.w0x7ce.bledebugger.core.model.ConnectionPriorityMode
import eu.w0x7ce.bledebugger.core.model.ConsoleEntry
import eu.w0x7ce.bledebugger.core.model.ConsoleFilter
import eu.w0x7ce.bledebugger.core.model.DeviceTransport
import eu.w0x7ce.bledebugger.core.model.GattErrorDiagnostic
import eu.w0x7ce.bledebugger.core.model.GattProperty
import eu.w0x7ce.bledebugger.core.model.LogDirection
import eu.w0x7ce.bledebugger.core.model.MacroProject
import eu.w0x7ce.bledebugger.core.model.MacroStep
import eu.w0x7ce.bledebugger.core.model.MacroStepStatus
import eu.w0x7ce.bledebugger.core.model.MacroStepType
import eu.w0x7ce.bledebugger.core.model.MainTab
import eu.w0x7ce.bledebugger.core.model.PayloadFormat
import eu.w0x7ce.bledebugger.core.model.ProtocolSchema
import eu.w0x7ce.bledebugger.core.model.QuickCommand
import eu.w0x7ce.bledebugger.core.model.RadarViewMode
import eu.w0x7ce.bledebugger.core.model.ScanSortMode
import eu.w0x7ce.bledebugger.core.model.ScannedDevice
import eu.w0x7ce.bledebugger.core.model.TrailerMode
import eu.w0x7ce.bledebugger.core.model.TriggerEdge
import eu.w0x7ce.bledebugger.core.model.VirtualPeripheralTemplate
import eu.w0x7ce.bledebugger.core.model.WriteMode
import eu.w0x7ce.bledebugger.core.protocol.AiProtocolAnalyzer
import eu.w0x7ce.bledebugger.core.protocol.BinaryProtocolDecoder
import eu.w0x7ce.bledebugger.core.protocol.ChecksumEngine
import eu.w0x7ce.bledebugger.core.protocol.KalmanRssiFilter
import eu.w0x7ce.bledebugger.core.protocol.LockFreeRingBuffer
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.sin
import kotlin.random.Random

enum class ScanFilterMode(val label: String) {
    ALL("All"),
    BLE("BLE 5.0"),
    CLASSIC("Classic"),
    DECODED("Decoded")
}

enum class DebugViewMode(val label: String) {
    TERMINAL("Terminal"),
    GATT_TREE("GATT Tree")
}

enum class LabSubTab(val label: String) {
    BENCHMARK("Bench"),
    MACRO("Macro"),
    SERVER("Server"),
    AI_REVERSE("AI Rev")
}

data class ScopeUiState(
    val activeSchema: ProtocolSchema = BinaryProtocolDecoder.defaultFocSchema,
    val isPaused: Boolean = false,
    val showCursors: Boolean = true,
    val cursorAPct: Float = 0.30f,
    val cursorBPct: Float = 0.68f,
    val triggerEdge: TriggerEdge = TriggerEdge.AUTO,
    val ch1Visible: Boolean = true,
    val ch2Visible: Boolean = true,
    val ch3Visible: Boolean = true,
    val rpmCurrent: Int = 0,
    val rpmMin: Int = 0,
    val rpmMax: Int = 0,
    val rpmAvg: Int = 0,
    val angleDeg: Float = 0f,
    val tempC: Float = 0f,
    val flagsByte: Int = 0,
    val latestRawHex: String = "",
    val sampleRateHz: Float = 0f,
    val tickVersion: Long = 0L,
    val isFullscreen: Boolean = false
)

private fun idleBenchmarkMetrics(): BenchmarkMetrics = BenchmarkMetrics(
    isRunning = false,
    progress = 0f,
    mtu = 247,
    phy = BlePhy.PHY_2M,
    priority = ConnectionPriorityMode.HIGH,
    txThroughputKBs = 0f,
    rxThroughputKBs = 0f,
    packetsPerSecond = 0,
    totalPackets = 0,
    lostPackets = 0,
    outOfOrderPackets = 0,
    estimatedConnIntervalMs = 0f,
    jitterHistogramBins = emptyList()
)

private fun idleLiveMacroProject(): MacroProject = MacroProject(
    name = "live_gatt_check",
    targetFilter = "active_session",
    steps = listOf(
        MacroStep(1, MacroStepType.CONNECT, "Verify Connection", "Check active GATT/SPP link"),
        MacroStep(2, MacroStepType.NEGOTIATE_LINK, "Request MTU 247", "BluetoothGatt.requestMtu(247)"),
        MacroStep(3, MacroStepType.NEGOTIATE_LINK, "Set PHY LE 2M", "setPreferredPhy(PHY_LE_2M)"),
        MacroStep(4, MacroStepType.ASSERT, "Check GATT Services", "Verify discovered services"),
        MacroStep(5, MacroStepType.ENABLE_NOTIFY, "Enable Notify", "Bind RX characteristic CCCD"),
        MacroStep(6, MacroStepType.WRITE, "Write Test Frame", "Send probe frame on bound TX")
    )
)

data class BleDebuggerUiState(
    val currentTab: MainTab = MainTab.SCAN,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val showLanguageDialog: Boolean = false,
    val showSettingsDialog: Boolean = false,
    val demoGuideStep: Int = 0,
    val isDemoMode: Boolean = false,
    val isScanning: Boolean = false,
    val scanSearchQuery: String = "",
    val scanFilterMode: ScanFilterMode = ScanFilterMode.ALL,
    val rssiThresholdDbm: Int = -95,
    val onlyConnectable: Boolean = false,
    val onlyFavorites: Boolean = false,
    val scanSortMode: ScanSortMode = ScanSortMode.PINNED_FIRST,
    val radarViewMode: RadarViewMode = RadarViewMode.CURVE,
    val isRssiChartExpanded: Boolean = true,
    val pinnedRssiAddresses: List<String> = emptyList(),
    val devices: List<ScannedDevice> = emptyList(),
    val inspectedDevice: ScannedDevice? = null,
    val sessions: List<ConnectedSession> = emptyList(),
    val activeSessionId: String = "",
    val debugViewMode: DebugViewMode = DebugViewMode.TERMINAL,
    val payloadFormat: PayloadFormat = PayloadFormat.HEX,
    val writeMode: WriteMode = WriteMode.WITH_RESPONSE,
    val trailerMode: TrailerMode = TrailerMode.CRC16_MODBUS,
    val quickCommandInput: String = "AA 55 01 05 DC",
    val quickCommands: List<QuickCommand> = emptyList(),
    val consoleFilter: ConsoleFilter = ConsoleFilter.ALL,
    val isConsolePaused: Boolean = false,
    val isLoopSending: Boolean = false,
    val isTxSending: Boolean = false,
    val activeErrorDiagnostic: GattErrorDiagnostic? = null,
    val scope: ScopeUiState = ScopeUiState(),
    val showSchemaDialog: Boolean = false,
    val labSubTab: LabSubTab = LabSubTab.BENCHMARK,
    val benchmark: BenchmarkMetrics = idleBenchmarkMetrics(),
    val macroProject: MacroProject = idleLiveMacroProject(),
    val isMacroRunning: Boolean = false,
    val serverAdvertising: Boolean = false,
    val serverTemplate: VirtualPeripheralTemplate = VirtualPeripheralTemplate.FOC_MOTOR,
    val serverFrequencyHz: Int = 100,
    val serverConnectedClients: List<String> = emptyList(),
    val aiHeatmap: List<ByteHeatmapCell> = emptyList(),
    val aiInference: AiInferenceResult? = null,
    val toastMessage: String? = null
) {
    val activeSession: ConnectedSession?
        get() = sessions.firstOrNull { it.sessionId == activeSessionId } ?: sessions.firstOrNull()
}

class BleDebuggerViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as BleDebuggerApplication
    private val sppClient = ClassicSppClient(viewModelScope)
    private val logIdGen = AtomicLong(1L)
    private val timeFormat = SimpleDateFormat("mm:ss.SSS", Locale.US)

    // Pre-allocated zero-GC ring buffers for 60fps Canvas oscilloscope
    val rpmBuffer = LockFreeRingBuffer(capacity = 180)
    val angleBuffer = LockFreeRingBuffer(capacity = 180)
    val tempBuffer = LockFreeRingBuffer(capacity = 180)

    private val capturedFrames = ArrayDeque<ByteArray>(32)
    private val pendingTxStartNs = mutableMapOf<String, Long>()
    private val ntfWindow = mutableMapOf<String, ArrayDeque<Pair<Long, Int>>>()
    private val savedFavorites = mutableSetOf<String>()

    // Live benchmark capture state
    @Volatile
    private var benchmarkCaptureActive = false
    private var benchmarkPackets = 0
    private var benchmarkBytes = 0L
    private var benchmarkLastNs = 0L
    private val benchmarkDeltasMs = mutableListOf<Float>()

    private var seqCounter = 842
    private var simPhase = 0.0
    private var faultFramesRemaining = 0
    private var loopJob: Job? = null
    private var toastJob: Job? = null
    private var serverPushJob: Job? = null

    private val _uiState = MutableStateFlow(
        BleDebuggerUiState(
            currentTab = MainTab.SCAN,
            appLanguage = AppLanguage.fromTag(app.store.loadLanguageTag()),
            quickCommands = app.store.loadQuickCommands() ?: DemoSignalGenerator.defaultQuickCommands(),
            macroProject = app.store.loadMacros()?.firstOrNull() ?: idleLiveMacroProject()
        )
    )
    val uiState: StateFlow<BleDebuggerUiState> = _uiState.asStateFlow()

    private fun lctx(): Context = LanguageManager.wrapContext(app, _uiState.value.appLanguage).first
    private fun tr(@StringRes id: Int, vararg args: Any): String = lctx().getString(id, *args)

    init {
        savedFavorites.addAll(app.store.loadFavorites())
        val savedSchema = app.store.loadSchemas()?.firstOrNull()
        if (savedSchema != null) {
            _uiState.update { it.copy(scope = it.scope.copy(activeSchema = savedSchema)) }
        }

        // Show interactive guided demo walkthrough ONLY on brand-new first launch.
        // Every subsequent launch opens straight into pure Real BLE mode (re-enterable via Settings).
        val isFirstLaunch = !app.store.hasCompletedFirstLaunch()
        if (isFirstLaunch) {
            app.store.markFirstLaunchCompleted()
            enterDemoGuide(showToastMsg = false)
        } else {
            _uiState.update {
                it.copy(
                    currentTab = MainTab.SCAN,
                    isDemoMode = false,
                    isScanning = false,
                    devices = emptyList(),
                    pinnedRssiAddresses = emptyList(),
                    sessions = emptyList(),
                    activeSessionId = "",
                    scope = ScopeUiState(activeSchema = savedSchema ?: BinaryProtocolDecoder.defaultFocSchema),
                    benchmark = idleBenchmarkMetrics(),
                    macroProject = app.store.loadMacros()?.firstOrNull() ?: idleLiveMacroProject(),
                    aiHeatmap = emptyList(),
                    aiInference = null
                )
            }
        }
        observeRealBleEvents()
        startSignalAndRssiEngine()
    }

    private fun enterDemoSandboxState(showToastMsg: Boolean) {
        rpmBuffer.clear()
        angleBuffer.clear()
        tempBuffer.clear()
        capturedFrames.clear()
        seqCounter = 842
        simPhase = 0.0
        faultFramesRemaining = 0

        val demoDevices = DemoSignalGenerator.initialDemoDevices().map { d ->
            d.copy(isFavorite = d.address in savedFavorites || d.isFavorite)
        }
        val demoSessions = DemoSignalGenerator.initialDemoSessions()

        _uiState.update {
            it.copy(
                isDemoMode = true,
                isScanning = true,
                devices = demoDevices,
                pinnedRssiAddresses = listOf(
                    "EC:62:60:9A:14:F2",
                    "D4:81:CA:3F:09:11",
                    "E1:9F:33:01:4A:1C"
                ),
                sessions = demoSessions,
                activeSessionId = "demo-esp32",
                benchmark = BenchmarkMetrics(),
                macroProject = DemoSignalGenerator.defaultMacroProject()
            )
        }
        seedInitialDemoScopeAndLogs()
        if (showToastMsg) {
            showToast(tr(R.string.toast_demo_mode_enabled))
        }
    }

    private fun clearAllDemoState() {
        loopJob?.cancel()
        loopJob = null
        faultFramesRemaining = 0
        rpmBuffer.clear()
        angleBuffer.clear()
        tempBuffer.clear()
        capturedFrames.clear()
        pendingTxStartNs.clear()
        ntfWindow.clear()
        benchmarkCaptureActive = false

        _uiState.update { state ->
            val realSessions = state.sessions.filterNot { it.isDemo }
            val nextActive = realSessions.firstOrNull { it.sessionId == state.activeSessionId }?.sessionId
                ?: realSessions.firstOrNull()?.sessionId
                ?: ""
            state.copy(
                isLoopSending = false,
                isTxSending = false,
                devices = state.devices.filterNot { it.isDemo },
                pinnedRssiAddresses = state.pinnedRssiAddresses.filter { addr ->
                    state.devices.any { it.address == addr && !it.isDemo }
                },
                sessions = realSessions,
                activeSessionId = nextActive,
                scope = ScopeUiState(activeSchema = state.scope.activeSchema),
                benchmark = idleBenchmarkMetrics(),
                macroProject = app.store.loadMacros()?.firstOrNull() ?: idleLiveMacroProject(),
                aiHeatmap = emptyList(),
                aiInference = null,
                inspectedDevice = state.inspectedDevice?.takeUnless { it.isDemo }
            )
        }
    }

    private fun seedInitialDemoScopeAndLogs() {
        for (i in 0 until 180) {
            val t = i * 0.06
            rpmBuffer.push((1500.0 + sin(t) * 410.0 + sin(t * 3.1) * 55.0).toFloat())
            angleBuffer.push(((i * 7.5) % 360.0).toFloat())
            tempBuffer.push((37.1 + sin(t * 0.3) * 1.3).toFloat())
            if (i >= 156) {
                capturedFrames.addLast(
                    BinaryProtocolDecoder.encodeFocFrame(
                        seq = seqCounter++,
                        rpm = rpmBuffer.latest().toInt(),
                        tempC = tempBuffer.latest(),
                        angleDeg = angleBuffer.latest(),
                        flags = 0x01
                    )
                )
            }
        }
        val rpmStats = rpmBuffer.stats()
        appendLog("demo-esp32", LogDirection.SYS, "ENGINE", "Connected ESP32-S3_FOC_V2 (MTU=247, PHY=LE 2M, CI=7.5ms)")
        appendLog("demo-esp32", LogDirection.SYS, "QUEUE", "SerialGattEngine online · Queue=64 · Timeout=5000ms")
        appendLog("demo-esp32", LogDirection.TX, "0xFF12", "MOTOR_EN [W] -> AA 55 01 01 [CRC16 7A 3C]")
        appendLog("demo-esp32", LogDirection.RX, "0xFF11", "AA 55 00 OK (GATT_SUCCESS) · RTT 8.1ms", rttMs = 8.1f, highlight = true)
        appendLog("demo-esp32", LogDirection.NTF, "0xFF11", "AA 55 4A 03 DC 05 9C 0E ... · rpm=1512, 37.4°C")

        val isZh = LanguageManager.isChineseActive(lctx())
        val frames = capturedFrames.toList()
        val heatmap = AiProtocolAnalyzer.buildHeatmap(frames, isChinese = isZh)
        val inference = if (frames.isNotEmpty()) AiProtocolAnalyzer.analyze(frames, isChinese = isZh) else null
        _uiState.update {
            it.copy(
                scope = it.scope.copy(
                    rpmCurrent = rpmStats.current.toInt(),
                    rpmMin = rpmStats.min.toInt(),
                    rpmMax = rpmStats.max.toInt(),
                    rpmAvg = rpmStats.avg.toInt(),
                    angleDeg = angleBuffer.latest(),
                    tempC = tempBuffer.latest(),
                    flagsByte = 0x01,
                    sampleRateHz = 30f,
                    latestRawHex = ChecksumEngine.toHex(frames.last()),
                    tickVersion = it.scope.tickVersion + 1
                ),
                aiHeatmap = heatmap,
                aiInference = inference
            )
        }
    }

    private fun observeRealBleEvents() {
        viewModelScope.launch {
            app.gattServerSimulator.connectedClients.collect { clients ->
                _uiState.update { it.copy(serverConnectedClients = clients) }
            }
        }
        viewModelScope.launch {
            app.gattServerSimulator.isAdvertising.collect { adv ->
                _uiState.update { it.copy(serverAdvertising = adv) }
                if (!adv) {
                    serverPushJob?.cancel()
                    serverPushJob = null
                }
            }
        }
        viewModelScope.launch {
            app.gattServerSimulator.lastError.collect { err ->
                if (!err.isNullOrBlank()) {
                    showToast(err)
                }
            }
        }
        viewModelScope.launch {
            sppClient.incoming.collect { bytes ->
                val session = _uiState.value.sessions.firstOrNull {
                    !it.isDemo && it.transport == DeviceTransport.CLASSIC && it.isConnected
                } ?: return@collect
                val nowNs = System.nanoTime()
                handleIncomingTelemetryFrame(session.sessionId, "SPP_RX", bytes, nowNs, LogDirection.RX)
            }
        }
        viewModelScope.launch {
            app.scannerController.results.collect { device ->
                if (_uiState.value.isDemoMode) return@collect
                _uiState.update { state ->
                    val existing = state.devices.indexOfFirst { it.address == device.address }
                    val updated = state.devices.toMutableList()
                    if (existing >= 0) {
                        val prev = updated[existing]
                        val hist = (prev.rssiHistory + device.smoothedRssi).takeLast(48)
                        val rawHist = (prev.rawRssiHistory + device.rawRssi.toFloat()).takeLast(48)
                        updated[existing] = device.copy(
                            isFavorite = prev.isFavorite || device.address in savedFavorites,
                            rssiHistory = hist,
                            rawRssiHistory = rawHist
                        )
                    } else {
                        updated.add(
                            device.copy(
                                isFavorite = device.address in savedFavorites,
                                rssiHistory = listOf(device.smoothedRssi),
                                rawRssiHistory = listOf(device.rawRssi.toFloat())
                            )
                        )
                    }
                    state.copy(devices = updated)
                }
            }
        }
        viewModelScope.launch {
            app.gattEngine.events.collect { event ->
                val sessionId = _uiState.value.sessions.firstOrNull {
                    when (event) {
                        is SerialGattEngine.GattEvent.Connected -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.Disconnected -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.MtuChanged -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.PhyUpdated -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.CharacteristicRead -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.CharacteristicWritten -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.CharacteristicNotify -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.RssiRead -> it.deviceAddress == event.address
                        is SerialGattEngine.GattEvent.Error -> it.deviceAddress == event.address
                    }
                }?.sessionId ?: _uiState.value.activeSessionId

                when (event) {
                    is SerialGattEngine.GattEvent.Connected -> {
                        val allChars = event.services.flatMap { it.characteristics }
                        val txChar = allChars.firstOrNull {
                            GattProperty.WRITE_NO_RESPONSE in it.properties || GattProperty.WRITE in it.properties
                        }?.shortCode ?: "—"
                        val rxChar = allChars.firstOrNull {
                            GattProperty.NOTIFY in it.properties || GattProperty.INDICATE in it.properties
                        }?.shortCode ?: allChars.firstOrNull {
                            GattProperty.READ in it.properties
                        }?.shortCode ?: "—"
                        val boundServices = event.services.map { svc ->
                            svc.copy(
                                characteristics = svc.characteristics.map { ch ->
                                    ch.copy(
                                        isBoundTx = ch.shortCode == txChar,
                                        isBoundRx = ch.shortCode == rxChar
                                    )
                                }
                            )
                        }
                        appendLog(sessionId, LogDirection.SYS, "GATT", tr(R.string.log_gatt_connected, event.services.size))
                        if (txChar != "—" || rxChar != "—") {
                            appendLog(sessionId, LogDirection.SYS, "BIND", tr(R.string.log_channel_bound, txChar, rxChar))
                        }
                        updateSession(sessionId) {
                            it.copy(
                                isConnected = true,
                                services = boundServices,
                                boundTxChar = txChar,
                                boundRxChar = rxChar
                            )
                        }
                    }
                    is SerialGattEngine.GattEvent.Disconnected -> {
                        appendLog(sessionId, LogDirection.ERR, "GATT", tr(R.string.log_gatt_disconnected, event.status), statusCode = event.status)
                        updateSession(sessionId) { it.copy(isConnected = false, ntfRateHz = 0f, rxRateBytesPerSec = 0) }
                    }
                    is SerialGattEngine.GattEvent.MtuChanged -> {
                        appendLog(sessionId, LogDirection.SYS, "MTU", tr(R.string.log_mtu_negotiated, event.mtu))
                        updateSession(sessionId) { it.copy(mtu = event.mtu) }
                    }
                    is SerialGattEngine.GattEvent.PhyUpdated -> {
                        appendLog(sessionId, LogDirection.SYS, "PHY", "TX=${event.txPhy.label}, RX=${event.rxPhy.label}")
                        updateSession(sessionId) { it.copy(txPhy = event.txPhy, rxPhy = event.rxPhy) }
                    }
                    is SerialGattEngine.GattEvent.CharacteristicRead -> {
                        val rtt = pendingTxStartNs.remove(sessionId)?.let { (System.nanoTime() - it) / 1_000_000f }
                        val chShort = BluetoothDictionaries.formatShortCode(event.uuid)
                        appendLog(
                            sessionId, LogDirection.RD, chShort,
                            ChecksumEngine.formatBytes(event.value, _uiState.value.payloadFormat),
                            rawBytes = event.value, statusCode = event.status, rttMs = rtt, highlight = true
                        )
                        updateCharacteristicValue(sessionId, chShort, event.value)
                        if (rtt != null) {
                            updateSession(sessionId) { it.copy(lastStatusRttMs = rtt, lastStatusError = event.status != 0) }
                        }
                    }
                    is SerialGattEngine.GattEvent.CharacteristicWritten -> {
                        val rtt = pendingTxStartNs.remove(sessionId)?.let { (System.nanoTime() - it) / 1_000_000f }
                        val chShort = BluetoothDictionaries.formatShortCode(event.uuid)
                        val rttSuffix = rtt?.let { " · RTT %.1fms".format(it) }.orEmpty()
                        appendLog(
                            sessionId, LogDirection.RX, chShort,
                            "ACK status=${event.status}$rttSuffix",
                            statusCode = event.status,
                            rttMs = rtt,
                            highlight = true
                        )
                        updateSession(sessionId) {
                            it.copy(
                                lastStatusText = "✓ $chShort ACK (status=${event.status})$rttSuffix",
                                lastStatusRttMs = rtt ?: it.lastStatusRttMs,
                                lastStatusError = event.status != 0
                            )
                        }
                    }
                    is SerialGattEngine.GattEvent.CharacteristicNotify -> {
                        val chShort = BluetoothDictionaries.formatShortCode(event.uuid)
                        handleIncomingTelemetryFrame(sessionId, chShort, event.value, event.timestampNs, LogDirection.NTF)
                    }
                    is SerialGattEngine.GattEvent.RssiRead -> {
                        updateSession(sessionId) { it.copy(rssiDbm = event.rssi) }
                    }
                    is SerialGattEngine.GattEvent.Error -> {
                        appendLog(sessionId, LogDirection.ERR, "GATT", event.message, statusCode = event.status)
                    }
                }
            }
        }
    }

    private fun handleIncomingTelemetryFrame(
        sessionId: String,
        chShort: String,
        bytes: ByteArray,
        timestampNs: Long,
        direction: LogDirection
    ) {
        // Sliding 1-second window for real Hz and B/s calculation
        val win = ntfWindow.getOrPut(sessionId) { ArrayDeque() }
        win.addLast(timestampNs to bytes.size)
        val cutoff = timestampNs - 1_000_000_000L
        while (win.isNotEmpty() && win.first().first < cutoff) {
            win.removeFirst()
        }
        val hz = win.size.toFloat()
        val bps = win.sumOf { it.second }

        // Benchmark live capture hook
        if (benchmarkCaptureActive) {
            if (benchmarkLastNs > 0L) {
                val deltaMs = (timestampNs - benchmarkLastNs) / 1_000_000f
                if (deltaMs in 0.1f..500f) {
                    synchronized(benchmarkDeltasMs) { benchmarkDeltasMs.add(deltaMs) }
                }
            }
            benchmarkLastNs = timestampNs
            benchmarkPackets++
            benchmarkBytes += bytes.size
        }

        // Capture frames for AI Reverse analysis
        if (capturedFrames.size >= 24) capturedFrames.removeFirst()
        capturedFrames.addLast(bytes)
        val isZh = LanguageManager.isChineseActive(lctx())
        val heatmap = if (capturedFrames.size <= 24) AiProtocolAnalyzer.buildHeatmap(capturedFrames.toList(), isChinese = isZh) else _uiState.value.aiHeatmap

        // Try binary schema first, then VOFA+ text CSV line
        val activeSchema = _uiState.value.scope.activeSchema
        val binDecoded = BinaryProtocolDecoder.decodeBinaryFrame(bytes, activeSchema, timestampNs)
        val textDecoded = if (binDecoded == null) {
            val txt = bytes.toString(Charsets.UTF_8).trim()
            BinaryProtocolDecoder.parseTextLine(txt, timestampNs)
        } else emptyMap()

        var decodedSummary = ""
        if (binDecoded != null) {
            binDecoded.values["rpm"]?.toFloat()?.let { rpmBuffer.push(it) }
            binDecoded.values["angle"]?.toFloat()?.let { angleBuffer.push(it) }
            binDecoded.values["temp"]?.toFloat()?.let { tempBuffer.push(it) }
            decodedSummary = binDecoded.values.entries.joinToString(" · ") { (k, v) -> "$k=%.1f".format(v) }
        } else if (textDecoded.isNotEmpty()) {
            val vals = textDecoded.values.toList()
            rpmBuffer.push(vals[0].toFloat())
            if (vals.size >= 2) angleBuffer.push(vals[1].toFloat())
            if (vals.size >= 3) tempBuffer.push(vals[2].toFloat())
            decodedSummary = textDecoded.entries.take(4).joinToString(", ") { (k, v) -> "$k=%.2f".format(v) }
        }

        val rawHex = ChecksumEngine.toHex(bytes)
        val logMsg = if (decodedSummary.isNotBlank()) "$rawHex | $decodedSummary" else ChecksumEngine.formatBytes(bytes, _uiState.value.payloadFormat)
        if (!_uiState.value.isConsolePaused) {
            appendLog(sessionId, direction, chShort, logMsg, rawBytes = bytes)
        } else {
            updateSession(sessionId) { s ->
                s.copy(
                    ntfCount = if (direction == LogDirection.NTF || direction == LogDirection.IND) s.ntfCount + 1 else s.ntfCount,
                    rxCount = if (direction == LogDirection.RX) s.rxCount + 1 else s.rxCount,
                    lastNtfNs = timestampNs
                )
            }
        }
        updateSession(sessionId) { s ->
            s.copy(
                ntfRateHz = hz,
                rxRateBytesPerSec = bps,
                services = s.services.map { svc ->
                    svc.copy(characteristics = svc.characteristics.map { ch ->
                        if (ch.shortCode == chShort) ch.copy(lastValue = bytes, lastUpdateHz = hz) else ch
                    })
                }
            )
        }

        val rpmStats = rpmBuffer.stats()
        _uiState.update { st ->
            st.copy(
                scope = st.scope.copy(
                    rpmCurrent = if (rpmBuffer.size() > 0) rpmStats.current.toInt() else st.scope.rpmCurrent,
                    rpmMin = if (rpmBuffer.size() > 0) rpmStats.min.toInt() else st.scope.rpmMin,
                    rpmMax = if (rpmBuffer.size() > 0) rpmStats.max.toInt() else st.scope.rpmMax,
                    rpmAvg = if (rpmBuffer.size() > 0) rpmStats.avg.toInt() else st.scope.rpmAvg,
                    angleDeg = if (angleBuffer.size() > 0) angleBuffer.latest() else st.scope.angleDeg,
                    tempC = if (tempBuffer.size() > 0) tempBuffer.latest() else st.scope.tempC,
                    latestRawHex = rawHex,
                    sampleRateHz = hz,
                    tickVersion = st.scope.tickVersion + 1
                ),
                aiHeatmap = heatmap
            )
        }
    }

    private fun startSignalAndRssiEngine() {
        viewModelScope.launch {
            var tick = 0L
            while (isActive) {
                delay(33L) // ~30Hz demo simulation feed driving smooth 60fps Canvas draws
                val state = _uiState.value
                // Strictly only simulate demo waveforms/RSSI while explicitly in Sandbox Demo mode
                if (!state.isDemoMode) continue
                tick++
                if (!state.scope.isPaused) {
                    simPhase += 0.14
                    seqCounter = (seqCounter + 1) and 0xFFFF
                    val spike = if (faultFramesRemaining > 0) {
                        faultFramesRemaining--
                        (sin(faultFramesRemaining * 0.7) * 520.0 + 480.0)
                    } else 0.0

                    val rpm = (1500.0 + sin(simPhase) * 410.0 + sin(simPhase * 3.1) * 55.0 + spike).toInt()
                    val angle = ((angleBuffer.latest() + 8.5f) % 360f)
                    val temp = (37.2 + sin(simPhase * 0.25) * 1.3 + if (faultFramesRemaining > 0) 5.1 else 0.0).toFloat()
                    val flags = if (faultFramesRemaining > 0) 0x05 else 0x01

                    rpmBuffer.push(rpm.toFloat())
                    angleBuffer.push(angle)
                    tempBuffer.push(temp)

                    val frame = BinaryProtocolDecoder.encodeFocFrame(seqCounter, rpm, temp, angle, flags)
                    if (capturedFrames.size >= 24) capturedFrames.removeFirst()
                    capturedFrames.addLast(frame)

                    val espSession = state.sessions.firstOrNull { it.sessionId == "demo-esp32" }
                    val notifyEnabled = espSession?.services
                        ?.flatMap { it.characteristics }
                        ?.firstOrNull { it.shortCode == "0xFF11" }
                        ?.isNotifyEnabled == true
                    if (notifyEnabled && tick % 6L == 0L) {
                        val nowNs = System.nanoTime()
                        updateSession("demo-esp32") { s ->
                            s.copy(
                                ntfCount = s.ntfCount + 6,
                                ntfRateHz = 30.0f,
                                rxRateBytesPerSec = 450,
                                lastNtfNs = nowNs,
                                services = s.services.map { svc ->
                                    svc.copy(characteristics = svc.characteristics.map { ch ->
                                        if (ch.shortCode == "0xFF11") ch.copy(lastValue = frame, lastUpdateHz = 30f) else ch
                                    })
                                }
                            )
                        }
                        if (tick % 24L == 0L && !state.isConsolePaused) {
                            val summary = "rpm=$rpm · ang=%.0f° · %.1f°C".format(angle, temp)
                            appendLog(
                                "demo-esp32",
                                LogDirection.NTF,
                                "0xFF11",
                                "${ChecksumEngine.toHex(frame.copyOf(8))}… | $summary",
                                rawBytes = frame,
                                countTowardsStats = false
                            )
                        }
                    }

                    if (tick % 3L == 0L) {
                        val s = rpmBuffer.stats()
                        _uiState.update { st ->
                            st.copy(
                                scope = st.scope.copy(
                                    rpmCurrent = rpm,
                                    rpmMin = s.min.toInt(),
                                    rpmMax = s.max.toInt(),
                                    rpmAvg = s.avg.toInt(),
                                    angleDeg = angle,
                                    tempC = temp,
                                    flagsByte = flags,
                                    sampleRateHz = 30f,
                                    latestRawHex = ChecksumEngine.toHex(frame),
                                    tickVersion = tick
                                )
                            )
                        }
                    } else {
                        _uiState.update { it.copy(scope = it.scope.copy(tickVersion = tick)) }
                    }
                }

                if (state.isScanning && tick % 8L == 0L) {
                    _uiState.update { st ->
                        st.copy(
                            devices = st.devices.map { d ->
                                if (!d.isDemo || d.transport == DeviceTransport.CLASSIC) d
                                else {
                                    val rawJitter = (Random.nextFloat() - 0.5f) * 9.0f
                                    val rawNext = (d.rawRssi + rawJitter).coerceIn(-92f, -34f)
                                    val prevSmooth = d.smoothedRssi
                                    val nextSmooth = (prevSmooth * 0.72f + rawNext * 0.28f).coerceIn(-92f, -34f)
                                    d.copy(
                                        smoothedRssi = nextSmooth,
                                        estimatedDistanceMeters = KalmanRssiFilter.estimateDistanceMeters(nextSmooth),
                                        rssiHistory = (d.rssiHistory + nextSmooth).takeLast(48),
                                        rawRssiHistory = (d.rawRssiHistory + rawNext).takeLast(48),
                                        lastSeenNs = System.nanoTime()
                                    )
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    private fun startServerPushLoop() {
        serverPushJob?.cancel()
        serverPushJob = viewModelScope.launch {
            var pSeq = 1
            var phase = 0.0
            while (isActive && _uiState.value.serverAdvertising) {
                val hz = _uiState.value.serverFrequencyHz.coerceIn(10, 200)
                val intervalMs = (1000L / hz).coerceAtLeast(5L)
                phase += 0.14
                val rpm = (1500.0 + sin(phase) * 400.0).toInt()
                val temp = (37.0 + sin(phase * 0.25) * 1.2).toFloat()
                val angle = ((pSeq * 8.5f) % 360f)
                val frame = BinaryProtocolDecoder.encodeFocFrame(pSeq++ and 0xFFFF, rpm, temp, angle, 0x01)
                app.gattServerSimulator.pushFrame(frame)
                delay(intervalMs)
            }
        }
    }

    // ==================== NAVIGATION & I18N ====================
    fun selectTab(tab: MainTab) {
        val syncedStep = when (tab) {
            MainTab.SCAN -> 0
            MainTab.DEBUG -> 1
            MainTab.SCOPE -> 2
            MainTab.LAB -> 3
        }
        _uiState.update { it.copy(currentTab = tab, demoGuideStep = if (it.isDemoMode) syncedStep else it.demoGuideStep) }
    }

    fun setLanguageDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showLanguageDialog = visible) }
    }

    fun setSettingsDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showSettingsDialog = visible) }
    }

    fun enterDemoGuide(showToastMsg: Boolean = true) {
        app.scannerController.stopScanning()
        _uiState.update { it.copy(showSettingsDialog = false, demoGuideStep = 0, currentTab = MainTab.SCAN) }
        enterDemoSandboxState(showToastMsg = showToastMsg)
    }

    fun advanceDemoGuideStep() {
        val next = (_uiState.value.demoGuideStep + 1).coerceAtMost(3)
        val nextTab = when (next) {
            0 -> MainTab.SCAN
            1 -> MainTab.DEBUG
            2 -> MainTab.SCOPE
            else -> MainTab.LAB
        }
        _uiState.update { it.copy(demoGuideStep = next, currentTab = nextTab) }
    }

    fun exitDemoToLiveMode(onRequestRealBleScan: () -> Unit) {
        clearAllDemoState()
        _uiState.update {
            it.copy(
                showSettingsDialog = false,
                isDemoMode = false,
                demoGuideStep = 0,
                currentTab = MainTab.SCAN
            )
        }
        onRequestRealBleScan()
    }

    fun setAppLanguage(language: AppLanguage) {
        app.store.saveLanguageTag(language.tag)
        LanguageManager.applySystemLocale(app, language)
        _uiState.update { it.copy(appLanguage = language, showLanguageDialog = false) }
    }

    fun onBlePermissionDenied() {
        clearAllDemoState()
        _uiState.update { it.copy(isDemoMode = false, isScanning = false) }
        showToast(tr(R.string.toast_ble_perm_denied))
    }

    fun startRealBleScan() {
        clearAllDemoState()
        _uiState.update { it.copy(isDemoMode = false) }
        val ok = app.scannerController.startScanning()
        if (ok) {
            _uiState.update { it.copy(isScanning = true) }
            showToast(tr(R.string.toast_live_scan_started))
        } else {
            // Stay in clean Live mode rather than polluting with demo devices
            _uiState.update { it.copy(isScanning = false) }
            showToast(tr(R.string.toast_bt_unavailable))
        }
    }

    fun switchToDemoMode() {
        app.scannerController.stopScanning()
        enterDemoSandboxState(showToastMsg = true)
    }

    fun toggleScanning() {
        val next = !_uiState.value.isScanning
        if (!next) {
            app.scannerController.stopScanning()
            _uiState.update { it.copy(isScanning = false) }
        } else if (!_uiState.value.isDemoMode) {
            val ok = app.scannerController.startScanning()
            _uiState.update { it.copy(isScanning = ok) }
            if (!ok) showToast(tr(R.string.toast_bt_unavailable))
        } else {
            _uiState.update { it.copy(isScanning = true) }
        }
    }

    fun addQuickCommand(label: String, payloadHex: String, trailer: TrailerMode) {
        val cleanLabel = label.trim().ifEmpty { "CMD" }
        val cleanHex = payloadHex.trim().uppercase().ifEmpty { "AA 55" }
        val newCmd = QuickCommand(
            id = "cmd-${System.currentTimeMillis()}",
            label = cleanLabel,
            payloadHex = cleanHex,
            trailer = trailer,
            accentColorHex = 0xFF2997FF
        )
        _uiState.update { st ->
            val updated = st.quickCommands + newCmd
            app.store.saveQuickCommands(updated)
            st.copy(quickCommands = updated)
        }
        showToast(tr(R.string.toast_cmd_added, cleanLabel))
    }

    override fun onCleared() {
        loopJob?.cancel()
        toastJob?.cancel()
        serverPushJob?.cancel()
        app.scannerController.stopScanning()
        app.gattEngine.disconnectAll()
        app.gattServerSimulator.stop()
        sppClient.disconnect()
        super.onCleared()
    }

    // ==================== SCAN TAB ====================
    fun setScanSearch(query: String) { _uiState.update { it.copy(scanSearchQuery = query) } }
    fun setScanFilterMode(mode: ScanFilterMode) { _uiState.update { it.copy(scanFilterMode = mode) } }
    fun setRssiThreshold(dbm: Int) { _uiState.update { it.copy(rssiThresholdDbm = dbm) } }
    fun toggleOnlyConnectable() { _uiState.update { it.copy(onlyConnectable = !it.onlyConnectable) } }
    fun toggleOnlyFavorites() { _uiState.update { it.copy(onlyFavorites = !it.onlyFavorites) } }
    fun setScanSortMode(mode: ScanSortMode) { _uiState.update { it.copy(scanSortMode = mode) } }
    fun setRadarViewMode(mode: RadarViewMode) { _uiState.update { it.copy(radarViewMode = mode) } }
    fun toggleRssiChartExpanded() { _uiState.update { it.copy(isRssiChartExpanded = !it.isRssiChartExpanded) } }
    fun inspectRawAd(device: ScannedDevice?) { _uiState.update { it.copy(inspectedDevice = device) } }

    fun togglePinRssi(address: String) {
        val current = _uiState.value.pinnedRssiAddresses
        if (address in current) {
            _uiState.update { it.copy(pinnedRssiAddresses = current - address) }
        } else {
            if (current.size >= 4) {
                showToast(tr(R.string.toast_pin_limit))
                return
            }
            _uiState.update { it.copy(pinnedRssiAddresses = current + address) }
            val name = _uiState.value.devices.firstOrNull { it.address == address }?.name ?: address
            showToast(tr(R.string.toast_pin_added, current.size + 1, name))
        }
    }

    fun toggleFavorite(address: String) {
        _uiState.update { state ->
            val updated = state.devices.map {
                if (it.address == address) it.copy(isFavorite = !it.isFavorite) else it
            }
            val favs = updated.filter { it.isFavorite }.map { it.address }.toSet()
            savedFavorites.clear()
            savedFavorites.addAll(favs)
            app.store.saveFavorites(favs)
            state.copy(devices = updated)
        }
    }

    fun connectToDevice(device: ScannedDevice) {
        val existing = _uiState.value.sessions.firstOrNull { it.deviceAddress == device.address }
        if (existing != null) {
            _uiState.update {
                it.copy(activeSessionId = existing.sessionId, currentTab = MainTab.DEBUG)
            }
            showToast(tr(R.string.toast_session_switched, device.name))
            return
        }
        val sessionId = "sess-${device.address}"
        val newSession = ConnectedSession(
            sessionId = sessionId,
            deviceAddress = device.address,
            deviceName = device.name,
            transport = device.transport,
            isDemo = device.isDemo,
            isConnected = device.isDemo,
            rssiDbm = device.rawRssi,
            boundTxChar = when {
                device.transport == DeviceTransport.CLASSIC -> "SPP_TX"
                device.isDemo -> "0xFF12"
                else -> "—"
            },
            boundRxChar = when {
                device.transport == DeviceTransport.CLASSIC -> "SPP_RX"
                device.isDemo -> "0xFF11"
                else -> "—"
            }
        )
        _uiState.update {
            it.copy(
                sessions = it.sessions + newSession,
                activeSessionId = sessionId,
                currentTab = MainTab.DEBUG
            )
        }
        appendLog(sessionId, LogDirection.SYS, "CONN", tr(R.string.log_conn_establishing, device.name, device.address))
        showToast(tr(R.string.toast_connecting_device, device.name))

        if (!device.isDemo) {
            val btDev = app.scannerController.getRemoteDevice(device.address)
            if (btDev == null) {
                appendLog(sessionId, LogDirection.ERR, "CONN", "Invalid BluetoothDevice address: ${device.address}")
                return
            }
            if (device.transport == DeviceTransport.BLE) {
                app.gattEngine.connect(btDev)
            } else {
                viewModelScope.launch {
                    sppClient.connect(btDev)
                        .onSuccess {
                            updateSession(sessionId) { it.copy(isConnected = true) }
                            appendLog(sessionId, LogDirection.SYS, "SPP", tr(R.string.log_spp_connected))
                        }
                        .onFailure { err ->
                            val msg = err.message ?: "error"
                            appendLog(sessionId, LogDirection.ERR, "SPP", msg)
                            showToast(tr(R.string.toast_spp_failed, msg))
                        }
                }
            }
        }
    }

    fun disconnectSession(sessionId: String) {
        val target = _uiState.value.sessions.firstOrNull { it.sessionId == sessionId } ?: return
        if (!target.isDemo) {
            if (target.transport == DeviceTransport.BLE) {
                app.gattEngine.disconnect(target.deviceAddress)
            } else {
                sppClient.disconnect()
            }
        }
        ntfWindow.remove(sessionId)
        pendingTxStartNs.remove(sessionId)
        _uiState.update { state ->
            val remaining = state.sessions.filterNot { it.sessionId == sessionId }
            val nextActive = if (state.activeSessionId == sessionId) {
                remaining.firstOrNull()?.sessionId.orEmpty()
            } else {
                state.activeSessionId
            }
            state.copy(sessions = remaining, activeSessionId = nextActive)
        }
        showToast(tr(R.string.toast_disconnected_device, target.deviceName))
    }

    // ==================== DEBUG TAB (OPTIMAL 2-MODE WORKBENCH) ====================
    fun selectDebugSession(sessionId: String) {
        _uiState.update { it.copy(activeSessionId = sessionId) }
    }

    fun setDebugViewMode(mode: DebugViewMode) {
        _uiState.update { it.copy(debugViewMode = mode) }
    }

    fun setPayloadFormat(format: PayloadFormat) {
        _uiState.update { it.copy(payloadFormat = format) }
    }

    fun toggleWriteMode() {
        val next = if (_uiState.value.writeMode == WriteMode.WITH_RESPONSE) {
            WriteMode.WITHOUT_RESPONSE
        } else WriteMode.WITH_RESPONSE
        _uiState.update { it.copy(writeMode = next) }
        val sid = _uiState.value.activeSessionId
        if (sid.isNotEmpty()) {
            appendLog(sid, LogDirection.SYS, "MODE", "Write Type -> ${next.description}")
        }
    }

    fun cycleTrailerMode() {
        val all = TrailerMode.entries
        val next = all[(all.indexOf(_uiState.value.trailerMode) + 1) % all.size]
        _uiState.update { it.copy(trailerMode = next) }
    }

    fun setQuickCommandInput(value: String) {
        _uiState.update { it.copy(quickCommandInput = value) }
    }

    fun setConsoleFilter(filter: ConsoleFilter) {
        _uiState.update { it.copy(consoleFilter = filter) }
    }

    fun toggleConsolePause() {
        _uiState.update { it.copy(isConsolePaused = !it.isConsolePaused) }
    }

    fun clearActiveConsole() {
        val sid = _uiState.value.activeSessionId
        if (sid.isEmpty()) return
        updateSession(sid) { it.copy(consoleLog = emptyList(), txCount = 0, rxCount = 0, ntfCount = 0) }
    }

    fun bindConsoleChannel(txShort: String, rxShort: String) {
        val sid = _uiState.value.activeSessionId
        if (sid.isEmpty()) return
        updateSession(sid) { s ->
            val services = s.services.map { svc ->
                svc.copy(
                    characteristics = svc.characteristics.map { ch ->
                        ch.copy(
                            isBoundTx = ch.shortCode == txShort,
                            isBoundRx = ch.shortCode == rxShort
                        )
                    }
                )
            }
            s.copy(boundTxChar = txShort, boundRxChar = rxShort, services = services)
        }
        appendLog(sid, LogDirection.SYS, "BIND", tr(R.string.log_channel_bound, txShort, rxShort))
        _uiState.update { it.copy(debugViewMode = DebugViewMode.TERMINAL) }
        showToast(tr(R.string.toast_channel_bound, txShort, rxShort))
    }

    fun sendCommand(
        label: String,
        payloadHex: String,
        trailerOverride: TrailerMode? = null,
        simulateTimeout: Boolean = false,
        targetCharOverride: String? = null
    ) {
        val state = _uiState.value
        val session = state.activeSession ?: run {
            showToast(tr(R.string.toast_no_active_session))
            return
        }
        val trailer = trailerOverride ?: state.trailerMode
        val raw = ChecksumEngine.parseHex(payloadHex)
        val full = ChecksumEngine.appendTrailer(raw, trailer)
        val txChar = targetCharOverride ?: session.boundTxChar
        val rxChar = session.boundRxChar
        val tag = if (trailer == TrailerMode.NONE) "" else " [${trailer.label}]"
        val txMsg = "$label [${state.writeMode.shortLabel}] -> ${ChecksumEngine.toHex(full)}$tag"

        _uiState.update { it.copy(isTxSending = true) }
        updateSession(session.sessionId) {
            it.copy(
                lastStatusText = tr(R.string.log_status_writing, txChar, label),
                lastStatusRttMs = null,
                lastStatusError = false
            )
        }
        appendLog(session.sessionId, LogDirection.TX, txChar, txMsg, rawBytes = full, highlight = true)

        if (!session.isDemo) {
            viewModelScope.launch {
                if (session.transport == DeviceTransport.CLASSIC) {
                    sppClient.write(full)
                        .onFailure { err ->
                            appendLog(session.sessionId, LogDirection.ERR, "SPP_TX", err.message ?: "SPP write failed")
                        }
                } else {
                    val ch = session.services.flatMap { it.characteristics }.firstOrNull { it.shortCode == txChar }
                    if (ch == null) {
                        val errMsg = tr(R.string.toast_no_tx_char)
                        appendLog(session.sessionId, LogDirection.ERR, txChar, errMsg)
                        showToast(errMsg)
                    } else {
                        pendingTxStartNs[session.sessionId] = System.nanoTime()
                        app.gattEngine.writeCharacteristic(
                            session.deviceAddress,
                            ch.serviceUuid,
                            ch.uuid,
                            full,
                            state.writeMode == WriteMode.WITH_RESPONSE
                        )
                    }
                }
                _uiState.update { it.copy(isTxSending = false) }
            }
            return
        }

        // Demo Sandbox immediate closed-loop ACK or timeout simulation
        viewModelScope.launch {
            delay(if (simulateTimeout) 320L else 95L)
            if (simulateTimeout) {
                appendLog(
                    session.sessionId, LogDirection.ERR, txChar,
                    tr(R.string.log_status_timeout, label),
                    statusCode = 8, highlight = true
                )
                updateSession(session.sessionId) {
                    it.copy(
                        lastStatusText = tr(R.string.log_status_timeout_short, txChar),
                        lastStatusRttMs = null,
                        lastStatusError = true
                    )
                }
            } else {
                val rtt = (6.8f + Random.nextFloat() * 4.2f)
                val rxHex = when {
                    label.contains("TEMP") -> "AA 55 03 9C 0E (37.40°C)"
                    label.contains("RPM") -> "AA 55 02 00 OK (Target=1500)"
                    else -> "AA 55 00 OK (GATT_SUCCESS)"
                }
                appendLog(
                    session.sessionId, LogDirection.RX, rxChar,
                    "$rxHex · RTT %.1fms".format(rtt),
                    rawBytes = ChecksumEngine.parseHex("AA 55 00"),
                    rttMs = rtt,
                    highlight = true
                )
                updateSession(session.sessionId) {
                    it.copy(
                        lastStatusText = "✓ $label · $rxChar ← $rxHex",
                        lastStatusRttMs = rtt,
                        lastStatusError = false
                    )
                }
            }
            _uiState.update { it.copy(isTxSending = false) }
        }
    }

    fun readCharacteristic(serviceUuid: String, charShort: String, charUuid: String) {
        val session = _uiState.value.activeSession ?: return
        appendLog(session.sessionId, LogDirection.TX, charShort, "[READ] Request characteristic value")
        if (!session.isDemo) {
            pendingTxStartNs[session.sessionId] = System.nanoTime()
            viewModelScope.launch {
                app.gattEngine.readCharacteristic(session.deviceAddress, serviceUuid, charUuid)
            }
            return
        }
        viewModelScope.launch {
            delay(80L)
            val ch = session.services.flatMap { it.characteristics }.firstOrNull { it.shortCode == charShort }
            val value = ch?.lastValue ?: BinaryProtocolDecoder.encodeFocFrame(
                seqCounter, _uiState.value.scope.rpmCurrent, _uiState.value.scope.tempC, _uiState.value.scope.angleDeg, _uiState.value.scope.flagsByte
            )
            val formatted = ChecksumEngine.formatBytes(value, _uiState.value.payloadFormat)
            appendLog(session.sessionId, LogDirection.RD, charShort, "[READ OK] <- $formatted", rawBytes = value, rttMs = 6.2f, highlight = true)
        }
    }

    fun toggleNotify(serviceUuid: String, charShort: String, charUuid: String) {
        val session = _uiState.value.activeSession ?: return
        var nowEnabled = false
        updateSession(session.sessionId) { s ->
            s.copy(
                services = s.services.map { svc ->
                    svc.copy(characteristics = svc.characteristics.map { ch ->
                        if (ch.shortCode == charShort) {
                            nowEnabled = !ch.isNotifyEnabled
                            ch.copy(isNotifyEnabled = nowEnabled, cccdValue = if (nowEnabled) "0x0001" else "0x0000")
                        } else ch
                    })
                }
            )
        }
        if (!session.isDemo) {
            viewModelScope.launch {
                app.gattEngine.setNotify(session.deviceAddress, serviceUuid, charUuid, nowEnabled)
            }
        }
        appendLog(session.sessionId, LogDirection.SYS, charShort, "CCCD Notify -> ${if (nowEnabled) "ENABLED (0x0001)" else "DISABLED (0x0000)"}")
    }

    fun toggleLoopSend() {
        val enable = !_uiState.value.isLoopSending
        _uiState.update { it.copy(isLoopSending = enable) }
        loopJob?.cancel()
        if (enable) {
            loopJob = viewModelScope.launch {
                while (isActive) {
                    sendCommand("POLL_TEMP", "AA 55 03 00", TrailerMode.CRC16_MODBUS)
                    delay(1000L)
                }
            }
            showToast(tr(R.string.toast_loop_started))
        } else {
            showToast(tr(R.string.toast_loop_stopped))
        }
    }

    fun refreshGattCache() {
        val session = _uiState.value.activeSession ?: return
        if (!session.isDemo) app.gattEngine.refreshCache(session.deviceAddress)
        appendLog(session.sessionId, LogDirection.SYS, "CACHE", "BluetoothGatt.refresh() executed -> cache cleared")
        showToast(tr(R.string.toast_cache_refreshed))
    }

    fun showErrorDiagnostic(statusCode: Int = 133) {
        val diag = BluetoothDictionaries.diagnoseGattStatus(statusCode)
        val summary = if (LanguageManager.isChineseActive(lctx())) diag.summaryZh else diag.summaryEn
        val sid = _uiState.value.activeSessionId
        if (sid.isNotEmpty()) {
            appendLog(sid, LogDirection.ERR, "GATT", "${diag.name} ($statusCode): $summary", statusCode = statusCode, highlight = true)
        }
        _uiState.update { it.copy(activeErrorDiagnostic = diag) }
    }

    fun dismissErrorDiagnostic() {
        _uiState.update { it.copy(activeErrorDiagnostic = null) }
    }

    // ==================== SCOPE TAB ====================
    fun toggleScopePause() { _uiState.update { it.copy(scope = it.scope.copy(isPaused = !it.scope.isPaused)) } }
    fun toggleScopeCursors() { _uiState.update { it.copy(scope = it.scope.copy(showCursors = !it.scope.showCursors)) } }
    fun setCursorA(pct: Float) { _uiState.update { it.copy(scope = it.scope.copy(cursorAPct = pct.coerceIn(0.05f, 0.90f))) } }
    fun setCursorB(pct: Float) { _uiState.update { it.copy(scope = it.scope.copy(cursorBPct = pct.coerceIn(0.10f, 0.95f))) } }
    fun cycleTriggerEdge() {
        val all = TriggerEdge.entries
        val next = all[(all.indexOf(_uiState.value.scope.triggerEdge) + 1) % all.size]
        _uiState.update { it.copy(scope = it.scope.copy(triggerEdge = next)) }
    }
    fun toggleScopeChannel(index: Int) {
        _uiState.update {
            val sc = it.scope
            it.copy(
                scope = when (index) {
                    0 -> sc.copy(ch1Visible = !sc.ch1Visible)
                    1 -> sc.copy(ch2Visible = !sc.ch2Visible)
                    else -> sc.copy(ch3Visible = !sc.ch3Visible)
                }
            )
        }
    }
    fun injectFaultSpike() {
        faultFramesRemaining = 42
        showToast(tr(R.string.toast_fault_injected))
    }
    fun setScopeFullscreen(full: Boolean) { _uiState.update { it.copy(scope = it.scope.copy(isFullscreen = full)) } }
    fun setSchemaDialogVisible(visible: Boolean) { _uiState.update { it.copy(showSchemaDialog = visible) } }
    fun applyProtocolSchema(schema: ProtocolSchema) {
        _uiState.update { it.copy(scope = it.scope.copy(activeSchema = schema), showSchemaDialog = false) }
        app.store.saveSchemas(listOf(schema))
        showToast(tr(R.string.toast_schema_loaded, schema.name))
    }

    // ==================== LAB TAB ====================
    fun selectLabSubTab(sub: LabSubTab) { _uiState.update { it.copy(labSubTab = sub) } }

    fun setBenchmarkMtu(mtu: Int) {
        val session = _uiState.value.activeSession
        if (session != null && !session.isDemo) {
            viewModelScope.launch { app.gattEngine.requestMtu(session.deviceAddress, mtu) }
        }
        if (session != null) updateSession(session.sessionId) { it.copy(mtu = mtu) }
        _uiState.update { it.copy(benchmark = it.benchmark.copy(mtu = mtu)) }
        if (_uiState.value.isDemoMode) recomputeDemoBenchmark(mtu = mtu)
    }

    fun setBenchmarkPhy(phy: BlePhy) {
        val session = _uiState.value.activeSession
        if (session != null && !session.isDemo) {
            viewModelScope.launch { app.gattEngine.setPreferredPhy(session.deviceAddress, phy) }
        }
        if (session != null) updateSession(session.sessionId) { it.copy(txPhy = phy, rxPhy = phy) }
        _uiState.update { it.copy(benchmark = it.benchmark.copy(phy = phy)) }
        if (_uiState.value.isDemoMode) recomputeDemoBenchmark(phy = phy)
    }

    fun setBenchmarkPriority(priority: ConnectionPriorityMode) {
        val session = _uiState.value.activeSession
        if (session != null && !session.isDemo) {
            app.gattEngine.requestConnectionPriority(session.deviceAddress, priority)
        }
        if (session != null) updateSession(session.sessionId) { it.copy(priority = priority) }
        _uiState.update { it.copy(benchmark = it.benchmark.copy(priority = priority)) }
        if (_uiState.value.isDemoMode) recomputeDemoBenchmark(priority = priority)
    }

    private fun recomputeDemoBenchmark(
        mtu: Int = _uiState.value.benchmark.mtu,
        phy: BlePhy = _uiState.value.benchmark.phy,
        priority: ConnectionPriorityMode = _uiState.value.benchmark.priority
    ) {
        val phyFactor = when (phy) {
            BlePhy.PHY_2M -> 1.0f
            BlePhy.PHY_1M -> 0.56f
            BlePhy.CODED_S2 -> 0.28f
            BlePhy.CODED_S8 -> 0.14f
            BlePhy.BR_EDR -> 0.65f
        }
        val mtuFactor = when {
            mtu >= 247 -> 1.0f
            mtu >= 128 -> 0.72f
            else -> 0.24f
        }
        val prioFactor = when (priority) {
            ConnectionPriorityMode.HIGH -> 1.0f
            ConnectionPriorityMode.BALANCED -> 0.72f
            ConnectionPriorityMode.LOW_POWER -> 0.35f
        }
        val rx = 78.4f * phyFactor * mtuFactor * prioFactor
        val tx = rx * 0.8f
        val ci = when (priority) {
            ConnectionPriorityMode.HIGH -> 7.5f
            ConnectionPriorityMode.BALANCED -> 30f
            ConnectionPriorityMode.LOW_POWER -> 100f
        }
        _uiState.update {
            it.copy(
                benchmark = it.benchmark.copy(
                    mtu = mtu,
                    phy = phy,
                    priority = priority,
                    rxThroughputKBs = rx,
                    txThroughputKBs = tx,
                    packetsPerSecond = (324 * phyFactor * prioFactor).toInt().coerceAtLeast(18),
                    estimatedConnIntervalMs = ci
                )
            )
        }
    }

    fun runBenchmarkTest() {
        if (_uiState.value.benchmark.isRunning) return
        val session = _uiState.value.activeSession
        if (!_uiState.value.isDemoMode) {
            if (session == null || !session.isConnected) {
                showToast(tr(R.string.toast_connect_device_first))
                return
            }
            // Real 3-second measurement window against incoming Notify/SPP packets
            viewModelScope.launch {
                benchmarkPackets = 0
                benchmarkBytes = 0L
                benchmarkLastNs = 0L
                synchronized(benchmarkDeltasMs) { benchmarkDeltasMs.clear() }
                benchmarkCaptureActive = true
                _uiState.update { it.copy(benchmark = it.benchmark.copy(isRunning = true, progress = 0f)) }

                val totalMs = 3000L
                val steps = 30
                for (step in 1..steps) {
                    delay(totalMs / steps)
                    _uiState.update { it.copy(benchmark = it.benchmark.copy(progress = step.toFloat() / steps)) }
                }
                benchmarkCaptureActive = false

                val deltas = synchronized(benchmarkDeltasMs) { benchmarkDeltasMs.toList() }
                val avgInterval = if (deltas.isNotEmpty()) deltas.average().toFloat() else 0f
                val bins = FloatArray(12)
                deltas.forEach { d ->
                    val idx = ((d / 5f).toInt()).coerceIn(0, 11)
                    bins[idx] += 1f
                }
                val rxKBs = (benchmarkBytes / 1024f) / (totalMs / 1000f)
                val pps = (benchmarkPackets / (totalMs / 1000f)).toInt()
                _uiState.update {
                    it.copy(
                        benchmark = it.benchmark.copy(
                            isRunning = false,
                            progress = 1f,
                            rxThroughputKBs = rxKBs,
                            txThroughputKBs = 0f,
                            packetsPerSecond = pps,
                            totalPackets = benchmarkPackets,
                            lostPackets = 0,
                            estimatedConnIntervalMs = avgInterval,
                            jitterHistogramBins = bins.toList()
                        )
                    )
                }
                showToast(tr(R.string.toast_bench_done, rxKBs, 0f))
            }
            return
        }

        // Demo simulation mode
        viewModelScope.launch {
            _uiState.update { it.copy(benchmark = it.benchmark.copy(isRunning = true, progress = 0f)) }
            for (step in 1..20) {
                delay(100L)
                _uiState.update { it.copy(benchmark = it.benchmark.copy(progress = step / 20f)) }
            }
            val b = _uiState.value.benchmark
            _uiState.update {
                it.copy(
                    benchmark = it.benchmark.copy(
                        isRunning = false,
                        progress = 1f,
                        jitterHistogramBins = listOf(
                            Random.nextInt(1, 5).toFloat(),
                            Random.nextInt(4, 10).toFloat(),
                            Random.nextInt(12, 24).toFloat(),
                            Random.nextInt(85, 98).toFloat(),
                            Random.nextInt(18, 30).toFloat(),
                            Random.nextInt(3, 9).toFloat(),
                            Random.nextInt(2, 6).toFloat(),
                            Random.nextInt(8, 18).toFloat(),
                            Random.nextInt(3, 8).toFloat(),
                            Random.nextInt(1, 4).toFloat(),
                            Random.nextInt(1, 3).toFloat(),
                            Random.nextInt(1, 4).toFloat()
                        )
                    )
                )
            }
            showToast(tr(R.string.toast_bench_done, b.rxThroughputKBs, b.lossPercent))
        }
    }

    fun runMacroRegression() {
        if (_uiState.value.isMacroRunning) return
        if (!_uiState.value.isDemoMode) {
            val session = _uiState.value.activeSession
            if (session == null || !session.isConnected) {
                showToast(tr(R.string.toast_connect_device_first))
                return
            }
            viewModelScope.launch {
                val baseSteps = listOf(
                    MacroStep(1, MacroStepType.CONNECT, "Verify Connection", session.deviceAddress),
                    MacroStep(2, MacroStepType.NEGOTIATE_LINK, "Request MTU 247", "BluetoothGatt.requestMtu(247)"),
                    MacroStep(3, MacroStepType.NEGOTIATE_LINK, "Set PHY LE 2M", "setPreferredPhy(PHY_LE_2M)"),
                    MacroStep(4, MacroStepType.ASSERT, "Check GATT Services", "Verify discovered services"),
                    MacroStep(5, MacroStepType.ENABLE_NOTIFY, "Enable Notify", "Bind RX: ${session.boundRxChar}"),
                    MacroStep(6, MacroStepType.WRITE, "Write Test Frame", "Bind TX: ${session.boundTxChar}")
                )
                _uiState.update {
                    it.copy(
                        isMacroRunning = true,
                        macroProject = MacroProject(name = "live_gatt_check", targetFilter = session.deviceAddress, steps = baseSteps)
                    )
                }
                var passCount = 0
                suspend fun executeStep(idx: Int, block: suspend () -> Pair<Boolean, String>) {
                    val t0 = System.currentTimeMillis()
                    _uiState.update { st ->
                        st.copy(
                            macroProject = st.macroProject.copy(
                                steps = st.macroProject.steps.mapIndexed { i, step ->
                                    if (i == idx) step.copy(status = MacroStepStatus.RUNNING) else step
                                }
                            )
                        )
                    }
                    val (ok, ev) = runCatching { block() }.getOrElse { false to (it.message ?: "error") }
                    if (ok) passCount++
                    val elapsed = System.currentTimeMillis() - t0
                    _uiState.update { st ->
                        st.copy(
                            macroProject = st.macroProject.copy(
                                steps = st.macroProject.steps.mapIndexed { i, step ->
                                    if (i == idx) step.copy(
                                        status = if (ok) MacroStepStatus.PASS else MacroStepStatus.FAIL,
                                        elapsedMs = elapsed,
                                        evidence = ev
                                    ) else step
                                }
                            )
                        )
                    }
                }

                executeStep(0) { session.isConnected to "STATE_CONNECTED (${session.deviceName})" }
                executeStep(1) {
                    val code = if (session.transport == DeviceTransport.BLE) app.gattEngine.requestMtu(session.deviceAddress, 247) else -1
                    (code == 0) to "status=$code"
                }
                executeStep(2) {
                    val code = if (session.transport == DeviceTransport.BLE) app.gattEngine.setPreferredPhy(session.deviceAddress, BlePhy.PHY_2M) else -1
                    (code == 0) to "status=$code"
                }
                executeStep(3) {
                    val count = session.services.size
                    (count > 0 || session.transport == DeviceTransport.CLASSIC) to "$count services"
                }
                executeStep(4) {
                    val rxCh = session.services.flatMap { it.characteristics }.firstOrNull { it.shortCode == session.boundRxChar }
                    if (rxCh == null) false to "No RX characteristic"
                    else {
                        val code = app.gattEngine.setNotify(session.deviceAddress, rxCh.serviceUuid, rxCh.uuid, true)
                        (code == 0) to "status=$code (${rxCh.shortCode})"
                    }
                }
                executeStep(5) {
                    val txCh = session.services.flatMap { it.characteristics }.firstOrNull { it.shortCode == session.boundTxChar }
                    val payload = ChecksumEngine.parseHex("AA 55 00")
                    if (txCh == null) false to "No writable TX characteristic"
                    else {
                        val code = app.gattEngine.writeCharacteristic(session.deviceAddress, txCh.serviceUuid, txCh.uuid, payload, true)
                        (code == 0) to "status=$code (${txCh.shortCode})"
                    }
                }

                _uiState.update { it.copy(isMacroRunning = false) }
                showToast(tr(R.string.toast_macro_done, passCount, baseSteps.size))
            }
            return
        }

        // Demo preview macro
        viewModelScope.launch {
            _uiState.update { st ->
                st.copy(
                    isMacroRunning = true,
                    macroProject = st.macroProject.copy(
                        steps = st.macroProject.steps.map { it.copy(status = MacroStepStatus.IDLE) }
                    )
                )
            }
            val count = _uiState.value.macroProject.steps.size
            for (idx in 0 until count) {
                _uiState.update { st ->
                    st.copy(
                        macroProject = st.macroProject.copy(
                            steps = st.macroProject.steps.mapIndexed { i, step ->
                                if (i == idx) step.copy(status = MacroStepStatus.RUNNING) else step
                            }
                        )
                    )
                }
                delay(240L)
                _uiState.update { st ->
                    st.copy(
                        macroProject = st.macroProject.copy(
                            steps = st.macroProject.steps.mapIndexed { i, step ->
                                if (i == idx) step.copy(status = MacroStepStatus.PASS) else step
                            }
                        )
                    )
                }
            }
            _uiState.update { it.copy(isMacroRunning = false) }
            showToast(tr(R.string.toast_macro_done, count, count))
        }
    }

    fun toggleVirtualServer() {
        val next = !_uiState.value.serverAdvertising
        if (next) {
            val started = app.gattServerSimulator.start(_uiState.value.serverTemplate)
            if (started) {
                _uiState.update { it.copy(serverAdvertising = true) }
                startServerPushLoop()
                showToast(tr(R.string.toast_server_started, _uiState.value.serverTemplate.title))
            } else {
                _uiState.update { it.copy(serverAdvertising = false) }
            }
        } else {
            serverPushJob?.cancel()
            serverPushJob = null
            app.gattServerSimulator.stop()
            _uiState.update { it.copy(serverAdvertising = false) }
            showToast(tr(R.string.toast_server_stopped))
        }
    }

    fun selectServerTemplate(template: VirtualPeripheralTemplate) {
        _uiState.update { it.copy(serverTemplate = template) }
        if (_uiState.value.serverAdvertising) {
            val ok = app.gattServerSimulator.start(template)
            if (ok) startServerPushLoop()
        }
    }

    fun setServerFrequency(hz: Int) {
        _uiState.update { it.copy(serverFrequencyHz = hz.coerceIn(10, 200)) }
    }

    fun runAiReverseAnalysis() {
        val frames = capturedFrames.toList()
        if (frames.isEmpty()) {
            showToast(tr(R.string.toast_ai_no_frames))
            return
        }
        val isZh = LanguageManager.isChineseActive(lctx())
        val heatmap = AiProtocolAnalyzer.buildHeatmap(frames, isChinese = isZh)
        val result = AiProtocolAnalyzer.analyze(frames, isChinese = isZh)
        _uiState.update { it.copy(aiHeatmap = heatmap, aiInference = result) }
        showToast(tr(R.string.toast_ai_done, result.detectedHeader, result.detectedChecksum))
    }

    fun importAiSchemaToScope() {
        val schema = _uiState.value.aiInference?.suggestedSchema ?: return
        applyProtocolSchema(schema)
        selectTab(MainTab.SCOPE)
    }

    // ==================== HELPERS ====================
    fun showToast(message: String) {
        _uiState.update { it.copy(toastMessage = message) }
        toastJob?.cancel()
        toastJob = viewModelScope.launch {
            delay(2500L)
            _uiState.update { it.copy(toastMessage = null) }
        }
    }

    private fun updateSession(sessionId: String, transform: (ConnectedSession) -> ConnectedSession) {
        _uiState.update { state ->
            state.copy(sessions = state.sessions.map { if (it.sessionId == sessionId) transform(it) else it })
        }
    }

    private fun updateCharacteristicValue(sessionId: String, charShort: String, value: ByteArray) {
        updateSession(sessionId) { s ->
            s.copy(
                services = s.services.map { svc ->
                    svc.copy(characteristics = svc.characteristics.map { ch ->
                        if (ch.shortCode == charShort) ch.copy(lastValue = value) else ch
                    })
                }
            )
        }
    }

    private fun appendLog(
        sessionId: String,
        direction: LogDirection,
        channel: String,
        message: String,
        rawBytes: ByteArray = ByteArray(0),
        statusCode: Int = 0,
        rttMs: Float? = null,
        highlight: Boolean = false,
        countTowardsStats: Boolean = true
    ) {
        val nowNs = System.nanoTime()
        val entry = ConsoleEntry(
            id = logIdGen.getAndIncrement(),
            timestampNs = nowNs,
            timestampLabel = timeFormat.format(Date()),
            direction = direction,
            channel = channel,
            message = message,
            rawBytes = rawBytes,
            statusCode = statusCode,
            rttMs = rttMs,
            isHighlighted = highlight
        )
        updateSession(sessionId) { s ->
            s.copy(
                consoleLog = (s.consoleLog + entry).takeLast(140),
                txCount = if (countTowardsStats && direction == LogDirection.TX) s.txCount + 1 else s.txCount,
                rxCount = if (countTowardsStats && (direction == LogDirection.RX || direction == LogDirection.RD)) s.rxCount + 1 else s.rxCount,
                ntfCount = if (countTowardsStats && (direction == LogDirection.NTF || direction == LogDirection.IND)) s.ntfCount + 1 else s.ntfCount,
                lastTxNs = if (direction == LogDirection.TX) nowNs else s.lastTxNs,
                lastRxNs = if (direction == LogDirection.RX || direction == LogDirection.RD) nowNs else s.lastRxNs,
                lastNtfNs = if (direction == LogDirection.NTF || direction == LogDirection.IND) nowNs else s.lastNtfNs
            )
        }
    }
}
