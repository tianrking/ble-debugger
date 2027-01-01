package eu.w0x7ce.bledebugger

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import eu.w0x7ce.bledebugger.ui.BleDebuggerApp
import eu.w0x7ce.bledebugger.ui.BleDebuggerViewModel
import eu.w0x7ce.bledebugger.ui.theme.BleDebuggerTheme

class MainActivity : ComponentActivity() {

    private val viewModel: BleDebuggerViewModel by viewModels()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = results.values.all { it }
        if (granted) {
            viewModel.startRealBleScan()
        } else {
            viewModel.onBlePermissionDenied()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            BleDebuggerTheme {
                BleDebuggerApp(
                    viewModel = viewModel,
                    onRequestRealBleScan = { requestBlePermissionsIfNeeded() }
                )
            }
        }
        // Subsequent launches default to clean Live BLE mode and start scanning automatically
        if (!viewModel.uiState.value.isDemoMode) {
            requestBlePermissionsIfNeeded()
        }
    }

    private fun requiredBlePermissions(): Array<String> =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_SCAN,
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_ADVERTISE
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    fun requestBlePermissionsIfNeeded() {
        val perms = requiredBlePermissions()
        val allGranted = perms.all {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }
        if (allGranted) {
            viewModel.startRealBleScan()
        } else {
            permissionLauncher.launch(perms)
        }
    }
}
