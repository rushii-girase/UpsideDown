package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.network.NetworkActivity
import app.upsidedown.rotation.network.NetworkFormatPolicy
import app.upsidedown.rotation.theme.AppThemeManager

class DataSevenDayWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_data_7day)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setTextViewText(
                R.id.d7_total,
                if (snapshot.hasUsageAccess) NetworkFormatPolicy.formatBytes(snapshot.totalSevenDayBytes) else "Grant Access"
            )
            views.setViewVisibility(R.id.d7_hotspot_badge, if (snapshot.hotspotActive) View.VISIBLE else View.GONE)
            views.setTextColor(R.id.d7_hotspot_badge, accentInt)
            views.setImageViewBitmap(
                R.id.d7_chart,
                WidgetChartsBitmapRenderer.renderSevenDayBars(
                    context,
                    snapshot.dailyDataBuckets,
                    accentInt,
                    isExpressive = isExpressive
                )
            )
            val lblIds = intArrayOf(
                R.id.d7_lbl_0, R.id.d7_lbl_1, R.id.d7_lbl_2, R.id.d7_lbl_3,
                R.id.d7_lbl_4, R.id.d7_lbl_5, R.id.d7_lbl_6
            )
            val mutedColor = Color.parseColor("#899294")
            val fallback = listOf("M", "T", "W", "T", "F", "S", "S")
            for (i in lblIds.indices) {
                val p = snapshot.dailyDataBuckets.getOrNull(i)
                views.setTextViewText(lblIds[i], p?.dayLabel ?: fallback[i])
                views.setTextColor(lblIds[i], if (p?.isToday == true) accentInt else mutedColor)
            }
            views.setOnClickPendingIntent(
                R.id.d7_refresh,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_REFRESH_DATA, 1400 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, NetworkActivity::class.java, 1450 + appWidgetId)
            )
            return views
        }
    }
}
