package app.upsidedown.rotation.standby

import app.upsidedown.rotation.R

enum class StandByAccent(val hex: String, val labelRes: Int) {
    TEAL("#2D8F99", R.string.standby_accent_teal),
    AMBER("#E5A93C", R.string.standby_accent_amber),
    ICE_BLUE("#6CB4EE", R.string.standby_accent_ice_blue),
    SAGE("#7FB069", R.string.standby_accent_sage),
    CORAL("#E07A5F", R.string.standby_accent_coral),
    SIGNAL("#FF4D2D", R.string.standby_accent_signal),
    SOFT_WHITE("#E8ECEC", R.string.standby_accent_soft_white);

    companion object {
        const val NIGHT_RED_HEX = "#C94A3F"
        const val NIGHT_RED_MUTED_HEX = "#6E241E"

        fun fromNameOrDefault(name: String?): StandByAccent =
            values().firstOrNull { it.name == name } ?: TEAL
    }
}

enum class StandByClockStyle(val labelRes: Int) {
    DIGITAL(R.string.standby_clock_digital),
    STACKED(R.string.standby_clock_stacked),
    FLIP(R.string.standby_clock_flip),
    ANALOG(R.string.standby_clock_analog);

    companion object {
        fun fromNameOrDefault(name: String?): StandByClockStyle =
            values().firstOrNull { it.name == name } ?: DIGITAL
    }
}

data class StandByPreferences(
    val enabled: Boolean = false,
    val accent: StandByAccent = StandByAccent.TEAL,
    val clockStyle: StandByClockStyle = StandByClockStyle.STACKED,
    val showCalendar: Boolean = true,
    val showDayYearProgress: Boolean = true,
    val showBatteryAndAlarm: Boolean = true,
    val deskNote: String = "",
    val nightRedMode: Boolean = false,
    val pixelShiftEnabled: Boolean = true
) {
    fun effectiveAccentHex(nightRedActive: Boolean = nightRedMode): String =
        if (nightRedActive) StandByAccent.NIGHT_RED_HEX else accent.hex

    companion object {
        const val MAX_DESK_NOTE_LENGTH = 60
    }
}
