package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Test

class StandByProgressPolicyTest {

    @Test
    fun computesDayProgressPercent() {
        assertEquals(0, StandByProgressPolicy.dayProgressPercent(0, 0))
        assertEquals(50, StandByProgressPolicy.dayProgressPercent(12, 0))
        assertEquals(99, StandByProgressPolicy.dayProgressPercent(23, 59))
    }

    @Test
    fun computesYearProgressPercentForNormalAndLeapYears() {
        assertEquals(100, StandByProgressPolicy.yearProgressPercent(365, isLeapYear = false))
        assertEquals(50, StandByProgressPolicy.yearProgressPercent(183, isLeapYear = true))
        assertEquals(100, StandByProgressPolicy.yearProgressPercent(366, isLeapYear = true))
    }
}
