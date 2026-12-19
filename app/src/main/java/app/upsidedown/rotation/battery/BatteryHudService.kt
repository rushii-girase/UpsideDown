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
import android.graphics.drawable.GradientDrawable
import android.os.BatteryManager
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.standby.StandByBatteryFormatter

class BatteryHudService : Service() {
    private lateinit var prefsStore: BatteryPreferencesStore
    private lateinit var windowManager: WindowManager
    private lateinit var batteryManager: BatteryManager
    private lateinit var powerManager: PowerManager

    private var hudView: LinearLayout? = null
    private var hudText: TextView? = null
    private var layoutParams: WindowManager.LayoutParams? = null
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
        val text = TextView(this).apply {
            textSize = 11.5f
            typeface = ResourcesCompat.getFont(this@BatteryHudService, R.font.red_hat_display)
            fontFeatureSettings = "tnum"
            setTextColor(ContextCompat.getColor(this@BatteryHudService, R.color.oled_ink))
            gravity = Gravity.CENTER
        }
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding((10 * density).toInt(), (6 * density).toInt(), (10 * density).toInt(), (6 * density).toInt())
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#CC0E1112"))
                setStroke((1 * density).toInt(), ContextCompat.getColor(this@BatteryHudService, R.color.outline_variant))
                cornerRadius = 14f * density
            }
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
        windowManager.addView(container, params)
        hudView = container
        hudText = text
        layoutParams = params
    }

    private fun applyPrefsToHud() {
        val prefs = prefsStore.load()
        val params = layoutParams ?: return
        val view = hudView ?: return
        params.gravity = prefs.hudPosition.gravity
        try {
            windowManager.updateViewLayout(view, params)
        } catch (_: Exception) {
        }
        updateHudText()
    }

    private fun updateHudText() {
        val prefs = prefsStore.load()
        val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) ?: return
        val level = sticky.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = sticky.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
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
        val parts = buildList {
            add("$percent%")
            if (watt != null) add(watt)
            if (currentMa != null) add("${currentMa}mA")
            if (temp != null) add(temp)
        }
        val sep = if (prefs.hudOrientation == HudOrientation.VERTICAL) "\n" else " · "
        hudText?.text = parts.joinToString(sep)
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
