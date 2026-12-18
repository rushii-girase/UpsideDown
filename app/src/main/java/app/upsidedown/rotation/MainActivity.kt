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
import android.content.res.ColorStateList
import android.os.Bundle
import android.os.Build
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.card.MaterialCardView
import app.upsidedown.rotation.permission.PermissionGate
import app.upsidedown.rotation.permission.PermissionReadiness
import app.upsidedown.rotation.rotation.ActiveRotationSession
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore
import app.upsidedown.rotation.rotation.SystemRotationSettings
import app.upsidedown.rotation.service.RotationCommand
import app.upsidedown.rotation.service.RotationForegroundService
import app.upsidedown.rotation.service.BootRestorePolicy
import app.upsidedown.rotation.standby.SharedPreferencesStandByPreferencesStore
import app.upsidedown.rotation.standby.StandBySettingsActivity

class MainActivity : AppCompatActivity() {
    private data class ModeCardViews(
        val card: MaterialCardView,
        val icon: ImageView,
        val title: TextView,
        val subtitle: TextView,
        val defaultSubtitleRes: Int
    )

    private lateinit var sessionStore: SharedPreferencesRotationSessionStore
    private lateinit var systemRotationSettings: SystemRotationSettings
    private lateinit var statusPill: View
    private lateinit var statusDot: View
    private lateinit var statusText: TextView
    private lateinit var currentModeIcon: ImageView
    private lateinit var currentModeIconContainer: View
    private lateinit var currentModeText: TextView
    private lateinit var currentModeDescription: TextView
    private lateinit var systemSettingsStatus: TextView
    private lateinit var notificationsStatus: TextView
    private lateinit var overlayStatus: TextView
    private lateinit var primaryAction: Button
    private lateinit var notificationPermissionButton: Button
    private lateinit var overlayPermissionButton: Button
    private lateinit var modeCards: Map<RotationMode, ModeCardViews>
    private var lastDisplayedMode: RotationMode? = null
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
        statusPill = findViewById(R.id.control_status_pill)
        statusDot = findViewById(R.id.control_status_dot)
        statusText = findViewById(R.id.control_status)
        currentModeIcon = findViewById(R.id.current_mode_icon)
        currentModeIconContainer = findViewById(R.id.current_mode_icon_container)
        currentModeText = findViewById(R.id.current_mode)
        currentModeDescription = findViewById(R.id.current_mode_description)
        systemSettingsStatus = findViewById(R.id.system_settings_status)
        notificationsStatus = findViewById(R.id.notifications_status)
        overlayStatus = findViewById(R.id.overlay_status)
        primaryAction = findViewById(R.id.primary_action)
        notificationPermissionButton = findViewById(R.id.notification_permission_button)
        overlayPermissionButton = findViewById(R.id.overlay_permission_button)
        modeCards = mapOf(
            RotationMode.AUTO to ModeCardViews(
                card = findViewById(R.id.mode_auto),
                icon = findViewById(R.id.mode_auto_icon),
                title = findViewById(R.id.mode_auto_title),
                subtitle = findViewById(R.id.mode_auto_subtitle),
                defaultSubtitleRes = R.string.mode_subtitle_sensor
            ),
            RotationMode.PORTRAIT to ModeCardViews(
                card = findViewById(R.id.mode_portrait),
                icon = findViewById(R.id.mode_portrait_icon),
                title = findViewById(R.id.mode_portrait_title),
                subtitle = findViewById(R.id.mode_portrait_subtitle),
                defaultSubtitleRes = R.string.mode_subtitle_upright
            ),
            RotationMode.LANDSCAPE to ModeCardViews(
                card = findViewById(R.id.mode_landscape),
                icon = findViewById(R.id.mode_landscape_icon),
                title = findViewById(R.id.mode_landscape_title),
                subtitle = findViewById(R.id.mode_landscape_subtitle),
                defaultSubtitleRes = R.string.mode_subtitle_horizontal
            ),
            RotationMode.REVERSE_PORTRAIT to ModeCardViews(
                card = findViewById(R.id.mode_reverse_portrait),
                icon = findViewById(R.id.mode_reverse_portrait_icon),
                title = findViewById(R.id.mode_reverse_portrait_title),
                subtitle = findViewById(R.id.mode_reverse_portrait_subtitle),
                defaultSubtitleRes = R.string.mode_subtitle_reverse_portrait
            ),
            RotationMode.REVERSE_LANDSCAPE to ModeCardViews(
                card = findViewById(R.id.mode_reverse_landscape),
                icon = findViewById(R.id.mode_reverse_landscape_icon),
                title = findViewById(R.id.mode_reverse_landscape_title),
                subtitle = findViewById(R.id.mode_reverse_landscape_subtitle),
                defaultSubtitleRes = R.string.mode_subtitle_reverse_landscape
            )
        )
        findViewById<TextView>(R.id.app_version).text =
            getString(R.string.app_version_format, packageManager.getPackageInfo(packageName, 0).versionName)

        findViewById<Button>(R.id.system_settings_button).setOnClickListener {
            openSystemSettings()
        }
        notificationPermissionButton.setOnClickListener {
            requestNotificationPermission()
        }
        overlayPermissionButton.setOnClickListener {
            openOverlaySettings()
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
        modeCards.forEach { (mode, views) ->
            views.card.setOnClickListener {
                if (!updatingModeSelection && views.card.isEnabled) {
                    sendServiceCommand(RotationCommand.ACTION_SET_MODE, mode)
                }
            }
        }
        findViewById<View>(R.id.standby_entry_card).setOnClickListener {
            startActivity(Intent(this, StandBySettingsActivity::class.java))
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
        refreshStandByEntryStatus()
        refreshUi()
    }

    private fun refreshStandByEntryStatus() {
        val statusView = findViewById<TextView>(R.id.standby_entry_status)
        val enabled = SharedPreferencesStandByPreferencesStore(
            getSharedPreferences(SharedPreferencesStandByPreferencesStore.PREFS_NAME, MODE_PRIVATE)
        ).load().enabled
        statusView.text = getString(if (enabled) R.string.standby_status_on else R.string.standby_status_off)
        statusView.setTextColor(
            ContextCompat.getColor(
                this,
                if (enabled) R.color.on_primary_container else R.color.on_surface_variant
            )
        )
        statusView.backgroundTintList = ColorStateList.valueOf(
            ContextCompat.getColor(
                this,
                if (enabled) R.color.primary_container else R.color.surface_container_high
            )
        )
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

        val canDrawOverlays = Settings.canDrawOverlays(this)
        overlayStatus.setText(
            if (canDrawOverlays) R.string.permission_allowed else R.string.overlay_needed_hint
        )
        overlayPermissionButton.visibility = if (canDrawOverlays) View.GONE else View.VISIBLE

        val activeSession = session
        val canShowActive = activeSession != null &&
            readiness.canStart &&
            notificationsEnabled &&
            sessionModeApplied &&
            !bootRestorePending
        val statusRes = when {
            sessionReadFailed || systemStateReadFailed -> R.string.state_unavailable
            canShowActive -> R.string.state_active
            activeSession != null && !readiness.canStart -> R.string.state_permission_needed
            activeSession != null && bootRestorePending -> R.string.state_needs_attention
            activeSession != null && !notificationsEnabled -> R.string.state_needs_attention
            activeSession != null -> R.string.state_needs_attention
            else -> R.string.state_stopped
        }
        statusText.setText(statusRes)
        updateStatusPillColors(
            isActive = canShowActive,
            isError = sessionReadFailed || systemStateReadFailed || activeSession != null && !canShowActive
        )

        val currentMode = activeSession?.mode ?: RotationMode.AUTO
        currentModeText.setText(modeName(currentMode))
        currentModeDescription.setText(modeDescription(currentMode))
        updateHeroModeIcon(currentMode)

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
        updatingModeSelection = true
        updateModeCards(currentMode, canChooseMode)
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
            // Instant UI feedback while the foreground service executes the command.
            when (intent.action) {
                RotationCommand.ACTION_START -> {
                    primaryAction.isEnabled = false
                    statusText.setText(R.string.state_active)
                    updateStatusPillColors(isActive = true, isError = false)
                }
                RotationCommand.ACTION_STOP -> {
                    primaryAction.isEnabled = false
                    statusText.setText(R.string.state_stopped)
                    updateStatusPillColors(isActive = false, isError = false)
                }
                RotationCommand.ACTION_SET_MODE -> if (mode != null) {
                    currentModeText.setText(modeName(mode))
                    currentModeDescription.setText(modeDescription(mode))
                    updateHeroModeIcon(mode)
                    updateModeCards(mode, true)
                }
            }
            startForegroundService(intent)
        } catch (cause: Exception) {
            primaryAction.isEnabled = true
            refreshUi()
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

    private fun openOverlaySettings() {
        launchSettings(
            Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:$packageName")
            )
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

    private fun updateStatusPillColors(isActive: Boolean, isError: Boolean) {
        val bgColorRes = when {
            isActive -> R.color.primary_container
            isError -> R.color.error_container
            else -> R.color.surface_container_high
        }
        val textColorRes = when {
            isActive -> R.color.on_primary_container
            isError -> R.color.on_error_container
            else -> R.color.on_surface_variant
        }
        val dotColorRes = when {
            isActive -> R.color.primary
            isError -> R.color.error
            else -> R.color.outline
        }
        statusPill.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, bgColorRes))
        statusDot.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, dotColorRes))
        statusText.setTextColor(ContextCompat.getColor(this, textColorRes))
    }

    private fun updateHeroModeIcon(mode: RotationMode) {
        val iconRes = modeIcon(mode)
        if (lastDisplayedMode == mode) {
            currentModeIcon.setImageResource(iconRes)
            return
        }
        val shouldAnimate = lastDisplayedMode != null && animationsEnabled()
        lastDisplayedMode = mode
        if (!shouldAnimate) {
            currentModeIcon.setImageResource(iconRes)
            currentModeIconContainer.alpha = 1f
            currentModeIconContainer.scaleX = 1f
            currentModeIconContainer.scaleY = 1f
            return
        }
        currentModeIconContainer.animate().cancel()
        currentModeIconContainer.animate()
            .alpha(0.6f)
            .scaleX(0.94f)
            .scaleY(0.94f)
            .setDuration(80L)
            .withEndAction {
                currentModeIcon.setImageResource(iconRes)
                currentModeIconContainer.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(120L)
                    .start()
            }
            .start()
    }

    private fun updateModeCards(selectedMode: RotationMode, interactive: Boolean) {
        val density = resources.displayMetrics.density
        val selectedBg = ContextCompat.getColor(this, R.color.primary_container)
        val unselectedBg = ContextCompat.getColor(this, R.color.surface_container_low)
        val selectedStroke = ContextCompat.getColor(this, R.color.primary)
        val unselectedStroke = ContextCompat.getColor(this, R.color.outline_variant)
        val selectedContent = ContextCompat.getColor(this, R.color.on_primary_container)
        val titleDefault = ContextCompat.getColor(this, R.color.on_surface)
        val subtitleDefault = ContextCompat.getColor(this, R.color.on_surface_variant)

        modeCards.forEach { (mode, views) ->
            val isSelected = mode == selectedMode
            views.card.isEnabled = interactive
            views.card.isClickable = interactive
            views.card.isFocusable = interactive
            views.card.isSelected = isSelected
            views.card.alpha = if (interactive) 1f else 0.55f
            views.card.setCardBackgroundColor(if (isSelected) selectedBg else unselectedBg)
            views.card.strokeColor = if (isSelected) selectedStroke else unselectedStroke
            views.card.strokeWidth = ((if (isSelected) 1.5f else 1f) * density).toInt()
            views.icon.imageTintList =
                ColorStateList.valueOf(if (isSelected) selectedContent else subtitleDefault)
            views.title.setTextColor(if (isSelected) selectedContent else titleDefault)
            views.subtitle.setTextColor(if (isSelected) selectedContent else subtitleDefault)
            views.subtitle.setText(
                if (isSelected && interactive) R.string.mode_subtitle_selected else views.defaultSubtitleRes
            )
        }
    }

    private fun animationsEnabled(): Boolean = try {
        Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    } catch (_: Exception) {
        true
    }

    private fun modeIcon(mode: RotationMode): Int = when (mode) {
        RotationMode.AUTO -> R.drawable.ic_mode_auto
        RotationMode.PORTRAIT -> R.drawable.ic_mode_portrait
        RotationMode.LANDSCAPE -> R.drawable.ic_mode_landscape
        RotationMode.REVERSE_PORTRAIT -> R.drawable.ic_mode_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE -> R.drawable.ic_mode_reverse_landscape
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
