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

class DataWidgetProvider : AppWidgetProvider() {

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
            val minH = manager.getAppWidgetOptions(appWidgetId)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            val slim = WidgetPolicy.isSlimHeight(minH, thresholdDp = 100)
            manager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, appWidgetId, snapshot, style, slim)
            )
        }

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig = WidgetStyleConfig(),
            slim: Boolean = false
        ): RemoteViews {
            val layout = if (slim) R.layout.widget_data_slim else R.layout.widget_data_compact
            val views = RemoteViews(context.packageName, layout)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            val totalStr = if (snapshot.hasUsageAccess) {
                NetworkFormatPolicy.formatBytes(snapshot.totalTodayBytes)
            } else {
                "Grant Access"
            }
            val mobileStr = NetworkFormatPolicy.formatBytes(snapshot.mobileTodayBytes)
            val wifiStr = NetworkFormatPolicy.formatBytes(snapshot.wifiTodayBytes)
            val pct = WidgetPolicy.mobileSharePercent(snapshot.mobileTodayBytes, snapshot.wifiTodayBytes)
            val accentInt = style.accent.resolveColor(context)

            views.setTextViewText(R.id.widget_data_total, totalStr)
            views.setImageViewBitmap(
                R.id.widget_data_split_bar,
                BatteryArcBitmapRenderer.renderSplitBar(
                    pct,
                    accentInt,
                    isPocket = AppThemeManager.isPocket(context),
                    isExpressive = isExpressive
                )
            )

            if (slim) {
                views.setTextViewText(
                    R.id.widget_data_breakdown,
                    if (snapshot.hasUsageAccess) "$mobileStr · $wifiStr" else "Tap to enable"
                )
            } else {
                views.setInt(R.id.widget_data_hotspot_dot, "setColorFilter", accentInt)
                views.setInt(R.id.widget_data_mobile_dot, "setColorFilter", accentInt)
                views.setTextColor(R.id.widget_data_hotspot_label, accentInt)
                views.setViewVisibility(
                    R.id.widget_data_hotspot_dot,
                    if (snapshot.hotspotActive) View.VISIBLE else View.GONE
                )
                views.setViewVisibility(
                    R.id.widget_data_hotspot_label,
                    if (snapshot.hotspotActive) View.VISIBLE else View.GONE
                )
                views.setTextViewText(R.id.widget_data_mobile_label, mobileStr)
                views.setTextViewText(R.id.widget_data_wifi_label, wifiStr)
            }

            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, NetworkActivity::class.java, 530)
            )
            views.setOnClickPendingIntent(
                R.id.widget_data_refresh,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_REFRESH_DATA, 531)
            )
            return views
        }
    }
}
