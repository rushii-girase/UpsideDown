package app.upsidedown.rotation.rotation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationModeTest {
    @Test
    fun mapsEveryDisplayRotation() {
        assertEquals(RotationMode.PORTRAIT, RotationMode.fromDisplayRotation(0))
        assertEquals(RotationMode.LANDSCAPE, RotationMode.fromDisplayRotation(1))
        assertEquals(RotationMode.REVERSE_PORTRAIT, RotationMode.fromDisplayRotation(2))
        assertEquals(RotationMode.REVERSE_LANDSCAPE, RotationMode.fromDisplayRotation(3))
    }

    @Test
    fun reportsWhetherSystemSnapshotMatchesMode() {
        assertTrue(
            RotationMode.AUTO.isAppliedTo(
                RotationSnapshot(autoRotateEnabled = true, userRotation = 2)
            )
        )
        assertFalse(
            RotationMode.AUTO.isAppliedTo(
                RotationSnapshot(autoRotateEnabled = false, userRotation = 0)
            )
        )
        assertTrue(
            RotationMode.AUTO.isAppliedTo(
                RotationSnapshot(autoRotateEnabled = false, userRotation = 2)
            )
        )
        assertTrue(
            RotationMode.REVERSE_LANDSCAPE.isAppliedTo(
                RotationSnapshot(autoRotateEnabled = false, userRotation = 3)
            )
        )
        assertFalse(
            RotationMode.REVERSE_LANDSCAPE.isAppliedTo(
                RotationSnapshot(autoRotateEnabled = true, userRotation = 3)
            )
        )
    }
}
