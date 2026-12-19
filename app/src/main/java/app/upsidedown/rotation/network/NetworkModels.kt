package app.upsidedown.rotation.network

import app.upsidedown.rotation.battery.HudOrientation
import app.upsidedown.rotation.battery.HudPosition

data class NetworkSample(
    val timestampMs: Long,
    val transportType: TransportType,
    val rxBytesDelta: Long,
    val txBytesDelta: Long,
    val rxSpeedBps: Long,
    val txSpeedBps: Long,
    val mobileBytesTotal: Long,
    val wifiBytesTotal: Long,
    val hotspotActive: Boolean
)

enum class TransportType(val code: Int, val label: String) {
    NONE(0, "Offline"),
    MOBILE(1, "Mobile"),
    WIFI(2, "Wi-Fi"),
    ETHERNET(3, "Ethernet"),
    OTHER(4, "Connected");

    companion object {
        fun fromCode(code: Int): TransportType =
            values().firstOrNull { it.code == code } ?: NONE
    }
}

data class HotspotSession(
    val id: Long = 0L,
    val startMs: Long,
    val endMs: Long?,
    val durationMs: Long,
    val bytesUsed: Long,
    val deviceTag: String = ""
)

data class AppUsageItem(
    val uid: Int,
    val packageName: String,
    val appLabel: String,
    val mobileBytes: Long,
    val wifiBytes: Long
) {
    val totalBytes: Long get() = mobileBytes + wifiBytes
}

enum class NetworkChartRange(val label: String, val durationMs: Long?) {
    H24("24h", 24L * 60L * 60L * 1000L),
    D7("7d", 7L * 24L * 60L * 60L * 1000L),
    D14("14d", 14L * 24L * 60L * 60L * 1000L),
    M1("1mo", 30L * 24L * 60L * 60L * 1000L),
    M3("3mo", 90L * 24L * 60L * 60L * 1000L),
    CUSTOM("Custom", null)
}

enum class NetworkChartMetric(val label: String, val unit: String) {
    TOTAL("Total", "MB"),
    MOBILE("Mobile", "MB"),
    WIFI("Wi-Fi", "MB"),
    HOTSPOT("Hotspot", "MB"),
    SPEED("Speed", "KB/s")
}

data class CustomDateRange(
    val startMs: Long,
    val endMs: Long
)

data class NetworkChartPoint(
    val timestampMs: Long,
    val primaryValue: Double,
    val secondaryValue: Double? = null
)

data class NetworkRangeAnalytics(
    val totalBytes: Long,
    val avgPerDayBytes: Long,
    val peakDayBytes: Long,
    val dayCount: Int
)

data class HotspotSummaryAnalytics(
    val sessionCount: Int,
    val totalDurationMs: Long,
    val totalBytes: Long
)

data class NetworkPreferences(
    val loggingEnabled: Boolean = false,
    val hudEnabled: Boolean = false,
    val hudPosition: HudPosition = HudPosition.TOP_RIGHT,
    val hudOrientation: HudOrientation = HudOrientation.HORIZONTAL
)
