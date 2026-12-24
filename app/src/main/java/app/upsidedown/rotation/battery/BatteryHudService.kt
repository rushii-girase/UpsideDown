package app.upsidedown.rotation.battery

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.standby.StandByBatteryFormatter
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.theme.AppThemeMode

class BatteryHudService : Service() {
    private lateinit var prefsStore: BatteryPreferencesStore
    private lateinit var windowManager: WindowManager
    private lateinit var batteryManager: BatteryManager
    private lateinit var powerManager: PowerManager

    private var hudView: LinearLayout? = null
    private var dotView: View? = null
    private var dotDrawable: GradientDrawable? = null
    private var hudText: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var appliedThemeMode: AppThemeMode? = null
    private var appliedOrientation: HudOrientation? = null
    private var receiverRegistered = false
    private val handler = Handler(Looper.getMainLooper())

    private val refreshRunnable = object : Runnable {
        override fun run() {
            if (powerManager.isInteractive) {
                updateHudText()
                handler.postDelayed(this, 2000L)
            }
        }
    }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> handler.removeCallbacks(refreshRunnable)
                Intent.ACTION_SCREEN_ON -> {
                    handler.removeCallbacks(refreshRunnable)
                    handler.post(refreshRunnable)
                }
                ACTION_REFRESH_LAYOUT -> applyPrefsToHud()
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefsStore = BatteryPreferencesStore(
            getSharedPreferences(BatteryPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        windowManager = getSystemService(WindowManager::class.java)
        batteryManager = getSystemService(BatteryManager::class.java)
        powerManager = getSystemService(PowerManager::class.java)
        ensureChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        registerReceivers()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = prefsStore.load()
        if (!prefs.hudEnabled || !Settings.canDrawOverlays(this) || intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        ensureHudView()
        applyPrefsToHud()
        handler.removeCallbacks(refreshRunnable)
        if (powerManager.isInteractive) handler.post(refreshRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (receiverRegistered) {
            unregisterReceiver(screenReceiver)
            receiverRegistered = false
        }
        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
            }
        }
        hudView = null
        dotView = null
        dotDrawable = null
        hudText = null
        layoutParams = null
        appliedThemeMode = null
        appliedOrientation = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(ACTION_REFRESH_LAYOUT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun ensureHudView() {
        if (hudView != null) return
        val density = resources.displayMetrics.density
        val dotSizePx = (6 * density).toInt().coerceAtLeast(1)
        val dotBg = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(COLOR_INK_MUTED))
        }
        val dot = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(dotSizePx, dotSizePx).apply {
                gravity = Gravity.CENTER_VERTICAL
                marginEnd = dotSizePx
            }
            background = dotBg
        }
        val text = TextView(this).apply {
            fontFeatureSettings = "tnum"
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            elevation = 0f
            addView(dot)
            addView(text)
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            val margin = (14 * density).toInt()
            x = margin
            y = (36 * density).toInt()
        }
        hudView = container
        dotView = dot
        dotDrawable = dotBg
        hudText = text
        layoutParams = params
        applyStylingToHud(AppThemeManager.load(this), prefsStore.load().hudOrientation)
        try {
            windowManager.addView(container, params)
        } catch (_: Exception) {
            hudView = null
            dotView = null
            dotDrawable = null
            hudText = null
            layoutParams = null
            appliedThemeMode = null
            appliedOrientation = null
        }
    }

    private fun applyStylingToHud(themeMode: AppThemeMode, orientation: HudOrientation) {
        val container = hudView ?: return
        val dot = dotView ?: return
        val text = hudText ?: return
        val density = resources.displayMetrics.density
        val isPocket = themeMode == AppThemeMode.POCKET_INSTRUMENT
        val isExpressive = themeMode == AppThemeMode.M3_EXPRESSIVE_BENTO

        if (isPocket) {
            val dotSizePx = (6 * density).toInt().coerceAtLeast(1)
            (dot.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = dotSizePx
                height = dotSizePx
                marginEnd = dotSizePx
            }
            val padH = (10 * density).toInt()
            val padV = (5 * density).toInt()
            container.setPadding(padH, padV, padH, padV)
            container.elevation = 0f
            container.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor(COLOR_CAPSULE_BG))
                setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor(COLOR_CAPSULE_STROKE))
                cornerRadius = 6f * density
            }
            dot.visibility = View.VISIBLE
            text.textSize = 11f
            text.typeface = ResourcesCompat.getFont(this, R.font.jetbrains_mono) ?: Typeface.MONOSPACE
            text.fontFeatureSettings = "tnum"
            text.includeFontPadding = false
            text.setTextColor(Color.parseColor(COLOR_INK))
            text.gravity = if (orientation == HudOrientation.VERTICAL) Gravity.START else Gravity.CENTER_VERTICAL
        } else if (isExpressive) {
            val dotSizePx = (7 * density).toInt().coerceAtLeast(1)
            (dot.layoutParams as? LinearLayout.LayoutParams)?.apply {
                width = dotSizePx
                height = dotSizePx
                marginEnd = dotSizePx
            }
            dotDrawable?.setColor(Color.parseColor(COLOR_EXP_INK_DIM))
            val padH = (12 * density).toInt()
            val padV = (6 * density).toInt()
            container.setPadding(padH, padV, padH, padV)
            container.elevation = 0f
            container.background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(Color.parseColor(COLOR_EXP_CAPSULE_BG))
                cornerRadius = 999f * density
            }
            dot.visibility = View.VISIBLE
            text.textSize = 11.5f
            text.typeface = runCatching { ResourcesCompat.getFont(this, R.font.inter_bold) }.getOrNull()
                ?: runCatching { ResourcesCompat.getFont(this, R.font.inter) }.getOrNull()
                ?: Typeface.DEFAULT_BOLD
            text.fontFeatureSettings = "tnum"
            text.includeFontPadding = false
            text.setTextColor(Color.parseColor(COLOR_EXP_INK))
            text.gravity = if (orientation == HudOrientation.VERTICAL) Gravity.START else Gravity.CENTER_VERTICAL
        } else {
            val padH = (10 * density).toInt()
            val padV = (6 * density).toInt()
            container.setPadding(padH, padV, padH, padV)
            container.elevation = 0f
            container.background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC0E1112"))
                setStroke((1 * density).toInt(), ContextCompat.getColor(this@BatteryHudService, R.color.outline_variant))
                cornerRadius = 14f * density
            }
            dot.visibility = View.GONE
            text.textSize = 11.5f
            text.typeface = ResourcesCompat.getFont(this, R.font.red_hat_display)
            text.fontFeatureSettings = "tnum"
            text.includeFontPadding = true
            text.setTextColor(ContextCompat.getColor(this, R.color.oled_ink))
            text.gravity = Gravity.CENTER
        }
        appliedThemeMode = themeMode
        appliedOrientation = orientation
    }

    private fun applyPrefsToHud() {
        val prefs = prefsStore.load()
        val params = layoutParams ?: return
        val view = hudView ?: return
        applyStylingToHud(AppThemeManager.load(this), prefs.hudOrientation)
        params.gravity = prefs.hudPosition.gravity
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
        updateHudText()
    }

    private fun updateHudText() {
        val prefs = prefsStore.load()
        val themeMode = AppThemeManager.load(this)
        if (themeMode != appliedThemeMode || prefs.hudOrientation != appliedOrientation) {
            applyStylingToHud(themeMode, prefs.hudOrientation)
        }
        val isPocket = themeMode == AppThemeMode.POCKET_INSTRUMENT
        val isExpressive = themeMode == AppThemeMode.M3_EXPRESSIVE_BENTO
        val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
        val status = sticky.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val currentMa = BatteryHealthPolicy.normalizeCurrentMa(
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        ) ?: BatteryHealthPolicy.normalizeCurrentMa(
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        )
        val voltageMv = BatteryHealthPolicy.normalizeVoltageMv(
            sticky.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        )
        val watt = BatteryHealthPolicy.estimateWattage(currentMa, voltageMv)
        val temp = StandByBatteryFormatter.formatTemperatureCelsius(
            sticky.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        )
        val sep = if (prefs.hudOrientation == HudOrientation.VERTICAL) "\n" else " · "
        if (isPocket) {
            val accentColor = Color.parseColor(COLOR_ACCENT)
            val mutedColor = Color.parseColor(COLOR_INK_MUTED)
            val inkColor = Color.parseColor(COLOR_INK)
            val sepColor = Color.parseColor(COLOR_INK_DIM)
            dotDrawable?.setColor(if (isCharging) accentColor else mutedColor)

            val secondaryText: String
            val secondaryColor: Int
            if (isCharging) {
                secondaryText = watt ?: temp ?: if (status == BatteryManager.BATTERY_STATUS_FULL) "FULL" else "CHG"
                secondaryColor = if (watt != null || temp == null) accentColor else mutedColor
            } else {
                secondaryText = temp ?: "IDLE"
                secondaryColor = mutedColor
            }

            val builder = SpannableStringBuilder()
            val pctText = "$percent%"
            builder.append(pctText)
            builder.setSpan(ForegroundColorSpan(inkColor), 0, pctText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            builder.setSpan(StyleSpan(Typeface.BOLD), 0, pctText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            val sepStart = builder.length
            builder.append(sep)
            if (prefs.hudOrientation != HudOrientation.VERTICAL) {
                builder.setSpan(ForegroundColorSpan(sepColor), sepStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            val secStart = builder.length
            builder.append(secondaryText)
            builder.setSpan(ForegroundColorSpan(secondaryColor), secStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            hudText?.text = builder
        } else if (isExpressive) {
            val mintColor = Color.parseColor(COLOR_EXP_MINT)
            val mutedColor = Color.parseColor(COLOR_EXP_INK_MUTED)
            val dimColor = Color.parseColor(COLOR_EXP_INK_DIM)
            val inkColor = Color.parseColor(COLOR_EXP_INK)
            dotDrawable?.setColor(if (isCharging) mintColor else dimColor)

            val secondaryText: String
            val secondaryColor: Int
            if (isCharging) {
                secondaryText = watt ?: temp ?: if (status == BatteryManager.BATTERY_STATUS_FULL) "FULL" else "CHG"
                secondaryColor = if (watt != null || temp == null) mintColor else mutedColor
            } else {
                secondaryText = temp ?: "IDLE"
                secondaryColor = mutedColor
            }

            val builder = SpannableStringBuilder()
            val pctText = "$percent%"
            builder.append(pctText)
            builder.setSpan(ForegroundColorSpan(inkColor), 0, pctText.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)

            val sepStart = builder.length
            builder.append(sep)
            if (prefs.hudOrientation != HudOrientation.VERTICAL) {
                builder.setSpan(ForegroundColorSpan(dimColor), sepStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }

            val secStart = builder.length
            builder.append(secondaryText)
            builder.setSpan(ForegroundColorSpan(secondaryColor), secStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            hudText?.text = builder
        } else {
            val parts = buildList {
                add("$percent%")
                if (watt != null) add(watt)
                if (currentMa != null) add("${currentMa}mA")
                if (temp != null) add(temp)
            }
            hudText?.text = parts.joinToString(sep)
        }
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.battery_hud_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, BatteryActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_brand_mark)
            .setContentTitle(getString(R.string.battery_hud_title))
            .setContentText(getString(R.string.battery_hud_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "battery_hud"
        const val NOTIFICATION_ID = 3002
        const val ACTION_STOP = "app.upsidedown.rotation.battery.STOP_HUD"
        const val ACTION_REFRESH_LAYOUT = "app.upsidedown.rotation.battery.REFRESH_HUD"

        private const val COLOR_CAPSULE_BG = "#D9080808"
        private const val COLOR_CAPSULE_STROKE = "#33FFFFFF"
        private const val COLOR_ACCENT = "#FF4D2D"
        private const val COLOR_INK = "#FAFAFA"
        private const val COLOR_INK_MUTED = "#8E8E93"
        private const val COLOR_INK_DIM = "#52525B"
        private const val COLOR_EXP_CAPSULE_BG = "#D9211F26"
        private const val COLOR_EXP_MINT = "#B8F2E6"
        private const val COLOR_EXP_INK = "#E6E0E9"
        private const val COLOR_EXP_INK_MUTED = "#CAC4D0"
        private const val COLOR_EXP_INK_DIM = "#938F99"

        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, BatteryHudService::class.java)
            if (enabled) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        }
    }
}
