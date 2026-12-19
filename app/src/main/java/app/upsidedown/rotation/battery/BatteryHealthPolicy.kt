package app.upsidedown.rotation.battery

import android.os.BatteryManager
import java.util.Locale
import kotlin.math.abs

object BatteryHealthPolicy {
    fun healthLabel(healthExtra: Int): String = when (healthExtra) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "Good"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "Overheat"
        BatteryManager.BATTERY_HEALTH_DEAD -> "Poor"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "Over voltage"
        BatteryManager.BATTERY_HEALTH_COLD -> "Cold"
        BatteryManager.BATTERY_HEALTH_UNSPECIFIED_FAILURE -> "Failure"
        else -> "Unknown"
    }

    /**
     * Normalizes BatteryManager.BATTERY_PROPERTY_CURRENT_NOW (microamps on most devices,
     * occasionally milliamps on some OEMs) to absolute milliamps.
     */
    fun normalizeCurrentMa(rawCurrentNow: Int): Int? {
        if (rawCurrentNow == 0 || rawCurrentNow == Int.MIN_VALUE) return null
        val absVal = abs(rawCurrentNow.toLong())
        val ma = if (absVal >= 10_000L) absVal / 1000L else absVal
        return ma.toInt().takeIf { it > 0 }
    }

    fun normalizeVoltageMv(rawVoltage: Int): Int {
        if (rawVoltage <= 0) return 0
        return when {
            rawVoltage in 1..20 -> rawVoltage * 1000 // volts -> mV (e.g. Realme/MediaTek quirk)
            rawVoltage > 100_000 -> rawVoltage / 1000 // microvolts -> mV
            else -> rawVoltage // already mV
        }
    }

    fun estimateWattage(currentMa: Int?, voltageMv: Int): String? {
        if (currentMa == null || currentMa <= 0 || voltageMv <= 0) return null
        val watts = (currentMa.toDouble() * voltageMv.toDouble()) / 1_000_000.0
        return String.format(Locale.US, "%.1f W", watts)
    }

    fun formatVoltage(voltageMv: Int): String? {
        if (voltageMv <= 0) return null
        return String.format(Locale.US, "%.2f V", voltageMv / 1000f)
    }

    fun pluggedLabel(pluggedExtra: Int): String = when (pluggedExtra) {
        BatteryManager.BATTERY_PLUGGED_AC -> "AC charger"
        BatteryManager.BATTERY_PLUGGED_USB -> "USB"
        BatteryManager.BATTERY_PLUGGED_WIRELESS -> "Wireless"
        else -> "Battery"
    }

    fun formatDurationMinutes(minutes: Long): String {
        val clamped = minutes.coerceAtLeast(1L)
        val h = clamped / 60L
        val m = clamped % 60L
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    fun estimateDischargeMinutesLeft(levelPercent: Int, avgDischargeRatePctPerHr: Double?): Long? {
        if (levelPercent <= 0 || avgDischargeRatePctPerHr == null || avgDischargeRatePctPerHr <= 0.1) return null
        return ((levelPercent.toDouble() / avgDischargeRatePctPerHr) * 60.0).toLong().coerceIn(1L, 10_000L)
    }

    fun rawWattage(currentMa: Int?, voltageMv: Int): Double? {
        if (currentMa == null || currentMa <= 0 || voltageMv <= 0) return null
        return (currentMa.toDouble() * voltageMv.toDouble()) / 1_000_000.0
    }

    fun formatDeviceModel(manufacturer: String?, model: String?): String {
        val mfg = manufacturer.orEmpty().trim()
        val mod = model.orEmpty().trim()
        return when {
            mod.isEmpty() -> mfg.ifEmpty { "Android device" }
            mfg.isEmpty() -> mod
            mod.startsWith(mfg, ignoreCase = true) -> mod
            else -> "${mfg.replaceFirstChar { it.uppercase() }} $mod"
        }
    }

    fun chargingSpeedLabel(wattageWatts: Double?): String? = when {
        wattageWatts == null || wattageWatts <= 0.0 -> null
        wattageWatts >= 15.0 -> "Fast"
        wattageWatts >= 9.0 -> "Rapid"
        wattageWatts >= 4.5 -> "Normal"
        else -> "Slow"
    }

    fun estimateChargeMinutesToFull(
        levelPercent: Int,
        currentMa: Int?,
        designCapacityMah: Int?
    ): Long? {
        if (levelPercent !in 0..99 || currentMa == null || currentMa < 50) return null
        val capacity = (designCapacityMah ?: 4500).coerceIn(1000, 15_000)
        val remainingMah = capacity * ((100 - levelPercent) / 100.0)
        // Slight taper factor (1.12x) accounts for CV phase slowdown near 100%.
        val hours = (remainingMah / currentMa.toDouble()) * 1.12
        return (hours * 60.0).toLong().coerceIn(1L, 1440L)
    }
}
