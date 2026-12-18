package app.upsidedown.rotation.standby

data class StandByNotificationItem(
    val key: String,
    val appLabel: String,
    val count: Int = 1,
    val timestampMillis: Long = 0L,
    val isOngoing: Boolean = false,
    val isLowPriority: Boolean = false
)

object StandByNotificationFilter {
    const val MAX_ITEMS = 3

    fun filterForSummary(
        items: List<StandByNotificationItem>
    ): List<StandByNotificationItem> = items
        .asSequence()
        .filter { !it.isOngoing && !it.isLowPriority && it.appLabel.isNotBlank() }
        .sortedByDescending { it.timestampMillis }
        .take(MAX_ITEMS)
        .toList()
}
