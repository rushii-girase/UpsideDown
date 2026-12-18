package app.upsidedown.rotation.standby

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import app.upsidedown.rotation.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class StandByActivity : AppCompatActivity(), StandByDataHub.Listener, SensorEventListener {
    private lateinit var store: SharedPreferencesStandByPreferencesStore
    private lateinit var prefs: StandByPreferences
    private lateinit var flipper: ViewFlipper
    private lateinit var shiftContainer: LinearLayout
    private lateinit var gestureDetector: GestureDetector

    private lateinit var dateView: TextView
    private lateinit var hourView: TextView
    private lateinit var colonView: TextView
    private lateinit var minuteView: TextView
    private lateinit var alarmPill: View
    private lateinit var alarmDot: View
    private lateinit var alarmText: TextView
    private lateinit var batteryCard: View
    private lateinit var batteryPercent: TextView
    private lateinit var batteryState: TextView
    private lateinit var batteryBar: ProgressBar
    private lateinit var notificationsCard: View
    private lateinit var privateBadge: TextView
    private lateinit var notifList: LinearLayout

    private lateinit var mediaDate: TextView
    private lateinit var mediaHour: TextView
    private lateinit var mediaColon: TextView
    private lateinit var mediaMinute: TextView
    private lateinit var mediaCard: View
    private lateinit var mediaTitle: TextView
    private lateinit var mediaArtist: TextView
    private lateinit var mediaProgress: ProgressBar
    private lateinit var mediaPlayPause: MaterialButton

    private lateinit var focusRing: FocusRingView
    private lateinit var focusLabel: TextView
    private lateinit var focusTime: TextView
    private lateinit var focusToggle: MaterialButton
    private lateinit var focusPresetButtons: Map<Int, MaterialButton>

    private lateinit var dots: List<View>

    private var sensorManager: SensorManager? = null
    private var lightSensor: Sensor? = null
    private var isDarkRoom = false
    private var pixelShiftStep = 0
    private var focusState = FocusTimerState()
    private var receiversRegistered = false

    private val handler = Handler(Looper.getMainLooper())
    private val clockRunnable = object : Runnable {
        override fun run() {
            updateClockAndAlarm()
            handler.postDelayed(this, 10_000L)
        }
    }
    private val pixelShiftRunnable = object : Runnable {
        override fun run() {
            pixelShiftStep++
            applyPixelShift()
            handler.postDelayed(this, 60_000L)
        }
    }
    private val focusRunnable = object : Runnable {
        override fun run() {
            if (focusState.isRunning) {
                focusState = focusState.tick(1)
                renderFocus()
                if (focusState.isRunning) {
                    handler.postDelayed(this, 1000L)
                }
            }
        }
    }

    private val systemReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_BATTERY_CHANGED -> updateBattery(intent)
                Intent.ACTION_USER_PRESENT,
                StandByMonitorService.ACTION_DISMISS_STANDBY -> finish()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            @Suppress("DEPRECATION")
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(R.layout.activity_standby)
        hideSystemBars()

        store = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        prefs = store.load()

        bindViews()
        setupGestures()
        setupButtons()

        sensorManager = getSystemService(SensorManager::class.java)
        lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)
    }

    override fun onStart() {
        super.onStart()
        isVisible = true
        prefs = store.load()
        applyTheme()
        applyClockStyle()
        applyVisibilityPrefs()
        updateClockAndAlarm()
        renderNotifications()
        renderMedia()
        renderFocus()
        updateDots()

        StandByDataHub.addListener(this)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(StandByMonitorService.ACTION_DISMISS_STANDBY)
        }
        val batteryIntent = ContextCompat.registerReceiver(
            this,
            systemReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        batteryIntent?.let(::updateBattery)
        receiversRegistered = true

        if (prefs.nightRedMode) {
            lightSensor?.let {
                sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
            }
        }
        handler.post(clockRunnable)
        handler.postDelayed(pixelShiftRunnable, 60_000L)
    }

    override fun onStop() {
        isVisible = false
        StandByDataHub.removeListener(this)
        if (receiversRegistered) {
            unregisterReceiver(systemReceiver)
            receiversRegistered = false
        }
        sensorManager?.unregisterListener(this)
        handler.removeCallbacksAndMessages(null)
        super.onStop()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onStandByDataChanged() {
        runOnUiThread {
            renderNotifications()
            renderMedia()
        }
    }

    override fun onSensorChanged(event: SensorEvent?) {
        val lux = event?.values?.firstOrNull() ?: return
        val nextDark = lux < 5f
        if (nextDark != isDarkRoom) {
            isDarkRoom = nextDark
            applyTheme()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun bindViews() {
        flipper = findViewById(R.id.standby_flipper)
        shiftContainer = findViewById(R.id.standby_shift_container)
        dateView = findViewById(R.id.standby_date)
        hourView = findViewById(R.id.standby_hour)
        colonView = findViewById(R.id.standby_colon)
        minuteView = findViewById(R.id.standby_minute)
        alarmPill = findViewById(R.id.standby_alarm_pill)
        alarmDot = findViewById(R.id.standby_alarm_dot)
        alarmText = findViewById(R.id.standby_alarm_text)
        batteryCard = findViewById(R.id.standby_battery_card)
        batteryPercent = findViewById(R.id.standby_battery_percent)
        batteryState = findViewById(R.id.standby_battery_state)
        batteryBar = findViewById(R.id.standby_battery_bar)
        notificationsCard = findViewById(R.id.standby_notifications_card)
        privateBadge = findViewById(R.id.standby_private_badge)
        notifList = findViewById(R.id.standby_notif_list)

        mediaDate = findViewById(R.id.standby_media_date)
        mediaHour = findViewById(R.id.standby_media_hour)
        mediaColon = findViewById(R.id.standby_media_colon)
        mediaMinute = findViewById(R.id.standby_media_minute)
        mediaCard = findViewById(R.id.standby_media_card)
        mediaTitle = findViewById(R.id.standby_media_title)
        mediaArtist = findViewById(R.id.standby_media_artist)
        mediaProgress = findViewById(R.id.standby_media_progress)
        mediaPlayPause = findViewById(R.id.standby_media_play_pause)

        focusRing = findViewById(R.id.standby_focus_ring)
        focusLabel = findViewById(R.id.standby_focus_label)
        focusTime = findViewById(R.id.standby_focus_time)
        focusToggle = findViewById(R.id.standby_focus_toggle)
        focusPresetButtons = mapOf(
            15 to findViewById(R.id.focus_preset_15),
            25 to findViewById(R.id.focus_preset_25),
            45 to findViewById(R.id.focus_preset_45),
            60 to findViewById(R.id.focus_preset_60)
        )

        dots = listOf(
            findViewById(R.id.dot_0),
            findViewById(R.id.dot_1),
            findViewById(R.id.dot_2)
        )
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                finish()
                return true
            }

            override fun onFling(
                e1: MotionEvent?,
                e2: MotionEvent,
                velocityX: Float,
                velocityY: Float
            ): Boolean {
                val start = e1 ?: return false
                val dx = e2.x - start.x
                if (abs(dx) > 100f && abs(dx) > abs(e2.y - start.y)) {
                    if (dx < 0) showNextPanel() else showPreviousPanel()
                    return true
                }
                return false
            }
        })
    }

    private fun setupButtons() {
        findViewById<View>(R.id.standby_media_prev).setOnClickListener { StandByDataHub.skipPrevious(this) }
        mediaPlayPause.setOnClickListener { StandByDataHub.playPause(this) }
        findViewById<View>(R.id.standby_media_next).setOnClickListener { StandByDataHub.skipNext(this) }
        focusPresetButtons.forEach { (minutes, button) ->
            button.setOnClickListener {
                handler.removeCallbacks(focusRunnable)
                focusState = focusState.selectDurationMinutes(minutes)
                renderFocus()
                applyTheme()
            }
        }
        focusToggle.setOnClickListener {
            focusState = focusState.toggle()
            renderFocus()
            handler.removeCallbacks(focusRunnable)
            if (focusState.isRunning) handler.postDelayed(focusRunnable, 1000L)
        }
        findViewById<View>(R.id.standby_focus_reset).setOnClickListener {
            handler.removeCallbacks(focusRunnable)
            focusState = focusState.reset()
            renderFocus()
        }
    }

    private fun showNextPanel() {
        flipper.showNext()
        updateDots()
    }

    private fun showPreviousPanel() {
        flipper.showPrevious()
        updateDots()
    }

    private fun applyVisibilityPrefs() {
        batteryCard.visibility = if (prefs.showBatteryAndAlarm) View.VISIBLE else View.GONE
        alarmPill.visibility = if (prefs.showBatteryAndAlarm) View.VISIBLE else View.GONE
        notificationsCard.visibility = if (prefs.showNotifications) View.VISIBLE else View.GONE
        privateBadge.visibility = View.VISIBLE
    }

    private fun applyClockStyle() {
        val sizeSp = when (prefs.clockStyle) {
            StandByClockStyle.DIGITAL -> 96f
            StandByClockStyle.MINIMAL -> 108f
            StandByClockStyle.COMPACT -> 72f
        }
        hourView.textSize = sizeSp
        colonView.textSize = sizeSp
        minuteView.textSize = sizeSp
    }

    private fun isNightRedActive(): Boolean = prefs.nightRedMode && (lightSensor == null || isDarkRoom)

    private fun applyTheme() {
        val nightRed = isNightRedActive()
        val accent = Color.parseColor(prefs.effectiveAccentHex(nightRed))
        val ink = if (nightRed) Color.parseColor(StandByAccent.NIGHT_RED_HEX) else ContextCompat.getColor(this, R.color.oled_ink)
        val muted = if (nightRed) Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX) else ContextCompat.getColor(this, R.color.oled_muted)
        val border = if (nightRed) Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX) else ContextCompat.getColor(this, R.color.oled_border)
        val surface = if (nightRed) ContextCompat.getColor(this, R.color.night_red_surface) else ContextCompat.getColor(this, R.color.oled_surface)

        dateView.setTextColor(muted)
        hourView.setTextColor(ink)
        colonView.setTextColor(accent)
        minuteView.setTextColor(ink)
        alarmDot.backgroundTintList = ColorStateList.valueOf(accent)
        alarmText.setTextColor(ink)
        batteryPercent.setTextColor(ink)
        batteryState.setTextColor(muted)
        batteryBar.progressTintList = ColorStateList.valueOf(accent)
        mediaDate.setTextColor(muted)
        mediaHour.setTextColor(ink)
        mediaColon.setTextColor(accent)
        mediaMinute.setTextColor(ink)
        mediaTitle.setTextColor(ink)
        mediaArtist.setTextColor(muted)
        mediaProgress.progressTintList = ColorStateList.valueOf(accent)
        focusLabel.setTextColor(muted)
        focusTime.setTextColor(ink)
        focusRing.setColors(accent, border)
        focusToggle.backgroundTintList = ColorStateList.valueOf(accent)
        focusToggle.setTextColor(Color.BLACK)
        mediaPlayPause.backgroundTintList = ColorStateList.valueOf(accent)
        mediaPlayPause.setTextColor(Color.BLACK)

        focusPresetButtons.forEach { (minutes, button) ->
            val selected = focusState.totalSeconds == minutes * 60
            button.backgroundTintList = ColorStateList.valueOf(if (selected) accent else surface)
            button.setTextColor(if (selected) Color.BLACK else muted)
        }

        listOf(alarmPill, batteryCard, notificationsCard, mediaCard).forEach { view ->
            (view.background?.mutate() as? GradientDrawable)?.apply {
                setColor(surface)
                setStroke((1 * resources.displayMetrics.density).toInt(), border)
            }
        }
        updateDots()
    }

    private fun updateDots() {
        val current = flipper.displayedChild
        val accent = Color.parseColor(prefs.effectiveAccentHex(isNightRedActive()))
        val inactive = if (isNightRedActive()) Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX) else ContextCompat.getColor(this, R.color.oled_border)
        val density = resources.displayMetrics.density
        dots.forEachIndexed { index, dot ->
            val active = index == current
            val params = dot.layoutParams
            params.width = ((if (active) 20 else 6) * density).toInt()
            dot.layoutParams = params
            dot.backgroundTintList = ColorStateList.valueOf(if (active) accent else inactive)
        }
    }

    private fun updateClockAndAlarm() {
        val now = Date()
        val is24 = android.text.format.DateFormat.is24HourFormat(this)
        val hourText = SimpleDateFormat(if (is24) "HH" else "hh", Locale.getDefault()).format(now)
        val minuteText = SimpleDateFormat("mm", Locale.getDefault()).format(now)
        hourView.text = hourText
        minuteView.text = minuteText
        val dateText = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now).uppercase(Locale.getDefault())
        dateView.text = dateText
        mediaDate.text = dateText
        mediaHour.text = hourText
        mediaMinute.text = minuteText

        val alarm = getSystemService(AlarmManager::class.java)?.nextAlarmClock
        alarmText.text = if (alarm != null) {
            SimpleDateFormat(if (is24) "HH:mm" else "hh:mm a", Locale.getDefault()).format(Date(alarm.triggerTime))
        } else {
            getString(R.string.standby_no_alarm)
        }
    }

    private fun updateBattery(intent: Intent) {
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        batteryPercent.text = "$percent%"
        batteryBar.progress = percent
        batteryState.text = getString(if (charging) R.string.standby_charging else R.string.standby_discharging)
    }

    private fun renderNotifications() {
        notifList.removeAllViews()
        val accessGranted = StandByDataHub.isNotificationAccessEnabled(this)
        val nightRed = isNightRedActive()
        val mutedColor = if (nightRed) Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX) else ContextCompat.getColor(this, R.color.oled_muted)
        val inkColor = if (nightRed) Color.parseColor(StandByAccent.NIGHT_RED_HEX) else ContextCompat.getColor(this, R.color.oled_ink)
        val accentColor = Color.parseColor(prefs.effectiveAccentHex(nightRed))

        if (!accessGranted) {
            notifList.addView(TextView(this).apply {
                text = getString(R.string.standby_enable_notification_access)
                setTextColor(mutedColor)
                textSize = 13f
            })
            return
        }
        val items = StandByNotificationFilter.filterForSummary(StandByDataHub.rawNotifications)
        if (items.isEmpty()) {
            notifList.addView(TextView(this).apply {
                text = getString(R.string.standby_no_notifications)
                setTextColor(mutedColor)
                textSize = 13f
            })
            return
        }
        val density = resources.displayMetrics.density
        val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
        items.forEach { item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, (4 * density).toInt(), 0, (4 * density).toInt())
            }
            val dot = View(this).apply {
                layoutParams = LinearLayout.LayoutParams((7 * density).toInt(), (7 * density).toInt())
                background = ContextCompat.getDrawable(this@StandByActivity, R.drawable.bg_status_dot)
                backgroundTintList = ColorStateList.valueOf(accentColor)
            }
            val countText = if (item.count > 1) "${item.count} new" else "1 new"
            val label = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginStart = (10 * density).toInt()
                }
                text = "${item.appLabel}  ·  $countText"
                setTextColor(inkColor)
                textSize = 13f
                maxLines = 1
            }
            val time = TextView(this).apply {
                text = timeFormat.format(Date(item.timestampMillis))
                setTextColor(mutedColor)
                textSize = 12f
                fontFeatureSettings = "tnum"
            }
            row.addView(dot)
            row.addView(label)
            row.addView(time)
            notifList.addView(row)
        }
    }

    private fun renderMedia() {
        val snapshot = StandByDataHub.mediaSnapshot
        if (snapshot == null) {
            mediaTitle.text = getString(R.string.standby_nothing_playing)
            mediaArtist.text = getString(R.string.standby_media_keys_hint)
            mediaProgress.visibility = View.GONE
            mediaPlayPause.text = "Play / Pause"
            return
        }
        mediaTitle.text = snapshot.title
        mediaArtist.text = snapshot.artist
        if (snapshot.durationMs > 0) {
            mediaProgress.visibility = View.VISIBLE
            mediaProgress.progress = ((snapshot.positionMs * 100L) / snapshot.durationMs).toInt().coerceIn(0, 100)
        } else {
            mediaProgress.visibility = View.GONE
        }
        mediaPlayPause.text = if (snapshot.isPlaying) getString(R.string.standby_pause) else "Play"
    }

    private fun renderFocus() {
        focusTime.text = focusState.formattedTime()
        focusRing.progress = focusState.progress()
        focusToggle.text = getString(if (focusState.isRunning) R.string.standby_pause else R.string.standby_start)
    }

    private fun applyPixelShift() {
        val (dxDp, dyDp) = StandByPixelShiftPolicy.offsetForStep(pixelShiftStep, prefs.pixelShiftEnabled)
        val density = resources.displayMetrics.density
        shiftContainer.animate()
            .translationX(dxDp * density)
            .translationY(dyDp * density)
            .setDuration(400L)
            .start()
    }

    private fun hideSystemBars() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.systemBars())
                controller.systemBarsBehavior =
                    WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
                    View.SYSTEM_UI_FLAG_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                )
        }
    }

    companion object {
        @Volatile
        var isVisible: Boolean = false
            private set
    }
}
