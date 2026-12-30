package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.standby.StandBySettingsActivity
import app.upsidedown.rotation.theme.AppThemeManager

class FocusTimerWidgetProvider : AppWidgetProvider() {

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
            val pill = WidgetPolicy.isSlimHeight(minH)
            manager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, appWidgetId, snapshot, style, pill)
            )
        }

        fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig = WidgetStyleConfig(),
            pill: Boolean = false
        ): RemoteViews {
            val layoutRes = if (pill) R.layout.widget_focus_pill else R.layout.widget_focus_compact

            val views = RemoteViews(context.packageName, layoutRes)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive, isPill = pill)
            val accentInt = style.accent.resolveColor(context)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            val focus = snapshot.focusState
            val nowMs = System.currentTimeMillis()
            val remSec = WidgetPolicy.focusRemainingAt(focus.remainingSeconds, focus.isRunning, focus.endTimeMs, nowMs)
            val active = focus.isRunning && remSec > 0

            views.setImageViewResource(
                R.id.focus_toggle_btn,
                if (active) R.drawable.ic_widget_pause else R.drawable.ic_widget_play
            )
            views.setInt(R.id.focus_toggle_btn, "setColorFilter", accentInt)

            if (pill) {
                if (active) {
                    views.setViewVisibility(R.id.focus_chrono, View.VISIBLE)
                    views.setViewVisibility(R.id.focus_static_time, View.GONE)
                    val base = SystemClock.elapsedRealtime() + (focus.endTimeMs - nowMs)
                    views.setChronometerCountDown(R.id.focus_chrono, true)
                    views.setChronometer(R.id.focus_chrono, base, null, true)
                } else {
                    views.setViewVisibility(R.id.focus_chrono, View.GONE)
                    views.setViewVisibility(R.id.focus_static_time, View.VISIBLE)
                    views.setTextViewText(R.id.focus_static_time, WidgetPolicy.formatTimerMmSs(remSec))
                }
            } else {
                views.setImageViewBitmap(
                    R.id.focus_ring_img,
                    WidgetChartsBitmapRenderer.renderFocusRing(
                        context = context,
                        remainingSeconds = remSec,
                        totalSeconds = focus.totalSeconds,
                        isRunning = active,
                        accentColor = accentInt,
                        isExpressive = isExpressive
                    )
                )
                views.setTextViewText(R.id.focus_state_label, if (active) "FOCUSING" else "PAUSED")
                views.setTextColor(R.id.focus_state_label, if (active) accentInt else Color.parseColor("#899294"))
            }

            views.setOnClickPendingIntent(
                R.id.focus_toggle_btn,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_FOCUS_TOGGLE, 1500 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.focus_reset_btn,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_FOCUS_RESET, 1550 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.activityPendingIntent(context, StandBySettingsActivity::class.java, 1580 + appWidgetId)
            )
            return views
        }
    }
}
