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
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.view.OrientationEventListener
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R

class StandByMonitorService : Service() {
    private lateinit var store: SharedPreferencesStandByPreferencesStore
    private lateinit var keyguardManager: KeyguardManager
    private lateinit var powerManager: PowerManager
    private var orientationListener: OrientationEventListener? = null
    private var screenReceiverRegistered = false
    private var isLandscape = false
    private var lastLaunchAttemptMs = 0L

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                Intent.ACTION_SCREEN_ON -> evaluateTrigger()
                Intent.ACTION_USER_PRESENT -> {
                    sendBroadcast(Intent(ACTION_DISMISS_STANDBY).setPackage(packageName))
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
        ensureChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        registerReceivers()
        startOrientationListener()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (!store.load().enabled || intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        evaluateTrigger()
        return START_STICKY
    }

    override fun onDestroy() {
        orientationListener?.disable()
        orientationListener = null
        if (screenReceiverRegistered) {
            unregisterReceiver(screenReceiver)
            screenReceiverRegistered = false
        }
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this,
            screenReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        screenReceiverRegistered = true
    }

    private fun startOrientationListener() {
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
    }

    private fun evaluateTrigger() {
        val prefs = store.load()
        val shouldLaunch = StandByTriggerPolicy.shouldLaunch(
            enabled = prefs.enabled,
            isKeyguardLocked = keyguardManager.isKeyguardLocked,
            isLandscape = isLandscape,
            isScreenInteractive = powerManager.isInteractive,
            isAlreadyShowing = StandByActivity.isVisible
        )
        if (!shouldLaunch) return
        val now = System.currentTimeMillis()
        if (now - lastLaunchAttemptMs < LAUNCH_COOLDOWN_MS) return
        lastLaunchAttemptMs = now
        val launchIntent = Intent(this, StandByActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        try {
            startActivity(launchIntent)
        } catch (_: Exception) {
            // Background launch can be restricted if overlay permission is missing.
        }
    }

    private fun ensureChannel() {
        val manager = getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.standby_channel_name),
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            setShowBadge(false)
            description = getString(R.string.standby_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, StandBySettingsActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder
            .setSmallIcon(R.drawable.ic_brand_mark)
            .setContentTitle(getString(R.string.standby_title))
            .setContentText(getString(R.string.standby_monitor_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "standby_monitor"
        const val NOTIFICATION_ID = 2002
        const val ACTION_STOP = "app.upsidedown.rotation.standby.STOP"
        const val ACTION_DISMISS_STANDBY = "app.upsidedown.rotation.standby.DISMISS"
        private const val LAUNCH_COOLDOWN_MS = 1500L

        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, StandByMonitorService::class.java)
            if (enabled) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
                context.sendBroadcast(Intent(ACTION_DISMISS_STANDBY).setPackage(context.packageName))
            }
        }
    }
}
