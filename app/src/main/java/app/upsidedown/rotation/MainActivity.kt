package app.upsidedown.rotation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.BatteryManager
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.battery.BatteryHealthPolicy
import app.upsidedown.rotation.network.NetworkActivity
import app.upsidedown.rotation.network.NetworkStatsRepository
import app.upsidedown.rotation.network.TransportType
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.standby.SharedPreferencesStandByPreferencesStore
import app.upsidedown.rotation.standby.StandByBatteryFormatter
import app.upsidedown.rotation.standby.StandBySettingsActivity
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.theme.AppThemeMode
import app.upsidedown.rotation.theme.ExpressiveMotion
import app.upsidedown.rotation.theme.InstrumentDialogHelper
import app.upsidedown.rotation.widgets.WidgetUpdater
import app.upsidedown.rotation.widgets.WidgetsActivity
import kotlin.math.abs

class MainActivity : AppCompatActivity() {
    private var rotationSubtitle: TextView? = null
    private var rotationStatus: TextView? = null
    private lateinit var standbySubtitle: TextView
    private lateinit var standbyStatus: TextView
    private lateinit var batteryGlyph: TextView
    private lateinit var batterySubtitle: TextView
    private lateinit var batteryStatus: TextView
    private lateinit var networkSubtitle: TextView
    private lateinit var networkStatus: TextView
    private var expressiveRotValue: TextView? = null
    private var expressiveWattage: TextView? = null
    private var expressiveModeAuto: TextView? = null
    private var expressiveModePort: TextView? = null
    private var expressiveModeLand: TextView? = null
    private var expressiveModeRev: TextView? = null
    private var isExpressive = false
    private var batteryReceiverRegistered = false

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == Intent.ACTION_BATTERY_CHANGED) {
                renderBattery(intent)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val activeTheme = AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        val isPocket = activeTheme == AppThemeMode.POCKET_INSTRUMENT
        isExpressive = activeTheme == AppThemeMode.M3_EXPRESSIVE_BENTO
        setContentView(
            when (activeTheme) {
                AppThemeMode.POCKET_INSTRUMENT -> R.layout.activity_main_pocket
                AppThemeMode.M3_EXPRESSIVE_BENTO -> R.layout.activity_main_expressive
            }
        )
        if (isPocket) {
            findViewById<View>(R.id.hub_root_scroll)?.background =
                AppThemeManager.createPocketDotGridDrawable(this)
        }

        rotationSubtitle = findViewById(R.id.hub_rotation_subtitle)
        rotationStatus = findViewById(R.id.hub_rotation_status)
        standbySubtitle = findViewById(R.id.hub_standby_subtitle)
        standbyStatus = findViewById(R.id.hub_standby_status)
        batteryGlyph = findViewById(R.id.hub_battery_glyph)
        batterySubtitle = findViewById(R.id.hub_battery_subtitle)
        batteryStatus = findViewById(R.id.hub_battery_status)
        networkSubtitle = findViewById(R.id.hub_network_subtitle)
        networkStatus = findViewById(R.id.hub_network_status)

        findViewById<TextView>(R.id.hub_app_version).text =
            getString(R.string.app_version_format, packageManager.getPackageInfo(packageName, 0).versionName)

        val rotationCard = findViewById<View>(R.id.hub_card_rotation)
        val standbyCard = findViewById<View>(R.id.hub_card_standby)
        val batteryCard = findViewById<View>(R.id.hub_card_battery)
        val networkCard = findViewById<View>(R.id.hub_card_network)
        val widgetsCard = findViewById<View>(R.id.hub_card_widgets)
        val themeButton = findViewById<View>(R.id.hub_theme_button)

        val openRotation = View.OnClickListener {
            startActivity(Intent(this, RotationControlActivity::class.java))
        }
        val openStandBy = View.OnClickListener {
            startActivity(Intent(this, StandBySettingsActivity::class.java))
        }
        val openBattery = View.OnClickListener {
            startActivity(Intent(this, BatteryActivity::class.java))
        }
        val openNetwork = View.OnClickListener {
            startActivity(Intent(this, NetworkActivity::class.java))
        }
        val openWidgets = View.OnClickListener {
            startActivity(Intent(this, WidgetsActivity::class.java))
        }

        rotationCard.setOnClickListener(openRotation)
        standbyCard.setOnClickListener(openStandBy)
        batteryCard.setOnClickListener(openBattery)
        networkCard.setOnClickListener(openNetwork)
        widgetsCard.setOnClickListener(openWidgets)
        themeButton.setOnClickListener { showThemePicker() }

        if (isExpressive) {
            expressiveRotValue = findViewById(R.id.hub_expressive_rot_value)
            expressiveWattage = findViewById(R.id.hub_expressive_wattage)
            expressiveModeAuto = findViewById(R.id.hub_expressive_mode_auto)
            expressiveModePort = findViewById(R.id.hub_expressive_mode_port)
            expressiveModeLand = findViewById(R.id.hub_expressive_mode_land)
            expressiveModeRev = findViewById(R.id.hub_expressive_mode_rev)

            val standbyLaunch = findViewById<View>(R.id.hub_expressive_standby_launch)

            expressiveModeAuto?.setOnClickListener(openRotation)
            expressiveModePort?.setOnClickListener(openRotation)
            expressiveModeLand?.setOnClickListener(openRotation)
            expressiveModeRev?.setOnClickListener(openRotation)
            standbyLaunch?.setOnClickListener(openStandBy)

            listOfNotNull(
                rotationCard,
                standbyCard,
                batteryCard,
                networkCard,
                widgetsCard,
                themeButton,
                standbyLaunch
            ).forEach(ExpressiveMotion::attachSpringPress)
        }
    }

    private fun showThemePicker() {
        val modes = AppThemeMode.values()
        val current = AppThemeManager.load(this)
        val density = resources.displayMetrics.density
        val isPocket = current == AppThemeMode.POCKET_INSTRUMENT
        val contentView = layoutInflater.inflate(R.layout.dialog_theme_picker, null)
        val optionsContainer = contentView.findViewById<android.widget.LinearLayout>(R.id.theme_picker_options)
        val cancelBtn = contentView.findViewById<TextView>(R.id.theme_picker_cancel)

        val dialogBg = if (isPocket) Color.parseColor("#111111") else Color.parseColor("#211F26")
        val cardIdleBg = if (isPocket) Color.parseColor("#181818") else Color.parseColor("#2B2930")
        val cardActiveBg = if (isPocket) Color.parseColor("#201412") else Color.parseColor("#4F378B")
        val strokeIdle = if (isPocket) Color.parseColor("#26FFFFFF") else Color.TRANSPARENT
        val strokeActive = if (isPocket) Color.parseColor("#FF4D2D") else Color.parseColor("#D0BCFF")
        val ink = if (isPocket) Color.parseColor("#FAFAFA") else Color.parseColor("#E6E0E9")
        val inkMuted = if (isPocket) Color.parseColor("#8E8E93") else Color.parseColor("#CAC4D0")
        val activeBadgeBg = if (isPocket) Color.parseColor("#FF4D2D") else Color.parseColor("#D0BCFF")
        val activeBadgeInk = if (isPocket) Color.parseColor("#080808") else Color.parseColor("#1D192B")
        val cardRadius = (if (isPocket) 10f else 20f) * density
        val dialogRadius = (if (isPocket) 12f else 28f) * density

        contentView.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = dialogRadius
            setColor(dialogBg)
            if (isPocket) setStroke((1f * density).toInt().coerceAtLeast(1), Color.parseColor("#2EFFFFFF"))
        }

        val dialog = InstrumentDialogHelper.builder(this)
            .setView(contentView)
            .create()

        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.TRANSPARENT))

        val displayFont = AppThemeManager.resolveFont(this, R.attr.udFontDisplay)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)

        modes.forEachIndexed { index, mode ->
            val selected = mode == current
            val card = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                val hPad = (14 * density).toInt()
                val vPad = (14 * density).toInt()
                setPadding(hPad, vPad, hPad, vPad)
                isClickable = true
                isFocusable = true
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                    cornerRadius = cardRadius
                    setColor(if (selected) cardActiveBg else cardIdleBg)
                    val sw = if (selected) (1.5f * density).toInt().coerceAtLeast(1) else if (isPocket) (1f * density).toInt().coerceAtLeast(1) else 0
                    if (sw > 0) setStroke(sw, if (selected) strokeActive else strokeIdle)
                }
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    if (index > 0) topMargin = (10 * density).toInt()
                }
                setOnClickListener {
                    dialog.dismiss()
                    if (mode != current) {
                        val appCtx = applicationContext
                        AppThemeManager.save(appCtx, mode)
                        WidgetUpdater.refreshAll(appCtx)
                        val restart = Intent(this@MainActivity, MainActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(restart)
                        @Suppress("DEPRECATION")
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
                        finish()
                    }
                }
            }

            // Mini palette swatch preview strip
            val swatchStrip = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                gravity = android.view.Gravity.CENTER_VERTICAL
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { marginEnd = (12 * density).toInt() }
            }
            val hexes = if (mode == AppThemeMode.M3_EXPRESSIVE_BENTO) {
                listOf("#D0BCFF", "#B8F2E6", "#FFD88A")
            } else {
                listOf("#080808", "#2A1410", "#FF4D2D")
            }
            hexes.forEachIndexed { sIdx, hex ->
                swatchStrip.addView(View(this).apply {
                    val sz = (14 * density).toInt()
                    layoutParams = android.widget.LinearLayout.LayoutParams(sz, sz).apply {
                        if (sIdx > 0) marginStart = (-4 * density).toInt()
                    }
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = if (mode == AppThemeMode.POCKET_INSTRUMENT) {
                            android.graphics.drawable.GradientDrawable.RECTANGLE
                        } else {
                            android.graphics.drawable.GradientDrawable.OVAL
                        }
                        if (mode == AppThemeMode.POCKET_INSTRUMENT) cornerRadius = 3f * density
                        setColor(Color.parseColor(hex))
                        setStroke((1.5f * density).toInt().coerceAtLeast(1), if (selected) cardActiveBg else cardIdleBg)
                    }
                })
            }
            card.addView(swatchStrip)

            val textCol = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                layoutParams = android.widget.LinearLayout.LayoutParams(0, android.widget.LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(this).apply {
                text = mode.label
                setTextColor(ink)
                textSize = 15f
                typeface = displayFont ?: android.graphics.Typeface.DEFAULT_BOLD
            })
            textCol.addView(TextView(this).apply {
                text = mode.subtitle
                setTextColor(inkMuted)
                textSize = 11.5f
                setPadding(0, (2 * density).toInt(), 0, 0)
                if (monoFont != null) typeface = monoFont
            })
            card.addView(textCol)

            if (selected) {
                card.addView(TextView(this).apply {
                    text = "ACTIVE"
                    setTextColor(activeBadgeInk)
                    textSize = 9.5f
                    if (monoFont != null) setTypeface(monoFont, android.graphics.Typeface.BOLD)
                    else typeface = android.graphics.Typeface.DEFAULT_BOLD
                    setPadding((8 * density).toInt(), (4 * density).toInt(), (8 * density).toInt(), (4 * density).toInt())
                    background = android.graphics.drawable.GradientDrawable().apply {
                        shape = android.graphics.drawable.GradientDrawable.RECTANGLE
                        cornerRadius = (if (isPocket) 4f else 999f) * density
                        setColor(activeBadgeBg)
                    }
                })
            }

            optionsContainer.addView(card)
        }

        cancelBtn.background = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.RECTANGLE
            cornerRadius = (if (isPocket) 8f else 999f) * density
            setColor(cardIdleBg)
            if (isPocket) setStroke((1f * density).toInt().coerceAtLeast(1), strokeIdle)
        }
        cancelBtn.setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    override fun onResume() {
        super.onResume()
        refreshRotationCard()
        refreshStandByCard()
        refreshNetworkCard()
    }

    override fun onStart() {
        super.onStart()
        val sticky = ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            IntentFilter(Intent.ACTION_BATTERY_CHANGED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        sticky?.let(::renderBattery)
        batteryReceiverRegistered = true
    }

    override fun onStop() {
        if (batteryReceiverRegistered) {
            unregisterReceiver(batteryReceiver)
            batteryReceiverRegistered = false
        }
        super.onStop()
    }

    private fun refreshRotationCard() {
        val session = try {
            SharedPreferencesRotationSessionStore(
                getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
            ).load()
        } catch (_: Exception) {
            null
        }
        val active = session != null
        val mode = session?.mode ?: RotationMode.AUTO
        if (isExpressive) {
            expressiveRotValue?.text = if (active) "ON" else "OFF"
            updateExpressiveModeChip(expressiveModeAuto, mode == RotationMode.AUTO)
            updateExpressiveModeChip(expressiveModePort, mode == RotationMode.PORTRAIT)
            updateExpressiveModeChip(expressiveModeLand, mode == RotationMode.LANDSCAPE)
            updateExpressiveModeChip(
                expressiveModeRev,
                mode == RotationMode.REVERSE_PORTRAIT || mode == RotationMode.REVERSE_LANDSCAPE
            )
        } else {
            rotationStatus?.let {
                applyPill(it, if (active) R.string.state_active else R.string.state_stopped, active)
            }
        }
        rotationSubtitle?.text = if (session != null) {
            val modeRes = when (session.mode) {
                RotationMode.AUTO -> R.string.mode_auto
                RotationMode.PORTRAIT -> R.string.mode_portrait
                RotationMode.LANDSCAPE -> R.string.mode_landscape
                RotationMode.REVERSE_PORTRAIT -> R.string.mode_reverse_portrait
                RotationMode.REVERSE_LANDSCAPE -> R.string.mode_reverse_landscape
            }
            getString(R.string.hub_rotation_active_format, getString(modeRes))
        } else {
            getString(R.string.hub_rotation_subtitle)
        }
    }

    private fun updateExpressiveModeChip(chip: TextView?, selected: Boolean) {
        chip ?: return
        chip.backgroundTintList = ColorStateList.valueOf(
            if (selected) Color.parseColor("#1D192B") else Color.TRANSPARENT
        )
        chip.setTextColor(Color.parseColor(if (selected) "#D0BCFF" else "#1D192B"))
    }

    private fun refreshStandByCard() {
        val prefs = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        ).load()
        if (isExpressive) {
            standbyStatus.text = getString(if (prefs.enabled) R.string.standby_status_on else R.string.standby_status_off)
            standbyStatus.setTextColor(Color.parseColor(if (prefs.enabled) "#261A00" else "#CAC4D0"))
            standbyStatus.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor(if (prefs.enabled) "#FFD88A" else "#2B2930")
            )
        } else {
            applyPill(standbyStatus, if (prefs.enabled) R.string.standby_status_on else R.string.standby_status_off, prefs.enabled)
        }
        standbySubtitle.text = "${getString(prefs.clockStyle.labelRes)} · ${getString(prefs.accent.labelRes)}"
    }

    private fun renderBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val temp = StandByBatteryFormatter.formatTemperatureCelsius(intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0))
        val health = BatteryHealthPolicy.healthLabel(intent.getIntExtra(BatteryManager.EXTRA_HEALTH, BatteryManager.BATTERY_HEALTH_UNKNOWN))

        batteryGlyph.text = "$percent%"
        if (isExpressive) {
            batteryStatus.text = getString(if (charging) R.string.standby_charging else R.string.standby_discharging)
            val bm = getSystemService(BatteryManager::class.java)
            val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
            val currentUa = bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW) ?: Int.MIN_VALUE
            val wattageLabel = if (voltageMv > 0 && currentUa != Int.MIN_VALUE && currentUa != 0) {
                val watts = abs((voltageMv / 1000.0) * (currentUa / 1_000_000.0))
                if (watts >= 0.5) String.format(java.util.Locale.US, "%.1fW", watts) else if (charging) "Chg" else "Idle"
            } else {
                if (charging) "Chg" else "Idle"
            }
            expressiveWattage?.text = wattageLabel
        } else {
            applyPill(
                batteryStatus,
                if (charging) R.string.standby_charging else R.string.standby_discharging,
                charging
            )
        }
        batterySubtitle.text = if (temp != null) "$health · $temp" else health
    }

    private fun refreshNetworkCard() {
        val repo = NetworkStatsRepository(this)
        val transport = repo.activeTransport()
        val hotspotOn = repo.isHotspotActive()
        val active = transport != TransportType.NONE
        networkStatus.text = if (active) transport.label else getString(R.string.network_status_offline)
        if (isExpressive) {
            networkStatus.setTextColor(Color.parseColor(if (active) "#B8F2E6" else "#CAC4D0"))
            networkStatus.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor(if (active) "#26B8F2E6" else "#2B2930")
            )
        } else {
            networkStatus.setTextColor(
                if (active) AppThemeManager.resolveColor(this, R.attr.udOnAccentContainer)
                else AppThemeManager.resolveColor(this, R.attr.udInkMuted)
            )
            networkStatus.backgroundTintList = ColorStateList.valueOf(
                if (active) AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
                else AppThemeManager.resolveColor(this, R.attr.udCardElevated)
            )
        }
        networkSubtitle.text = if (hotspotOn) {
            "Hotspot active · Speed, usage & history"
        } else {
            getString(R.string.hub_network_subtitle)
        }
    }

    private fun applyPill(view: TextView, labelRes: Int, highlighted: Boolean) {
        view.text = getString(labelRes)
        view.setTextColor(
            if (highlighted) AppThemeManager.resolveColor(this, R.attr.udOnAccentContainer)
            else AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        )
        view.backgroundTintList = ColorStateList.valueOf(
            if (highlighted) AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
            else AppThemeManager.resolveColor(this, R.attr.udCardElevated)
        )
    }

    companion object {
        const val SESSION_PREFERENCES = "rotation_session"
    }
}
