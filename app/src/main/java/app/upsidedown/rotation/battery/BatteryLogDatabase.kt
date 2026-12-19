package app.upsidedown.rotation.battery

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class BatteryLogDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_SAMPLES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                timestamp_ms INTEGER NOT NULL,
                level_percent INTEGER NOT NULL,
                current_ma INTEGER,
                voltage_mv INTEGER NOT NULL,
                temp_tenths_c INTEGER NOT NULL,
                wattage_watts REAL,
                is_charging INTEGER NOT NULL,
                plugged_type INTEGER NOT NULL
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_samples_ts ON $TABLE_SAMPLES(timestamp_ms)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // v1 schema
    }

    fun insert(sample: BatterySample) {
        val values = ContentValues().apply {
            put("timestamp_ms", sample.timestampMs)
            put("level_percent", sample.levelPercent)
            if (sample.currentMa != null) put("current_ma", sample.currentMa) else putNull("current_ma")
            put("voltage_mv", sample.voltageMv)
            put("temp_tenths_c", sample.tempTenthsC)
            if (sample.wattageWatts != null) put("wattage_watts", sample.wattageWatts) else putNull("wattage_watts")
            put("is_charging", if (sample.isCharging) 1 else 0)
            put("plugged_type", sample.pluggedType)
        }
        writableDatabase.insert(TABLE_SAMPLES, null, values)
    }

    fun querySince(cutoffMs: Long): List<BatterySample> {
        val out = ArrayList<BatterySample>()
        readableDatabase.rawQuery(
            """
            SELECT timestamp_ms, level_percent, current_ma, voltage_mv,
                   temp_tenths_c, wattage_watts, is_charging, plugged_type
            FROM $TABLE_SAMPLES
            WHERE timestamp_ms >= ?
            ORDER BY timestamp_ms ASC
            """.trimIndent(),
            arrayOf(cutoffMs.toString())
        ).use { c ->
            while (c.moveToNext()) {
                out.add(
                    BatterySample(
                        timestampMs = c.getLong(0),
                        levelPercent = c.getInt(1),
                        currentMa = if (c.isNull(2)) null else c.getInt(2),
                        voltageMv = c.getInt(3),
                        tempTenthsC = c.getInt(4),
                        wattageWatts = if (c.isNull(5)) null else c.getDouble(5),
                        isCharging = c.getInt(6) == 1,
                        pluggedType = c.getInt(7)
                    )
                )
            }
        }
        return out
    }

    fun pruneOlderThan(cutoffMs: Long) {
        writableDatabase.delete(TABLE_SAMPLES, "timestamp_ms < ?", arrayOf(cutoffMs.toString()))
    }

    fun clearAll() {
        writableDatabase.delete(TABLE_SAMPLES, null, null)
    }

    companion object {
        const val DB_NAME = "battery_log.db"
        const val DB_VERSION = 1
        private const val TABLE_SAMPLES = "battery_samples"
        const val RETENTION_MS = 95L * 24L * 60L * 60L * 1000L
    }
}
