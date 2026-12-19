package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.network.HotspotAppUsageActivity
import app.upsidedown.rotation.network.NetworkFormatPolicy

class HotspotWidgetProvider : AppWidgetProvider() {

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
            val minH = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 120)
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
            val slim = WidgetPolicy.isSlimHeight(minH) && WidgetPolicy.isWideLayout(minW, 200)
            val layoutRes = if (slim) R.layout.widget_hotspot_slim else R.layout.widget_hotspot_compact

            val views = RemoteViews(context.packageName, layoutRes)
            val bgRes = when (style.surface) {
                WidgetSurface.DARK -> R.drawable.bg_widget_instrument
                WidgetSurface.ELEVATED -> R.drawable.bg_widget_surface_elevated
                WidgetSurface.OLED -> R.drawable.bg_widget_surface_oled
            }
            val accentInt = Color.parseColor(style.accent.hex)
            val active = snapshot.hotspotActive
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setInt(R.id.hs_icon, "setColorFilter", if (active) accentInt else Color.parseColor("#6B7678"))
            views.setInt(
                R.id.hs_dot,
                "setColorFilter",
                if (active) Color.parseColor("#8CD790") else Color.parseColor("#3F484A")
            )
            views.setTextViewText(R.id.hs_state, if (active) "HOTSPOT ON" else "HOTSPOT OFF")
            views.setTextColor(R.id.hs_state, if (active) accentInt else Color.parseColor("#899294"))
            views.setTextViewText(
                R.id.hs_bytes,
                if (snapshot.hasUsageAccess) NetworkFormatPolicy.formatBytes(snapshot.hotspotSessionBytes) else "Tap"
            )
            views.setTextViewText(
                R.id.hs_elapsed,
                if (snapshot.hotspotElapsedMs > 0L) WidgetPolicy.formatElapsedCompact(snapshot.hotspotElapsedMs) else "No session"
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, HotspotAppUsageActivity::class.java, 1600 + appWidgetId)
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
