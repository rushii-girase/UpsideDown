package app.upsidedown.rotation.battery

import android.view.Gravity

data class BatterySample(
    val timestampMs: Long,
    val levelPercent: Int,
    val currentMa: Int?,
    val voltageMv: Int,
    val tempTenthsC: Int,
    val wattageWatts: Double?,
    val isCharging: Boolean,
    val pluggedType: Int
)

enum class ChartRange(val label: String, val durationMs: Long) {
    H24("24h", 24L * 60L * 60L * 1000L),
    D7("7d", 7L * 24L * 60L * 60L * 1000L),
    D14("14d", 14L * 24L * 60L * 60L * 1000L),
    M1("1mo", 30L * 24L * 60L * 60L * 1000L),
    M3("3mo", 90L * 24L * 60L * 60L * 1000L)
}

enum class ChartMetric(val label: String, val unit: String) {
    LEVEL("Level", "%"),
    POWER("Power", "W"),
    CURRENT("Current", "mA"),
    VOLTAGE("Voltage", "V"),
    TEMP("Temp", "°C")
}

enum class HudPosition(val gravity: Int, val label: String) {
    TOP_LEFT(Gravity.TOP or Gravity.START, "Top Left"),
    TOP_CENTER(Gravity.TOP or Gravity.CENTER_HORIZONTAL, "Top Center"),
    TOP_RIGHT(Gravity.TOP or Gravity.END, "Top Right"),
    MIDDLE_LEFT(Gravity.CENTER_VERTICAL or Gravity.START, "Middle Left"),
    MIDDLE_CENTER(Gravity.CENTER, "Center"),
    MIDDLE_RIGHT(Gravity.CENTER_VERTICAL or Gravity.END, "Middle Right"),
    BOTTOM_LEFT(Gravity.BOTTOM or Gravity.START, "Bottom Left"),
    BOTTOM_CENTER(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, "Bottom Center"),
    BOTTOM_RIGHT(Gravity.BOTTOM or Gravity.END, "Bottom Right");

    companion object {
        fun fromNameOrDefault(name: String?): HudPosition =
            values().firstOrNull { it.name == name } ?: TOP_RIGHT
    }
}

enum class HudOrientation {
    HORIZONTAL,
    VERTICAL;

    companion object {
        fun fromNameOrDefault(name: String?): HudOrientation =
            values().firstOrNull { it.name == name } ?: HORIZONTAL
    }
}

data class BatteryPreferences(
    val loggingEnabled: Boolean = false,
    val autoMode: Boolean = false,
    val hudEnabled: Boolean = false,
    val hudPosition: HudPosition = HudPosition.TOP_RIGHT,
    val hudOrientation: HudOrientation = HudOrientation.HORIZONTAL
)
