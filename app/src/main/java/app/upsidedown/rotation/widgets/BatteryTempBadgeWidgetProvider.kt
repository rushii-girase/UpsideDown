package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.theme.AppThemeManager

class BatteryTempBadgeWidgetProvider : AppWidgetProvider() {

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
            manager.updateAppWidget(appWidgetId, buildRemoteViews(context, appWidgetId, snapshot, style))
        }

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig = WidgetStyleConfig()
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_temp_badge)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive, isPill = true)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setTextViewText(R.id.tmp_value, snapshot.tempText)
            views.setTextViewText(R.id.tmp_health, snapshot.healthText.uppercase())
            views.setTextColor(R.id.tmp_health, accentInt)
            views.setTextViewText(R.id.tmp_percent, "${snapshot.batteryPercent}%")
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, BatteryActivity::class.java, 2100 + appWidgetId)
            )
            return views
        }
    }
}
