package app.upsidedown.rotation.standby

object StandByProgressPolicy {
    fun dayProgressPercent(hourOfDay: Int, minute: Int): Int {
        val totalMinutes = (hourOfDay.coerceIn(0, 23) * 60) + minute.coerceIn(0, 59)
        return ((totalMinutes * 100) / (24 * 60)).coerceIn(0, 100)
    }

    fun yearProgressPercent(dayOfYear: Int, isLeapYear: Boolean): Int {
        val totalDays = if (isLeapYear) 366 else 365
        val clampedDay = dayOfYear.coerceIn(1, totalDays)
        return ((clampedDay * 100) / totalDays).coerceIn(0, 100)
    }
}
