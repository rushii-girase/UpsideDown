package app.upsidedown.rotation.widgets

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.graphics.Color
import android.widget.RemoteViews
import app.upsidedown.rotation.R
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.theme.AppThemeManager

abstract class QuickTileWidgetProvider : AppWidgetProvider() {

    internal abstract fun tileSpec(snapshot: WidgetSnapshot): TileSpec

    internal data class TileSpec(
        val label: String,
        val iconRes: Int,
        val active: Boolean,
        val action: String,
        val reqCodeBase: Int
    )

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = WidgetDataLoader.load(context)
        val style = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        ).loadGlobalStyle()
        val spec = tileSpec(snapshot)
        for (id in appWidgetIds) {
            renderTile(context, appWidgetManager, id, spec, style)
        }
    }

    companion object {
        internal fun renderTile(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            spec: TileSpec,
            style: WidgetStyleConfig
        ) {
            manager.updateAppWidget(
                appWidgetId,
                buildRemoteViews(context, appWidgetId, spec, style)
            )
        }

        internal fun buildRemoteViews(
            context: Context,
            appWidgetId: Int,
            spec: TileSpec,
            style: WidgetStyleConfig
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_quick_tile)
            val isExpressive = AppThemeManager.isExpressive(context)
            val accentInt = style.accent.resolveColor(context)
            val offColor = Color.parseColor(if (isExpressive) "#CAC4D0" else "#8E8E93")
            val onFgColor = if (isExpressive) Color.parseColor("#1D192B") else accentInt
            val bgRes = if (isExpressive) {
                if (spec.active) R.drawable.bg_widget_expressive_squircle_on else R.drawable.bg_widget_expressive_squircle_off
            } else {
                if (spec.active) R.drawable.bg_widget_squircle_on else R.drawable.bg_widget_squircle_off
            }
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)
            views.setImageViewResource(R.id.tile_icon, spec.iconRes)
            views.setInt(R.id.tile_icon, "setColorFilter", if (spec.active) onFgColor else offColor)
            views.setTextViewText(R.id.tile_label, spec.label)
            views.setTextColor(R.id.tile_label, if (spec.active) onFgColor else offColor)
            views.setOnClickPendingIntent(
                R.id.widget_root,
                WidgetActionReceiver.actionPendingIntent(context, spec.action, spec.reqCodeBase + appWidgetId)
            )
            return views
        }

        fun buildPreviewRemoteViews(
            context: Context,
            providerClass: Class<*>,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig
        ): RemoteViews? {
            val provider: QuickTileWidgetProvider = when (providerClass) {
                QuickTileAutoRotateProvider::class.java -> QuickTileAutoRotateProvider()
                QuickTileFlipProvider::class.java -> QuickTileFlipProvider()
                QuickTileBatteryHudProvider::class.java -> QuickTileBatteryHudProvider()
                QuickTileNetworkHudProvider::class.java -> QuickTileNetworkHudProvider()
                QuickTileStandByProvider::class.java -> QuickTileStandByProvider()
                else -> return null
            }
            return buildRemoteViews(context, 0, provider.tileSpec(snapshot), style)
        }

        fun refreshAllTiles(
            context: Context,
            manager: AppWidgetManager,
            snapshot: WidgetSnapshot,
            style: WidgetStyleConfig,
            getIds: (Class<*>) -> IntArray
        ) {
            val tiles = listOf(
                QuickTileAutoRotateProvider() to QuickTileAutoRotateProvider::class.java,
                QuickTileFlipProvider() to QuickTileFlipProvider::class.java,
                QuickTileBatteryHudProvider() to QuickTileBatteryHudProvider::class.java,
                QuickTileNetworkHudProvider() to QuickTileNetworkHudProvider::class.java,
                QuickTileStandByProvider() to QuickTileStandByProvider::class.java
            )
            for ((provider, cls) in tiles) {
                val spec = provider.tileSpec(snapshot)
                for (id in getIds(cls)) {
                    renderTile(context, manager, id, spec, style)
                }
            }
        }
    }
}

class QuickTileAutoRotateProvider : QuickTileWidgetProvider() {
    override fun tileSpec(snapshot: WidgetSnapshot) = TileSpec(
        label = "Auto",
        iconRes = R.drawable.ic_mode_auto_primary,
        active = snapshot.rotationMode == RotationMode.AUTO,
        action = WidgetActionReceiver.ACTION_TOGGLE_AUTO_ROTATE,
        reqCodeBase = 1700
    )
}

class QuickTileFlipProvider : QuickTileWidgetProvider() {
    override fun tileSpec(snapshot: WidgetSnapshot) = TileSpec(
        label = "180°",
        iconRes = R.drawable.ic_widget_flip,
        active = snapshot.rotationMode == RotationMode.REVERSE_PORTRAIT,
        action = WidgetActionReceiver.ACTION_TOGGLE_FLIP_180,
        reqCodeBase = 1750
    )
}

class QuickTileBatteryHudProvider : QuickTileWidgetProvider() {
    override fun tileSpec(snapshot: WidgetSnapshot) = TileSpec(
        label = "Bat HUD",
        iconRes = R.drawable.ic_widget_bolt,
        active = snapshot.batteryHudEnabled,
        action = WidgetActionReceiver.ACTION_TOGGLE_BATTERY_HUD,
        reqCodeBase = 1800
    )
}

class QuickTileNetworkHudProvider : QuickTileWidgetProvider() {
    override fun tileSpec(snapshot: WidgetSnapshot) = TileSpec(
        label = "Net HUD",
        iconRes = R.drawable.ic_widget_hud,
        active = snapshot.networkHudEnabled,
        action = WidgetActionReceiver.ACTION_TOGGLE_NETWORK_HUD,
        reqCodeBase = 1850
    )
}

class QuickTileStandByProvider : QuickTileWidgetProvider() {
    override fun tileSpec(snapshot: WidgetSnapshot) = TileSpec(
        label = "StandBy",
        iconRes = R.drawable.ic_widget_moon,
        active = snapshot.standByEnabled,
        action = WidgetActionReceiver.ACTION_TOGGLE_STANDBY,
        reqCodeBase = 1900
    )
}
