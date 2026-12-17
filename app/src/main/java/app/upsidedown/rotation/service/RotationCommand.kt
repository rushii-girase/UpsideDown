package app.upsidedown.rotation.service

enum class RotationCommand {
    START,
    SET_MODE,
    LOCK_CURRENT,
    STOP;

    val requiresActiveSession: Boolean
        get() = this == SET_MODE || this == LOCK_CURRENT

    companion object {
        const val ACTION_START = "app.upsidedown.rotation.action.START"
        const val ACTION_SET_MODE = "app.upsidedown.rotation.action.SET_MODE"
        const val ACTION_LOCK_CURRENT = "app.upsidedown.rotation.action.LOCK_CURRENT"
        const val ACTION_STOP = "app.upsidedown.rotation.action.STOP"

        fun fromAction(action: String?): RotationCommand? = when (action) {
            ACTION_START -> START
            ACTION_SET_MODE -> SET_MODE
            ACTION_LOCK_CURRENT -> LOCK_CURRENT
            ACTION_STOP -> STOP
            else -> null
        }
    }
}
