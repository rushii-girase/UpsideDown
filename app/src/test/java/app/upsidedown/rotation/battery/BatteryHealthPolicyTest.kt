package app.upsidedown.rotation.battery

import android.os.BatteryManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryHealthPolicyTest {

    @Test
    fun mapsHealthConstantsToReadableLabels() {
        assertEquals("Good", BatteryHealthPolicy.healthLabel(BatteryManager.BATTERY_HEALTH_GOOD))
        assertEquals("Overheat", BatteryHealthPolicy.healthLabel(BatteryManager.BATTERY_HEALTH_OVERHEAT))
        assertEquals("Cold", BatteryHealthPolicy.healthLabel(BatteryManager.BATTERY_HEALTH_COLD))
        assertEquals("Unknown", BatteryHealthPolicy.healthLabel(BatteryManager.BATTERY_HEALTH_UNKNOWN))
    }

    @Test
    fun normalizesMicroampsAndMilliampsAndRejectsZero() {
        assertEquals(1850, BatteryHealthPolicy.normalizeCurrentMa(1_850_000))
        assertEquals(1500, BatteryHealthPolicy.normalizeCurrentMa(-1_500_000))
        assertEquals(420, BatteryHealthPolicy.normalizeCurrentMa(420))
        assertNull(BatteryHealthPolicy.normalizeCurrentMa(0))
    }

    @Test
    fun estimatesWattageAndFormatsVoltage() {
        assertEquals(4000, BatteryHealthPolicy.normalizeVoltageMv(4))
        assertEquals(4280, BatteryHealthPolicy.normalizeVoltageMv(4280))
        assertEquals(4280, BatteryHealthPolicy.normalizeVoltageMv(4_280_000))
        assertEquals(0, BatteryHealthPolicy.normalizeVoltageMv(0))
        assertEquals("9.0 W", BatteryHealthPolicy.estimateWattage(2000, 4500))
        assertNull(BatteryHealthPolicy.estimateWattage(null, 4500))
        assertNull(BatteryHealthPolicy.estimateWattage(1000, 0))
        assertEquals("4.28 V", BatteryHealthPolicy.formatVoltage(4280))
        assertNull(BatteryHealthPolicy.formatVoltage(0))
    }

    @Test
    fun formatsPluggedSource() {
        assertEquals("AC charger", BatteryHealthPolicy.pluggedLabel(BatteryManager.BATTERY_PLUGGED_AC))
        assertEquals("USB", BatteryHealthPolicy.pluggedLabel(BatteryManager.BATTERY_PLUGGED_USB))
        assertEquals("Wireless", BatteryHealthPolicy.pluggedLabel(BatteryManager.BATTERY_PLUGGED_WIRELESS))
        assertEquals("Battery", BatteryHealthPolicy.pluggedLabel(0))
    }

    @Test
    fun formatsDeviceModelWithoutDuplicateManufacturer() {
        assertEquals("Realme RMX3085", BatteryHealthPolicy.formatDeviceModel("realme", "RMX3085"))
        assertEquals("Pixel 8", BatteryHealthPolicy.formatDeviceModel("Google", "Pixel 8".let { "Google $it" }).removePrefix("Google "))
        assertEquals("RMX3085", BatteryHealthPolicy.formatDeviceModel("", "RMX3085"))
    }

    @Test
    fun computesChargeSpeedAndTimeToFullFallback() {
        assertEquals("Fast", BatteryHealthPolicy.chargingSpeedLabel(18.4))
        assertEquals("Rapid", BatteryHealthPolicy.chargingSpeedLabel(10.0))
        assertEquals("Normal", BatteryHealthPolicy.chargingSpeedLabel(6.0))
        assertEquals("Slow", BatteryHealthPolicy.chargingSpeedLabel(2.5))
        assertNull(BatteryHealthPolicy.chargingSpeedLabel(null))

        val etaMin = BatteryHealthPolicy.estimateChargeMinutesToFull(64, 1800, 5000)
        // remaining 1800mAh / 1800mA * 1.12 * 60 = 67 min
        assertEquals(67L, etaMin)
        assertNull(BatteryHealthPolicy.estimateChargeMinutesToFull(100, 1800, 5000))
        assertNull(BatteryHealthPolicy.estimateChargeMinutesToFull(50, 20, 5000))
    }
}
