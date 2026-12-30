package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils
import app.upsidedown.rotation.R
import app.upsidedown.rotation.network.NetworkFormatPolicy
import app.upsidedown.rotation.theme.AppThemeManager
import com.google.android.material.button.MaterialButton
import java.util.concurrent.Executors

class WidgetsActivity : AppCompatActivity() {

    private lateinit var store: WidgetPreferencesStore
    private val executor = Executors.newSingleThreadExecutor()
    private var snapshot = WidgetSnapshot(
        rotationMode = null,
        standByEnabled = false,
        standBySubtitle = "Digital · Teal",
        batteryPercent = 0,
        isCharging = false,
        wattageText = "-- W",
        peakWattageText = "--W",
        voltageText = "-- V",
        currentText = "-- mA",
        tempText = "--°C",
        healthText = "Unknown",
        speedLabel = "--",
        etaText = "Discharging",
        mobileTodayBytes = 0L,
        wifiTodayBytes = 0L,
        hotspotActive = false,
        hotspotSessionBytes = 0L,
        hotspotElapsedMs = 0L,
        hasUsageAccess = false,
        transportLabel = "Offline",
        downSpeedBps = 0L,
        upSpeedBps = 0L,
        networkLoggingEnabled = false,
        batteryHudEnabled = false,
        networkHudEnabled = false,
        batteryHistory = emptyList(),
        dailyDataBuckets = emptyList(),
        focusState = FocusWidgetState()
    )
    private var previewStackIdx = 0

    private lateinit var activeCountView: TextView
    private lateinit var previewStackRoot: LinearLayout
    private lateinit var previewStackIcon: ImageView
    private lateinit var previewStackKicker: TextView
    private lateinit var previewStackTitle: TextView
    private lateinit var previewStackSub: TextView
    private lateinit var previewStackDots: TextView
    private lateinit var previewStackNext: TextView
    private lateinit var previewBatteryRoot: LinearLayout
    private lateinit var previewBatteryArc: ImageView
    private lateinit var previewBatteryMeta: TextView
    private lateinit var previewRotIcon: ImageView
    private lateinit var previewRotLabel: TextView
    private lateinit var previewRotCycle: TextView

    private lateinit var accentRow: LinearLayout
    private lateinit var surfaceRow: LinearLayout
    private lateinit var stackCardsRow: LinearLayout
    private lateinit var placedStacksContainer: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        app.upsidedown.rotation.theme.AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_widgets)

        store = WidgetPreferencesStore(
            getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )

        findViewById<MaterialButton>(R.id.widgets_back_button).setOnClickListener { finish() }
        activeCountView = findViewById(R.id.widgets_active_count)
        previewStackRoot = findViewById(R.id.preview_stack_root)
        previewStackIcon = findViewById(R.id.preview_stack_icon)
        previewStackKicker = findViewById(R.id.preview_stack_kicker)
        previewStackTitle = findViewById(R.id.preview_stack_title)
        previewStackSub = findViewById(R.id.preview_stack_sub)
        previewStackDots = findViewById(R.id.preview_stack_dots)
        previewStackNext = findViewById(R.id.preview_stack_next)
        previewBatteryRoot = findViewById(R.id.preview_battery_root)
        previewBatteryArc = findViewById(R.id.preview_battery_arc)
        previewBatteryMeta = findViewById(R.id.preview_battery_meta)
        previewRotIcon = findViewById(R.id.preview_rot_icon)
        previewRotLabel = findViewById(R.id.preview_rot_label)
        previewRotCycle = findViewById(R.id.preview_rot_cycle)

        accentRow = findViewById(R.id.widget_accent_row)
        surfaceRow = findViewById(R.id.widget_surface_row)
        stackCardsRow = findViewById(R.id.widget_stack_cards_row)
        placedStacksContainer = findViewById(R.id.widget_placed_stacks_container)

        findViewById<TextView>(R.id.preview_stack_prev).setOnClickListener { stepPreview(-1) }
        findViewById<TextView>(R.id.preview_stack_next).setOnClickListener { stepPreview(1) }

        findViewById<MaterialButton>(R.id.pin_stack_btn).setOnClickListener {
            pinWidget(SmartStackWidgetProvider::class.java, getString(R.string.widget_stack_label))
        }
        findViewById<MaterialButton>(R.id.pin_rotation_btn).setOnClickListener {
            pinWidget(RotationWidgetProvider::class.java, getString(R.string.widget_rotation_label))
        }
        findViewById<MaterialButton>(R.id.pin_battery_btn).setOnClickListener {
            pinWidget(BatteryWidgetProvider::class.java, getString(R.string.widget_battery_label))
        }
        findViewById<MaterialButton>(R.id.pin_data_btn).setOnClickListener {
            pinWidget(DataWidgetProvider::class.java, getString(R.string.widget_data_label))
        }
        findViewById<MaterialButton>(R.id.pin_bento_btn).setOnClickListener {
            pinWidget(BentoWidgetProvider::class.java, getString(R.string.widget_bento_label))
        }
        populateNewWidgetCards()
        app.upsidedown.rotation.theme.AppThemeManager.applyChrome(this)
    }

    private fun populateNewWidgetCards() {
        val container = findViewById<LinearLayout>(R.id.new_widgets_container)
        container.removeAllViews()
        val density = resources.displayMetrics.density
        val cardRadius = AppThemeManager.resolveDimenPx(this, R.attr.udCardCornerRadius, 10f)
        val chipRadius = AppThemeManager.resolveDimenPx(this, R.attr.udChipCornerRadius, 4f).toInt()
        val cardBg = AppThemeManager.resolveColor(this, R.attr.udCardSurface)
        val outlineColor = AppThemeManager.resolveColor(this, R.attr.udOutline)
        val inkColor = AppThemeManager.resolveColor(this, R.attr.udInk)
        val mutedColor = AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val bgColor = AppThemeManager.resolveColor(this, R.attr.udBackground)
        val accentContainer = AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
        val bodyFont = AppThemeManager.resolveFont(this, R.attr.udFontBody)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        val entries = listOf(
            Triple(BatterySparklineWidgetProvider::class.java, R.string.widget_sparkline_label, R.string.widget_sparkline_desc),
            Triple(ChargingGaugeWidgetProvider::class.java, R.string.widget_charging_label, R.string.widget_charging_desc),
            Triple(StandByStripWidgetProvider::class.java, R.string.widget_standby_strip_label, R.string.widget_standby_strip_desc),
            Triple(DataSevenDayWidgetProvider::class.java, R.string.widget_data_7day_label, R.string.widget_data_7day_desc),
            Triple(FocusTimerWidgetProvider::class.java, R.string.widget_focus_label, R.string.widget_focus_desc),
            Triple(HotspotWidgetProvider::class.java, R.string.widget_hotspot_label, R.string.widget_hotspot_desc),
            Triple(NetworkSpeedPillWidgetProvider::class.java, R.string.widget_speed_pill_label, R.string.widget_speed_pill_desc),
            Triple(BatteryTempBadgeWidgetProvider::class.java, R.string.widget_temp_badge_label, R.string.widget_temp_badge_desc),
            Triple(QuickTileAutoRotateProvider::class.java, R.string.widget_tile_auto_label, R.string.widget_quick_tile_desc),
            Triple(QuickTileFlipProvider::class.java, R.string.widget_tile_flip_label, R.string.widget_quick_tile_desc),
            Triple(QuickTileBatteryHudProvider::class.java, R.string.widget_tile_bat_hud_label, R.string.widget_quick_tile_desc),
            Triple(QuickTileNetworkHudProvider::class.java, R.string.widget_tile_net_hud_label, R.string.widget_quick_tile_desc),
            Triple(QuickTileStandByProvider::class.java, R.string.widget_tile_standby_label, R.string.widget_quick_tile_desc)
        )
        entries.forEach { (cls, titleRes, descRes) ->
            val card = com.google.android.material.card.MaterialCardView(this).apply {
                radius = cardRadius
                setCardBackgroundColor(cardBg)
                strokeWidth = (1 * density).toInt().coerceAtLeast(1)
                strokeColor = outlineColor
                cardElevation = 0f
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = (10 * density).toInt() }
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val p = (16 * density).toInt()
                setPadding(p, p, p, p)
            }
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val titleView = TextView(this).apply {
                text = getString(titleRes)
                setTextColor(inkColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f)
                if (bodyFont != null) setTypeface(bodyFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
            }
            val descView = TextView(this).apply {
                text = getString(descRes)
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                if (bodyFont != null) typeface = bodyFont
                setPadding(0, (2 * density).toInt(), 0, 0)
            }
            textCol.addView(titleView)
            textCol.addView(descView)
            val addBtn = MaterialButton(this).apply {
                text = getString(R.string.widget_add_btn)
                isAllCaps = true
                letterSpacing = 0.06f
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD)
                backgroundTintList = ColorStateList.valueOf(inkColor)
                setTextColor(bgColor)
                rippleColor = ColorStateList.valueOf(accentContainer)
                strokeWidth = 0
                elevation = 0f
                stateListAnimator = null
                cornerRadius = chipRadius
                insetTop = 0
                insetBottom = 0
                minWidth = (64 * density).toInt()
                minimumWidth = (64 * density).toInt()
                setPadding((16 * density).toInt(), 0, (16 * density).toInt(), 0)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    (38 * density).toInt()
                ).apply { marginStart = (10 * density).toInt() }
                setOnClickListener { pinWidget(cls, getString(titleRes)) }
            }
            row.addView(textCol)
            row.addView(addBtn)
            card.addView(row)
            container.addView(card)
        }
    }

    override fun onResume() {
        super.onResume()
        renderAll()
        executor.execute {
            val loaded = WidgetDataLoader.load(this)
            runOnUiThread {
                snapshot = loaded
                renderPreview()
            }
        }
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun stepPreview(delta: Int) {
        val cards = store.loadGlobalStyle().stackCards
        previewStackIdx = (previewStackIdx + delta + cards.size) % cards.size
        renderPreview()
    }

    private fun renderAll() {
        renderPreview()
        renderControls()
        renderPlacedStacks()
    }

    private fun renderPreview() {
        val style = store.loadGlobalStyle()
        val accentInt = style.accent.resolveColor(this)
        val bgRes = when (style.surface) {
            WidgetSurface.DARK -> R.drawable.bg_widget_instrument
            WidgetSurface.ELEVATED -> R.drawable.bg_widget_surface_elevated
            WidgetSurface.OLED -> R.drawable.bg_widget_surface_oled
        }

        previewStackRoot.setBackgroundResource(bgRes)
        previewBatteryRoot.setBackgroundResource(bgRes)

        val cards = style.stackCards
        previewStackIdx = previewStackIdx.coerceIn(0, cards.lastIndex)
        val card = cards[previewStackIdx]
        when (card) {
            StackCardType.ROTATION -> {
                previewStackIcon.setImageResource(R.drawable.ic_mode_auto_primary)
                previewStackKicker.text = "ROTATION"
                previewStackTitle.text = WidgetPolicy.shortModeLabel(snapshot.rotationMode)
                previewStackSub.text = "Cycle · Stop"
            }
            StackCardType.BATTERY -> {
                previewStackIcon.setImageResource(R.drawable.ic_widget_bolt)
                previewStackKicker.text = "BATTERY"
                previewStackTitle.text = "${snapshot.batteryPercent}%"
                previewStackSub.text = "${snapshot.wattageText} · ${snapshot.tempText}"
            }
            StackCardType.DATA -> {
                previewStackIcon.setImageResource(R.drawable.ic_widget_data)
                previewStackKicker.text = "TODAY DATA"
                previewStackTitle.text = if (snapshot.hasUsageAccess) {
                    NetworkFormatPolicy.formatBytes(snapshot.totalTodayBytes)
                } else {
                    "Grant Access"
                }
                previewStackSub.text = "M ${NetworkFormatPolicy.formatBytes(snapshot.mobileTodayBytes)}"
            }
            StackCardType.STANDBY -> {
                previewStackIcon.setImageResource(R.drawable.ic_widget_standby)
                previewStackKicker.text = "STANDBY"
                previewStackTitle.text = if (snapshot.standByEnabled) "ON" else "OFF"
                previewStackSub.text = snapshot.standBySubtitle
            }
            StackCardType.STANDBY_CLOCK -> {
                previewStackIcon.setImageResource(R.drawable.ic_widget_moon)
                previewStackKicker.text = "CLOCK · STANDBY"
                previewStackTitle.text = if (snapshot.standByEnabled) "ON" else "Ready"
                previewStackSub.text = "Tap Launch StandBy"
            }
            StackCardType.DATA_7DAY -> {
                previewStackIcon.setImageResource(R.drawable.ic_widget_data)
                previewStackKicker.text = "7-DAY DATA"
                previewStackTitle.text = if (snapshot.hasUsageAccess) {
                    NetworkFormatPolicy.formatBytes(snapshot.totalSevenDayBytes)
                } else {
                    "Grant Access"
                }
                previewStackSub.text = "Stacked Mobile & Wi-Fi"
            }
            StackCardType.BATTERY_SPARKLINE -> {
                previewStackIcon.setImageResource(R.drawable.ic_widget_bolt)
                previewStackKicker.text = "BATTERY · 6H"
                previewStackTitle.text = "${snapshot.batteryPercent}%"
                previewStackSub.text = "Peak ${snapshot.peakWattageText}"
            }
        }
        previewStackIcon.setColorFilter(accentInt)
        previewStackTitle.setTextColor(accentInt)
        previewStackDots.text = cards.indices.joinToString("\n") { i -> if (i == previewStackIdx) "●" else "○" }
        previewStackDots.setTextColor(accentInt)
        previewStackNext.setTextColor(accentInt)

        previewBatteryArc.setImageBitmap(
            BatteryArcBitmapRenderer.render(
                context = this,
                percent = snapshot.batteryPercent,
                wattText = snapshot.wattageText,
                isCharging = snapshot.isCharging,
                accentColor = accentInt,
                sizePx = 190
            )
        )
        previewBatteryMeta.text = "${snapshot.tempText} · ${snapshot.healthText}"
        previewRotIcon.setColorFilter(accentInt)
        previewRotLabel.text = "ROTATE · ${WidgetPolicy.shortModeLabel(snapshot.rotationMode)}"
        previewRotCycle.setTextColor(accentInt)
    }

    private fun renderControls() {
        val style = store.loadGlobalStyle()
        val density = resources.displayMetrics.density
        val isPocket = AppThemeManager.isPocket(this)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        val buttonRadius = AppThemeManager.resolveDimenPx(this, R.attr.udButtonCornerRadius, 8f)
            .coerceAtMost(8f * density)
        val chipRadius = AppThemeManager.resolveDimenPx(this, R.attr.udChipCornerRadius, 4f)
            .coerceAtMost(10f * density)
        val inkColor = AppThemeManager.resolveColor(this, R.attr.udInk)
        val accentColor = AppThemeManager.resolveColor(this, R.attr.udAccent)
        val outlineColor = AppThemeManager.resolveColor(this, R.attr.udOutline)

        // Accent Swatches (include Dynamic on Android 12+ / API 31+)
        accentRow.removeAllViews()
        val swatchSize = (32 * density).toInt()
        val availableAccents = WidgetAccent.values().filter {
            it != WidgetAccent.DYNAMIC || Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
        }
        availableAccents.forEach { accent ->
            val selected = accent == style.accent
            val swatchColor = accent.resolveColor(this)
            val swatch: View = if (accent == WidgetAccent.DYNAMIC) {
                val labelColor = if (ColorUtils.calculateLuminance(swatchColor) > 0.4) {
                    Color.parseColor("#1D192B")
                } else {
                    Color.WHITE
                }
                TextView(this).apply {
                    text = "DYN"
                    gravity = Gravity.CENTER
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
                    if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
                    setTextColor(labelColor)
                    background = GradientDrawable().apply {
                        if (isPocket) {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = 6f * density
                        } else {
                            shape = GradientDrawable.OVAL
                        }
                        setColor(swatchColor)
                        if (selected) setStroke((2.5f * density).toInt(), inkColor)
                    }
                    layoutParams = LinearLayout.LayoutParams((44 * density).toInt(), swatchSize).apply {
                        marginEnd = (10 * density).toInt()
                    }
                    contentDescription = accent.label
                    setOnClickListener {
                        store.saveGlobalStyle(style.copy(accent = accent))
                        WidgetUpdater.refreshAll(this@WidgetsActivity)
                        renderAll()
                    }
                }
            } else {
                View(this).apply {
                    background = GradientDrawable().apply {
                        if (isPocket) {
                            shape = GradientDrawable.RECTANGLE
                            cornerRadius = 6f * density
                        } else {
                            shape = GradientDrawable.OVAL
                        }
                        setColor(swatchColor)
                        if (selected) setStroke((2.5f * density).toInt(), inkColor)
                    }
                    layoutParams = LinearLayout.LayoutParams(swatchSize, swatchSize).apply {
                        marginEnd = (10 * density).toInt()
                    }
                    contentDescription = accent.label
                    setOnClickListener {
                        store.saveGlobalStyle(style.copy(accent = accent))
                        WidgetUpdater.refreshAll(this@WidgetsActivity)
                        renderAll()
                    }
                }
            }
            accentRow.addView(swatch)
        }

        // Surface Pills
        surfaceRow.removeAllViews()
        WidgetSurface.values().forEach { surface ->
            val selected = surface == style.surface
            val pill = TextView(this).apply {
                text = surface.label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
                setPadding((12 * density).toInt(), (6 * density).toInt(), (12 * density).toInt(), (6 * density).toInt())
                setTextColor(
                    if (selected) AppThemeManager.resolveColor(this@WidgetsActivity, R.attr.udOnAccent)
                    else AppThemeManager.resolveColor(this@WidgetsActivity, R.attr.udInkMuted)
                )
                background = if (selected) {
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = buttonRadius
                        setColor(accentColor)
                    }
                } else {
                    null
                }
                setOnClickListener {
                    store.saveGlobalStyle(style.copy(surface = surface))
                    WidgetUpdater.refreshAll(this@WidgetsActivity)
                    renderAll()
                }
            }
            surfaceRow.addView(pill)
        }

        // Stack Cards Toggle Chips
        stackCardsRow.removeAllViews()
        StackCardType.values().forEach { card ->
            val included = card in style.stackCards
            val chip = TextView(this).apply {
                text = card.label
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setPadding((10 * density).toInt(), (7 * density).toInt(), (10 * density).toInt(), (7 * density).toInt())
                setTextColor(
                    if (included) AppThemeManager.resolveColor(this@WidgetsActivity, R.attr.udOnAccentContainer)
                    else AppThemeManager.resolveColor(this@WidgetsActivity, R.attr.udInkMuted)
                )
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = chipRadius
                    setColor(
                        if (included) AppThemeManager.resolveColor(this@WidgetsActivity, R.attr.udAccentContainer)
                        else AppThemeManager.resolveColor(this@WidgetsActivity, R.attr.udCardElevated)
                    )
                    setStroke(
                        (1f * density).toInt().coerceAtLeast(1),
                        if (included) accentColor else outlineColor
                    )
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = (6 * density).toInt()
                }
                setOnClickListener {
                    val nextCards = if (included) {
                        if (style.stackCards.size <= 1) {
                            Toast.makeText(this@WidgetsActivity, "Keep at least 1 card in a stack", Toast.LENGTH_SHORT).show()
                            return@setOnClickListener
                        }
                        style.stackCards - card
                    } else {
                        style.stackCards + card
                    }
                    store.saveGlobalStyle(style.copy(stackCards = nextCards))
                    // Also apply to placed stacks that haven't been diverged or sync all
                    val manager = AppWidgetManager.getInstance(this@WidgetsActivity)
                    val stackIds = manager?.getAppWidgetIds(
                        ComponentName(this@WidgetsActivity, SmartStackWidgetProvider::class.java)
                    ) ?: intArrayOf()
                    for (id in stackIds) store.saveStackCards(id, nextCards)
                    WidgetUpdater.refreshAll(this@WidgetsActivity)
                    renderAll()
                }
            }
            stackCardsRow.addView(chip)
        }
    }

    private fun renderPlacedStacks() {
        val manager = AppWidgetManager.getInstance(this)
        val stackIds = manager?.getAppWidgetIds(
            ComponentName(this, SmartStackWidgetProvider::class.java)
        ) ?: intArrayOf()
        activeCountView.text = "${stackIds.size} ${if (stackIds.size == 1) "stack" else "stacks"}"
        placedStacksContainer.removeAllViews()
        if (stackIds.isEmpty()) return

        val density = resources.displayMetrics.density
        val mutedColor = AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        stackIds.forEachIndexed { idx, widgetId ->
            val cards = store.loadStackCards(widgetId)
            val label = TextView(this).apply {
                text = "Placed Stack #${idx + 1}: ${cards.joinToString(" · ") { it.label }}"
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                if (monoFont != null) typeface = monoFont
                setPadding(0, (4 * density).toInt(), 0, 0)
            }
            placedStacksContainer.addView(label)
        }
    }

    private fun pinWidget(providerCls: Class<*>, label: String) {
        val manager = AppWidgetManager.getInstance(this)
        if (manager != null && manager.isRequestPinAppWidgetSupported) {
            val ok = manager.requestPinAppWidget(ComponentName(this, providerCls), null, null)
            if (!ok) {
                Toast.makeText(this, getString(R.string.widget_pin_fallback, label), Toast.LENGTH_LONG).show()
            }
        } else {
            Toast.makeText(this, getString(R.string.widget_pin_fallback, label), Toast.LENGTH_LONG).show()
        }
    }
}
