package app.upsidedown.rotation.standby

import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class StandByBatteryFormatterTest {

    @Test
    fun formatsValidTemperatureAndRejectsInvalidValues() {
        assertEquals("31.2°C", StandByBatteryFormatter.formatTemperatureCelsius(312))
        assertNull(StandByBatteryFormatter.formatTemperatureCelsius(0))
        assertNull(StandByBatteryFormatter.formatTemperatureCelsius(-5))
    }

    @Test
    fun mapsPluggedTypes() {
        assertEquals("AC", StandByBatteryFormatter.pluggedLabel(BatteryManager.BATTERY_PLUGGED_AC))
        assertEquals("USB", StandByBatteryFormatter.pluggedLabel(BatteryManager.BATTERY_PLUGGED_USB))
        assertEquals("Wireless", StandByBatteryFormatter.pluggedLabel(BatteryManager.BATTERY_PLUGGED_WIRELESS))
        assertNull(StandByBatteryFormatter.pluggedLabel(0))
    }
}
