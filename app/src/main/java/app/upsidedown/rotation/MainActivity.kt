package app.upsidedown.rotation

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.os.BatteryManager
import android.os.Bundle
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.battery.BatteryHealthPolicy
import app.upsidedown.rotation.network.NetworkActivity
import app.upsidedown.rotation.network.NetworkStatsRepository
import app.upsidedown.rotation.network.TransportType
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.standby.SharedPreferencesStandByPreferencesStore
import app.upsidedown.rotation.standby.StandByBatteryFormatter
import app.upsidedown.rotation.standby.StandBySettingsActivity
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.theme.AppThemeMode
import app.upsidedown.rotation.theme.InstrumentDialogHelper
import app.upsidedown.rotation.widgets.WidgetUpdater
import app.upsidedown.rotation.widgets.WidgetsActivity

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
        setContentView(if (isPocket) R.layout.activity_main_pocket else R.layout.activity_main)
        if (isPocket) {
            findViewById<android.view.View>(R.id.hub_root_scroll)?.background =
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

        findViewById<android.view.View>(R.id.hub_card_rotation).setOnClickListener {
            startActivity(Intent(this, RotationControlActivity::class.java))
        }
        findViewById<android.view.View>(R.id.hub_card_standby).setOnClickListener {
            startActivity(Intent(this, StandBySettingsActivity::class.java))
        }
        findViewById<android.view.View>(R.id.hub_card_battery).setOnClickListener {
            startActivity(Intent(this, BatteryActivity::class.java))
        }
        findViewById<android.view.View>(R.id.hub_card_network).setOnClickListener {
            startActivity(Intent(this, NetworkActivity::class.java))
        }
        findViewById<android.view.View>(R.id.hub_card_widgets).setOnClickListener {
            startActivity(Intent(this, WidgetsActivity::class.java))
        }
        findViewById<android.view.View>(R.id.hub_theme_button).setOnClickListener {
            showThemePicker()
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
        applyPill(rotationStatus, if (active) R.string.state_active else R.string.state_stopped, active)
        rotationSubtitle.text = if (session != null) {
            val modeRes = when (session.mode) {
                app.upsidedown.rotation.rotation.RotationMode.AUTO -> R.string.mode_auto
                app.upsidedown.rotation.rotation.RotationMode.PORTRAIT -> R.string.mode_portrait
                app.upsidedown.rotation.rotation.RotationMode.LANDSCAPE -> R.string.mode_landscape
                app.upsidedown.rotation.rotation.RotationMode.REVERSE_PORTRAIT -> R.string.mode_reverse_portrait
                app.upsidedown.rotation.rotation.RotationMode.REVERSE_LANDSCAPE -> R.string.mode_reverse_landscape
            }
            getString(R.string.hub_rotation_active_format, getString(modeRes))
        } else {
            getString(R.string.hub_rotation_subtitle)
        }
    }

    private fun refreshStandByCard() {
        val prefs = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        ).load()
        applyPill(standbyStatus, if (prefs.enabled) R.string.standby_status_on else R.string.standby_status_off, prefs.enabled)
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
        applyPill(
            batteryStatus,
            if (charging) R.string.standby_charging else R.string.standby_discharging,
            charging
        )
        batterySubtitle.text = if (temp != null) "$health · $temp" else health
    }

    private fun refreshNetworkCard() {
        val repo = NetworkStatsRepository(this)
        val transport = repo.activeTransport()
        val hotspotOn = repo.isHotspotActive()
        val active = transport != TransportType.NONE
        networkStatus.text = if (active) transport.label else getString(R.string.network_status_offline)
        networkStatus.setTextColor(
            if (active) AppThemeManager.resolveColor(this, R.attr.udOnAccentContainer)
            else AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        )
        networkStatus.backgroundTintList = ColorStateList.valueOf(
            if (active) AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
            else AppThemeManager.resolveColor(this, R.attr.udCardElevated)
        )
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
