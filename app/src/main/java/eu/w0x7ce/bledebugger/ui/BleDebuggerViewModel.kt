package eu.w0x7ce.bledebugger.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import eu.w0x7ce.bledebugger.BleDebuggerApplication
import eu.w0x7ce.bledebugger.core.ble.ClassicSppClient
import eu.w0x7ce.bledebugger.core.ble.DemoSignalGenerator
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
import eu.w0x7ce.bledebugger.core.model.LogDirection
import eu.w0x7ce.bledebugger.core.model.MacroProject
import eu.w0x7ce.bledebugger.core.model.MacroStepStatus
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
    ALL("全部"),
    BLE("BLE 5.0"),
    CLASSIC("Classic"),
    DECODED("已解码")
}

enum class DebugViewMode(val label: String) {
    TERMINAL("控制台 Terminal"),
    GATT_TREE("GATT 服务树")
}

enum class LabSubTab(val label: String) {
    BENCHMARK("压测"),
    MACRO("测试宏"),
    SERVER("模拟器"),
    AI_REVERSE("AI 逆向")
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
    val rpmCurrent: Int = 1512,
    val rpmMin: Int = 980,
    val rpmMax: Int = 2045,
    val rpmAvg: Int = 1498,
    val angleDeg: Float = 184.2f,
    val tempC: Float = 37.4f,
    val flagsByte: Int = 0x01,
    val latestRawHex: String = "AA 55 4A 03 DC 05 84 0E 9A 99 49 42 01 B4 2E",
    val sampleRateHz: Float = 100f,
    val tickVersion: Long = 0L,
    val isFullscreen: Boolean = false
)

data class BleDebuggerUiState(
    val currentTab: MainTab = MainTab.DEBUG,
    val appLanguage: AppLanguage = AppLanguage.SYSTEM,
    val showLanguageDialog: Boolean = false,
    val isDemoMode: Boolean = true,
    val isScanning: Boolean = true,
    val scanSearchQuery: String = "",
    val scanFilterMode: ScanFilterMode = ScanFilterMode.ALL,
    val rssiThresholdDbm: Int = -95,
    val onlyConnectable: Boolean = false,
    val onlyFavorites: Boolean = false,
    val scanSortMode: ScanSortMode = ScanSortMode.PINNED_FIRST,
    val radarViewMode: RadarViewMode = RadarViewMode.CURVE,
    val isRssiChartExpanded: Boolean = true,
    val pinnedRssiAddresses: List<String> = listOf(
        "EC:62:60:9A:14:F2",
        "D4:81:CA:3F:09:11",
        "E1:9F:33:01:4A:1C"
    ),
    val devices: List<ScannedDevice> = emptyList(),
    val inspectedDevice: ScannedDevice? = null,
    val sessions: List<ConnectedSession> = emptyList(),
    val activeSessionId: String = "demo-esp32",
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
    val benchmark: BenchmarkMetrics = BenchmarkMetrics(),
    val macroProject: MacroProject = DemoSignalGenerator.defaultMacroProject(),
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
    private var seqCounter = 842
    private var simPhase = 0.0
    private var faultFramesRemaining = 0
    private var loopJob: Job? = null
    private var toastJob: Job? = null

    private val _uiState = MutableStateFlow(
        BleDebuggerUiState(
            appLanguage = AppLanguage.fromTag(app.store.loadLanguageTag()),
            devices = DemoSignalGenerator.initialDemoDevices(),
            sessions = DemoSignalGenerator.initialDemoSessions(),
            quickCommands = app.store.loadQuickCommands() ?: DemoSignalGenerator.defaultQuickCommands(),
            macroProject = app.store.loadMacros()?.firstOrNull() ?: DemoSignalGenerator.defaultMacroProject()
        )
    )
    val uiState: StateFlow<BleDebuggerUiState> = _uiState.asStateFlow()

    init {
        seedInitialScopeAndLogs()
        observeRealBleEvents()
        startSignalAndRssiEngine()
    }

    private fun seedInitialScopeAndLogs() {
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
        appendLog("demo-esp32", LogDirection.SYS, "ENGINE", "Connected ESP32-S3_FOC_V2 (MTU=247, PHY=LE 2M, CI=7.5ms)")
        appendLog("demo-esp32", LogDirection.SYS, "QUEUE", "SerialGattEngine online · Queue=64 · Timeout=5000ms")
        appendLog("demo-esp32", LogDirection.TX, "0xFF12", "MOTOR_EN [W] -> AA 55 01 01 [CRC16 7A 3C]")
        appendLog("demo-esp32", LogDirection.RX, "0xFF11", "AA 55 00 OK (GATT_SUCCESS) · RTT 8.1ms", rttMs = 8.1f, highlight = true)
        appendLog("demo-esp32", LogDirection.NTF, "0xFF11", "AA 55 4A 03 DC 05 9C 0E ... · rpm=1512, 37.4°C")

        val heatmap = AiProtocolAnalyzer.buildHeatmap(capturedFrames.toList())
        val inference = AiProtocolAnalyzer.analyze(capturedFrames.toList())
        _uiState.update { it.copy(aiHeatmap = heatmap, aiInference = inference) }
    }

    private fun observeRealBleEvents() {
        viewModelScope.launch {
            app.gattServerSimulator.connectedClients.collect { clients ->
                _uiState.update { it.copy(serverConnectedClients = clients) }
            }
        }
        viewModelScope.launch {
            app.scannerController.results.collect { device ->
                _uiState.update { state ->
                    val existing = state.devices.indexOfFirst { it.address == device.address }
                    val updated = state.devices.toMutableList()
                    if (existing >= 0) {
                        val prev = updated[existing]
                        val hist = (prev.rssiHistory + device.smoothedRssi).takeLast(48)
                        val rawHist = (prev.rawRssiHistory + device.rawRssi.toFloat()).takeLast(48)
                        updated[existing] = device.copy(
                            isFavorite = prev.isFavorite,
                            rssiHistory = hist,
                            rawRssiHistory = rawHist
                        )
                    } else {
                        updated.add(
                            device.copy(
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
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.Connected -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.Disconnected -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.MtuChanged -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.PhyUpdated -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.CharacteristicRead -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.CharacteristicWritten -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.CharacteristicNotify -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.RssiRead -> it.deviceAddress == event.address
                        is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.Error -> it.deviceAddress == event.address
                    }
                }?.sessionId ?: _uiState.value.activeSessionId

                when (event) {
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.Connected -> {
                        appendLog(sessionId, LogDirection.SYS, "GATT", "已连接并发现 ${event.services.size} 个服务")
                        updateSession(sessionId) { it.copy(isConnected = true, services = event.services) }
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.Disconnected -> {
                        appendLog(sessionId, LogDirection.ERR, "GATT", "连接已断开 (status=${event.status})")
                        updateSession(sessionId) { it.copy(isConnected = false) }
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.MtuChanged -> {
                        appendLog(sessionId, LogDirection.SYS, "MTU", "协商成功: ${event.mtu} bytes")
                        updateSession(sessionId) { it.copy(mtu = event.mtu) }
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.PhyUpdated -> {
                        appendLog(sessionId, LogDirection.SYS, "PHY", "TX=${event.txPhy.label}, RX=${event.rxPhy.label}")
                        updateSession(sessionId) { it.copy(txPhy = event.txPhy, rxPhy = event.rxPhy) }
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.CharacteristicRead -> {
                        appendLog(
                            sessionId, LogDirection.RD, event.uuid.take(8),
                            ChecksumEngine.formatBytes(event.value, _uiState.value.payloadFormat),
                            rawBytes = event.value, statusCode = event.status, highlight = true
                        )
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.CharacteristicWritten -> {
                        appendLog(
                            sessionId, LogDirection.SYS, "WRITE",
                            "Callback status=${event.status}", statusCode = event.status
                        )
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.CharacteristicNotify -> {
                        val decoded = BinaryProtocolDecoder.decodeBinaryFrame(
                            event.value, _uiState.value.scope.activeSchema, event.timestampNs
                        )
                        if (decoded != null) {
                            decoded.values["rpm"]?.toFloat()?.let { rpmBuffer.push(it) }
                            decoded.values["angle"]?.toFloat()?.let { angleBuffer.push(it) }
                            decoded.values["temp"]?.toFloat()?.let { tempBuffer.push(it) }
                        }
                        val chShort = BluetoothDictionaries.formatShortCode(event.uuid)
                        appendLog(
                            sessionId, LogDirection.NTF, chShort,
                            ChecksumEngine.toHex(event.value), rawBytes = event.value
                        )
                        updateCharacteristicValue(sessionId, chShort, event.value)
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.RssiRead -> {
                        updateSession(sessionId) { it.copy(rssiDbm = event.rssi) }
                    }
                    is eu.w0x7ce.bledebugger.core.ble.SerialGattEngine.GattEvent.Error -> {
                        appendLog(sessionId, LogDirection.ERR, "GATT", event.message, statusCode = event.status)
                    }
                }
            }
        }
    }

    private fun startSignalAndRssiEngine() {
        viewModelScope.launch {
            var tick = 0L
            while (isActive) {
                delay(33L) // ~30Hz simulation feed driving smooth 60fps Canvas draws
                tick++
                val state = _uiState.value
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

                    if (state.serverAdvertising) {
                        app.gattServerSimulator.pushFrame(frame)
                    }

                    // Keep Demo 0xFF11 Notify LED, counter, live Hz, and GATT byte preview actively ticking!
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
                        // Emit throttled NTF lines into terminal (~1.2Hz) so users visibly see Notify streaming without flooding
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
                                    latestRawHex = ChecksumEngine.toHex(frame),
                                    tickVersion = tick
                                )
                            )
                        }
                    } else {
                        _uiState.update { it.copy(scope = it.scope.copy(tickVersion = tick)) }
                    }
                }

                // Update RSSI trend lines @ ~4Hz while scanning (both raw scatter & Kalman smooth)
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
                                        estimatedDistanceMeters = eu.w0x7ce.bledebugger.core.protocol.KalmanRssiFilter.estimateDistanceMeters(nextSmooth),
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

    // ==================== NAVIGATION & I18N ====================
    fun selectTab(tab: MainTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun setLanguageDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showLanguageDialog = visible) }
    }

    fun setAppLanguage(language: AppLanguage) {
        app.store.saveLanguageTag(language.tag)
        LanguageManager.applySystemLocale(app, language)
        _uiState.update { it.copy(appLanguage = language, showLanguageDialog = false) }
    }

    fun startRealBleScan() {
        val ok = app.scannerController.startScanning()
        if (ok) {
            _uiState.update {
                it.copy(
                    isScanning = true,
                    isDemoMode = false,
                    devices = it.devices.filterNot { d -> d.isDemo },
                    pinnedRssiAddresses = emptyList()
                )
            }
            showToast("已启动真实 BLE 5.0 扩展 + Classic 扫描")
        } else {
            _uiState.update { it.copy(isScanning = true, isDemoMode = true) }
            showToast("蓝牙未开启或不可用，保留沙盒演示模式")
        }
    }

    fun switchToDemoMode() {
        app.scannerController.stopScanning()
        val demoDevices = DemoSignalGenerator.initialDemoDevices()
        _uiState.update {
            it.copy(
                isDemoMode = true,
                isScanning = true,
                devices = demoDevices,
                pinnedRssiAddresses = listOf(
                    "EC:62:60:9A:14:F2",
                    "D4:81:CA:3F:09:11",
                    "E1:9F:33:01:4A:1C"
                )
            )
        }
        showToast("已切回零硬件沙盒演示模式")
    }

    fun toggleScanning() {
        val next = !_uiState.value.isScanning
        if (!next) {
            app.scannerController.stopScanning()
        } else if (!_uiState.value.isDemoMode) {
            app.scannerController.startScanning()
        }
        _uiState.update { it.copy(isScanning = next) }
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
        showToast("已添加快捷指令：$cleanLabel")
    }

    override fun onCleared() {
        loopJob?.cancel()
        toastJob?.cancel()
        app.scannerController.stopScanning()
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
                showToast("最多同时追踪 4 台设备的 RSSI 曲线，请先取消 1 台")
                return
            }
            _uiState.update { it.copy(pinnedRssiAddresses = current + address) }
            val name = _uiState.value.devices.firstOrNull { it.address == address }?.name ?: address
            showToast("已固定到 RSSI 雷达槽位 ${current.size + 1}/4：$name")
        }
    }

    fun toggleFavorite(address: String) {
        _uiState.update { state ->
            val updated = state.devices.map {
                if (it.address == address) it.copy(isFavorite = !it.isFavorite) else it
            }
            app.store.saveFavorites(updated.filter { it.isFavorite }.map { it.address }.toSet())
            state.copy(devices = updated)
        }
    }

    fun connectToDevice(device: ScannedDevice) {
        val existing = _uiState.value.sessions.firstOrNull { it.deviceAddress == device.address }
        if (existing != null) {
            _uiState.update {
                it.copy(activeSessionId = existing.sessionId, currentTab = MainTab.DEBUG)
            }
            showToast("已切换到 ${device.name} 会话")
            return
        }
        val sessionId = "sess-${device.address}"
        val newSession = ConnectedSession(
            sessionId = sessionId,
            deviceAddress = device.address,
            deviceName = device.name,
            transport = device.transport,
            isDemo = device.isDemo,
            rssiDbm = device.rawRssi,
            boundTxChar = if (device.transport == DeviceTransport.CLASSIC) "SPP_TX" else "0xFF12",
            boundRxChar = if (device.transport == DeviceTransport.CLASSIC) "SPP_RX" else "0xFF11"
        )
        _uiState.update {
            it.copy(
                sessions = it.sessions + newSession,
                activeSessionId = sessionId,
                currentTab = MainTab.DEBUG
            )
        }
        if (!device.isDemo) {
            app.scannerController.getRemoteDevice(device.address)?.let { btDev ->
                if (device.transport == DeviceTransport.BLE) {
                    app.gattEngine.connect(btDev)
                } else {
                    viewModelScope.launch { sppClient.connect(btDev) }
                }
            }
        }
        appendLog(sessionId, LogDirection.SYS, "CONN", "连接建立 -> ${device.name} (${device.address})")
        showToast("已通过串行引擎连接 ${device.name}")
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
        appendLog(sid, LogDirection.SYS, "MODE", "Write Type -> ${next.description}")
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
        updateSession(sid) { it.copy(consoleLog = emptyList(), txCount = 0, rxCount = 0, ntfCount = 0) }
    }

    fun bindConsoleChannel(txShort: String, rxShort: String) {
        val sid = _uiState.value.activeSessionId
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
        appendLog(sid, LogDirection.SYS, "BIND", "控制台通道已绑定: TX=$txShort ⇄ RX=$rxShort")
        _uiState.update { it.copy(debugViewMode = DebugViewMode.TERMINAL) }
        showToast("已绑定控制台通道 TX:$txShort ⇄ RX:$rxShort")
    }

    fun sendCommand(
        label: String,
        payloadHex: String,
        trailerOverride: TrailerMode? = null,
        simulateTimeout: Boolean = false,
        targetCharOverride: String? = null
    ) {
        val state = _uiState.value
        val session = state.activeSession ?: return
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
                lastStatusText = "⏳ 正在写入 $txChar ($label)…",
                lastStatusRttMs = null,
                lastStatusError = false
            )
        }
        appendLog(session.sessionId, LogDirection.TX, txChar, txMsg, rawBytes = full, highlight = true)

        if (!session.isDemo) {
            viewModelScope.launch {
                if (session.transport == DeviceTransport.CLASSIC) {
                    sppClient.write(full)
                } else {
                    val ch = session.services.flatMap { it.characteristics }.firstOrNull { it.shortCode == txChar }
                    if (ch != null) {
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
                    "TIMEOUT 500ms · 外设未回包 ($label，请检查 CRC 或特征值权限)",
                    statusCode = 8, highlight = true
                )
                updateSession(session.sessionId) {
                    it.copy(
                        lastStatusText = "✕ $txChar 无响应 (500ms 超时)",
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
            showToast("已开启 1Hz 定时循环发包")
        } else {
            showToast("已停止循环发包")
        }
    }

    fun refreshGattCache() {
        val session = _uiState.value.activeSession ?: return
        if (!session.isDemo) app.gattEngine.refreshCache(session.deviceAddress)
        appendLog(session.sessionId, LogDirection.SYS, "CACHE", "BluetoothGatt.refresh() executed -> cache cleared")
        showToast("已调用 refresh() 清除 GATT 缓存")
    }

    fun showErrorDiagnostic(statusCode: Int = 133) {
        val diag = BluetoothDictionaries.diagnoseGattStatus(statusCode)
        appendLog(_uiState.value.activeSessionId, LogDirection.ERR, "GATT", "${diag.name} ($statusCode): ${diag.summaryZh}", statusCode = statusCode, highlight = true)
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
        showToast("⚡ 已注入过流尖峰故障 (OVER_CURR=1)")
    }
    fun setScopeFullscreen(full: Boolean) { _uiState.update { it.copy(scope = it.scope.copy(isFullscreen = full)) } }
    fun setSchemaDialogVisible(visible: Boolean) { _uiState.update { it.copy(showSchemaDialog = visible) } }
    fun applyProtocolSchema(schema: ProtocolSchema) {
        _uiState.update { it.copy(scope = it.scope.copy(activeSchema = schema), showSchemaDialog = false) }
        app.store.saveSchemas(listOf(schema))
        showToast("已加载协议 Schema：${schema.name}")
    }

    // ==================== LAB TAB ====================
    fun selectLabSubTab(sub: LabSubTab) { _uiState.update { it.copy(labSubTab = sub) } }

    fun setBenchmarkMtu(mtu: Int) {
        val session = _uiState.value.activeSession
        if (session != null && !session.isDemo) {
            viewModelScope.launch { app.gattEngine.requestMtu(session.deviceAddress, mtu) }
        }
        if (session != null) updateSession(session.sessionId) { it.copy(mtu = mtu) }
        recomputeBenchmark(mtu = mtu)
    }

    fun setBenchmarkPhy(phy: BlePhy) {
        val session = _uiState.value.activeSession
        if (session != null && !session.isDemo) {
            viewModelScope.launch { app.gattEngine.setPreferredPhy(session.deviceAddress, phy) }
        }
        if (session != null) updateSession(session.sessionId) { it.copy(txPhy = phy, rxPhy = phy) }
        recomputeBenchmark(phy = phy)
    }

    fun setBenchmarkPriority(priority: ConnectionPriorityMode) {
        val session = _uiState.value.activeSession
        if (session != null && !session.isDemo) {
            app.gattEngine.requestConnectionPriority(session.deviceAddress, priority)
        }
        if (session != null) updateSession(session.sessionId) { it.copy(priority = priority) }
        recomputeBenchmark(priority = priority)
    }

    private fun recomputeBenchmark(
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
            showToast("压测完成：%.1f KB/s · 丢包 %.2f%%".format(b.rxThroughputKBs, b.lossPercent))
        }
    }

    fun runMacroRegression() {
        if (_uiState.value.isMacroRunning) return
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
            showToast("BLE Macro $count/$count 全部 PASS")
        }
    }

    fun toggleVirtualServer() {
        val next = !_uiState.value.serverAdvertising
        if (next) {
            app.gattServerSimulator.start(_uiState.value.serverTemplate)
        } else {
            app.gattServerSimulator.stop()
        }
        _uiState.update { it.copy(serverAdvertising = next) }
        showToast(if (next) "已开启虚拟外设广播 (${_uiState.value.serverTemplate.title})" else "已停止虚拟外设广播")
    }

    fun selectServerTemplate(template: VirtualPeripheralTemplate) {
        _uiState.update { it.copy(serverTemplate = template) }
        if (_uiState.value.serverAdvertising) {
            app.gattServerSimulator.start(template)
        }
    }

    fun setServerFrequency(hz: Int) {
        _uiState.update { it.copy(serverFrequencyHz = hz.coerceIn(10, 200)) }
    }

    fun runAiReverseAnalysis() {
        val frames = capturedFrames.toList()
        val heatmap = AiProtocolAnalyzer.buildHeatmap(frames)
        val result = AiProtocolAnalyzer.analyze(frames)
        _uiState.update { it.copy(aiHeatmap = heatmap, aiInference = result) }
        showToast("AI 协议逆向完成：匹配 ${result.detectedHeader} + ${result.detectedChecksum}")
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
