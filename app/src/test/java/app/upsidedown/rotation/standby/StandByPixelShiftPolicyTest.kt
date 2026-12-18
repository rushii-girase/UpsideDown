package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StandByPixelShiftPolicyTest {

    @Test
    fun returnsZeroWhenDisabled() {
        assertEquals(0 to 0, StandByPixelShiftPolicy.offsetForStep(3, enabled = false))
    }

    @Test
    fun keepsOffsetsBoundedForOledSafety() {
        for (step in -5..30) {
            val (dx, dy) = StandByPixelShiftPolicy.offsetForStep(step, enabled = true)
            assertTrue("dx out of bounds: $dx", dx in -6..6)
            assertTrue("dy out of bounds: $dy", dy in -4..4)
        }
    }
}
