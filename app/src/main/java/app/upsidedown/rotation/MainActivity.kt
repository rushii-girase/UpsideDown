package app.upsidedown.rotation

import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.RadioGroup
import android.widget.TextView
import app.upsidedown.rotation.permission.PermissionGate
import app.upsidedown.rotation.permission.PermissionReadiness
import app.upsidedown.rotation.rotation.ActiveRotationSession
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.rotation.SystemRotationSettings
import app.upsidedown.rotation.service.RotationCommand
import app.upsidedown.rotation.service.RotationForegroundService
import app.upsidedown.rotation.service.BootRestorePolicy

class MainActivity : Activity() {
    private lateinit var sessionStore: SharedPreferencesRotationSessionStore
    private lateinit var systemRotationSettings: SystemRotationSettings
    private lateinit var statusText: TextView
    private lateinit var currentModeText: TextView
    private lateinit var currentModeDescription: TextView
    private lateinit var systemSettingsStatus: TextView
    private lateinit var notificationsStatus: TextView
    private lateinit var primaryAction: Button
    private lateinit var notificationPermissionButton: Button
    private lateinit var modeGroup: RadioGroup
    private var session: ActiveRotationSession? = null
    private var readiness = PermissionReadiness(
        canWriteSettings = false,
        canPostNotifications = false
    )
    private var updatingModeSelection = false
    private var sessionReadFailed = false
    private var systemStateReadFailed = false
    private var sessionModeApplied = false
    private var serviceStateReceiverRegistered = false
    private var bootRestorePending = false

    private val serviceStateReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            refreshUi()
            intent?.getStringExtra(RotationForegroundService.EXTRA_ERROR)?.let {
                showFailure(IllegalStateException(it))
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        sessionStore = SharedPreferencesRotationSessionStore(
            getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
        )
        systemRotationSettings = SystemRotationSettings(this)
        statusText = findViewById(R.id.control_status)
        currentModeText = findViewById(R.id.current_mode)
        currentModeDescription = findViewById(R.id.current_mode_description)
        systemSettingsStatus = findViewById(R.id.system_settings_status)
        notificationsStatus = findViewById(R.id.notifications_status)
        primaryAction = findViewById(R.id.primary_action)
        notificationPermissionButton = findViewById(R.id.notification_permission_button)
        modeGroup = findViewById(R.id.mode_group)

        findViewById<Button>(R.id.settings_button).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<Button>(R.id.system_settings_button).setOnClickListener {
            openSystemSettings()
        }
        notificationPermissionButton.setOnClickListener {
            requestNotificationPermission()
        }
        primaryAction.setOnClickListener {
            sendServiceCommand(
                if (session == null || bootRestorePending || !sessionModeApplied) {
                    RotationCommand.ACTION_START
                } else {
                    RotationCommand.ACTION_STOP
                }
            )
        }
        modeGroup.setOnCheckedChangeListener { _, checkedId ->
            if (!updatingModeSelection && checkedId != View.NO_ID) {
                sendServiceCommand(
                    RotationCommand.ACTION_SET_MODE,
                    modeFor(checkedId)
                )
            }
        }
    }

    @SuppressLint("UnspecifiedRegisterReceiverFlag")
    override fun onStart() {
        super.onStart()
        val filter = IntentFilter(RotationForegroundService.ACTION_STATE_CHANGED)
        if (Build.VERSION.SDK_INT >= 33) {
            registerReceiver(serviceStateReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            // Before API 33, the signature permission protects this receiver instead.
            registerReceiver(
                serviceStateReceiver,
                filter,
                RotationForegroundService.INTERNAL_STATE_PERMISSION,
                null
            )
        }
        serviceStateReceiverRegistered = true
    }

    override fun onStop() {
        if (serviceStateReceiverRegistered) {
            unregisterReceiver(serviceStateReceiver)
            serviceStateReceiverRegistered = false
        }
        super.onStop()
    }

    override fun onResume() {
        super.onResume()
        refreshUi()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode != REQUEST_NOTIFICATIONS) return

        if (grantResults.firstOrNull() != PackageManager.PERMISSION_GRANTED) {
            AlertDialog.Builder(this)
                .setTitle(R.string.notification_permission_needed)
                .setMessage(R.string.notification_permission_recovery)
                .setPositiveButton(R.string.open_notification_settings) { _, _ ->
                    openNotificationSettings()
                }
                .setNegativeButton(android.R.string.cancel, null)
                .show()
        }
        refreshUi()
    }

    private fun refreshUi() {
        val apiLevel = android.os.Build.VERSION.SDK_INT
        val canWriteSettings = Settings.System.canWrite(this)
        val canPostNotifications = apiLevel < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        val notificationsEnabled = notificationsEnabled()
        readiness = PermissionGate.readiness(
            apiLevel,
            canWriteSettings,
            canPostNotifications,
            notificationsEnabled
        )
        bootRestorePending = getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
            .getBoolean(BootRestorePolicy.KEY_RESTORE_PENDING, false)

        sessionReadFailed = false
        session = try {
            sessionStore.load()
        } catch (cause: Exception) {
            sessionReadFailed = true
            showFailure(cause)
            null
        }
        systemStateReadFailed = false
        sessionModeApplied = false
        session?.let { activeSession ->
            try {
                sessionModeApplied =
                    activeSession.mode.isAppliedTo(systemRotationSettings.readSnapshot())
            } catch (cause: Exception) {
                systemStateReadFailed = true
                showFailure(cause)
            }
        }

        systemSettingsStatus.setText(
            if (readiness.canWriteSettings) R.string.permission_allowed else R.string.permission_needed
        )
        notificationsStatus.setText(
            when {
                !notificationsEnabled -> R.string.notifications_disabled
                apiLevel < 33 -> R.string.permission_not_required
                readiness.canPostNotifications -> R.string.permission_allowed
                else -> R.string.permission_needed
            }
        )
        notificationPermissionButton.visibility = if (
            !notificationsEnabled || (apiLevel >= 33 && !readiness.canPostNotifications)
        ) View.VISIBLE else View.GONE
        notificationPermissionButton.setText(
            if (apiLevel >= 33 && !readiness.canPostNotifications) {
                R.string.allow_notifications
            } else {
                R.string.open_notification_settings
            }
        )
        notificationPermissionButton.setOnClickListener {
            if (apiLevel >= 33 && !readiness.canPostNotifications) {
                requestNotificationPermission()
            } else {
                openNotificationSettings()
            }
        }

        val activeSession = session
        val canShowActive = activeSession != null &&
            readiness.canStart &&
            notificationsEnabled &&
            sessionModeApplied &&
            !bootRestorePending
        statusText.setText(
            when {
                sessionReadFailed || systemStateReadFailed -> R.string.state_unavailable
                canShowActive -> R.string.state_active
                activeSession != null && !readiness.canStart -> R.string.state_permission_needed
                activeSession != null && bootRestorePending -> R.string.state_needs_attention
                activeSession != null && !notificationsEnabled -> R.string.state_needs_attention
                activeSession != null -> R.string.state_needs_attention
                else -> R.string.state_stopped
            }
        )

        val currentMode = activeSession?.mode ?: RotationMode.AUTO
        currentModeText.setText(modeName(currentMode))
        currentModeDescription.setText(modeDescription(currentMode))

        primaryAction.setText(
            when {
                activeSession == null -> R.string.start_in_auto
                bootRestorePending || !sessionModeApplied -> R.string.resume_control
                else -> R.string.stop_control
            }
        )
        primaryAction.isEnabled = !sessionReadFailed && if (activeSession == null) {
            readiness.canStart && notificationsEnabled && !systemStateReadFailed
        } else if (bootRestorePending || !sessionModeApplied) {
            readiness.canStart && notificationsEnabled && !systemStateReadFailed
        } else {
            readiness.canWriteSettings
        }

        val canChooseMode = canShowActive && !sessionReadFailed && !systemStateReadFailed
        for (index in 0 until modeGroup.childCount) {
            modeGroup.getChildAt(index).isEnabled = canChooseMode
        }
        updatingModeSelection = true
        modeGroup.check(modeButtonId(currentMode))
        updatingModeSelection = false

        findViewById<TextView>(R.id.mode_hint).setText(
            when {
                sessionReadFailed || systemStateReadFailed -> R.string.mode_hint_unavailable
                activeSession == null -> R.string.mode_hint_stopped
                !readiness.canStart -> R.string.mode_hint_permission_needed
                !notificationsEnabled -> R.string.mode_hint_notifications_disabled
                bootRestorePending -> R.string.mode_hint_resume_control
                !sessionModeApplied -> R.string.mode_hint_attention
                else -> R.string.mode_hint_active
            }
        )
    }

    private fun requestNotificationPermission() {
        if (android.os.Build.VERSION.SDK_INT >= 33) {
            requestPermissions(
                arrayOf(android.Manifest.permission.POST_NOTIFICATIONS),
                REQUEST_NOTIFICATIONS
            )
        }
    }

    private fun notificationsEnabled(): Boolean =
        getSystemService(android.app.NotificationManager::class.java).areNotificationsEnabled()

    private fun sendServiceCommand(action: String, mode: RotationMode? = null) {
        val intent = Intent(this, RotationForegroundService::class.java).setAction(action)
        if (mode != null) {
            intent.putExtra(RotationForegroundService.EXTRA_MODE, mode.name)
        }
        try {
            if (session == null || bootRestorePending || !sessionModeApplied) {
                intent.action = RotationCommand.ACTION_START
            }
            startForegroundService(intent)
        } catch (cause: Exception) {
            showFailure(cause)
        }
    }

    private fun openSystemSettings() {
        launchSettings(
            Intent(
                Settings.ACTION_MANAGE_WRITE_SETTINGS,
                Uri.parse("package:$packageName")
            )
        )
    }

    private fun openNotificationSettings() {
        launchSettings(
            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
        )
    }

    private fun launchSettings(intent: Intent) {
        try {
            startActivity(intent)
        } catch (cause: ActivityNotFoundException) {
            showFailure(cause)
        }
    }

    private fun showFailure(cause: Exception) {
        val message = cause.message ?: getString(R.string.unknown_error)
        AlertDialog.Builder(this)
            .setTitle(R.string.operation_failed)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    private fun modeFor(buttonId: Int): RotationMode = when (buttonId) {
        R.id.mode_auto -> RotationMode.AUTO
        R.id.mode_portrait -> RotationMode.PORTRAIT
        R.id.mode_landscape -> RotationMode.LANDSCAPE
        R.id.mode_reverse_portrait -> RotationMode.REVERSE_PORTRAIT
        R.id.mode_reverse_landscape -> RotationMode.REVERSE_LANDSCAPE
        else -> throw IllegalArgumentException("Unknown rotation mode control.")
    }

    private fun modeButtonId(mode: RotationMode): Int = when (mode) {
        RotationMode.AUTO -> R.id.mode_auto
        RotationMode.PORTRAIT -> R.id.mode_portrait
        RotationMode.LANDSCAPE -> R.id.mode_landscape
        RotationMode.REVERSE_PORTRAIT -> R.id.mode_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE -> R.id.mode_reverse_landscape
    }

    private fun modeName(mode: RotationMode): Int = when (mode) {
        RotationMode.AUTO -> R.string.mode_auto
        RotationMode.PORTRAIT -> R.string.mode_portrait
        RotationMode.LANDSCAPE -> R.string.mode_landscape
        RotationMode.REVERSE_PORTRAIT -> R.string.mode_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE -> R.string.mode_reverse_landscape
    }

    private fun modeDescription(mode: RotationMode): Int = when (mode) {
        RotationMode.AUTO -> R.string.mode_description_auto
        RotationMode.PORTRAIT -> R.string.mode_description_portrait
        RotationMode.LANDSCAPE -> R.string.mode_description_landscape
        RotationMode.REVERSE_PORTRAIT -> R.string.mode_description_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE -> R.string.mode_description_reverse_landscape
    }

    private companion object {
        const val REQUEST_NOTIFICATIONS = 100
        const val SESSION_PREFERENCES = "rotation_session"
    }
}
