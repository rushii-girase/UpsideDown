package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import app.upsidedown.rotation.R
import java.util.concurrent.Executors

object WidgetUpdater {
    private val executor = Executors.newSingleThreadExecutor()

    fun refreshAll(context: Context) {
        val appContext = context.applicationContext
        executor.execute {
            try {
                refreshAllSync(appContext)
            } catch (t: Throwable) {
                android.util.Log.e("WidgetUpdater", "Widget refresh failed", t)
            }
        }
    }

    fun refreshAllSync(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        val snapshot = WidgetDataLoader.load(context)
        val store = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )
        val style = store.loadGlobalStyle()

        updateIds(manager, context, RotationWidgetProvider::class.java) { id ->
            RotationWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, BatteryWidgetProvider::class.java) { id ->
            BatteryWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, DataWidgetProvider::class.java) { id ->
            DataWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, BentoWidgetProvider::class.java) { id ->
            BentoWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, SmartStackWidgetProvider::class.java) { id ->
            SmartStackWidgetProvider.updateWidget(context, manager, id, snapshot, store, style)
        }
        updateIds(manager, context, BatterySparklineWidgetProvider::class.java) { id ->
            BatterySparklineWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, ChargingGaugeWidgetProvider::class.java) { id ->
            ChargingGaugeWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, StandByStripWidgetProvider::class.java) { id ->
            StandByStripWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, DataSevenDayWidgetProvider::class.java) { id ->
            DataSevenDayWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, FocusTimerWidgetProvider::class.java) { id ->
            FocusTimerWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, HotspotWidgetProvider::class.java) { id ->
            HotspotWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, NetworkSpeedPillWidgetProvider::class.java) { id ->
            NetworkSpeedPillWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        updateIds(manager, context, BatteryTempBadgeWidgetProvider::class.java) { id ->
            BatteryTempBadgeWidgetProvider.updateWidget(context, manager, id, snapshot, style)
        }
        QuickTileWidgetProvider.refreshAllTiles(context, manager, snapshot, style) { cls ->
            manager.getAppWidgetIds(ComponentName(context, cls))
        }
    }

    internal fun resolveSurfaceBg(
        style: WidgetStyleConfig,
        isExpressive: Boolean,
        isPill: Boolean = false
    ): Int = if (isExpressive) {
        when (style.surface) {
            WidgetSurface.OLED -> R.drawable.bg_widget_expressive_surface_oled
            WidgetSurface.DARK, WidgetSurface.ELEVATED -> R.drawable.bg_widget_expressive_surface
        }
    } else {
        when (style.surface) {
            WidgetSurface.DARK -> if (isPill) R.drawable.bg_widget_pill_shell else R.drawable.bg_widget_instrument
            WidgetSurface.ELEVATED -> R.drawable.bg_widget_surface_elevated
            WidgetSurface.OLED -> R.drawable.bg_widget_surface_oled
        }
    }

    private fun updateIds(
        manager: AppWidgetManager,
        context: Context,
        cls: Class<*>,
        updater: (Int) -> Unit
    ) {
        val ids = manager.getAppWidgetIds(ComponentName(context, cls))
        for (id in ids) {
            updater(id)
        }
    }
}
