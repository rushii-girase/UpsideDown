package app.upsidedown.rotation.network

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class NetworkLogDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SAMPLES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                transport_type INTEGER NOT NULL,
                rx_delta INTEGER NOT NULL,
                tx_delta INTEGER NOT NULL,
                rx_bps INTEGER NOT NULL,
                tx_bps INTEGER NOT NULL,
                mobile_total INTEGER NOT NULL,
                wifi_total INTEGER NOT NULL,
                hotspot_active INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_net_samples_ts ON $TABLE_SAMPLES(timestamp_ms)")

        db.execSQL(
            """
            CREATE TABLE $TABLE_HOTSPOT (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                start_ms INTEGER NOT NULL,
                end_ms INTEGER,
                duration_ms INTEGER NOT NULL,
                bytes_used INTEGER NOT NULL,
                device_tag TEXT NOT NULL DEFAULT ''
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_hotspot_start ON $TABLE_HOTSPOT(start_ms)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 schema
    }

    fun insertSample(sample: NetworkSample) {
        val values = ContentValues().apply {
            put("timestamp_ms", sample.timestampMs)
            put("transport_type", sample.transportType.code)
            put("rx_delta", sample.rxBytesDelta)
            put("tx_delta", sample.txBytesDelta)
            put("rx_bps", sample.rxSpeedBps)
            put("tx_bps", sample.txSpeedBps)
            put("mobile_total", sample.mobileBytesTotal)
            put("wifi_total", sample.wifiBytesTotal)
            put("hotspot_active", if (sample.hotspotActive) 1 else 0)
        }
        writableDatabase.insert(TABLE_SAMPLES, null, values)
    }

    fun querySamplesBetween(startMs: Long, endMs: Long): List<NetworkSample> {
        val out = ArrayList<NetworkSample>()
        readableDatabase.rawQuery(
            """
            SELECT timestamp_ms, transport_type, rx_delta, tx_delta,
                   rx_bps, tx_bps, mobile_total, wifi_total, hotspot_active
            FROM $TABLE_SAMPLES
            WHERE timestamp_ms >= ? AND timestamp_ms <= ?
            ORDER BY timestamp_ms ASC
            """.trimIndent(),
            arrayOf(startMs.toString(), endMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    NetworkSample(
                        timestampMs = c.getLong(0),
                        transportType = TransportType.fromCode(c.getInt(1)),
                        rxBytesDelta = c.getLong(2),
                        txBytesDelta = c.getLong(3),
                        rxSpeedBps = c.getLong(4),
                        txSpeedBps = c.getLong(5),
                        mobileBytesTotal = c.getLong(6),
                        wifiBytesTotal = c.getLong(7),
                        hotspotActive = c.getInt(8) == 1
                    )
                )
            }
        }
        return out
    }

    fun querySamplesSince(cutoffMs: Long): List<NetworkSample> =
        querySamplesBetween(cutoffMs, Long.MAX_VALUE)

    fun startHotspotSession(startMs: Long): Long {
        val values = ContentValues().apply {
            put("start_ms", startMs)
            putNull("end_ms")
            put("duration_ms", 0L)
            put("bytes_used", 0L)
            put("device_tag", "")
        }
        return writableDatabase.insert(TABLE_HOTSPOT, null, values)
    }

    fun updateHotspotSession(id: Long, durationMs: Long, bytesUsed: Long) {
        val values = ContentValues().apply {
            put("duration_ms", durationMs)
            put("bytes_used", bytesUsed)
        }
        writableDatabase.update(TABLE_HOTSPOT, values, "id = ?", arrayOf(id.toString()))
    }

    fun finishHotspotSession(id: Long, endMs: Long, durationMs: Long, bytesUsed: Long) {
        val values = ContentValues().apply {
            put("end_ms", endMs)
            put("duration_ms", durationMs)
            put("bytes_used", bytesUsed)
        }
        writableDatabase.update(TABLE_HOTSPOT, values, "id = ?", arrayOf(id.toString()))
    }

    fun updateSessionTag(id: Long, tag: String) {
        val values = ContentValues().apply {
            put("device_tag", tag.trim().take(40))
        }
        writableDatabase.update(TABLE_HOTSPOT, values, "id = ?", arrayOf(id.toString()))
    }

    fun deleteSession(id: Long) {
        writableDatabase.delete(TABLE_HOTSPOT, "id = ?", arrayOf(id.toString()))
    }

    fun queryHotspotSessionsBetween(startMs: Long, endMs: Long): List<HotspotSession> {
        val out = ArrayList<HotspotSession>()
        readableDatabase.rawQuery(
            """
            SELECT id, start_ms, end_ms, duration_ms, bytes_used, device_tag
            FROM $TABLE_HOTSPOT
            WHERE start_ms >= ? AND start_ms <= ?
            ORDER BY start_ms DESC
            """.trimIndent(),
            arrayOf(startMs.toString(), endMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    HotspotSession(
                        id = c.getLong(0),
                        startMs = c.getLong(1),
                        endMs = if (c.isNull(2)) null else c.getLong(2),
                        durationMs = c.getLong(3),
                        bytesUsed = c.getLong(4),
                        deviceTag = c.getString(5) ?: ""
                    )
                )
            }
        }
        return out
    }

    fun queryHotspotSessions(): List<HotspotSession> =
        queryHotspotSessionsBetween(0L, Long.MAX_VALUE)

    fun pruneOlderThan(cutoffMs: Long) {
        writableDatabase.delete(TABLE_SAMPLES, "timestamp_ms < ?", arrayOf(cutoffMs.toString()))
        writableDatabase.delete(TABLE_HOTSPOT, "start_ms < ?", arrayOf(cutoffMs.toString()))
    }

    fun clearAllSamples() {
        writableDatabase.delete(TABLE_SAMPLES, null, null)
    }

    companion object {
        const val DB_NAME = "network_log.db"
        const val DB_VERSION = 1
        private const val TABLE_SAMPLES = "network_samples"
        private const val TABLE_HOTSPOT = "hotspot_sessions"
        const val RETENTION_MS = 95L * 24L * 60L * 60L * 1000L
    }
}
