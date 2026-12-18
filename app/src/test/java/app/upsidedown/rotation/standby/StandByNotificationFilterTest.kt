package app.upsidedown.rotation.standby

import org.junit.Assert.assertEquals
import org.junit.Test

class StandByNotificationFilterTest {

    @Test
    fun filtersNoiseSortsNewestAndCapsAtThreeCountOnlyItems() {
        val items = listOf(
            StandByNotificationItem("1", "System", count = 1, timestampMillis = 500, isOngoing = true),
            StandByNotificationItem("2", "Low", count = 1, timestampMillis = 400, isLowPriority = true),
            StandByNotificationItem("3", "Signal", count = 1, timestampMillis = 100),
            StandByNotificationItem("4", "Messages", count = 2, timestampMillis = 300),
            StandByNotificationItem("5", "Calendar", count = 1, timestampMillis = 200),
            StandByNotificationItem("6", "Mail", count = 4, timestampMillis = 50)
        )

        val summary = StandByNotificationFilter.filterForSummary(items)
        assertEquals(3, summary.size)
        assertEquals(listOf("Messages", "Calendar", "Signal"), summary.map { it.appLabel })
        assertEquals(listOf(2, 1, 1), summary.map { it.count })
    }
}
