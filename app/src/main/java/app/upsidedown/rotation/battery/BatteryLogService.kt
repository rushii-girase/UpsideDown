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
import android.os.BatteryManager
import android.os.IBinder
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R

class BatteryLogService : Service() {
    private lateinit var prefsStore: BatteryPreferencesStore
    private lateinit var database: BatteryLogDatabase
    private lateinit var batteryManager: BatteryManager
    private var receiverRegistered = false
    private var lastLoggedMs = 0L
    private var lastChargingState: Boolean? = null

    private val batteryReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent == null) return
            when (intent.action) {
                Intent.ACTION_BATTERY_CHANGED -> recordIfDue(intent, force = false)
                Intent.ACTION_POWER_CONNECTED,
                Intent.ACTION_POWER_DISCONNECTED -> {
                    val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                    sticky?.let { recordIfDue(it, force = true) }
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        prefsStore = BatteryPreferencesStore(
            getSharedPreferences(BatteryPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        )
        database = BatteryLogDatabase(this)
        batteryManager = getSystemService(BatteryManager::class.java)
        ensureChannel()
        startForeground(NOTIFICATION_ID, buildNotification())
        registerReceivers()
        // Prune old samples (> 95 days) once on start.
        try {
            database.pruneOlderThan(System.currentTimeMillis() - BatteryLogDatabase.RETENTION_MS)
        } catch (_: Exception) {
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val prefs = prefsStore.load()
        if (!prefs.loggingEnabled || intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        val sticky = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        sticky?.let { recordIfDue(it, force = true) }
        return START_STICKY
    }

    override fun onDestroy() {
        if (receiverRegistered) {
            unregisterReceiver(batteryReceiver)
            receiverRegistered = false
        }
        database.close()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun registerReceivers() {
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_BATTERY_CHANGED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        ContextCompat.registerReceiver(
            this,
            batteryReceiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        receiverRegistered = true
    }

    private fun recordIfDue(intent: Intent, force: Boolean) {
        val prefs = prefsStore.load()
        if (!prefs.loggingEnabled) return
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        // Auto mode logs only while unplugged (and captures plug/unplug transition).
        if (prefs.autoMode && isCharging && lastChargingState == true && !force) return

        val now = System.currentTimeMillis()
        val stateChanged = lastChargingState != null && lastChargingState != isCharging
        if (!force && !stateChanged && now - lastLoggedMs < MIN_INTERVAL_MS) return

        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1)
        val percent = if (level >= 0) (level * 100 / scale) else 0
        val currentMa = BatteryHealthPolicy.normalizeCurrentMa(
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW)
        ) ?: BatteryHealthPolicy.normalizeCurrentMa(
            batteryManager.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_AVERAGE)
        )
        val voltageMv = BatteryHealthPolicy.normalizeVoltageMv(
            intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        )
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)
        val watts = BatteryHealthPolicy.rawWattage(currentMa, voltageMv)

        lastLoggedMs = now
        lastChargingState = isCharging

        try {
            database.insert(
                BatterySample(
                    timestampMs = now,
                    levelPercent = percent,
                    currentMa = currentMa,
                    voltageMv = voltageMv,
                    tempTenthsC = tempTenths,
                    wattageWatts = watts,
                    isCharging = isCharging,
                    pluggedType = plugged
                )
            )
            sendBroadcast(Intent(ACTION_LOG_UPDATED).setPackage(packageName))
            app.upsidedown.rotation.widgets.WidgetUpdater.refreshAll(this)
        } catch (_: Exception) {
        }
    }

    private fun ensureChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.battery_log_channel_name),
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
            .setContentTitle(getString(R.string.hub_battery_title))
            .setContentText(getString(R.string.battery_log_notification_text))
            .setContentIntent(openIntent)
            .setOngoing(true)
            .build()
    }

    companion object {
        const val CHANNEL_ID = "battery_log"
        const val NOTIFICATION_ID = 3001
        const val ACTION_STOP = "app.upsidedown.rotation.battery.STOP_LOG"
        const val ACTION_LOG_UPDATED = "app.upsidedown.rotation.battery.LOG_UPDATED"
        private const val MIN_INTERVAL_MS = 60_000L

        fun sync(context: Context, enabled: Boolean) {
            val intent = Intent(context, BatteryLogService::class.java)
            if (enabled) {
                ContextCompat.startForegroundService(context, intent)
            } else {
                context.stopService(intent)
            }
        }
    }
}
