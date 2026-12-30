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

class ChargingGaugeWidgetProvider : AppWidgetProvider() {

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
            val layoutRes = if (slim) R.layout.widget_charging_slim else R.layout.widget_charging_compact

            val views = RemoteViews(context.packageName, layoutRes)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setInt(R.id.chg_icon, "setColorFilter", accentInt)
            views.setTextViewText(
                R.id.chg_watts,
                if (snapshot.isCharging) snapshot.wattageText.replace(" W", "W") else "—"
            )
            views.setTextViewText(
                R.id.chg_badge,
                if (snapshot.isCharging) snapshot.speedLabel.uppercase() else "IDLE"
            )
            views.setTextColor(R.id.chg_badge, if (snapshot.isCharging) accentInt else Color.parseColor("#899294"))
            views.setTextViewText(R.id.chg_voltage, snapshot.voltageText)
            views.setTextViewText(R.id.chg_current, snapshot.currentText)
            views.setTextViewText(R.id.chg_temp, snapshot.tempText)
            views.setImageViewBitmap(
                R.id.chg_bar,
                BatteryArcBitmapRenderer.renderProgressBar(
                    snapshot.batteryPercent,
                    accentInt,
                    isPocket = AppThemeManager.isPocket(context),
                    isExpressive = isExpressive
                )
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, BatteryActivity::class.java, 1200 + appWidgetId)
            )
            return views
        }
    }
}
