package eu.w0x7ce.bledebugger.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import eu.w0x7ce.bledebugger.core.dict.BluetoothDictionaries
import eu.w0x7ce.bledebugger.core.model.BlePhy
import eu.w0x7ce.bledebugger.core.model.ConnectionPriorityMode
import eu.w0x7ce.bledebugger.core.model.GattCharacteristicInfo
import eu.w0x7ce.bledebugger.core.model.GattProperty
import eu.w0x7ce.bledebugger.core.model.GattServiceInfo
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID

/**
 * Serialized GATT operation engine backed by a Kotlin Coroutines [Channel].
 *
 * Solves Android BLE's #1 pitfall: concurrent BluetoothGatt calls silently fail or trigger status=133.
 * Every read, write, descriptor write, MTU request, and PHY request runs strictly sequentially
 * with timeout recovery and human-readable status diagnostics.
 */
@SuppressLint("MissingPermission")
class SerialGattEngine(
    private val context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
) {
    sealed class GattEvent {
        data class Connected(val address: String, val services: List<GattServiceInfo>) : GattEvent()
        data class Disconnected(val address: String, val status: Int) : GattEvent()
        data class MtuChanged(val address: String, val mtu: Int, val status: Int) : GattEvent()
        data class PhyUpdated(val address: String, val txPhy: BlePhy, val rxPhy: BlePhy, val status: Int) : GattEvent()
        data class CharacteristicRead(val address: String, val uuid: String, val value: ByteArray, val status: Int) : GattEvent()
        data class CharacteristicWritten(val address: String, val uuid: String, val status: Int) : GattEvent()
        data class CharacteristicNotify(val address: String, val uuid: String, val value: ByteArray, val timestampNs: Long) : GattEvent()
        data class RssiRead(val address: String, val rssi: Int, val status: Int) : GattEvent()
        data class Error(val address: String, val status: Int, val message: String) : GattEvent()
    }

    private sealed class GattOp {
        val done = CompletableDeferred<Int>()
        data class ReadChar(val gatt: BluetoothGatt, val char: BluetoothGattCharacteristic) : GattOp()
        data class WriteChar(val gatt: BluetoothGatt, val char: BluetoothGattCharacteristic, val value: ByteArray, val writeType: Int) : GattOp()
        data class SetNotify(val gatt: BluetoothGatt, val char: BluetoothGattCharacteristic, val enable: Boolean) : GattOp()
        data class RequestMtu(val gatt: BluetoothGatt, val mtu: Int) : GattOp()
        data class SetPhy(val gatt: BluetoothGatt, val txPhy: Int, val rxPhy: Int, val phyOptions: Int) : GattOp()
        data class ReadRssi(val gatt: BluetoothGatt) : GattOp()
    }

    private val opChannel = Channel<GattOp>(capacity = 64)
    private var activeOp: GattOp? = null
    private val gattMap = mutableMapOf<String, BluetoothGatt>()

    private val _events = MutableSharedFlow<GattEvent>(extraBufferCapacity = 256)
    val events: SharedFlow<GattEvent> = _events.asSharedFlow()

    init {
        scope.launch {
            for (op in opChannel) {
                activeOp = op
                val dispatched = dispatchOp(op)
                if (!dispatched) {
                    op.done.complete(BluetoothGatt.GATT_FAILURE)
                    activeOp = null
                    continue
                }
                val result = withTimeoutOrNull(5000L) { op.done.await() }
                if (result == null) {
                    val addr = when (op) {
                        is GattOp.ReadChar -> op.gatt.device.address
                        is GattOp.WriteChar -> op.gatt.device.address
                        is GattOp.SetNotify -> op.gatt.device.address
                        is GattOp.RequestMtu -> op.gatt.device.address
                        is GattOp.SetPhy -> op.gatt.device.address
                        is GattOp.ReadRssi -> op.gatt.device.address
                    }
                    _events.tryEmit(GattEvent.Error(addr, -1, "GATT operation timeout (5000ms); queue recovered"))
                }
                activeOp = null
            }
        }
    }

    fun connect(device: BluetoothDevice, autoConnect: Boolean = false) {
        disconnect(device.address)
        val gatt = device.connectGatt(context, autoConnect, callback, BluetoothDevice.TRANSPORT_LE)
        gattMap[device.address] = gatt
    }

    fun disconnect(address: String) {
        gattMap.remove(address)?.let {
            runCatching {
                it.disconnect()
                it.close()
            }
        }
    }

    fun disconnectAll() {
        val handles = gattMap.values.toList()
        gattMap.clear()
        handles.forEach {
            runCatching {
                it.disconnect()
                it.close()
            }
        }
    }

    /**
     * Invokes Android's hidden BluetoothGatt.refresh() method via reflection to flush stale
     * GATT service caches after microcontroller firmware updates.
     */
    fun refreshCache(address: String): Boolean {
        val gatt = gattMap[address] ?: return false
        return runCatching {
            val method = gatt.javaClass.getMethod("refresh")
            val ok = (method.invoke(gatt) as? Boolean) ?: false
            if (ok) gatt.discoverServices()
            ok
        }.getOrDefault(false)
    }

    fun requestConnectionPriority(address: String, mode: ConnectionPriorityMode): Boolean {
        val gatt = gattMap[address] ?: return false
        val priority = when (mode) {
            ConnectionPriorityMode.HIGH -> BluetoothGatt.CONNECTION_PRIORITY_HIGH
            ConnectionPriorityMode.BALANCED -> BluetoothGatt.CONNECTION_PRIORITY_BALANCED
            ConnectionPriorityMode.LOW_POWER -> BluetoothGatt.CONNECTION_PRIORITY_LOW_POWER
        }
        return gatt.requestConnectionPriority(priority)
    }

    suspend fun requestMtu(address: String, mtu: Int): Int {
        val gatt = gattMap[address] ?: return BluetoothGatt.GATT_FAILURE
        val op = GattOp.RequestMtu(gatt, mtu.coerceIn(23, 517))
        opChannel.send(op)
        return op.done.await()
    }

    suspend fun setPreferredPhy(address: String, phy: BlePhy): Int {
        val gatt = gattMap[address] ?: return BluetoothGatt.GATT_FAILURE
        val (mask, opt) = when (phy) {
            BlePhy.PHY_1M -> BluetoothDevice.PHY_LE_1M_MASK to BluetoothDevice.PHY_OPTION_NO_PREFERRED
            BlePhy.PHY_2M -> BluetoothDevice.PHY_LE_2M_MASK to BluetoothDevice.PHY_OPTION_NO_PREFERRED
            BlePhy.CODED_S2 -> BluetoothDevice.PHY_LE_CODED_MASK to BluetoothDevice.PHY_OPTION_S2
            BlePhy.CODED_S8 -> BluetoothDevice.PHY_LE_CODED_MASK to BluetoothDevice.PHY_OPTION_S8
            BlePhy.BR_EDR -> return BluetoothGatt.GATT_FAILURE
        }
        val op = GattOp.SetPhy(gatt, mask, mask, opt)
        opChannel.send(op)
        return op.done.await()
    }

    suspend fun readCharacteristic(address: String, serviceUuid: String, charUuid: String): Int {
        val gatt = gattMap[address] ?: return BluetoothGatt.GATT_FAILURE
        val ch = gatt.getService(UUID.fromString(serviceUuid))
            ?.getCharacteristic(UUID.fromString(charUuid)) ?: return BluetoothGatt.GATT_FAILURE
        val op = GattOp.ReadChar(gatt, ch)
        opChannel.send(op)
        return op.done.await()
    }

    suspend fun writeCharacteristic(
        address: String,
        serviceUuid: String,
        charUuid: String,
        payload: ByteArray,
        withResponse: Boolean
    ): Int {
        val gatt = gattMap[address] ?: return BluetoothGatt.GATT_FAILURE
        val ch = gatt.getService(UUID.fromString(serviceUuid))
            ?.getCharacteristic(UUID.fromString(charUuid)) ?: return BluetoothGatt.GATT_FAILURE
        val type = if (withResponse) {
            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        } else {
            BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        }
        val op = GattOp.WriteChar(gatt, ch, payload, type)
        opChannel.send(op)
        return op.done.await()
    }

    suspend fun setNotify(address: String, serviceUuid: String, charUuid: String, enable: Boolean): Int {
        val gatt = gattMap[address] ?: return BluetoothGatt.GATT_FAILURE
        val ch = gatt.getService(UUID.fromString(serviceUuid))
            ?.getCharacteristic(UUID.fromString(charUuid)) ?: return BluetoothGatt.GATT_FAILURE
        val op = GattOp.SetNotify(gatt, ch, enable)
        opChannel.send(op)
        return op.done.await()
    }

    suspend fun readRssi(address: String): Int {
        val gatt = gattMap[address] ?: return BluetoothGatt.GATT_FAILURE
        val op = GattOp.ReadRssi(gatt)
        opChannel.send(op)
        return op.done.await()
    }

    private fun dispatchOp(op: GattOp): Boolean = runCatching {
        when (op) {
            is GattOp.ReadChar -> op.gatt.readCharacteristic(op.char)
            is GattOp.WriteChar -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    op.gatt.writeCharacteristic(op.char, op.value, op.writeType) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    op.char.value = op.value
                    op.char.writeType = op.writeType
                    @Suppress("DEPRECATION")
                    op.gatt.writeCharacteristic(op.char)
                }
            }
            is GattOp.SetNotify -> {
                op.gatt.setCharacteristicNotification(op.char, op.enable)
                val cccd = op.char.getDescriptor(CCCD_UUID) ?: return true
                val supportsNotify = (op.char.properties and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0
                val supportsIndicate = (op.char.properties and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0
                val bytes = if (!op.enable) {
                    BluetoothGattDescriptor.DISABLE_NOTIFICATION_VALUE
                } else if (!supportsNotify && supportsIndicate) {
                    BluetoothGattDescriptor.ENABLE_INDICATION_VALUE
                } else {
                    BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    op.gatt.writeDescriptor(cccd, bytes) == BluetoothGatt.GATT_SUCCESS
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = bytes
                    @Suppress("DEPRECATION")
                    op.gatt.writeDescriptor(cccd)
                }
            }
            is GattOp.RequestMtu -> op.gatt.requestMtu(op.mtu)
            is GattOp.SetPhy -> {
                op.gatt.setPreferredPhy(op.txPhy, op.rxPhy, op.phyOptions)
                true
            }
            is GattOp.ReadRssi -> op.gatt.readRemoteRssi()
        }
    }.getOrDefault(false)

    private val callback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            val addr = gatt.device.address
            if (status != BluetoothGatt.GATT_SUCCESS) {
                val diag = BluetoothDictionaries.diagnoseGattStatus(status)
                _events.tryEmit(GattEvent.Error(addr, status, "${diag.name}: ${diag.summaryEn}"))
                _events.tryEmit(GattEvent.Disconnected(addr, status))
                return
            }
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> gatt.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> _events.tryEmit(GattEvent.Disconnected(addr, status))
            }
        }

        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            val addr = gatt.device.address
            if (status != BluetoothGatt.GATT_SUCCESS) {
                _events.tryEmit(GattEvent.Error(addr, status, "Service discovery failed (status=$status)"))
                return
            }
            val services = gatt.services.map { svc ->
                val svcUuid = svc.uuid.toString().uppercase()
                GattServiceInfo(
                    uuid = svcUuid,
                    shortCode = BluetoothDictionaries.formatShortCode(svcUuid),
                    name = BluetoothDictionaries.lookupServiceName(svcUuid),
                    isPrimary = svc.type == android.bluetooth.BluetoothGattService.SERVICE_TYPE_PRIMARY,
                    characteristics = svc.characteristics.map { ch ->
                        val chUuid = ch.uuid.toString().uppercase()
                        GattCharacteristicInfo(
                            uuid = chUuid,
                            shortCode = BluetoothDictionaries.formatShortCode(chUuid),
                            name = BluetoothDictionaries.lookupCharacteristicName(chUuid),
                            serviceUuid = svcUuid,
                            properties = decodeProperties(ch.properties)
                        )
                    }
                )
            }
            _events.tryEmit(GattEvent.Connected(addr, services))
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            _events.tryEmit(GattEvent.MtuChanged(gatt.device.address, mtu, status))
            completeIf<GattOp.RequestMtu>(status)
        }

        override fun onPhyUpdate(gatt: BluetoothGatt, txPhy: Int, rxPhy: Int, status: Int) {
            _events.tryEmit(GattEvent.PhyUpdated(gatt.device.address, mapPhy(txPhy), mapPhy(rxPhy), status))
            completeIf<GattOp.SetPhy>(status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            _events.tryEmit(GattEvent.CharacteristicRead(gatt.device.address, characteristic.uuid.toString().uppercase(), value, status))
            completeIf<GattOp.ReadChar>(status)
        }

        @Deprecated("Deprecated in API 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            val value = characteristic.value?.copyOf() ?: ByteArray(0)
            _events.tryEmit(GattEvent.CharacteristicRead(gatt.device.address, characteristic.uuid.toString().uppercase(), value, status))
            completeIf<GattOp.ReadChar>(status)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            _events.tryEmit(GattEvent.CharacteristicWritten(gatt.device.address, characteristic.uuid.toString().uppercase(), status))
            completeIf<GattOp.WriteChar>(status)
        }

        override fun onDescriptorWrite(gatt: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            completeIf<GattOp.SetNotify>(status)
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            _events.tryEmit(
                GattEvent.CharacteristicNotify(
                    gatt.device.address,
                    characteristic.uuid.toString().uppercase(),
                    value,
                    System.nanoTime()
                )
            )
        }

        @Deprecated("Deprecated in API 33")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            val value = characteristic.value?.copyOf() ?: ByteArray(0)
            _events.tryEmit(
                GattEvent.CharacteristicNotify(
                    gatt.device.address,
                    characteristic.uuid.toString().uppercase(),
                    value,
                    System.nanoTime()
                )
            )
        }

        override fun onReadRemoteRssi(gatt: BluetoothGatt, rssi: Int, status: Int) {
            _events.tryEmit(GattEvent.RssiRead(gatt.device.address, rssi, status))
            completeIf<GattOp.ReadRssi>(status)
        }
    }

    private inline fun <reified T : GattOp> completeIf(status: Int) {
        val op = activeOp
        if (op is T && !op.done.isCompleted) {
            op.done.complete(status)
        }
    }

    private fun decodeProperties(props: Int): Set<GattProperty> = buildSet {
        if ((props and BluetoothGattCharacteristic.PROPERTY_READ) != 0) add(GattProperty.READ)
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0) add(GattProperty.WRITE)
        if ((props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0) add(GattProperty.WRITE_NO_RESPONSE)
        if ((props and BluetoothGattCharacteristic.PROPERTY_NOTIFY) != 0) add(GattProperty.NOTIFY)
        if ((props and BluetoothGattCharacteristic.PROPERTY_INDICATE) != 0) add(GattProperty.INDICATE)
        if ((props and BluetoothGattCharacteristic.PROPERTY_SIGNED_WRITE) != 0) add(GattProperty.AUTH_SIGNED)
    }

    private fun mapPhy(phy: Int): BlePhy = when (phy) {
        BluetoothDevice.PHY_LE_2M -> BlePhy.PHY_2M
        BluetoothDevice.PHY_LE_CODED -> BlePhy.CODED_S8
        else -> BlePhy.PHY_1M
    }

    companion object {
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    }
}
