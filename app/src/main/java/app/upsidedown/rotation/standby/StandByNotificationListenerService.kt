package app.upsidedown.rotation.standby

import android.app.Notification
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.view.KeyEvent
import java.util.concurrent.CopyOnWriteArraySet

data class StandByMediaSnapshot(
    val title: String,
    val artist: String,
    val isPlaying: Boolean,
    val positionMs: Long,
    val durationMs: Long
)

object StandByDataHub {
    interface Listener {
        fun onStandByDataChanged()
    }

    private val listeners = CopyOnWriteArraySet<Listener>()

    @Volatile
    var rawNotifications: List<StandByNotificationItem> = emptyList()
        private set

    @Volatile
    var mediaSnapshot: StandByMediaSnapshot? = null
        private set

    @Volatile
    private var activeMediaController: MediaController? = null

    fun addListener(listener: Listener) {
        listeners.add(listener)
    }

    fun removeListener(listener: Listener) {
        listeners.remove(listener)
    }

    fun updateNotifications(items: List<StandByNotificationItem>) {
        rawNotifications = items
        notifyListeners()
    }

    fun updateMedia(controller: MediaController?, snapshot: StandByMediaSnapshot?) {
        activeMediaController = controller
        mediaSnapshot = snapshot
        notifyListeners()
    }

    fun playPause(context: Context) {
        val controller = activeMediaController
        if (controller != null) {
            val state = controller.playbackState?.state
            if (state == PlaybackState.STATE_PLAYING) {
                controller.transportControls.pause()
            } else {
                controller.transportControls.play()
            }
        } else {
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)
        }
    }

    fun skipNext(context: Context) {
        val controller = activeMediaController
        if (controller != null) {
            controller.transportControls.skipToNext()
        } else {
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_NEXT)
        }
    }

    fun skipPrevious(context: Context) {
        val controller = activeMediaController
        if (controller != null) {
            controller.transportControls.skipToPrevious()
        } else {
            dispatchMediaKey(context, KeyEvent.KEYCODE_MEDIA_PREVIOUS)
        }
    }

    private fun dispatchMediaKey(context: Context, keyCode: Int) {
        val audioManager = context.getSystemService(AudioManager::class.java) ?: return
        val eventTime = SystemClock.uptimeMillis()
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_DOWN, keyCode, 0))
        audioManager.dispatchMediaKeyEvent(KeyEvent(eventTime, eventTime, KeyEvent.ACTION_UP, keyCode, 0))
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabled = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val flat = ComponentName(context, StandByNotificationListenerService::class.java).flattenToString()
        return enabled.split(':').any { it.equals(flat, ignoreCase = true) }
    }

    private fun notifyListeners() {
        listeners.forEach { it.onStandByDataChanged() }
    }
}

class StandByNotificationListenerService : NotificationListenerService() {
    private var mediaSessionManager: MediaSessionManager? = null
    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        updateActiveMedia(controllers.orEmpty())
    }

    override fun onListenerConnected() {
        super.onListenerConnected()
        refreshNotifications()
        val manager = getSystemService(MediaSessionManager::class.java)
        mediaSessionManager = manager
        try {
            val component = ComponentName(this, StandByNotificationListenerService::class.java)
            manager?.addOnActiveSessionsChangedListener(sessionsListener, component)
            updateActiveMedia(manager?.getActiveSessions(component).orEmpty())
        } catch (_: SecurityException) {
            StandByDataHub.updateMedia(null, null)
        }
    }

    override fun onListenerDisconnected() {
        try {
            mediaSessionManager?.removeOnActiveSessionsChangedListener(sessionsListener)
        } catch (_: Exception) {
        }
        StandByDataHub.updateNotifications(emptyList())
        StandByDataHub.updateMedia(null, null)
        super.onListenerDisconnected()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    override fun onNotificationRemoved(sbn: StatusBarNotification?) {
        refreshNotifications()
    }

    private fun refreshNotifications() {
        val active = try {
            activeNotifications.orEmpty()
        } catch (_: Exception) {
            emptyArray()
        }
        val rankingMap = try {
            currentRanking
        } catch (_: Exception) {
            null
        }
        val ranking = Ranking()
        val pm = packageManager
        val grouped = active
            .filter { it.packageName != packageName }
            .groupBy { it.packageName }
            .mapNotNull { (pkg, sbns) ->
                val latest = sbns.maxByOrNull { it.postTime } ?: return@mapNotNull null
                val notif = latest.notification ?: return@mapNotNull null
                val isOngoing = (notif.flags and Notification.FLAG_ONGOING_EVENT) != 0 ||
                    (notif.flags and Notification.FLAG_FOREGROUND_SERVICE) != 0
                val isLow = rankingMap != null &&
                    rankingMap.getRanking(latest.key, ranking) &&
                    ranking.importance < NotificationManager.IMPORTANCE_LOW
                val appLabel = try {
                    pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
                } catch (_: Exception) {
                    pkg.substringAfterLast('.')
                }
                // Count and app name only — never read notification titles or message content.
                StandByNotificationItem(
                    key = latest.key,
                    appLabel = appLabel,
                    count = sbns.size,
                    timestampMillis = latest.postTime,
                    isOngoing = isOngoing,
                    isLowPriority = isLow
                )
            }
        StandByDataHub.updateNotifications(grouped)
    }

    private fun updateActiveMedia(controllers: List<MediaController>) {
        val chosen = controllers.firstOrNull {
            it.playbackState?.state == PlaybackState.STATE_PLAYING
        } ?: controllers.firstOrNull()
        if (chosen == null) {
            StandByDataHub.updateMedia(null, null)
            return
        }
        val metadata = chosen.metadata
        val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
            ?.takeIf { it.isNotBlank() } ?: return StandByDataHub.updateMedia(chosen, null)
        val artist = metadata.getString(MediaMetadata.METADATA_KEY_ARTIST)
            ?: metadata.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
            ?: ""
        val duration = metadata.getLong(MediaMetadata.METADATA_KEY_DURATION).coerceAtLeast(0L)
        val position = chosen.playbackState?.position?.coerceAtLeast(0L) ?: 0L
        val isPlaying = chosen.playbackState?.state == PlaybackState.STATE_PLAYING
        StandByDataHub.updateMedia(
            chosen,
            StandByMediaSnapshot(
                title = title,
                artist = artist,
                isPlaying = isPlaying,
                positionMs = position,
                durationMs = duration
            )
        )
    }
}
