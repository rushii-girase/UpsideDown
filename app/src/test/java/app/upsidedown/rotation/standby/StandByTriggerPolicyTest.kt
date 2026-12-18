package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandByTriggerPolicyTest {

    @Test
    fun launchesWhenEnabledLockedLandscapeAndNotSuppressed() {
        assertTrue(
            StandByTriggerPolicy.shouldLaunch(
                enabled = true,
                isKeyguardLocked = true,
                isLandscape = true,
                isAlreadyShowing = false,
                nowMs = 10_000L,
                suppressedUntilMs = 5_000L
            )
        )
    }

    @Test
    fun doesNotLaunchWhenDisabledUnlockedPortraitShowingOrCoolingDown() {
        assertFalse(StandByTriggerPolicy.shouldLaunch(false, true, true, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, false, true, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, true, false, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, true, true, true))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, true, true, false, nowMs = 4_000L, suppressedUntilMs = 10_000L))
    }

    @Test
    fun recognizesBothLandscapeAndReverseLandscapeAngles() {
        assertFalse(StandByTriggerPolicy.isLandscapeAngle(-1))
        assertFalse(StandByTriggerPolicy.isLandscapeAngle(0))
        assertFalse(StandByTriggerPolicy.isLandscapeAngle(180))
        assertTrue(StandByTriggerPolicy.isLandscapeAngle(90))
        assertTrue(StandByTriggerPolicy.isLandscapeAngle(60))
        assertTrue(StandByTriggerPolicy.isLandscapeAngle(120))
        assertTrue(StandByTriggerPolicy.isLandscapeAngle(270))
        assertTrue(StandByTriggerPolicy.isLandscapeAngle(240))
        assertTrue(StandByTriggerPolicy.isLandscapeAngle(300))
    }

    @Test
    fun detectsLandscapeGravityFromAccelerometer() {
        assertTrue(StandByTriggerPolicy.isLandscapeGravity(9.5f, 0.8f))
        assertTrue(StandByTriggerPolicy.isLandscapeGravity(-9.2f, 1.0f))
        assertFalse(StandByTriggerPolicy.isLandscapeGravity(0.5f, 9.6f))
        assertFalse(StandByTriggerPolicy.isLandscapeGravity(5.0f, 5.0f))
    }

    @Test
    fun nightRedOverridesSavedAccentWithoutChangingPreference() {
        val prefs = StandByPreferences(accent = StandByAccent.AMBER, nightRedMode = false)
        assertEquals(StandByAccent.AMBER.hex, prefs.effectiveAccentHex())
        assertEquals(StandByAccent.NIGHT_RED_HEX, prefs.effectiveAccentHex(nightRedActive = true))
        assertEquals(StandByAccent.AMBER, prefs.accent)
    }
}
