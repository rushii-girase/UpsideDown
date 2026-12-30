package app.upsidedown.rotation.service

import org.junit.Assert.assertEquals
import org.junit.Test

class RotationTilePolicyTest {
    @Test
    fun `inactive with permissions starts service`() {
        assertEquals(
            RotationTileClickAction.START_SERVICE,
            RotationTilePolicy.resolveClickAction(isActive = false, permissionsReady = true)
        )
    }

    @Test
    fun `inactive without permissions opens permissions screen`() {
        assertEquals(
            RotationTileClickAction.OPEN_PERMISSIONS,
            RotationTilePolicy.resolveClickAction(isActive = false, permissionsReady = false)
        )
    }

    @Test
    fun `active always stops service even if permissions revoked`() {
        assertEquals(
            RotationTileClickAction.STOP_SERVICE,
            RotationTilePolicy.resolveClickAction(isActive = true, permissionsReady = true)
        )
        assertEquals(
            RotationTileClickAction.STOP_SERVICE,
            RotationTilePolicy.resolveClickAction(isActive = true, permissionsReady = false)
        )
    }
}
