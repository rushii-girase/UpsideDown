package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.standby.StandBySettingsActivity
import app.upsidedown.rotation.theme.AppThemeManager
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class StandByStripWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).loadGlobalStyle()
        for (id in appWidgetIds) updateWidget(context, appWidgetManager, id, snapshot, style)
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
            val opts = manager.getAppWidgetOptions(appWidgetId)
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 250)
            val wide = WidgetPolicy.isWideLayout(minW, 220)
            manager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, appWidgetId, snapshot, style, wide)
            )
        }

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig = WidgetStyleConfig(),
            wide: Boolean = true
        ): RemoteViews {
            val layoutRes = if (wide) {
                R.layout.widget_standby_strip
            } else {
                R.layout.widget_standby_compact
            }
            val views = RemoteViews(context.packageName, layoutRes)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            val now = Date()
            val is24h = DateFormat.is24HourFormat(context)
            val timeStr = SimpleDateFormat(if (is24h) "HH:mm" else "h:mm", Locale.US).format(now)
            val amPmStr = if (is24h) "" else SimpleDateFormat("a", Locale.US).format(now)
            views.setImageViewBitmap(
                R.id.sb_clock_img,
                WidgetChartsBitmapRenderer.renderClockText(
                    context,
                    timeStr,
                    amPmStr,
                    accentInt,
                    isExpressive = isExpressive
                )
            )
            views.setTextViewText(R.id.sb_battery, "${snapshot.batteryPercent}%")
            views.setTextViewText(R.id.sb_state, if (snapshot.standByEnabled) "Monitor ON" else "Monitor OFF")
            views.setImageViewBitmap(
                R.id.sb_switch,
                BatteryArcBitmapRenderer.renderToggleSwitch(
                    snapshot.standByEnabled,
                    accentInt,
                    isPocket = AppThemeManager.isPocket(context),
                    isExpressive = isExpressive
                )
            )
            views.setTextColor(R.id.sb_launch_btn, accentInt)

            views.setOnClickPendingIntent(
                R.id.sb_switch,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_TOGGLE_STANDBY, 1300 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.sb_launch_btn,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_LAUNCH_STANDBY, 1350 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, StandBySettingsActivity::class.java, 1380 + appWidgetId)
            )
            return views
        }
    }
}
