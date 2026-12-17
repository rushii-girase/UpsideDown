package app.upsidedown.rotation.rotation

import android.content.SharedPreferences

class SharedPreferencesRotationSessionStore(
    private val preferences: SharedPreferences
) : RotationSessionStore {
    override fun load(): ActiveRotationSession? {
        if (!preferences.getBoolean(KEY_ACTIVE, false)) {
            return null
        }
        checkRequiredKeys()

        val modeName = checkNotNull(preferences.getString(KEY_MODE, null)) {
            "Stored rotation mode is missing."
        }
        val mode = try {
            RotationMode.valueOf(modeName)
        } catch (cause: IllegalArgumentException) {
            throw IllegalStateException("Stored rotation mode is invalid.", cause)
        }

        return ActiveRotationSession(
            original = RotationSnapshot(
                autoRotateEnabled = preferences.getBoolean(KEY_AUTO_ROTATE, false),
                userRotation = preferences.getInt(KEY_USER_ROTATION, -1)
            ),
            mode = mode
        )
    }

    override fun save(session: ActiveRotationSession) {
        val saved = preferences.edit()
            .putBoolean(KEY_ACTIVE, true)
            .putBoolean(KEY_AUTO_ROTATE, session.original.autoRotateEnabled)
            .putInt(KEY_USER_ROTATION, session.original.userRotation)
            .putString(KEY_MODE, session.mode.name)
            .commit()
        check(saved) { "Unable to persist the rotation session." }
    }

    override fun clear() {
        val cleared = preferences.edit()
            .remove(KEY_ACTIVE)
            .remove(KEY_AUTO_ROTATE)
            .remove(KEY_USER_ROTATION)
            .remove(KEY_MODE)
            .commit()
        check(cleared) { "Unable to clear the rotation session." }
    }

    private fun checkRequiredKeys() {
        check(
            preferences.contains(KEY_AUTO_ROTATE) &&
                preferences.contains(KEY_USER_ROTATION) &&
                preferences.contains(KEY_MODE)
        ) { "Stored rotation session is incomplete." }
    }

    private companion object {
        const val KEY_ACTIVE = "rotation_session_active"
        const val KEY_AUTO_ROTATE = "rotation_original_auto_rotate"
        const val KEY_USER_ROTATION = "rotation_original_user_rotation"
        const val KEY_MODE = "rotation_session_mode"
    }
}
