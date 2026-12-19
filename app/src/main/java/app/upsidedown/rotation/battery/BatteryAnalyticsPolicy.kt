package app.upsidedown.rotation.battery

import java.util.Locale

data class BatteryAnalyticsSummary(
    val chargeSessions: Int,
    val avgChargeDurationMinutes: Long?,
    val avgDischargeRatePctPerHr: Double?,
    val maxTempTenthsC: Int?,
    val totalSamples: Int,
    val topUps: Int
)

object BatteryAnalyticsPolicy {
    fun summarize(samples: List<BatterySample>): BatteryAnalyticsSummary {
        if (samples.isEmpty()) {
            return BatteryAnalyticsSummary(0, null, null, null, 0, 0)
        }
        val sorted = samples.sortedBy { it.timestampMs }
        val maxTemp = sorted.map { it.tempTenthsC }.filter { it > 0 }.maxOrNull()

        var chargeSessions = 0
        var topUps = 0
        var totalChargeDurationMs = 0L
        var dischargeDropPct = 0
        var dischargeDurationMs = 0L

        var inCharge = sorted.first().isCharging
        var sessionStart = sorted.first()
        var last = sorted.first()

        for (i in 1 until sorted.size) {
            val cur = sorted[i]
            if (cur.isCharging != inCharge) {
                val durMs = (last.timestampMs - sessionStart.timestampMs).coerceAtLeast(0L)
                if (inCharge) {
                    if (durMs >= 60_000L) {
                        chargeSessions++
                        totalChargeDurationMs += durMs
                        if (last.levelPercent < 95) topUps++
                    }
                } else {
                    val drop = sessionStart.levelPercent - last.levelPercent
                    if (drop > 0 && durMs >= 5 * 60_000L) {
                        dischargeDropPct += drop
                        dischargeDurationMs += durMs
                    }
                }
                inCharge = cur.isCharging
                sessionStart = cur
            }
            last = cur
        }

        // Include trailing open segment
        val tailDurMs = (last.timestampMs - sessionStart.timestampMs).coerceAtLeast(0L)
        if (inCharge) {
            if (tailDurMs >= 60_000L) {
                chargeSessions++
                totalChargeDurationMs += tailDurMs
                if (last.levelPercent < 95) topUps++
            }
        } else {
            val drop = sessionStart.levelPercent - last.levelPercent
            if (drop > 0 && tailDurMs >= 5 * 60_000L) {
                dischargeDropPct += drop
                dischargeDurationMs += tailDurMs
            }
        }

        val avgChargeMin = if (chargeSessions > 0) (totalChargeDurationMs / chargeSessions) / 60_000L else null
        val avgDischargeRate = if (dischargeDurationMs > 0L && dischargeDropPct > 0) {
            dischargeDropPct.toDouble() / (dischargeDurationMs.toDouble() / 3_600_000.0)
        } else null

        return BatteryAnalyticsSummary(
            chargeSessions = chargeSessions,
            avgChargeDurationMinutes = avgChargeMin,
            avgDischargeRatePctPerHr = avgDischargeRate,
            maxTempTenthsC = maxTemp,
            totalSamples = sorted.size,
            topUps = topUps
        )
    }

    fun toCsv(samples: List<BatterySample>): String {
        val sb = StringBuilder()
        sb.append("timestamp_ms,level_percent,current_ma,voltage_mv,temp_c,wattage_w,is_charging,plugged_type\n")
        samples.forEach { s ->
            val tempC = if (s.tempTenthsC > 0) String.format(Locale.US, "%.1f", s.tempTenthsC / 10f) else ""
            val watt = s.wattageWatts?.let { String.format(Locale.US, "%.2f", it) } ?: ""
            sb.append(s.timestampMs).append(',')
                .append(s.levelPercent).append(',')
                .append(s.currentMa?.toString() ?: "").append(',')
                .append(s.voltageMv).append(',')
                .append(tempC).append(',')
                .append(watt).append(',')
                .append(if (s.isCharging) 1 else 0).append(',')
                .append(s.pluggedType).append('\n')
        }
        return sb.toString()
    }
}
