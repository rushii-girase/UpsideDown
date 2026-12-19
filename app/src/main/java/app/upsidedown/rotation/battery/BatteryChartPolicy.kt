package app.upsidedown.rotation.battery

object BatteryChartPolicy {
    fun downsample(samples: List<BatterySample>, maxPoints: Int = 240): List<BatterySample> {
        if (samples.size <= maxPoints || maxPoints < 2) return samples
        val result = ArrayList<BatterySample>(maxPoints)
        val step = (samples.size - 1).toDouble() / (maxPoints - 1).toDouble()
        for (i in 0 until maxPoints) {
            val idx = Math.round(i * step).toInt().coerceIn(0, samples.lastIndex)
            result.add(samples[idx])
        }
        return result
    }

    fun metricValue(sample: BatterySample, metric: ChartMetric): Float = when (metric) {
        ChartMetric.LEVEL -> sample.levelPercent.toFloat()
        ChartMetric.POWER -> (sample.wattageWatts ?: 0.0).toFloat()
        ChartMetric.CURRENT -> (sample.currentMa ?: 0).toFloat()
        ChartMetric.VOLTAGE -> sample.voltageMv / 1000f
        ChartMetric.TEMP -> sample.tempTenthsC / 10f
    }

    fun nearestIndexForFraction(size: Int, fraction: Float): Int {
        if (size <= 0) return -1
        if (size == 1) return 0
        return Math.round(fraction.coerceIn(0f, 1f) * (size - 1)).coerceIn(0, size - 1)
    }
}
