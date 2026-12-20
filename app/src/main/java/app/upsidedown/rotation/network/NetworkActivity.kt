package app.upsidedown.rotation.network

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.TrafficStats
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.battery.HudOrientation
import app.upsidedown.rotation.battery.HudPosition
import com.google.android.material.button.MaterialButton
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.materialswitch.MaterialSwitch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.Executors
import kotlin.math.max

class NetworkActivity : AppCompatActivity() {

    private lateinit var prefsStore: NetworkPreferencesStore
    private lateinit var db: NetworkLogDatabase
    private lateinit var repo: NetworkStatsRepository
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private lateinit var transportLabel: TextView
    private lateinit var statusPill: TextView
    private lateinit var heroDown: TextView
    private lateinit var heroUp: TextView
    private lateinit var speedGauge: SpeedRingGaugeView
    private lateinit var peakStrip: TextView
    private lateinit var heroFooter: TextView
    private lateinit var tileDown: TextView
    private lateinit var tileUp: TextView
    private lateinit var tileMobileToday: TextView
    private lateinit var tileWifiToday: TextView

    private lateinit var rangeGroup: LinearLayout
    private lateinit var metricGroup: LinearLayout
    private lateinit var customRangeLabel: TextView
    private lateinit var scrubReadout: TextView
    private lateinit var chartView: NetworkChartView
    private lateinit var statAvg: TextView
    private lateinit var statPeak: TextView
    private lateinit var statTotal: TextView

    private lateinit var usageAccessBanner: LinearLayout
    private lateinit var topAppsContainer: LinearLayout
    private lateinit var hotspotStatusPill: TextView
    private lateinit var hotspotSummaryText: TextView

    private lateinit var hudSwitch: MaterialSwitch
    private lateinit var hudOrientH: TextView
    private lateinit var hudOrientV: TextView
    private lateinit var hudAnchorGrid: GridLayout
    private lateinit var loggingSwitch: MaterialSwitch

    private var selectedRange = NetworkChartRange.D7
    private var selectedMetric = NetworkChartMetric.TOTAL
    private var customRange: CustomDateRange? = null
    private var suppressSwitchCallbacks = false

    private var lastTs = 0L
    private var lastRx = -1L
    private var lastTx = -1L
    private var peakDownBps = 0L
    private var smoothRxBps = 0L
    private var smoothTxBps = 0L

    private val csvDateFmt = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US)
    private val shortDateFmt = SimpleDateFormat("MMM d", Locale.getDefault())

    private val exportCsvLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri: Uri? ->
        if (uri != null) writeCsvExport(uri)
    }

    private val liveTick = object : Runnable {
        override fun run() {
            refreshLiveSpeed()
            handler.postDelayed(this, SPEED_POLL_MS)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        app.upsidedown.rotation.theme.AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_network)
        app.upsidedown.rotation.theme.AppThemeManager.applyChrome(this)

        prefsStore = NetworkPreferencesStore(
            getSharedPreferences(NetworkPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        db = NetworkLogDatabase(this)
        repo = NetworkStatsRepository(this)

        bindViews()
        setupControls()
        buildRangeSegments()
        buildMetricSegments()
        buildAnchorGrid()
    }

    override fun onResume() {
        super.onResume()
        resetSpeedCounters()
        handler.removeCallbacks(liveTick)
        handler.postDelayed(liveTick, INITIAL_SAMPLE_DELAY_MS)
        syncPrefsToUi()
        refreshHistoricalData()
    }

    override fun onPause() {
        handler.removeCallbacks(liveTick)
        super.onPause()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun bindViews() {
        findViewById<MaterialButton>(R.id.net_back_button).setOnClickListener { finish() }
        transportLabel = findViewById(R.id.net_transport_label)
        statusPill = findViewById(R.id.net_status_pill)
        heroDown = findViewById(R.id.net_hero_down)
        heroUp = findViewById(R.id.net_hero_up)
        speedGauge = findViewById(R.id.net_speed_gauge)
        peakStrip = findViewById(R.id.net_peak_strip)
        heroFooter = findViewById(R.id.net_hero_footer)
        tileDown = findViewById(R.id.net_tile_down)
        tileUp = findViewById(R.id.net_tile_up)
        tileMobileToday = findViewById(R.id.net_tile_mobile_today)
        tileWifiToday = findViewById(R.id.net_tile_wifi_today)

        rangeGroup = findViewById(R.id.net_range_group)
        metricGroup = findViewById(R.id.net_metric_group)
        customRangeLabel = findViewById(R.id.net_custom_range_label)
        scrubReadout = findViewById(R.id.net_scrub_readout)
        chartView = findViewById(R.id.net_chart_view)
        statAvg = findViewById(R.id.net_stat_avg)
        statPeak = findViewById(R.id.net_stat_peak)
        statTotal = findViewById(R.id.net_stat_total)

        usageAccessBanner = findViewById(R.id.net_usage_access_banner)
        topAppsContainer = findViewById(R.id.net_top_apps_container)
        hotspotStatusPill = findViewById(R.id.net_hotspot_status_pill)
        hotspotSummaryText = findViewById(R.id.net_hotspot_summary_text)

        hudSwitch = findViewById(R.id.net_hud_switch)
        hudOrientH = findViewById(R.id.net_hud_orient_h)
        hudOrientV = findViewById(R.id.net_hud_orient_v)
        hudAnchorGrid = findViewById(R.id.net_hud_anchor_grid)
        loggingSwitch = findViewById(R.id.net_logging_switch)
    }

    private fun setupControls() {
        chartView.onScrubListener = object : NetworkChartView.OnScrubListener {
            override fun onScrub(point: NetworkChartPoint?, formattedText: String?) {
                scrubReadout.text = formattedText ?: "Drag chart to inspect"
            }
        }

        findViewById<MaterialButton>(R.id.net_grant_usage_btn).setOnClickListener {
            try {
                startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            } catch (_: Exception) {
                Toast.makeText(this, R.string.network_usage_access_missing, Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<View>(R.id.net_apps_view_all).setOnClickListener {
            startActivity(
                Intent(this, HotspotAppUsageActivity::class.java)
                    .putExtra(HotspotAppUsageActivity.EXTRA_INITIAL_TAB, HotspotAppUsageActivity.TAB_APPS)
            )
        }

        findViewById<View>(R.id.net_hotspot_history_btn).setOnClickListener {
            startActivity(
                Intent(this, HotspotAppUsageActivity::class.java)
                    .putExtra(HotspotAppUsageActivity.EXTRA_INITIAL_TAB, HotspotAppUsageActivity.TAB_HOTSPOT)
            )
        }

        findViewById<MaterialButton>(R.id.net_export_csv_btn).setOnClickListener {
            val fileName = "upsidedown_network_${csvDateFmt.format(Date())}.csv"
            exportCsvLauncher.launch(fileName)
        }

        loggingSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
            val updated = prefsStore.load().copy(loggingEnabled = isChecked)
            prefsStore.save(updated)
            val svcIntent = Intent(this, NetworkMonitorService::class.java)
            if (isChecked) ContextCompat.startForegroundService(this, svcIntent) else stopService(svcIntent)
        }

        hudSwitch.setOnCheckedChangeListener { _, isChecked ->
            if (suppressSwitchCallbacks) return@setOnCheckedChangeListener
            if (isChecked && !Settings.canDrawOverlays(this)) {
                suppressSwitchCallbacks = true
                hudSwitch.isChecked = false
                suppressSwitchCallbacks = false
                Toast.makeText(this, R.string.network_overlay_needed, Toast.LENGTH_SHORT).show()
                startActivity(
                    Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:$packageName")
                    )
                )
                return@setOnCheckedChangeListener
            }
            val updated = prefsStore.load().copy(hudEnabled = isChecked)
            prefsStore.save(updated)
            val svcIntent = Intent(this, NetworkHudService::class.java)
            if (isChecked) ContextCompat.startForegroundService(this, svcIntent) else stopService(svcIntent)
        }

        hudOrientH.setOnClickListener { updateHudOrientation(HudOrientation.HORIZONTAL) }
        hudOrientV.setOnClickListener { updateHudOrientation(HudOrientation.VERTICAL) }
    }

    private fun updateHudOrientation(orientation: HudOrientation) {
        val prefs = prefsStore.load().copy(hudOrientation = orientation)
        prefsStore.save(prefs)
        styleOrientationPills(orientation)
        if (prefs.hudEnabled && Settings.canDrawOverlays(this)) {
            ContextCompat.startForegroundService(this, Intent(this, NetworkHudService::class.java))
        }
    }

    private fun syncPrefsToUi() {
        val prefs = prefsStore.load()
        suppressSwitchCallbacks = true
        loggingSwitch.isChecked = prefs.loggingEnabled
        hudSwitch.isChecked = prefs.hudEnabled && Settings.canDrawOverlays(this)
        suppressSwitchCallbacks = false
        styleOrientationPills(prefs.hudOrientation)
        buildAnchorGrid()
    }

    private fun styleOrientationPills(active: HudOrientation) {
        val density = resources.displayMetrics.density
        val radius = AppThemeManager.resolveDimenPx(this, R.attr.udButtonCornerRadius, 8f)
            .coerceAtMost(8f * density)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        listOf(hudOrientH to HudOrientation.HORIZONTAL, hudOrientV to HudOrientation.VERTICAL).forEach { (view, orient) ->
            val selected = orient == active
            if (monoFont != null) view.setTypeface(monoFont, Typeface.BOLD)
            view.setTextColor(
                if (selected) AppThemeManager.resolveColor(this, R.attr.udOnAccent)
                else AppThemeManager.resolveColor(this, R.attr.udInkMuted)
            )
            view.background = if (selected) {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radius
                    setColor(AppThemeManager.resolveColor(this@NetworkActivity, R.attr.udAccent))
                }
            } else {
                null
            }
        }
    }

    private fun buildAnchorGrid() {
        hudAnchorGrid.removeAllViews()
        val density = resources.displayMetrics.density
        val isPocket = AppThemeManager.isPocket(this)
        val active = prefsStore.load().hudPosition
        val cellSize = (22 * density).toInt()
        val margin = (3 * density).toInt()
        val accentColor = AppThemeManager.resolveColor(this, R.attr.udAccent)
        val idleColor = AppThemeManager.resolveColor(this, R.attr.udOutline)

        HudPosition.values().forEach { pos ->
            val dot = View(this).apply {
                val selected = pos == active
                background = GradientDrawable().apply {
                    if (isPocket) {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 4f * density
                    } else {
                        shape = GradientDrawable.OVAL
                    }
                    setColor(if (selected) accentColor else idleColor)
                }
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellSize
                    height = cellSize
                    setMargins(margin, margin, margin, margin)
                }
                contentDescription = pos.label
                setOnClickListener {
                    val prefs = prefsStore.load().copy(hudPosition = pos)
                    prefsStore.save(prefs)
                    buildAnchorGrid()
                    if (prefs.hudEnabled && Settings.canDrawOverlays(this@NetworkActivity)) {
                        ContextCompat.startForegroundService(
                            this@NetworkActivity,
                            Intent(this@NetworkActivity, NetworkHudService::class.java)
                        )
                    }
                }
            }
            hudAnchorGrid.addView(dot)
        }
    }

    private fun buildRangeSegments() {
        rangeGroup.removeAllViews()
        NetworkChartRange.values().forEach { range ->
            val chip = makeSegmentChip(range.label, range == selectedRange) {
                if (range == NetworkChartRange.CUSTOM) {
                    openCustomDatePicker()
                } else {
                    selectedRange = range
                    customRangeLabel.visibility = View.GONE
                    buildRangeSegments()
                    refreshHistoricalData()
                }
            }
            rangeGroup.addView(chip)
        }
    }

    private fun buildMetricSegments() {
        metricGroup.removeAllViews()
        NetworkChartMetric.values().forEach { metric ->
            val chip = makeSegmentChip(metric.label, metric == selectedMetric) {
                selectedMetric = metric
                buildMetricSegments()
                refreshHistoricalData()
            }
            metricGroup.addView(chip)
        }
    }

    private fun makeSegmentChip(label: String, selected: Boolean, onClick: () -> Unit): TextView {
        val density = resources.displayMetrics.density
        val radius = AppThemeManager.resolveDimenPx(this, R.attr.udButtonCornerRadius, 8f)
            .coerceAtMost(8f * density)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        return TextView(this).apply {
            text = label
            fontFeatureSettings = "tnum"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
            if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
            setPadding((12 * density).toInt(), (6 * density).toInt(), (12 * density).toInt(), (6 * density).toInt())
            setTextColor(
                if (selected) AppThemeManager.resolveColor(this@NetworkActivity, R.attr.udOnAccent)
                else AppThemeManager.resolveColor(this@NetworkActivity, R.attr.udInkMuted)
            )
            background = if (selected) {
                GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = radius
                    setColor(AppThemeManager.resolveColor(this@NetworkActivity, R.attr.udAccent))
                }
            } else {
                null
            }
            setOnClickListener { onClick() }
        }
    }

    private fun openCustomDatePicker() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Select history date range")
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            val startUtc = selection.first ?: return@addOnPositiveButtonClickListener
            val endUtc = selection.second ?: return@addOnPositiveButtonClickListener
            val offset = TimeZone.getDefault().getOffset(System.currentTimeMillis()).toLong()
            val startLocal = NetworkFormatPolicy.clampToDayStart(startUtc, offset)
            val endLocal = NetworkFormatPolicy.clampToDayEnd(endUtc, offset)
            customRange = CustomDateRange(startLocal, endLocal)
            selectedRange = NetworkChartRange.CUSTOM
            customRangeLabel.visibility = View.VISIBLE
            customRangeLabel.text = "${shortDateFmt.format(Date(startLocal))} – ${shortDateFmt.format(Date(endLocal))}"
            buildRangeSegments()
            refreshHistoricalData()
        }
        picker.show(supportFragmentManager, "network_date_range")
    }

    private fun activeWindowBounds(): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        if (selectedRange == NetworkChartRange.CUSTOM) {
            val cr = customRange
            if (cr != null) return cr.startMs to cr.endMs
        }
        val duration = selectedRange.durationMs ?: (7L * 24L * 60L * 60L * 1000L)
        return (now - duration) to now
    }

    private fun resetSpeedCounters() {
        lastTs = SystemClock.elapsedRealtime()
        lastRx = TrafficStats.getTotalRxBytes()
        lastTx = TrafficStats.getTotalTxBytes()
        smoothRxBps = 0L
        smoothTxBps = 0L
    }

    private fun refreshLiveSpeed() {
        val now = SystemClock.elapsedRealtime()
        val elapsed = (now - lastTs).coerceAtLeast(100L)
        val curRx = TrafficStats.getTotalRxBytes()
        val curTx = TrafficStats.getTotalTxBytes()

        val rawRxBps = NetworkFormatPolicy.speedBytesPerSec(
            NetworkFormatPolicy.safeDelta(lastRx, curRx),
            elapsed
        )
        val rawTxBps = NetworkFormatPolicy.speedBytesPerSec(
            NetworkFormatPolicy.safeDelta(lastTx, curTx),
            elapsed
        )
        // Instant rise on bursts, gentle decay so traffic doesn't jitter at 400ms polling
        smoothRxBps = if (rawRxBps >= smoothRxBps) rawRxBps else (smoothRxBps * 2L + rawRxBps) / 3L
        smoothTxBps = if (rawTxBps >= smoothTxBps) rawTxBps else (smoothTxBps * 2L + rawTxBps) / 3L
        val rxBps = smoothRxBps
        val txBps = smoothTxBps
        if (rawRxBps > peakDownBps) peakDownBps = rawRxBps

        lastTs = now
        lastRx = curRx
        lastTx = curTx

        val transport = repo.activeTransport()
        val hotspotOn = repo.isHotspotActive()
        transportLabel.text = if (hotspotOn) "${transport.label.uppercase()} · HOTSPOT ON" else transport.label.uppercase()
        statusPill.text = if (transport == TransportType.NONE) getString(R.string.network_status_offline) else "Active"
        statusPill.setTextColor(
            if (transport == TransportType.NONE) app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udInkMuted)
            else app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccent)
        )

        val downStr = NetworkFormatPolicy.formatSpeed(rxBps)
        val upStr = NetworkFormatPolicy.formatSpeed(txBps)
        heroDown.text = downStr
        heroUp.text = "↑ $upStr upload"
        tileDown.text = downStr
        tileUp.text = upStr
        peakStrip.text = "Peak session ${NetworkFormatPolicy.formatSpeed(peakDownBps)} · Live 0.4s refresh"

        val ratio = if (peakDownBps > 0L) (rxBps.toFloat() / max(peakDownBps, 1024L * 1024L).toFloat()) else 0f
        speedGauge.setState(ratio, NetworkFormatPolicy.formatSpeedCompact(rxBps), transport.label)

        hotspotStatusPill.text = if (hotspotOn) "Active" else "Idle"
        hotspotStatusPill.setTextColor(
            if (hotspotOn) app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccent)
            else app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        )
    }

    private fun refreshHistoricalData() {
        val (startMs, endMs) = activeWindowBounds()
        val now = System.currentTimeMillis()
        val tzOffset = TimeZone.getDefault().getOffset(now).toLong()
        val todayStart = NetworkFormatPolicy.clampToDayStart(now, tzOffset)
        val hasAccess = repo.hasUsageAccess()
        val isSpeed = selectedMetric == NetworkChartMetric.SPEED
        val useBars = !isSpeed
        val hotspotOnNow = repo.isHotspotActive()

        executor.execute {
            val samples = db.querySamplesBetween(startMs, endMs)
            val hourly = (endMs - startMs) <= 2L * 24L * 60L * 60L * 1000L

            val (points, analytics) = if (hasAccess && !isSpeed) {
                val nsmResult = if (hourly) {
                    repo.queryHourlyBuckets(startMs, endMs, selectedMetric)
                } else {
                    repo.queryDailyBuckets(startMs, endMs, selectedMetric)
                }
                if (nsmResult.first.isNotEmpty() && nsmResult.second.totalBytes > 0L) {
                    nsmResult
                } else {
                    NetworkChartPolicy.buildPoints(samples, selectedMetric, startMs, endMs) to
                        NetworkAnalyticsPolicy.computeRangeAnalytics(samples, startMs, endMs)
                }
            } else {
                NetworkChartPolicy.buildPoints(samples, selectedMetric, startMs, endMs) to
                    NetworkAnalyticsPolicy.computeRangeAnalytics(samples, startMs, endMs)
            }

            val (todayMobileNsm, todayWifiNsm) = if (hasAccess) repo.queryTotals(todayStart, now) else (0L to 0L)
            val todaySamples = db.querySamplesBetween(todayStart, now)
            val todayMobile = if (todayMobileNsm > 0L) todayMobileNsm else todaySamples.sumOf { it.mobileBytesTotal }
            val todayWifi = if (todayWifiNsm > 0L) todayWifiNsm else todaySamples.sumOf { it.wifiBytesTotal }
            val todayHotspotBytes = if (hasAccess) repo.queryHotspotBytes(todayStart, now) else 0L

            val topApps = if (hasAccess) repo.queryPerAppUsage(startMs, endMs).take(4) else emptyList()
            val sessions = db.queryHotspotSessions()
            val hotspotSummary = NetworkAnalyticsPolicy.computeHotspotSummary(sessions)

            runOnUiThread {
                chartView.setData(points, selectedMetric, hourly, useBars = useBars)
                statAvg.text = NetworkFormatPolicy.formatBytes(analytics.avgPerDayBytes)
                statPeak.text = NetworkFormatPolicy.formatBytes(analytics.peakDayBytes)
                statTotal.text = NetworkFormatPolicy.formatBytes(analytics.totalBytes)

                tileMobileToday.text = NetworkFormatPolicy.formatBytes(todayMobile)
                tileWifiToday.text = NetworkFormatPolicy.formatBytes(todayWifi)
                heroFooter.text = "Today · Mobile ${NetworkFormatPolicy.formatBytes(todayMobile)} · Wi-Fi ${NetworkFormatPolicy.formatBytes(todayWifi)}"

                usageAccessBanner.visibility = if (hasAccess) View.GONE else View.VISIBLE
                renderTopApps(topApps)

                hotspotSummaryText.text = when {
                    hotspotOnNow && todayHotspotBytes > 0L ->
                        "Hotspot active now · ${NetworkFormatPolicy.formatBytes(todayHotspotBytes)} used today (${hotspotSummary.sessionCount} logged sessions)"
                    hotspotOnNow ->
                        "Hotspot active now · Enable Usage logging to record duration & sessions."
                    sessions.isNotEmpty() -> {
                        val latest = sessions.first()
                        val tag = if (latest.deviceTag.isNotBlank()) latest.deviceTag else "Untagged"
                        "${hotspotSummary.sessionCount} sessions · Latest: $tag (${NetworkFormatPolicy.formatDuration(latest.durationMs)}, ${NetworkFormatPolicy.formatBytes(latest.bytesUsed)})"
                    }
                    todayHotspotBytes > 0L ->
                        "Today hotspot data: ${NetworkFormatPolicy.formatBytes(todayHotspotBytes)} · Enable Usage logging to record sessions."
                    else ->
                        "No hotspot sessions recorded yet. Enable Usage logging to track sessions automatically."
                }
            }
        }
    }

    private fun renderTopApps(apps: List<AppUsageItem>) {
        topAppsContainer.removeAllViews()
        if (apps.isEmpty()) return
        val maxBytes = apps.maxOf { it.totalBytes }.coerceAtLeast(1L)
        val density = resources.displayMetrics.density
        val inkColor = AppThemeManager.resolveColor(this, R.attr.udInk)
        val mutedColor = AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val accentColor = AppThemeManager.resolveColor(this, R.attr.udAccent)
        val elevatedColor = AppThemeManager.resolveColor(this, R.attr.udCardElevated)
        val bodyFont = AppThemeManager.resolveFont(this, R.attr.udFontBody)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        val barCorner = AppThemeManager.resolveDimenPx(this, R.attr.udChipCornerRadius, 4f)
            .coerceAtMost(4f * density)

        for (app in apps) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, (6 * density).toInt(), 0, (6 * density).toInt())
            }
            val header = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val name = TextView(this).apply {
                text = app.appLabel
                setTextColor(inkColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                if (bodyFont != null) typeface = bodyFont
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                maxLines = 1
            }
            val total = TextView(this).apply {
                text = NetworkFormatPolicy.formatBytes(app.totalBytes)
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                fontFeatureSettings = "tnum"
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
            }
            header.addView(name)
            header.addView(total)

            val barTrack = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    (5 * density).toInt()
                ).apply { topMargin = (4 * density).toInt() }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = barCorner
                    setColor(elevatedColor)
                }
            }
            val mobileWeight = app.mobileBytes.toFloat() / maxBytes.toFloat()
            val wifiWeight = app.wifiBytes.toFloat() / maxBytes.toFloat()
            if (mobileWeight > 0f) {
                barTrack.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, mobileWeight)
                    setBackgroundColor(accentColor)
                })
            }
            if (wifiWeight > 0f) {
                barTrack.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, wifiWeight)
                    setBackgroundColor(mutedColor)
                })
            }
            val remain = (1f - mobileWeight - wifiWeight).coerceAtLeast(0f)
            if (remain > 0f) {
                barTrack.addView(View(this).apply {
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, remain)
                })
            }

            row.addView(header)
            row.addView(barTrack)
            topAppsContainer.addView(row)
        }
    }

    private fun writeCsvExport(uri: Uri) {
        val (startMs, endMs) = activeWindowBounds()
        executor.execute {
            val samples = db.querySamplesBetween(startMs, endMs)
            val sessions = db.queryHotspotSessionsBetween(startMs, endMs)
            val payload = NetworkAnalyticsPolicy.buildSamplesCsv(samples) +
                "\n# Hotspot Sessions\n" +
                NetworkAnalyticsPolicy.buildHotspotCsv(sessions)
            val ok = try {
                contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
                true
            } catch (_: Exception) {
                false
            }
            runOnUiThread {
                Toast.makeText(
                    this,
                    if (ok) "Exported ${samples.size} samples & ${sessions.size} hotspot sessions" else "CSV export failed",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    companion object {
        private const val SPEED_POLL_MS = 400L
        private const val INITIAL_SAMPLE_DELAY_MS = 250L
    }
}
