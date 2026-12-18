package app.upsidedown.rotation.standby

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class CalendarCell(val day: Int?, val isToday: Boolean)

data class MonthGrid(
    val headerLabel: String,
    val weekLabel: String,
    val cells: List<CalendarCell>
)

object StandByCalendarPolicy {
    fun buildMonthGrid(
        year: Int,
        monthOneBased: Int,
        dayOfMonth: Int,
        locale: Locale = Locale.getDefault()
    ): MonthGrid {
        val monthCal = Calendar.getInstance(locale).apply {
            clear()
            firstDayOfWeek = Calendar.SUNDAY
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (monthOneBased - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val todayCal = Calendar.getInstance(locale).apply {
            clear()
            firstDayOfWeek = Calendar.SUNDAY
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, (monthOneBased - 1).coerceIn(0, 11))
            set(Calendar.DAY_OF_MONTH, dayOfMonth.coerceIn(1, monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)))
        }
        val firstDayOffset = monthCal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        val daysInMonth = monthCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val cells = ArrayList<CalendarCell>(firstDayOffset + daysInMonth)
        repeat(firstDayOffset) { cells.add(CalendarCell(day = null, isToday = false)) }
        for (d in 1..daysInMonth) {
            cells.add(CalendarCell(day = d, isToday = d == dayOfMonth))
        }
        val header = SimpleDateFormat("MMMM", locale).format(monthCal.time).uppercase(locale)
        val week = "WEEK ${todayCal.get(Calendar.WEEK_OF_YEAR)}"
        return MonthGrid(headerLabel = header, weekLabel = week, cells = cells)
    }
}
