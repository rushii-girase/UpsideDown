package app.upsidedown.rotation.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkChartPolicyTest {

    @Test
    fun bucketIntervalMs_usesHourlyForShortRangesAndDailyForLongRanges() {
        val hour = 60L * 60L * 1000L
        val day = 24L * hour
        assertEquals(hour, NetworkChartPolicy.bucketIntervalMs(0L, day))
        assertEquals(hour, NetworkChartPolicy.bucketIntervalMs(0L, 2L * day))
        assertEquals(day, NetworkChartPolicy.bucketIntervalMs(0L, 7L * day))
        assertEquals(day, NetworkChartPolicy.bucketIntervalMs(0L, 30L * day))
    }

    @Test
    fun buildPoints_aggregatesBucketsAndFiltersByMetric() {
        val hour = 60L * 60L * 1000L
        val mb = 1024L * 1024L
        val samples = listOf(
            NetworkSample(1000L, TransportType.MOBILE, 2L * mb, 1L * mb, 1024L, 512L, 3L * mb, 0L, true),
            NetworkSample(2000L, TransportType.WIFI, 4L * mb, 0L, 2048L, 0L, 3L * mb, 4L * mb, false),
            NetworkSample(hour + 1000L, TransportType.MOBILE, 1L * mb, 0L, 1024L, 0L, 4L * mb, 4L * mb, false)
        )
        val mobile = NetworkChartPolicy.buildPoints(samples, NetworkChartMetric.MOBILE, 0L, 2L * hour)
        assertEquals(2, mobile.size)
        assertEquals(3.0, mobile[0].primaryValue, 0.01)
        assertEquals(1.0, mobile[1].primaryValue, 0.01)

        val hotspot = NetworkChartPolicy.buildPoints(samples, NetworkChartMetric.HOTSPOT, 0L, 2L * hour)
        assertEquals(3.0, hotspot[0].primaryValue, 0.01)
        assertEquals(0.0, hotspot[1].primaryValue, 0.01)
    }

    @Test
    fun downsample_capsPointCount() {
        val pts = (0 until 200).map { NetworkChartPoint(it.toLong() * 1000L, it.toDouble()) }
        val down = NetworkChartPolicy.downsample(pts, 50)
        assertEquals(50, down.size)
        assertEquals(0L, down.first().timestampMs)
        assertEquals(199_000L, down.last().timestampMs)
    }

    @Test
    fun findNearestIndex_returnsClosestPoint() {
        val pts = listOf(
            NetworkChartPoint(1000L, 1.0),
            NetworkChartPoint(5000L, 2.0),
            NetworkChartPoint(9000L, 3.0)
        )
        assertEquals(0, NetworkChartPolicy.findNearestIndex(pts, 1200L))
        assertEquals(1, NetworkChartPolicy.findNearestIndex(pts, 4800L))
        assertEquals(2, NetworkChartPolicy.findNearestIndex(pts, 8500L))
        assertTrue(NetworkChartPolicy.findNearestIndex(emptyList(), 1000L) == -1)
    }
}
