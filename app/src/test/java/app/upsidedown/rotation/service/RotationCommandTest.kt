package app.upsidedown.rotation.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RotationCommandTest {
    @Test
    fun mapsEveryAction() {
        assertEquals(RotationCommand.START, RotationCommand.fromAction(RotationCommand.ACTION_START))
        assertEquals(
            RotationCommand.SET_MODE,
            RotationCommand.fromAction(RotationCommand.ACTION_SET_MODE)
        )
        assertEquals(
            RotationCommand.LOCK_CURRENT,
            RotationCommand.fromAction(RotationCommand.ACTION_LOCK_CURRENT)
        )
        assertEquals(RotationCommand.STOP, RotationCommand.fromAction(RotationCommand.ACTION_STOP))
    }

    @Test
    fun unknownActionIsRejected() {
        assertNull(RotationCommand.fromAction("unrecognized"))
        assertNull(RotationCommand.fromAction(null))
    }

    @Test
    fun modeActionsRequireAnActiveSession() {
        assertTrue(RotationCommand.SET_MODE.requiresActiveSession)
        assertTrue(RotationCommand.LOCK_CURRENT.requiresActiveSession)
        assertFalse(RotationCommand.START.requiresActiveSession)
        assertFalse(RotationCommand.STOP.requiresActiveSession)
    }
}
