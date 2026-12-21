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
import vn.hethong.app.engine.LeaderboardEngine
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.UiHelpers
import vn.hethong.app.ui.dialogs.MetalDialogs
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.theme.MetalPalette

class LeaderboardFragment : Fragment() {

    private lateinit var content: LinearLayout
    private var shiftClockTv: TextView? = null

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
        // Per bangxephang.txt mục 2: compute shifts ONLY when viewing leaderboard!
        syncAndRefresh()
    }

    fun syncAndRefresh() {
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        LeaderboardEngine.computeUpToNow(state.leaderboard, state.xp, nowSnap = now)
        HeThongApp.repo.save()
        refresh()
    }

    fun tickTimers() {
        if (!isAdded) return
        val now = TimeUtils.nowVn()
        val shift = TimeUtils.currentRunningShift(now.time)
        val endHour = shift * 3
        val endMin = endHour * 60
        val curMin = now.hour * 60 + now.minute
        val remMin = (endMin - curMin).coerceAtLeast(0)
        shiftClockTv?.text = "Ca $shift (${TimeUtils.shiftHourRange(shift)}) đang chạy · còn ${remMin / 60}h${String.format("%02d", remMin % 60)}p"
    }

    fun refresh() {
        if (!::content.isInitialized || !isAdded) return
        val ctx = requireContext()
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        val rows = LeaderboardEngine.buildRankedRows(state.leaderboard, state.xp, now, rec.xpEarnedToday)

        shiftClockTv = null
        content.removeAllViews()

        content.addView(UiHelpers.sectionHeader(ctx, "Bảng xếp hạng · Mùa giải ${state.leaderboard.season}", "8 người chơi ảo"))

        // Shift Status Plate
        val (topCard, topInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 12f, cornerDp = 14f)
        val rowTop = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val leftInfo = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        val stv = UiHelpers.text(ctx, "Đang tính ca...", 12.5f, MetalPalette.BRASS_BRIGHT, bold = true)
        shiftClockTv = stv
        leftInfo.addView(stv)
        val rollText = if (state.leaderboard.lastRollPosition.isNotEmpty()) "Vị trí bảng số: ${state.leaderboard.lastRollPosition}" else "Chưa quay bảng số"
        leftInfo.addView(UiHelpers.text(ctx, rollText, 11f, MetalPalette.TEXT_MUTED))
        rowTop.addView(leftInfo, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        rowTop.addView(UiHelpers.button(ctx, "Cập nhật", MetallicButton.Style.STEEL) { syncAndRefresh() })
        topInner.addView(rowTop)
        content.addView(topCard, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        // Exact 5-column Machined Table (# · Người chơi · XP · Cấp · Hôm nay)
        val (tableCard, tableInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 10f, cornerDp = 16f)
        val hdr = buildTableRow(ctx, "#", "NGƯỜI CHƠI", "XP", "CẤP", "HÔM NAY", isHeader = true, isYou = false)
        tableInner.addView(hdr)
        tableInner.addView(UiHelpers.divider(ctx, 4f, 4f))

        rows.forEachIndexed { idx, r ->
            val todayStr = TimeUtils.formatSigned(r.todayPoints) + when (r.isStudyingNow) {
                true -> " 📖"
                false -> " 💤"
                null -> ""
            }
            val nameDisp = r.name + if (r.hasActiveEvent) " ★" else ""
            val rowView = buildTableRow(
                ctx,
                r.rank.toString(),
                nameDisp,
                TimeUtils.formatDotNumber(r.xp),
                "${r.level}·${r.rankLetter}",
                todayStr,
                isHeader = false,
                isYou = r.isYou
            )
            if (r.isYou) {
                rowView.setBackgroundColor(Color.argb(46, 201, 168, 106))
            } else if (idx % 2 == 1) {
                rowView.setBackgroundColor(Color.argb(18, 255, 255, 255))
            }
            if (!r.isYou && r.botId != null) {
                rowView.setOnClickListener {
                    MetalDialogs.showBotDossier(ctx, r.botId)
                }
            }
            tableInner.addView(rowView)
        }
        content.addView(tableCard, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        // Exact 1-line "Ca gần nhất" below table (bangxephang.txt mục 2)
        val (lastCard, lastInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.RECESSED_WELL, padDp = 12f, cornerDp = 14f)
        val tv = UiHelpers.text(ctx, state.leaderboard.lastShiftSummaryLine, 12.2f, MetalPalette.TEXT_PRIMARY)
        tv.setLineSpacing(MetalPalette.dp(ctx, 2.5f), 1f)
        lastInner.addView(tv)
        content.addView(lastCard, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        content.addView(UiHelpers.text(
            ctx,
            "Chạm vào bất kỳ người chơi ảo nào để xem giờ địa phương, biến cố và lý do ca gần nhất.",
            11.2f, MetalPalette.TEXT_MUTED
        ), UiHelpers.lpMatchWrap(2f, 0f, ctx))

        tickTimers()
    }

    private fun buildTableRow(
        ctx: android.content.Context,
        colRank: String,
        colName: String,
        colXp: String,
        colLevel: String,
        colToday: String,
        isHeader: Boolean,
        isYou: Boolean
    ): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            val vp = MetalPalette.dpi(ctx, if (isHeader) 6f else 10f)
            val hp = MetalPalette.dpi(ctx, 4f)
            setPadding(hp, vp, hp, vp)
        }
        val color = when {
            isHeader -> MetalPalette.TEXT_MUTED
            isYou -> MetalPalette.BRASS_BRIGHT
            else -> MetalPalette.TEXT_PRIMARY
        }
        val sz = if (isHeader) 10f else 12.3f
        val bold = isHeader || isYou

        row.addView(UiHelpers.text(ctx, colRank, sz, color, bold = bold).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.45f))
        row.addView(UiHelpers.text(ctx, colName, sz, color, bold = bold), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2.05f))
        row.addView(UiHelpers.text(ctx, colXp, sz, color, bold = bold).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.95f))
        row.addView(UiHelpers.text(ctx, colLevel, sz, if (isYou) MetalPalette.BRASS_BRIGHT else MetalPalette.TEXT_SECONDARY, bold = bold).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.85f))
        row.addView(UiHelpers.text(ctx, colToday, sz - 0.5f, color, bold = bold).apply { gravity = Gravity.END }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1.15f))
        return row
    }
}
