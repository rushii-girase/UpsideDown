package app.upsidedown.rotation.service

import app.upsidedown.rotation.rotation.ActiveRotationSession
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.RotationSnapshot
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootRestorePolicyTest {
    @Test
    fun requiresSavedSessionAndPermissions() {
        val activeSession = ActiveRotationSession(
            original = RotationSnapshot(autoRotateEnabled = false, userRotation = 2),
            mode = RotationMode.LANDSCAPE
        )

        assertFalse(BootRestorePolicy.shouldRestore(session = null, permissionsReady = true))
        assertFalse(BootRestorePolicy.shouldRestore(session = activeSession, permissionsReady = false))
        assertTrue(BootRestorePolicy.shouldRestore(session = activeSession, permissionsReady = true))
    }
}
