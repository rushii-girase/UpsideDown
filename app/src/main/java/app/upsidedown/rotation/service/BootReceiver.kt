package app.upsidedown.rotation.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.app.NotificationManager
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import app.upsidedown.rotation.permission.PermissionGate
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.standby.SharedPreferencesStandByPreferencesStore
import app.upsidedown.rotation.standby.StandByMonitorService

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_BOOT_COMPLETED) return

        val standByPrefs = SharedPreferencesStandByPreferencesStore(
            context.getSharedPreferences(
                SharedPreferencesStandByPreferencesStore.PREFS_NAME,
                Context.MODE_PRIVATE
            )
        ).load()
        if (standByPrefs.enabled) {
            try {
                StandByMonitorService.sync(context, enabled = true)
            } catch (cause: RuntimeException) {
                Log.e(TAG, "Android blocked StandBy monitor restoration after boot.", cause)
            }
        }

        val preferences = context.getSharedPreferences(
            BootRestorePolicy.PREFERENCES_NAME,
            Context.MODE_PRIVATE
        )
        val session = SharedPreferencesRotationSessionStore(preferences).load()
        if (session == null) {
            preferences.edit().putBoolean(BootRestorePolicy.KEY_RESTORE_PENDING, false).commit()
            return
        }

        if (!preferences.edit().putBoolean(BootRestorePolicy.KEY_RESTORE_PENDING, true).commit()) {
            Log.e(TAG, "Unable to persist the pending boot-restoration state.")
            return
        }

        val apiLevel = Build.VERSION.SDK_INT
        val notificationManager = context.getSystemService(NotificationManager::class.java)
        val notificationsEnabled = notificationManager.areNotificationsEnabled()
        val hasNotificationPermission = apiLevel < 33 ||
            context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val permissionsReady = PermissionGate.readiness(
            apiLevel = apiLevel,
            canWriteSettings = Settings.System.canWrite(context),
            canPostNotifications = hasNotificationPermission,
            notificationsEnabled = notificationsEnabled
        ).canStart
        if (!BootRestorePolicy.shouldRestore(session, permissionsReady)) return

        try {
            context.startForegroundService(
                Intent(context, RotationForegroundService::class.java)
                    .setAction(RotationCommand.ACTION_START)
            )
        } catch (cause: RuntimeException) {
            Log.e(TAG, "Android blocked rotation restoration after boot.", cause)
        }
    }

    private companion object {
        const val TAG = "UpsideDownBoot"
    }
}
