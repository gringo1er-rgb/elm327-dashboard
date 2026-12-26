package com.elm327.dashboard.data

import android.content.Context
import com.elm327.dashboard.obd.DashboardSettings

class SettingsStorage(context: Context) {
    private val prefs = context.getSharedPreferences("elm327_dashboard_prefs", Context.MODE_PRIVATE)

    fun load(): DashboardSettings {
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
        )
    }

    fun save(settings: DashboardSettings) {
        prefs.edit()
            .putBoolean(KEY_USE_MPH, settings.useMph)
            .putBoolean(KEY_USE_FAHRENHEIT, settings.useFahrenheit)
            .putInt(KEY_MAX_RPM, settings.maxRpm)
            .putInt(KEY_REDLINE_RPM, settings.redlineRpm)
            .putInt(KEY_MAX_SPEED, settings.maxSpeedKmh)
            .putBoolean(KEY_KEEP_SCREEN_ON, settings.keepScreenOn)
            .putBoolean(KEY_AUTO_RECONNECT, settings.autoReconnect)
            .putString(KEY_LAST_ADDRESS, settings.lastDeviceAddress)
            .putString(KEY_LAST_NAME, settings.lastDeviceName)
            .apply()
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
    }
}
