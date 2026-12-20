package app.upsidedown.rotation.network

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import app.upsidedown.rotation.R
import app.upsidedown.rotation.theme.AppThemeManager
import app.upsidedown.rotation.theme.InstrumentDialogHelper
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors

class HotspotAppUsageActivity : AppCompatActivity() {

    private lateinit var db: NetworkLogDatabase
    private lateinit var repo: NetworkStatsRepository
    private val executor = Executors.newSingleThreadExecutor()

    private lateinit var tabHotspot: TextView
    private lateinit var tabApps: TextView
    private lateinit var hotspotContainer: LinearLayout
    private lateinit var appsContainer: LinearLayout

    private lateinit var hotspotCount: TextView
    private lateinit var hotspotTime: TextView
    private lateinit var hotspotData: TextView
    private lateinit var hotspotList: LinearLayout

    private lateinit var sortTotal: TextView
    private lateinit var sortMobile: TextView
    private lateinit var sortWifi: TextView
    private lateinit var allAppsList: LinearLayout

    private var activeTab = TAB_HOTSPOT
    private var activeSort = SORT_TOTAL
    private var cachedApps: List<AppUsageItem> = emptyList()
    private val timeFmt = SimpleDateFormat("MMM d, h:mm a", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        app.upsidedown.rotation.theme.AppThemeManager.apply(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hotspot_app_usage)
        app.upsidedown.rotation.theme.AppThemeManager.applyChrome(this)

        db = NetworkLogDatabase(this)
        repo = NetworkStatsRepository(this)

        findViewById<MaterialButton>(R.id.detail_back_button).setOnClickListener { finish() }
        tabHotspot = findViewById(R.id.tab_hotspot_sessions)
        tabApps = findViewById(R.id.tab_all_apps)
        hotspotContainer = findViewById(R.id.hotspot_tab_content)
        appsContainer = findViewById(R.id.apps_tab_content)

        hotspotCount = findViewById(R.id.hotspot_stat_count)
        hotspotTime = findViewById(R.id.hotspot_stat_time)
        hotspotData = findViewById(R.id.hotspot_stat_data)
        hotspotList = findViewById(R.id.hotspot_sessions_list)

        sortTotal = findViewById(R.id.sort_apps_total)
        sortMobile = findViewById(R.id.sort_apps_mobile)
        sortWifi = findViewById(R.id.sort_apps_wifi)
        allAppsList = findViewById(R.id.all_apps_list)

        activeTab = intent.getIntExtra(EXTRA_INITIAL_TAB, TAB_HOTSPOT)

        tabHotspot.setOnClickListener { switchTab(TAB_HOTSPOT) }
        tabApps.setOnClickListener { switchTab(TAB_APPS) }

        sortTotal.setOnClickListener { setAppSort(SORT_TOTAL) }
        sortMobile.setOnClickListener { setAppSort(SORT_MOBILE) }
        sortWifi.setOnClickListener { setAppSort(SORT_WIFI) }

        switchTab(activeTab)
        setAppSort(SORT_TOTAL)
        loadData()
    }

    override fun onDestroy() {
        executor.shutdown()
        super.onDestroy()
    }

    private fun switchTab(tab: Int) {
        activeTab = tab
        val isHotspot = tab == TAB_HOTSPOT
        hotspotContainer.visibility = if (isHotspot) View.VISIBLE else View.GONE
        appsContainer.visibility = if (isHotspot) View.GONE else View.VISIBLE
        stylePill(tabHotspot, isHotspot)
        stylePill(tabApps, !isHotspot)
    }

    private fun setAppSort(sort: Int) {
        activeSort = sort
        stylePill(sortTotal, sort == SORT_TOTAL)
        stylePill(sortMobile, sort == SORT_MOBILE)
        stylePill(sortWifi, sort == SORT_WIFI)
        renderAppsList()
    }

    private fun stylePill(view: TextView, selected: Boolean) {
        val density = resources.displayMetrics.density
        val radius = AppThemeManager.resolveDimenPx(this, R.attr.udButtonCornerRadius, 8f)
            .coerceAtMost(8f * density)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        val selectedText = AppThemeManager.resolveColor(this, R.attr.udOnAccent)
        val idleText = AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val accentBg = AppThemeManager.resolveColor(this, R.attr.udAccent)
        if (monoFont != null) view.setTypeface(monoFont, Typeface.BOLD)
        view.setTextColor(if (selected) selectedText else idleText)
        view.background = if (selected) {
            GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = radius
                setColor(accentBg)
            }
        } else {
            null
        }
    }

    private fun loadData() {
        val now = System.currentTimeMillis()
        val start = now - 30L * 24L * 60L * 60L * 1000L
        executor.execute {
            val sessions = db.queryHotspotSessions()
            val summary = NetworkAnalyticsPolicy.computeHotspotSummary(sessions)
            val apps = if (repo.hasUsageAccess()) repo.queryPerAppUsage(start, now) else emptyList()
            runOnUiThread {
                hotspotCount.text = summary.sessionCount.toString()
                hotspotTime.text = NetworkFormatPolicy.formatDuration(summary.totalDurationMs)
                hotspotData.text = NetworkFormatPolicy.formatBytes(summary.totalBytes)
                renderHotspotList(sessions)
                cachedApps = apps
                renderAppsList()
            }
        }
    }

    private fun renderHotspotList(sessions: List<HotspotSession>) {
        hotspotList.removeAllViews()
        val density = resources.displayMetrics.density
        val cardRadius = AppThemeManager.resolveDimenPx(this, R.attr.udCardCornerRadius, 10f)
        val accentColor = AppThemeManager.resolveColor(this, R.attr.udAccent)
        val dangerColor = AppThemeManager.resolveColor(this, R.attr.udDanger)
        val inkColor = AppThemeManager.resolveColor(this, R.attr.udInk)
        val mutedColor = AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val cardBgColor = AppThemeManager.resolveColor(this, R.attr.udCardSurface)
        val outlineColor = AppThemeManager.resolveColor(this, R.attr.udOutline)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        val bodyFont = AppThemeManager.resolveFont(this, R.attr.udFontBody)

        if (sessions.isEmpty()) {
            hotspotList.addView(TextView(this).apply {
                text = "No hotspot sessions recorded yet. Enable Usage logging in Network & data to track hotspot sessions automatically."
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                if (bodyFont != null) typeface = bodyFont
                setPadding(0, (16 * density).toInt(), 0, (16 * density).toInt())
            })
            return
        }

        for (session in sessions) {
            val card = MaterialCardView(this).apply {
                radius = cardRadius
                cardElevation = 0f
                setCardBackgroundColor(cardBgColor)
                strokeColor = outlineColor
                strokeWidth = (1f * density).toInt().coerceAtLeast(1)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (10 * density).toInt() }
            }
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = (14 * density).toInt()
                setPadding(p, p, p, p)
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val tagView = TextView(this).apply {
                text = if (session.deviceTag.isNotBlank()) session.deviceTag else "+ Tag device"
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
                setPadding((10 * density).toInt(), (4 * density).toInt(), (10 * density).toInt(), (4 * density).toInt())
                background = ContextCompat.getDrawable(this@HotspotAppUsageActivity, R.drawable.bg_status_pill)
                setOnClickListener { promptRenameTag(session) }
            }
            val spacer = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
            }
            val bytesView = TextView(this).apply {
                text = NetworkFormatPolicy.formatBytes(session.bytesUsed)
                setTextColor(inkColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
                fontFeatureSettings = "tnum"
            }
            top.addView(tagView)
            top.addView(spacer)
            top.addView(bytesView)

            val endStr = session.endMs?.let { timeFmt.format(Date(it)) } ?: "Ongoing"
            val meta = TextView(this).apply {
                text = "${timeFmt.format(Date(session.startMs))} → $endStr · ${NetworkFormatPolicy.formatDuration(session.durationMs)}"
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
                if (monoFont != null) typeface = monoFont
                fontFeatureSettings = "tnum"
                setPadding(0, (8 * density).toInt(), 0, (4 * density).toInt())
            }

            val actions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            val renameBtn = TextView(this).apply {
                text = "Rename tag"
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                if (monoFont != null) typeface = monoFont
                setPadding(0, (4 * density).toInt(), (16 * density).toInt(), 0)
                setOnClickListener { promptRenameTag(session) }
            }
            val deleteBtn = TextView(this).apply {
                text = "Delete"
                setTextColor(dangerColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                if (monoFont != null) typeface = monoFont
                setPadding(0, (4 * density).toInt(), 0, 0)
                setOnClickListener {
                    executor.execute {
                        db.deleteSession(session.id)
                        runOnUiThread { loadData() }
                    }
                }
            }
            actions.addView(renameBtn)
            actions.addView(deleteBtn)

            inner.addView(top)
            inner.addView(meta)
            inner.addView(actions)
            card.addView(inner)
            hotspotList.addView(card)
        }
    }

    private fun promptRenameTag(session: HotspotSession) {
        val input = EditText(this).apply {
            setText(session.deviceTag)
            hint = "e.g. Laptop, Friend's phone"
        }
        InstrumentDialogHelper.builder(this)
            .setTitle("Tag hotspot session")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val newTag = input.text?.toString()?.trim().orEmpty()
                executor.execute {
                    db.updateSessionTag(session.id, newTag)
                    runOnUiThread { loadData() }
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderAppsList() {
        allAppsList.removeAllViews()
        val density = resources.displayMetrics.density
        val cardRadius = AppThemeManager.resolveDimenPx(this, R.attr.udCardCornerRadius, 10f)
        val accentColor = AppThemeManager.resolveColor(this, R.attr.udAccent)
        val inkColor = AppThemeManager.resolveColor(this, R.attr.udInk)
        val mutedColor = AppThemeManager.resolveColor(this, R.attr.udInkMuted)
        val cardBgColor = AppThemeManager.resolveColor(this, R.attr.udCardSurface)
        val outlineColor = AppThemeManager.resolveColor(this, R.attr.udOutline)
        val monoFont = AppThemeManager.resolveFont(this, R.attr.udFontMono)
        val bodyFont = AppThemeManager.resolveFont(this, R.attr.udFontBody)

        if (!repo.hasUsageAccess()) {
            allAppsList.addView(TextView(this).apply {
                text = "Grant Usage Access from Network & data to view per-app Mobile & Wi-Fi usage."
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                if (bodyFont != null) typeface = bodyFont
                setPadding(0, (16 * density).toInt(), 0, 0)
            })
            return
        }
        val sorted = when (activeSort) {
            SORT_MOBILE -> cachedApps.sortedByDescending { it.mobileBytes }
            SORT_WIFI -> cachedApps.sortedByDescending { it.wifiBytes }
            else -> cachedApps.sortedByDescending { it.totalBytes }
        }
        if (sorted.isEmpty()) {
            allAppsList.addView(TextView(this).apply {
                text = "No per-app network stats available for the last 30 days."
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                if (bodyFont != null) typeface = bodyFont
                setPadding(0, (16 * density).toInt(), 0, 0)
            })
            return
        }

        for (app in sorted) {
            val card = MaterialCardView(this).apply {
                radius = cardRadius
                cardElevation = 0f
                setCardBackgroundColor(cardBgColor)
                strokeColor = outlineColor
                strokeWidth = (1f * density).toInt().coerceAtLeast(1)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * density).toInt() }
            }
            val inner = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                val p = (12 * density).toInt()
                setPadding(p, p, p, p)
            }
            val top = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val label = TextView(this).apply {
                text = app.appLabel
                setTextColor(inkColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                if (bodyFont != null) setTypeface(bodyFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
                layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            }
            val total = TextView(this).apply {
                text = NetworkFormatPolicy.formatBytes(app.totalBytes)
                setTextColor(accentColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
                fontFeatureSettings = "tnum"
                if (monoFont != null) setTypeface(monoFont, Typeface.BOLD) else typeface = Typeface.DEFAULT_BOLD
            }
            top.addView(label)
            top.addView(total)

            val sub = TextView(this).apply {
                text = "Mobile ${NetworkFormatPolicy.formatBytes(app.mobileBytes)} · Wi-Fi ${NetworkFormatPolicy.formatBytes(app.wifiBytes)}"
                setTextColor(mutedColor)
                setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f)
                if (monoFont != null) typeface = monoFont
                fontFeatureSettings = "tnum"
                setPadding(0, (3 * density).toInt(), 0, 0)
            }
            inner.addView(top)
            inner.addView(sub)
            card.addView(inner)
            allAppsList.addView(card)
        }
    }

    companion object {
        const val EXTRA_INITIAL_TAB = "initial_tab"
        const val TAB_HOTSPOT = 0
        const val TAB_APPS = 1
        private const val SORT_TOTAL = 0
        private const val SORT_MOBILE = 1
        private const val SORT_WIFI = 2
    }
}
