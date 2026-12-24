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
    private lateinit var rotationSubtitle: TextView
    private lateinit var rotationStatus: TextView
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
                AppThemeMode.CLASSIC -> R.layout.activity_main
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

            val cycleBtn = findViewById<View>(R.id.hub_expressive_rot_cycle)
            val standbyLaunch = findViewById<View>(R.id.hub_expressive_standby_launch)
            val dockHub = findViewById<View>(R.id.dock_hub)
            val dockBattery = findViewById<View>(R.id.dock_battery)
            val dockNetwork = findViewById<View>(R.id.dock_network)
            val dockWidgets = findViewById<View>(R.id.dock_widgets)

            cycleBtn?.setOnClickListener(openRotation)
            expressiveModeAuto?.setOnClickListener(openRotation)
            expressiveModePort?.setOnClickListener(openRotation)
            expressiveModeLand?.setOnClickListener(openRotation)
            expressiveModeRev?.setOnClickListener(openRotation)
            standbyLaunch?.setOnClickListener(openStandBy)
            dockBattery?.setOnClickListener(openBattery)
            dockNetwork?.setOnClickListener(openNetwork)
            dockWidgets?.setOnClickListener(openWidgets)

            listOfNotNull(
                rotationCard,
                standbyCard,
                batteryCard,
                networkCard,
                widgetsCard,
                themeButton,
                cycleBtn,
                standbyLaunch,
                dockHub,
                dockBattery,
                dockNetwork,
                dockWidgets
            ).forEach(ExpressiveMotion::attachSpringPress)
        }
    }

    private fun showThemePicker() {
        val modes = AppThemeMode.values()
        val current = AppThemeManager.load(this)
        val labels = modes.map { "${it.label}\n${it.subtitle}" }.toTypedArray()
        InstrumentDialogHelper.builder(this)
            .setTitle("App theme")
            .setSingleChoiceItems(labels, modes.indexOf(current)) { dialog, which ->
                val chosen = modes[which]
                if (chosen != current) {
                    AppThemeManager.save(this, chosen)
                    WidgetUpdater.refreshAll(this)
                    dialog.dismiss()
                    recreate()
                } else {
                    dialog.dismiss()
                }
            }
            .setNegativeButton(android.R.string.cancel, null)
            .show()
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
            rotationStatus.text = getString(if (active) R.string.state_active else R.string.state_stopped)
            rotationStatus.setTextColor(Color.parseColor(if (active) "#D0BCFF" else "#1D192B"))
            rotationStatus.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor(if (active) "#1D192B" else "#1A1D192B")
            )
            expressiveRotValue?.text = when (mode) {
                RotationMode.AUTO -> "AUTO"
                RotationMode.PORTRAIT -> "PORT"
                RotationMode.LANDSCAPE -> "LAND"
                RotationMode.REVERSE_PORTRAIT -> "180°"
                RotationMode.REVERSE_LANDSCAPE -> "REV"
            }
            updateExpressiveModeChip(expressiveModeAuto, mode == RotationMode.AUTO)
            updateExpressiveModeChip(expressiveModePort, mode == RotationMode.PORTRAIT)
            updateExpressiveModeChip(expressiveModeLand, mode == RotationMode.LANDSCAPE)
            updateExpressiveModeChip(
                expressiveModeRev,
                mode == RotationMode.REVERSE_PORTRAIT || mode == RotationMode.REVERSE_LANDSCAPE
            )
        } else {
            applyPill(rotationStatus, if (active) R.string.state_active else R.string.state_stopped, active)
        }
        rotationSubtitle.text = if (session != null) {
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
