package com.elm327.dashboard.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.elm327.dashboard.data.SettingsStorage
import com.elm327.dashboard.obd.BluetoothDeviceInfo
import com.elm327.dashboard.obd.ConnectionState
import com.elm327.dashboard.obd.DashboardSettings
import com.elm327.dashboard.obd.DtcInfo
import com.elm327.dashboard.obd.Elm327BluetoothClient
import com.elm327.dashboard.obd.ObdSimulator
import com.elm327.dashboard.obd.ObdTelemetry
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DtcUiState(
    val isLoading: Boolean = false,
    val codes: List<DtcInfo> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStorage = SettingsStorage(application)
    private val _settings = MutableStateFlow(settingsStorage.load())
    val settings: StateFlow<DashboardSettings> = _settings.asStateFlow()

    private val bluetoothClient = Elm327BluetoothClient(
        context = application,
        settingsProvider = { _settings.value },
        onFuelConsumed = { litersUsed ->
            decrementVirtualFuel(litersUsed)
        },
    )
    private val simulator = ObdSimulator()

    private val _isDemoMode = MutableStateFlow(false)

    private val _pairedDevices = MutableStateFlow<List<BluetoothDeviceInfo>>(emptyList())
    val pairedDevices: StateFlow<List<BluetoothDeviceInfo>> = _pairedDevices.asStateFlow()

    private val _dtcState = MutableStateFlow(DtcUiState())
    val dtcState: StateFlow<DtcUiState> = _dtcState.asStateFlow()

    val connectionState: StateFlow<ConnectionState> = combine(
        _isDemoMode,
        bluetoothClient.connectionState,
    ) { demo, btState ->
        if (demo) ConnectionState.DemoMode else btState
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ConnectionState.Disconnected)

    val telemetry: StateFlow<ObdTelemetry> = combine(
        _isDemoMode,
        bluetoothClient.telemetry,
        simulator.telemetry,
    ) { demo, btTelemetry, simTelemetry ->
        if (demo) simTelemetry else btTelemetry
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), ObdTelemetry())

    private fun decrementVirtualFuel(litersUsed: Double) {
        val current = _settings.value.virtualFuelRemainingLiters ?: return
        val remaining = (current - litersUsed.toFloat()).coerceAtLeast(0f)
        updateSettings { it.copy(virtualFuelRemainingLiters = remaining) }
    }

    fun isBluetoothAvailable(): Boolean = bluetoothClient.isBluetoothAvailable()

    fun isBluetoothEnabled(): Boolean = bluetoothClient.isBluetoothEnabled()

    fun refreshPairedDevices() {
        _pairedDevices.value = bluetoothClient.getPairedDevices()
    }

    fun connectToDevice(device: BluetoothDeviceInfo) {
        stopDemoMode()
        updateSettings {
            it.copy(
                lastDeviceAddress = device.address,
                lastDeviceName = device.name,
            )
        }
        bluetoothClient.connect(device.address, device.name)
    }

    fun tryAutoReconnectIfEnabled() {
        val current = _settings.value
        if (current.autoReconnect &&
            !current.lastDeviceAddress.isNullOrBlank() &&
            !_isDemoMode.value &&
            bluetoothClient.connectionState.value is ConnectionState.Disconnected &&
            bluetoothClient.isBluetoothEnabled()
        ) {
            bluetoothClient.connect(current.lastDeviceAddress, current.lastDeviceName)
        }
    }

    fun disconnect() {
        stopDemoMode()
        bluetoothClient.disconnect()
    }

    fun toggleDemoMode() {
        if (_isDemoMode.value) {
            stopDemoMode()
        } else {
            startDemoMode()
        }
    }

    fun startDemoMode() {
        bluetoothClient.disconnect()
        _isDemoMode.value = true
        simulator.start()
    }

    fun stopDemoMode() {
        if (_isDemoMode.value) {
            simulator.stop()
            _isDemoMode.value = false
        }
    }

    fun resetTripStats() {
        if (_isDemoMode.value) {
            simulator.resetTripStats()
        } else {
            bluetoothClient.resetTripStats()
        }
    }

    fun updateSettings(transform: (DashboardSettings) -> DashboardSettings) {
        _settings.update { prev ->
            val updated = transform(prev)
            settingsStorage.save(updated)
            updated
        }
    }

    fun readDtcs() {
        if (_isDemoMode.value) {
            _dtcState.value = DtcUiState(
                isLoading = false,
                codes = listOf(
                    DtcInfo("P0171", "Mélange air/carburant trop pauvre (banc 1) — Exemple Démo"),
                    DtcInfo("P0420", "Efficacité catalyseur inférieure au seuil (banc 1) — Exemple Démo"),
                ),
                statusMessage = "Mode Démo : codes d'exemple affichés.",
            )
            return
        }

        viewModelScope.launch {
            _dtcState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            val result = bluetoothClient.readDtcCodes()
            result.fold(
                onSuccess = { codes ->
                    _dtcState.value = DtcUiState(
                        isLoading = false,
                        codes = codes,
                        statusMessage = if (codes.isEmpty()) "Aucun code défaut détecté." else "${codes.size} code(s) défaut trouvé(s).",
                    )
                },
                onFailure = { error ->
                    _dtcState.value = DtcUiState(
                        isLoading = false,
                        errorMessage = error.message ?: "Impossible de lire les codes défauts.",
                    )
                },
            )
        }
    }

    fun clearDtcs() {
        if (_isDemoMode.value) {
            _dtcState.value = DtcUiState(
                isLoading = false,
                codes = emptyList(),
                statusMessage = "Mode Démo : codes d'exemple effacés.",
            )
            return
        }

        viewModelScope.launch {
            _dtcState.update { it.copy(isLoading = true, errorMessage = null, statusMessage = null) }
            val result = bluetoothClient.clearDtcCodes()
            result.fold(
                onSuccess = {
                    _dtcState.value = DtcUiState(
                        isLoading = false,
                        codes = emptyList(),
                        statusMessage = "Codes défauts effacés avec succès.",
                    )
                },
                onFailure = { error ->
                    _dtcState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Échec de l'effacement des codes défauts.",
                        )
                    }
                },
            )
        }
    }

    override fun onCleared() {
        super.onCleared()
        simulator.stop()
        bluetoothClient.disconnect()
    }
}
