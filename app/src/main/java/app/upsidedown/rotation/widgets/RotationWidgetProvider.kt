package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.widget.RemoteViews
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.RotationControlActivity
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.theme.AppThemeManager

class RotationWidgetProvider : AppWidgetProvider() {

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
            val wide = WidgetPolicy.isWideLayout(minW, thresholdDp = 230)
            val layout = if (wide) R.layout.widget_rotation_expanded else R.layout.widget_rotation_compact
            val views = RemoteViews(context.packageName, layout)
            val accentInt = Color.parseColor(style.accent.hex)
            val isExpressive = AppThemeManager.isExpressive(context)

            if (wide) {
                val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
                views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            } else {
                if (isExpressive) {
                    views.setInt(
                        R.id.widget_root,
                        "setBackgroundResource",
                        WidgetUpdater.resolveSurfaceBg(style, true, isPill = true)
                    )
                }
                views.setTextViewText(R.id.widget_rot_mode, WidgetPolicy.shortModeLabel(snapshot.rotationMode))
                views.setInt(R.id.widget_rot_icon, "setColorFilter", accentInt)
                views.setInt(R.id.widget_rot_stop, "setColorFilter", Color.parseColor(if (isExpressive) "#FFD88A" else "#E07A5F"))
            }

            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, RotationControlActivity::class.java, 501)
            )
            views.setOnClickPendingIntent(
                R.id.widget_rot_stop,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_STOP_ROTATION, 502)
            )

            if (wide) {
                bindChip(context, views, R.id.widget_chip_auto, RotationMode.AUTO, snapshot.rotationMode, 503)
                bindChip(context, views, R.id.widget_chip_port, RotationMode.PORTRAIT, snapshot.rotationMode, 504)
                bindChip(context, views, R.id.widget_chip_land, RotationMode.LANDSCAPE, snapshot.rotationMode, 505)
                bindChip(context, views, R.id.widget_chip_rev_port, RotationMode.REVERSE_PORTRAIT, snapshot.rotationMode, 506)
            } else {
                views.setOnClickPendingIntent(
                    R.id.widget_rot_cycle,
                    WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_ROTATION, 507)
                )
            }

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun bindChip(
            context: Context,
            views: RemoteViews,
            viewId: Int,
            mode: RotationMode,
            activeMode: RotationMode?,
            reqCode: Int
        ) {
            val active = mode == activeMode
            val isExpressive = AppThemeManager.isExpressive(context)
            views.setInt(
                viewId,
                "setBackgroundResource",
                if (isExpressive) {
                    if (active) R.drawable.bg_widget_expressive_chip_on else R.drawable.bg_widget_expressive_chip_off
                } else {
                    if (active) R.drawable.bg_widget_chip_active else R.drawable.bg_widget_chip_inactive
                }
            )
            views.setTextColor(
                viewId,
                if (isExpressive) {
                    Color.parseColor(if (active) "#E6E0E9" else "#CAC4D0")
                } else {
                    ContextCompat.getColor(
                        context,
                        if (active) R.color.on_primary_container else R.color.on_surface_variant
                    )
                }
            )
            views.setOnClickPendingIntent(
                viewId,
                WidgetActionReceiver.actionPendingIntent(
                    context,
                    WidgetActionReceiver.ACTION_SET_MODE,
                    reqCode,
                    mode
                )
            )
        }
    }
}
