package app.upsidedown.rotation.network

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
import android.net.TrafficStats
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.HudOrientation
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.theme.AppThemeMode

class NetworkHudService : Service() {

    private lateinit var windowManager: WindowManager
    private lateinit var prefsStore: NetworkPreferencesStore
    private var hudView: LinearLayout? = null
    private var downLabel: TextView? = null
    private var upLabel: TextView? = null
    private var appliedThemeMode: AppThemeMode? = null

    private val handler = Handler(Looper.getMainLooper())
    private var screenInteractive = true
    private var receiverRegistered = false
    private var lastTs = 0L
    private var lastRx = -1L
    private var lastTx = -1L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    screenInteractive = false
                    handler.removeCallbacks(updateRunnable)
                }
                Intent.ACTION_SCREEN_ON -> {
                    screenInteractive = true
                    resetCounters()
                    handler.removeCallbacks(updateRunnable)
                    handler.post(updateRunnable)
                }
            }
        }
    }

    private val updateRunnable = object : Runnable {
        override fun run() {
            if (!screenInteractive) return
            updateHudText()
            handler.postDelayed(this, 500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WindowManager::class.java)
        prefsStore = NetworkPreferencesStore(
            getSharedPreferences(NetworkPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        ensureChannel()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
        }
        ContextCompat.registerReceiver(this, screenReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
        resetCounters()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        if (!Settings.canDrawOverlays(this)) {
            stopSelf()
            return START_NOT_STICKY
        }
        attachOrRefreshOverlay()
        handler.removeCallbacks(updateRunnable)
        if (screenInteractive) handler.post(updateRunnable)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(updateRunnable)
        if (receiverRegistered) {
            unregisterReceiver(screenReceiver)
            receiverRegistered = false
        }
        removeOverlay()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun resetCounters() {
        lastTs = SystemClock.elapsedRealtime()
        lastRx = TrafficStats.getTotalRxBytes()
        lastTx = TrafficStats.getTotalTxBytes()
    }

    private fun attachOrRefreshOverlay() {
        val prefs = prefsStore.load()
        val themeMode = AppThemeManager.load(this)
        val isPocket = themeMode == AppThemeMode.POCKET_INSTRUMENT
        val isExpressive = themeMode == AppThemeMode.M3_EXPRESSIVE_BENTO
        removeOverlay()

        val density = resources.displayMetrics.density
        val padH = (8 * density).toInt()
        val padV = (4 * density).toInt()

        val container: LinearLayout
        val down: TextView
        val up: TextView

        if (isPocket) {
            val monoFont = ResourcesCompat.getFont(this, R.font.jetbrains_mono)
            val dotSizePx = (5 * density).toInt().coerceAtLeast(1)
            val dotView = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dotSizePx, dotSizePx).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    marginEnd = dotSizePx
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FF4D2D"))
                }
            }
            down = TextView(this).apply {
                setTextColor(Color.parseColor("#FAFAFA"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.MONOSPACE
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                text = "↓ 0B"
            }
            up = TextView(this).apply {
                setTextColor(Color.parseColor("#A1A1AA"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                typeface = monoFont ?: Typeface.MONOSPACE
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                text = "↑ 0B"
                if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    setPadding((6 * density).toInt(), 0, 0, 0)
                }
            }
            val labelsGroup = LinearLayout(this).apply {
                orientation = if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    LinearLayout.HORIZONTAL
                } else {
                    LinearLayout.VERTICAL
                }
                gravity = if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    Gravity.CENTER_VERTICAL
                } else {
                    Gravity.START
                }
                addView(down)
                addView(up)
            }
            container = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                elevation = 0f
                setPadding(padH, padV, padH, padV)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 6f * density
                    setColor(Color.parseColor("#D9080808"))
                    setStroke((1 * density).toInt().coerceAtLeast(1), Color.parseColor("#33FFFFFF"))
                }
                addView(dotView)
                addView(labelsGroup)
            }
        } else if (isExpressive) {
            val expFont = runCatching { ResourcesCompat.getFont(this, R.font.inter_bold) }.getOrNull()
                ?: runCatching { ResourcesCompat.getFont(this, R.font.inter) }.getOrNull()
            val dotSizePx = (6 * density).toInt().coerceAtLeast(1)
            val dotView = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(dotSizePx, dotSizePx).apply {
                    gravity = Gravity.CENTER_VERTICAL
                    marginEnd = dotSizePx
                }
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#B8F2E6"))
                }
            }
            down = TextView(this).apply {
                setTextColor(Color.parseColor("#D0BCFF"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                typeface = expFont ?: Typeface.DEFAULT_BOLD
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                text = "↓ 0B"
            }
            up = TextView(this).apply {
                setTextColor(Color.parseColor("#FFD88A"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = expFont ?: Typeface.DEFAULT_BOLD
                fontFeatureSettings = "tnum"
                includeFontPadding = false
                text = "↑ 0B"
                if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    setPadding((8 * density).toInt(), 0, 0, 0)
                }
            }
            val labelsGroup = LinearLayout(this).apply {
                orientation = if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    LinearLayout.HORIZONTAL
                } else {
                    LinearLayout.VERTICAL
                }
                gravity = if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    Gravity.CENTER_VERTICAL
                } else {
                    Gravity.START
                }
                addView(down)
                addView(up)
            }
            val expPadH = (12 * density).toInt()
            val expPadV = (6 * density).toInt()
            container = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                elevation = 0f
                setPadding(expPadH, expPadV, expPadH, expPadV)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 999f * density
                    setColor(Color.parseColor("#D9211F26"))
                }
                addView(dotView)
                addView(labelsGroup)
            }
        } else {
            container = LinearLayout(this).apply {
                orientation = if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    LinearLayout.HORIZONTAL
                } else {
                    LinearLayout.VERTICAL
                }
                gravity = Gravity.CENTER
                setPadding(padH, padV, padH, padV)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = 10 * density
                    setColor(Color.parseColor("#CC191C1D"))
                    setStroke((1 * density).toInt(), Color.parseColor("#663F484A"))
                }
            }

            down = TextView(this).apply {
                setTextColor(ContextCompat.getColor(this@NetworkHudService, R.color.primary))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
                typeface = Typeface.DEFAULT_BOLD
                fontFeatureSettings = "tnum"
                text = "↓ 0B"
            }
            up = TextView(this).apply {
                setTextColor(Color.parseColor("#E07A5F"))
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f)
                fontFeatureSettings = "tnum"
                text = "↑ 0B"
                if (prefs.hudOrientation == HudOrientation.HORIZONTAL) {
                    setPadding((6 * density).toInt(), 0, 0, 0)
                }
            }

            container.addView(down)
            container.addView(up)
        }

        downLabel = down
        upLabel = up
        hudView = container
        appliedThemeMode = themeMode

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = prefs.hudPosition.gravity
            x = (12 * density).toInt()
            y = (36 * density).toInt()
        }

        try {
            windowManager.addView(container, params)
        } catch (_: Exception) {
            hudView = null
            downLabel = null
            upLabel = null
            appliedThemeMode = null
        }
    }

    private fun updateHudText() {
        if (AppThemeManager.load(this) != appliedThemeMode) {
            attachOrRefreshOverlay()
        }
        val now = SystemClock.elapsedRealtime()
        val elapsed = (now - lastTs).coerceAtLeast(150L)
        val curRx = TrafficStats.getTotalRxBytes()
        val curTx = TrafficStats.getTotalTxBytes()
        val rxBps = NetworkFormatPolicy.speedBytesPerSec(
            NetworkFormatPolicy.safeDelta(lastRx, curRx),
            elapsed
        )
        val txBps = NetworkFormatPolicy.speedBytesPerSec(
            NetworkFormatPolicy.safeDelta(lastTx, curTx),
            elapsed
        )
        downLabel?.text = "↓ ${NetworkFormatPolicy.formatSpeedCompact(rxBps)}"
        upLabel?.text = "↑ ${NetworkFormatPolicy.formatSpeedCompact(txBps)}"
        lastTs = now
        lastRx = curRx
        lastTx = curTx
    }

    private fun removeOverlay() {
        hudView?.let {
            try {
                windowManager.removeView(it)
            } catch (_: Exception) {
                // already removed
            }
        }
        hudView = null
        downLabel = null
        upLabel = null
        appliedThemeMode = null
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.network_hud_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, NetworkActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_mode_auto)
            .setContentTitle(getString(R.string.network_hud_notif_title))
            .setContentText(getString(R.string.network_hud_notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "network_hud"
        private const val NOTIFICATION_ID = 4202
    }
}
