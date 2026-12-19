package app.upsidedown.rotation.widgets

import app.upsidedown.rotation.rotation.RotationMode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WidgetPolicyTest {

    @Test
    fun nextRotationMode_cyclesCleanly() {
        assertEquals(RotationMode.LANDSCAPE, WidgetPolicy.nextRotationMode(null))
        assertEquals(RotationMode.PORTRAIT, WidgetPolicy.nextRotationMode(RotationMode.AUTO))
        assertEquals(RotationMode.LANDSCAPE, WidgetPolicy.nextRotationMode(RotationMode.PORTRAIT))
        assertEquals(RotationMode.AUTO, WidgetPolicy.nextRotationMode(RotationMode.REVERSE_LANDSCAPE))
    }

    @Test
    fun shortModeLabel_formatsCompactly() {
        assertEquals("OFF", WidgetPolicy.shortModeLabel(null))
        assertEquals("LAND", WidgetPolicy.shortModeLabel(RotationMode.LANDSCAPE))
        assertEquals("180°P", WidgetPolicy.shortModeLabel(RotationMode.REVERSE_PORTRAIT))
    }

    @Test
    fun layoutBreakpoints_classifySizesCorrectly() {
        assertFalse(WidgetPolicy.isWideLayout(180))
        assertTrue(WidgetPolicy.isWideLayout(240))
        assertTrue(WidgetPolicy.isSlimHeight(90))
        assertFalse(WidgetPolicy.isSlimHeight(140))
    }

    @Test
    fun mobileSharePercent_handlesZeroAndRatios() {
        assertEquals(50, WidgetPolicy.mobileSharePercent(0L, 0L))
        assertEquals(100, WidgetPolicy.mobileSharePercent(500L, 0L))
        assertEquals(0, WidgetPolicy.mobileSharePercent(0L, 500L))
        assertEquals(75, WidgetPolicy.mobileSharePercent(750L, 250L))
    }

    @Test
    fun downsampleSamples_respectsBoundsAndEndpoints() {
        assertEquals(emptyList<Int>(), WidgetPolicy.downsampleSamples<Int>(emptyList(), 5))
        assertEquals(listOf(1, 2, 3), WidgetPolicy.downsampleSamples(listOf(1, 2, 3), 10))
        val down = WidgetPolicy.downsampleSamples((0..99).toList(), 5)
        assertEquals(5, down.size)
        assertEquals(0, down.first())
        assertEquals(99, down.last())
        assertEquals(listOf(99), WidgetPolicy.downsampleSamples((0..99).toList(), 1))
    }

    @Test
    fun formatSpeedCompact_formatsUnits() {
        assertEquals("0 B/s", WidgetPolicy.formatSpeedCompact(-10L))
        assertEquals("512 B/s", WidgetPolicy.formatSpeedCompact(512L))
        assertEquals("240 KB/s", WidgetPolicy.formatSpeedCompact(240_000L))
        assertEquals("1.2 MB/s", WidgetPolicy.formatSpeedCompact(1_200_000L))
        assertEquals("2.5 GB/s", WidgetPolicy.formatSpeedCompact(2_500_000_000L))
    }

    @Test
    fun formatElapsedCompact_formatsDuration() {
        assertEquals("0s", WidgetPolicy.formatElapsedCompact(0L))
        assertEquals("45s", WidgetPolicy.formatElapsedCompact(45_000L))
        assertEquals("42m", WidgetPolicy.formatElapsedCompact(42 * 60_000L))
        assertEquals("2h", WidgetPolicy.formatElapsedCompact(2 * 3_600_000L))
        assertEquals("1h 12m", WidgetPolicy.formatElapsedCompact(72 * 60_000L))
    }

    @Test
    fun focusHelpers_computeRemainingAndFormat() {
        assertEquals("25:00", WidgetPolicy.formatTimerMmSs(1500))
        assertEquals("00:05", WidgetPolicy.formatTimerMmSs(5))
        assertEquals(120, WidgetPolicy.focusRemainingAt(120, isRunning = false, endTimeMs = 0L, nowMs = 5_000L))
        assertEquals(10, WidgetPolicy.focusRemainingAt(120, isRunning = true, endTimeMs = 15_000L, nowMs = 5_000L))
        assertEquals(0, WidgetPolicy.focusRemainingAt(120, isRunning = true, endTimeMs = 1_000L, nowMs = 5_000L))
    }
}
