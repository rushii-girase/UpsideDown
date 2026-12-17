package app.upsidedown.rotation.rotation

import org.junit.Assert.assertEquals
import org.junit.Test

class RotationModeTest {
    @Test
    fun mapsEveryDisplayRotation() {
        assertEquals(RotationMode.PORTRAIT, RotationMode.fromDisplayRotation(0))
        assertEquals(RotationMode.LANDSCAPE, RotationMode.fromDisplayRotation(1))
        assertEquals(RotationMode.REVERSE_PORTRAIT, RotationMode.fromDisplayRotation(2))
        assertEquals(RotationMode.REVERSE_LANDSCAPE, RotationMode.fromDisplayRotation(3))
    }
}
