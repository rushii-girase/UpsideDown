package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.theme.AppThemeManager

class BatterySparklineWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_battery_sparkline)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setInt(R.id.spark_icon, "setColorFilter", accentInt)
            views.setTextViewText(R.id.spark_percent, "${snapshot.batteryPercent}%")
            views.setTextViewText(R.id.spark_eta, snapshot.etaText)
            views.setTextColor(
                R.id.spark_eta,
                when {
                    snapshot.isCharging -> accentInt
                    isExpressive -> Color.parseColor("#FFD88A")
                    else -> Color.parseColor("#E07A5F")
                }
            )
            views.setTextViewText(R.id.spark_peak, "PEAK ${snapshot.peakWattageText}")
            views.setTextViewText(R.id.spark_temp, snapshot.tempText)
            views.setImageViewBitmap(
                R.id.spark_chart,
                WidgetChartsBitmapRenderer.renderSparkline(
                    context = context,
                    samples = snapshot.batteryHistory,
                    fallbackPercent = snapshot.batteryPercent,
                    isCharging = snapshot.isCharging,
                    accentColor = accentInt,
                    isExpressive = isExpressive
                )
            )
            views.setViewVisibility(
                R.id.spark_empty_hint,
                if (snapshot.batteryHistory.size < 2) View.VISIBLE else View.GONE
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, BatteryActivity::class.java, 1100 + appWidgetId)
            )
            return views
        }
    }
}
