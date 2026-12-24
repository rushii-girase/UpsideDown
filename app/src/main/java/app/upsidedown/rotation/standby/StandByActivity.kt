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
import android.transition.TransitionManager
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowInsets
import android.view.WindowInsetsController
import android.view.WindowManager
import android.view.animation.AnimationUtils
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.ViewFlipper
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.button.MaterialButton
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

class StandByActivity : AppCompatActivity(), SensorEventListener {
    private lateinit var store: SharedPreferencesStandByPreferencesStore
    private lateinit var prefs: StandByPreferences
    private var isPocket = false
    private var isExpressive = false
    private lateinit var flipper: ViewFlipper
    private lateinit var shiftContainer: LinearLayout
    private lateinit var gestureDetector: GestureDetector

    private var topBar: View? = null
    private var panelTag: TextView? = null
    private var topLivePill: View? = null
    private var topLiveDot: View? = null
    private var topLiveLabel: TextView? = null

    private lateinit var dateView: TextView
    private lateinit var faceDigital: View
    private lateinit var faceStacked: View
    private lateinit var faceFlip: FlipClockView
    private lateinit var faceAnalog: AnalogClockFaceView
    private lateinit var hourView: TextView
    private lateinit var colonView: TextView
    private var dotColon: View? = null
    private var dotColonTop: View? = null
    private var dotColonBottom: View? = null
    private lateinit var minuteView: TextView
    private lateinit var stackedHour: TextView
    private lateinit var stackedMinute: TextView
    private lateinit var alarmPill: View
    private lateinit var alarmDot: View
    private lateinit var alarmText: TextView
    private lateinit var deskNoteText: TextView

    private lateinit var calendarCard: View
    private lateinit var miniCalendar: MiniCalendarView
    private lateinit var batteryCard: View
    private lateinit var batteryPercent: TextView
    private lateinit var batteryState: TextView
    private lateinit var batteryBar: ProgressBar
    private lateinit var progressRow: View
    private lateinit var dayProgressLabel: TextView
    private lateinit var dayProgressBar: ProgressBar
    private lateinit var yearProgressLabel: TextView
    private lateinit var yearProgressBar: ProgressBar

    private lateinit var mediaDate: TextView
    private lateinit var mediaHour: TextView
    private lateinit var mediaColon: TextView
    private lateinit var mediaMinute: TextView
    private lateinit var mediaCard: View
    private lateinit var mediaTitle: TextView
    private lateinit var mediaArtist: TextView
    private lateinit var mediaPrev: MaterialButton
    private lateinit var mediaPlayPause: MaterialButton
    private lateinit var mediaNext: MaterialButton

    private lateinit var focusRing: FocusRingView
    private lateinit var focusLabel: TextView
    private lateinit var focusTime: TextView
    private lateinit var focusToggle: MaterialButton
    private lateinit var focusReset: MaterialButton
    private lateinit var focusPresetButtons: Map<Int, MaterialButton>

    private lateinit var dotsContainer: ViewGroup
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
            updateClockAndWidgets()
            val now = System.currentTimeMillis()
            val delay = if (prefs.clockStyle == StandByClockStyle.ANALOG) {
                1000L - (now % 1000L)
            } else {
                60_000L - (now % 60_000L)
            }
            handler.postDelayed(this, delay.coerceAtLeast(100L))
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
                if (focusState.isRunning) handler.postDelayed(this, 1000L)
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
        isPocket = AppThemeManager.isPocket(this)
        isExpressive = AppThemeManager.isExpressive(this)
        setTheme(
            when {
                isPocket -> R.style.StandByTheme_PocketInstrument
                isExpressive -> R.style.StandByTheme_M3Expressive
                else -> R.style.StandByTheme
            }
        )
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
        StandByMonitorService.cancelFullScreenNotification(this)
        prefs = store.load()
        applyClockFace()
        applyVisibilityPrefs()
        applyTheme()
        updateClockAndWidgets()
        renderFocus()
        updateDots()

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
        topBar = findViewById(R.id.standby_top_bar)
        panelTag = findViewById(R.id.standby_panel_tag)
        topLivePill = findViewById(R.id.standby_top_live_pill)
        topLiveDot = findViewById(R.id.standby_top_live_dot)
        topLiveLabel = findViewById(R.id.standby_top_live_label)
        dateView = findViewById(R.id.standby_date)
        faceDigital = findViewById(R.id.face_digital)
        faceStacked = findViewById(R.id.face_stacked)
        faceFlip = findViewById(R.id.face_flip)
        faceAnalog = findViewById(R.id.face_analog)
        hourView = findViewById(R.id.standby_hour)
        colonView = findViewById(R.id.standby_colon)
        dotColon = findViewById(R.id.standby_dot_colon)
        dotColonTop = findViewById(R.id.standby_dot_colon_top)
        dotColonBottom = findViewById(R.id.standby_dot_colon_bottom)
        minuteView = findViewById(R.id.standby_minute)
        stackedHour = findViewById(R.id.stacked_hour)
        stackedMinute = findViewById(R.id.stacked_minute)
        alarmPill = findViewById(R.id.standby_alarm_pill)
        alarmDot = findViewById(R.id.standby_alarm_dot)
        alarmText = findViewById(R.id.standby_alarm_text)
        deskNoteText = findViewById(R.id.standby_desk_note_text)

        calendarCard = findViewById(R.id.standby_calendar_card)
        miniCalendar = findViewById(R.id.standby_mini_calendar)
        batteryCard = findViewById(R.id.standby_battery_card)
        batteryPercent = findViewById(R.id.standby_battery_percent)
        batteryState = findViewById(R.id.standby_battery_state)
        batteryBar = findViewById(R.id.standby_battery_bar)
        progressRow = findViewById(R.id.standby_progress_row)
        dayProgressLabel = findViewById(R.id.standby_day_progress_label)
        dayProgressBar = findViewById(R.id.standby_day_progress_bar)
        yearProgressLabel = findViewById(R.id.standby_year_progress_label)
        yearProgressBar = findViewById(R.id.standby_year_progress_bar)

        mediaDate = findViewById(R.id.standby_media_date)
        mediaHour = findViewById(R.id.standby_media_hour)
        mediaColon = findViewById(R.id.standby_media_colon)
        mediaMinute = findViewById(R.id.standby_media_minute)
        mediaCard = findViewById(R.id.standby_media_card)
        mediaTitle = findViewById(R.id.standby_media_title)
        mediaArtist = findViewById(R.id.standby_media_artist)
        mediaPrev = findViewById(R.id.standby_media_prev)
        mediaPlayPause = findViewById(R.id.standby_media_play_pause)
        mediaNext = findViewById(R.id.standby_media_next)

        focusRing = findViewById(R.id.standby_focus_ring)
        focusLabel = findViewById(R.id.standby_focus_label)
        focusTime = findViewById(R.id.standby_focus_time)
        focusToggle = findViewById(R.id.standby_focus_toggle)
        focusReset = findViewById(R.id.standby_focus_reset)
        focusPresetButtons = mapOf(
            15 to findViewById(R.id.focus_preset_15),
            25 to findViewById(R.id.focus_preset_25),
            45 to findViewById(R.id.focus_preset_45),
            60 to findViewById(R.id.focus_preset_60)
        )

        dotsContainer = findViewById(R.id.standby_dots)
        dots = listOf(
            findViewById(R.id.dot_0),
            findViewById(R.id.dot_1),
            findViewById(R.id.dot_2)
        )
    }

    private fun setupGestures() {
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                sendBroadcast(Intent(StandByMonitorService.ACTION_USER_DISMISSED).setPackage(packageName))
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
                    if (dx < 0) {
                        flipper.inAnimation = AnimationUtils.loadAnimation(this@StandByActivity, R.anim.standby_in_from_right)
                        flipper.outAnimation = AnimationUtils.loadAnimation(this@StandByActivity, R.anim.standby_out_to_left)
                        flipper.showNext()
                    } else {
                        flipper.inAnimation = AnimationUtils.loadAnimation(this@StandByActivity, R.anim.standby_in_from_left)
                        flipper.outAnimation = AnimationUtils.loadAnimation(this@StandByActivity, R.anim.standby_out_to_right)
                        flipper.showPrevious()
                    }
                    updateDots()
                    return true
                }
                return false
            }
        })
    }

    private fun setupButtons() {
        findViewById<View>(R.id.standby_media_prev).setOnClickListener { StandByMediaController.skipPrevious(this) }
        mediaPlayPause.setOnClickListener { StandByMediaController.playPause(this) }
        findViewById<View>(R.id.standby_media_next).setOnClickListener { StandByMediaController.skipNext(this) }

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

    private fun applyClockFace() {
        faceDigital.visibility = if (prefs.clockStyle == StandByClockStyle.DIGITAL) View.VISIBLE else View.GONE
        faceStacked.visibility = if (prefs.clockStyle == StandByClockStyle.STACKED) View.VISIBLE else View.GONE
        faceFlip.visibility = if (prefs.clockStyle == StandByClockStyle.FLIP) View.VISIBLE else View.GONE
        faceAnalog.visibility = if (prefs.clockStyle == StandByClockStyle.ANALOG) View.VISIBLE else View.GONE
    }

    private fun applyVisibilityPrefs() {
        calendarCard.visibility = if (prefs.showCalendar) View.VISIBLE else View.GONE
        batteryCard.visibility = if (prefs.showBatteryAndAlarm || prefs.showDayYearProgress) View.VISIBLE else View.GONE
        alarmPill.visibility = if (prefs.showBatteryAndAlarm) View.VISIBLE else View.GONE
        progressRow.visibility = if (prefs.showDayYearProgress) View.VISIBLE else View.GONE
        val note = prefs.deskNote.trim()
        deskNoteText.text = note
        deskNoteText.visibility = if (note.isNotEmpty()) View.VISIBLE else View.GONE
    }

    private fun isNightRedActive(): Boolean = prefs.nightRedMode && (lightSensor == null || isDarkRoom)

    private fun applyTheme() {
        val nightRed = isNightRedActive()
        val expressiveActive = isExpressive && !nightRed
        val accent = Color.parseColor(prefs.effectiveAccentHex(nightRed))
        val ink = when {
            nightRed -> Color.parseColor(StandByAccent.NIGHT_RED_HEX)
            isPocket -> Color.parseColor("#FAFAFA")
            isExpressive -> Color.parseColor("#E6E0E9")
            else -> ContextCompat.getColor(this, R.color.oled_ink)
        }
        val muted = when {
            nightRed -> Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX)
            isPocket -> Color.parseColor("#8E8E93")
            isExpressive -> Color.parseColor("#CAC4D0")
            else -> ContextCompat.getColor(this, R.color.oled_muted)
        }
        val border = when {
            nightRed -> Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX)
            isPocket -> Color.parseColor("#26FFFFFF")
            isExpressive -> Color.parseColor("#2B2930")
            else -> ContextCompat.getColor(this, R.color.oled_border)
        }
        val surface = when {
            nightRed -> ContextCompat.getColor(this, R.color.night_red_surface)
            isPocket -> Color.parseColor("#0C0C0C")
            isExpressive -> Color.parseColor("#1D1B22")
            else -> ContextCompat.getColor(this, R.color.oled_surface)
        }
        val onAccent = when {
            nightRed -> Color.BLACK
            isPocket -> Color.parseColor("#080808")
            isExpressive -> Color.parseColor("#1D192B")
            else -> Color.BLACK
        }
        val trackColor = if (expressiveActive) Color.parseColor("#33CAC4D0") else border
        val density = resources.displayMetrics.density
        val strokePx = (1 * density).toInt()
        val capsuleRadiusPx = (999 * density).toInt()

        topBar?.visibility = if (isPocket) View.VISIBLE else View.GONE
        panelTag?.setTextColor(accent)
        topLiveDot?.backgroundTintList = ColorStateList.valueOf(accent)
        topLiveLabel?.setTextColor(muted)
        (topLivePill?.background?.mutate() as? GradientDrawable)?.apply {
            setColor(surface)
            setStroke(strokePx, border)
            if (isPocket) cornerRadius = 4f * density
        }

        dateView.setTextColor(muted)
        hourView.setTextColor(ink)
        colonView.setTextColor(accent)
        colonView.visibility = if (isPocket) View.GONE else View.VISIBLE
        dotColon?.visibility = if (isPocket) View.VISIBLE else View.GONE
        val dotRadius = 2f * density
        listOf(dotColonTop, dotColonBottom).forEach { dot ->
            dot?.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dotRadius
                setColor(accent)
            }
        }
        minuteView.setTextColor(ink)
        stackedHour.setTextColor(ink)
        stackedMinute.setTextColor(accent)
        faceFlip.setColors(accent, ink, surface, border)
        faceAnalog.setColors(accent, ink, muted, surface, border)
        miniCalendar.setColors(accent, ink, muted)

        alarmDot.backgroundTintList = ColorStateList.valueOf(accent)
        alarmText.setTextColor(ink)
        deskNoteText.setTextColor(muted)
        batteryPercent.setTextColor(ink)
        batteryState.setTextColor(muted)
        batteryBar.progressTintList = ColorStateList.valueOf(accent)
        batteryBar.progressBackgroundTintList = ColorStateList.valueOf(trackColor)
        dayProgressLabel.setTextColor(muted)
        dayProgressBar.progressTintList = ColorStateList.valueOf(accent)
        dayProgressBar.progressBackgroundTintList = ColorStateList.valueOf(trackColor)
        yearProgressLabel.setTextColor(muted)
        yearProgressBar.progressTintList = ColorStateList.valueOf(accent)
        yearProgressBar.progressBackgroundTintList = ColorStateList.valueOf(trackColor)

        mediaDate.setTextColor(muted)
        mediaHour.setTextColor(ink)
        mediaColon.setTextColor(accent)
        mediaMinute.setTextColor(ink)
        mediaTitle.setTextColor(ink)
        mediaArtist.setTextColor(muted)
        mediaPlayPause.backgroundTintList = ColorStateList.valueOf(accent)
        mediaPlayPause.setTextColor(onAccent)
        mediaPlayPause.isAllCaps = isPocket
        if (isExpressive) mediaPlayPause.cornerRadius = capsuleRadiusPx
        listOf(mediaPrev, mediaNext, focusReset).forEach { btn ->
            btn.isAllCaps = isPocket
            if (isExpressive) btn.cornerRadius = capsuleRadiusPx
            if (isPocket) {
                btn.backgroundTintList = ColorStateList.valueOf(surface)
                btn.strokeColor = ColorStateList.valueOf(border)
                btn.strokeWidth = strokePx
                btn.setTextColor(ink)
            } else if (expressiveActive) {
                btn.backgroundTintList = ColorStateList.valueOf(Color.parseColor("#2B2930"))
                btn.strokeWidth = 0
                btn.setTextColor(ink)
            } else if (isExpressive && nightRed) {
                btn.backgroundTintList = ColorStateList.valueOf(surface)
                btn.strokeColor = ColorStateList.valueOf(border)
                btn.strokeWidth = strokePx
                btn.setTextColor(ink)
            }
        }

        focusLabel.setTextColor(muted)
        focusTime.setTextColor(ink)
        focusRing.setColors(accent, trackColor)
        focusToggle.backgroundTintList = ColorStateList.valueOf(accent)
        focusToggle.setTextColor(onAccent)
        focusToggle.isAllCaps = isPocket
        if (isExpressive) focusToggle.cornerRadius = capsuleRadiusPx
        focusPresetButtons.forEach { (minutes, button) ->
            val selected = focusState.totalSeconds == minutes * 60
            button.isAllCaps = isPocket
            if (isExpressive) button.cornerRadius = capsuleRadiusPx
            button.backgroundTintList = ColorStateList.valueOf(if (selected) accent else surface)
            button.setTextColor(if (selected) onAccent else muted)
            if (isPocket) {
                button.strokeColor = ColorStateList.valueOf(if (selected) accent else border)
                button.strokeWidth = strokePx
            } else if (expressiveActive) {
                button.strokeWidth = 0
            }
        }

        listOf(alarmPill, calendarCard, batteryCard, mediaCard).forEach { view ->
            (view.background?.mutate() as? GradientDrawable)?.apply {
                setColor(surface)
                if (expressiveActive) {
                    setStroke(0, Color.TRANSPARENT)
                    cornerRadius = 28f * density
                } else {
                    setStroke(strokePx, border)
                    if (isPocket) cornerRadius = 10f * density
                }
            }
        }
        updateDots()
    }

    private fun updateDots() {
        TransitionManager.beginDelayedTransition(dotsContainer)
        val current = flipper.displayedChild
        panelTag?.text = "STANDBY // 0${current + 1}"
        val nightRed = isNightRedActive()
        val accent = Color.parseColor(prefs.effectiveAccentHex(nightRed))
        val inactive = when {
            nightRed -> Color.parseColor(StandByAccent.NIGHT_RED_MUTED_HEX)
            isPocket -> Color.parseColor("#26FFFFFF")
            isExpressive -> Color.parseColor("#3B383E")
            else -> ContextCompat.getColor(this, R.color.oled_border)
        }
        val density = resources.displayMetrics.density
        val dotHeight = ((if (isPocket) 4 else 6) * density).toInt()
        val activeWidth = (if (isExpressive) 22 else 20) * density
        val corner = (if (isPocket) 1.5f else 3f) * density
        dots.forEachIndexed { index, dot ->
            val active = index == current
            val params = dot.layoutParams
            params.width = (if (active) activeWidth else 6 * density).toInt()
            params.height = dotHeight
            dot.layoutParams = params
            dot.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = corner
                setColor(if (active) accent else inactive)
            }
        }
    }

    private fun updateClockAndWidgets() {
        val cal = Calendar.getInstance()
        val now = cal.time
        val is24 = android.text.format.DateFormat.is24HourFormat(this)
        val hourText = SimpleDateFormat(if (is24) "HH" else "hh", Locale.getDefault()).format(now)
        val minuteText = SimpleDateFormat("mm", Locale.getDefault()).format(now)
        val dateText = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now).uppercase(Locale.getDefault())

        dateView.text = dateText
        hourView.text = hourText
        minuteView.text = minuteText
        stackedHour.text = hourText
        stackedMinute.text = minuteText
        faceFlip.setTimeText(hourText, minuteText)
        faceAnalog.setTime(cal)
        miniCalendar.setDate(cal)

        mediaDate.text = dateText
        mediaHour.text = hourText
        mediaMinute.text = minuteText

        val dayPct = StandByProgressPolicy.dayProgressPercent(
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
        val isLeap = cal.getActualMaximum(Calendar.DAY_OF_YEAR) == 366
        val yearPct = StandByProgressPolicy.yearProgressPercent(cal.get(Calendar.DAY_OF_YEAR), isLeap)
        dayProgressLabel.text = "${getString(R.string.standby_day_label)} $dayPct%"
        dayProgressBar.progress = dayPct
        yearProgressLabel.text = "${getString(R.string.standby_year_label)} $yearPct%"
        yearProgressBar.progress = yearPct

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
        val plugged = StandByBatteryFormatter.pluggedLabel(intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0))
        val temp = StandByBatteryFormatter.formatTemperatureCelsius(intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0))

        batteryPercent.text = "$percent%"
        batteryBar.progress = percent
        val details = buildList {
            add(getString(if (charging) R.string.standby_charging else R.string.standby_discharging))
            if (plugged != null) add(plugged)
            if (temp != null) add(temp)
        }
        batteryState.text = details.joinToString(" · ")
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
