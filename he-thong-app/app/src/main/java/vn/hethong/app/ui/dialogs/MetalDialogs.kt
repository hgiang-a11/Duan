package vn.hethong.app.ui.dialogs

import android.app.Dialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import vn.hethong.app.HeThongApp
import vn.hethong.app.data.ActivePenalty
import vn.hethong.app.data.ItemType
import vn.hethong.app.data.MealType
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.engine.CommandProcessor
import vn.hethong.app.engine.EodResult
import vn.hethong.app.engine.LeaderboardEngine
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.UiHelpers
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.metal.MetallicFlipCardView
import vn.hethong.app.ui.theme.MetalPalette
import java.time.LocalDate

object MetalDialogs {

    private fun createMetalDialog(ctx: Context, finish: MetallicCardLayout.Finish = MetallicCardLayout.Finish.TITANIUM): Triple<Dialog, LinearLayout, () -> Unit> {
        val dialog = Dialog(ctx)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val root = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            val pad = MetalPalette.dpi(ctx, 16f)
            setPadding(pad, pad, pad, pad)
        }
        val (card, inner) = UiHelpers.makeCard(ctx, finish = finish, padDp = 18f, cornerDp = 18f)
        card.removeAllViews()
        val scroll = ScrollView(ctx).apply {
            isVerticalScrollBarEnabled = false
            addView(inner, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        card.addView(scroll, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        root.addView(card, ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        dialog.setContentView(root)
        dialog.window?.setLayout(
            (ctx.resources.displayMetrics.widthPixels * 0.94f).toInt(),
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        return Triple(dialog, inner) { dialog.dismiss() }
    }

    private fun headerRow(ctx: Context, title: String, subtitle: String, onClose: () -> Unit): LinearLayout {
        val row = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
        left.addView(UiHelpers.text(ctx, title, 17f, MetalPalette.TEXT_PRIMARY, bold = true))
        if (subtitle.isNotEmpty()) {
            left.addView(UiHelpers.text(ctx, subtitle, 12f, MetalPalette.TEXT_SECONDARY))
        }
        row.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        val closeBtn = TextView(ctx).apply {
            text = "✕"
            textSize = 16f
            setTextColor(MetalPalette.TEXT_SECONDARY)
            val p = MetalPalette.dpi(ctx, 8f)
            setPadding(p, p, p, p)
            setOnClickListener { onClose() }
        }
        row.addView(closeBtn)
        return row
    }

    fun showSystemNotice(ctx: Context, title: String, message: String, isWarning: Boolean = false) {
        val (d, inner, close) = createMetalDialog(ctx, if (isWarning) MetallicCardLayout.Finish.OXIDE_CRIMSON else MetallicCardLayout.Finish.TITANIUM)
        inner.addView(headerRow(ctx, title, "", close))
        inner.addView(UiHelpers.divider(ctx, 10f, 10f))
        val tv = UiHelpers.text(ctx, message, 13.5f, MetalPalette.TEXT_PRIMARY)
        tv.setLineSpacing(MetalPalette.dp(ctx, 3f), 1.0f)
        inner.addView(tv)
        val btn = UiHelpers.button(ctx, "Đóng", MetallicButton.Style.STEEL) { close() }
        inner.addView(btn, UiHelpers.lpMatchWrap(14f, 0f, ctx))
        d.show()
    }

    /** Command Console (Mục 14) */
    fun showCommandConsole(ctx: Context, onStateChanged: () -> Unit) {
        val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.TITANIUM)
        inner.addView(headerRow(ctx, "Lệnh nhanh HỆ THỐNG", "Đúng cú pháp Mục 14 · Gọi gì hiện nấy", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        val outputTv = TextView(ctx).apply {
            text = "[HỆ THỐNG] Sẵn sàng nhận lệnh.\nThử: nhiệm vụ · trạng thái · vật phẩm · chỉ số · bxh · vì sao Ethan"
            textSize = 12.5f
            typeface = MetalPalette.FONT_SANS
            setTextColor(MetalPalette.TEXT_PRIMARY)
            setLineSpacing(MetalPalette.dp(ctx, 3f), 1f)
            val p = MetalPalette.dpi(ctx, 12f)
            setPadding(p, p, p, p)
        }
        val (outCard, outInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.RECESSED_WELL, padDp = 0f, cornerDp = 12f)
        outInner.addView(outputTv)
        inner.addView(outCard, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        val cmdInput = UiHelpers.input(ctx, "Ví dụ: check ăn trưa – cơm sườn 680 kcal")
        inner.addView(cmdInput, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        // Quick chip buttons
        val chipRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("nhiệm vụ", "chỉ số", "vật phẩm", "bxh").forEach { quick ->
            val chip = UiHelpers.button(ctx, quick, MetallicButton.Style.GHOST) {
                val reply = CommandProcessor.execute(HeThongApp.repo.state, quick)
                HeThongApp.repo.save()
                outputTv.text = reply
                onStateChanged()
            }
            chip.textSize = 11f
            chip.setPadding(MetalPalette.dpi(ctx, 8f), MetalPalette.dpi(ctx, 7f), MetalPalette.dpi(ctx, 8f), MetalPalette.dpi(ctx, 7f))
            chipRow.addView(chip, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = MetalPalette.dpi(ctx, 4f)
            })
        }
        inner.addView(chipRow, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        val sendBtn = UiHelpers.button(ctx, "Gửi lệnh", MetallicButton.Style.BRASS_PRIMARY) {
            val txt = cmdInput.text.toString().trim()
            if (txt.isEmpty()) return@button
            val reply = CommandProcessor.execute(HeThongApp.repo.state, txt)
            HeThongApp.repo.save()
            outputTv.text = reply
            cmdInput.setText("")
            onStateChanged()
        }
        inner.addView(sendBtn, UiHelpers.lpMatchWrap(0f, 0f, ctx))
        d.show()
    }

    /** Meal Check Dialog (Mục 7.3) */
    fun showMealDialog(ctx: Context, mealType: MealType, onSaved: (String) -> Unit) {
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val target = SystemEngine.mealTargetsForDate(state, now.date)[mealType] ?: 400
        val existing = SystemEngine.getOrCreateDailyRecord(state, now.date).meals[mealType.id]

        val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.TITANIUM)
        inner.addView(headerRow(ctx, mealType.label, "Khung giờ ${mealType.windowLabel} · Mục tiêu $target kcal", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        val descInput = UiHelpers.input(ctx, "Món ăn (ví dụ: Cơm 2 chén + sườn + trứng)", initial = existing?.description ?: "")
        val kcalInput = UiHelpers.input(ctx, "Calo ước lượng (~$target kcal)", number = true, initial = existing?.calories?.toString() ?: "")
        val timeInput = UiHelpers.input(ctx, "Giờ ăn nếu báo muộn (HH:mm, để trống = bây giờ)")

        val proteinCheck = CheckBox(ctx).apply {
            text = "Có ít nhất 1 món đạm (trứng, thịt, cá, đậu, sữa)"
            setTextColor(MetalPalette.TEXT_SECONDARY)
            textSize = 12.5f
            isChecked = existing?.hasProtein ?: true
        }

        inner.addView(UiHelpers.text(ctx, "Món đã ăn", 12f, MetalPalette.TEXT_SECONDARY, bold = true))
        inner.addView(descInput, UiHelpers.lpMatchWrap(4f, 10f, ctx))

        if (!state.noCalorieCountingMode) {
            inner.addView(UiHelpers.text(ctx, "Tổng calo (ước lượng ±20–30%)", 12f, MetalPalette.TEXT_SECONDARY, bold = true))
            inner.addView(kcalInput, UiHelpers.lpMatchWrap(4f, 8f, ctx))

            // Quick add familiar foods strip
            inner.addView(UiHelpers.text(ctx, "Chạm để cộng nhanh món quen:", 11.5f, MetalPalette.TEXT_MUTED))
            val foodWrap = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            state.familiarFoods.chunked(2).forEach { pair ->
                val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
                pair.forEach { f ->
                    val b = UiHelpers.button(ctx, "+ ${f.name.take(15)} (${f.kcal})", MetallicButton.Style.GHOST) {
                        val curK = kcalInput.text.toString().toIntOrNull() ?: 0
                        kcalInput.setText((curK + f.kcal).toString())
                        val curD = descInput.text.toString().trim()
                        val itemShort = f.name.substringBefore("(").trim()
                        descInput.setText(if (curD.isEmpty()) itemShort else "$curD, $itemShort")
                        if (f.hasProtein) proteinCheck.isChecked = true
                    }
                    b.textSize = 10.5f
                    b.setPadding(MetalPalette.dpi(ctx, 6f), MetalPalette.dpi(ctx, 7f), MetalPalette.dpi(ctx, 6f), MetalPalette.dpi(ctx, 7f))
                    row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                        setMargins(0, MetalPalette.dpi(ctx, 4f), MetalPalette.dpi(ctx, 4f), 0)
                    })
                }
                foodWrap.addView(row)
            }
            inner.addView(foodWrap, UiHelpers.lpMatchWrap(4f, 10f, ctx))
        }

        inner.addView(proteinCheck, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        inner.addView(UiHelpers.text(ctx, "Giờ ăn (tùy chọn)", 12f, MetalPalette.TEXT_SECONDARY, bold = true))
        inner.addView(timeInput, UiHelpers.lpMatchWrap(4f, 12f, ctx))

        val saveBtn = UiHelpers.button(ctx, "Xác nhận check bữa", MetallicButton.Style.BRASS_PRIMARY) {
            val kcal = if (state.noCalorieCountingMode) target else (kcalInput.text.toString().toIntOrNull() ?: target)
            val customMin = timeInput.text.toString().trim().takeIf { it.isNotEmpty() }?.let { TimeUtils.parseHourMinute(it) }
            val reply = SystemEngine.logMeal(
                state, mealType, kcal,
                descInput.text.toString().trim(),
                proteinCheck.isChecked,
                customMin, "", now
            )
            HeThongApp.repo.save()
            close()
            onSaved(reply)
        }
        inner.addView(saveBtn)
        d.show()
    }

    /** Start Study Dialog (Mục 8.2) */
    fun showStartStudyDialog(ctx: Context, isSide: Boolean, onStarted: (String) -> Unit) {
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        val tpl = ScheduleCatalog.dayTemplateFor(now.date.dayOfWeek)
        val defaultSubj = if (isSide) "Lập trình" else (rec.deadlineOverrideSubject ?: tpl.mainSubject)

        val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.TITANIUM)
        inner.addView(headerRow(ctx, if (isSide) "Bắt đầu môn phụ" else "Bắt đầu học chính", "Luật 30 phút sẽ được kích hoạt ngay", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        val subjInput = UiHelpers.input(ctx, "Môn học", initial = defaultSubj)
        val topicInput = UiHelpers.input(ctx, "Chủ đề (vd: đạo hàm, phối cảnh 1 điểm, vòng lặp)")
        inner.addView(UiHelpers.text(ctx, "Môn học", 12f, MetalPalette.TEXT_SECONDARY, bold = true))
        inner.addView(subjInput, UiHelpers.lpMatchWrap(4f, 10f, ctx))
        inner.addView(UiHelpers.text(ctx, "Chủ đề", 12f, MetalPalette.TEXT_SECONDARY, bold = true))
        inner.addView(topicInput, UiHelpers.lpMatchWrap(4f, 10f, ctx))

        // Quick preset suggestions
        if (isSide) {
            val row = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            listOf("Lập trình", "Đồ họa").forEach { s ->
                val b = UiHelpers.button(ctx, s, MetallicButton.Style.GHOST) { subjInput.setText(s) }
                row.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    marginEnd = MetalPalette.dpi(ctx, 6f)
                })
            }
            inner.addView(row, UiHelpers.lpMatchWrap(0f, 10f, ctx))
        }

        val startBtn = UiHelpers.button(ctx, "Bắt đầu tính giờ", MetallicButton.Style.BRASS_PRIMARY) {
            val msg = SystemEngine.startStudy(state, isSide, subjInput.text.toString(), topicInput.text.toString(), now)
            HeThongApp.repo.save()
            close()
            onStarted(msg)
        }
        inner.addView(startBtn)
        d.show()
    }

    /** Finish Study Dialog (with grading / exact streak / quick question / hint card) */
    fun showFinishStudyDialog(ctx: Context, isSide: Boolean, onDone: (String) -> Unit) {
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        val session = if (isSide) rec.sideStudySession else rec.mainStudySession
        if (session == null) {
            showSystemNotice(ctx, "Chưa bắt đầu", "Hãy bấm Bắt đầu học trước.")
            return
        }
        val elapsedMin = ((System.currentTimeMillis() - session.startEpochMs) / 60_000L).toInt().coerceAtLeast(0)
        val isAnswerBased = session.subject.lowercase().contains("toán") || session.subject.lowercase().contains("lập trình")

        val (d, inner, close) = createMetalDialog(ctx, if (elapsedMin < 30) MetallicCardLayout.Finish.SLATE_BRONZE else MetallicCardLayout.Finish.TITANIUM)
        inner.addView(headerRow(ctx, "Xong ${if (isSide) "môn phụ" else "học chính"}: ${session.subject}", "Đã học $elapsedMin phút (tối thiểu 30')", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        if (elapsedMin < 30) {
            inner.addView(UiHelpers.text(
                ctx,
                "⚠ Mới $elapsedMin phút (cần ≥30 phút). Nếu vẫn nộp sớm:\n• Lần 1: cảnh báo chưa tính lỗi\n• Lần 2: CHECK GIẢ (+2 lỗi, −30 XP, mở Vùng trừng phạt!)",
                12.5f, MetalPalette.SLATE_BRONZE
            ))
            inner.addView(UiHelpers.divider(ctx, 8f, 8f))
        }

        val correctInput = UiHelpers.input(ctx, "Số bài đúng (vd: 5)", number = true, initial = "5")
        val totalInput = UiHelpers.input(ctx, "Tổng số bài (vd: 5)", number = true, initial = "5")
        val quickCheck = CheckBox(ctx).apply {
            text = "Đã trả lời câu hỏi nhanh về bài (+5 XP, +1 Trí tuệ)"
            setTextColor(MetalPalette.TEXT_SECONDARY)
            textSize = 12.5f
        }

        if (isAnswerBased && elapsedMin >= 30) {
            inner.addView(UiHelpers.text(ctx, "Chấm điểm bài tập (đúng ≥80% được +10 XP)", 12f, MetalPalette.TEXT_SECONDARY, bold = true))
            val r = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
            r.addView(correctInput, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
            r.addView(totalInput, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            inner.addView(r, UiHelpers.lpMatchWrap(4f, 8f, ctx))
        } else if (!isAnswerBased && elapsedMin >= 30) {
            val q = ScheduleCatalog.QUICK_QUESTIONS.firstOrNull {
                session.subject.lowercase().contains(it.first.lowercase().take(3))
            }?.second ?: "Tóm tắt ý quan trọng nhất bạn học được hôm nay."
            inner.addView(UiHelpers.text(ctx, "Câu hỏi nhanh (không bắt buộc): $q", 12.5f, MetalPalette.TEXT_SECONDARY))
            inner.addView(quickCheck, UiHelpers.lpMatchWrap(4f, 8f, ctx))
        }

        val confirmBtn = UiHelpers.button(
            ctx,
            if (elapsedMin < 30) "Vẫn gửi (rủi ro cảnh báo)" else "Xác nhận hoàn thành",
            if (elapsedMin < 30) MetallicButton.Style.CRIMSON else MetallicButton.Style.SAGE
        ) {
            val c = correctInput.text.toString().toIntOrNull() ?: 0
            val t = totalInput.text.toString().toIntOrNull() ?: 0
            val res = SystemEngine.finishStudy(state, isSide, c, t, "", quickCheck.isChecked, now)
            HeThongApp.repo.save()
            close()
            onDone(res.second)
        }
        inner.addView(confirmBtn, UiHelpers.lpMatchWrap(8f, 0f, ctx))
        d.show()
    }

    /** Bot Dossier & Narrative Reason Modal (bangxephang.txt mục 2 & 6) */
    fun showBotDossier(ctx: Context, botId: Int) {
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val prof = ScheduleCatalog.botProfile(botId)
        val bot = state.leaderboard.bots.first { it.id == botId }
        val localTime = TimeUtils.localCityTime(now.dateTime, prof.offsetHoursFromVn)
        val todayIso = TimeUtils.formatIso(now.date)
        val isActive = ScheduleCatalog.isBotScheduled(botId, now.date, TimeUtils.currentRunningShift(now.time))
        val activeEv = bot.activeEvent?.takeIf { it.funcForDate(todayIso) != null }

        val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.BRASS)
        inner.addView(headerRow(ctx, prof.name, "${prof.city}, ${prof.country} · ${prof.offsetLabel}", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        val statusRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        statusRow.addView(UiHelpers.badge(
            ctx,
            if (isActive) "📖 ĐANG CÀY" else "💤 ĐANG NGHỈ",
            if (isActive) MetalPalette.PATINA_SAGE else MetalPalette.TEXT_SECONDARY,
            if (isActive) MetalPalette.PATINA_SAGE_DARK else MetalPalette.WELL_DARK,
            if (isActive) MetalPalette.PATINA_SAGE else MetalPalette.STEEL_HAIRLINE
        ))
        statusRow.addView(UiHelpers.text(ctx, "   Giờ địa phương: $localTime", 12f, MetalPalette.TEXT_SECONDARY))
        inner.addView(statusRow, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        val lvl = SystemEngine.levelFromXp(bot.xp)
        val rLetter = SystemEngine.rankLetterFromLevel(lvl)
        val bVal = if (botId == 4) ScheduleCatalog.kevinBaseB(now.date) else prof.baseB
        inner.addView(UiHelpers.text(ctx, "${TimeUtils.formatDotNumber(bot.xp)} XP  ·  Cấp $lvl ($rLetter)  ·  Sức b = $bVal", 14f, MetalPalette.BRASS_BRIGHT, bold = true))
        inner.addView(UiHelpers.text(ctx, prof.role, 12.5f, MetalPalette.TEXT_SECONDARY))
        inner.addView(UiHelpers.text(ctx, prof.bio, 12.5f, MetalPalette.TEXT_MUTED), UiHelpers.lpMatchWrap(6f, 8f, ctx))

        inner.addView(UiHelpers.divider(ctx, 4f, 8f))
        inner.addView(UiHelpers.text(ctx, "Nét riêng: ${prof.traitName}", 12.5f, MetalPalette.TITANIUM_BRIGHT, bold = true))
        inner.addView(UiHelpers.text(ctx, prof.traitDesc, 12f, MetalPalette.TEXT_SECONDARY))
        inner.addView(UiHelpers.text(ctx, "Lịch cày: ${prof.shiftsText}", 12f, MetalPalette.TEXT_MUTED), UiHelpers.lpMatchWrap(4f, 8f, ctx))

        if (activeEv != null) {
            inner.addView(UiHelpers.text(ctx, "★ Biến cố: ${activeEv.eventName} (${activeEv.funcName}) đến hết ${TimeUtils.formatShort(TimeUtils.parseIso(activeEv.endDateIso))}", 12.5f, MetalPalette.SLATE_BRONZE, bold = true))
        }
        if (botId == 7) {
            val hTxt = when (bot.hannahPhase) {
                "Hăm hở" -> "Giai đoạn Hăm hở · Độ mỏi ${bot.hannahFatigue}/15"
                "Kiệt sức" -> "Giai đoạn Kiệt sức · còn ${bot.specialRemaining} ca cày"
                else -> "Giai đoạn Cân bằng (đã qua kiệt sức)"
            }
            inner.addView(UiHelpers.text(ctx, hTxt, 12f, MetalPalette.BRASS_MID), UiHelpers.lpMatchWrap(4f, 0f, ctx))
        }
        if (botId == 8 && bot.consecutiveNonPos > 0) {
            inner.addView(UiHelpers.text(ctx, "Chuỗi ca không tăng n = ${bot.consecutiveNonPos} (Cày bù kế tiếp: +${minOf(bVal + 10 * bot.consecutiveNonPos, 3 * bVal)})", 12f, MetalPalette.PATINA_SAGE), UiHelpers.lpMatchWrap(4f, 0f, ctx))
        }
        if (bot.specialMode != null && botId != 7) {
            inner.addView(UiHelpers.text(ctx, "Bảng đặc biệt: ${bot.specialMode} (còn ${bot.specialRemaining} ca)", 12f, MetalPalette.BRASS_MID), UiHelpers.lpMatchWrap(4f, 0f, ctx))
        }

        if (bot.lastReasonSaved.isNotEmpty()) {
            inner.addView(UiHelpers.divider(ctx, 8f, 8f))
            inner.addView(UiHelpers.text(ctx, "Diễn biến ca gần nhất (${bot.lastShiftRange}):", 12f, MetalPalette.TITANIUM_BRIGHT, bold = true))
            inner.addView(UiHelpers.text(ctx, bot.lastReasonSaved, 12.5f, MetalPalette.TEXT_PRIMARY))
        }
        inner.addView(UiHelpers.button(ctx, "Đóng", MetallicButton.Style.STEEL) { close() }, UiHelpers.lpMatchWrap(14f, 0f, ctx))
        d.show()
    }

    /** End-of-Day Summary with confirmation prompt for Reset #3/#4 & 3D Flip Card reveal! */
    fun triggerEndOfDayFlow(ctx: Context, isCatchUp: Boolean = false, onFinished: () -> Unit) {
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val probe = SystemEngine.runEndOfDay(state, now, isCatchUp = isCatchUp, updateLeaderboard = false)

        if (probe.needsConfirmMissedMeal.isNotEmpty() || probe.needsConfirmMissedStudy) {
            val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.SLATE_BRONZE)
            inner.addView(headerRow(ctx, "Xác nhận trước tổng kết", "Tránh kích hoạt reset nhầm (Mục 12.7)", close))
            inner.addView(UiHelpers.divider(ctx, 8f, 10f))

            val mealChecks = mutableMapOf<MealType, CheckBox>()
            probe.needsConfirmMissedMeal.forEach { m ->
                val cb = CheckBox(ctx).apply {
                    text = "Tôi CÓ ăn ${m.label} nhưng quên chụp check (chỉ 1 lỗi, KHÔNG reset)"
                    setTextColor(MetalPalette.TEXT_PRIMARY)
                    textSize = 12.5f
                    isChecked = true
                }
                mealChecks[m] = cb
                inner.addView(cb, UiHelpers.lpMatchWrap(2f, 4f, ctx))
            }
            var studyCheck: CheckBox? = null
            if (probe.needsConfirmMissedStudy) {
                studyCheck = CheckBox(ctx).apply {
                    text = "Tôi CÓ học chính hôm nay nhưng quên check (chỉ 1 lỗi, KHÔNG reset)"
                    setTextColor(MetalPalette.TEXT_PRIMARY)
                    textSize = 12.5f
                    isChecked = true
                }
                inner.addView(studyCheck, UiHelpers.lpMatchWrap(2f, 8f, ctx))
            }
            inner.addView(UiHelpers.text(ctx, "Bỏ tích mục nào = xác nhận bỏ bữa/không học → sẽ tự động RESET theo luật.", 11.5f, MetalPalette.OXIDE_CRIMSON))

            val goBtn = UiHelpers.button(ctx, "Chốt tổng kết ngay", MetallicButton.Style.BRASS_PRIMARY) {
                val ate = mealChecks.filter { it.value.isChecked }.keys
                val notAte = mealChecks.filter { !it.value.isChecked }.keys
                val studied = studyCheck?.isChecked == true
                val noStudy = studyCheck != null && !studyCheck.isChecked
                val finalRes = SystemEngine.runEndOfDay(
                    state, now, isCatchUp = isCatchUp,
                    confirmNoMainMealsAte = notAte,
                    confirmActuallyAteMainMeals = ate,
                    confirmDidNotStudy = noStudy,
                    confirmStudiedForgotCheck = studied,
                    skipConfirmationPrompt = true,
                    updateLeaderboard = true
                )
                HeThongApp.repo.save()
                close()
                showEodResultDialog(ctx, finalRes)
                onFinished()
            }
            inner.addView(goBtn, UiHelpers.lpMatchWrap(12f, 0f, ctx))
            d.show()
        } else {
            val finalRes = SystemEngine.runEndOfDay(state, now, isCatchUp = isCatchUp, skipConfirmationPrompt = true, updateLeaderboard = true)
            HeThongApp.repo.save()
            showEodResultDialog(ctx, finalRes)
            onFinished()
        }
    }

    private fun showEodResultDialog(ctx: Context, res: EodResult) {
        val finish = when {
            res.resetTriggered -> MetallicCardLayout.Finish.OXIDE_CRIMSON
            res.isPerfectDay -> MetallicCardLayout.Finish.BRASS
            res.errorsCount > 0 -> MetallicCardLayout.Finish.SLATE_BRONZE
            else -> MetallicCardLayout.Finish.TITANIUM
        }
        val (d, inner, close) = createMetalDialog(ctx, finish)
        val title = when {
            res.resetTriggered -> "ĐIỀU KIỆN RESET"
            res.isPerfectDay -> "NGÀY HOÀN HẢO"
            else -> "TỔNG KẾT CUỐI NGÀY"
        }
        inner.addView(headerRow(ctx, title, if (res.leveledUp) "▲ Lên cấp ${res.newLevel}!" else "", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        // Genuine 3D Flip Card animation for Perfect Day roll OR Drawn Penalty card!
        if (res.isPerfectDay && res.perfectRollDigits != null) {
            val flip = MetallicFlipCardView(ctx).apply {
                backLabel = "CHẠM LẬT THẺ"
                frontHeader = String.format("SỐ QUAY %02d", res.perfectRollDigits)
                frontTitle = res.perfectRollItemLabel ?: "Ô trống"
                frontSubtitle = when (res.perfectRollDigits) {
                    in 94..99 -> "HUYỀN THOẠI · MIỄN PHẠT!"
                    in 68..93 -> "ĐỘ HIẾM: HIẾM"
                    in 30..67 -> "ĐỘ HIẾM: THƯỜNG"
                    else -> "Chúc may mắn lần sau"
                }
                frontAccentColor = when (res.perfectRollDigits) {
                    in 94..99 -> MetalPalette.RARITY_LEGENDARY
                    in 68..93 -> MetalPalette.RARITY_RARE
                    else -> MetalPalette.RARITY_COMMON
                }
                setOnClickListener { flipToFront() }
            }
            inner.addView(flip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MetalPalette.dpi(ctx, 180f)).apply {
                bottomMargin = MetalPalette.dpi(ctx, 10f)
            })
            flip.postDelayed({ flip.flipToFront() }, 250L)
        } else if (res.drawnPenalties.isNotEmpty()) {
            val first = res.drawnPenalties.first()
            val def = ScheduleCatalog.penaltyCard(first.cardNumber)
            val flip = MetallicFlipCardView(ctx).apply {
                backLabel = "THẺ PHẠT"
                frontHeader = "THẺ PHẠT SỐ ${first.cardNumber}" + (if (res.drawnPenalties.size > 1) " (+${res.drawnPenalties.size - 1} thẻ)" else "")
                frontTitle = def.title
                frontSubtitle = "Hạn trước ${TimeUtils.formatTimeMinutes(first.dueTimeMin)} ${TimeUtils.formatShort(TimeUtils.parseIso(first.dueDateIso))}"
                frontAccentColor = MetalPalette.OXIDE_CRIMSON
                setOnClickListener { flipToFront() }
            }
            inner.addView(flip, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MetalPalette.dpi(ctx, 170f)).apply {
                bottomMargin = MetalPalette.dpi(ctx, 10f)
            })
            flip.postDelayed({ flip.flipToFront() }, 250L)
        }

        val summaryTv = UiHelpers.text(ctx, res.summaryText, 12.8f, MetalPalette.TEXT_PRIMARY)
        summaryTv.setLineSpacing(MetalPalette.dp(ctx, 3f), 1f)
        inner.addView(summaryTv)

        if (res.weeklyReport != null) {
            inner.addView(UiHelpers.divider(ctx, 10f, 8f))
            inner.addView(UiHelpers.text(ctx, res.weeklyReport, 12.5f, MetalPalette.BRASS_BRIGHT))
        }

        inner.addView(UiHelpers.button(ctx, "Đóng", MetallicButton.Style.STEEL) { close() }, UiHelpers.lpMatchWrap(14f, 0f, ctx))
        d.show()
    }

    /** Memory Log Viewer, Copy & JSON Backup/Restore + Sync Settings */
    fun showSettingsAndLogs(ctx: Context, onChanged: () -> Unit) {
        val state = HeThongApp.repo.state
        val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.TITANIUM)
        inner.addView(headerRow(ctx, "Cài đặt & Nhật ký", "Đồng bộ dữ liệu · An toàn sức khỏe", close))
        inner.addView(UiHelpers.divider(ctx, 8f, 10f))

        // Stress-free calorie mode toggle (Mục 12.5)
        val noCountCb = CheckBox(ctx).apply {
            text = "Chế độ không đếm số calo (chỉ check đã ăn đủ bữa)"
            setTextColor(MetalPalette.TEXT_PRIMARY)
            textSize = 12.5f
            isChecked = state.noCalorieCountingMode
            setOnCheckedChangeListener { _, checked ->
                state.noCalorieCountingMode = checked
                HeThongApp.repo.save()
                onChanged()
            }
        }
        inner.addView(noCountCb, UiHelpers.lpMatchWrap(0f, 6f, ctx))

        // Safety warning flag toggle (dizzy/pain -> forbid physical cards!)
        val rec = SystemEngine.getOrCreateDailyRecord(state, TimeUtils.nowVn().date)
        val dizzyCb = CheckBox(ctx).apply {
            text = "Hôm nay đang chóng mặt / đau khớp (cấm thẻ thể lực)"
            setTextColor(MetalPalette.SLATE_BRONZE)
            textSize = 12.5f
            isChecked = rec.healthDizzyOrPain
            setOnCheckedChangeListener { _, checked ->
                rec.healthDizzyOrPain = checked
                HeThongApp.repo.save()
                onChanged()
            }
        }
        inner.addView(dizzyCb, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        inner.addView(UiHelpers.button(ctx, "Dấu hiệu phải dừng tập & đi khám", MetallicButton.Style.GHOST) {
            showSystemNotice(
                ctx, "Dấu hiệu cảnh báo an toàn (Mục 12.5)",
                ScheduleCatalog.SAFETY_SIGNS.joinToString("\n• ", prefix = "• ") +
                    "\n\nLưu ý: Hệ thống KHÔNG bao giờ phạt bằng nhịn ăn, thức khuya, gây đau hay tiền bạc.",
                isWarning = true
            )
        }, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        inner.addView(UiHelpers.divider(ctx, 4f, 8f))
        inner.addView(UiHelpers.text(ctx, "Đồng bộ trạng thái thủ công", 12.5f, MetalPalette.TITANIUM_BRIGHT, bold = true))
        val xpIn = UiHelpers.input(ctx, "XP hiện tại", number = true, initial = state.xp.toString())
        val strIn = UiHelpers.input(ctx, "Thể lực", number = true, initial = state.strength.toString())
        val intIn = UiHelpers.input(ctx, "Trí tuệ", number = true, initial = state.intelligence.toString())
        val discIn = UiHelpers.input(ctx, "Kỷ luật", number = true, initial = state.discipline.toString())
        val cycleDateIn = UiHelpers.input(ctx, "Ngày 1 lượt (yyyy-MM-dd)", initial = state.cycleStartDateIso)

        val statRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("XP" to xpIn, "TL" to strIn, "TT" to intIn, "KL" to discIn).forEach { (lbl, ed) ->
            val col = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            col.addView(UiHelpers.text(ctx, lbl, 10.5f, MetalPalette.TEXT_MUTED, bold = true))
            col.addView(ed)
            statRow.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = MetalPalette.dpi(ctx, 4f)
            })
        }
        inner.addView(statRow, UiHelpers.lpMatchWrap(4f, 6f, ctx))
        inner.addView(UiHelpers.text(ctx, "Ngày bắt đầu lượt (yyyy-MM-dd)", 10.5f, MetalPalette.TEXT_MUTED))
        inner.addView(cycleDateIn, UiHelpers.lpMatchWrap(2f, 8f, ctx))

        inner.addView(UiHelpers.button(ctx, "Lưu đồng bộ", MetallicButton.Style.STEEL) {
            state.xp = (xpIn.text.toString().toIntOrNull() ?: state.xp).coerceAtLeast(0)
            state.strength = (strIn.text.toString().toIntOrNull() ?: state.strength).coerceAtLeast(0)
            state.intelligence = (intIn.text.toString().toIntOrNull() ?: state.intelligence).coerceAtLeast(0)
            state.discipline = (discIn.text.toString().toIntOrNull() ?: state.discipline).coerceAtLeast(0)
            try {
                TimeUtils.parseIso(cycleDateIn.text.toString().trim())
                state.cycleStartDateIso = cycleDateIn.text.toString().trim()
            } catch (_: Exception) {}
            HeThongApp.repo.save()
            Toast.makeText(ctx, "Đã lưu trạng thái", Toast.LENGTH_SHORT).show()
            onChanged()
        }, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        // Copy Markdown memory log
        inner.addView(UiHelpers.button(ctx, "Sao chép Nhật ký Markdown (Mục 13)", MetallicButton.Style.GHOST) {
            val md = HeThongApp.repo.buildMemoryMarkdown()
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("nhat-ky-he-thong", md))
            Toast.makeText(ctx, "Đã sao chép nhật ký Markdown", Toast.LENGTH_SHORT).show()
        }, UiHelpers.lpMatchWrap(0f, 6f, ctx))

        // Export JSON backup
        inner.addView(UiHelpers.button(ctx, "Sao chép JSON sao lưu toàn bộ", MetallicButton.Style.GHOST) {
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("he-thong-backup", HeThongApp.repo.exportJson()))
            Toast.makeText(ctx, "Đã sao chép JSON sao lưu", Toast.LENGTH_SHORT).show()
        }, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        // Recent log preview
        inner.addView(UiHelpers.text(ctx, "Nhật ký gần nhất:", 11.5f, MetalPalette.TITANIUM_BRIGHT, bold = true))
        val logText = state.logs.takeLast(8).reversed().joinToString("\n• ", prefix = if (state.logs.isEmpty()) "Chưa có dòng nào." else "• ")
        inner.addView(UiHelpers.text(ctx, logText, 11f, MetalPalette.TEXT_MUTED), UiHelpers.lpMatchWrap(4f, 10f, ctx))

        // Danger zone: Full reset / New Cycle
        inner.addView(UiHelpers.button(ctx, "Bắt đầu Lượt mới từ hôm nay (giữ BXH)", MetallicButton.Style.STEEL) {
            val today = TimeUtils.nowVn().date
            val curKcal = SystemEngine.mealTargetsForDate(state, today).values.sum()
            if (curKcal > state.persistedCalorieFloor) state.persistedCalorieFloor = curKcal
            state.cycleNumber += 1
            state.cycleStartDateIso = TimeUtils.formatIso(today)
            SystemEngine.addLog(state, TimeUtils.nowVn(), "bắt đầu lượt ${state.cycleNumber} từ hôm nay")
            HeThongApp.repo.save()
            close()
            onChanged()
        }, UiHelpers.lpMatchWrap(0f, 6f, ctx))

        inner.addView(UiHelpers.button(ctx, "Reset toàn bộ + Mùa giải mới", MetallicButton.Style.CRIMSON) {
            val msg = SystemEngine.executeReset(state, "Người chơi yêu cầu reset toàn bộ", TimeUtils.nowVn().date.minusDays(1), TimeUtils.nowVn(), fullSeasonReset = true)
            HeThongApp.repo.save()
            close()
            showSystemNotice(ctx, "Đã reset toàn bộ", msg, isWarning = true)
            onChanged()
        })

        d.show()
    }

    /** First-launch Onboarding dialog so user can cleanly align today's cycle date (28/11 Lượt 2 vs today 21/12) */
    fun showOnboardingDialog(ctx: Context, onReady: () -> Unit) {
        val state = HeThongApp.repo.state
        val today = TimeUtils.nowVn().date
        val (d, inner, close) = createMetalDialog(ctx, MetallicCardLayout.Finish.BRASS)
        d.setCancelable(false)
        inner.addView(UiHelpers.text(ctx, "HỆ THỐNG", 22f, MetalPalette.BRASS_BRIGHT, condensed = true))
        inner.addView(UiHelpers.text(ctx, "Cấu hình theo luatvalich.txt & bangxephang.txt", 12f, MetalPalette.TEXT_SECONDARY))
        inner.addView(UiHelpers.divider(ctx, 10f, 10f))
        inner.addView(UiHelpers.text(
            ctx,
            "Chào Người chơi! Lượt 2 trong tệp luật gốc chạy từ 28/11 đến 18/12/2026.\nHôm nay là ${TimeUtils.formatShort(today)}/${today.year}. Bạn muốn khởi chạy như thế nào?",
            13f, MetalPalette.TEXT_PRIMARY
        ))
        inner.addView(UiHelpers.button(ctx, "Bắt đầu Ngày 1/21 từ hôm nay (${TimeUtils.formatShort(today)})", MetallicButton.Style.BRASS_PRIMARY) {
            state.cycleStartDateIso = TimeUtils.formatIso(today)
            state.leaderboard = LeaderboardEngine.createSeason2State(2, "2026-11-28")
            state.onboardingCompleted = true
            HeThongApp.repo.save()
            close()
            onReady()
        }, UiHelpers.lpMatchWrap(14f, 8f, ctx))
        inner.addView(UiHelpers.button(ctx, "Giữ đúng mốc Lượt 2 gốc (28/11/2026)", MetallicButton.Style.STEEL) {
            state.cycleStartDateIso = "2026-11-28"
            state.leaderboard = LeaderboardEngine.createSeason2State(2, "2026-11-28")
            state.onboardingCompleted = true
            HeThongApp.repo.save()
            close()
            onReady()
        })
        d.show()
    }
}
