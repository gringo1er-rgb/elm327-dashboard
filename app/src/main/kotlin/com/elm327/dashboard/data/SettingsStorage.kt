package com.elm327.dashboard.data

import android.content.Context
import com.elm327.dashboard.obd.DashboardSettings
import com.elm327.dashboard.obd.FuelType
import com.elm327.dashboard.obd.TelemetryDisplayStyle
import com.elm327.dashboard.obd.VehicleProfile
import org.json.JSONArray
import org.json.JSONObject

data class StoredAppState(
    val settings: DashboardSettings,
    val vehicles: List<VehicleProfile>,
    val activeVehicleId: String,
)

class SettingsStorage(context: Context) {
    private val prefs = context.getSharedPreferences("elm327_dashboard_prefs", Context.MODE_PRIVATE)

    fun loadAppState(): StoredAppState {
        val vehicles = loadVehicles()
        val storedActiveId = prefs.getString(KEY_ACTIVE_VEHICLE_ID, null)
        val activeVehicle = vehicles.firstOrNull { it.id == storedActiveId } ?: vehicles.first()

        val styleName = prefs.getString(KEY_TELEMETRY_STYLE, TelemetryDisplayStyle.CARDS.name)
        val telemetryStyle = TelemetryDisplayStyle.entries.firstOrNull { it.name == styleName }
            ?: TelemetryDisplayStyle.CARDS

        val settings = DashboardSettings(
            useMph = prefs.getBoolean(KEY_USE_MPH, false),
            useFahrenheit = prefs.getBoolean(KEY_USE_FAHRENHEIT, false),
            telemetryDisplayStyle = telemetryStyle,
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            autoReconnect = prefs.getBoolean(KEY_AUTO_RECONNECT, false),
            lastDeviceAddress = prefs.getString(KEY_LAST_ADDRESS, null),
            lastDeviceName = prefs.getString(KEY_LAST_NAME, null),
            activeVehicleId = activeVehicle.id,
            activeVehicleName = activeVehicle.name,
            activeVehicleVin = activeVehicle.vin,
            activeVehicleManufacturer = activeVehicle.manufacturer,
            maxRpm = activeVehicle.maxRpm,
            redlineRpm = activeVehicle.redlineRpm,
            maxSpeedKmh = activeVehicle.maxSpeedKmh,
            engineDisplacementLiters = activeVehicle.engineDisplacementLiters,
            fuelType = activeVehicle.fuelType,
            volumetricEfficiencyPercent = activeVehicle.volumetricEfficiencyPercent,
            tankCapacityLiters = activeVehicle.tankCapacityLiters,
            virtualFuelRemainingLiters = activeVehicle.virtualFuelRemainingLiters,
        )
        return StoredAppState(
            settings = settings,
            vehicles = vehicles,
            activeVehicleId = activeVehicle.id,
        )
    }

    fun saveAppState(settings: DashboardSettings, vehicles: List<VehicleProfile>, activeVehicleId: String) {
        val jsonArray = JSONArray()
        for (v in vehicles) {
            val obj = JSONObject().apply {
                put("id", v.id)
                put("name", v.name)
                if (v.vin != null) put("vin", v.vin)
                if (v.manufacturer != null) put("manufacturer", v.manufacturer)
                put("displacement", v.engineDisplacementLiters.toDouble())
                put("fuelType", v.fuelType.name)
                put("ve", v.volumetricEfficiencyPercent)
                put("maxRpm", v.maxRpm)
                put("redlineRpm", v.redlineRpm)
                put("maxSpeedKmh", v.maxSpeedKmh)
                put("tankCap", v.tankCapacityLiters.toDouble())
                if (v.virtualFuelRemainingLiters != null) {
                    put("virtFuel", v.virtualFuelRemainingLiters.toDouble())
                }
            }
            jsonArray.put(obj)
        }

        prefs.edit()
            .putBoolean(KEY_USE_MPH, settings.useMph)
            .putBoolean(KEY_USE_FAHRENHEIT, settings.useFahrenheit)
            .putString(KEY_TELEMETRY_STYLE, settings.telemetryDisplayStyle.name)
            .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            .putBoolean(KEY_AUTO_RECONNECT, settings.autoReconnect)
            .putString(KEY_LAST_ADDRESS, settings.lastDeviceAddress)
            .putString(KEY_LAST_NAME, settings.lastDeviceName)
            .putString(KEY_VEHICLES_JSON, jsonArray.toString())
            .putString(KEY_ACTIVE_VEHICLE_ID, activeVehicleId)
            .apply()
    }

    private fun loadVehicles(): List<VehicleProfile> {
        val rawJson = prefs.getString(KEY_VEHICLES_JSON, null)
        if (!rawJson.isNullOrBlank()) {
            try {
                val arr = JSONArray(rawJson)
                val parsed = ArrayList<VehicleProfile>(arr.length())
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val fuelName = obj.optString("fuelType", FuelType.PETROL.name)
                    val fuelType = FuelType.entries.firstOrNull { it.name == fuelName } ?: FuelType.PETROL
                    val virtFuel = if (obj.has("virtFuel") && !obj.isNull("virtFuel")) {
                        obj.optDouble("virtFuel", 0.0).toFloat()
                    } else {
                        null
                    }
                    parsed.add(
                        VehicleProfile(
                            id = obj.optString("id", "default"),
                            name = obj.optString("name", "Mon véhicule"),
                            vin = obj.optString("vin", "").takeIf { it.isNotBlank() },
                            manufacturer = obj.optString("manufacturer", "").takeIf { it.isNotBlank() },
                            engineDisplacementLiters = obj.optDouble("displacement", 1.2).toFloat(),
                            fuelType = fuelType,
                            volumetricEfficiencyPercent = obj.optInt("ve", 80),
                            maxRpm = obj.optInt("maxRpm", 8000),
                            redlineRpm = obj.optInt("redlineRpm", 6500),
                            maxSpeedKmh = obj.optInt("maxSpeedKmh", 260),
                            tankCapacityLiters = obj.optDouble("tankCap", 42.0).toFloat(),
                            virtualFuelRemainingLiters = virtFuel,
                        )
                    )
                }
                if (parsed.isNotEmpty()) return parsed
            } catch (_: Exception) {
                // Fall back to legacy migration below
            }
        }

        // Seamless migration from v1.0 / v1.1 single-vehicle preferences
        val legacyFuelName = prefs.getString(KEY_FUEL_TYPE, FuelType.PETROL.name)
        val legacyFuel = FuelType.entries.firstOrNull { it.name == legacyFuelName } ?: FuelType.PETROL
        val legacyVirtFuel = if (prefs.contains(KEY_VIRTUAL_FUEL_LITERS)) {
            prefs.getFloat(KEY_VIRTUAL_FUEL_LITERS, 0f)
        } else {
            null
        }
        return listOf(
            VehicleProfile(
                id = "default",
                name = "Mon véhicule",
                engineDisplacementLiters = prefs.getFloat(KEY_ENGINE_DISPLACEMENT, 1.2f),
                fuelType = legacyFuel,
                volumetricEfficiencyPercent = prefs.getInt(KEY_VE_PERCENT, 80),
                maxRpm = prefs.getInt(KEY_MAX_RPM, 8000),
                redlineRpm = prefs.getInt(KEY_REDLINE_RPM, 6500),
                maxSpeedKmh = prefs.getInt(KEY_MAX_SPEED, 260),
                tankCapacityLiters = prefs.getFloat(KEY_TANK_CAPACITY, 42f),
                virtualFuelRemainingLiters = legacyVirtFuel,
            )
        )
    }

    companion object {
        private const val KEY_USE_MPH = "use_mph"
        private const val KEY_USE_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_TELEMETRY_STYLE = "telemetry_display_style"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_LAST_ADDRESS = "last_device_address"
        private const val KEY_LAST_NAME = "last_device_name"
        private const val KEY_VEHICLES_JSON = "vehicle_profiles_json"
        private const val KEY_ACTIVE_VEHICLE_ID = "active_vehicle_id"

        // Legacy v1.0/v1.1 keys (for seamless migration)
        private const val KEY_MAX_RPM = "max_rpm"
        private const val KEY_REDLINE_RPM = "redline_rpm"
        private const val KEY_MAX_SPEED = "max_speed_kmh"
        private const val KEY_ENGINE_DISPLACEMENT = "engine_displacement_liters"
        private const val KEY_FUEL_TYPE = "fuel_type"
        private const val KEY_VE_PERCENT = "ve_percent"
        private const val KEY_TANK_CAPACITY = "tank_capacity_liters"
        private const val KEY_VIRTUAL_FUEL_LITERS = "virtual_fuel_remaining_liters"
    }
}
