package app.upsidedown.rotation.service

import app.upsidedown.rotation.rotation.ActiveRotationSession

object BootRestorePolicy {
    const val PREFERENCES_NAME = "rotation_session"
    const val KEY_RESTORE_PENDING = "boot_restore_pending"

    fun shouldRestore(
        session: ActiveRotationSession?,
        permissionsReady: Boolean
    ): Boolean = session != null && permissionsReady
}
