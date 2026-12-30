package app.upsidedown.rotation.service

internal enum class RotationTileClickAction {
    START_SERVICE,
    STOP_SERVICE,
    OPEN_PERMISSIONS
}

internal object RotationTilePolicy {
    fun resolveClickAction(isActive: Boolean, permissionsReady: Boolean): RotationTileClickAction =
        when {
            isActive -> RotationTileClickAction.STOP_SERVICE
            permissionsReady -> RotationTileClickAction.START_SERVICE
            else -> RotationTileClickAction.OPEN_PERMISSIONS
        }
}
