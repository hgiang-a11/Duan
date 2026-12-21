package vn.hethong.app.ui.fragments

import android.graphics.Color
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import vn.hethong.app.HeThongApp
import vn.hethong.app.data.FamiliarFood
import vn.hethong.app.data.MealType
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.engine.SystemEngine
import vn.hethong.app.engine.TimeUtils
import vn.hethong.app.ui.UiHelpers
import vn.hethong.app.ui.dialogs.MetalDialogs
import vn.hethong.app.ui.metal.MetallicButton
import vn.hethong.app.ui.metal.MetallicCardLayout
import vn.hethong.app.ui.metal.MetallicProgressBarView
import vn.hethong.app.ui.metal.MetallicSparklineView
import vn.hethong.app.ui.theme.MetalPalette

class FuelTrainFragment : Fragment() {

    private lateinit var content: LinearLayout
    private var restTimerEndMs: Long = 0L
    private var restLabel: TextView? = null
    private var selectedRoutine: String = ""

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
        if (!isAdded || restTimerEndMs <= 0L) return
        val remSec = ((restTimerEndMs - System.currentTimeMillis()) / 1000L).coerceAtLeast(0L)
        if (remSec <= 0L) {
            restLabel?.text = "Hết nghỉ — vào hiệp tiếp theo!"
            restTimerEndMs = 0L
        } else {
            restLabel?.text = "Nghỉ giữa hiệp: ${remSec}s"
        }
    }

    fun refresh() {
        if (!::content.isInitialized || !isAdded) return
        val ctx = requireContext()
        val state = HeThongApp.repo.state
        val now = TimeUtils.nowVn()
        val rec = SystemEngine.getOrCreateDailyRecord(state, now.date)
        val tpl = ScheduleCatalog.dayTemplateFor(now.date.dayOfWeek)
        val targets = SystemEngine.mealTargetsForDate(state, now.date)
        val effTarget = SystemEngine.effectiveDailyCalorieTarget(state, rec, now.date)

        if (selectedRoutine.isEmpty()) {
            selectedRoutine = tpl.workoutRoutineCode.ifEmpty { "A" }
        }
        content.removeAllViews()

        // 1. NUTRITION & CALORIE STUDIO
        content.addView(UiHelpers.sectionHeader(ctx, "Ăn uống (Mục 7)", if (state.noCalorieCountingMode) "Chế độ không đếm số" else "Đạm 60–75g/ngày"))
        val (calCard, calInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 14f, cornerDp = 16f)
        if (!state.noCalorieCountingMode) {
            val pct = if (effTarget > 0) (rec.totalCalories.toFloat() / effTarget).coerceIn(0f, 1f) else 0f
            val req80 = (effTarget * 0.8).toInt()
            val top = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.BOTTOM }
            top.addView(UiHelpers.text(ctx, "${TimeUtils.formatDotNumber(rec.totalCalories)}", 26f, MetalPalette.CHROME_WHITE, condensed = true))
            top.addView(UiHelpers.text(ctx, " / ${TimeUtils.formatDotNumber(effTarget)} kcal", 13.5f, MetalPalette.TEXT_SECONDARY))
            calInner.addView(top)
            val bar = MetallicProgressBarView(ctx).apply {
                progress = pct
                if (rec.totalCalories >= req80) {
                    fillBright = Color.parseColor("#92D6AE"); fillMid = MetalPalette.PATINA_SAGE; fillDark = MetalPalette.PATINA_SAGE_DARK
                }
            }
            calInner.addView(bar, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MetalPalette.dpi(ctx, 10f)).apply { topMargin = MetalPalette.dpi(ctx, 6f) })
            calInner.addView(UiHelpers.text(ctx, "Đủ calo khi ≥ ${TimeUtils.formatDotNumber(req80)} kcal (80%) · Ước lượng có thể lệch 20–30%", 11f, MetalPalette.TEXT_MUTED), UiHelpers.lpMatchWrap(4f, 8f, ctx))
        }

        MealType.values().forEach { m ->
            val entry = rec.meals[m.id]
            val target = targets[m] ?: 0
            val skipped = rec.skippedKeys.contains(m.id)
            val r = LinearLayout(ctx).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(0, MetalPalette.dpi(ctx, 6f), 0, MetalPalette.dpi(ctx, 6f))
            }
            val left = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
            left.addView(UiHelpers.text(ctx, "${m.label} (${m.windowLabel})", 13f, if (skipped && entry == null) MetalPalette.TEXT_MUTED else MetalPalette.TEXT_PRIMARY, bold = true))
            val sub = when {
                entry != null && state.noCalorieCountingMode -> "${entry.description} · ${entry.status}"
                entry != null -> "${entry.description} · ~${entry.calories}/$target kcal · ${entry.status}"
                skipped -> "Đã bỏ qua (qua giờ lúc mở)"
                else -> "Mục tiêu: $target kcal"
            }
            left.addView(UiHelpers.text(ctx, sub, 11.5f, MetalPalette.TEXT_SECONDARY))
            r.addView(left, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            val btn = UiHelpers.button(ctx, if (entry != null) "Sửa" else "Check", if (entry != null) MetallicButton.Style.SAGE else MetallicButton.Style.STEEL) {
                MetalDialogs.showMealDialog(ctx, m) { reply ->
                    MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Check bữa", reply)
                    refresh()
                }
            }
            btn.textSize = 11f
            btn.setPadding(MetalPalette.dpi(ctx, 12f), MetalPalette.dpi(ctx, 6f), MetalPalette.dpi(ctx, 12f), MetalPalette.dpi(ctx, 6f))
            r.addView(btn)
            calInner.addView(r)
            if (m != MealType.PHU_2) calInner.addView(UiHelpers.divider(ctx, 2f, 2f))
        }
        content.addView(calCard, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        // Add custom Familiar Food
        val (foodCard, foodInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.RECESSED_WELL, padDp = 12f, cornerDp = 14f)
        foodInner.addView(UiHelpers.text(ctx, "THÊM MÓN QUEN VÀO BỘ NHỚ", 11f, MetalPalette.BRASS_MID, bold = true))
        val fName = UiHelpers.input(ctx, "Tên món (vd: Bún bò tô vừa)")
        val fKcal = UiHelpers.input(ctx, "kcal", number = true)
        val fRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        fRow.addView(fName, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
        fRow.addView(fKcal, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
        fRow.addView(UiHelpers.button(ctx, "+", MetallicButton.Style.STEEL) {
            val nm = fName.text.toString().trim()
            val kc = fKcal.text.toString().toIntOrNull() ?: 0
            if (nm.isNotEmpty() && kc > 0) {
                state.familiarFoods.add(FamiliarFood(nm, kc, "1 phần", true))
                HeThongApp.repo.save()
                Toast.makeText(ctx, "Đã lưu món quen: $nm ($kc kcal)", Toast.LENGTH_SHORT).show()
                fName.setText(""); fKcal.setText("")
            }
        })
        foodInner.addView(fRow, UiHelpers.lpMatchWrap(6f, 0f, ctx))
        content.addView(foodCard, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        // 2. WORKOUT STUDIO (Mục 9 — A/B/C + Freeform + Rest Timer)
        content.addView(UiHelpers.sectionHeader(ctx, "Vận động & Tập luyện (Mục 9)", "Không áp luật 30'"))
        val (woCard, woInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.TITANIUM, padDp = 14f, cornerDp = 16f)

        // Routine selector chips A / B / C
        val tabRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        listOf("A" to "A · Đẩy", "B" to "B · Kéo", "C" to "C · Chân").forEach { (code, lbl) ->
            val b = UiHelpers.button(ctx, lbl, if (selectedRoutine == code) MetallicButton.Style.BRASS_PRIMARY else MetallicButton.Style.GHOST) {
                selectedRoutine = code
                refresh()
            }
            b.textSize = 11.5f
            tabRow.addView(b, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (code != "C") marginEnd = MetalPalette.dpi(ctx, 5f)
            })
        }
        woInner.addView(tabRow, UiHelpers.lpMatchWrap(0f, 8f, ctx))

        val (rTitle, exercises) = ScheduleCatalog.WORKOUT_ROUTINES[selectedRoutine]!!
        val sets = state.persistedWorkoutSets
        val boost = if (state.lastRoutineMaxRepsHit[selectedRoutine] == true) 2 else 0
        woInner.addView(UiHelpers.text(ctx, "$rTitle · Gợi ý $sets hiệp/bài" + if (boost > 0) " (+2 lần)" else "", 12.5f, MetalPalette.BRASS_BRIGHT, bold = true))

        val checks = mutableListOf<CheckBox>()
        exercises.forEach { ex ->
            val cb = CheckBox(ctx).apply {
                text = "${ex.name} — $sets×${ex.minReps + boost}–${ex.maxReps + boost} ${ex.unit}"
                setTextColor(MetalPalette.TEXT_PRIMARY)
                textSize = 12.5f
            }
            checks.add(cb)
            woInner.addView(cb)
            woInner.addView(UiHelpers.text(ctx, "     ${ex.tip}", 10.8f, MetalPalette.TEXT_MUTED))
        }
        val maxHitCb = CheckBox(ctx).apply {
            text = "Đạt đủ mức lần cao nhất mọi hiệp (buổi sau tăng +2)"
            setTextColor(MetalPalette.PATINA_SAGE)
            textSize = 12f
        }
        woInner.addView(maxHitCb, UiHelpers.lpMatchWrap(6f, 6f, ctx))

        // Rest timer bar (60-90s)
        val restTv = UiHelpers.text(ctx, if (restTimerEndMs > 0L) "Nghỉ giữa hiệp..." else "Đồng hồ nghỉ giữa hiệp (60–90s)", 12f, MetalPalette.TITANIUM_BRIGHT, bold = true)
        restLabel = restTv
        woInner.addView(restTv)
        val restBtns = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        restBtns.addView(UiHelpers.button(ctx, "Nghỉ 60s", MetallicButton.Style.GHOST) {
            restTimerEndMs = System.currentTimeMillis() + 60_000L
            tickTimers()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
        restBtns.addView(UiHelpers.button(ctx, "Nghỉ 90s", MetallicButton.Style.GHOST) {
            restTimerEndMs = System.currentTimeMillis() + 90_000L
            tickTimers()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        woInner.addView(restBtns, UiHelpers.lpMatchWrap(4f, 10f, ctx))

        woInner.addView(UiHelpers.button(ctx, "Hoàn thành buổi tập $selectedRoutine (+20 XP)", MetallicButton.Style.SAGE) {
            val doneCount = checks.count { it.isChecked }.coerceAtLeast(1)
            val msg = SystemEngine.logWorkout(
                state, "Tập $selectedRoutine ($doneCount bài × $sets hiệp)", 35,
                "SESSION", doneCount, selectedRoutine, maxHitCb.isChecked, now
            )
            HeThongApp.repo.save()
            MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Vận động", msg)
            refresh()
        })

        // Quick everyday activity logger
        woInner.addView(UiHelpers.divider(ctx, 12f, 8f))
        woInner.addView(UiHelpers.text(ctx, "Hoặc ghi nhanh vận động đời thường (≥10–15')", 11.5f, MetalPalette.TEXT_SECONDARY, bold = true))
        val freeDesc = UiHelpers.input(ctx, "Ví dụ: phụ khiêng đồ, chạy bộ, đi bộ nhanh")
        val freeMin = UiHelpers.input(ctx, "Phút", number = true, initial = "15")
        val fWoRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        fWoRow.addView(freeDesc, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 2f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
        fWoRow.addView(freeMin, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 0.8f))
        woInner.addView(fWoRow, UiHelpers.lpMatchWrap(4f, 6f, ctx))
        val kindRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        kindRow.addView(UiHelpers.button(ctx, "Nhẹ (+1 TL)", MetallicButton.Style.STEEL) {
            val d = freeDesc.text.toString().ifBlank { "Đi bộ / giãn cơ" }
            val m = freeMin.text.toString().toIntOrNull() ?: 15
            val msg = SystemEngine.logWorkout(state, d, m, "LIGHT", 0, "", false, now)
            HeThongApp.repo.save()
            MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Vận động", msg)
            refresh()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 6f) })
        kindRow.addView(UiHelpers.button(ctx, "Nặng / GDTC (+3 TL)", MetallicButton.Style.STEEL) {
            val d = freeDesc.text.toString().ifBlank { "Thể dục / khuân đồ" }
            val m = freeMin.text.toString().toIntOrNull() ?: 20
            val msg = SystemEngine.logWorkout(state, d, m, "HEAVY", 0, "", false, now)
            HeThongApp.repo.save()
            MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Vận động", msg)
            refresh()
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        woInner.addView(kindRow)
        content.addView(woCard, UiHelpers.lpMatchWrap(0f, 10f, ctx))

        // 3. SUNDAY WEIGHT TRACKER & BRUSHED METALLIC CHART
        val bmi = state.currentWeightKg / (1.68 * 1.68)
        content.addView(UiHelpers.sectionHeader(ctx, "Cân nặng (Mục 7.1)", "BMI ~${String.format("%.1f", bmi)}"))
        val (wCard, wInner) = UiHelpers.makeCard(ctx, MetallicCardLayout.Finish.BRASS, padDp = 14f, cornerDp = 16f)
        val chart = MetallicSparklineView(ctx).apply { entries = state.weightHistory }
        wInner.addView(chart, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, MetalPalette.dpi(ctx, 130f)))
        wInner.addView(UiHelpers.text(ctx, "Hiện tại: ${TimeUtils.formatWeight(state.currentWeightKg)} kg · Mục tiêu tăng lành mạnh: 0,3–0,5 kg/tuần", 12f, MetalPalette.TEXT_SECONDARY), UiHelpers.lpMatchWrap(4f, 8f, ctx))
        val wIn = UiHelpers.input(ctx, "Nhập số kg (vd: 37.4)", decimal = true)
        val wRow = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL }
        wRow.addView(wIn, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = MetalPalette.dpi(ctx, 8f) })
        wRow.addView(UiHelpers.button(ctx, "Ghi cân", MetallicButton.Style.BRASS_PRIMARY) {
            val kg = wIn.text.toString().replace(",", ".").toDoubleOrNull()
            if (kg != null && kg in 25.0..120.0) {
                val msg = SystemEngine.logWeight(state, kg, now)
                HeThongApp.repo.save()
                MetalDialogs.showSystemNotice(ctx, "[HỆ THỐNG] Cân nặng", msg)
                refresh()
            } else {
                Toast.makeText(ctx, "Nhập số kg hợp lệ (vd: 37.4)", Toast.LENGTH_SHORT).show()
            }
        })
        wInner.addView(wRow)
        content.addView(wCard, UiHelpers.lpMatchWrap(0f, 8f, ctx))
        tickTimers()
    }
}
