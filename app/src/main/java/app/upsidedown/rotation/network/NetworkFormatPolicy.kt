package app.upsidedown.rotation.network

import java.util.Locale

object NetworkFormatPolicy {
    private const val KB = 1024.0
    private const val MB = KB * 1024.0
    private const val GB = MB * 1024.0

    /**
     * Guards against TrafficStats.UNSUPPORTED (-1L) and interface counter resets.
     */
    fun safeDelta(previousBytes: Long, currentBytes: Long): Long {
        if (previousBytes < 0L || currentBytes < 0L) return 0L
        val delta = currentBytes - previousBytes
        return if (delta > 0L) delta else 0L
    }

    fun speedBytesPerSec(deltaBytes: Long, elapsedMs: Long): Long {
        if (deltaBytes <= 0L || elapsedMs <= 0L) return 0L
        return (deltaBytes * 1000L) / elapsedMs
    }

    fun formatSpeed(bytesPerSec: Long): String {
        val safe = if (bytesPerSec < 0L) 0L else bytesPerSec
        return when {
            safe >= MB.toLong() -> String.format(Locale.US, "%.1f MB/s", safe / MB)
            safe >= KB.toLong() -> String.format(Locale.US, "%.1f KB/s", safe / KB)
            else -> "$safe B/s"
        }
    }

    fun formatSpeedCompact(bytesPerSec: Long): String {
        val safe = if (bytesPerSec < 0L) 0L else bytesPerSec
        return when {
            safe >= MB.toLong() -> String.format(Locale.US, "%.1fM", safe / MB)
            safe >= KB.toLong() -> String.format(Locale.US, "%.0fK", safe / KB)
            else -> "${safe}B"
        }
    }

    fun formatBytes(bytes: Long): String {
        val safe = if (bytes < 0L) 0L else bytes
        return when {
            safe >= GB.toLong() -> String.format(Locale.US, "%.2f GB", safe / GB)
            safe >= MB.toLong() -> String.format(Locale.US, "%.1f MB", safe / MB)
            safe >= KB.toLong() -> String.format(Locale.US, "%.1f KB", safe / KB)
            else -> "$safe B"
        }
    }

    fun formatDuration(durationMs: Long): String {
        val safeSeconds = (if (durationMs < 0L) 0L else durationMs) / 1000L
        val hours = safeSeconds / 3600L
        val minutes = (safeSeconds % 3600L) / 60L
        val seconds = safeSeconds % 60L
        return when {
            hours > 0L -> "${hours}h ${minutes}m"
            minutes > 0L -> "${minutes}m"
            else -> "${seconds}s"
        }
    }

    fun clampToDayStart(timestampMs: Long, timezoneOffsetMs: Long = 0L): Long {
        val dayMs = 24L * 60L * 60L * 1000L
        val shifted = timestampMs + timezoneOffsetMs
        val floored = Math.floorDiv(shifted, dayMs) * dayMs
        return floored - timezoneOffsetMs
    }

    fun clampToDayEnd(timestampMs: Long, timezoneOffsetMs: Long = 0L): Long {
        val dayMs = 24L * 60L * 60L * 1000L
        return clampToDayStart(timestampMs, timezoneOffsetMs) + dayMs - 1L
    }
}
