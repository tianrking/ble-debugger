package eu.w0x7ce.bledebugger.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.content.Context
import android.os.ParcelUuid
import eu.w0x7ce.bledebugger.core.model.VirtualPeripheralTemplate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

/**
 * Real Android BLE Virtual Peripheral simulator powered by BluetoothGattServer + BluetoothLeAdvertiser.
 */
@SuppressLint("MissingPermission")
class GattServerSimulator(private val context: Context) {

    private val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
    private var gattServer: BluetoothGattServer? = null
    private var notifyChar: BluetoothGattCharacteristic? = null
    private var lastPayload: ByteArray = ByteArray(0)

    private val _isAdvertising = MutableStateFlow(false)
    val isAdvertising: StateFlow<Boolean> = _isAdvertising.asStateFlow()

    private val _connectedClients = MutableStateFlow<List<String>>(emptyList())
    val connectedClients: StateFlow<List<String>> = _connectedClients.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    fun start(template: VirtualPeripheralTemplate): Boolean {
        val adapter = manager?.adapter ?: run {
            _lastError.value = "Bluetooth adapter unavailable"
            return false
        }
        if (!adapter.isEnabled) {
            _lastError.value = "Bluetooth is turned off"
            return false
        }
        stop()
        _lastError.value = null

        val server = manager.openGattServer(context, serverCallback) ?: run {
            _lastError.value = "Failed to open BluetoothGattServer"
            return false
        }
        gattServer = server

        val svcUuid = UUID.fromString(template.serviceUuid)
        val service = BluetoothGattService(svcUuid, BluetoothGattService.SERVICE_TYPE_PRIMARY)

        val txChar = BluetoothGattCharacteristic(
            UUID.fromString("0000FF11-0000-1000-8000-00805F9B34FB"),
            BluetoothGattCharacteristic.PROPERTY_NOTIFY or BluetoothGattCharacteristic.PROPERTY_READ,
            BluetoothGattCharacteristic.PERMISSION_READ
        )
        txChar.addDescriptor(
            BluetoothGattDescriptor(
                SerialGattEngine.CCCD_UUID,
                BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE
            )
        )
        val rxChar = BluetoothGattCharacteristic(
            UUID.fromString("0000FF12-0000-1000-8000-00805F9B34FB"),
            BluetoothGattCharacteristic.PROPERTY_WRITE or BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE,
            BluetoothGattCharacteristic.PERMISSION_WRITE
        )
        service.addCharacteristic(txChar)
        service.addCharacteristic(rxChar)
        notifyChar = txChar

        server.addService(service)

        val advertiser = adapter.bluetoothLeAdvertiser ?: run {
            _lastError.value = "Device does not support BLE advertising"
            stop()
            return false
        }
        val settings = AdvertiseSettings.Builder()
            .setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
            .setConnectable(true)
            .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_HIGH)
            .build()
        // Split 128-bit UUID and device name across AdvData + ScanResponse to stay within 31 bytes
        val data = AdvertiseData.Builder()
            .setIncludeDeviceName(false)
            .addServiceUuid(ParcelUuid(svcUuid))
            .build()
        val scanResponse = AdvertiseData.Builder()
            .setIncludeDeviceName(true)
            .build()
        advertiser.startAdvertising(settings, data, scanResponse, advertiseCallback)
        return true
    }

    fun pushFrame(payload: ByteArray) {
        lastPayload = payload
        val server = gattServer ?: return
        val ch = notifyChar ?: return
        _connectedClients.value.forEach { addr ->
            runCatching {
                val dev = manager?.adapter?.getRemoteDevice(addr) ?: return@forEach
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                    server.notifyCharacteristicChanged(dev, ch, false, payload)
                } else {
                    @Suppress("DEPRECATION")
                    ch.value = payload
                    @Suppress("DEPRECATION")
                    server.notifyCharacteristicChanged(dev, ch, false)
                }
            }
        }
    }

    fun stop() {
        runCatching {
            manager?.adapter?.bluetoothLeAdvertiser?.stopAdvertising(advertiseCallback)
            gattServer?.close()
        }
        gattServer = null
        notifyChar = null
        _isAdvertising.value = false
        _connectedClients.value = emptyList()
    }

    private val advertiseCallback = object : AdvertiseCallback() {
        override fun onStartSuccess(settingsInEffect: AdvertiseSettings?) {
            _lastError.value = null
            _isAdvertising.value = true
        }

        override fun onStartFailure(errorCode: Int) {
            _isAdvertising.value = false
            _lastError.value = "Advertising failed (code=$errorCode)"
        }
    }

    private val serverCallback = object : BluetoothGattServerCallback() {
        override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
            val current = _connectedClients.value.toMutableList()
            if (newState == BluetoothProfile.STATE_CONNECTED) {
                if (!current.contains(device.address)) current.add(device.address)
            } else {
                current.remove(device.address)
            }
            _connectedClients.value = current
        }

        override fun onCharacteristicReadRequest(
            device: BluetoothDevice,
            requestId: Int,
            offset: Int,
            characteristic: BluetoothGattCharacteristic
        ) {
            val slice = if (offset < lastPayload.size) {
                lastPayload.copyOfRange(offset, lastPayload.size)
            } else ByteArray(0)
            gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, slice)
        }

        override fun onCharacteristicWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            characteristic: BluetoothGattCharacteristic,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, offset, value)
            }
        }

        override fun onDescriptorWriteRequest(
            device: BluetoothDevice,
            requestId: Int,
            descriptor: BluetoothGattDescriptor,
            preparedWrite: Boolean,
            responseNeeded: Boolean,
            offset: Int,
            value: ByteArray?
        ) {
            if (responseNeeded) {
                gattServer?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, value)
            }
        }
    }
}
