package app.upsidedown.rotation.rotation

import android.content.Context
import android.provider.Settings

class SystemRotationSettings(context: Context) : RotationSettings {
    private val appContext = context.applicationContext

    override fun canWrite(): Boolean = Settings.System.canWrite(appContext)

    override fun readSnapshot(): RotationSnapshot {
        val resolver = appContext.contentResolver
        return RotationSnapshot(
            autoRotateEnabled = Settings.System.getInt(
                resolver,
                Settings.System.ACCELEROMETER_ROTATION
            ) == 1,
            userRotation = Settings.System.getInt(
                resolver,
                Settings.System.USER_ROTATION
            )
        )
    }

    override fun applyMode(mode: RotationMode) {
        requireWriteAccess()
        when (mode) {
            RotationMode.AUTO -> writeSetting(Settings.System.ACCELEROMETER_ROTATION, 1)
            RotationMode.PORTRAIT -> applyFixedRotation(0)
            RotationMode.LANDSCAPE -> applyFixedRotation(1)
            RotationMode.REVERSE_PORTRAIT -> applyFixedRotation(2)
            RotationMode.REVERSE_LANDSCAPE -> applyFixedRotation(3)
        }
    }

    override fun restore(snapshot: RotationSnapshot) {
        requireWriteAccess()
        if (snapshot.autoRotateEnabled) {
            writeSetting(Settings.System.USER_ROTATION, snapshot.userRotation)
            writeSetting(Settings.System.ACCELEROMETER_ROTATION, 1)
        } else {
            writeSetting(Settings.System.ACCELEROMETER_ROTATION, 0)
            writeSetting(Settings.System.USER_ROTATION, snapshot.userRotation)
        }
    }

    private fun applyFixedRotation(rotation: Int) {
        writeSetting(Settings.System.ACCELEROMETER_ROTATION, 0)
        writeSetting(Settings.System.USER_ROTATION, rotation)
    }

    private fun requireWriteAccess() {
        check(canWrite()) { "Write system settings permission is required." }
    }

    private fun writeSetting(name: String, value: Int) {
        check(Settings.System.putInt(appContext.contentResolver, name, value)) {
            "Unable to write system setting $name."
        }
    }
}
