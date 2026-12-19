package app.upsidedown.rotation.network

import android.content.SharedPreferences
import app.upsidedown.rotation.battery.HudOrientation
import app.upsidedown.rotation.battery.HudPosition

class NetworkPreferencesStore(private val prefs: SharedPreferences) {
    fun load(): NetworkPreferences = NetworkPreferences(
        loggingEnabled = prefs.getBoolean(KEY_LOGGING_ENABLED, false),
        hudEnabled = prefs.getBoolean(KEY_HUD_ENABLED, false),
        hudPosition = HudPosition.fromNameOrDefault(prefs.getString(KEY_HUD_POSITION, null)),
        hudOrientation = HudOrientation.fromNameOrDefault(prefs.getString(KEY_HUD_ORIENTATION, null))
    )

    fun save(value: NetworkPreferences) {
        prefs.edit()
            .putBoolean(KEY_LOGGING_ENABLED, value.loggingEnabled)
            .putBoolean(KEY_HUD_ENABLED, value.hudEnabled)
            .putString(KEY_HUD_POSITION, value.hudPosition.name)
            .putString(KEY_HUD_ORIENTATION, value.hudOrientation.name)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "network_preferences"
        private const val KEY_LOGGING_ENABLED = "logging_enabled"
        private const val KEY_HUD_ENABLED = "hud_enabled"
        private const val KEY_HUD_POSITION = "hud_position"
        private const val KEY_HUD_ORIENTATION = "hud_orientation"
    }
}
