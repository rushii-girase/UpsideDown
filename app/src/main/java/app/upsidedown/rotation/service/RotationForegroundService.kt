package app.upsidedown.rotation.service

import android.app.Service
import android.content.Intent
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.view.Display
import android.provider.Settings
import android.app.NotificationManager
import android.content.pm.PackageManager
import app.upsidedown.rotation.permission.PermissionGate
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.RotationOperationResult
import app.upsidedown.rotation.rotation.RotationSessionCoordinator
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.rotation.SystemRotationSettings

class RotationForegroundService : Service() {
    private lateinit var sessionStore: SharedPreferencesRotationSessionStore
    private lateinit var coordinator: RotationSessionCoordinator
    private lateinit var rotationNotification: RotationNotification

    override fun onCreate() {
        super.onCreate()
        sessionStore = SharedPreferencesRotationSessionStore(
            getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
        )
        coordinator = RotationSessionCoordinator(SystemRotationSettings(this), sessionStore)
        rotationNotification = RotationNotification(this)
        rotationNotification.createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        startForeground(
            RotationNotification.NOTIFICATION_ID,
            rotationNotification.build(null)
        )

        if (intent == null && sessionStore.load() == null) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_STICKY
        }
        val command = if (intent == null) RotationCommand.START else RotationCommand.fromAction(intent.action)
        if (command == null) {
            showFailure(IllegalArgumentException(getString(app.upsidedown.rotation.R.string.unknown_command)))
            return START_STICKY
        }
        if (command.requiresActiveSession && sessionStore.load() == null) {
            clearBootRestorePending()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            notifyStateChanged(null)
            return START_STICKY
        }

        when (command) {
            RotationCommand.START -> handleStart()
            RotationCommand.SET_MODE -> intent?.let(::handleSetMode)
            RotationCommand.LOCK_CURRENT -> handleResult(
                coordinator.lockCurrent(currentDisplayRotation())
            )
            RotationCommand.STOP -> handleStop()
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun handleSetMode(intent: Intent) {
        val modeName = intent.getStringExtra(EXTRA_MODE)
        val mode = try {
            modeName?.let(RotationMode::valueOf)
        } catch (_: IllegalArgumentException) {
            null
        }
        if (mode == null) {
            showFailure(IllegalArgumentException(getString(app.upsidedown.rotation.R.string.invalid_mode)))
            return
        }
        handleResult(coordinator.setMode(mode))
    }

    private fun handleStart() {
        val apiLevel = Build.VERSION.SDK_INT
        val notificationsEnabled =
            getSystemService(NotificationManager::class.java).areNotificationsEnabled()
        val hasNotificationPermission = apiLevel < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val permissionsReady = PermissionGate.readiness(
            apiLevel = apiLevel,
            canWriteSettings = Settings.System.canWrite(this),
            canPostNotifications = hasNotificationPermission,
            notificationsEnabled = notificationsEnabled
        ).canStart
        if (!permissionsReady) {
            handleResult(RotationOperationResult.PermissionRequired)
        } else {
            handleResult(coordinator.start())
        }
    }

    private fun handleStop() {
        when (val result = coordinator.stop()) {
            RotationOperationResult.Success -> {
                clearBootRestorePending()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                notifyStateChanged(null)
            }
            RotationOperationResult.PermissionRequired -> showPermissionFailure()
            is RotationOperationResult.Failure -> showFailure(result.cause)
        }
    }

    private fun handleResult(result: RotationOperationResult) {
        when (result) {
            RotationOperationResult.Success -> try {
                updateNotification()
            } catch (cause: Exception) {
                showFailure(cause)
            }
            RotationOperationResult.PermissionRequired -> {
                if (sessionStore.load() == null) {
                    stopForeground(STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    notifyStateChanged(getString(app.upsidedown.rotation.R.string.permission_required_message))
                } else {
                    showPermissionFailure()
                }
            }
            is RotationOperationResult.Failure -> showFailure(result.cause)
        }
    }

    private fun showPermissionFailure() {
        showFailure(IllegalStateException(getString(app.upsidedown.rotation.R.string.permission_required_message)))
    }

    private fun showFailure(cause: Exception) {
        val message = cause.message ?: getString(app.upsidedown.rotation.R.string.unknown_error)
        getSystemService(android.app.NotificationManager::class.java)
            .notify(
                RotationNotification.NOTIFICATION_ID,
                rotationNotification.build(null, message)
            )
        notifyStateChanged(message)
    }

    private fun updateNotification() {
        val session = sessionStore.load()
        if (session == null) {
            clearBootRestorePending()
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
        } else {
            getSystemService(android.app.NotificationManager::class.java)
                .notify(RotationNotification.NOTIFICATION_ID, rotationNotification.build(session))
            clearBootRestorePending()
        }
        notifyStateChanged(null)
    }

    private fun clearBootRestorePending() {
        val saved = getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
            .edit()
            .putBoolean(BootRestorePolicy.KEY_RESTORE_PENDING, false)
            .commit()
        check(saved) { "Unable to update the boot restoration state." }
    }

    private fun currentDisplayRotation(): Int =
        getSystemService(DisplayManager::class.java)
            .getDisplay(Display.DEFAULT_DISPLAY)
            ?.rotation
            ?: 0

    private fun notifyStateChanged(error: String?) {
        sendBroadcast(
            Intent(ACTION_STATE_CHANGED)
                .setPackage(packageName)
                .putExtra(EXTRA_ERROR, error),
            INTERNAL_STATE_PERMISSION
        )
    }

    companion object {
        const val ACTION_STATE_CHANGED = "app.upsidedown.rotation.STATE_CHANGED"
        const val INTERNAL_STATE_PERMISSION = "app.upsidedown.rotation.permission.INTERNAL_STATE"
        const val EXTRA_MODE = "rotation_mode"
        const val EXTRA_ERROR = "rotation_error"
        private const val SESSION_PREFERENCES = "rotation_session"
    }
}
