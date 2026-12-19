package app.upsidedown.rotation.network

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkFormatPolicyTest {

    @Test
    fun safeDelta_handlesUnsupportedAndCounterResets() {
        assertEquals(0L, NetworkFormatPolicy.safeDelta(-1L, 1000L))
        assertEquals(0L, NetworkFormatPolicy.safeDelta(1000L, -1L))
        assertEquals(0L, NetworkFormatPolicy.safeDelta(2000L, 1500L))
        assertEquals(500L, NetworkFormatPolicy.safeDelta(1000L, 1500L))
    }

    @Test
    fun speedBytesPerSec_computesCorrectRate() {
        assertEquals(0L, NetworkFormatPolicy.speedBytesPerSec(0L, 1000L))
        assertEquals(0L, NetworkFormatPolicy.speedBytesPerSec(1000L, 0L))
        assertEquals(2048L, NetworkFormatPolicy.speedBytesPerSec(4096L, 2000L))
    }

    @Test
    fun formatSpeed_scalesUnitsCleanly() {
        assertEquals("0 B/s", NetworkFormatPolicy.formatSpeed(-5L))
        assertEquals("512 B/s", NetworkFormatPolicy.formatSpeed(512L))
        assertEquals("2.0 KB/s", NetworkFormatPolicy.formatSpeed(2048L))
        assertEquals("1.5 MB/s", NetworkFormatPolicy.formatSpeed((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatBytes_scalesUnitsCleanly() {
        assertEquals("0 B", NetworkFormatPolicy.formatBytes(-1L))
        assertEquals("500 B", NetworkFormatPolicy.formatBytes(500L))
        assertEquals("10.0 KB", NetworkFormatPolicy.formatBytes(10L * 1024L))
        assertEquals("5.5 MB", NetworkFormatPolicy.formatBytes((5.5 * 1024 * 1024).toLong()))
        assertEquals("1.25 GB", NetworkFormatPolicy.formatBytes((1.25 * 1024 * 1024 * 1024).toLong()))
    }

    @Test
    fun formatDuration_formatsHoursMinutesSeconds() {
        assertEquals("45s", NetworkFormatPolicy.formatDuration(45_000L))
        assertEquals("12m", NetworkFormatPolicy.formatDuration(12 * 60_000L))
        assertEquals("1h 24m", NetworkFormatPolicy.formatDuration((84 * 60_000L)))
    }

    @Test
    fun clampToDay_spansFullLocalDay() {
        val sampleTs = 1_700_000_000_000L
        val start = NetworkFormatPolicy.clampToDayStart(sampleTs)
        val end = NetworkFormatPolicy.clampToDayEnd(sampleTs)
        assertTrue(start <= sampleTs)
        assertTrue(end >= sampleTs)
        assertEquals(86_400_000L - 1L, end - start)
    }
}
