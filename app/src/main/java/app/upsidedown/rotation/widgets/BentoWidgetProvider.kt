package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.network.NetworkActivity
import app.upsidedown.rotation.network.NetworkFormatPolicy
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.theme.AppThemeManager

class BentoWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).loadGlobalStyle()
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id, snapshot, style)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val style = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).loadGlobalStyle()
        updateWidget(context, appWidgetManager, appWidgetId, WidgetDataLoader.load(context), style)
    }

    companion object {
        fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig = WidgetStyleConfig()
        ) {
            manager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId, snapshot, style))
        }

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig = WidgetStyleConfig()
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_bento)
            val isPocket = AppThemeManager.isPocket(context)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.bento_rot_icon, "setColorFilter", accentInt)
            views.setInt(R.id.bento_standby_icon, "setColorFilter", accentInt)
            views.setInt(R.id.bento_bat_icon, "setColorFilter", accentInt)
            views.setInt(R.id.bento_data_dot, "setColorFilter", accentInt)

            views.setTextViewText(R.id.bento_rot_mode, WidgetPolicy.shortModeLabel(snapshot.rotationMode))
            views.setTextViewText(R.id.bento_standby_state, if (snapshot.standByEnabled) "ON" else "OFF")
            views.setImageViewBitmap(
                R.id.bento_standby_switch,
                BatteryArcBitmapRenderer.renderToggleSwitch(
                    snapshot.standByEnabled,
                    accentInt,
                    isPocket = isPocket,
                    isExpressive = isExpressive
                )
            )
            views.setTextViewText(
                R.id.bento_bat_value,
                if (snapshot.isCharging) {
                    "${snapshot.batteryPercent}% · ${snapshot.wattageText.replace(" W", "W")}"
                } else {
                    "${snapshot.batteryPercent}% · Battery"
                }
            )
            views.setImageViewBitmap(
                R.id.bento_bat_bar,
                BatteryArcBitmapRenderer.renderProgressBar(
                    snapshot.batteryPercent,
                    accentInt,
                    isPocket = isPocket,
                    isExpressive = isExpressive
                )
            )
            val dataText = if (snapshot.hasUsageAccess) {
                NetworkFormatPolicy.formatBytes(snapshot.totalTodayBytes)
            } else {
                "Tap"
            }
            views.setTextViewText(R.id.bento_data_value, dataText)
            views.setTextViewText(
                R.id.bento_data_sub,
                if (snapshot.hotspotActive) "Hotspot active" else "Mobile & Wi-Fi"
            )
            views.setTextColor(R.id.bento_data_sub, accentInt)

            views.setOnClickPendingIntent(
                R.id.bento_rotation_tile,
                WidgetActionReceiver.actionPendingIntent(
                    context,
                    WidgetActionReceiver.ACTION_SET_MODE,
                    540,
                    RotationMode.AUTO
                )
            )
            views.setOnClickPendingIntent(
                R.id.bento_rot_stop,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_STOP_ROTATION, 541)
            )
            views.setOnClickPendingIntent(
                R.id.bento_standby_tile,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_TOGGLE_STANDBY, 542)
            )
            views.setOnClickPendingIntent(
                R.id.bento_battery_tile,
                WidgetActionReceiver.activityPendingIntent(context, BatteryActivity::class.java, 543)
            )
            views.setOnClickPendingIntent(
                R.id.bento_data_tile,
                WidgetActionReceiver.activityPendingIntent(context, NetworkActivity::class.java, 544)
            )

            return views
        }
    }
}
