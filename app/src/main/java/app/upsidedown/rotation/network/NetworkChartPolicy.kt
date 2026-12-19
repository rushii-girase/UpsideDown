package app.upsidedown.rotation.network

import kotlin.math.abs
import kotlin.math.max

object NetworkChartPolicy {
    private const val HOUR_MS = 60L * 60L * 1000L
    private const val DAY_MS = 24L * HOUR_MS
    private const val BYTES_PER_MB = 1024.0 * 1024.0
    private const val BYTES_PER_KB = 1024.0

    fun bucketIntervalMs(startMs: Long, endMs: Long): Long {
        val span = max(0L, endMs - startMs)
        return when {
            span <= 2L * DAY_MS -> HOUR_MS
            span <= 14L * DAY_MS -> DAY_MS
            else -> DAY_MS
        }
    }

    fun buildPoints(
        samples: List<NetworkSample>,
        metric: NetworkChartMetric,
        startMs: Long,
        endMs: Long
    ): List<NetworkChartPoint> {
        if (samples.isEmpty() || endMs <= startMs) return emptyList()
        val interval = bucketIntervalMs(startMs, endMs)
        val filtered = samples.filter { it.timestampMs in startMs..endMs }.sortedBy { it.timestampMs }
        if (filtered.isEmpty()) return emptyList()

        val buckets = sortedMapOf<Long, MutableList<NetworkSample>>()
        for (s in filtered) {
            val key = (s.timestampMs / interval) * interval
            buckets.getOrPut(key) { ArrayList() }.add(s)
        }

        val points = ArrayList<NetworkChartPoint>(buckets.size)
        for ((bucketTs, list) in buckets) {
            val point = when (metric) {
                NetworkChartMetric.TOTAL -> {
                    val rx = list.sumOf { max(0L, it.rxBytesDelta) } / BYTES_PER_MB
                    val tx = list.sumOf { max(0L, it.txBytesDelta) } / BYTES_PER_MB
                    NetworkChartPoint(bucketTs, rx + tx, tx)
                }
                NetworkChartMetric.MOBILE -> {
                    val total = list.filter { it.transportType == TransportType.MOBILE }
                        .sumOf { max(0L, it.rxBytesDelta) + max(0L, it.txBytesDelta) } / BYTES_PER_MB
                    val tx = list.filter { it.transportType == TransportType.MOBILE }
                        .sumOf { max(0L, it.txBytesDelta) } / BYTES_PER_MB
                    NetworkChartPoint(bucketTs, total, tx)
                }
                NetworkChartMetric.WIFI -> {
                    val total = list.filter { it.transportType == TransportType.WIFI }
                        .sumOf { max(0L, it.rxBytesDelta) + max(0L, it.txBytesDelta) } / BYTES_PER_MB
                    val tx = list.filter { it.transportType == TransportType.WIFI }
                        .sumOf { max(0L, it.txBytesDelta) } / BYTES_PER_MB
                    NetworkChartPoint(bucketTs, total, tx)
                }
                NetworkChartMetric.HOTSPOT -> {
                    val total = list.filter { it.hotspotActive }
                        .sumOf { max(0L, it.rxBytesDelta) + max(0L, it.txBytesDelta) } / BYTES_PER_MB
                    NetworkChartPoint(bucketTs, total, null)
                }
                NetworkChartMetric.SPEED -> {
                    val avgRx = list.map { max(0L, it.rxSpeedBps) }.average() / BYTES_PER_KB
                    val avgTx = list.map { max(0L, it.txSpeedBps) }.average() / BYTES_PER_KB
                    NetworkChartPoint(bucketTs, avgRx, avgTx)
                }
            }
            points.add(point)
        }
        return downsample(points, maxPoints = 120)
    }

    fun downsample(points: List<NetworkChartPoint>, maxPoints: Int): List<NetworkChartPoint> {
        if (points.size <= maxPoints || maxPoints < 2) return points
        val out = ArrayList<NetworkChartPoint>(maxPoints)
        val step = (points.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = (i * step).toInt().coerceIn(0, points.lastIndex)
            out.add(points[idx])
        }
        return out
    }

    fun yBounds(points: List<NetworkChartPoint>): Pair<Double, Double> {
        if (points.isEmpty()) return 0.0 to 1.0
        var maxVal = 0.0
        for (p in points) {
            if (p.primaryValue > maxVal) maxVal = p.primaryValue
            val sec = p.secondaryValue
            if (sec != null && sec > maxVal) maxVal = sec
        }
        val top = if (maxVal <= 0.0) 1.0 else maxVal * 1.15
        return 0.0 to top
    }

    fun findNearestIndex(points: List<NetworkChartPoint>, targetTimestampMs: Long): Int {
        if (points.isEmpty()) return -1
        var bestIdx = 0
        var bestDist = Long.MAX_VALUE
        for (i in points.indices) {
            val dist = abs(points[i].timestampMs - targetTimestampMs)
            if (dist < bestDist) {
                bestDist = dist
                bestIdx = i
            }
        }
        return bestIdx
    }
}
