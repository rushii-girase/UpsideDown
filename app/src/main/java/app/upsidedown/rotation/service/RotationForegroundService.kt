package app.upsidedown.rotation.service

import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Display
import app.upsidedown.rotation.R
import app.upsidedown.rotation.permission.PermissionGate
import app.upsidedown.rotation.rotation.ActiveRotationSession
import app.upsidedown.rotation.rotation.AutoRotationMonitor
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.RotationOperationResult
import app.upsidedown.rotation.rotation.RotationSessionCoordinator
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.rotation.SystemRotationSettings

class RotationForegroundService : Service() {
    private lateinit var sessionStore: SharedPreferencesRotationSessionStore
    private lateinit var systemRotationSettings: SystemRotationSettings
    private lateinit var coordinator: RotationSessionCoordinator
    private lateinit var rotationNotification: RotationNotification
    private lateinit var overlayController: RotationOverlayController
    private var autoRotationMonitor: AutoRotationMonitor? = null
    private var foregroundStarted = false

    override fun onCreate() {
        super.onCreate()
        sessionStore = SharedPreferencesRotationSessionStore(
            getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
        )
        systemRotationSettings = SystemRotationSettings(this)
        coordinator = RotationSessionCoordinator(systemRotationSettings, sessionStore)
        rotationNotification = RotationNotification(this)
        rotationNotification.createChannel()
        overlayController = RotationOverlayController(this)
    }

    override fun onDestroy() {
        stopAutoRotationMonitor()
        overlayController.remove()
        super.onDestroy()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val currentSession = sessionStore.load()
        ensureForeground(currentSession)

        if (intent == null && currentSession == null) {
            stopServiceCleanly()
            return START_STICKY
        }
        val command =
            if (intent == null) RotationCommand.START else RotationCommand.fromAction(intent.action)
        if (command == null) {
            showFailure(IllegalArgumentException(getString(R.string.unknown_command)))
            return START_STICKY
        }
        if (command.requiresActiveSession && currentSession == null) {
            clearBootRestorePending()
            stopServiceCleanly()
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

    private fun ensureForeground(session: ActiveRotationSession?) {
        if (foregroundStarted) return
        startForeground(
            RotationNotification.NOTIFICATION_ID,
            rotationNotification.build(session)
        )
        foregroundStarted = true
    }

    private fun stopServiceCleanly() {
        stopAutoRotationMonitor()
        overlayController.remove()
        foregroundStarted = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun handleSetMode(intent: Intent) {
        val modeName = intent.getStringExtra(EXTRA_MODE)
        val mode = try {
            modeName?.let(RotationMode::valueOf)
        } catch (_: IllegalArgumentException) {
            null
        }
        if (mode == null) {
            showFailure(IllegalArgumentException(getString(R.string.invalid_mode)))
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
                stopServiceCleanly()
                notifyStateChanged(null)
            }
            RotationOperationResult.PermissionRequired -> showPermissionFailure()
            is RotationOperationResult.Failure -> showFailure(result.cause)
        }
    }

    private fun handleResult(result: RotationOperationResult) {
        when (result) {
            RotationOperationResult.Success -> try {
                updateActiveState()
            } catch (cause: Exception) {
                showFailure(cause)
            }
            RotationOperationResult.PermissionRequired -> {
                if (sessionStore.load() == null) {
                    stopServiceCleanly()
                    notifyStateChanged(getString(R.string.permission_required_message))
                } else {
                    showPermissionFailure()
                }
            }
            is RotationOperationResult.Failure -> showFailure(result.cause)
        }
    }

    private fun showPermissionFailure() {
        showFailure(IllegalStateException(getString(R.string.permission_required_message)))
    }

    private fun showFailure(cause: Exception) {
        val message = cause.message ?: getString(R.string.unknown_error)
        getSystemService(NotificationManager::class.java)
            .notify(
                RotationNotification.NOTIFICATION_ID,
                rotationNotification.build(null, message)
            )
        notifyStateChanged(message)
    }

    private fun updateActiveState() {
        val session = sessionStore.load()
        if (session == null) {
            clearBootRestorePending()
            stopServiceCleanly()
        } else {
            val overlayApplied = try {
                overlayController.apply(session.mode)
            } catch (cause: RuntimeException) {
                false
            }
            // Only use the sensor fallback when overlay permission is unavailable.
            syncAutoRotationMonitor(session.mode, overlayApplied)
            getSystemService(NotificationManager::class.java)
                .notify(RotationNotification.NOTIFICATION_ID, rotationNotification.build(session))
            clearBootRestorePending()
        }
        notifyStateChanged(null)
    }

    private fun syncAutoRotationMonitor(mode: RotationMode, overlayApplied: Boolean) {
        if (overlayApplied || mode != RotationMode.AUTO) {
            stopAutoRotationMonitor()
            return
        }
        autoRotationMonitor?.let {
            it.reset()
            return
        }

        val monitor = AutoRotationMonitor(this, ::applyAutomaticRotationFallback)
        if (monitor.start()) {
            autoRotationMonitor = monitor
        }
    }

    private fun stopAutoRotationMonitor() {
        autoRotationMonitor?.stop()
        autoRotationMonitor = null
    }

    private fun applyAutomaticRotationFallback(mode: RotationMode): Boolean =
        try {
            systemRotationSettings.applyMode(mode)
            notifyStateChanged(null)
            true
        } catch (cause: Exception) {
            showFailure(cause)
            false
        }

    private fun clearBootRestorePending() {
        getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
            .edit()
            .putBoolean(BootRestorePolicy.KEY_RESTORE_PENDING, false)
            .apply()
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
        try {
            app.upsidedown.rotation.widgets.WidgetUpdater.refreshAll(this)
        } catch (_: Exception) {
        }
        try {
            android.service.quicksettings.TileService.requestListeningState(
                this,
                android.content.ComponentName(this, RotationTileService::class.java)
            )
        } catch (_: Exception) {
        }
    }

    companion object {
        const val ACTION_STATE_CHANGED = "app.upsidedown.rotation.STATE_CHANGED"
        const val INTERNAL_STATE_PERMISSION = "app.upsidedown.rotation.permission.INTERNAL_STATE"
        const val EXTRA_MODE = "rotation_mode"
        const val EXTRA_ERROR = "rotation_error"
        private const val SESSION_PREFERENCES = "rotation_session"
    }
}
