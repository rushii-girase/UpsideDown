package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.network.NetworkActivity

class NetworkSpeedPillWidgetProvider : AppWidgetProvider() {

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
            val views = RemoteViews(context.packageName, R.layout.widget_speed_pill)
            val bgRes = when (style.surface) {
                WidgetSurface.DARK -> R.drawable.bg_widget_pill_shell
                WidgetSurface.ELEVATED -> R.drawable.bg_widget_surface_elevated
                WidgetSurface.OLED -> R.drawable.bg_widget_surface_oled
            }
            val accentInt = Color.parseColor(style.accent.hex)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setInt(
                R.id.spd_dot,
                "setColorFilter",
                if (snapshot.transportLabel == "Offline") Color.parseColor("#E07A5F") else accentInt
            )
            views.setTextViewText(R.id.spd_transport, snapshot.transportLabel.uppercase())
            views.setTextViewText(
                R.id.spd_down,
                "↓ ${WidgetPolicy.formatSpeedCompact(snapshot.downSpeedBps)}"
            )
            views.setTextViewText(
                R.id.spd_up,
                "↑ ${WidgetPolicy.formatSpeedCompact(snapshot.upSpeedBps)}"
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, NetworkActivity::class.java, 2000 + appWidgetId)
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
