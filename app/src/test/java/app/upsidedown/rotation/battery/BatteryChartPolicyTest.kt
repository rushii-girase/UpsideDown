package app.upsidedown.rotation.battery

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryChartPolicyTest {

    @Test
    fun downsamplesLargeSeriesToCap() {
        val samples = (0 until 500).map {
            BatterySample(it * 1000L, it % 100, 500, 4000, 300, 2.0, false, 0)
        }
        val out = BatteryChartPolicy.downsample(samples, maxPoints = 100)
        assertEquals(100, out.size)
        assertEquals(samples.first().timestampMs, out.first().timestampMs)
        assertEquals(samples.last().timestampMs, out.last().timestampMs)
    }

    @Test
    fun mapsMetricValuesAndClampsScrubIndex() {
        val s = BatterySample(1000L, 72, 1200, 4150, 325, 4.98, true, 1)
        assertEquals(72f, BatteryChartPolicy.metricValue(s, ChartMetric.LEVEL), 0.001f)
        assertEquals(4.98f, BatteryChartPolicy.metricValue(s, ChartMetric.POWER), 0.001f)
        assertEquals(1200f, BatteryChartPolicy.metricValue(s, ChartMetric.CURRENT), 0.001f)
        assertEquals(4.15f, BatteryChartPolicy.metricValue(s, ChartMetric.VOLTAGE), 0.001f)
        assertEquals(32.5f, BatteryChartPolicy.metricValue(s, ChartMetric.TEMP), 0.001f)
        assertEquals(0, BatteryChartPolicy.nearestIndexForFraction(10, -0.5f))
        assertEquals(9, BatteryChartPolicy.nearestIndexForFraction(10, 1.5f))
        assertEquals(4, BatteryChartPolicy.nearestIndexForFraction(9, 0.5f))
    }
}
