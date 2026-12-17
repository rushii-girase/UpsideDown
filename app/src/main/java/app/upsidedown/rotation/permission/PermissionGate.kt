package app.upsidedown.rotation.permission

data class PermissionReadiness(
    val canWriteSettings: Boolean,
    val canPostNotifications: Boolean,
    val notificationsEnabled: Boolean = true
) {
    val canStart: Boolean
        get() = canWriteSettings && canPostNotifications && notificationsEnabled
}

object PermissionGate {
    fun readiness(
        apiLevel: Int,
        canWriteSettings: Boolean,
        canPostNotifications: Boolean,
        notificationsEnabled: Boolean = true
    ): PermissionReadiness = PermissionReadiness(
        canWriteSettings = canWriteSettings,
        canPostNotifications = apiLevel < 33 || canPostNotifications,
        notificationsEnabled = notificationsEnabled
    )
}
