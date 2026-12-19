package app.upsidedown.rotation.battery

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryAnalyticsPolicyTest {

    @Test
    fun emptyInputReturnsZeroSummary() {
        val summary = BatteryAnalyticsPolicy.summarize(emptyList())
        assertEquals(0, summary.totalSamples)
        assertEquals(0, summary.chargeSessions)
        assertNull(summary.avgChargeDurationMinutes)
        assertNull(summary.avgDischargeRatePctPerHr)
        assertNull(summary.maxTempTenthsC)
    }

    @Test
    fun computesChargeSessionDischargeRateAndMaxTemp() {
        val base = 1_000_000L
        val samples = listOf(
            BatterySample(base, 80, 300, 4000, 300, 1.2, false, 0),
            BatterySample(base + 30 * 60_000L, 70, 350, 3900, 340, 1.4, false, 0),
            BatterySample(base + 31 * 60_000L, 70, 2000, 4300, 380, 8.6, true, 1),
            BatterySample(base + 61 * 60_000L, 90, 1800, 4350, 360, 7.8, true, 1)
        )
        val summary = BatteryAnalyticsPolicy.summarize(samples)
        assertEquals(4, summary.totalSamples)
        assertEquals(1, summary.chargeSessions)
        assertEquals(30L, summary.avgChargeDurationMinutes)
        assertEquals(380, summary.maxTempTenthsC)
        assertEquals(20.0, summary.avgDischargeRatePctPerHr ?: 0.0, 0.5)
        assertEquals(1, summary.topUps)
    }

    @Test
    fun exportsCleanCsvWithHeader() {
        val sample = BatterySample(1234L, 85, 1500, 4200, 315, 6.3, true, 1)
        val csv = BatteryAnalyticsPolicy.toCsv(listOf(sample))
        assertTrue(csv.startsWith("timestamp_ms,level_percent,current_ma,voltage_mv,temp_c,wattage_w,is_charging,plugged_type\n"))
        assertTrue(csv.contains("1234,85,1500,4200,31.5,6.30,1,1"))
    }
}
