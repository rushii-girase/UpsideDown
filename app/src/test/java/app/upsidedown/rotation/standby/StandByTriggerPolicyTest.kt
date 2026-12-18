package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StandByTriggerPolicyTest {

    @Test
    fun launchesOnlyWhenEnabledLockedLandscapeInteractiveAndNotShowing() {
        assertTrue(
            StandByTriggerPolicy.shouldLaunch(
                enabled = true,
                isKeyguardLocked = true,
                isLandscape = true,
                isScreenInteractive = true,
                isAlreadyShowing = false
            )
        )
    }

    @Test
    fun doesNotLaunchWhenDisabledOrUnlockedOrPortraitOrAlreadyShowing() {
        assertFalse(StandByTriggerPolicy.shouldLaunch(false, true, true, true, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, false, true, true, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, true, false, true, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, true, true, false, false))
        assertFalse(StandByTriggerPolicy.shouldLaunch(true, true, true, true, true))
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
    fun nightRedOverridesSavedAccentWithoutChangingPreference() {
        val prefs = StandByPreferences(accent = StandByAccent.AMBER, nightRedMode = false)
        assertEquals(StandByAccent.AMBER.hex, prefs.effectiveAccentHex())
        assertEquals(StandByAccent.NIGHT_RED_HEX, prefs.effectiveAccentHex(nightRedActive = true))
        assertEquals(StandByAccent.AMBER, prefs.accent)
    }
}
