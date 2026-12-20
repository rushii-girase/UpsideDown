package app.upsidedown.rotation.widgets

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Build
import app.upsidedown.rotation.MainActivity
import app.upsidedown.rotation.battery.BatteryHealthPolicy
import app.upsidedown.rotation.battery.BatteryLogDatabase
import app.upsidedown.rotation.battery.BatteryPreferencesStore
import app.upsidedown.rotation.battery.BatterySample
import app.upsidedown.rotation.network.NetworkFormatPolicy
import app.upsidedown.rotation.network.NetworkLogDatabase
import app.upsidedown.rotation.network.NetworkPreferencesStore
import app.upsidedown.rotation.network.NetworkStatsRepository
import app.upsidedown.rotation.network.TransportType
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.standby.SharedPreferencesStandByPreferencesStore
import app.upsidedown.rotation.standby.StandByBatteryFormatter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class DailyDataPoint(
    val dayLabel: String,
    val mobileBytes: Long,
    val wifiBytes: Long,
    val isToday: Boolean
)

data class WidgetSnapshot(
    val rotationMode: RotationMode?,
    val standByEnabled: Boolean,
    val standBySubtitle: String,
    val batteryPercent: Int,
    val isCharging: Boolean,
    val wattageText: String,
    val peakWattageText: String,
    val voltageText: String,
    val currentText: String,
    val tempText: String,
    val healthText: String,
    val speedLabel: String,
    val etaText: String,
    val mobileTodayBytes: Long,
    val wifiTodayBytes: Long,
    val hotspotActive: Boolean,
    val hotspotSessionBytes: Long,
    val hotspotElapsedMs: Long,
    val hasUsageAccess: Boolean,
    val transportLabel: String,
    val downSpeedBps: Long,
    val upSpeedBps: Long,
    val networkLoggingEnabled: Boolean,
    val batteryHudEnabled: Boolean,
    val networkHudEnabled: Boolean,
    val batteryHistory: List<BatterySample>,
    val dailyDataBuckets: List<DailyDataPoint>,
    val focusState: FocusWidgetState
) {
    val totalTodayBytes: Long get() = mobileTodayBytes + wifiTodayBytes
    val totalSevenDayBytes: Long get() = dailyDataBuckets.sumOf { it.mobileBytes + it.wifiBytes }
}

object WidgetDataLoader {
    private const val SIX_HOURS_MS = 6L * 60L * 60L * 1000L
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    fun load(context: Context): WidgetSnapshot {
        val now = System.currentTimeMillis()
        val rotationMode = try {
            SharedPreferencesRotationSessionStore(
                context.getSharedPreferences(MainActivity.SESSION_PREFERENCES, Context.MODE_PRIVATE)
            ).load()?.mode
        } catch (_: Exception) {
            null
        }

        val standByPrefs = SharedPreferencesStandByPreferencesStore(
            context.getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).load()
        val standBySubtitle = "${context.getString(standByPrefs.clockStyle.labelRes)} · ${context.getString(standByPrefs.accent.labelRes)}"

        val batPrefs = BatteryPreferencesStore(
            context.getSharedPreferences(BatteryPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).load()
        val netPrefs = NetworkPreferencesStore(
            context.getSharedPreferences(NetworkPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).load()
        val widgetStore = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )

        val bm = context.getSystemService(BatteryManager::class.java)
        val sticky = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = sticky?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = (sticky?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
        val status = sticky?.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
            ?: BatteryManager.BATTERY_STATUS_UNKNOWN
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val plugged = sticky?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0

        val currentMa = bm?.let {
            BatteryHealthPolicy.normalizeCurrentMa(it.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW))
                ?: BatteryHealthPolicy.normalizeCurrentMa(it.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE))
        }
        val voltageMv = BatteryHealthPolicy.normalizeVoltageMv(
            sticky?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
        )
        val rawWatts = BatteryHealthPolicy.rawWattage(currentMa, voltageMv)
        val tempStr = StandByBatteryFormatter.formatTemperatureCelsius(
            sticky?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0
        ) ?: "--°C"
        val healthStr = BatteryHealthPolicy.healthLabel(
            sticky?.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
                ?: BatteryManager.BATTERY_HEALTH_UNKNOWN
        )
        val speedStr = if (isCharging) {
            BatteryHealthPolicy.chargingSpeedLabel(rawWatts) ?: BatteryHealthPolicy.pluggedLabel(plugged)
        } else {
            "Discharging"
        }

        val batteryHistory = try {
            val db = BatteryLogDatabase(context)
            try {
                WidgetPolicy.downsampleSamples(db.querySince(now - SIX_HOURS_MS), 36)
            } finally {
                db.close()
            }
        } catch (_: Exception) {
            emptyList()
        }
        val peakW = batteryHistory.filter { it.isCharging }.mapNotNull { it.wattageWatts }.maxOrNull()
            ?: (if (isCharging) rawWatts else null)
        val peakWText = peakW?.let { String.format(Locale.US, "%.1fW", it) } ?: "--W"

        val etaText = if (isCharging && percent < 100) {
            val chargeTimeMs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                bm?.computeChargeTimeRemaining() ?: -1L
            } else {
                -1L
            }
            if (chargeTimeMs > 0L) {
                "Full in ${WidgetPolicy.formatElapsedCompact(chargeTimeMs)}"
            } else {
                speedStr
            }
        } else if (isCharging) {
            "Fully charged"
        } else {
            "Discharging"
        }

        val repo = NetworkStatsRepository(context)
        val hasAccess = repo.hasUsageAccess()
        val tzOffset = TimeZone.getDefault().getOffset(now).toLong()
        val todayStart = NetworkFormatPolicy.clampToDayStart(now, tzOffset)
        val (mobileToday, wifiToday) = if (hasAccess) repo.queryTotals(todayStart, now) else (0L to 0L)
        val hotspotActive = repo.isHotspotActive()
        val transportLabel = when (repo.activeTransport()) {
            TransportType.WIFI -> "Wi-Fi"
            TransportType.MOBILE -> "Mobile"
            TransportType.ETHERNET -> "Ethernet"
            TransportType.OTHER -> "Connected"
            TransportType.NONE -> "Offline"
        }

        val dayFmt = SimpleDateFormat("EEEEE", Locale.US)
        val dailyBuckets = if (hasAccess) {
            (6 downTo 0).map { daysAgo ->
                val start = todayStart - (daysAgo * DAY_MS)
                val end = if (daysAgo == 0) now else (start + DAY_MS - 1L)
                val (m, w) = repo.queryTotals(start, end)
                DailyDataPoint(
                    dayLabel = dayFmt.format(Date(start)),
                    mobileBytes = m,
                    wifiBytes = w,
                    isToday = daysAgo == 0
                )
            }
        } else {
            emptyList()
        }

        var downBps = 0L
        var upBps = 0L
        var hotspotBytes = if (hasAccess && hotspotActive) repo.queryHotspotBytes(todayStart, now) else 0L
        var hotspotElapsed = 0L
        try {
            val netDb = NetworkLogDatabase(context)
            try {
                val recent = netDb.querySamplesSince(now - 2 * 60_000L)
                recent.lastOrNull()?.let {
                    downBps = it.rxSpeedBps
                    upBps = it.txSpeedBps
                }
                val sessions = netDb.queryHotspotSessions()
                sessions.firstOrNull()?.let { s ->
                    if (s.endMs == null || hotspotActive) {
                        hotspotBytes = maxOf(hotspotBytes, s.bytesUsed)
                        hotspotElapsed = if (s.endMs == null) (now - s.startMs).coerceAtLeast(0L) else s.durationMs
                    }
                }
            } finally {
                netDb.close()
            }
        } catch (_: Exception) {
        }

        return WidgetSnapshot(
            rotationMode = rotationMode,
            standByEnabled = standByPrefs.enabled,
            standBySubtitle = standBySubtitle,
            batteryPercent = percent,
            isCharging = isCharging,
            wattageText = if (isCharging) {
                BatteryHealthPolicy.estimateWattage(currentMa, voltageMv) ?: "-- W"
            } else {
                "Idle"
            },
            peakWattageText = peakWText,
            voltageText = BatteryHealthPolicy.formatVoltage(voltageMv) ?: "-- V",
            currentText = currentMa?.let { "$it mA" } ?: "-- mA",
            tempText = tempStr,
            healthText = healthStr,
            speedLabel = speedStr,
            etaText = etaText,
            mobileTodayBytes = mobileToday,
            wifiTodayBytes = wifiToday,
            hotspotActive = hotspotActive,
            hotspotSessionBytes = hotspotBytes,
            hotspotElapsedMs = hotspotElapsed,
            hasUsageAccess = hasAccess,
            transportLabel = transportLabel,
            downSpeedBps = downBps,
            upSpeedBps = upBps,
            networkLoggingEnabled = netPrefs.loggingEnabled,
            batteryHudEnabled = batPrefs.hudEnabled,
            networkHudEnabled = netPrefs.hudEnabled,
            batteryHistory = batteryHistory,
            dailyDataBuckets = dailyBuckets,
            focusState = widgetStore.loadFocusState()
        )
    }
}
