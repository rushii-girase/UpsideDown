package app.upsidedown.rotation.widgets

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import android.os.Build
import androidx.core.content.ContextCompat

enum class StackCardType(val label: String) {
    ROTATION("Rotation"),
    BATTERY("Battery"),
    DATA("Data"),
    STANDBY("StandBy"),
    STANDBY_CLOCK("Clock + StandBy"),
    DATA_7DAY("7-Day Data"),
    BATTERY_SPARKLINE("Sparkline");

    companion object {
        val DEFAULT_ORDER = listOf(ROTATION, BATTERY, DATA, STANDBY)
    }
}

data class FocusWidgetState(
    val totalSeconds: Int = 25 * 60,
    val remainingSeconds: Int = 25 * 60,
    val isRunning: Boolean = false,
    val endTimeMs: Long = 0L
)

enum class WidgetAccent(val label: String, val hex: String) {
    DYNAMIC("Dynamic", "#D0BCFF"),
    TEAL("Teal", "#8DD2DC"),
    AMBER("Amber", "#F4B942"),
    ICE("Ice", "#7CC6FE"),
    SAGE("Sage", "#8CD790"),
    CORAL("Coral", "#E07A5F"),
    SIGNAL("Signal", "#FF4D2D"),
    LAVENDER("Lavender", "#D0BCFF"),
    MINT("Mint", "#B8F2E6"),
    WHITE("White", "#E0E3E3");

    fun resolveColor(context: Context): Int =
        if (this == DYNAMIC && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.getColor(context, android.R.color.system_accent1_200)
        } else {
            Color.parseColor(hex)
        }

    companion object {
        fun fromNameOrDefault(name: String?): WidgetAccent =
            values().firstOrNull { it.name == name } ?: TEAL
    }
}

enum class WidgetSurface(val label: String) {
    DARK("Dark"),
    ELEVATED("Card"),
    OLED("OLED");

    companion object {
        fun fromNameOrDefault(name: String?): WidgetSurface =
            values().firstOrNull { it.name == name } ?: DARK
    }
}

data class WidgetStyleConfig(
    val accent: WidgetAccent = WidgetAccent.TEAL,
    val surface: WidgetSurface = WidgetSurface.DARK,
    val stackCards: List<StackCardType> = StackCardType.DEFAULT_ORDER
)

class WidgetPreferencesStore(private val prefs: SharedPreferences) {

    fun loadGlobalStyle(): WidgetStyleConfig {
        val accent = WidgetAccent.fromNameOrDefault(prefs.getString(KEY_ACCENT, null))
        val surface = WidgetSurface.fromNameOrDefault(prefs.getString(KEY_SURFACE, null))
        val cards = decodeCards(prefs.getString(KEY_STACK_CARDS, null))
        return WidgetStyleConfig(accent, surface, cards)
    }

    fun saveGlobalStyle(config: WidgetStyleConfig) {
        val safeCards = config.stackCards.ifEmpty { listOf(StackCardType.ROTATION) }
        prefs.edit()
            .putString(KEY_ACCENT, config.accent.name)
            .putString(KEY_SURFACE, config.surface.name)
            .putString(KEY_STACK_CARDS, safeCards.joinToString(",") { it.name })
            .apply()
    }

    fun loadStackCards(appWidgetId: Int): List<StackCardType> {
        val raw = prefs.getString("stack_cards_$appWidgetId", null)
        return if (raw != null) decodeCards(raw) else loadGlobalStyle().stackCards
    }

    fun saveStackCards(appWidgetId: Int, cards: List<StackCardType>) {
        val safe = cards.ifEmpty { listOf(StackCardType.ROTATION) }
        prefs.edit().putString("stack_cards_$appWidgetId", safe.joinToString(",") { it.name }).apply()
    }

    fun loadStackIndex(appWidgetId: Int): Int = prefs.getInt("stack_idx_$appWidgetId", 0)

    fun saveStackIndex(appWidgetId: Int, index: Int) {
        prefs.edit().putInt("stack_idx_$appWidgetId", index).apply()
    }

    fun removeStack(appWidgetId: Int) {
        prefs.edit()
            .remove("stack_idx_$appWidgetId")
            .remove("stack_cards_$appWidgetId")
            .apply()
    }

    fun loadFocusState(): FocusWidgetState = FocusWidgetState(
        totalSeconds = prefs.getInt(KEY_FOCUS_TOTAL, 25 * 60).coerceAtLeast(60),
        remainingSeconds = prefs.getInt(KEY_FOCUS_REMAINING, 25 * 60).coerceAtLeast(0),
        isRunning = prefs.getBoolean(KEY_FOCUS_RUNNING, false),
        endTimeMs = prefs.getLong(KEY_FOCUS_END_MS, 0L)
    )

    fun saveFocusState(state: FocusWidgetState) {
        prefs.edit()
            .putInt(KEY_FOCUS_TOTAL, state.totalSeconds)
            .putInt(KEY_FOCUS_REMAINING, state.remainingSeconds)
            .putBoolean(KEY_FOCUS_RUNNING, state.isRunning)
            .putLong(KEY_FOCUS_END_MS, state.endTimeMs)
            .apply()
    }

    private fun decodeCards(raw: String?): List<StackCardType> {
        if (raw.isNullOrBlank()) return StackCardType.DEFAULT_ORDER
        val parsed = raw.split(",").mapNotNull { token ->
            StackCardType.values().firstOrNull { it.name == token.trim() }
        }
        return parsed.ifEmpty { StackCardType.DEFAULT_ORDER }
    }

    companion object {
        const val PREFS_NAME = "widget_preferences"
        private const val KEY_ACCENT = "global_accent"
        private const val KEY_SURFACE = "global_surface"
        private const val KEY_STACK_CARDS = "global_stack_cards"
        private const val KEY_FOCUS_TOTAL = "focus_total_sec"
        private const val KEY_FOCUS_REMAINING = "focus_remaining_sec"
        private const val KEY_FOCUS_RUNNING = "focus_running"
        private const val KEY_FOCUS_END_MS = "focus_end_ms"
    }
}
