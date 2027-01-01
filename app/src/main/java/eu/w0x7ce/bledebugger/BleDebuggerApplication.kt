package eu.w0x7ce.bledebugger

import android.app.Application
import eu.w0x7ce.bledebugger.core.ble.BleScannerController
import eu.w0x7ce.bledebugger.core.ble.GattServerSimulator
import eu.w0x7ce.bledebugger.core.ble.SerialGattEngine
import eu.w0x7ce.bledebugger.core.storage.BleDebuggerStore

class BleDebuggerApplication : Application() {
    lateinit var scannerController: BleScannerController
        private set
    lateinit var gattEngine: SerialGattEngine
        private set
    lateinit var gattServerSimulator: GattServerSimulator
        private set
    lateinit var store: BleDebuggerStore
        private set

    override fun onCreate() {
        super.onCreate()
        scannerController = BleScannerController(this)
        gattEngine = SerialGattEngine(this)
        gattServerSimulator = GattServerSimulator(this)
        store = BleDebuggerStore(this)
    }
}
