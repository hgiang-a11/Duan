package vn.hethong.app.ui.fragments

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.fragment.app.Fragment
import vn.hethong.app.HeThongApp
import vn.hethong.app.data.ItemType
import vn.hethong.app.data.MealType
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.engine.LeaderboardEngine
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.MainActivity
import vn.hethong.app.ui.UiHelpers
import vn.hethong.app.ui.dialogs.MetalDialogs
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.metal.MetallicEmblemView
import vn.hethong.app.ui.metal.MetallicProgressBarView
import vn.hethong.app.ui.metal.MetallicProgressRingView
import vn.hethong.app.ui.theme.MetalPalette

class OverviewFragment : Fragment() {

    private lateinit var content: LinearLayout

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        val scroll = ScrollView(requireContext()).apply { isVerticalScrollBarEnabled = false }
        content = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            val hp = MetalPalette.dpi(requireContext(), 14f)
            setPadding(hp, MetalPalette.dpi(requireContext(), 6f), hp, MetalPalette.dpi(requireContext(), 96f))
        }
        scroll.addView(content, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return scroll
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    fun refresh() {
        if (!::content.isInitialized || !isAdded) return
        val ctx = requireContext()
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        val tpl = ScheduleCatalog.dayTemplateFor(now.date.dayOfWeek)
        val (inLevelXp, neededXp, lvl) = SystemEngine.xpProgressInLevel(state.xp)
        val rankLetter = SystemEngine.rankLetterFromLevel(lvl)
        val pct = (inLevelXp.toFloat() / neededXp.toFloat()).coerceIn(0f, 1f)

        content.removeAllViews()

        // 1. HERO 3D TILT-REACTIVE TITANIUM PLAQUE
        val (heroCard, heroInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.BRASS, padDp = 16f, cornerDp = 20f, tilt = true)
        val topMeta = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val dayLabel = if (rec.dayOfCycle in 1..21) "NGÀY ${rec.dayOfCycle}/21" else "NGÀY ${rec.dayOfCycle} (LƯỢT ${state.cycleNumber})"
        topMeta.addView(UiHelpers.text(ctx, "$dayLabel  ·  ${TimeUtils.vnDayOfWeekName(now.date)} ${TimeUtils.formatShort(now.date)}", 11.5f, MetalPalette.BRASS_BRIGHT, bold = true), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        topMeta.addView(UiHelpers.text(ctx, TimeUtils.formatTime(now.time), 12f, MetalPalette.TEXT_SECONDARY, bold = true))
        heroInner.addView(topMeta)

        if (state.titleUnlocked.isNotEmpty()) {
            heroInner.addView(UiHelpers.text(ctx, "DANH HIỆU: ${state.titleUnlocked.uppercase()}", 10.5f, MetalPalette.BRASS_MID, bold = true), UiHelpers.lpMatchWrap(2f, 0f, ctx))
        }

        val heroBody = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, MetalPalette.dpi(ctx, 12f), 0, MetalPalette.dpi(ctx, 6f))
        }
        val ring = MetallicProgressRingView(ctx).apply {
            progress = pct
            centerTitle = rankLetter
            centerSubtitle = "CẤP $lvl"
            accentColor = MetalPalette.BRASS_MID
            accentBright = MetalPalette.BRASS_BRIGHT
            accentDark = MetalPalette.BRASS_DARK
        }
        heroBody.addView(ring, LinearLayout.LayoutParams(MetalPalette.dpi(ctx, 122f), MetalPalette.dpi(ctx, 122f)))

        val heroStats = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(MetalPalette.dpi(ctx, 16f), 0, 0, 0)
        }
        heroStats.addView(UiHelpers.text(ctx, "KINH NGHIỆM", 10.5f, MetalPalette.TEXT_MUTED, bold = true))
        heroStats.addView(UiHelpers.text(ctx, "${TimeUtils.formatDotNumber(state.xp)} XP", 26f, MetalPalette.TEXT_PRIMARY, condensed = true))
        heroStats.addView(UiHelpers.text(ctx, "Lên cấp ${lvl + 1}: $inLevelXp / $neededXp XP  ·  Hôm nay ${TimeUtils.formatSigned(rec.xpEarnedToday)}", 11.5f, MetalPalette.TEXT_SECONDARY))

        val miniRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; setPadding(0, MetalPalette.dpi(ctx, 10f), 0, 0) }
        val badgeH = UiHelpers.badge(ctx, "Hoàn hảo: ${state.perfectStreak}", MetalPalette.PATINA_SAGE, MetalPalette.PATINA_SAGE_DARK, MetalPalette.PATINA_SAGE)
        val badgeE = UiHelpers.badge(ctx, "Chuỗi lỗi: ${state.errorStreak}", if (state.errorStreak > 0) MetalPalette.OXIDE_CRIMSON else MetalPalette.TEXT_MUTED, if (state.errorStreak > 0) MetalPalette.OXIDE_CRIMSON_DARK else MetalPalette.WELL_DARK, if (state.errorStreak > 0) MetalPalette.OXIDE_CRIMSON else MetalPalette.STEEL_HAIRLINE)
        miniRow.addView(badgeH, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
        miniRow.addView(badgeE)
        heroStats.addView(miniRow)
        heroBody.addView(heroStats, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        heroInner.addView(heroBody)

        // Subtle rank shield strip
        val shieldRow = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, MetalPalette.dpi(ctx, 6f), 0, 0)
        }
        val shield = MetallicEmblemView(ctx).apply {
            emblemText = rankLetter
            isGoldTier = lvl >= 5
        }
        shieldRow.addView(shield, LinearLayout.LayoutParams(MetalPalette.dpi(ctx, 32f), MetalPalette.dpi(ctx, 32f)))
        val pendingPen = state.penalties.count { !it.completed && !it.waived }
        val debtPen = state.penalties.count { !it.completed && !it.waived && it.isDebt }
        val penText = if (pendingPen == 0) "Không có thẻ phạt đang chờ" else "Phạt chờ: $pendingPen (Nợ: $debtPen)"
        shieldRow.addView(UiHelpers.text(ctx, "   Cấp bậc $rankLetter  ·  $penText", 11.5f, if (debtPen > 0) MetalPalette.OXIDE_CRIMSON else MetalPalette.TEXT_SECONDARY))
        heroInner.addView(shieldRow)
        content.addView(heroCard, UiHelpers.lpMatchWrap(2f, 10f, ctx))

        // 2. ALERTS (Punishment Zone, Reset Warnings, Pending Level Rewards)
        if (state.penaltyZoneActive) {
            val (zc, zi) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.OXIDE_CRIMSON, padDp = 12f, cornerDp = 14f)
            zi.addView(UiHelpers.text(ctx, "⚠ VÙNG TRỪNG PHẠT ĐANG MỞ", 12.5f, MetalPalette.OXIDE_CRIMSON, bold = true))
            zi.addView(UiHelpers.text(ctx, "${state.penaltyZoneReason}. Hoàn thành thẻ phạt + 30' học bù trước khi giải trí.", 12f, MetalPalette.TEXT_PRIMARY))
            content.addView(zc, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        }
        val warns = SystemEngine.getResetWarnings(state)
        if (warns.isNotEmpty()) {
            val (wc, wi) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.OXIDE_CRIMSON, padDp = 12f, cornerDp = 14f)
            wi.addView(UiHelpers.text(ctx, "⚠ CẢNH BÁO RESET: ${warns.joinToString(" · ")}", 12f, MetalPalette.TEXT_PRIMARY, bold = true))
            content.addView(wc, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        }
        if (state.pendingLevelRewards > 0) {
            val (rc, ri) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.BRASS, padDp = 12f, cornerDp = 14f)
            ri.addView(UiHelpers.text(ctx, "▲ Chờ chọn thưởng lên cấp (×${state.pendingLevelRewards})", 12.5f, MetalPalette.BRASS_BRIGHT, bold = true))
            ri.addView(UiHelpers.text(ctx, "Chạm sang mục Kho thẻ để chọn 1 thẻ thưởng.", 12f, MetalPalette.TEXT_SECONDARY))
            rc.setOnClickListener { (activity as? MainActivity)?.switchTab(3) }
            content.addView(rc, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        }
        if (rec.sickMode) {
            val (sc, si) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.SLATE_BRONZE, padDp = 12f, cornerDp = 14f)
            si.addView(UiHelpers.text(ctx, "Chế độ Ốm: ${rec.sickNote} · Giữ ăn 80% calo và nghỉ ngơi.", 12f, MetalPalette.TEXT_PRIMARY))
            content.addView(sc, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        }

        // 3. PRIMARY DAILY ACTIONS
        val actRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val openBtn = UiHelpers.button(ctx, if (rec.openedAtMin == null) "MỞ HỆ THỐNG" else "ĐÃ MỞ ${TimeUtils.formatTimeMinutes(rec.openedAtMin!!)}", MetallicButton.Style.STEEL) {
            val (_, skipped) = SystemEngine.openDay(state, now)
            LeaderboardEngine.computeUpToNow(state.leaderboard, state.xp, nowSnap = now)
            HeThongApp.repo.save()
            val msg = if (skipped.isEmpty()) "Đã mở Ngày ${rec.dayOfCycle}/21 và đồng bộ Bảng xếp hạng."
            else "Đã mở Ngày ${rec.dayOfCycle}/21.\nBỏ qua do đã qua giờ: ${skipped.joinToString(", ")}.\nĐã đồng bộ Bảng xếp hạng."
            MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Mở ngày", msg)
            refresh()
        }
        val eodBtn = UiHelpers.button(ctx, if (rec.eodCompleted) "ĐÃ TỔNG KẾT" else "TỔNG KẾT NGÀY", MetallicButton.Style.BRASS_PRIMARY) {
            MetalDialogs.triggerEndOfDayFlow(ctx) { refresh() }
        }
        actRow.addView(openBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 8f) })
        actRow.addView(eodBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(actRow, UiHelpers.lpMatchWrap(2f, 8f, ctx))

        // 4. THREE MACHINED STAT DIALS
        content.addView(UiHelpers.sectionHeader(ctx, "Chỉ số nhân vật", "Cân ${TimeUtils.formatWeight(state.currentWeightKg)} kg"))
        val statRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val stats = listOf(
            Triple("THỂ LỰC", state.strength, "+${rec.strEarnedToday} hôm nay"),
            Triple("TRÍ TUỆ", state.intelligence, "Chuỗi đúng ${state.correctStreak}"),
            Triple("KỶ LUẬT", state.discipline, "Ngày hoàn hảo")
        )
        stats.forEachIndexed { idx, (label, value, sub) ->
            val (sc, si) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 12f, cornerDp = 14f, tilt = true)
            si.gravity = Gravity.CENTER_HORIZONTAL
            si.addView(UiHelpers.text(ctx, label, 10f, MetalPalette.TEXT_MUTED, bold = true).apply { gravity = Gravity.CENTER; letterSpacing = 0.12f })
            si.addView(UiHelpers.text(ctx, value.toString(), 28f, MetalPalette.CHROME_WHITE, condensed = true).apply { gravity = Gravity.CENTER })
            si.addView(UiHelpers.text(ctx, sub, 10.5f, MetalPalette.TEXT_SECONDARY).apply { gravity = Gravity.CENTER })
            statRow.addView(sc, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (idx < 2) marginEnd = MetalPalette.dpi(ctx, 8f)
            })
        }
        content.addView(statRow, UiHelpers.lpMatchWrap(0f, 6f, ctx))

        // 5. CALORIE & 5 MEALS QUICK STRIP
        val effTarget = SystemEngine.effectiveDailyCalorieTarget(state, rec, now.date)
        val req80 = (effTarget * 0.8).toInt()
        val calPct = if (effTarget > 0) (rec.totalCalories.toFloat() / effTarget.toFloat()).coerceIn(0f, 1f) else 0f
        content.addView(UiHelpers.sectionHeader(ctx, "Năng lượng hôm nay", if (state.noCalorieCountingMode) "Không đếm số" else "${TimeUtils.formatDotNumber(rec.totalCalories)} / ${TimeUtils.formatDotNumber(effTarget)} kcal"))
        val (calCard, calInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 14f, cornerDp = 16f)
        if (!state.noCalorieCountingMode) {
            val bar = MetallicProgressBarView(ctx).apply {
                progress = calPct
                if (rec.totalCalories >= req80) {
                    fillBright = Color.parseColor("#92D6AE")
                    fillMid = MetalPalette.PATINA_SAGE
                    fillDark = MetalPalette.PATINA_SAGE_DARK
                }
            }
            calInner.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MetalPalette.dpi(ctx, 10f)))
            calInner.addView(UiHelpers.text(ctx, "Mức tối thiểu 80%: ${TimeUtils.formatDotNumber(req80)} kcal  ·  Chạm từng bữa để check nhanh", 11.5f, MetalPalette.TEXT_MUTED), UiHelpers.lpMatchWrap(6f, 10f, ctx))
        }
        val mealRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        MealType.values().forEachIndexed { i, m ->
            val done = rec.meals.containsKey(m.id)
            val skipped = rec.skippedKeys.contains(m.id)
            val labelShort = when (m) {
                MealType.SANG -> "Sáng"
                MealType.TRUA -> "Trưa"
                MealType.PHU_1 -> "P1"
                MealType.TOI -> "Tối"
                MealType.PHU_2 -> "P2"
            }
            val b = UiHelpers.button(
                ctx,
                (if (done) "✓ " else if (skipped) "⏭ " else "") + labelShort,
                if (done) MetallicButton.Style.SAGE else MetallicButton.Style.GHOST
            ) {
                MetalDialogs.showMealDialog(ctx, m) { reply ->
                    MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Check bữa", reply)
                    refresh()
                }
            }
            b.textSize = 11f
            b.setPadding(MetalPalette.dpi(ctx, 4f), MetalPalette.dpi(ctx, 8f), MetalPalette.dpi(ctx, 4f), MetalPalette.dpi(ctx, 8f))
            mealRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i < 4) marginEnd = MetalPalette.dpi(ctx, 4f)
            })
        }
        calInner.addView(mealRow)
        content.addView(calCard, UiHelpers.lpMatchWrap(0f, 6f, ctx))

        // 6. TODAY'S ANCHOR & INVENTORY SNAPSHOT
        content.addView(UiHelpers.sectionHeader(ctx, "Hôm nay", tpl.commuteNote))
        val (todayCard, todayInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 14f, cornerDp = 16f)
        todayInner.addView(UiHelpers.text(ctx, "Học chính: ${rec.deadlineOverrideSubject ?: tpl.mainSubject} (${TimeUtils.formatTimeMinutes(tpl.mainStudyStartMin)})", 13f, MetalPalette.TEXT_PRIMARY, bold = true))
        todayInner.addView(UiHelpers.text(ctx, "Vận động gợi ý: ${tpl.workoutSuggestion}", 12.5f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(2f, 8f, ctx))
        val invSummary = ItemType.values().filter { state.getItemCount(it) > 0 }.joinToString("  ·  ") { "${it.title.replace("Thẻ ", "")} ×${state.getItemCount(it)}" }.ifEmpty { "Trống" }
        todayInner.addView(UiHelpers.divider(ctx, 2f, 6f))
        todayInner.addView(UiHelpers.text(ctx, "Vật phẩm: $invSummary", 12f, MetalPalette.BRASS_MID))
        content.addView(todayCard, UiHelpers.lpMatchWrap(0f, 6f, ctx))

        // Quick jump to Missions / Command
        val quickRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        quickRow.addView(UiHelpers.button(ctx, "Xem nhiệm vụ", MetallicButton.Style.STEEL) {
            (activity as? MainActivity)?.switchTab(1)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 8f) })
        quickRow.addView(UiHelpers.button(ctx, "Gõ lệnh", MetallicButton.Style.GHOST) {
            MetalDialogs.showCommandConsole(ctx) { refresh() }
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(quickRow, UiHelpers.lpMatchWrap(6f, 0f, ctx))
    }
}
