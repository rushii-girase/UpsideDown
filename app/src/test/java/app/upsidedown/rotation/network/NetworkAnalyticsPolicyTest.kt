package app.upsidedown.rotation.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkAnalyticsPolicyTest {

    @Test
    fun computeRangeAnalytics_calculatesTotalAverageAndPeak() {
        val dayMs = 24L * 60L * 60L * 1000L
        val base = 10L * dayMs
        val samples = listOf(
            NetworkSample(base + 1000L, TransportType.WIFI, 100L, 50L, 10L, 5L, 0L, 150L, false),
            NetworkSample(base + 2000L, TransportType.WIFI, 200L, 50L, 20L, 5L, 0L, 400L, false),
            NetworkSample(base + dayMs + 1000L, TransportType.MOBILE, 100L, 100L, 10L, 10L, 200L, 400L, false)
        )
        val stats = NetworkAnalyticsPolicy.computeRangeAnalytics(samples, base, base + 2 * dayMs)
        assertEquals(600L, stats.totalBytes)
        assertEquals(400L, stats.peakDayBytes)
        assertEquals(300L, stats.avgPerDayBytes)
        assertEquals(2, stats.dayCount)
    }

    @Test
    fun computeHotspotSummary_sumsDurationAndBytes() {
        val sessions = listOf(
            HotspotSession(1L, 0L, 60_000L, 60_000L, 1_000L, "Laptop"),
            HotspotSession(2L, 120_000L, 240_000L, 120_000L, 2_500L, "Phone")
        )
        val summary = NetworkAnalyticsPolicy.computeHotspotSummary(sessions)
        assertEquals(2, summary.sessionCount)
        assertEquals(180_000L, summary.totalDurationMs)
        assertEquals(3_500L, summary.totalBytes)
    }

    @Test
    fun buildHotspotCsv_escapesQuotesInTags() {
        val sessions = listOf(
            HotspotSession(1L, 0L, 60_000L, 60_000L, 500L, "Bob's \"Pro\" Laptop")
        )
        val csv = NetworkAnalyticsPolicy.buildHotspotCsv(sessions)
        assertTrue(csv.startsWith("start_iso,end_iso,duration_ms,bytes_used,device_tag"))
        assertTrue(csv.contains("\"Bob's \"\"Pro\"\" Laptop\""))
    }
}
