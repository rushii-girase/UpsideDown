package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class StandByCalendarPolicyTest {

    @Test
    fun highlightsTodayOnceAndHandlesLeapYearFebruary() {
        val grid = StandByCalendarPolicy.buildMonthGrid(
            year = 2024,
            monthOneBased = 2,
            dayOfMonth = 29,
            locale = Locale.US
        )
        assertEquals("FEBRUARY", grid.headerLabel)
        val nonNullDays = grid.cells.mapNotNull { it.day }
        assertEquals(29, nonNullDays.size)
        assertEquals(1, grid.cells.count { it.isToday })
        assertEquals(29, grid.cells.first { it.isToday }.day)
    }

    @Test
    fun alignsDecember2026FirstDayOnTuesday() {
        val grid = StandByCalendarPolicy.buildMonthGrid(
            year = 2026,
            monthOneBased = 12,
            dayOfMonth = 19,
            locale = Locale.US
        )
        assertNull(grid.cells[0].day) // Sun
        assertNull(grid.cells[1].day) // Mon
        assertEquals(1, grid.cells[2].day) // Tue
        assertEquals(19, grid.cells.first { it.isToday }.day)
    }
}
