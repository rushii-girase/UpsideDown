package app.upsidedown.rotation.permission

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PermissionGateTest {
    @Test
    fun missingSystemWritePermissionBlocksStart() {
        val readiness = PermissionGate.readiness(
            apiLevel = 33,
            canWriteSettings = false,
            canPostNotifications = true
        )

        assertFalse(readiness.canStart)
    }

    @Test
    fun notificationPermissionBlocksStartOnApi33Plus() {
        val readiness = PermissionGate.readiness(
            apiLevel = 33,
            canWriteSettings = true,
            canPostNotifications = false
        )

        assertFalse(readiness.canStart)
    }

    @Test
    fun notificationPermissionIsNotRequiredBeforeApi33() {
        val readiness = PermissionGate.readiness(
            apiLevel = 32,
            canWriteSettings = true,
            canPostNotifications = false
        )

        assertTrue(readiness.canStart)
    }

    @Test
    fun disabledNotificationsBlockStartOnAndroid12() {
        val readiness = PermissionGate.readiness(
            apiLevel = 31,
            canWriteSettings = true,
            canPostNotifications = false,
            notificationsEnabled = false
        )

        assertFalse(readiness.canStart)
    }
}
