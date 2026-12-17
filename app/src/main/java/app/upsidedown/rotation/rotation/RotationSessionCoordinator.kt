package app.upsidedown.rotation.rotation

sealed interface RotationOperationResult {
    object Success : RotationOperationResult
    object PermissionRequired : RotationOperationResult
    data class Failure(val cause: Exception) : RotationOperationResult
}

class RotationSessionCoordinator(
    private val settings: RotationSettings,
    private val store: RotationSessionStore
) {
    fun start(): RotationOperationResult = safely {
        if (!settings.canWrite()) {
            RotationOperationResult.PermissionRequired
        } else {
            val existing = store.load()
            if (existing != null) {
                settings.applyMode(existing.mode)
            } else {
                val session = ActiveRotationSession(
                    original = settings.readSnapshot(),
                    mode = RotationMode.AUTO
                )
                store.save(session)
                settings.applyMode(RotationMode.AUTO)
            }
            RotationOperationResult.Success
        }
    }

    fun setMode(mode: RotationMode): RotationOperationResult = safely {
        if (!settings.canWrite()) {
            RotationOperationResult.PermissionRequired
        } else {
            val session = store.load()
                ?: return@safely RotationOperationResult.Failure(
                    IllegalStateException("Rotation control is not active.")
                )
            settings.applyMode(mode)
            store.save(session.copy(mode = mode))
            RotationOperationResult.Success
        }
    }

    fun lockCurrent(displayRotation: Int): RotationOperationResult = safely {
        setMode(RotationMode.fromDisplayRotation(displayRotation))
    }

    fun stop(): RotationOperationResult = safely {
        val session = store.load()
            ?: return@safely RotationOperationResult.Success
        if (!settings.canWrite()) {
            RotationOperationResult.PermissionRequired
        } else {
            settings.restore(session.original)
            store.clear()
            RotationOperationResult.Success
        }
    }

    private inline fun safely(operation: () -> RotationOperationResult): RotationOperationResult =
        try {
            operation()
        } catch (cause: Exception) {
            RotationOperationResult.Failure(cause)
        }
}
