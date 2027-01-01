package eu.w0x7ce.bledebugger.core.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

/**
 * Classic Bluetooth SPP / RFCOMM coroutine client (default UUID 00001101-0000-1000-8000-00805F9B34FB).
 * Reuses the exact same Scope decoder, oscilloscope, and Terminal UI as BLE connections.
 */
@SuppressLint("MissingPermission")
class ClassicSppClient(private val scope: CoroutineScope) {

    private var socket: BluetoothSocket? = null
    private var readJob: Job? = null

    private val _incoming = MutableSharedFlow<ByteArray>(extraBufferCapacity = 128)
    val incoming: SharedFlow<ByteArray> = _incoming.asSharedFlow()

    suspend fun connect(
        device: BluetoothDevice,
        uuid: UUID = SPP_UUID
    ): Result<Unit> = withContext(Dispatchers.IO) {
        disconnect()
        runCatching {
            val s = device.createRfcommSocketToServiceRecord(uuid)
            s.connect()
            socket = s
            readJob = scope.launch(Dispatchers.IO) {
                val buffer = ByteArray(1024)
                val stream = s.inputStream
                while (isActive) {
                    val read = runCatching { stream.read(buffer) }.getOrDefault(-1)
                    if (read <= 0) break
                    _incoming.tryEmit(buffer.copyOf(read))
                }
            }
        }
    }

    suspend fun write(bytes: ByteArray): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = socket?.outputStream ?: error("SPP not connected")
            out.write(bytes)
            out.flush()
        }
    }

    fun disconnect() {
        readJob?.cancel()
        readJob = null
        runCatching { socket?.close() }
        socket = null
    }

    companion object {
        val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")
    }
}
