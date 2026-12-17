package app.upsidedown.rotation.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import app.upsidedown.rotation.MainActivity
import app.upsidedown.rotation.R
import app.upsidedown.rotation.rotation.ActiveRotationSession
import app.upsidedown.rotation.rotation.RotationMode

internal class RotationNotification(private val context: Context) {
    private val notificationManager =
        context.getSystemService(NotificationManager::class.java)

    fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            notificationManager.createNotificationChannel(
                NotificationChannel(
                    CHANNEL_ID,
                    context.getString(R.string.notification_channel_name),
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = context.getString(R.string.notification_channel_description)
                }
            )
        }
    }

    fun build(session: ActiveRotationSession?, error: String? = null): Notification {
        val mode = session?.mode ?: RotationMode.AUTO
        return Notification.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_menu_rotate)
            .setContentTitle(context.getString(R.string.notification_title))
            .setContentText(
                error ?: context.getString(R.string.notification_mode, context.getString(modeName(mode)))
            )
            .setContentIntent(activityPendingIntent())
            .setCategory(Notification.CATEGORY_SERVICE)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .addAction(
                Notification.Action.Builder(
                    null,
                    context.getString(R.string.mode_auto),
                    commandPendingIntent(RotationCommand.ACTION_SET_MODE, RotationMode.AUTO, REQUEST_AUTO)
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    context.getString(R.string.lock_current),
                    commandPendingIntent(
                        RotationCommand.ACTION_LOCK_CURRENT,
                        null,
                        REQUEST_LOCK_CURRENT
                    )
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    null,
                    context.getString(R.string.stop_control),
                    commandPendingIntent(RotationCommand.ACTION_STOP, null, REQUEST_STOP)
                ).build()
            )
            .build()
    }

    private fun activityPendingIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            context,
            REQUEST_CONTENT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun commandPendingIntent(
        action: String,
        mode: RotationMode?,
        requestCode: Int
    ): PendingIntent {
        val intent = Intent(context, RotationForegroundService::class.java)
            .setAction(action)
        if (mode != null) {
            intent.putExtra(RotationForegroundService.EXTRA_MODE, mode.name)
        }
        return PendingIntent.getService(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun modeName(mode: RotationMode): Int = when (mode) {
        RotationMode.AUTO -> R.string.mode_auto
        RotationMode.PORTRAIT -> R.string.mode_portrait
        RotationMode.LANDSCAPE -> R.string.mode_landscape
        RotationMode.REVERSE_PORTRAIT -> R.string.mode_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE -> R.string.mode_reverse_landscape
    }

    companion object {
        const val CHANNEL_ID = "rotation_control"
        const val NOTIFICATION_ID = 4101

        private const val REQUEST_CONTENT = 4102
        private const val REQUEST_AUTO = 4103
        private const val REQUEST_LOCK_CURRENT = 4104
        private const val REQUEST_STOP = 4105
    }
}
