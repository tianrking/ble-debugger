package eu.w0x7ce.bledeck

import android.app.Application
import eu.w0x7ce.bledeck.core.ble.BleScannerController
import eu.w0x7ce.bledeck.core.ble.GattServerSimulator
import eu.w0x7ce.bledeck.core.ble.SerialGattEngine
import eu.w0x7ce.bledeck.core.storage.BleDeckStore

class BleDeckApplication : Application() {
    lateinit var scannerController: BleScannerController
        private set
    lateinit var gattEngine: SerialGattEngine
        private set
    lateinit var gattServerSimulator: GattServerSimulator
        private set
    lateinit var store: BleDeckStore
        private set

    override fun onCreate() {
        super.onCreate()
        scannerController = BleScannerController(this)
        gattEngine = SerialGattEngine(this)
        gattServerSimulator = GattServerSimulator(this)
        store = BleDeckStore(this)
    }
}
