package app.upsidedown.rotation

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import app.upsidedown.rotation.permission.PermissionGate

class SettingsActivity : Activity() {
    private lateinit var systemSettingsStatus: TextView
    private lateinit var notificationsStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        systemSettingsStatus = findViewById(R.id.settings_system_permission_status)
        notificationsStatus = findViewById(R.id.settings_notifications_status)
        findViewById<Button>(R.id.settings_back_button).setOnClickListener { finish() }
        findViewById<Button>(R.id.settings_open_system_button).setOnClickListener {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_WRITE_SETTINGS,
                    android.net.Uri.parse("package:$packageName")
                )
            )
        }
        findViewById<Button>(R.id.settings_open_notifications_button).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                    .putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            )
        }
        findViewById<TextView>(R.id.app_version).text =
            getString(R.string.app_version_format, packageManager.getPackageInfo(packageName, 0).versionName)
    }

    override fun onResume() {
        super.onResume()
        refreshPermissions()
    }

    private fun refreshPermissions() {
        val apiLevel = Build.VERSION.SDK_INT
        val readiness = PermissionGate.readiness(
            apiLevel = apiLevel,
            canWriteSettings = Settings.System.canWrite(this),
            canPostNotifications = apiLevel < 33 ||
                checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED,
            notificationsEnabled = getSystemService(android.app.NotificationManager::class.java)
                .areNotificationsEnabled()
        )
        systemSettingsStatus.setText(
            if (readiness.canWriteSettings) R.string.permission_allowed else R.string.permission_needed
        )
        notificationsStatus.setText(
            when {
                !readiness.notificationsEnabled -> R.string.notifications_disabled
                apiLevel < 33 -> R.string.permission_not_required
                readiness.canPostNotifications -> R.string.permission_allowed
                else -> R.string.permission_needed
            }
        )
    }
}
