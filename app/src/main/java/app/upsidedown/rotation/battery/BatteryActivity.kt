package app.upsidedown.rotation.battery

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.GridLayout
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import app.upsidedown.rotation.R
import app.upsidedown.rotation.standby.StandByBatteryFormatter
import app.upsidedown.rotation.theme.InstrumentDialogHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class BatteryActivity : AppCompatActivity() {
    private lateinit var batteryManager: BatteryManager
    private lateinit var database: BatteryLogDatabase
    private lateinit var prefsStore: BatteryPreferencesStore
    private lateinit var prefs: BatteryPreferences

    private lateinit var deviceModel: TextView
    private lateinit var statusPill: TextView
    private lateinit var etaStrip: View
    private lateinit var etaText: TextView
    private lateinit var etaFinishTime: TextView
    private lateinit var heroPercent: TextView
    private lateinit var heroWattage: TextView
    private lateinit var speedLabel: TextView
    private lateinit var ringGauge: BatteryRingGaugeView
    private lateinit var heroMetaFooter: TextView
    private lateinit var heroBar: ProgressBar
    private var designCapacityMah: Int? = null
    private lateinit var currentValue: TextView
    private lateinit var tempValue: TextView
    private lateinit var voltageValue: TextView
    private lateinit var sourceValue: TextView
    private lateinit var healthValue: TextView
    private lateinit var techValue: TextView
    private lateinit var cyclesRow: View
    private lateinit var cyclesValue: TextView

    private lateinit var rangeRow: LinearLayout
    private lateinit var metricRow: LinearLayout
    private lateinit var scrubReadout: TextView
    private lateinit var chartView: BatteryChartView
    private lateinit var tempOverlaySwitch: MaterialSwitch

    private lateinit var tileSessions: TextView
    private lateinit var tilePeakTemp: TextView
    private lateinit var tileAvgCharge: TextView
    private lateinit var analyticsSubline: TextView

    private lateinit var loggingSwitch: MaterialSwitch
    private lateinit var autoModeSwitch: MaterialSwitch
    private lateinit var hudSwitch: MaterialSwitch
    private lateinit var hudAnchorSummary: TextView
    private lateinit var hudGrid: GridLayout
    private lateinit var hudHorizontalButton: MaterialButton
    private lateinit var hudVerticalButton: MaterialButton

    private val rangeButtons = mutableMapOf<ChartRange, MaterialButton>()
    private val metricButtons = mutableMapOf<ChartMetric, MaterialButton>()
    private val hudPosViews = mutableMapOf<HudPosition, View>()

    private var selectedRange = ChartRange.H24
    private var selectedMetric = ChartMetric.LEVEL
    private var showTempOverlay = true
    private var lastSummary = BatteryAnalyticsSummary(0, null, null, null, 0, 0)
    private var lastBatteryIntent: Intent? = null
    private var batteryReceiverRegistered = false
    private var logReceiverRegistered = false
    private var bindingControls = false

    private val handler = Handler(Looper.getMainLooper())
    private val refreshRunnable = object : Runnable {
        override fun run() {
            val fresh = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ?: lastBatteryIntent
            if (fresh != null) {
                lastBatteryIntent = fresh
                renderLive(fresh)
            }
            handler.postDelayed(this, 2000L)
        }
    }

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                lastBatteryIntent = intent
                renderLive(intent)
            }
        }
    }

    private val logUpdateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == BatteryLogService.ACTION_LOG_UPDATED) {
                refreshHistory()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        app.upsidedown.rotation.theme.AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_battery)
        batteryManager = getSystemService(BatteryManager::class.java)
        database = BatteryLogDatabase(this)
        prefsStore = BatteryPreferencesStore(
            getSharedPreferences(BatteryPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        prefs = prefsStore.load()

        bindViews()
        buildRangeAndMetricButtons()
        buildHudGrid()
        wireControls()
        renderControls()
        refreshHistory()
        app.upsidedown.rotation.theme.AppThemeManager.applyChrome(this)
    }

    override fun onStart() {
        super.onStart()
        val sticky = registerReceiver(batteryReceiver, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        if (sticky != null) {
            lastBatteryIntent = sticky
            renderLive(sticky)
        }
        batteryReceiverRegistered = true

        ContextCompat.registerReceiver(
            this,
            logUpdateReceiver,
            IntentFilter(BatteryLogService.ACTION_LOG_UPDATED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        logReceiverRegistered = true

        refreshHistory()
        app.upsidedown.rotation.widgets.WidgetUpdater.refreshAll(this)
        handler.postDelayed(refreshRunnable, 2000L)
    }

    override fun onStop() {
        handler.removeCallbacks(refreshRunnable)
        if (batteryReceiverRegistered) {
            unregisterReceiver(batteryReceiver)
            batteryReceiverRegistered = false
        }
        if (logReceiverRegistered) {
            unregisterReceiver(logUpdateReceiver)
            logReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onDestroy() {
        database.close()
        super.onDestroy()
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQUEST_EXPORT_CSV && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            exportCsvTo(uri)
        }
    }

    private fun bindViews() {
        deviceModel = findViewById(R.id.battery_device_model)
        statusPill = findViewById(R.id.battery_status_pill)
        etaStrip = findViewById(R.id.battery_eta_strip)
        etaText = findViewById(R.id.battery_eta_text)
        etaFinishTime = findViewById(R.id.battery_eta_finish_time)
        heroPercent = findViewById(R.id.battery_hero_percent)
        heroWattage = findViewById(R.id.battery_hero_wattage)
        speedLabel = findViewById(R.id.battery_speed_label)
        ringGauge = findViewById(R.id.battery_ring_gauge)
        heroMetaFooter = findViewById(R.id.battery_hero_meta_footer)
        heroBar = findViewById(R.id.battery_hero_bar)
        designCapacityMah = readDesignCapacityMah()
        deviceModel.text = BatteryHealthPolicy.formatDeviceModel(Build.MANUFACTURER, Build.MODEL)
        currentValue = findViewById(R.id.battery_current_value)
        tempValue = findViewById(R.id.battery_temp_value)
        voltageValue = findViewById(R.id.battery_voltage_value)
        sourceValue = findViewById(R.id.battery_source_value)
        healthValue = findViewById(R.id.battery_health_value)
        techValue = findViewById(R.id.battery_tech_value)
        cyclesRow = findViewById(R.id.battery_cycles_row)
        cyclesValue = findViewById(R.id.battery_cycles_value)

        rangeRow = findViewById(R.id.battery_range_row)
        metricRow = findViewById(R.id.battery_metric_row)
        scrubReadout = findViewById(R.id.battery_scrub_readout)
        chartView = findViewById(R.id.battery_chart_view)
        tempOverlaySwitch = findViewById(R.id.switch_temp_overlay)

        tileSessions = findViewById(R.id.battery_tile_sessions)
        tilePeakTemp = findViewById(R.id.battery_tile_peak_temp)
        tileAvgCharge = findViewById(R.id.battery_tile_avg_charge)
        analyticsSubline = findViewById(R.id.battery_analytics_subline)

        loggingSwitch = findViewById(R.id.switch_battery_logging)
        autoModeSwitch = findViewById(R.id.switch_battery_auto_mode)
        hudSwitch = findViewById(R.id.switch_battery_hud)
        hudAnchorSummary = findViewById(R.id.hud_anchor_summary)
        hudGrid = findViewById(R.id.hud_position_grid)
        hudHorizontalButton = findViewById(R.id.hud_layout_horizontal)
        hudVerticalButton = findViewById(R.id.hud_layout_vertical)

        findViewById<View>(R.id.battery_back_button).setOnClickListener { finish() }
        chartView.onScrubListener = object : BatteryChartView.OnScrubListener {
            override fun onScrub(sample: BatterySample?, formattedText: String?) {
                scrubReadout.text = formattedText ?: getString(R.string.battery_chart_hint)
            }
        }
    }

    private fun buildRangeAndMetricButtons() {
        val density = resources.displayMetrics.density
        val buttonRadius = app.upsidedown.rotation.theme.AppThemeManager.resolveDimenPx(this, R.attr.udButtonCornerRadius, 8f).toInt()
        val monoFont = app.upsidedown.rotation.theme.AppThemeManager.resolveFont(this, R.attr.udFontMono)
        rangeRow.removeAllViews()
        ChartRange.values().forEachIndexed { idx, range ->
            val btn = MaterialButton(this).apply {
                text = range.label
                textSize = 11f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                minHeight = (36 * density).toInt()
                cornerRadius = buttonRadius
                strokeWidth = (1f * density).toInt().coerceAtLeast(1)
                insetTop = 0
                insetBottom = 0
                if (monoFont != null) setTypeface(monoFont, android.graphics.Typeface.BOLD)
                setPadding((4 * density).toInt(), 0, (4 * density).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    if (idx > 0) marginStart = (4 * density).toInt()
                }
                setOnClickListener {
                    selectedRange = range
                    renderChipSelections()
                    refreshHistory()
                }
            }
            rangeButtons[range] = btn
            rangeRow.addView(btn)
        }

        metricRow.removeAllViews()
        ChartMetric.values().forEachIndexed { idx, metric ->
            val btn = MaterialButton(this).apply {
                text = metric.label
                textSize = 11f
                isAllCaps = false
                minWidth = 0
                minimumWidth = 0
                minHeight = (34 * density).toInt()
                cornerRadius = buttonRadius
                strokeWidth = (1f * density).toInt().coerceAtLeast(1)
                insetTop = 0
                insetBottom = 0
                if (monoFont != null) setTypeface(monoFont, android.graphics.Typeface.BOLD)
                setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (idx > 0) marginStart = (6 * density).toInt()
                }
                setOnClickListener {
                    selectedMetric = metric
                    renderChipSelections()
                    refreshHistory()
                }
            }
            metricButtons[metric] = btn
            metricRow.addView(btn)
        }
    }

    private fun buildHudGrid() {
        val density = resources.displayMetrics.density
        val cellW = (24 * density).toInt()
        val cellH = (12 * density).toInt()
        val margin = (3 * density).toInt()
        hudGrid.removeAllViews()
        hudPosViews.clear()
        HudPosition.values().forEachIndexed { idx, pos ->
            val pill = View(this).apply {
                contentDescription = pos.label
                isClickable = true
                isFocusable = true
                layoutParams = GridLayout.LayoutParams().apply {
                    width = cellW
                    height = cellH
                    columnSpec = GridLayout.spec(idx % 3)
                    rowSpec = GridLayout.spec(idx / 3)
                    setMargins(margin, margin, margin, margin)
                }
                setOnClickListener {
                    updatePrefs(prefs.copy(hudPosition = pos))
                    sendBroadcast(Intent(BatteryHudService.ACTION_REFRESH_LAYOUT).setPackage(packageName))
                }
            }
            hudPosViews[pos] = pill
            hudGrid.addView(pill)
        }
    }

    private fun wireControls() {
        tempOverlaySwitch.setOnCheckedChangeListener { _, checked ->
            showTempOverlay = checked
            refreshHistory()
        }
        loggingSwitch.setOnCheckedChangeListener { _, checked ->
            if (bindingControls) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(loggingEnabled = checked))
            BatteryLogService.sync(this, checked)
        }
        autoModeSwitch.setOnCheckedChangeListener { _, checked ->
            if (bindingControls) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(autoMode = checked))
        }
        hudSwitch.setOnCheckedChangeListener { _, checked ->
            if (bindingControls) return@setOnCheckedChangeListener
            if (checked && !Settings.canDrawOverlays(this)) {
                bindingControls = true
                hudSwitch.isChecked = false
                bindingControls = false
                startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                return@setOnCheckedChangeListener
            }
            updatePrefs(prefs.copy(hudEnabled = checked))
            BatteryHudService.sync(this, checked)
        }
        hudHorizontalButton.setOnClickListener {
            updatePrefs(prefs.copy(hudOrientation = HudOrientation.HORIZONTAL))
            sendBroadcast(Intent(BatteryHudService.ACTION_REFRESH_LAYOUT).setPackage(packageName))
        }
        hudVerticalButton.setOnClickListener {
            updatePrefs(prefs.copy(hudOrientation = HudOrientation.VERTICAL))
            sendBroadcast(Intent(BatteryHudService.ACTION_REFRESH_LAYOUT).setPackage(packageName))
        }
        findViewById<View>(R.id.button_export_csv).setOnClickListener {
            val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                addCategory(Intent.CATEGORY_OPENABLE)
                type = "text/csv"
                putExtra(Intent.EXTRA_TITLE, "upsidedown-battery-log.csv")
            }
            @Suppress("DEPRECATION")
            startActivityForResult(intent, REQUEST_EXPORT_CSV)
        }
        findViewById<View>(R.id.button_clear_logs).setOnClickListener {
            InstrumentDialogHelper.builder(this)
                .setTitle(R.string.battery_clear_confirm_title)
                .setMessage(R.string.battery_clear_confirm_message)
                .setPositiveButton(R.string.battery_clear_logs) { _, _ ->
                    database.clearAll()
                    refreshHistory()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
    }

    private fun updatePrefs(next: BatteryPreferences) {
        prefs = next
        prefsStore.save(next)
        renderControls()
    }

    private fun renderControls() {
        bindingControls = true
        tempOverlaySwitch.isChecked = showTempOverlay
        loggingSwitch.isChecked = prefs.loggingEnabled
        autoModeSwitch.isChecked = prefs.autoMode
        hudSwitch.isChecked = prefs.hudEnabled
        bindingControls = false
        renderChipSelections()
    }

    private fun renderChipSelections() {
        val density = resources.displayMetrics.density
        val activeBg = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
        val activeInk = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udOnAccentContainer)
        val activeStroke = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccent)
        val idleBg = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udCardElevated)
        val idleInk = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val idleStroke = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udOutline)
        val pillCorner = app.upsidedown.rotation.theme.AppThemeManager.resolveDimenPx(this, R.attr.udChipCornerRadius, 4f)
            .coerceAtMost(6f * density)

        rangeButtons.forEach { (range, btn) ->
            val active = range == selectedRange
            btn.backgroundTintList = ColorStateList.valueOf(if (active) activeBg else idleBg)
            btn.strokeColor = ColorStateList.valueOf(if (active) activeStroke else idleStroke)
            btn.setTextColor(if (active) activeInk else idleInk)
        }
        metricButtons.forEach { (metric, btn) ->
            val active = metric == selectedMetric
            btn.backgroundTintList = ColorStateList.valueOf(if (active) activeBg else idleBg)
            btn.strokeColor = ColorStateList.valueOf(if (active) activeStroke else idleStroke)
            btn.setTextColor(if (active) activeInk else idleInk)
        }
        hudPosViews.forEach { (pos, pill) ->
            val active = pos == prefs.hudPosition
            pill.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = pillCorner
                setColor(if (active) activeBg else idleBg)
                if (active) setStroke((1 * density).toInt().coerceAtLeast(1), activeStroke)
            }
        }
        hudAnchorSummary.text = "Overlay anchor · ${prefs.hudPosition.label}"
        val isHoriz = prefs.hudOrientation == HudOrientation.HORIZONTAL
        hudHorizontalButton.backgroundTintList = ColorStateList.valueOf(if (isHoriz) activeBg else idleBg)
        hudHorizontalButton.strokeColor = ColorStateList.valueOf(if (isHoriz) activeStroke else idleStroke)
        hudHorizontalButton.setTextColor(if (isHoriz) activeInk else idleInk)
        hudVerticalButton.backgroundTintList = ColorStateList.valueOf(if (!isHoriz) activeBg else idleBg)
        hudVerticalButton.strokeColor = ColorStateList.valueOf(if (!isHoriz) activeStroke else idleStroke)
        hudVerticalButton.setTextColor(if (!isHoriz) activeInk else idleInk)
    }

    private fun refreshHistory() {
        val cutoff = System.currentTimeMillis() - selectedRange.durationMs
        val samples = try {
            database.querySince(cutoff)
        } catch (_: Exception) {
            emptyList()
        }
        chartView.setData(samples, selectedMetric, showTempOverlay)

        lastSummary = BatteryAnalyticsPolicy.summarize(samples)
        tileSessions.text = lastSummary.chargeSessions.toString()
        tilePeakTemp.text = lastSummary.maxTempTenthsC?.let { StandByBatteryFormatter.formatTemperatureCelsius(it) } ?: "--"
        tileAvgCharge.text = lastSummary.avgChargeDurationMinutes?.let { BatteryHealthPolicy.formatDurationMinutes(it) } ?: "--"
        val drainStr = lastSummary.avgDischargeRatePctPerHr?.let { String.format(Locale.US, "%.1f%%/hr drain", it) } ?: "Log usage for drain rate"
        analyticsSubline.text = "$drainStr  ·  ${lastSummary.totalSamples} samples  ·  ${lastSummary.topUps} top-ups"
    }

    private fun exportCsvTo(uri: Uri) {
        try {
            val all = database.querySince(0L)
            val csv = BatteryAnalyticsPolicy.toCsv(all)
            contentResolver.openOutputStream(uri)?.use { it.write(csv.toByteArray(Charsets.UTF_8)) }
            Toast.makeText(this, R.string.battery_exported_toast, Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(this, e.message ?: getString(R.string.operation_failed), Toast.LENGTH_SHORT).show()
        }
    }

    private fun renderLive(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val full = status == BatteryManager.BATTERY_STATUS_FULL

        val rawCurrent = batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        val currentMa = BatteryHealthPolicy.normalizeCurrentMa(rawCurrent)
            ?: BatteryHealthPolicy.normalizeCurrentMa(
                batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
            )
        val voltageMv = BatteryHealthPolicy.normalizeVoltageMv(
            intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        )
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val health = intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN)
        val tech = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)?.takeIf { it.isNotBlank() } ?: "--"

        val rawWatts = BatteryHealthPolicy.rawWattage(currentMa, voltageMv)
        heroPercent.text = "$percent%"
        heroBar.progress = percent
        ringGauge.percent = percent
        heroWattage.text = if (charging) {
            BatteryHealthPolicy.estimateWattage(currentMa, voltageMv) ?: "-- W"
        } else {
            "Battery"
        }
        val speed = if (charging && !full) BatteryHealthPolicy.chargingSpeedLabel(rawWatts) else null
        speedLabel.text = speed.orEmpty()
        speedLabel.visibility = if (speed != null) View.VISIBLE else View.GONE

        statusPill.text = when {
            full -> getString(R.string.battery_status_full)
            charging && speed != null -> "${getString(R.string.standby_charging)} · $speed"
            charging -> getString(R.string.standby_charging)
            else -> getString(R.string.standby_discharging)
        }
        statusPill.setTextColor(
            if (charging) app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udOnAccentContainer)
            else app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        )
        statusPill.backgroundTintList = ColorStateList.valueOf(
            if (charging) app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
            else app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udCardElevated)
        )

        val finishFormat = SimpleDateFormat("h:mm a", Locale.getDefault())
        val osRemainMs = if (charging && !full && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            batteryManager.computeChargeTimeRemaining()
        } else -1L
        val chargeRemainMin = when {
            full -> null
            charging && osRemainMs > 0L -> (osRemainMs / 60_000L).coerceAtLeast(1L)
            charging -> BatteryHealthPolicy.estimateChargeMinutesToFull(percent, currentMa, designCapacityMah)
            else -> null
        }
        val dischargeRemainMin = if (!charging) {
            BatteryHealthPolicy.estimateDischargeMinutesLeft(percent, lastSummary.avgDischargeRatePctPerHr)
        } else null

        when {
            full -> {
                etaStrip.visibility = View.VISIBLE
                etaText.text = "Battery fully charged"
                etaFinishTime.text = ""
            }
            chargeRemainMin != null -> {
                etaStrip.visibility = View.VISIBLE
                etaText.text = "Full in ${BatteryHealthPolicy.formatDurationMinutes(chargeRemainMin)}"
                etaFinishTime.text = "Est. ${finishFormat.format(Date(System.currentTimeMillis() + chargeRemainMin * 60_000L))}"
            }
            dischargeRemainMin != null -> {
                etaStrip.visibility = View.VISIBLE
                etaText.text = "~${BatteryHealthPolicy.formatDurationMinutes(dischargeRemainMin)} left"
                etaFinishTime.text = "Based on avg drain"
            }
            else -> {
                etaStrip.visibility = View.VISIBLE
                etaText.text = if (charging) "Estimating charge time..." else "Log usage for time left"
                etaFinishTime.text = ""
            }
        }

        val healthLabel = BatteryHealthPolicy.healthLabel(health)
        val cyclesPart = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val c = intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)
            if (c >= 0) "$c cycles" else null
        } else null
        heroMetaFooter.text = buildList {
            designCapacityMah?.let { add("$it mAh") }
            add(healthLabel)
            if (tech != "--") add(tech)
            cyclesPart?.let { add(it) }
        }.joinToString("  ·  ")

        currentValue.text = if (currentMa != null) "$currentMa mA" else "--"
        tempValue.text = StandByBatteryFormatter.formatTemperatureCelsius(tempTenths) ?: "--"
        voltageValue.text = BatteryHealthPolicy.formatVoltage(voltageMv) ?: "--"
        sourceValue.text = BatteryHealthPolicy.pluggedLabel(plugged)
        healthValue.text = BatteryHealthPolicy.healthLabel(health)
        techValue.text = tech

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            val cycles = intent.getIntExtra(BatteryManager.EXTRA_CYCLE_COUNT, -1)
            if (cycles >= 0) {
                cyclesRow.visibility = View.VISIBLE
                cyclesValue.text = cycles.toString()
            } else {
                cyclesRow.visibility = View.GONE
            }
        }
    }

    private fun readDesignCapacityMah(): Int? = try {
        val powerProfileClass = Class.forName("com.android.internal.os.PowerProfile")
        val instance = powerProfileClass.getConstructor(Context::class.java).newInstance(this)
        val capacity = powerProfileClass
            .getMethod("getBatteryCapacity")
            .invoke(instance) as? Double
        capacity?.toInt()?.takeIf { it in 1000..15_000 }
    } catch (_: Exception) {
        null
    }

    private companion object {
        const val REQUEST_EXPORT_CSV = 4001
    }
}
