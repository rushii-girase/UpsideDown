package app.upsidedown.rotation.standby

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.OrientationEventListener
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R

class StandByMonitorService : Service(), SensorEventListener {
    private lateinit var store: SharedPreferencesStandByPreferencesStore
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var powerManager: PowerManager
    private lateinit var notificationManager: NotificationManager
    private var sensorManager: SensorManager? = null
    private var accelerometer: Sensor? = null
    private var orientationListener: OrientationEventListener? = null
    private var screenReceiverRegistered = false
    private var isLandscape = false
    private var lastLaunchAttemptMs = 0L
    private var suppressedUntilMs = 0L

    private val handler = Handler(Looper.getMainLooper())
    private val delayedTriggerRunnable = Runnable { evaluateTrigger() }

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_OFF -> {
                    handler.removeCallbacks(delayedTriggerRunnable)
                    // Give the keyguard ~700ms to finish locking before evaluating.
                    handler.postDelayed(delayedTriggerRunnable, SCREEN_OFF_LOCK_DELAY_MS)
                }
                Intent.ACTION_SCREEN_ON -> {
                    handler.removeCallbacks(delayedTriggerRunnable)
                    evaluateTrigger()
                }
                Intent.ACTION_USER_PRESENT -> {
                    handler.removeCallbacks(delayedTriggerRunnable)
                    suppressedUntilMs = 0L
                    cancelFullScreenNotification(this@StandByMonitorService)
                    sendBroadcast(Intent(ACTION_DISMISS_STANDBY).setPackage(packageName))
                }
                ACTION_USER_DISMISSED -> {
                    suppressedUntilMs = System.currentTimeMillis() + DISMISS_COOLDOWN_MS
                    cancelFullScreenNotification(this@StandByMonitorService)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        store = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        keyguardManager = getSystemService(KeyguardManager::class.java)
        powerManager = getSystemService(PowerManager::class.java)
        notificationManager = getSystemService(NotificationManager::class.java)
        sensorManager = getSystemService(SensorManager::class.java)
        accelerometer = sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        ensureChannels()
        startForeground(NOTIFICATION_ID, buildMonitorNotification())
        registerReceivers()
        startOrientationTracking()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!store.load().enabled || intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        evaluateTrigger()
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        orientationListener?.disable()
        orientationListener = null
        sensorManager?.unregisterListener(this)
        if (screenReceiverRegistered) {
            unregisterReceiver(screenReceiver)
            screenReceiverRegistered = false
        }
        cancelFullScreenNotification(this)
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onSensorChanged(event: SensorEvent?) {
        val values = event?.values ?: return
        if (values.size < 2) return
        val nextLandscape = StandByTriggerPolicy.isLandscapeGravity(values[0], values[1])
        if (nextLandscape != isLandscape) {
            isLandscape = nextLandscape
            if (isLandscape) evaluateTrigger()
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
            addAction(ACTION_USER_DISMISSED)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
    }

    private fun startOrientationTracking() {
        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val nextLandscape = StandByTriggerPolicy.isLandscapeAngle(orientation)
                if (nextLandscape != isLandscape) {
                    isLandscape = nextLandscape
                    if (isLandscape) evaluateTrigger()
                }
            }
        }.also {
            if (it.canDetectOrientation()) it.enable()
        }
        accelerometer?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_NORMAL)
        }
    }

    private fun evaluateTrigger() {
        val prefs = store.load()
        val now = System.currentTimeMillis()
        val shouldLaunch = StandByTriggerPolicy.shouldLaunch(
            enabled = prefs.enabled,
            isKeyguardLocked = keyguardManager.isKeyguardLocked,
            isLandscape = isLandscape,
            isAlreadyShowing = StandByActivity.isVisible,
            nowMs = now,
            suppressedUntilMs = suppressedUntilMs
        )
        if (!shouldLaunch) return
        if (now - lastLaunchAttemptMs < LAUNCH_COOLDOWN_MS) return
        lastLaunchAttemptMs = now
        launchStandBy()
    }

    private fun launchStandBy() {
        val launchIntent = Intent(this, StandByActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_NO_USER_ACTION
            )
        }

        // Briefly wake the display so lock-screen launch is visible when screen just turned off.
        if (!powerManager.isInteractive) {
            try {
                @Suppress("DEPRECATION")
                val wakeLock = powerManager.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or PowerManager.ACQUIRE_CAUSES_WAKEUP,
                    "upsidedown:standby_wake"
                )
                wakeLock.acquire(WAKE_LOCK_MS)
            } catch (_: Exception) {
            }
        }

        // Always attempt direct launch (succeeds when SYSTEM_ALERT_WINDOW is granted).
        var launchedDirectly = false
        try {
            if (Settings.canDrawOverlays(this) || powerManager.isInteractive) {
                startActivity(launchIntent)
                launchedDirectly = true
            }
        } catch (_: Exception) {
            launchedDirectly = false
        }

        // Also post full-screen intent notification when supported (reliable backup on Android 10–16).
        val canFullScreen = Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE ||
            notificationManager.canUseFullScreenIntent()
        if (!launchedDirectly || (!powerManager.isInteractive && canFullScreen)) {
            val fullScreenPendingIntent = PendingIntent.getActivity(
                this,
                FULL_SCREEN_NOTIFICATION_ID,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val fullScreenNotification = Notification.Builder(this, LAUNCH_CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_brand_mark)
                .setContentTitle(getString(R.string.standby_title))
                .setContentText(getString(R.string.standby_entry_subtitle))
                .setCategory(Notification.CATEGORY_ALARM)
                .setVisibility(Notification.VISIBILITY_PUBLIC)
                .setAutoCancel(true)
                .setFullScreenIntent(fullScreenPendingIntent, true)
                .setContentIntent(fullScreenPendingIntent)
                .build()
            try {
                notificationManager.notify(FULL_SCREEN_NOTIFICATION_ID, fullScreenNotification)
            } catch (_: Exception) {
            }
        }
    }

    private fun ensureChannels() {
        val monitorChannel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.standby_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            description = getString(R.string.standby_channel_description)
        }
        val launchChannel = NotificationChannel(
            LAUNCH_CHANNEL_ID,
            getString(R.string.standby_launch_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            setShowBadge(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setSound(null, null)
            enableVibration(false)
        }
        notificationManager.createNotificationChannel(monitorChannel)
        notificationManager.createNotificationChannel(launchChannel)
    }

    private fun buildMonitorNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, StandBySettingsActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_brand_mark)
            .setContentTitle(getString(R.string.standby_title))
            .setContentText(getString(R.string.standby_monitor_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "standby_monitor"
        const val LAUNCH_CHANNEL_ID = "standby_launch"
        const val NOTIFICATION_ID = 2002
        const val FULL_SCREEN_NOTIFICATION_ID = 2003
        const val ACTION_STOP = "app.upsidedown.rotation.standby.STOP"
        const val ACTION_DISMISS_STANDBY = "app.upsidedown.rotation.standby.DISMISS"
        const val ACTION_USER_DISMISSED = "app.upsidedown.rotation.standby.USER_DISMISSED"
        private const val LAUNCH_COOLDOWN_MS = 1500L
        private const val SCREEN_OFF_LOCK_DELAY_MS = 700L
        private const val DISMISS_COOLDOWN_MS = 10_000L
        private const val WAKE_LOCK_MS = 3_000L

        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, StandByMonitorService::class.java)
            if (enabled) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
                cancelFullScreenNotification(context)
                context.sendBroadcast(Intent(ACTION_DISMISS_STANDBY).setPackage(context.packageName))
            }
            try {
                app.upsidedown.rotation.widgets.WidgetUpdater.refreshAll(context)
            } catch (_: Exception) {
            }
        }

        fun cancelFullScreenNotification(context: Context) {
            context.getSystemService(NotificationManager::class.java)?.cancel(FULL_SCREEN_NOTIFICATION_ID)
        }
    }
}
