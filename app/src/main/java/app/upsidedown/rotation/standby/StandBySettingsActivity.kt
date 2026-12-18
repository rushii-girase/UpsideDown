package app.upsidedown.rotation.standby

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import app.upsidedown.rotation.R

class StandBySettingsActivity : AppCompatActivity() {
    private lateinit var store: SharedPreferencesStandByPreferencesStore
    private lateinit var prefs: StandByPreferences

    private lateinit var masterSwitch: MaterialSwitch
    private lateinit var showNotificationsSwitch: MaterialSwitch
    private lateinit var batteryAlarmSwitch: MaterialSwitch
    private lateinit var nightRedSwitch: MaterialSwitch
    private lateinit var pixelShiftSwitch: MaterialSwitch
    private lateinit var swatchContainer: LinearLayout
    private lateinit var accentLabel: TextView
    private lateinit var previewStyleLabel: TextView
    private lateinit var previewColon: TextView
    private lateinit var previewBatteryBar: View
    private lateinit var previewNotifDot: View
    private lateinit var notificationAccessStatus: TextView
    private lateinit var restrictedHint: TextView
    private lateinit var overlayHint: TextView
    private lateinit var styleButtons: Map<StandByClockStyle, MaterialButton>

    private var swatchViews = mutableMapOf<StandByAccent, FrameLayout>()
    private var binding = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_standby_settings)

        store = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        prefs = store.load()

        masterSwitch = findViewById(R.id.standby_master_switch)
        showNotificationsSwitch = findViewById(R.id.switch_show_notifications)
        batteryAlarmSwitch = findViewById(R.id.switch_battery_alarm)
        nightRedSwitch = findViewById(R.id.switch_night_red)
        pixelShiftSwitch = findViewById(R.id.switch_pixel_shift)
        swatchContainer = findViewById(R.id.standby_swatch_container)
        accentLabel = findViewById(R.id.standby_accent_label)
        previewStyleLabel = findViewById(R.id.preview_style_label)
        previewColon = findViewById(R.id.preview_colon)
        previewBatteryBar = findViewById(R.id.preview_battery_bar)
        previewNotifDot = findViewById(R.id.preview_notif_dot)
        notificationAccessStatus = findViewById(R.id.standby_notification_access_status)
        restrictedHint = findViewById(R.id.standby_restricted_hint)
        overlayHint = findViewById(R.id.standby_overlay_hint)
        styleButtons = mapOf(
            StandByClockStyle.DIGITAL to findViewById(R.id.clock_style_digital),
            StandByClockStyle.MINIMAL to findViewById(R.id.clock_style_minimal),
            StandByClockStyle.COMPACT to findViewById(R.id.clock_style_compact)
        )

        findViewById<View>(R.id.standby_back_button).setOnClickListener { finish() }
        findViewById<View>(R.id.standby_notification_access_card).setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        findViewById<View>(R.id.standby_preview_button).setOnClickListener {
            startActivity(Intent(this, StandByActivity::class.java))
        }

        buildSwatches()
        wireControls()
        render()
    }

    override fun onResume() {
        super.onResume()
        val accessGranted = StandByDataHub.isNotificationAccessEnabled(this)
        notificationAccessStatus.text = getString(
            if (accessGranted) R.string.standby_granted else R.string.standby_setup_required
        )
        notificationAccessStatus.setTextColor(
            ContextCompat.getColor(
                this,
                if (accessGranted) R.color.on_primary_container else R.color.on_surface_variant
            )
        )
        notificationAccessStatus.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                this,
                if (accessGranted) R.color.primary_container else R.color.surface_container_high
            )
        )
        restrictedHint.visibility = if (accessGranted) View.GONE else View.VISIBLE
        overlayHint.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE
    }

    private fun buildSwatches() {
        val density = resources.displayMetrics.density
        val outerSize = (42 * density).toInt()
        val innerSize = (32 * density).toInt()
        swatchContainer.removeAllViews()
        swatchViews.clear()

        StandByAccent.values().forEach { accent ->
            val wrapper = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, outerSize, 1f)
                contentDescription = getString(accent.labelRes)
                isClickable = true
                isFocusable = true
                setOnClickListener { updatePrefs(prefs.copy(accent = accent)) }
            }
            val dot = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(innerSize, innerSize, Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(accent.hex))
                }
            }
            val ring = View(this).apply {
                tag = "ring"
                layoutParams = FrameLayout.LayoutParams(outerSize, outerSize, Gravity.CENTER)
                background = ContextCompat.getDrawable(this@StandBySettingsActivity, R.drawable.bg_swatch_ring)
                visibility = View.INVISIBLE
            }
            wrapper.addView(ring)
            wrapper.addView(dot)
            swatchContainer.addView(wrapper)
            swatchViews[accent] = wrapper
        }
    }

    private fun wireControls() {
        masterSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(enabled = checked))
            StandByMonitorService.sync(this, checked)
        }
        showNotificationsSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(showNotifications = checked))
        }
        batteryAlarmSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(showBatteryAndAlarm = checked))
        }
        nightRedSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(nightRedMode = checked))
        }
        pixelShiftSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(pixelShiftEnabled = checked))
        }
        styleButtons.forEach { (style, button) ->
            button.setOnClickListener { updatePrefs(prefs.copy(clockStyle = style)) }
        }
    }

    private fun updatePrefs(next: StandByPreferences) {
        prefs = next
        store.save(next)
        render()
    }

    private fun render() {
        binding = true
        masterSwitch.isChecked = prefs.enabled
        showNotificationsSwitch.isChecked = prefs.showNotifications
        batteryAlarmSwitch.isChecked = prefs.showBatteryAndAlarm
        nightRedSwitch.isChecked = prefs.nightRedMode
        pixelShiftSwitch.isChecked = prefs.pixelShiftEnabled
        binding = false

        val accentColor = Color.parseColor(prefs.effectiveAccentHex())
        accentLabel.text = getString(prefs.accent.labelRes)
        previewStyleLabel.text = getString(prefs.clockStyle.labelRes)
        previewColon.setTextColor(accentColor)
        previewBatteryBar.setBackgroundColor(accentColor)
        previewNotifDot.backgroundTintList = ColorStateList.valueOf(accentColor)

        swatchViews.forEach { (accent, wrapper) ->
            val ring = wrapper.findViewWithTag<View>("ring")
            ring.visibility = if (accent == prefs.accent) View.VISIBLE else View.INVISIBLE
        }

        val activeBg = ContextCompat.getColor(this, R.color.primary_container)
        val activeInk = ContextCompat.getColor(this, R.color.on_primary_container)
        val idleBg = ContextCompat.getColor(this, R.color.surface_container_high)
        val idleInk = ContextCompat.getColor(this, R.color.on_surface_variant)
        styleButtons.forEach { (style, button) ->
            val active = style == prefs.clockStyle
            button.backgroundTintList = ColorStateList.valueOf(if (active) activeBg else idleBg)
            button.setTextColor(if (active) activeInk else idleInk)
        }
    }
}
