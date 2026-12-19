package app.upsidedown.rotation.network

import android.app.AppOpsManager
import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.TrafficStats
import android.os.Build
import android.os.Process
import java.net.NetworkInterface

class NetworkStatsRepository(private val context: Context) {

    fun hasUsageAccess(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            appOps.unsafeCheckOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                Process.myUid(),
                context.packageName
            )
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun activeTransport(): TransportType {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return TransportType.NONE
        val network = cm.activeNetwork ?: return TransportType.NONE
        val caps = cm.getNetworkCapabilities(network) ?: return TransportType.NONE
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> TransportType.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> TransportType.MOBILE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> TransportType.ETHERNET
            else -> TransportType.OTHER
        }
    }

    /**
     * Best-effort no-root hotspot detection via active tethering network interface names
     * and the sticky WIFI_AP_STATE_CHANGED broadcast used by Android / Realme UI.
     */
    fun isHotspotActive(): Boolean {
        try {
            val apIntent = context.registerReceiver(
                null,
                android.content.IntentFilter("android.net.wifi.WIFI_AP_STATE_CHANGED")
            )
            if (apIntent != null) {
                val state = apIntent.getIntExtra("wifi_state", -1)
                // WIFI_AP_STATE_ENABLED = 13, WIFI_AP_STATE_ENABLING = 12
                if (state == 13 || state == 12) return true
            }
        } catch (_: Exception) {
            // Fall through to interface check
        }
        return try {
            val interfaces = NetworkInterface.getNetworkInterfaces() ?: return false
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val name = iface.name.lowercase()
                if (name.startsWith("ap") ||
                    name.startsWith("swlan") ||
                    name.startsWith("softap") ||
                    name == "wlan1" ||
                    name == "wlan2" ||
                    name.startsWith("rndis") ||
                    name.startsWith("ncm") ||
                    name.startsWith("tether") ||
                    name.startsWith("bt-pan")
                ) {
                    return true
                }
            }
            false
        } catch (_: Exception) {
            false
        }
    }

    @Suppress("DEPRECATION")
    fun queryTotals(startMs: Long, endMs: Long): Pair<Long, Long> {
        if (!hasUsageAccess()) return 0L to 0L
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return 0L to 0L
        val mobile = try {
            val bucket = nsm.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, startMs, endMs)
            (bucket?.rxBytes ?: 0L) + (bucket?.txBytes ?: 0L)
        } catch (_: Exception) {
            0L
        }
        val wifi = try {
            val bucket = nsm.querySummaryForDevice(ConnectivityManager.TYPE_WIFI, "", startMs, endMs)
            (bucket?.rxBytes ?: 0L) + (bucket?.txBytes ?: 0L)
        } catch (_: Exception) {
            0L
        }
        return mobile to wifi
    }

    /**
     * Queries OS NetworkStatsManager for total tethering/hotspot bytes (UID_TETHERING).
     */
    @Suppress("DEPRECATION")
    fun queryHotspotBytes(startMs: Long, endMs: Long): Long {
        if (!hasUsageAccess()) return 0L
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return 0L
        var total = 0L
        val mobileMap = HashMap<Int, Long>()
        val wifiMap = HashMap<Int, Long>()
        readUidTotals(nsm, ConnectivityManager.TYPE_MOBILE, null, startMs, endMs, mobileMap)
        readUidTotals(nsm, ConnectivityManager.TYPE_WIFI, "", startMs, endMs, wifiMap)
        total += mobileMap[NetworkStats.Bucket.UID_TETHERING] ?: 0L
        total += wifiMap[NetworkStats.Bucket.UID_TETHERING] ?: 0L
        return total
    }

    /**
     * Queries OS NetworkStatsManager per hour bucket so the 24h chart matches Today totals
     * immediately even before local SQLite logging accumulates samples.
     */
    @Suppress("DEPRECATION")
    fun queryHourlyBuckets(
        startMs: Long,
        endMs: Long,
        metric: NetworkChartMetric
    ): Pair<List<NetworkChartPoint>, NetworkRangeAnalytics> {
        if (!hasUsageAccess() || endMs <= startMs) {
            return emptyList<NetworkChartPoint>() to NetworkRangeAnalytics(0L, 0L, 0L, 1)
        }
        val hourMs = 60L * 60L * 1000L
        val bytesPerMb = 1024.0 * 1024.0
        val points = ArrayList<NetworkChartPoint>()
        var cursor = startMs
        var totalBytes = 0L
        var count = 0
        while (cursor < endMs && count < 48) {
            val bucketEnd = (cursor + hourMs).coerceAtMost(endMs)
            val (mobileBytes, wifiBytes) = queryTotals(cursor, bucketEnd)
            val hotspotBytes = if (metric == NetworkChartMetric.HOTSPOT) queryHotspotBytes(cursor, bucketEnd) else 0L
            val hourTotal = when (metric) {
                NetworkChartMetric.MOBILE -> mobileBytes
                NetworkChartMetric.WIFI -> wifiBytes
                NetworkChartMetric.HOTSPOT -> hotspotBytes
                else -> mobileBytes + wifiBytes
            }
            totalBytes += hourTotal
            val sec = if (metric == NetworkChartMetric.TOTAL) mobileBytes / bytesPerMb else null
            points.add(NetworkChartPoint(cursor, hourTotal / bytesPerMb, sec))
            cursor += hourMs
            count++
        }
        val analytics = NetworkRangeAnalytics(
            totalBytes = totalBytes,
            avgPerDayBytes = totalBytes,
            peakDayBytes = totalBytes,
            dayCount = 1
        )
        return points to analytics
    }

    /**
     * Queries OS NetworkStatsManager per local day bucket so multi-day and Custom date ranges
     * immediately render historical Mobile & Wi-Fi bars even before local SQLite logging builds up.
     */
    @Suppress("DEPRECATION")
    fun queryDailyBuckets(
        startMs: Long,
        endMs: Long,
        metric: NetworkChartMetric
    ): Pair<List<NetworkChartPoint>, NetworkRangeAnalytics> {
        if (!hasUsageAccess() || endMs <= startMs) {
            return emptyList<NetworkChartPoint>() to NetworkRangeAnalytics(0L, 0L, 0L, 1)
        }
        val dayMs = 24L * 60L * 60L * 1000L
        val bytesPerMb = 1024.0 * 1024.0
        val points = ArrayList<NetworkChartPoint>()
        var cursor = startMs
        var totalBytes = 0L
        var peakDayBytes = 0L
        var count = 0
        while (cursor <= endMs && count < 100) {
            val bucketEnd = (cursor + dayMs - 1L).coerceAtMost(endMs)
            val (mobileBytes, wifiBytes) = queryTotals(cursor, bucketEnd)
            val hotspotBytes = if (metric == NetworkChartMetric.HOTSPOT) queryHotspotBytes(cursor, bucketEnd) else 0L
            val dayValue = when (metric) {
                NetworkChartMetric.MOBILE -> mobileBytes
                NetworkChartMetric.WIFI -> wifiBytes
                NetworkChartMetric.HOTSPOT -> hotspotBytes
                else -> mobileBytes + wifiBytes
            }
            totalBytes += dayValue
            if (dayValue > peakDayBytes) peakDayBytes = dayValue

            val sec = if (metric == NetworkChartMetric.TOTAL) mobileBytes / bytesPerMb else null
            points.add(NetworkChartPoint(cursor, dayValue / bytesPerMb, sec))
            cursor += dayMs
            count++
        }
        val days = count.coerceAtLeast(1)
        val analytics = NetworkRangeAnalytics(
            totalBytes = totalBytes,
            avgPerDayBytes = totalBytes / days,
            peakDayBytes = peakDayBytes,
            dayCount = days
        )
        return points to analytics
    }

    @Suppress("DEPRECATION")
    fun queryPerAppUsage(startMs: Long, endMs: Long): List<AppUsageItem> {
        if (!hasUsageAccess()) return emptyList()
        val nsm = context.getSystemService(Context.NETWORK_STATS_SERVICE) as? NetworkStatsManager
            ?: return emptyList()
        val mobileMap = HashMap<Int, Long>()
        val wifiMap = HashMap<Int, Long>()

        readUidTotals(nsm, ConnectivityManager.TYPE_MOBILE, null, startMs, endMs, mobileMap)
        readUidTotals(nsm, ConnectivityManager.TYPE_WIFI, "", startMs, endMs, wifiMap)

        val uids = HashSet<Int>()
        uids.addAll(mobileMap.keys)
        uids.addAll(wifiMap.keys)

        val pm = context.packageManager
        val items = ArrayList<AppUsageItem>(uids.size)
        for (uid in uids) {
            val m = mobileMap[uid] ?: 0L
            val w = wifiMap[uid] ?: 0L
            if (m + w <= 0L) continue
            val (pkg, label) = resolveUidLabel(pm, uid)
            items.add(AppUsageItem(uid, pkg, label, m, w))
        }
        return items.sortedByDescending { it.totalBytes }
    }

    private fun readUidTotals(
        nsm: NetworkStatsManager,
        networkType: Int,
        subscriberId: String?,
        startMs: Long,
        endMs: Long,
        target: MutableMap<Int, Long>
    ) {
        try {
            val stats = nsm.querySummary(networkType, subscriberId, startMs, endMs)
            val bucket = NetworkStats.Bucket()
            while (stats.hasNextBucket()) {
                stats.getNextBucket(bucket)
                val uid = bucket.uid
                val bytes = bucket.rxBytes + bucket.txBytes
                if (bytes > 0L) {
                    target[uid] = (target[uid] ?: 0L) + bytes
                }
            }
            stats.close()
        } catch (_: Exception) {
            // OEM or permission restriction — gracefully ignore
        }
    }

    private fun resolveUidLabel(pm: android.content.pm.PackageManager, uid: Int): Pair<String, String> {
        if (uid == NetworkStats.Bucket.UID_TETHERING) return "tethering" to "Hotspot & Tethering"
        if (uid == NetworkStats.Bucket.UID_REMOVED) return "removed" to "Removed apps"
        if (uid == 0 || uid == 1000) return "android" to "Android System"
        return try {
            val pkgs = pm.getPackagesForUid(uid)
            val pkg = pkgs?.firstOrNull() ?: "uid.$uid"
            val appInfo = pm.getApplicationInfo(pkg, 0)
            val label = pm.getApplicationLabel(appInfo).toString()
            pkg to label
        } catch (_: Exception) {
            "uid.$uid" to "System (UID $uid)"
        }
    }

    fun snapshotTrafficBytes(): Triple<Long, Long, Long> {
        val totalRx = TrafficStats.getTotalRxBytes()
        val totalTx = TrafficStats.getTotalTxBytes()
        val mobileRx = TrafficStats.getMobileRxBytes()
        val mobileTx = TrafficStats.getMobileTxBytes()
        return Triple(totalRx, totalTx, (if (mobileRx >= 0) mobileRx else 0L) + (if (mobileTx >= 0) mobileTx else 0L))
    }
}
