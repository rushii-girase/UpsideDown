package app.upsidedown.rotation.service

import android.annotation.SuppressLint
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.RotationControlActivity
import app.upsidedown.rotation.permission.PermissionGate
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.rotation.SharedPreferencesRotationSessionStore

class RotationTileService : TileService() {

    override fun onStartListening() {
        super.onStartListening()
        syncTileState()
    }

    override fun onClick() {
        super.onClick()
        val session = loadSession()
        val isActive = session != null

        when (RotationTilePolicy.resolveClickAction(isActive, permissionsReady())) {
            RotationTileClickAction.STOP_SERVICE -> {
                startService(
                    Intent(this, RotationForegroundService::class.java)
                        .setAction(RotationCommand.ACTION_STOP)
                )
                applyTileUi(isActive = false, mode = null)
            }
            RotationTileClickAction.START_SERVICE -> {
                ContextCompat.startForegroundService(
                    this,
                    Intent(this, RotationForegroundService::class.java)
                        .setAction(RotationCommand.ACTION_START)
                )
                applyTileUi(isActive = true, mode = RotationMode.AUTO)
            }
            RotationTileClickAction.OPEN_PERMISSIONS -> openPermissionsScreen()
        }
    }

    @Suppress("DEPRECATION")
    @SuppressLint("StartActivityAndCollapseDeprecated")
    private fun openPermissionsScreen() {
        val intent = Intent(this, RotationControlActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            val pendingIntent = PendingIntent.getActivity(
                this,
                REQUEST_OPEN_PERMISSIONS,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            startActivityAndCollapse(pendingIntent)
        } else {
            startActivityAndCollapse(intent)
        }
    }

    private fun syncTileState() {
        val session = loadSession()
        applyTileUi(isActive = session != null, mode = session?.mode)
    }

    private fun applyTileUi(isActive: Boolean, mode: RotationMode?) {
        val tile = qsTile ?: return
        tile.state = if (isActive) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = getString(R.string.qs_rotation_tile_label)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            tile.subtitle = if (isActive && mode != null) {
                getString(modeNameRes(mode))
            } else {
                getString(R.string.standby_status_off)
            }
        }
        tile.updateTile()
    }

    private fun loadSession() =
        SharedPreferencesRotationSessionStore(
            getSharedPreferences(SESSION_PREFERENCES, MODE_PRIVATE)
        ).load()

    private fun permissionsReady(): Boolean {
        val apiLevel = Build.VERSION.SDK_INT
        val notificationsEnabled =
            getSystemService(NotificationManager::class.java)?.areNotificationsEnabled() ?: true
        val hasNotificationPermission = apiLevel < 33 ||
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED
        return PermissionGate.readiness(
            apiLevel = apiLevel,
            canWriteSettings = Settings.System.canWrite(this),
            canPostNotifications = hasNotificationPermission,
            notificationsEnabled = notificationsEnabled
        ).canStart
    }

    private fun modeNameRes(mode: RotationMode): Int = when (mode) {
        RotationMode.AUTO -> R.string.mode_auto
        RotationMode.PORTRAIT -> R.string.mode_portrait
        RotationMode.LANDSCAPE -> R.string.mode_landscape
        RotationMode.REVERSE_PORTRAIT -> R.string.mode_reverse_portrait
        RotationMode.REVERSE_LANDSCAPE -> R.string.mode_reverse_landscape
    }

    companion object {
        private const val SESSION_PREFERENCES = "rotation_session"
        private const val REQUEST_OPEN_PERMISSIONS = 4201
    }
}
