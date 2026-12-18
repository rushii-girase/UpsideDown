package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FocusTimerStateTest {

    @Test
    fun defaultsToTwentyFiveMinutesPaused() {
        val state = FocusTimerState()
        assertEquals("25:00", state.formattedTime())
        assertEquals(0f, state.progress(), 0.001f)
        assertFalse(state.isRunning)
    }

    @Test
    fun togglesTicksAndStopsAtZero() {
        var state = FocusTimerState(totalSeconds = 60, remainingSeconds = 60)
        state = state.toggle()
        assertTrue(state.isRunning)

        state = state.tick(15)
        assertEquals("00:45", state.formattedTime())
        assertEquals(0.25f, state.progress(), 0.001f)

        state = state.tick(100)
        assertEquals("00:00", state.formattedTime())
        assertFalse(state.isRunning)
        assertEquals(1f, state.progress(), 0.001f)
    }

    @Test
    fun resetRestoresTotalDurationAndPauses() {
        val state = FocusTimerState(totalSeconds = 120, remainingSeconds = 10, isRunning = true).reset()
        assertEquals(120, state.remainingSeconds)
        assertFalse(state.isRunning)
    }

    @Test
    fun selectDurationMinutesUpdatesDurationResetsProgressAndPauses() {
        val running = FocusTimerState(totalSeconds = 25 * 60, remainingSeconds = 300, isRunning = true)
        val updated = running.selectDurationMinutes(45)
        assertEquals(45 * 60, updated.totalSeconds)
        assertEquals("45:00", updated.formattedTime())
        assertEquals(0f, updated.progress(), 0.001f)
        assertFalse(updated.isRunning)
    }
}
