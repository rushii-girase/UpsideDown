package app.upsidedown.rotation.standby

import android.content.SharedPreferences

interface StandByPreferencesStore {
    fun load(): StandByPreferences
    fun save(preferences: StandByPreferences)
}

class SharedPreferencesStandByPreferencesStore(
    private val sharedPreferences: SharedPreferences
) : StandByPreferencesStore {

    override fun load(): StandByPreferences = StandByPreferences(
        enabled = sharedPreferences.getBoolean(KEY_ENABLED, false),
        accent = StandByAccent.fromNameOrDefault(sharedPreferences.getString(KEY_ACCENT, null)),
        clockStyle = StandByClockStyle.fromNameOrDefault(
            sharedPreferences.getString(KEY_CLOCK_STYLE, null)
        ),
        showCalendar = sharedPreferences.getBoolean(KEY_SHOW_CALENDAR, true),
        showDayYearProgress = sharedPreferences.getBoolean(KEY_SHOW_DAY_YEAR_PROGRESS, true),
        showBatteryAndAlarm = sharedPreferences.getBoolean(KEY_SHOW_BATTERY_AND_ALARM, true),
        deskNote = sharedPreferences.getString(KEY_DESK_NOTE, "").orEmpty()
            .take(StandByPreferences.MAX_DESK_NOTE_LENGTH),
        nightRedMode = sharedPreferences.getBoolean(KEY_NIGHT_RED_MODE, false),
        pixelShiftEnabled = sharedPreferences.getBoolean(KEY_PIXEL_SHIFT_ENABLED, true)
    )

    override fun save(preferences: StandByPreferences) {
        sharedPreferences.edit()
            .putBoolean(KEY_ENABLED, preferences.enabled)
            .putString(KEY_ACCENT, preferences.accent.name)
            .putString(KEY_CLOCK_STYLE, preferences.clockStyle.name)
            .putBoolean(KEY_SHOW_CALENDAR, preferences.showCalendar)
            .putBoolean(KEY_SHOW_DAY_YEAR_PROGRESS, preferences.showDayYearProgress)
            .putBoolean(KEY_SHOW_BATTERY_AND_ALARM, preferences.showBatteryAndAlarm)
            .putString(KEY_DESK_NOTE, preferences.deskNote.trim().take(StandByPreferences.MAX_DESK_NOTE_LENGTH))
            .putBoolean(KEY_NIGHT_RED_MODE, preferences.nightRedMode)
            .putBoolean(KEY_PIXEL_SHIFT_ENABLED, preferences.pixelShiftEnabled)
            .apply()
    }

    companion object {
        const val PREFS_NAME = "standby_preferences"
        private const val KEY_ENABLED = "enabled"
        private const val KEY_ACCENT = "accent"
        private const val KEY_CLOCK_STYLE = "clock_style"
        private const val KEY_SHOW_CALENDAR = "show_calendar"
        private const val KEY_SHOW_DAY_YEAR_PROGRESS = "show_day_year_progress"
        private const val KEY_SHOW_BATTERY_AND_ALARM = "show_battery_and_alarm"
        private const val KEY_DESK_NOTE = "desk_note"
        private const val KEY_NIGHT_RED_MODE = "night_red_mode"
        private const val KEY_PIXEL_SHIFT_ENABLED = "pixel_shift_enabled"
    }
}
