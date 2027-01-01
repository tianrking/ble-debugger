package eu.w0x7ce.bledebugger.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import eu.w0x7ce.bledebugger.core.dict.BluetoothDictionaries
import eu.w0x7ce.bledebugger.core.model.AddressType
import eu.w0x7ce.bledebugger.core.model.BlePhy
import eu.w0x7ce.bledebugger.core.model.DeviceTransport
import eu.w0x7ce.bledebugger.core.model.ScannedDevice
import eu.w0x7ce.bledebugger.core.protocol.AdRecordParser
import eu.w0x7ce.bledebugger.core.protocol.KalmanRssiFilter
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * Dual-mode BLE 5.0 Extended Advertising + Classic BT discovery scanner.
 * Configured with setLegacy(false), PHY_LE_ALL_SUPPORTED, and SCAN_MODE_LOW_LATENCY.
 */
@SuppressLint("MissingPermission")
class BleScannerController(private val context: Context) {

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val kalmanFilters = mutableMapOf<String, KalmanRssiFilter>()
    private val lastTimestampMs = mutableMapOf<String, Long>()

    private val _results = MutableSharedFlow<ScannedDevice>(extraBufferCapacity = 128)
    val results: SharedFlow<ScannedDevice> = _results.asSharedFlow()

    private var isBleScanning = false
    private var classicReceiverRegistered = false

    val isBluetoothEnabled: Boolean
        get() = adapter?.isEnabled == true

    fun startScanning(): Boolean {
        val btAdapter = adapter ?: return false
        if (!btAdapter.isEnabled) return false

        val scanner = btAdapter.bluetoothLeScanner
        if (scanner != null && !isBleScanning) {
            val extendedSettings = if (btAdapter.isLeExtendedAdvertisingSupported) {
                ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .setLegacy(false)
                    .setPhy(ScanSettings.PHY_LE_ALL_SUPPORTED)
                    .build()
            } else null

            if (extendedSettings != null) {
                val startedExt = runCatching {
                    scanner.startScan(null, extendedSettings, leCallback)
                    true
                }.getOrDefault(false)
                if (startedExt) {
                    isBleScanning = true
                }
            }
            if (!isBleScanning) {
                val fallbackSettings = ScanSettings.Builder()
                    .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                    .build()
                isBleScanning = runCatching {
                    scanner.startScan(null, fallbackSettings, leCallback)
                    true
                }.getOrDefault(false)
            }
        }

        // Also emit bonded Classic BT devices immediately
        var classicStarted = false
        runCatching {
            btAdapter.bondedDevices?.forEach { emitClassicDevice(it, -55) }
            if (!classicReceiverRegistered) {
                val filter = IntentFilter(BluetoothDevice.ACTION_FOUND)
                context.registerReceiver(classicReceiver, filter)
                classicReceiverRegistered = true
            }
            if (!btAdapter.isDiscovering) {
                classicStarted = btAdapter.startDiscovery()
            } else {
                classicStarted = true
            }
        }
        return isBleScanning || classicStarted
    }

    fun stopScanning() {
        runCatching {
            if (isBleScanning) {
                adapter?.bluetoothLeScanner?.stopScan(leCallback)
                isBleScanning = false
            }
            adapter?.cancelDiscovery()
            if (classicReceiverRegistered) {
                context.unregisterReceiver(classicReceiver)
                classicReceiverRegistered = false
            }
        }
    }

    fun getRemoteDevice(address: String): BluetoothDevice? =
        runCatching { adapter?.getRemoteDevice(address) }.getOrNull()

    private val leCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val dev = result.device ?: return
            val addr = dev.address
            val nowMs = System.currentTimeMillis()
            val deltaMs = lastTimestampMs[addr]?.let { nowMs - it }?.coerceIn(5L, 5000L) ?: 0L
            lastTimestampMs[addr] = nowMs

            val filter = kalmanFilters.getOrPut(addr) { KalmanRssiFilter() }
            val smoothed = filter.update(result.rssi.toFloat())
            val rawBytes = result.scanRecord?.bytes ?: ByteArray(0)
            val parsed = AdRecordParser.parse(rawBytes)
            val vendor = parsed.vendorName ?: BluetoothDictionaries.lookupVendorByMac(addr)

            val scanned = ScannedDevice(
                address = addr,
                name = result.scanRecord?.deviceName ?: dev.name ?: "Unnamed BLE",
                transport = DeviceTransport.BLE,
                addressType = classifyAddressType(addr),
                vendor = vendor,
                rawRssi = result.rssi,
                smoothedRssi = smoothed,
                estimatedDistanceMeters = KalmanRssiFilter.estimateDistanceMeters(smoothed),
                advIntervalMs = deltaMs,
                connectable = result.isConnectable,
                isExtended = !result.isLegacy,
                primaryPhy = mapPhy(result.primaryPhy),
                secondaryPhy = if (result.secondaryPhy != ScanResult.PHY_UNUSED) mapPhy(result.secondaryPhy) else null,
                txPowerDbm = result.txPower.takeIf { it != ScanResult.TX_POWER_NOT_PRESENT },
                advertisingSid = result.advertisingSid.takeIf { it != ScanResult.SID_NOT_PRESENT },
                periodicIntervalMs = result.periodicAdvertisingInterval.takeIf { it != ScanResult.PERIODIC_INTERVAL_NOT_PRESENT },
                serviceUuids = result.scanRecord?.serviceUuids?.map { it.uuid.toString().uppercase() } ?: emptyList(),
                decodedSummary = parsed.decodedSummary,
                rawAdBytes = rawBytes,
                adBlocks = parsed.blocks,
                lastSeenNs = System.nanoTime()
            )
            _results.tryEmit(scanned)
        }

        override fun onBatchScanResults(results: MutableList<ScanResult>) {
            results.forEach { onScanResult(ScanSettings.CALLBACK_TYPE_ALL_MATCHES, it) }
        }

        override fun onScanFailed(errorCode: Int) {
            isBleScanning = false
        }
    }

    private val classicReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == BluetoothDevice.ACTION_FOUND) {
                val device = if (android.os.Build.VERSION.SDK_INT >= 33) {
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                } ?: return
                val rssi = intent.getShortExtra(BluetoothDevice.EXTRA_RSSI, (-65).toShort()).toInt()
                emitClassicDevice(device, rssi)
            }
        }
    }

    private fun emitClassicDevice(device: BluetoothDevice, rssi: Int) {
        val addr = device.address
        val filter = kalmanFilters.getOrPut(addr) { KalmanRssiFilter() }
        val smoothed = filter.update(rssi.toFloat())
        _results.tryEmit(
            ScannedDevice(
                address = addr,
                name = device.name ?: "Classic BT Device",
                transport = DeviceTransport.CLASSIC,
                addressType = AddressType.BR_EDR,
                vendor = BluetoothDictionaries.lookupVendorByMac(addr),
                rawRssi = rssi,
                smoothedRssi = smoothed,
                estimatedDistanceMeters = KalmanRssiFilter.estimateDistanceMeters(smoothed),
                advIntervalMs = 0L,
                connectable = true,
                primaryPhy = BlePhy.BR_EDR,
                classOfDevice = device.bluetoothClass?.majorDeviceClass?.toString()?.let { "CoD: 0x$it" },
                decodedSummary = "Classic SPP / RFCOMM Ready",
                lastSeenNs = System.nanoTime()
            )
        )
    }

    private fun mapPhy(phy: Int): BlePhy = when (phy) {
        BluetoothDevice.PHY_LE_2M -> BlePhy.PHY_2M
        BluetoothDevice.PHY_LE_CODED -> BlePhy.CODED_S8
        else -> BlePhy.PHY_1M
    }

    private fun classifyAddressType(mac: String): AddressType {
        val firstOctet = mac.take(2).toIntOrNull(16) ?: return AddressType.PUBLIC
        val topTwoBits = (firstOctet ushr 6) and 0x03
        return when (topTwoBits) {
            0b11 -> AddressType.RANDOM_STATIC
            0b01 -> AddressType.RPA
            0b00 -> AddressType.NRPA
            else -> AddressType.PUBLIC
        }
    }
}
