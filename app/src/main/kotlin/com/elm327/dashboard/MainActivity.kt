package com.elm327.dashboard

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.elm327.dashboard.ui.DashboardScreen
import com.elm327.dashboard.ui.DashboardViewModel
import com.elm327.dashboard.ui.components.BluetoothDeviceSheet
import com.elm327.dashboard.ui.components.DtcDialog
import com.elm327.dashboard.ui.components.SettingsSheet
import com.elm327.dashboard.ui.theme.ELM327DashTheme

class MainActivity : ComponentActivity() {
    private val viewModel: DashboardViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )

        setContent {
            val connectionState by viewModel.connectionState.collectAsStateWithLifecycle()
            val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val vehicles by viewModel.vehicles.collectAsStateWithLifecycle()
            val pairedDevices by viewModel.pairedDevices.collectAsStateWithLifecycle()
            val dtcState by viewModel.dtcState.collectAsStateWithLifecycle()

            var showBluetoothSheet by remember { mutableStateOf(false) }
            var showDtcDialog by remember { mutableStateOf(false) }
            var showSettingsSheet by remember { mutableStateOf(false) }
            var hasBtPermission by remember { mutableStateOf(checkBluetoothPermissions()) }

            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestMultiplePermissions()
            ) {
                hasBtPermission = checkBluetoothPermissions()
                if (hasBtPermission) {
                    viewModel.refreshPairedDevices()
                }
            }

            // Keep screen awake while driving if enabled in settings
            LaunchedEffect(settings.keepScreenOn) {
                if (settings.keepScreenOn) {
                    window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
            }

            // Refresh paired devices and attempt optional auto-reconnect on launch
            LaunchedEffect(hasBtPermission) {
                if (hasBtPermission) {
                    viewModel.refreshPairedDevices()
                    viewModel.tryAutoReconnectIfEnabled()
                }
            }

            ELM327DashTheme {
                DashboardScreen(
                    connectionState = connectionState,
                    telemetry = telemetry,
                    settings = settings,
                    onOpenBluetoothPicker = {
                        hasBtPermission = checkBluetoothPermissions()
                        if (hasBtPermission) {
                            viewModel.refreshPairedDevices()
                        }
                        showBluetoothSheet = true
                    },
                    onToggleDemoMode = { viewModel.toggleDemoMode() },
                    onOpenDtcDialog = {
                        showDtcDialog = true
                        if (connectionState.isActive) {
                            viewModel.readDtcs()
                        }
                    },
                    onOpenSettings = { showSettingsSheet = true },
                    onToggleTelemetryStyle = {
                        viewModel.updateSettings { current ->
                            val nextStyle = if (current.telemetryDisplayStyle == com.elm327.dashboard.obd.TelemetryDisplayStyle.CARDS) {
                                com.elm327.dashboard.obd.TelemetryDisplayStyle.MINI_GAUGES
                            } else {
                                com.elm327.dashboard.obd.TelemetryDisplayStyle.CARDS
                            }
                            current.copy(telemetryDisplayStyle = nextStyle)
                        }
                    },
                    onResetTrip = { viewModel.resetTripStats() },
                )

                if (showBluetoothSheet) {
                    BluetoothDeviceSheet(
                        connectionState = connectionState,
                        hasBluetoothPermission = hasBtPermission,
                        isBluetoothEnabled = viewModel.isBluetoothEnabled(),
                        pairedDevices = pairedDevices,
                        onDismiss = { showBluetoothSheet = false },
                        onRequestPermissions = {
                            permissionLauncher.launch(requiredBluetoothPermissions())
                        },
                        onRefreshDevices = {
                            hasBtPermission = checkBluetoothPermissions()
                            if (hasBtPermission) {
                                viewModel.refreshPairedDevices()
                            }
                        },
                        onOpenSystemBluetoothSettings = {
                            startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        },
                        onSelectDevice = { device ->
                            viewModel.connectToDevice(device)
                        },
                        onDisconnect = { viewModel.disconnect() },
                        onStartDemo = { viewModel.startDemoMode() },
                    )
                }

                if (showDtcDialog) {
                    DtcDialog(
                        dtcState = dtcState,
                        isConnectedOrDemo = connectionState.isActive,
                        onDismiss = { showDtcDialog = false },
                        onReadDtcs = { viewModel.readDtcs() },
                        onClearDtcs = { viewModel.clearDtcs() },
                    )
                }

                if (showSettingsSheet) {
                    SettingsSheet(
                        settings = settings,
                        vehicles = vehicles,
                        telemetry = telemetry,
                        onDismiss = { showSettingsSheet = false },
                        onUpdateSettings = { viewModel.updateSettings(it) },
                        onSelectVehicle = { viewModel.selectVehicle(it) },
                        onCreateVehicle = { viewModel.createNewVehicle() },
                        onRenameActiveVehicle = { viewModel.renameActiveVehicle(it) },
                        onDeleteVehicle = { viewModel.deleteVehicle(it) },
                    )
                }
            }
        }
    }

    private fun requiredBluetoothPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN,
            )
        } else {
            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
        }
    }

    private fun checkBluetoothPermissions(): Boolean {
        return requiredBluetoothPermissions().all { perm ->
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }
    }
}
