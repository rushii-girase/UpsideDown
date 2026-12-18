package app.upsidedown.rotation.service

import android.content.pm.ActivityInfo
import app.upsidedown.rotation.rotation.RotationMode
import org.junit.Assert.assertEquals
import org.junit.Test

class RotationOverlayControllerTest {
    @Test
    fun mapsAllModesToExpectedScreenOrientations() {
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR,
            RotationOverlayController.screenOrientationFor(RotationMode.AUTO)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT,
            RotationOverlayController.screenOrientationFor(RotationMode.PORTRAIT)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE,
            RotationOverlayController.screenOrientationFor(RotationMode.LANDSCAPE)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_PORTRAIT,
            RotationOverlayController.screenOrientationFor(RotationMode.REVERSE_PORTRAIT)
        )
        assertEquals(
            ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE,
            RotationOverlayController.screenOrientationFor(RotationMode.REVERSE_LANDSCAPE)
        )
    }
}
