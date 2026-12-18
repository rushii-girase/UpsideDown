package app.upsidedown.rotation.standby

import java.util.Locale

data class FocusTimerState(
    val totalSeconds: Int = DEFAULT_DURATION_SECONDS,
    val remainingSeconds: Int = DEFAULT_DURATION_SECONDS,
    val isRunning: Boolean = false
) {
    fun toggle(): FocusTimerState =
        if (remainingSeconds <= 0) {
            copy(remainingSeconds = totalSeconds, isRunning = true)
        } else {
            copy(isRunning = !isRunning)
        }

    fun reset(): FocusTimerState = FocusTimerState(
        totalSeconds = totalSeconds,
        remainingSeconds = totalSeconds,
        isRunning = false
    )

    fun selectDurationMinutes(minutes: Int): FocusTimerState {
        val seconds = minutes.coerceAtLeast(1) * 60
        return FocusTimerState(
            totalSeconds = seconds,
            remainingSeconds = seconds,
            isRunning = false
        )
    }

    fun tick(elapsedSeconds: Int = 1): FocusTimerState {
        if (!isRunning || elapsedSeconds <= 0) return this
        val next = (remainingSeconds - elapsedSeconds).coerceAtLeast(0)
        return copy(remainingSeconds = next, isRunning = next > 0)
    }

    fun formattedTime(): String {
        val minutes = remainingSeconds / 60
        val seconds = remainingSeconds % 60
        return String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }

    fun progress(): Float {
        if (totalSeconds <= 0) return 0f
        return (1f - remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    }

    companion object {
        const val DEFAULT_DURATION_SECONDS = 25 * 60
        val PRESET_MINUTES = listOf(15, 25, 45, 60)
    }
}
