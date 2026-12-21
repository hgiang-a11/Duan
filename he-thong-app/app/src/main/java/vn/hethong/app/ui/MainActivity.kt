package vn.hethong.app.ui

import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.fragment.app.Fragment
import vn.hethong.app.HeThongApp
import vn.hethong.app.ui.dialogs.MetalDialogs
import vn.hethong.app.ui.fragments.FuelTrainFragment
import vn.hethong.app.ui.fragments.LeaderboardFragment
import vn.hethong.app.ui.fragments.MissionsFragment
import vn.hethong.app.ui.fragments.OverviewFragment
import vn.hethong.app.ui.fragments.VaultFragment
import vn.hethong.app.ui.metal.BrushedMetalBackgroundView
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.theme.MetalPalette

class MainActivity : AppCompatActivity() {

    private lateinit var fragmentContainer: FrameLayout
    private val tabLabels = mutableListOf<TextView>()
    private val tabBars = mutableListOf<View>()
    private var currentIndex = 0
    private val handler = Handler(Looper.getMainLooper())

    private val overviewFragment = OverviewFragment()
    private val missionsFragment = MissionsFragment()
    private val fuelTrainFragment = FuelTrainFragment()
    private val vaultFragment = VaultFragment()
    private val leaderboardFragment = LeaderboardFragment()

    private val tickRunnable = object : Runnable {
        override fun run() {
            missionsFragment.tickTimers()
            fuelTrainFragment.tickTimers()
            vaultFragment.tickTimers()
            leaderboardFragment.tickTimers()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Root frame: full-bleed obsidian brushed metal backdrop + foreground layout
        val root = FrameLayout(this)
        root.addView(
            BrushedMetalBackgroundView(this),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        )

        val column = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Top Machined Header Bar
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val hp = MetalPalette.dpi(this@MainActivity, 14f)
            setPadding(hp, MetalPalette.dpi(this@MainActivity, 12f), hp, MetalPalette.dpi(this@MainActivity, 8f))
        }
        val titleCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val appTitle = TextView(this).apply {
            text = "HỆ THỐNG"
            textSize = 18.5f
            typeface = MetalPalette.FONT_CONDENSED_BOLD
            letterSpacing = 0.22f
            setTextColor(MetalPalette.CHROME_WHITE)
            post {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat().coerceAtLeast(24f),
                    intArrayOf(Color.WHITE, MetalPalette.TITANIUM_BRIGHT, MetalPalette.TITANIUM_MID),
                    null, Shader.TileMode.CLAMP
                )
                invalidate()
            }
        }
        val appSub = UiHelpers.text(this, "ANODIZED CHRONOGRAPH · LƯỢT ${HeThongApp.repo.state.cycleNumber}", 9.5f, MetalPalette.BRASS_MID, bold = true).apply {
            letterSpacing = 0.14f
        }
        titleCol.addView(appTitle)
        titleCol.addView(appSub)
        header.addView(titleCol, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))

        val cmdBtn = UiHelpers.button(this, "⌘ Lệnh", MetallicButton.Style.GHOST) {
            MetalDialogs.showCommandConsole(this) { refreshCurrent() }
        }
        cmdBtn.textSize = 11.5f
        cmdBtn.setPadding(MetalPalette.dpi(this, 10f), MetalPalette.dpi(this, 7f), MetalPalette.dpi(this, 10f), MetalPalette.dpi(this, 7f))
        header.addView(cmdBtn, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            marginEnd = MetalPalette.dpi(this@MainActivity, 6f)
        })

        val setBtn = UiHelpers.button(this, "⚙", MetallicButton.Style.STEEL) {
            MetalDialogs.showSettingsAndLogs(this) { refreshCurrent() }
        }
        setBtn.textSize = 14f
        setBtn.setPadding(MetalPalette.dpi(this, 11f), MetalPalette.dpi(this, 6f), MetalPalette.dpi(this, 11f), MetalPalette.dpi(this, 6f))
        header.addView(setBtn)

        column.addView(header)
        column.addView(UiHelpers.divider(this, 0f, 2f))

        // Main Fragment Host
        fragmentContainer = FrameLayout(this).apply { id = View.generateViewId() }
        column.addView(fragmentContainer, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        root.addView(column, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))

        // Floating Machined Titanium Bottom Dock Bar
        val dockWrap = FrameLayout(this).apply {
            val hp = MetalPalette.dpi(this@MainActivity, 10f)
            setPadding(hp, 0, hp, MetalPalette.dpi(this@MainActivity, 10f))
        }
        val (dockCard, dockInner) = UiHelpers.makeCard(this, MetallicCardLayout.Finish.TITANIUM, padDp = 4f, cornerDp = 18f)
        dockInner.orientation = LinearLayout.HORIZONTAL
        val tabs = listOf(
            "◈" to "Tổng quan",
            "☑" to "Nhiệm vụ",
            "◉" to "Ăn & Tập",
            "◆" to "Kho thẻ",
            "▤" to "BXH"
        )
        tabs.forEachIndexed { idx, (icon, label) ->
            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                val vp = MetalPalette.dpi(this@MainActivity, 8f)
                setPadding(0, vp, 0, vp)
                isClickable = true
                setOnClickListener { switchTab(idx) }
            }
            val bar = View(this).apply {
                layoutParams = LinearLayout.LayoutParams(MetalPalette.dpi(this@MainActivity, 20f), MetalPalette.dpi(this@MainActivity, 2f)).apply {
                    bottomMargin = MetalPalette.dpi(this@MainActivity, 4f)
                }
                setBackgroundColor(Color.TRANSPARENT)
            }
            val tv = TextView(this).apply {
                text = "$icon\n$label"
                gravity = Gravity.CENTER
                textSize = 10.2f
                typeface = MetalPalette.FONT_BOLD
                setLineSpacing(MetalPalette.dp(this@MainActivity, 1.5f), 1f)
            }
            tab.addView(bar)
            tab.addView(tv)
            tabBars.add(bar)
            tabLabels.add(tv)
            dockInner.addView(tab, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        dockWrap.addView(dockCard, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(dockWrap, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM))

        setContentView(root)
        switchTab(0)

        if (!HeThongApp.repo.state.onboardingCompleted) {
            MetalDialogs.showOnboardingDialog(this) { refreshCurrent() }
        }
    }

    override fun onResume() {
        super.onResume()
        HeThongApp.lightEngine.start()
        handler.post(tickRunnable)
    }

    override fun onPause() {
        handler.removeCallbacks(tickRunnable)
        HeThongApp.lightEngine.stop()
        super.onPause()
    }

    fun switchTab(index: Int) {
        currentIndex = index
        val frag: Fragment = when (index) {
            0 -> overviewFragment
            1 -> missionsFragment
            2 -> fuelTrainFragment
            3 -> vaultFragment
            else -> leaderboardFragment
        }
        supportFragmentManager.beginTransaction()
            .replace(fragmentContainer.id, frag)
            .commitAllowingStateLoss()

        tabLabels.forEachIndexed { i, tv ->
            val active = i == index
            tv.setTextColor(if (active) MetalPalette.BRASS_BRIGHT else MetalPalette.TEXT_MUTED)
            tabBars[i].setBackgroundColor(if (active) MetalPalette.BRASS_MID else Color.TRANSPARENT)
        }
    }

    private fun refreshCurrent() {
        when (currentIndex) {
            0 -> overviewFragment.refresh()
            1 -> missionsFragment.refresh()
            2 -> fuelTrainFragment.refresh()
            3 -> vaultFragment.refresh()
            4 -> leaderboardFragment.refresh()
        }
    }
}
