package app.upsidedown.rotation.rotation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AutoRotationPolicyTest {
    @Test
    fun upsideDownOrientationRequestsReversePortrait() {
        val policy = AutoRotationPolicy()

        assertEquals(RotationMode.REVERSE_PORTRAIT, policy.rotationForOrientation(180))
    }

    @Test
    fun leavingReversePortraitReturnsToSensorRotationWithHysteresis() {
        val policy = AutoRotationPolicy()
        policy.markApplied(RotationMode.REVERSE_PORTRAIT)

        assertNull(policy.rotationForOrientation(130))
        assertEquals(RotationMode.AUTO, policy.rotationForOrientation(120))
    }

    @Test
    fun unknownOrientationDoesNotRequestARotationChange() {
        val policy = AutoRotationPolicy()

        assertNull(policy.rotationForOrientation(-1))
    }

    @Test
    fun resetAllowsUpsideDownToBeAppliedAgain() {
        val policy = AutoRotationPolicy()
        policy.markApplied(RotationMode.REVERSE_PORTRAIT)

        policy.reset()

        assertEquals(RotationMode.REVERSE_PORTRAIT, policy.rotationForOrientation(180))
    }
}
