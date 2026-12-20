package app.upsidedown.rotation.standby

import android.app.NotificationManager
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import java.util.Calendar
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.materialswitch.MaterialSwitch
import com.google.android.material.textfield.TextInputEditText
import app.upsidedown.rotation.R

class StandBySettingsActivity : AppCompatActivity() {
    private lateinit var store: SharedPreferencesStandByPreferencesStore
    private lateinit var prefs: StandByPreferences

    private lateinit var masterSwitch: MaterialSwitch
    private lateinit var showCalendarSwitch: MaterialSwitch
    private lateinit var dayYearSwitch: MaterialSwitch
    private lateinit var batteryAlarmSwitch: MaterialSwitch
    private lateinit var nightRedSwitch: MaterialSwitch
    private lateinit var pixelShiftSwitch: MaterialSwitch
    private lateinit var deskNoteInput: TextInputEditText
    private lateinit var swatchContainer: LinearLayout
    private lateinit var accentLabel: TextView
    private lateinit var previewStyleLabel: TextView
    private lateinit var previewFaceDigital: View
    private lateinit var previewFaceStacked: View
    private lateinit var previewFaceFlip: FlipClockView
    private lateinit var previewFaceAnalog: AnalogClockFaceView
    private lateinit var previewColon: TextView
    private lateinit var previewStackedMinute: TextView
    private lateinit var previewBatteryBar: View
    private lateinit var previewNotifDot: View
    private lateinit var previewNoteText: TextView
    private lateinit var overlayCard: View
    private lateinit var fullScreenCard: View
    private lateinit var styleButtons: Map<StandByClockStyle, MaterialButton>

    private var swatchViews = mutableMapOf<StandByAccent, FrameLayout>()
    private var binding = false

    override fun onCreate(savedInstanceState: Bundle?) {
        app.upsidedown.rotation.theme.AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_standby_settings)
        app.upsidedown.rotation.theme.AppThemeManager.applyChrome(this)

        store = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        prefs = store.load()

        masterSwitch = findViewById(R.id.standby_master_switch)
        showCalendarSwitch = findViewById(R.id.switch_show_calendar)
        dayYearSwitch = findViewById(R.id.switch_day_year_progress)
        batteryAlarmSwitch = findViewById(R.id.switch_battery_alarm)
        nightRedSwitch = findViewById(R.id.switch_night_red)
        pixelShiftSwitch = findViewById(R.id.switch_pixel_shift)
        deskNoteInput = findViewById(R.id.standby_desk_note_input)
        swatchContainer = findViewById(R.id.standby_swatch_container)
        accentLabel = findViewById(R.id.standby_accent_label)
        previewStyleLabel = findViewById(R.id.preview_style_label)
        previewFaceDigital = findViewById(R.id.preview_face_digital)
        previewFaceStacked = findViewById(R.id.preview_face_stacked)
        previewFaceFlip = findViewById(R.id.preview_face_flip)
        previewFaceAnalog = findViewById(R.id.preview_face_analog)
        previewColon = findViewById(R.id.preview_colon)
        previewStackedMinute = findViewById(R.id.preview_stacked_minute)
        previewBatteryBar = findViewById(R.id.preview_battery_bar)
        previewNotifDot = findViewById(R.id.preview_notif_dot)
        previewNoteText = findViewById(R.id.preview_note_text)
        overlayCard = findViewById(R.id.standby_overlay_card)
        fullScreenCard = findViewById(R.id.standby_fullscreen_card)
        previewFaceFlip.setTimeText("10", "42")
        previewFaceAnalog.setTime(Calendar.getInstance())
        styleButtons = mapOf(
            StandByClockStyle.DIGITAL to findViewById(R.id.clock_style_digital),
            StandByClockStyle.STACKED to findViewById(R.id.clock_style_stacked),
            StandByClockStyle.FLIP to findViewById(R.id.clock_style_flip),
            StandByClockStyle.ANALOG to findViewById(R.id.clock_style_analog)
        )

        findViewById<View>(R.id.standby_back_button).setOnClickListener { finish() }
        overlayCard.setOnClickListener {
            val intent = Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
            startActivity(intent)
        }
        fullScreenCard.setOnClickListener {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT,
                    Uri.parse("package:$packageName")
                )
                startActivity(intent)
            }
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
        overlayCard.visibility = if (Settings.canDrawOverlays(this)) View.GONE else View.VISIBLE
        val needsFullScreen = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
        fullScreenCard.visibility = if (needsFullScreen) View.VISIBLE else View.GONE
    }

    private fun buildSwatches() {
        val density = resources.displayMetrics.density
        val isPocket = app.upsidedown.rotation.theme.AppThemeManager.isPocket(this)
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
                    if (isPocket) {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 6f * density
                    } else {
                        shape = GradientDrawable.OVAL
                    }
                    setColor(Color.parseColor(accent.hex))
                }
            }
            val ring = View(this).apply {
                tag = "ring"
                layoutParams = FrameLayout.LayoutParams(outerSize, outerSize, Gravity.CENTER)
                background = if (isPocket) {
                    GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 9f * density
                        setColor(Color.TRANSPARENT)
                        setStroke(
                            (2f * density).toInt(),
                            app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this@StandBySettingsActivity, R.attr.udInk)
                        )
                    }
                } else {
                    ContextCompat.getDrawable(this@StandBySettingsActivity, R.drawable.bg_swatch_ring)
                }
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
        showCalendarSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(showCalendar = checked))
        }
        dayYearSwitch.setOnCheckedChangeListener { _, checked ->
            if (binding) return@setOnCheckedChangeListener
            updatePrefs(prefs.copy(showDayYearProgress = checked))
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
        deskNoteInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (binding) return
                val nextNote = s?.toString().orEmpty()
                prefs = prefs.copy(deskNote = nextNote)
                store.save(prefs)
                previewNoteText.text = nextNote.trim().ifEmpty { "DEC · W51" }
            }
        })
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
        showCalendarSwitch.isChecked = prefs.showCalendar
        dayYearSwitch.isChecked = prefs.showDayYearProgress
        batteryAlarmSwitch.isChecked = prefs.showBatteryAndAlarm
        nightRedSwitch.isChecked = prefs.nightRedMode
        pixelShiftSwitch.isChecked = prefs.pixelShiftEnabled
        if (deskNoteInput.text?.toString() != prefs.deskNote) {
            deskNoteInput.setText(prefs.deskNote)
        }
        binding = false

        val accentColor = Color.parseColor(prefs.effectiveAccentHex())
        val inkColor = ContextCompat.getColor(this, R.color.oled_ink)
        val mutedColor = ContextCompat.getColor(this, R.color.oled_muted)
        val surfaceColor = ContextCompat.getColor(this, R.color.oled_surface)
        val borderColor = ContextCompat.getColor(this, R.color.oled_border)

        accentLabel.text = getString(prefs.accent.labelRes)
        previewStyleLabel.text = getString(prefs.clockStyle.labelRes)
        previewColon.setTextColor(accentColor)
        previewStackedMinute.setTextColor(accentColor)
        previewFaceFlip.setColors(accentColor, inkColor, surfaceColor, borderColor)
        previewFaceAnalog.setColors(accentColor, inkColor, mutedColor, surfaceColor, borderColor)
        previewFaceDigital.visibility = if (prefs.clockStyle == StandByClockStyle.DIGITAL) View.VISIBLE else View.GONE
        previewFaceStacked.visibility = if (prefs.clockStyle == StandByClockStyle.STACKED) View.VISIBLE else View.GONE
        previewFaceFlip.visibility = if (prefs.clockStyle == StandByClockStyle.FLIP) View.VISIBLE else View.GONE
        previewFaceAnalog.visibility = if (prefs.clockStyle == StandByClockStyle.ANALOG) View.VISIBLE else View.GONE
        previewBatteryBar.setBackgroundColor(accentColor)
        previewNotifDot.backgroundTintList = ColorStateList.valueOf(accentColor)
        previewNoteText.text = prefs.deskNote.trim().ifEmpty { "DEC · W51" }

        swatchViews.forEach { (accent, wrapper) ->
            val ring = wrapper.findViewWithTag<View>("ring")
            ring.visibility = if (accent == prefs.accent) View.VISIBLE else View.INVISIBLE
        }

        val density = resources.displayMetrics.density
        val activeBg = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccentContainer)
        val activeInk = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udOnAccentContainer)
        val activeStroke = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udAccent)
        val idleBg = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udCardElevated)
        val idleInk = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val idleStroke = app.upsidedown.rotation.theme.AppThemeManager.resolveColor(this, R.attr.udOutline)
        styleButtons.forEach { (style, button) ->
            val active = style == prefs.clockStyle
            button.backgroundTintList = ColorStateList.valueOf(if (active) activeBg else idleBg)
            button.strokeColor = ColorStateList.valueOf(if (active) activeStroke else idleStroke)
            button.strokeWidth = (1f * density).toInt().coerceAtLeast(1)
            button.setTextColor(if (active) activeInk else idleInk)
        }
    }
}
