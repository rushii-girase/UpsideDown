package app.upsidedown.rotation.permission

data class PermissionReadiness(
    val canWriteSettings: Boolean,
    val canPostNotifications: Boolean
) {
    val canStart: Boolean
        get() = canWriteSettings && canPostNotifications
}

object PermissionGate {
    fun readiness(
        apiLevel: Int,
        canWriteSettings: Boolean,
        canPostNotifications: Boolean
    ): PermissionReadiness = PermissionReadiness(
        canWriteSettings = canWriteSettings,
        canPostNotifications = apiLevel < 33 || canPostNotifications
    )
}
