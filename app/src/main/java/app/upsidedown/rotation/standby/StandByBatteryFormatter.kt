package app.upsidedown.rotation.standby

import android.os.BatteryManager
import java.util.Locale

object StandByBatteryFormatter {
    fun formatTemperatureCelsius(tenthsCelsius: Int): String? {
        if (tenthsCelsius <= 0) return null
        return String.format(Locale.US, "%.1f°C", tenthsCelsius / 10f)
    }

    fun pluggedLabel(pluggedExtra: Int): String? = when (pluggedExtra) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
        else -> null
    }
}
