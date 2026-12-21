package vn.hethong.app.ui.fragments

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
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.UiHelpers
import vn.hethong.app.ui.dialogs.MetalDialogs
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.metal.MetallicProgressBarView
import vn.hethong.app.ui.theme.MetalPalette

class VaultFragment : Fragment() {

    private lateinit var content: LinearLayout
    private var challengeTimerTv: TextView? = null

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

    fun tickTimers() {
        if (!isAdded) return
        val ch = SystemEngine.getOrCreateDailyRecord(HeThongApp.repo.state, TimeUtils.nowVn().date).activeChallenge
        if (ch != null && !ch.finished) {
            val allowedMs = (ch.totalAllowedMinutes + ch.waitExtensions * 5) * 60_000L
            val remSec = ((ch.startEpochMs + allowedMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
            val m = remSec / 60; val s = remSec % 60
            challengeTimerTv?.text = if (remSec > 0) "Còn ${String.format("%02d:%02d", m, s)}" else "HẾT GIỜ!"
        }
    }

    fun refresh() {
        if (!::content.isInitialized || !isAdded) return
        val ctx = requireContext()
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        challengeTimerTv = null
        content.removeAllViews()

        // 1. LEVEL-UP REWARD PICKER (Mục 12.6 — never Miễn phạt!)
        if (state.pendingLevelRewards > 0) {
            val (rc, ri) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.BRASS, padDp = 14f, cornerDp = 16f, tilt = true)
            ri.addView(UiHelpers.text(ctx, "▲ CHỌN THƯỞNG LÊN CẤP (CÒN ×${state.pendingLevelRewards})", 12.5f, MetalPalette.BRASS_BRIGHT, bold = true))
            ri.addView(UiHelpers.text(ctx, "Chọn 1 thẻ (không gồm Thẻ miễn phạt):", 11.5f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(2f, 8f, ctx))
            val choices = listOf(ItemType.HOAN, ItemType.GOI_Y, ItemType.CHO_DOI, ItemType.THU_THACH)
            choices.chunked(2).forEach { pair ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                pair.forEach { t ->
                    val b = UiHelpers.button(ctx, t.title, MetallicButton.Style.BRASS_PRIMARY) {
                        val msg = SystemEngine.claimLevelReward(state, t, now)
                        HeThongApp.repo.save()
                        MetalDialogs.showSystemNotice(ctx, "Nhận thưởng", msg)
                        refresh()
                    }
                    b.textSize = 11.5f
                    row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(0, 0, MetalPalette.dpi(ctx, 5f), MetalPalette.dpi(ctx, 5f))
                    })
                }
                ri.addView(row)
            }
            content.addView(rc, UiHelpers.lpMatchWrap(0f, 10f, ctx))
        }

        // 2. ACTIVE CHALLENGE RUNNER (Mục 12.9)
        rec.activeChallenge?.takeIf { !it.finished }?.let { ch ->
            val (cc, ci) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.BRASS, padDp = 14f, cornerDp = 16f, tilt = true)
            ci.addView(UiHelpers.text(ctx, "⚔ THỬ THÁCH: ${ch.type.uppercase()}", 13f, MetalPalette.BRASS_BRIGHT, bold = true))
            val ttv = UiHelpers.text(ctx, "Đang đếm...", 24f, MetalPalette.CHROME_WHITE, condensed = true)
            challengeTimerTv = ttv
            ci.addView(ttv, UiHelpers.lpMatchWrap(2f, 2f, ctx))
            val req = ch.tasksRequiredForStage(ch.currentStage)
            val xpEach = ch.xpPerTaskForStage(ch.currentStage)
            ci.addView(UiHelpers.text(ctx, "Ải ${ch.currentStage}/${ch.maxStages} · Hoàn thành ${ch.stageTasksDone}/$req (+$xpEach XP/bài) · Tổng +${ch.totalXpEarned} XP", 12f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(0f, 8f, ctx))
            val bar = MetallicProgressBarView(ctx).apply { progress = ch.stageTasksDone.toFloat() / req.toFloat() }
            ci.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MetalPalette.dpi(ctx, 9f)).apply { bottomMargin = MetalPalette.dpi(ctx, 10f) })
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(UiHelpers.button(ctx, "Đạt 1 bài", MetallicButton.Style.SAGE) {
                val msg = SystemEngine.recordChallengeTaskDone(state, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Thử thách", msg)
                refresh()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 5f) })
            row.addView(UiHelpers.button(ctx, "+5' Chờ", MetallicButton.Style.GHOST) {
                val msg = SystemEngine.useWaitCardOnChallenge(state, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Thẻ chờ đợi", msg)
                refresh()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f).apply { marginEnd = MetalPalette.dpi(ctx, 5f) })
            row.addView(UiHelpers.button(ctx, "Dừng", MetallicButton.Style.STEEL) {
                val msg = SystemEngine.finishChallengeEarly(state, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Kết thúc thử thách", msg)
                refresh()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.7f))
            ci.addView(row)
            content.addView(cc, UiHelpers.lpMatchWrap(0f, 10f, ctx))
        }

        // 3. COLLECTIBLE 3D TILT METALLIC ITEM CARDS (Mục 12.6)
        content.addView(UiHelpers.sectionHeader(ctx, "Kho vật phẩm (5 loại thẻ)"))
        ItemType.values().forEach { item ->
            val count = state.getItemCount(item)
            val finish = when (item) {
                ItemType.MIEN_PHAT -> MetallicCardLayout.Finish.BRASS
                ItemType.HOAN, ItemType.THU_THACH -> MetallicCardLayout.Finish.TITANIUM
                else -> MetallicCardLayout.Finish.TITANIUM
            }
            val (card, inner) = UiHelpers.makeCard(ctx, finish, padDp = 14f, cornerDp = 16f, tilt = true)
            val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val rarityColor = when (item.rarity) {
                "Huyền thoại" -> MetalPalette.RARITY_LEGENDARY
                "Hiếm" -> MetalPalette.RARITY_RARE
                else -> MetalPalette.RARITY_COMMON
            }
            val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            left.addView(UiHelpers.text(ctx, item.title, 14.5f, if (count > 0) MetalPalette.TEXT_PRIMARY else MetalPalette.TEXT_MUTED, bold = true))
            left.addView(UiHelpers.text(ctx, item.rarity.uppercase(), 10f, rarityColor, bold = true))
            top.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            top.addView(UiHelpers.text(ctx, "×$count", 24f, if (count > 0) rarityColor else MetalPalette.TEXT_MUTED, condensed = true))
            inner.addView(top)
            inner.addView(UiHelpers.text(ctx, item.description, 11.8f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(6f, 6f, ctx))

            if (item == ItemType.THU_THACH && count > 0) {
                inner.addView(UiHelpers.button(ctx, "Mở thử thách ngẫu nhiên", MetallicButton.Style.BRASS_PRIMARY) {
                    val (_, msg) = SystemEngine.startChallenge(state, "ngẫu nhiên", now)
                    HeThongApp.repo.save()
                    MetalDialogs.showSystemNotice(ctx, "Thẻ thử thách", msg)
                    refresh()
                })
            }
            content.addView(card, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        }

        // 4. ACTIVE PENALTIES, DEBT & CAPS (Mục 12.2–12.4)
        val activePens = state.penalties.filter { !it.completed && !it.waived }
        val debtLoad = SystemEngine.computeActiveDebtMetrics(state)
        content.addView(UiHelpers.sectionHeader(ctx, "Phạt & Nợ (${activePens.size})", "Trần: TL 3 · MXH 3h · Học 45'"))
        val (pCard, pInner) = UiHelpers.makeCard(
            ctx,
            if (activePens.any { it.isDebt }) MetallicCardLayout.Finish.OXIDE_CRIMSON else MetallicCardLayout.Finish.TITANIUM,
            padDp = 14f, cornerDp = 16f
        )
        pInner.addView(UiHelpers.text(
            ctx,
            "Nợ hiện tại: Thể lực ${debtLoad.physicalSets}/3 hiệp · Màn hình ${debtLoad.screenHours}/3 giờ · Học ${debtLoad.studyMinutes}/45' (${debtLoad.studyProblems}/9 bài)",
            11.5f, if (debtLoad.physicalSets >= 2 || debtLoad.screenHours >= 2 || debtLoad.studyMinutes >= 30) MetalPalette.OXIDE_CRIMSON else MetalPalette.TEXT_SECONDARY
        ))

        if (activePens.isEmpty()) {
            pInner.addView(UiHelpers.text(ctx, "Sạch nợ, không có thẻ phạt đang chờ.", 12.5f, MetalPalette.PATINA_SAGE), UiHelpers.lpMatchWrap(8f, 0f, ctx))
        } else {
            activePens.forEach { p ->
                val def = ScheduleCatalog.penaltyCard(p.cardNumber)
                pInner.addView(UiHelpers.divider(ctx, 8f, 8f))
                val hdr = (if (p.isDebt) "NỢ ×${p.multiplier} — " else "") + "Thẻ ${p.cardNumber}: ${def.title}"
                pInner.addView(UiHelpers.text(ctx, hdr, 13f, if (p.isDebt) MetalPalette.OXIDE_CRIMSON else MetalPalette.TEXT_PRIMARY, bold = true))
                val dueStr = "${TimeUtils.formatTimeMinutes(p.dueTimeMin + p.waitExtensions * 5)} ${TimeUtils.formatShort(TimeUtils.parseIso(p.dueDateIso))}"
                pInner.addView(UiHelpers.text(ctx, "Hạn: $dueStr · Lượng hiện tại: ${def.baseUnit * p.multiplier} ${def.unitLabel}", 11.5f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(2f, 6f, ctx))
                val bRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                bRow.addView(UiHelpers.button(ctx, "Xong phạt", MetallicButton.Style.SAGE) {
                    val msg = SystemEngine.completePenalty(state, p.cardNumber, "Đã xác nhận", now)
                    HeThongApp.repo.save()
                    MetalDialogs.showSystemNotice(ctx, "Phạt", msg)
                    refresh()
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 4f) })
                if (state.getItemCount(ItemType.CHO_DOI) > 0) {
                    bRow.addView(UiHelpers.button(ctx, "+5'", MetallicButton.Style.GHOST) {
                        val msg = SystemEngine.useWaitCardOnPenalty(state, p.cardNumber, now)
                        HeThongApp.repo.save()
                        MetalDialogs.showSystemNotice(ctx, "Thẻ chờ đợi", msg)
                        refresh()
                    }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.55f).apply { marginEnd = MetalPalette.dpi(ctx, 4f) })
                }
                if (state.getItemCount(ItemType.MIEN_PHAT) > 0) {
                    bRow.addView(UiHelpers.button(ctx, "Miễn", MetallicButton.Style.BRASS_PRIMARY) {
                        val msg = SystemEngine.waivePenaltyWithItem(state, p.cardNumber, now)
                        HeThongApp.repo.save()
                        MetalDialogs.showSystemNotice(ctx, "Thẻ miễn phạt", msg)
                        refresh()
                    }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.65f))
                }
                pInner.addView(bRow)
            }
        }
        if (state.penaltyZoneActive) {
            pInner.addView(UiHelpers.divider(ctx, 10f, 8f))
            pInner.addView(UiHelpers.text(ctx, "⚠ Vùng trừng phạt đang mở: hoàn thành tất cả thẻ phạt + 30' học bù.", 12f, MetalPalette.OXIDE_CRIMSON, bold = true))
            val zRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            zRow.addView(UiHelpers.button(ctx, if (rec.makeupStudyDone) "✓ Đã học bù 30'" else "Đánh dấu học bù 30'", MetallicButton.Style.STEEL) {
                rec.makeupStudyDone = true
                HeThongApp.repo.save()
                refresh()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
            zRow.addView(UiHelpers.button(ctx, "Đóng vùng phạt", MetallicButton.Style.CRIMSON) {
                val msg = SystemEngine.closePenaltyZone(state, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Vùng trừng phạt", msg)
                refresh()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            pInner.addView(zRow, UiHelpers.lpMatchWrap(6f, 0f, ctx))
        }
        content.addView(pCard, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        // 5. PRACTICE PROBLEM BANK (Toán & Lập trình)
        content.addView(UiHelpers.sectionHeader(ctx, "Ngân hàng bài tập mẫu", "Gợi ý nấc 1 & 2"))
        ScheduleCatalog.PRACTICE_PROBLEMS.take(4).forEach { prob ->
            val (pc, pi) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.RECESSED_WELL, padDp = 12f, cornerDp = 14f)
            pi.addView(UiHelpers.text(ctx, "${prob.subject} · ${prob.topic}", 11f, MetalPalette.BRASS_MID, bold = true))
            pi.addView(UiHelpers.text(ctx, prob.prompt, 12.5f, MetalPalette.TEXT_PRIMARY), UiHelpers.lpMatchWrap(2f, 6f, ctx))
            pi.addView(UiHelpers.button(ctx, "Dùng 1 Thẻ gợi ý bài (nấc 1)", MetallicButton.Style.GHOST) {
                val msg = SystemEngine.useHintCard(state, "${prob.subject} ${prob.topic}", 1, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Gợi ý: ${prob.topic}", "$msg\n\nNếu vẫn bí (nấc 2): ${prob.hint2}")
                refresh()
            })
            content.addView(pc, UiHelpers.lpMatchWrap(0f, 6f, ctx))
        }
        tickTimers()
    }
}
