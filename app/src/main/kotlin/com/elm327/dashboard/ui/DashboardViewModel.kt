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
import com.elm327.dashboard.obd.VehicleProfile
import com.elm327.dashboard.obd.VinDecoder
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

data class DtcUiState(
    val isLoading: Boolean = false,
    val codes: List<DtcInfo> = emptyList(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
)

class DashboardViewModel(application: Application) : AndroidViewModel(application) {
    private val settingsStorage = SettingsStorage(application)
    private val initialState = settingsStorage.loadAppState()

    private val _vehicles = MutableStateFlow(initialState.vehicles)
    val vehicles: StateFlow<List<VehicleProfile>> = _vehicles.asStateFlow()

    private val _settings = MutableStateFlow(initialState.settings)
    val settings: StateFlow<DashboardSettings> = _settings.asStateFlow()

    private val bluetoothClient = Elm327BluetoothClient(
        context = application,
        settingsProvider = { _settings.value },
        onVinDetected = { vin -> handleDetectedVin(vin) },
        onFuelConsumed = { litersUsed -> decrementVirtualFuel(litersUsed) },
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

    /**
     * Automatically matches a detected VIN (from OBD Mode 09 PID 02) to an existing local
     * VehicleProfile or creates a new offline profile for this vehicle.
     */
    private fun handleDetectedVin(rawVin: String) {
        val decoded = VinDecoder.decode(rawVin)
        val currentList = _vehicles.value

        // 1. Existing profile matching this VIN?
        val existing = currentList.firstOrNull { it.vin.equals(decoded.vin, ignoreCase = true) }
        if (existing != null) {
            selectVehicle(existing.id)
            return
        }

        // 2. If only the untouched default profile exists without a VIN, bind this VIN to it.
        if (currentList.size == 1 && currentList[0].vin == null && currentList[0].name == "Mon véhicule") {
            val bound = currentList[0].copy(
                name = decoded.suggestedName,
                vin = decoded.vin,
                manufacturer = decoded.manufacturer,
            )
            val newList = listOf(bound)
            _vehicles.value = newList
            applyActiveVehicle(bound, newList)
            return
        }

        // 3. Otherwise create a brand-new profile dedicated to this VIN.
        val created = VehicleProfile(
            id = UUID.randomUUID().toString(),
            name = decoded.suggestedName,
            vin = decoded.vin,
            manufacturer = decoded.manufacturer,
        )
        val newList = currentList + created
        _vehicles.value = newList
        applyActiveVehicle(created, newList)
    }

    fun selectVehicle(vehicleId: String) {
        val list = _vehicles.value
        val target = list.firstOrNull { it.id == vehicleId } ?: return
        applyActiveVehicle(target, list)
    }

    fun createNewVehicle(name: String = "Véhicule ${_vehicles.value.size + 1}") {
        val created = VehicleProfile(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { "Véhicule ${_vehicles.value.size + 1}" },
        )
        val newList = _vehicles.value + created
        _vehicles.value = newList
        applyActiveVehicle(created, newList)
    }

    fun renameActiveVehicle(newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        updateSettings { it.copy(activeVehicleName = trimmed) }
    }

    fun deleteVehicle(vehicleId: String) {
        val list = _vehicles.value
        if (list.size <= 1) return
        val newList = list.filterNot { it.id == vehicleId }
        _vehicles.value = newList
        val nextActive = newList.firstOrNull { it.id == _settings.value.activeVehicleId } ?: newList.first()
        applyActiveVehicle(nextActive, newList)
    }

    private fun applyActiveVehicle(vehicle: VehicleProfile, allVehicles: List<VehicleProfile>) {
        val updatedSettings = _settings.value.copy(
            activeVehicleId = vehicle.id,
            activeVehicleName = vehicle.name,
            activeVehicleVin = vehicle.vin,
            activeVehicleManufacturer = vehicle.manufacturer,
            maxRpm = vehicle.maxRpm,
            redlineRpm = vehicle.redlineRpm,
            maxSpeedKmh = vehicle.maxSpeedKmh,
            engineDisplacementLiters = vehicle.engineDisplacementLiters,
            fuelType = vehicle.fuelType,
            volumetricEfficiencyPercent = vehicle.volumetricEfficiencyPercent,
            tankCapacityLiters = vehicle.tankCapacityLiters,
            virtualFuelRemainingLiters = vehicle.virtualFuelRemainingLiters,
        )
        _settings.value = updatedSettings
        settingsStorage.saveAppState(updatedSettings, allVehicles, vehicle.id)
    }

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
        val updated = transform(_settings.value)
        val activeId = updated.activeVehicleId
        val updatedVehicles = _vehicles.value.map { profile ->
            if (profile.id == activeId) {
                profile.copy(
                    name = updated.activeVehicleName,
                    vin = updated.activeVehicleVin,
                    manufacturer = updated.activeVehicleManufacturer,
                    engineDisplacementLiters = updated.engineDisplacementLiters,
                    fuelType = updated.fuelType,
                    volumetricEfficiencyPercent = updated.volumetricEfficiencyPercent,
                    maxRpm = updated.maxRpm,
                    redlineRpm = updated.redlineRpm,
                    maxSpeedKmh = updated.maxSpeedKmh,
                    tankCapacityLiters = updated.tankCapacityLiters,
                    virtualFuelRemainingLiters = updated.virtualFuelRemainingLiters,
                )
            } else {
                profile
            }
        }
        _vehicles.value = updatedVehicles
        _settings.value = updated
        settingsStorage.saveAppState(updated, updatedVehicles, activeId)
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
