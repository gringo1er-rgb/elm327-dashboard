package com.elm327.dashboard.data

import android.content.Context
import com.elm327.dashboard.obd.DashboardSettings
import com.elm327.dashboard.obd.FuelType

class SettingsStorage(context: Context) {
    private val prefs = context.getSharedPreferences("elm327_dashboard_prefs", Context.MODE_PRIVATE)

    fun load(): DashboardSettings {
        val fuelTypeName = prefs.getString(KEY_FUEL_TYPE, FuelType.PETROL.name)
        val fuelType = FuelType.entries.firstOrNull { it.name == fuelTypeName } ?: FuelType.PETROL
        val hasVirtualFuel = prefs.contains(KEY_VIRTUAL_FUEL_LITERS)
        val virtualFuel = if (hasVirtualFuel) prefs.getFloat(KEY_VIRTUAL_FUEL_LITERS, 0f) else null

        return DashboardSettings(
            useMph = prefs.getBoolean(KEY_USE_MPH, false),
            useFahrenheit = prefs.getBoolean(KEY_USE_FAHRENHEIT, false),
            maxRpm = prefs.getInt(KEY_MAX_RPM, 8000),
            redlineRpm = prefs.getInt(KEY_REDLINE_RPM, 6500),
            maxSpeedKmh = prefs.getInt(KEY_MAX_SPEED, 260),
            keepScreenOn = prefs.getBoolean(KEY_KEEP_SCREEN_ON, true),
            autoReconnect = prefs.getBoolean(KEY_AUTO_RECONNECT, false),
            lastDeviceAddress = prefs.getString(KEY_LAST_ADDRESS, null),
            lastDeviceName = prefs.getString(KEY_LAST_NAME, null),
            engineDisplacementLiters = prefs.getFloat(KEY_ENGINE_DISPLACEMENT, 1.2f),
            fuelType = fuelType,
            volumetricEfficiencyPercent = prefs.getInt(KEY_VE_PERCENT, 80),
            tankCapacityLiters = prefs.getFloat(KEY_TANK_CAPACITY, 42f),
            virtualFuelRemainingLiters = virtualFuel,
        )
    }

    fun save(settings: DashboardSettings) {
        val editor = prefs.edit()
            .putBoolean(KEY_USE_MPH, settings.useMph)
            .putBoolean(KEY_USE_FAHRENHEIT, settings.useFahrenheit)
            .putInt(KEY_MAX_RPM, settings.maxRpm)
            .putInt(KEY_REDLINE_RPM, settings.redlineRpm)
            .putInt(KEY_MAX_SPEED, settings.maxSpeedKmh)
            .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            .putBoolean(KEY_AUTO_RECONNECT, settings.autoReconnect)
            .putString(KEY_LAST_ADDRESS, settings.lastDeviceAddress)
            .putString(KEY_LAST_NAME, settings.lastDeviceName)
            .putFloat(KEY_ENGINE_DISPLACEMENT, settings.engineDisplacementLiters)
            .putString(KEY_FUEL_TYPE, settings.fuelType.name)
            .putInt(KEY_VE_PERCENT, settings.volumetricEfficiencyPercent)
            .putFloat(KEY_TANK_CAPACITY, settings.tankCapacityLiters)

        if (settings.virtualFuelRemainingLiters != null) {
            editor.putFloat(KEY_VIRTUAL_FUEL_LITERS, settings.virtualFuelRemainingLiters)
        } else {
            editor.remove(KEY_VIRTUAL_FUEL_LITERS)
        }
        editor.apply()
    }

    companion object {
        private const val KEY_USE_MPH = "use_mph"
        private const val KEY_USE_FAHRENHEIT = "use_fahrenheit"
        private const val KEY_MAX_RPM = "max_rpm"
        private const val KEY_REDLINE_RPM = "redline_rpm"
        private const val KEY_MAX_SPEED = "max_speed_kmh"
        private const val KEY_KEEP_SCREEN_ON = "keep_screen_on"
        private const val KEY_AUTO_RECONNECT = "auto_reconnect"
        private const val KEY_LAST_ADDRESS = "last_device_address"
        private const val KEY_LAST_NAME = "last_device_name"
        private const val KEY_ENGINE_DISPLACEMENT = "engine_displacement_liters"
        private const val KEY_FUEL_TYPE = "fuel_type"
        private const val KEY_VE_PERCENT = "ve_percent"
        private const val KEY_TANK_CAPACITY = "tank_capacity_liters"
        private const val KEY_VIRTUAL_FUEL_LITERS = "virtual_fuel_remaining_liters"
    }
}
