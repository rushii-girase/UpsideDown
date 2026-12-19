package app.upsidedown.rotation.network

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max

object NetworkAnalyticsPolicy {
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun computeRangeAnalytics(
        samples: List<NetworkSample>,
        startMs: Long,
        endMs: Long
    ): NetworkRangeAnalytics {
        if (samples.isEmpty()) {
            val days = max(1, (((endMs - startMs) / DAY_MS) + 1L).toInt())
            return NetworkRangeAnalytics(0L, 0L, 0L, days)
        }
        val dailyTotals = HashMap<Long, Long>()
        var total = 0L
        for (sample in samples) {
            if (sample.timestampMs < startMs || sample.timestampMs > endMs) continue
            val delta = max(0L, sample.rxBytesDelta) + max(0L, sample.txBytesDelta)
            total += delta
            val bucket = sample.timestampMs / DAY_MS
            dailyTotals[bucket] = (dailyTotals[bucket] ?: 0L) + delta
        }
        val dayCount = max(1, dailyTotals.size)
        val peak = dailyTotals.values.maxOrNull() ?: 0L
        return NetworkRangeAnalytics(
            totalBytes = total,
            avgPerDayBytes = total / dayCount,
            peakDayBytes = peak,
            dayCount = dayCount
        )
    }

    fun computeHotspotSummary(sessions: List<HotspotSession>): HotspotSummaryAnalytics {
        var duration = 0L
        var bytes = 0L
        for (session in sessions) {
            duration += max(0L, session.durationMs)
            bytes += max(0L, session.bytesUsed)
        }
        return HotspotSummaryAnalytics(
            sessionCount = sessions.size,
            totalDurationMs = duration,
            totalBytes = bytes
        )
    }

    fun buildSamplesCsv(samples: List<NetworkSample>): String {
        val sb = StringBuilder()
        sb.appendLine("timestamp_iso,timestamp_ms,transport,rx_bytes_delta,tx_bytes_delta,rx_bps,tx_bps,hotspot_active")
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        for (s in samples) {
            sb.append(fmt.format(Date(s.timestampMs))).append(',')
                .append(s.timestampMs).append(',')
                .append(s.transportType.label).append(',')
                .append(s.rxBytesDelta).append(',')
                .append(s.txBytesDelta).append(',')
                .append(s.rxSpeedBps).append(',')
                .append(s.txSpeedBps).append(',')
                .append(s.hotspotActive)
                .append('\n')
        }
        return sb.toString()
    }

    fun buildHotspotCsv(sessions: List<HotspotSession>): String {
        val sb = StringBuilder()
        sb.appendLine("start_iso,end_iso,duration_ms,bytes_used,device_tag")
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        for (s in sessions) {
            val escapedTag = s.deviceTag.replace("\"", "\"\"")
            sb.append(fmt.format(Date(s.startMs))).append(',')
                .append(s.endMs?.let { fmt.format(Date(it)) } ?: "").append(',')
                .append(s.durationMs).append(',')
                .append(s.bytesUsed).append(',')
                .append('"').append(escapedTag).append('"')
                .append('\n')
        }
        return sb.toString()
    }
}
