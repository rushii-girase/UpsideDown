package app.upsidedown.rotation.widgets

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.MainActivity
import app.upsidedown.rotation.RotationControlActivity
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.battery.BatteryHudService
import app.upsidedown.rotation.battery.BatteryPreferencesStore
import app.upsidedown.rotation.network.NetworkActivity
import app.upsidedown.rotation.network.NetworkHudService
import app.upsidedown.rotation.network.NetworkPreferencesStore
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.service.RotationCommand
import app.upsidedown.rotation.service.RotationForegroundService
import app.upsidedown.rotation.standby.SharedPreferencesStandByPreferencesStore
import app.upsidedown.rotation.standby.StandByActivity
import app.upsidedown.rotation.standby.StandByMonitorService
import app.upsidedown.rotation.standby.StandBySettingsActivity
import java.util.concurrent.Executors

class WidgetActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            ACTION_CYCLE_ROTATION -> handleCycleRotation(context)
            ACTION_SET_MODE -> {
                val modeName = intent.getStringExtra(EXTRA_MODE)
                val mode = modeName?.let {
                    try { RotationMode.valueOf(it) } catch (_: Exception) { null }
                }
                if (mode != null) startRotationMode(context, mode)
            }
            ACTION_STOP_ROTATION -> {
                val stopIntent = Intent(context, RotationForegroundService::class.java)
                    .setAction(RotationCommand.ACTION_STOP)
                ContextCompat.startForegroundService(context, stopIntent)
            }
            ACTION_TOGGLE_STANDBY -> handleToggleStandBy(context)
            ACTION_LAUNCH_STANDBY -> {
                context.startActivity(
                    Intent(context, StandByActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
            ACTION_TOGGLE_AUTO_ROTATE -> handleToggleFixedMode(context, RotationMode.AUTO)
            ACTION_TOGGLE_FLIP_180 -> handleToggleFixedMode(context, RotationMode.REVERSE_PORTRAIT)
            ACTION_TOGGLE_BATTERY_HUD -> handleToggleBatteryHud(context)
            ACTION_TOGGLE_NETWORK_HUD -> handleToggleNetworkHud(context)
            ACTION_FOCUS_TOGGLE -> handleFocusToggle(context)
            ACTION_FOCUS_RESET -> handleFocusReset(context)
            ACTION_OPEN_TOOL -> {
                val cls = when (intent.getStringExtra(EXTRA_TOOL)) {
                    TOOL_ROTATION -> RotationControlActivity::class.java
                    TOOL_BATTERY -> BatteryActivity::class.java
                    TOOL_NETWORK -> NetworkActivity::class.java
                    TOOL_STANDBY -> StandBySettingsActivity::class.java
                    else -> MainActivity::class.java
                }
                context.startActivity(
                    Intent(context, cls)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
            }
            ACTION_REFRESH_DATA -> {
                val pending = goAsync()
                executor.execute {
                    try {
                        WidgetUpdater.refreshAllSync(context)
                    } finally {
                        pending.finish()
                    }
                }
            }
        }
    }

    private fun handleCycleRotation(context: Context) {
        val current = try {
            SharedPreferencesRotationSessionStore(
                context.getSharedPreferences(MainActivity.SESSION_PREFERENCES, Context.MODE_PRIVATE)
            ).load()?.mode
        } catch (_: Exception) {
            null
        }
        val next = WidgetPolicy.nextRotationMode(current)
        startRotationMode(context, next)
    }

    private fun startRotationMode(context: Context, mode: RotationMode) {
        if (!Settings.System.canWrite(context)) {
            context.startActivity(
                Intent(context, RotationControlActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val startIntent = Intent(context, RotationForegroundService::class.java)
            .setAction(RotationCommand.ACTION_START)
        ContextCompat.startForegroundService(context, startIntent)
        val modeIntent = Intent(context, RotationForegroundService::class.java)
            .setAction(RotationCommand.ACTION_SET_MODE)
            .putExtra(RotationForegroundService.EXTRA_MODE, mode.name)
        ContextCompat.startForegroundService(context, modeIntent)
    }

    private fun handleToggleStandBy(context: Context) {
        val store = SharedPreferencesStandByPreferencesStore(
            context.getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        val current = store.load()
        val nextEnabled = !current.enabled
        store.save(current.copy(enabled = nextEnabled))
        try {
            StandByMonitorService.sync(context, nextEnabled)
        } catch (_: Exception) {
        }
        WidgetUpdater.refreshAll(context)
    }

    private fun handleToggleFixedMode(context: Context, target: RotationMode) {
        val current = try {
            SharedPreferencesRotationSessionStore(
                context.getSharedPreferences(MainActivity.SESSION_PREFERENCES, Context.MODE_PRIVATE)
            ).load()?.mode
        } catch (_: Exception) {
            null
        }
        if (current == target) {
            val stopIntent = Intent(context, RotationForegroundService::class.java)
                .setAction(RotationCommand.ACTION_STOP)
            ContextCompat.startForegroundService(context, stopIntent)
        } else {
            startRotationMode(context, target)
        }
    }

    private fun handleToggleBatteryHud(context: Context) {
        if (!Settings.canDrawOverlays(context)) {
            context.startActivity(
                Intent(context, BatteryActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val store = BatteryPreferencesStore(
            context.getSharedPreferences(BatteryPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        val current = store.load()
        val next = !current.hudEnabled
        store.save(current.copy(hudEnabled = next))
        val svcIntent = Intent(context, BatteryHudService::class.java)
        if (next) {
            ContextCompat.startForegroundService(context, svcIntent)
        } else {
            context.stopService(svcIntent)
        }
        WidgetUpdater.refreshAll(context)
    }

    private fun handleToggleNetworkHud(context: Context) {
        if (!Settings.canDrawOverlays(context)) {
            context.startActivity(
                Intent(context, NetworkActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            return
        }
        val store = NetworkPreferencesStore(
            context.getSharedPreferences(NetworkPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        val current = store.load()
        val next = !current.hudEnabled
        store.save(current.copy(hudEnabled = next))
        val svcIntent = Intent(context, NetworkHudService::class.java)
        if (next) {
            ContextCompat.startForegroundService(context, svcIntent)
        } else {
            context.stopService(svcIntent)
        }
        WidgetUpdater.refreshAll(context)
    }

    private fun handleFocusToggle(context: Context) {
        val store = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        val cur = store.loadFocusState()
        val now = System.currentTimeMillis()
        val next = if (cur.isRunning) {
            val rem = WidgetPolicy.focusRemainingAt(cur.remainingSeconds, true, cur.endTimeMs, now)
            cur.copy(remainingSeconds = rem, isRunning = false, endTimeMs = 0L)
        } else {
            val rem = if (cur.remainingSeconds <= 0) cur.totalSeconds else cur.remainingSeconds
            cur.copy(remainingSeconds = rem, isRunning = true, endTimeMs = now + rem * 1000L)
        }
        store.saveFocusState(next)
        WidgetUpdater.refreshAll(context)
    }

    private fun handleFocusReset(context: Context) {
        val store = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        val cur = store.loadFocusState()
        store.saveFocusState(cur.copy(remainingSeconds = cur.totalSeconds, isRunning = false, endTimeMs = 0L))
        WidgetUpdater.refreshAll(context)
    }

    companion object {
        const val ACTION_CYCLE_ROTATION = "app.upsidedown.rotation.widgets.CYCLE_ROTATION"
        const val ACTION_SET_MODE = "app.upsidedown.rotation.widgets.SET_MODE"
        const val ACTION_STOP_ROTATION = "app.upsidedown.rotation.widgets.STOP_ROTATION"
        const val ACTION_TOGGLE_STANDBY = "app.upsidedown.rotation.widgets.TOGGLE_STANDBY"
        const val ACTION_LAUNCH_STANDBY = "app.upsidedown.rotation.widgets.LAUNCH_STANDBY"
        const val ACTION_TOGGLE_AUTO_ROTATE = "app.upsidedown.rotation.widgets.TOGGLE_AUTO_ROTATE"
        const val ACTION_TOGGLE_FLIP_180 = "app.upsidedown.rotation.widgets.TOGGLE_FLIP_180"
        const val ACTION_TOGGLE_BATTERY_HUD = "app.upsidedown.rotation.widgets.TOGGLE_BATTERY_HUD"
        const val ACTION_TOGGLE_NETWORK_HUD = "app.upsidedown.rotation.widgets.TOGGLE_NETWORK_HUD"
        const val ACTION_FOCUS_TOGGLE = "app.upsidedown.rotation.widgets.FOCUS_TOGGLE"
        const val ACTION_FOCUS_RESET = "app.upsidedown.rotation.widgets.FOCUS_RESET"
        const val ACTION_REFRESH_DATA = "app.upsidedown.rotation.widgets.REFRESH_DATA"
        const val ACTION_OPEN_TOOL = "app.upsidedown.rotation.widgets.OPEN_TOOL"
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_TOOL = "extra_tool"
        const val TOOL_ROTATION = "rotation"
        const val TOOL_BATTERY = "battery"
        const val TOOL_NETWORK = "network"
        const val TOOL_STANDBY = "standby"

        private val executor = Executors.newSingleThreadExecutor()

        fun actionPendingIntent(
            context: Context,
            action: String,
            requestCode: Int,
            mode: RotationMode? = null
        ): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java).setAction(action)
            if (mode != null) intent.putExtra(EXTRA_MODE, mode.name)
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        fun activityPendingIntent(context: Context, cls: Class<*>, requestCode: Int): PendingIntent {
            val intent = Intent(context, cls)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            return PendingIntent.getActivity(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
