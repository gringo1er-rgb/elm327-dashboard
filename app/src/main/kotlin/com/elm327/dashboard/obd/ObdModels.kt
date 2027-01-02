package com.elm327.dashboard.obd

import java.util.UUID

enum class TelemetryDisplayStyle(val label: String) {
    CARDS("Cartes"),
    MINI_GAUGES("Compteurs"),
}

enum class FuelType(
    val label: String,
    val stoichiometricAfr: Float,
    val densityGramsPerLiter: Float,
) {
    PETROL(label = "Essence", stoichiometricAfr = 14.7f, densityGramsPerLiter = 745f),
    DIESEL(label = "Diesel", stoichiometricAfr = 14.5f, densityGramsPerLiter = 835f),
    E85(label = "E85", stoichiometricAfr = 9.8f, densityGramsPerLiter = 785f),
}

data class VehicleProfile(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "Mon véhicule",
    val vin: String? = null,
    val manufacturer: String? = null,
    val engineDisplacementLiters: Float = 1.2f,
    val fuelType: FuelType = FuelType.PETROL,
    val volumetricEfficiencyPercent: Int = 80,
    val maxRpm: Int = 8000,
    val redlineRpm: Int = 6500,
    val maxSpeedKmh: Int = 260,
    val tankCapacityLiters: Float = 42f,
    val virtualFuelRemainingLiters: Float? = null,
)

data class ObdTelemetry(
    val rpm: Int = 0,
    val speedKmh: Int = 0,
    val coolantTempC: Int? = null,
    val engineLoadPercent: Float? = null,
    val throttlePercent: Float? = null,
    val throttleLabel: String = "Papillon",
    val activeThrottlePid: String? = null,
    val intakeAirTempC: Int? = null,
    val intakeManifoldKpa: Int? = null,
    val fuelLevelPercent: Float? = null,
    val fuelLevelIsEstimated: Boolean = false,
    val batteryVoltage: Float? = null,
    val mafGramsPerSec: Float? = null,
    val oilTempC: Int? = null,
    val estimatedGear: String = "N",
    val instantConsumptionL100: Float? = null,
    val instantFuelRateLPerHour: Float? = null,
    val averageConsumptionL100: Float? = null,
    val tripFuelLiters: Double = 0.0,
    val consumptionSource: String = "",
    val detectedVin: String? = null,
    val supportedPids: Set<String> = emptySet(),
    val throttleSupported: Boolean = true,
    val dtcCount: Int = 0,
    val milOn: Boolean = false,
    val dtcCodes: List<DtcInfo> = emptyList(),
    val protocolName: String = "",
    val pollingHz: Float = 0f,
    val tripDistanceKm: Double = 0.0,
    val maxSpeedKmh: Int = 0,
    val maxRpm: Int = 0,
    val tripElapsedSeconds: Long = 0L,
    val lastUpdatedMs: Long = 0L,
) {
    /** Boost/vacuum relative to standard sea-level atmospheric pressure (101.3 kPa), in bar. */
    val boostBar: Float?
        get() = intakeManifoldKpa?.let { (it - 101.325f) / 100f }
}

data class DtcInfo(
    val code: String,
    val description: String,
)

sealed interface ConnectionState {
    data object Disconnected : ConnectionState
    data class Connecting(val deviceName: String) : ConnectionState
    data class Initializing(val deviceName: String, val step: String) : ConnectionState
    data class Connected(val deviceName: String, val protocol: String) : ConnectionState
    data object DemoMode : ConnectionState
    data class Error(val message: String) : ConnectionState

    val isActive: Boolean
        get() = this is Connected || this is DemoMode

    val isBusy: Boolean
        get() = this is Connecting || this is Initializing
}

data class BluetoothDeviceInfo(
    val name: String,
    val address: String,
    val isPaired: Boolean,
    val isLikelyObd: Boolean,
)

data class DashboardSettings(
    val useMph: Boolean = false,
    val useFahrenheit: Boolean = false,
    val telemetryDisplayStyle: TelemetryDisplayStyle = TelemetryDisplayStyle.CARDS,
    val maxRpm: Int = 8000,
    val redlineRpm: Int = 6500,
    val maxSpeedKmh: Int = 260,
    val keepScreenOn: Boolean = true,
    val autoReconnect: Boolean = false,
    val lastDeviceAddress: String? = null,
    val lastDeviceName: String? = null,
    // Active vehicle profile values (synced automatically with the selected / VIN-matched VehicleProfile)
    val activeVehicleId: String = "default",
    val activeVehicleName: String = "Mon véhicule",
    val activeVehicleVin: String? = null,
    val activeVehicleManufacturer: String? = null,
    val engineDisplacementLiters: Float = 1.2f,
    val fuelType: FuelType = FuelType.PETROL,
    val volumetricEfficiencyPercent: Int = 80,
    val tankCapacityLiters: Float = 42f,
    val virtualFuelRemainingLiters: Float? = null,
)
