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
import vn.hethong.app.data.MealType
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.data.TaskState
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.MainActivity
import vn.hethong.app.ui.UiHelpers
import vn.hethong.app.ui.dialogs.MetalDialogs
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.theme.MetalPalette

class MissionsFragment : Fragment() {

    private lateinit var content: LinearLayout
    private var showSchedule = false
    private var timerTextView: TextView? = null
    private var sideTimerTextView: TextView? = null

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

    /** Called every second by MainActivity to update active study elapsed timers smoothly! */
    fun tickTimers() {
        if (!isAdded) return
        val rec = SystemEngine.getOrCreateDailyRecord(HeThongApp.repo.state, TimeUtils.nowVn().date)
        rec.mainStudySession?.takeIf { !it.completed }?.let { s ->
            val sec = ((System.currentTimeMillis() - s.startEpochMs) / 1000L).coerceAtLeast(0L)
            val m = sec / 60; val rs = sec % 60
            val status = if (m >= 30) "ĐỦ 30' — SẴN SÀNG NỘP" else "Còn ${29 - m}:${String.format("%02d", 59 - rs)}"
            timerTextView?.text = "${String.format("%02d:%02d", m, rs)}  ·  $status"
        }
        rec.sideStudySession?.takeIf { !it.completed }?.let { s ->
            val sec = ((System.currentTimeMillis() - s.startEpochMs) / 1000L).coerceAtLeast(0L)
            val m = sec / 60; val rs = sec % 60
            val status = if (m >= 30) "ĐỦ 30'" else "Còn ${29 - m}:${String.format("%02d", 59 - rs)}"
            sideTimerTextView?.text = "${String.format("%02d:%02d", m, rs)}  ·  $status"
        }
    }

    fun refresh() {
        if (!::content.isInitialized || !isAdded) return
        val ctx = requireContext()
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        val tpl = ScheduleCatalog.dayTemplateFor(now.date.dayOfWeek)

        timerTextView = null
        sideTimerTextView = null
        content.removeAllViews()

        content.addView(UiHelpers.sectionHeader(ctx, "Nhiệm vụ hôm nay", "${TimeUtils.vnDayOfWeekName(now.date)} ${TimeUtils.formatShort(now.date)} · Ngày ${rec.dayOfCycle}/21"))

        // Active Study Session Timer Card (Luật 30 phút!)
        rec.mainStudySession?.takeIf { !it.completed }?.let { s ->
            val (tc, ti) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.BRASS, padDp = 14f, cornerDp = 16f)
            ti.addView(UiHelpers.text(ctx, "ĐANG HỌC CHÍNH: ${s.subject.uppercase()} — ${s.topic}", 11.5f, MetalPalette.BRASS_BRIGHT, bold = true))
            val tv = UiHelpers.text(ctx, "00:00", 22f, MetalPalette.CHROME_WHITE, condensed = true)
            timerTextView = tv
            ti.addView(tv, UiHelpers.lpMatchWrap(4f, 8f, ctx))
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(UiHelpers.button(ctx, "Xong học", MetallicButton.Style.SAGE) {
                MetalDialogs.showFinishStudyDialog(ctx, false) { msg ->
                    MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Học chính", msg)
                    refresh()
                }
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
            row.addView(UiHelpers.button(ctx, "Gợi ý (${state.getItemCount(vn.hethong.app.data.ItemType.GOI_Y)})", MetallicButton.Style.GHOST) {
                val msg = SystemEngine.useHintCard(state, "${s.subject} ${s.topic}", 1, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Thẻ gợi ý bài", msg)
                refresh()
            }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            ti.addView(row)
            content.addView(tc, UiHelpers.lpMatchWrap(0f, 10f, ctx))
        }

        rec.sideStudySession?.takeIf { !it.completed }?.let { s ->
            val (tc, ti) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 14f, cornerDp = 16f)
            ti.addView(UiHelpers.text(ctx, "ĐANG HỌC PHỤ: ${s.subject.uppercase()} — ${s.topic}", 11.5f, MetalPalette.TITANIUM_BRIGHT, bold = true))
            val tv = UiHelpers.text(ctx, "00:00", 20f, MetalPalette.CHROME_WHITE, condensed = true)
            sideTimerTextView = tv
            ti.addView(tv, UiHelpers.lpMatchWrap(4f, 8f, ctx))
            ti.addView(UiHelpers.button(ctx, "Xong môn phụ", MetallicButton.Style.SAGE) {
                MetalDialogs.showFinishStudyDialog(ctx, true) { msg ->
                    MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Môn phụ", msg)
                    refresh()
                }
            })
            content.addView(tc, UiHelpers.lpMatchWrap(0f, 10f, ctx))
        }

        // Exact Task List (Mục 15)
        val tasks = SystemEngine.buildDailyTasks(state, now.date)
        tasks.forEach { t ->
            val finish = when {
                t.category == "penalty" -> MetallicCardLayout.Finish.OXIDE_CRIMSON
                t.state == TaskState.DONE -> MetallicCardLayout.Finish.PATINA_SAGE
                t.state == TaskState.MISSED -> MetallicCardLayout.Finish.OXIDE_CRIMSON
                t.state == TaskState.DEFERRED -> MetallicCardLayout.Finish.SLATE_BRONZE
                else -> MetallicCardLayout.Finish.TITANIUM
            }
            val (card, inner) = UiHelpers.makeCard(ctx, finish, padDp = 13f, cornerDp = 14f)
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
            val sym = when (t.state) {
                TaskState.DONE -> "☑"
                TaskState.MISSED -> "☒"
                TaskState.DEFERRED -> "⏸"
                TaskState.SKIPPED -> "⏭"
                TaskState.PENDING -> "☐"
            }
            val symColor = when (t.state) {
                TaskState.DONE -> MetalPalette.PATINA_SAGE
                TaskState.MISSED -> MetalPalette.OXIDE_CRIMSON
                TaskState.DEFERRED -> MetalPalette.SLATE_BRONZE
                TaskState.SKIPPED -> MetalPalette.TEXT_MUTED
                TaskState.PENDING -> MetalPalette.TITANIUM_BRIGHT
            }
            row.addView(UiHelpers.text(ctx, sym, 19f, symColor, bold = true), LinearLayout.LayoutParams(MetalPalette.dpi(ctx, 30f), ViewGroup.LayoutParams.WRAP_CONTENT))
            val mid = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            mid.addView(UiHelpers.text(ctx, t.title, 13.5f, if (t.state == TaskState.SKIPPED) MetalPalette.TEXT_MUTED else MetalPalette.TEXT_PRIMARY, bold = true))
            mid.addView(UiHelpers.text(ctx, t.subtitle, 11.5f, MetalPalette.TEXT_SECONDARY))
            row.addView(mid, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(UiHelpers.text(ctx, "›", 18f, MetalPalette.TEXT_MUTED))
            inner.addView(row)

            card.setOnClickListener {
                when (t.category) {
                    "weight" -> (activity as? MainActivity)?.switchTab(2)
                    "meal" -> {
                        val mt = MealType.fromId(t.key)
                        MetalDialogs.showMealDialog(ctx, mt) { msg ->
                            MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Check bữa", msg)
                            refresh()
                        }
                    }
                    "calorie" -> (activity as? MainActivity)?.switchTab(2)
                    "study" -> {
                        if (rec.mainStudySession == null) {
                            MetalDialogs.showStartStudyDialog(ctx, false) { msg ->
                                MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Học chính", msg)
                                refresh()
                            }
                        } else if (!rec.mainStudyDone) {
                            MetalDialogs.showFinishStudyDialog(ctx, false) { msg ->
                                MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Học chính", msg)
                                refresh()
                            }
                        }
                    }
                    "english" -> {
                        if (!rec.englishDone) {
                            val msg = SystemEngine.checkEnglish(state, "App / lớp online ${TimeUtils.formatTime(now.time)}", "", now)
                            HeThongApp.repo.save()
                            MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Tiếng Anh", msg)
                            refresh()
                        }
                    }
                    "workout" -> (activity as? MainActivity)?.switchTab(2)
                    "side" -> {
                        if (rec.sideStudySession == null) {
                            MetalDialogs.showStartStudyDialog(ctx, true) { msg ->
                                MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Môn phụ", msg)
                                refresh()
                            }
                        } else if (!rec.sideStudyDone) {
                            MetalDialogs.showFinishStudyDialog(ctx, true) { msg ->
                                MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Môn phụ", msg)
                                refresh()
                            }
                        }
                    }
                    "eod" -> MetalDialogs.triggerEndOfDayFlow(ctx) { refresh() }
                    "penalty" -> (activity as? MainActivity)?.switchTab(3)
                }
            }
            content.addView(card, UiHelpers.lpMatchWrap(0f, 7f, ctx))
        }

        // Flexible Controls Row (Deadline / Defer / Sick)
        content.addView(UiHelpers.sectionHeader(ctx, "Linh hoạt (Mục 11)"))
        val flexRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        val dlBtn = UiHelpers.button(ctx, "Deadline", MetallicButton.Style.GHOST) {
            val msg = SystemEngine.setDeadlineOverride(state, "Dự án lớp", now)
            HeThongApp.repo.save()
            MetalDialogs.showSystemNotice(ctx, "Deadline", msg)
            refresh()
        }
        val deferBtn = UiHelpers.button(ctx, "Hoãn (${state.getItemCount(vn.hethong.app.data.ItemType.HOAN)})", MetallicButton.Style.GHOST) {
            val msg = SystemEngine.deferTask(state, "tieng_anh", "Bận đột xuất", now)
            HeThongApp.repo.save()
            MetalDialogs.showSystemNotice(ctx, "Thẻ hoãn", msg)
            refresh()
        }
        val sickBtn = UiHelpers.button(ctx, if (rec.sickMode) "Đang ốm" else "Báo ốm", if (rec.sickMode) MetallicButton.Style.CRIMSON else MetallicButton.Style.GHOST) {
            if (!rec.sickMode) {
                val msg = SystemEngine.activateSickMode(state, "Mệt, nghỉ ngơi", now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "Chế độ Ốm", msg)
            } else {
                rec.sickMode = false
                HeThongApp.repo.save()
            }
            refresh()
        }
        flexRow.addView(dlBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 5f) })
        flexRow.addView(deferBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 5f) })
        flexRow.addView(sickBtn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        content.addView(flexRow, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        // Expandable School Timetable & Daily Plan (Mục 4 & 5)
        val toggleBtn = UiHelpers.button(ctx, if (showSchedule) "Ẩn thời khóa biểu & lớp PTIT ▲" else "Xem lớp PTIT & lịch chi tiết hôm nay ▼", MetallicButton.Style.STEEL) {
            showSchedule = !showSchedule
            refresh()
        }
        content.addView(toggleBtn, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        if (showSchedule) {
            val classes = ScheduleCatalog.SCHOOL_CLASSES[now.date.dayOfWeek].orEmpty()
            val (cc, ci) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.RECESSED_WELL, padDp = 14f, cornerDp = 14f)
            ci.addView(UiHelpers.text(ctx, "LỚP HỌC CỐ ĐỊNH (${TimeUtils.vnDayOfWeekFull(now.date)})", 11.5f, MetalPalette.BRASS_BRIGHT, bold = true))
            if (classes.isEmpty()) {
                ci.addView(UiHelpers.text(ctx, "Hôm nay không có lớp ở trường.", 12.5f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(4f, 6f, ctx))
            } else {
                classes.forEach { cls ->
                    ci.addView(UiHelpers.text(ctx, "• ${cls.timeRange} — ${cls.name} (${cls.note})", 12f, MetalPalette.TEXT_PRIMARY), UiHelpers.lpMatchWrap(3f, 2f, ctx))
                }
            }
            ci.addView(UiHelpers.divider(ctx, 8f, 8f))
            ci.addView(UiHelpers.text(ctx, "LỊCH TRÌNH GỢI Ý (Dậy ${tpl.wake} · Ngủ ${tpl.sleep})", 11.5f, MetalPalette.TITANIUM_BRIGHT, bold = true))
            tpl.timelineSummary.forEach { (time, desc) ->
                val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                r.addView(UiHelpers.text(ctx, time, 11.5f, MetalPalette.BRASS_MID, bold = true), LinearLayout.LayoutParams(MetalPalette.dpi(ctx, 86f), ViewGroup.LayoutParams.WRAP_CONTENT))
                r.addView(UiHelpers.text(ctx, desc, 11.5f, MetalPalette.TEXT_SECONDARY), LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
                ci.addView(r, UiHelpers.lpMatchWrap(2f, 2f, ctx))
            }
            content.addView(cc, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        }

        tickTimers()
    }
}
