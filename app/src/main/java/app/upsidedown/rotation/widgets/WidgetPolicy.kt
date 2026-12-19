package app.upsidedown.rotation.widgets

import app.upsidedown.rotation.rotation.RotationMode
import java.util.Locale

object WidgetPolicy {
    private val cycleOrder = listOf(
        RotationMode.AUTO,
        RotationMode.PORTRAIT,
        RotationMode.LANDSCAPE,
        RotationMode.REVERSE_PORTRAIT,
        RotationMode.REVERSE_LANDSCAPE
    )

    fun nextRotationMode(current: RotationMode?): RotationMode {
        if (current == null) return RotationMode.LANDSCAPE
        val idx = cycleOrder.indexOf(current)
        return if (idx < 0) RotationMode.AUTO else cycleOrder[(idx + 1) % cycleOrder.size]
    }

    fun shortModeLabel(mode: RotationMode?): String = when (mode) {
        null -> "OFF"
        RotationMode.AUTO -> "AUTO"
        RotationMode.PORTRAIT -> "PORT"
        RotationMode.LANDSCAPE -> "LAND"
        RotationMode.REVERSE_PORTRAIT -> "180°P"
        RotationMode.REVERSE_LANDSCAPE -> "180°L"
    }

    fun isWideLayout(minWidthDp: Int, thresholdDp: Int = 240): Boolean = minWidthDp >= thresholdDp

    fun isSlimHeight(minHeightDp: Int, thresholdDp: Int = 110): Boolean = minHeightDp < thresholdDp

    fun mobileSharePercent(mobileBytes: Long, wifiBytes: Long): Int {
        val m = mobileBytes.coerceAtLeast(0L)
        val w = wifiBytes.coerceAtLeast(0L)
        val total = m + w
        if (total <= 0L) return 50
        return ((m * 100L) / total).toInt().coerceIn(0, 100)
    }

    fun <T> downsampleSamples(samples: List<T>, maxPoints: Int): List<T> {
        if (maxPoints <= 0 || samples.isEmpty()) return emptyList()
        if (samples.size <= maxPoints) return samples
        if (maxPoints == 1) return listOf(samples.last())
        val lastIdx = samples.lastIndex.toDouble()
        val out = ArrayList<T>(maxPoints)
        for (i in 0 until maxPoints) {
            val idx = ((i * lastIdx) / (maxPoints - 1)).toInt().coerceIn(0, samples.lastIndex)
            out.add(samples[idx])
        }
        return out
    }

    fun formatSpeedCompact(bytesPerSec: Long): String {
        val bps = bytesPerSec.coerceAtLeast(0L)
        return when {
            bps >= 1_000_000_000L -> String.format(Locale.US, "%.1f GB/s", bps / 1_000_000_000.0)
            bps >= 1_000_000L -> String.format(Locale.US, "%.1f MB/s", bps / 1_000_000.0)
            bps >= 1_000L -> String.format(Locale.US, "%.0f KB/s", bps / 1_000.0)
            else -> "$bps B/s"
        }
    }

    fun formatElapsedCompact(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val hours = totalSec / 3600L
        val mins = (totalSec % 3600L) / 60L
        return when {
            hours > 0L && mins > 0L -> "${hours}h ${mins}m"
            hours > 0L -> "${hours}h"
            mins > 0L -> "${mins}m"
            else -> "${totalSec}s"
        }
    }

    fun formatTimerMmSs(seconds: Int): String {
        val s = seconds.coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60)
    }

    fun focusRemainingAt(
        remainingSeconds: Int,
        isRunning: Boolean,
        endTimeMs: Long,
        nowMs: Long
    ): Int {
        if (!isRunning) return remainingSeconds.coerceAtLeast(0)
        val diffMs = (endTimeMs - nowMs).coerceAtLeast(0L)
        return ((diffMs + 999L) / 1000L).toInt().coerceAtLeast(0)
    }
}
