package app.upsidedown.rotation.battery

import android.content.SharedPreferences

class BatteryPreferencesStore(private val prefs: SharedPreferences) {
    fun load(): BatteryPreferences = BatteryPreferences(
        loggingEnabled = prefs.getBoolean(KEY_LOGGING_ENABLED, false),
        autoMode = prefs.getBoolean(KEY_AUTO_MODE, false),
        hudEnabled = prefs.getBoolean(KEY_HUD_ENABLED, false),
        hudPosition = HudPosition.fromNameOrDefault(prefs.getString(KEY_HUD_POSITION, null)),
        hudOrientation = HudOrientation.fromNameOrDefault(prefs.getString(KEY_HUD_ORIENTATION, null))
    )

    fun save(value: BatteryPreferences) {
        prefs.edit()
            .putBoolean(KEY_LOGGING_ENABLED, value.loggingEnabled)
            .putBoolean(KEY_AUTO_MODE, value.autoMode)
            .putBoolean(KEY_HUD_ENABLED, value.hudEnabled)
            .putString(KEY_HUD_POSITION, value.hudPosition.name)
            .putString(KEY_HUD_ORIENTATION, value.hudOrientation.name)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "battery_preferences"
        private const val KEY_LOGGING_ENABLED = "logging_enabled"
        private const val KEY_AUTO_MODE = "auto_mode"
        private const val KEY_HUD_ENABLED = "hud_enabled"
        private const val KEY_HUD_POSITION = "hud_position"
        private const val KEY_HUD_ORIENTATION = "hud_orientation"
    }
}
