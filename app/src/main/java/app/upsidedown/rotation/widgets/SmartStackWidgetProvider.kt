package app.upsidedown.rotation.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.text.format.DateFormat
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import app.upsidedown.rotation.R
import app.upsidedown.rotation.battery.BatteryActivity
import app.upsidedown.rotation.network.NetworkActivity
import app.upsidedown.rotation.network.NetworkFormatPolicy
import app.upsidedown.rotation.rotation.RotationMode
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.standby.StandBySettingsActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class SmartStackWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        val snapshot = WidgetDataLoader.load(context)
        val store = prefs(context)
        val style = store.loadGlobalStyle()
        for (id in appWidgetIds) {
            updateWidget(context, appWidgetManager, id, snapshot, store, style)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        val store = prefs(context)
        updateWidget(context, appWidgetManager, appWidgetId, WidgetDataLoader.load(context), store, store.loadGlobalStyle())
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val store = prefs(context)
        for (id in appWidgetIds) {
            store.removeStack(id)
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (id == AppWidgetManager.INVALID_APPWIDGET_ID) return
        val delta = when (intent.action) {
            ACTION_SHOW_NEXT -> 1
            ACTION_SHOW_PREV -> -1
            else -> return
        }
        val store = prefs(context)
        val cards = store.loadStackCards(id)
        val current = store.loadStackIndex(id).coerceIn(0, cards.lastIndex)
        val next = (current + delta + cards.size) % cards.size
        store.saveStackIndex(id, next)
        val manager = AppWidgetManager.getInstance(context) ?: return
        updateWidget(context, manager, id, WidgetDataLoader.load(context), store, store.loadGlobalStyle())
    }

    companion object {
        const val ACTION_SHOW_NEXT = "app.upsidedown.rotation.widgets.STACK_NEXT"
        const val ACTION_SHOW_PREV = "app.upsidedown.rotation.widgets.STACK_PREV"

        private fun prefs(context: Context) = WidgetPreferencesStore(
            context.getSharedPreferences(WidgetPreferencesStore.PREFS_NAME, Context.MODE_PRIVATE)
        )

        fun updateWidget(
            context: Context,
            manager: AppWidgetManager,
            appWidgetId: Int,
            snapshot: WidgetSnapshot,
            store: WidgetPreferencesStore,
            style: WidgetStyleConfig
        ) {
            val cards = store.loadStackCards(appWidgetId)
            val activeIdx = store.loadStackIndex(appWidgetId).coerceIn(0, cards.lastIndex)
            val activeCard = cards[activeIdx]
            val accentInt = Color.parseColor(style.accent.hex)
            val opts = manager.getAppWidgetOptions(appWidgetId)
            val minW = opts.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 160)
            val isWide = WidgetPolicy.isWideLayout(minW, 240)
            val wideVis = if (isWide) View.VISIBLE else View.GONE

            val views = RemoteViews(context.packageName, R.layout.widget_smart_stack)
            val isExpressive = AppThemeManager.isExpressive(context)
            val bgRes = WidgetUpdater.resolveSurfaceBg(style, isExpressive)
            views.setInt(R.id.widget_root, "setBackgroundResource", bgRes)

            // Show only the active card panel
            views.setViewVisibility(R.id.stack_panel_rotation, if (activeCard == StackCardType.ROTATION) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_panel_battery, if (activeCard == StackCardType.BATTERY) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_panel_data, if (activeCard == StackCardType.DATA) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_panel_standby, if (activeCard == StackCardType.STANDBY) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_panel_standby_clock, if (activeCard == StackCardType.STANDBY_CLOCK) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_panel_data_7day, if (activeCard == StackCardType.DATA_7DAY) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_panel_sparkline, if (activeCard == StackCardType.BATTERY_SPARKLINE) View.VISIBLE else View.GONE)

            // Populate all panels cleanly
            views.setInt(R.id.stack_rot_icon, "setColorFilter", accentInt)
            views.setTextViewText(R.id.stack_rot_mode, WidgetPolicy.shortModeLabel(snapshot.rotationMode))
            views.setTextViewText(
                R.id.stack_rot_sub,
                when (snapshot.rotationMode) {
                    null -> "System default"
                    app.upsidedown.rotation.rotation.RotationMode.AUTO -> "Auto rotate"
                    app.upsidedown.rotation.rotation.RotationMode.PORTRAIT -> "Locked portrait"
                    app.upsidedown.rotation.rotation.RotationMode.LANDSCAPE -> "Locked landscape"
                    else -> "Locked 180°"
                }
            )
            views.setOnClickPendingIntent(
                R.id.stack_rot_cycle,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_CYCLE_ROTATION, 710 + appWidgetId)
            )
            views.setOnClickPendingIntent(
                R.id.stack_rot_stop,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_STOP_ROTATION, 720 + appWidgetId)
            )
            views.setViewVisibility(R.id.stack_rot_wide_chips, wideVis)
            if (isWide) {
                val chips = listOf(
                    Triple(R.id.stack_chip_auto, RotationMode.AUTO, 750 + appWidgetId),
                    Triple(R.id.stack_chip_port, RotationMode.PORTRAIT, 760 + appWidgetId),
                    Triple(R.id.stack_chip_land, RotationMode.LANDSCAPE, 770 + appWidgetId),
                    Triple(R.id.stack_chip_flip, RotationMode.REVERSE_PORTRAIT, 780 + appWidgetId)
                )
                val isSignal = style.accent == WidgetAccent.SIGNAL
                for ((viewId, mode, req) in chips) {
                    val active = snapshot.rotationMode == mode
                    views.setInt(
                        viewId,
                        "setBackgroundResource",
                        when {
                            isExpressive && active -> R.drawable.bg_widget_expressive_chip_on
                            isExpressive -> R.drawable.bg_widget_expressive_chip_off
                            !active -> R.drawable.bg_widget_chip_inactive
                            isSignal -> R.drawable.bg_widget_chip_active_signal
                            else -> R.drawable.bg_widget_chip_active
                        }
                    )
                    views.setTextColor(
                        viewId,
                        when {
                            isExpressive && active -> Color.parseColor("#E6E0E9")
                            isExpressive -> Color.parseColor("#CAC4D0")
                            !active -> Color.parseColor("#E0E3E3")
                            isSignal -> Color.parseColor("#FF7A61")
                            else -> ColorUtils.blendARGB(accentInt, Color.WHITE, 0.25f)
                        }
                    )
                    views.setOnClickPendingIntent(
                        viewId,
                        WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_SET_MODE, req, mode)
                    )
                }
            }

            val bitmap = BatteryArcBitmapRenderer.render(
                context = context,
                percent = snapshot.batteryPercent,
                wattText = snapshot.wattageText,
                isCharging = snapshot.isCharging,
                accentColor = accentInt,
                sizePx = 220,
                isExpressive = isExpressive
            )
            views.setImageViewBitmap(R.id.stack_bat_arc, bitmap)
            views.setTextViewText(R.id.stack_bat_meta, "${snapshot.tempText} · ${snapshot.healthText}")
            views.setViewVisibility(R.id.stack_bat_wide_tiles, wideVis)
            if (isWide) {
                views.setTextViewText(R.id.stack_bat_voltage, snapshot.voltageText)
                views.setTextViewText(R.id.stack_bat_current, snapshot.currentText)
                views.setTextViewText(R.id.stack_bat_health, snapshot.healthText)
                views.setTextColor(R.id.stack_bat_health, accentInt)
                views.setTextViewText(R.id.stack_bat_speed, snapshot.speedLabel)
                views.setTextColor(R.id.stack_bat_speed, accentInt)
            }

            val totalStr = if (snapshot.hasUsageAccess) NetworkFormatPolicy.formatBytes(snapshot.totalTodayBytes) else "Grant Access"
            val subStr = if (snapshot.hasUsageAccess) {
                "${NetworkFormatPolicy.formatBytes(snapshot.mobileTodayBytes)} · ${NetworkFormatPolicy.formatBytes(snapshot.wifiTodayBytes)}"
            } else {
                "Tap to enable Usage Access"
            }
            views.setInt(R.id.stack_data_icon, "setColorFilter", accentInt)
            views.setViewVisibility(R.id.stack_data_icon, if (snapshot.hotspotActive) View.VISIBLE else View.GONE)
            views.setViewVisibility(R.id.stack_data_hotspot_sub, if (snapshot.hotspotActive) View.VISIBLE else View.GONE)
            views.setTextColor(R.id.stack_data_hotspot_sub, accentInt)
            views.setTextViewText(R.id.stack_data_total, totalStr)
            views.setTextViewText(R.id.stack_data_sub, subStr)
            views.setViewVisibility(R.id.stack_data_wide_breakdown, wideVis)
            if (isWide) {
                views.setTextViewText(
                    R.id.stack_data_mobile_val,
                    if (snapshot.hasUsageAccess) NetworkFormatPolicy.formatBytes(snapshot.mobileTodayBytes) else "—"
                )
                views.setTextColor(R.id.stack_data_mobile_val, accentInt)
                views.setTextViewText(
                    R.id.stack_data_wifi_val,
                    if (snapshot.hasUsageAccess) NetworkFormatPolicy.formatBytes(snapshot.wifiTodayBytes) else "—"
                )
            }
            views.setImageViewBitmap(
                R.id.stack_data_bar,
                BatteryArcBitmapRenderer.renderSplitBar(
                    WidgetPolicy.mobileSharePercent(snapshot.mobileTodayBytes, snapshot.wifiTodayBytes),
                    accentInt,
                    isPocket = AppThemeManager.isPocket(context),
                    isExpressive = isExpressive
                )
            )

            views.setInt(R.id.stack_standby_icon, "setColorFilter", accentInt)
            views.setTextViewText(R.id.stack_standby_state, if (snapshot.standByEnabled) "ON" else "OFF")
            views.setTextViewText(R.id.stack_standby_sub, snapshot.standBySubtitle)
            views.setTextColor(R.id.stack_standby_sub, accentInt)
            views.setImageViewBitmap(
                R.id.stack_standby_toggle,
                BatteryArcBitmapRenderer.renderToggleSwitch(
                    snapshot.standByEnabled,
                    accentInt,
                    isPocket = AppThemeManager.isPocket(context),
                    isExpressive = isExpressive
                )
            )
            views.setOnClickPendingIntent(
                R.id.stack_standby_toggle,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_TOGGLE_STANDBY, 730 + appWidgetId)
            )
            views.setViewVisibility(R.id.stack_standby_wide_panel, wideVis)
            if (isWide) {
                val parts = snapshot.standBySubtitle.split(" · ")
                views.setTextViewText(R.id.stack_sb_clock_val, parts.getOrNull(0) ?: "Digital")
                views.setTextViewText(R.id.stack_sb_accent_val, parts.getOrNull(1) ?: style.accent.label)
                views.setTextColor(R.id.stack_sb_accent_val, accentInt)
                views.setInt(R.id.stack_sb_accent_dot, "setColorFilter", accentInt)
                val isSignal = style.accent == WidgetAccent.SIGNAL
                views.setInt(
                    R.id.stack_sb_launch_btn,
                    "setBackgroundResource",
                    when {
                        isExpressive -> R.drawable.bg_widget_expressive_chip_on
                        isSignal -> R.drawable.bg_widget_chip_active_signal
                        else -> R.drawable.bg_widget_chip_active
                    }
                )
                views.setTextColor(
                    R.id.stack_sb_launch_btn,
                    when {
                        isExpressive -> Color.parseColor("#E6E0E9")
                        isSignal -> Color.parseColor("#FF7A61")
                        else -> ColorUtils.blendARGB(accentInt, Color.WHITE, 0.25f)
                    }
                )
                views.setOnClickPendingIntent(
                    R.id.stack_sb_launch_btn,
                    WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_LAUNCH_STANDBY, 732 + appWidgetId)
                )
            }

            // Card 4: Clock + Launch StandBy
            val now = Date()
            val is24h = DateFormat.is24HourFormat(context)
            val timeStr = SimpleDateFormat(if (is24h) "HH:mm" else "h:mm", Locale.US).format(now)
            val amPmStr = if (is24h) "" else SimpleDateFormat("a", Locale.US).format(now)
            views.setImageViewBitmap(
                R.id.stack_clock_img,
                WidgetChartsBitmapRenderer.renderClockText(
                    context,
                    timeStr,
                    amPmStr,
                    accentInt,
                    isExpressive = isExpressive
                )
            )
            views.setTextColor(R.id.stack_clock_launch, accentInt)
            views.setOnClickPendingIntent(
                R.id.stack_clock_launch,
                WidgetActionReceiver.actionPendingIntent(context, WidgetActionReceiver.ACTION_LAUNCH_STANDBY, 735 + appWidgetId)
            )
            views.setViewVisibility(R.id.stack_clock_wide_meta, wideVis)
            if (isWide) {
                val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.US).format(now).uppercase(Locale.US)
                views.setTextViewText(R.id.stack_clock_date, dateFmt)
                views.setTextViewText(R.id.stack_clock_battery, "${snapshot.batteryPercent}%")
                views.setTextViewText(R.id.stack_clock_monitor, if (snapshot.standByEnabled) "Monitor ON" else "Monitor OFF")
                views.setTextColor(R.id.stack_clock_monitor, accentInt)
            }

            // Card 5: 7-Day Data Mini-Chart
            views.setTextViewText(
                R.id.stack_d7_total,
                if (snapshot.hasUsageAccess) NetworkFormatPolicy.formatBytes(snapshot.totalSevenDayBytes) else "Grant Access"
            )
            views.setImageViewBitmap(
                R.id.stack_d7_chart,
                WidgetChartsBitmapRenderer.renderSevenDayBars(
                    context,
                    snapshot.dailyDataBuckets,
                    accentInt,
                    widthPx = 420,
                    heightPx = 150,
                    isExpressive = isExpressive
                )
            )
            val d7LblIds = intArrayOf(
                R.id.stack_d7_lbl_0, R.id.stack_d7_lbl_1, R.id.stack_d7_lbl_2, R.id.stack_d7_lbl_3,
                R.id.stack_d7_lbl_4, R.id.stack_d7_lbl_5, R.id.stack_d7_lbl_6
            )
            val mutedColor = Color.parseColor("#899294")
            val fallbackDays = listOf("M", "T", "W", "T", "F", "S", "S")
            for (i in d7LblIds.indices) {
                val p = snapshot.dailyDataBuckets.getOrNull(i)
                views.setTextViewText(d7LblIds[i], p?.dayLabel ?: fallbackDays[i])
                views.setTextColor(d7LblIds[i], if (p?.isToday == true) accentInt else mutedColor)
            }

            // Card 6: 6h Battery Sparkline
            views.setTextViewText(R.id.stack_spark_pct, "${snapshot.batteryPercent}%")
            views.setTextViewText(R.id.stack_spark_meta, "PEAK ${snapshot.peakWattageText} · ${snapshot.tempText}")
            views.setViewVisibility(R.id.stack_spark_meta, wideVis)
            views.setImageViewBitmap(
                R.id.stack_spark_chart,
                WidgetChartsBitmapRenderer.renderSparkline(
                    context = context,
                    samples = snapshot.batteryHistory,
                    fallbackPercent = snapshot.batteryPercent,
                    isCharging = snapshot.isCharging,
                    accentColor = accentInt,
                    widthPx = 420,
                    heightPx = 150,
                    isExpressive = isExpressive
                )
            )
            views.setViewVisibility(
                R.id.stack_spark_empty_hint,
                if (snapshot.batteryHistory.size < 2) View.VISIBLE else View.GONE
            )
            val startPct = snapshot.batteryHistory.firstOrNull()?.levelPercent ?: snapshot.batteryPercent
            val lowPct = snapshot.batteryHistory.minOfOrNull { it.levelPercent } ?: snapshot.batteryPercent
            views.setTextViewText(R.id.stack_spark_start, "-6H · $startPct%")
            views.setTextViewText(R.id.stack_spark_low, "LOW $lowPct%")
            views.setTextViewText(R.id.stack_spark_now, "NOW · ${snapshot.batteryPercent}%")
            views.setTextColor(R.id.stack_spark_now, accentInt)

            // Open corresponding tool when tapping the card body
            val openCls = when (activeCard) {
                StackCardType.ROTATION -> app.upsidedown.rotation.RotationControlActivity::class.java
                StackCardType.BATTERY, StackCardType.BATTERY_SPARKLINE -> BatteryActivity::class.java
                StackCardType.DATA, StackCardType.DATA_7DAY -> NetworkActivity::class.java
                StackCardType.STANDBY, StackCardType.STANDBY_CLOCK -> StandBySettingsActivity::class.java
            }
            views.setOnClickPendingIntent(
                R.id.stack_card_slot,
                WidgetActionReceiver.activityPendingIntent(context, openCls, 740 + appWidgetId)
            )

            // Update right-edge indicator dots for the active card count (1..7)
            val dotIds = intArrayOf(
                R.id.stack_dot_0,
                R.id.stack_dot_1,
                R.id.stack_dot_2,
                R.id.stack_dot_3,
                R.id.stack_dot_4,
                R.id.stack_dot_5,
                R.id.stack_dot_6
            )
            for (i in dotIds.indices) {
                if (i >= cards.size) {
                    views.setViewVisibility(dotIds[i], View.GONE)
                } else {
                    views.setViewVisibility(dotIds[i], View.VISIBLE)
                    views.setImageViewResource(
                        dotIds[i],
                        if (i == activeIdx) R.drawable.bg_widget_dot_active else R.drawable.bg_widget_dot_inactive
                    )
                    if (i == activeIdx) {
                        views.setInt(dotIds[i], "setColorFilter", accentInt)
                    } else {
                        views.setInt(dotIds[i], "setColorFilter", Color.parseColor("#3F484A"))
                    }
                }
            }

            views.setTextColor(R.id.stack_next_btn, accentInt)
            views.setOnClickPendingIntent(R.id.stack_prev_btn, flipIntent(context, ACTION_SHOW_PREV, appWidgetId, 800 + appWidgetId))
            views.setOnClickPendingIntent(R.id.stack_next_btn, flipIntent(context, ACTION_SHOW_NEXT, appWidgetId, 900 + appWidgetId))

            manager.updateAppWidget(appWidgetId, views)
        }

        private fun flipIntent(context: Context, action: String, appWidgetId: Int, reqCode: Int): PendingIntent {
            val intent = Intent(context, SmartStackWidgetProvider::class.java).apply {
                this.action = action
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            }
            return PendingIntent.getBroadcast(
                context,
                reqCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
