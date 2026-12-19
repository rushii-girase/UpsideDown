package app.upsidedown.rotation.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.net.TrafficStats
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import app.upsidedown.rotation.R
import java.util.concurrent.Executors

class NetworkMonitorService : Service() {

    private lateinit var db: NetworkLogDatabase
    private lateinit var repo: NetworkStatsRepository
    private val executor = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())

    private var lastSampleTs = 0L
    private var lastWidgetRefreshMs = 0L
    private var lastRxTotal = -1L
    private var lastTxTotal = -1L
    private var lastMobileTotal = -1L
    private var activeHotspotSessionId: Long = -1L
    private var activeHotspotStartMs: Long = 0L
    private var activeHotspotBytes: Long = 0L

    private val tickRunnable = object : Runnable {
        override fun run() {
            executor.execute { sampleAndRecord() }
            handler.postDelayed(this, SAMPLE_INTERVAL_MS)
        }
    }

    override fun onCreate() {
        super.onCreate()
        db = NetworkLogDatabase(this)
        repo = NetworkStatsRepository(this)
        ensureChannel()
        val now = System.currentTimeMillis()
        lastSampleTs = now
        lastRxTotal = TrafficStats.getTotalRxBytes()
        lastTxTotal = TrafficStats.getTotalTxBytes()
        lastMobileTotal = safeMobileTotal()
        executor.execute {
            db.pruneOlderThan(now - NetworkLogDatabase.RETENTION_MS)
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(NOTIFICATION_ID, buildNotification())
        handler.removeCallbacks(tickRunnable)
        handler.postDelayed(tickRunnable, SAMPLE_INTERVAL_MS)
        return START_STICKY
    }

    override fun onDestroy() {
        handler.removeCallbacks(tickRunnable)
        if (activeHotspotSessionId > 0L) {
            val now = System.currentTimeMillis()
            val id = activeHotspotSessionId
            val duration = (now - activeHotspotStartMs).coerceAtLeast(0L)
            val bytes = activeHotspotBytes
            activeHotspotSessionId = -1L
            executor.execute {
                db.finishHotspotSession(id, now, duration, bytes)
            }
        }
        executor.shutdown()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun sampleAndRecord() {
        val now = System.currentTimeMillis()
        val elapsed = (now - lastSampleTs).coerceAtLeast(1000L)
        val curRx = TrafficStats.getTotalRxBytes()
        val curTx = TrafficStats.getTotalTxBytes()
        val curMobile = safeMobileTotal()

        val rxDelta = NetworkFormatPolicy.safeDelta(lastRxTotal, curRx)
        val txDelta = NetworkFormatPolicy.safeDelta(lastTxTotal, curTx)
        val mobileDelta = NetworkFormatPolicy.safeDelta(lastMobileTotal, curMobile)
        val wifiDelta = ((rxDelta + txDelta) - mobileDelta).coerceAtLeast(0L)

        val transport = repo.activeTransport()
        val hotspotActive = repo.isHotspotActive()

        val sample = NetworkSample(
            timestampMs = now,
            transportType = transport,
            rxBytesDelta = rxDelta,
            txBytesDelta = txDelta,
            rxSpeedBps = NetworkFormatPolicy.speedBytesPerSec(rxDelta, elapsed),
            txSpeedBps = NetworkFormatPolicy.speedBytesPerSec(txDelta, elapsed),
            mobileBytesTotal = mobileDelta,
            wifiBytesTotal = wifiDelta,
            hotspotActive = hotspotActive
        )
        db.insertSample(sample)

        var hotspotChanged = false
        if (hotspotActive) {
            if (activeHotspotSessionId <= 0L) {
                activeHotspotStartMs = now
                activeHotspotBytes = 0L
                activeHotspotSessionId = db.startHotspotSession(now)
                hotspotChanged = true
            } else {
                activeHotspotBytes += (rxDelta + txDelta)
                db.updateHotspotSession(
                    activeHotspotSessionId,
                    (now - activeHotspotStartMs).coerceAtLeast(0L),
                    activeHotspotBytes
                )
            }
        } else if (activeHotspotSessionId > 0L) {
            activeHotspotBytes += (rxDelta + txDelta)
            db.finishHotspotSession(
                activeHotspotSessionId,
                now,
                (now - activeHotspotStartMs).coerceAtLeast(0L),
                activeHotspotBytes
            )
            activeHotspotSessionId = -1L
            activeHotspotBytes = 0L
            hotspotChanged = true
        }

        if (hotspotChanged || now - lastWidgetRefreshMs >= 30_000L) {
            lastWidgetRefreshMs = now
            app.upsidedown.rotation.widgets.WidgetUpdater.refreshAll(this)
        }

        lastSampleTs = now
        lastRxTotal = curRx
        lastTxTotal = curTx
        lastMobileTotal = curMobile
    }

    private fun safeMobileTotal(): Long {
        val rx = TrafficStats.getMobileRxBytes()
        val tx = TrafficStats.getMobileTxBytes()
        return (if (rx >= 0L) rx else 0L) + (if (tx >= 0L) tx else 0L)
    }

    private fun ensureChannel() {
        val nm = getSystemService(NotificationManager::class.java) ?: return
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.network_log_channel_name),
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
            .setContentTitle(getString(R.string.network_log_notif_title))
            .setContentText(getString(R.string.network_log_notif_text))
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(openIntent)
            .build()
    }

    companion object {
        private const val CHANNEL_ID = "network_logging"
        private const val NOTIFICATION_ID = 4201
        private const val SAMPLE_INTERVAL_MS = 60_000L
    }
}
