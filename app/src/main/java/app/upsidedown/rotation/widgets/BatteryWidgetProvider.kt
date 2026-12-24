package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.theme.AppThemeManager

class BatteryWidgetProvider : AppWidgetProvider() {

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
            val minW = manager.getAppWidgetOptions(appWidgetId)
                .getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 140)
            val wide = WidgetPolicy.isWideLayout(minW, thresholdDp = 240)
            val layout = if (wide) R.layout.widget_battery_expanded else R.layout.widget_battery_compact
            val views = RemoteViews(context.packageName, layout)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            val accentInt = Color.parseColor(style.accent.hex)
            val bitmap = BatteryArcBitmapRenderer.render(
                context = context,
                percent = snapshot.batteryPercent,
                wattText = snapshot.wattageText,
                isCharging = snapshot.isCharging,
                accentColor = accentInt,
                isExpressive = isExpressive
            )
            views.setImageViewBitmap(R.id.widget_bat_arc, bitmap)

            if (wide) {
                val isSignal = style.accent == WidgetAccent.SIGNAL
                views.setTextViewText(R.id.widget_bat_volt, snapshot.voltageText)
                views.setTextViewText(R.id.widget_bat_curr, snapshot.currentText)
                views.setTextViewText(R.id.widget_bat_temp, snapshot.healthText)
                views.setTextColor(R.id.widget_bat_temp, accentInt)
                views.setTextViewText(R.id.widget_bat_speed, snapshot.speedLabel)
                views.setInt(
                    R.id.widget_bat_speed,
                    "setBackgroundResource",
                    when {
                        isExpressive -> R.drawable.bg_widget_expressive_chip_on
                        isSignal -> R.drawable.bg_widget_chip_active_signal
                        else -> R.drawable.bg_widget_chip_active
                    }
                )
                views.setTextColor(
                    R.id.widget_bat_speed,
                    when {
                        isExpressive -> Color.parseColor("#E6E0E9")
                        isSignal -> Color.parseColor("#FF7A61")
                        else -> ColorUtils.blendARGB(accentInt, Color.WHITE, 0.25f)
                    }
                )
            } else {
                views.setTextViewText(R.id.widget_bat_meta, "${snapshot.tempText} · ${snapshot.healthText}")
            }

            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, BatteryActivity::class.java, 520)
            )
            manager.updateAppWidget(appWidgetId, views)
        }
    }
}
