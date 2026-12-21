package vn.hethong.app.engine

import vn.hethong.app.data.ActivePenalty
import vn.hethong.app.data.ChallengeSession
import vn.hethong.app.data.DailyRecord
import vn.hethong.app.data.DeferredTask
import vn.hethong.app.data.MealEntry
import vn.hethong.app.data.MealType
import vn.hethong.app.data.PenaltyCategory
import vn.hethong.app.data.RngTable
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.data.StudySession
import vn.hethong.app.data.SystemState
import vn.hethong.app.data.TaskState
import vn.hethong.app.data.WeightEntry
import vn.hethong.app.data.WorkoutEntry
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.UUID
import kotlin.math.sqrt

data class DailyTaskItem(
    val key: String,
    val title: String,
    val subtitle: String,
    val state: TaskState,
    val category: String // "weight", "meal", "calorie", "study", "english", "workout", "side", "eod", "penalty"
)

data class EodResult(
    val summaryText: String,
    val errorsCount: Int,
    val errorsList: List<String>,
    val isPerfectDay: Boolean,
    val perfectRollDigits: Int?,
    val perfectRollItemLabel: String?,
    val drawnPenalties: List<ActivePenalty>,
    val drawExplanation: String,
    val leveledUp: Boolean,
    val newLevel: Int,
    val resetTriggered: Boolean,
    val resetReason: String,
    val needsConfirmMissedMeal: List<MealType> = emptyList(),
    val needsConfirmMissedStudy: Boolean = false,
    val weeklyReport: String? = null,
    val cycleCompleted: Boolean = false
)

object SystemEngine {

    // Caps from luatvalich.txt mục 12.3 & 12.7
    const val CAP_PHYSICAL_SETS = 3
    const val CAP_SCREEN_HOURS = 3
    const val CAP_STUDY_MINUTES = 45
    const val CAP_STUDY_PROBLEMS = 9

    /** Exact formula from mục 12.6: totalXP(L) = 50 * L * (L - 1) */
    fun totalXpForLevel(level: Int): Int {
        val l = level.coerceAtLeast(1)
        return 50 * l * (l - 1)
    }

    fun levelFromXp(xp: Int): Int {
        if (xp <= 0) return 1
        // 50 * L * (L - 1) <= xp  => L = floor((1 + sqrt(1 + 4 * xp / 50)) / 2)
        val disc = 1.0 + (4.0 * xp) / 50.0
        var l = ((1.0 + sqrt(disc)) / 2.0).toInt().coerceAtLeast(1)
        while (totalXpForLevel(l + 1) <= xp) l++
        while (l > 1 && totalXpForLevel(l) > xp) l--
        return l
    }

    fun rankLetterFromLevel(level: Int): String = when {
        level <= 4 -> "E"
        level <= 9 -> "D"
        level <= 14 -> "C"
        level <= 19 -> "B"
        level <= 24 -> "A"
        else -> "S"
    }

    fun xpProgressInLevel(xp: Int): Triple<Int, Int, Int> {
        val lvl = levelFromXp(xp)
        val curFloor = totalXpForLevel(lvl)
        val nextFloor = totalXpForLevel(lvl + 1)
        return Triple((xp - curFloor).coerceAtLeast(0), (nextFloor - curFloor).coerceAtLeast(1), lvl)
    }

    fun intelligenceBonusForStreak(streak: Int): Int = when {
        streak <= 0 -> 0
        streak <= 5 -> 2
        streak <= 10 -> 5
        streak <= 15 -> 9
        streak <= 20 -> 14
        streak <= 30 -> 20
        else -> 25
    }

    fun dayOfCycleFor(state: SystemState, date: LocalDate): Int {
        val start = TimeUtils.parseIso(state.cycleStartDateIso)
        return TimeUtils.daysBetween(start, date) + 1
    }

    fun weekOfCycleFor(dayOfCycle: Int): Int = when {
        dayOfCycle <= 7 -> 1
        dayOfCycle <= 14 -> 2
        else -> 3
    }

    fun getOrCreateDailyRecord(state: SystemState, date: LocalDate): DailyRecord {
        val iso = TimeUtils.formatIso(date)
        return state.dailyRecords.getOrPut(iso) {
            val dayNum = dayOfCycleFor(state, date)
            DailyRecord(dateIso = iso, dayOfCycle = dayNum)
        }
    }

    /** Per-meal target taking into account weekly progression, held week, and +200 kcal offset (mục 7.1) */
    fun mealTargetsForDate(state: SystemState, date: LocalDate): Map<MealType, Int> {
        val dayNum = dayOfCycleFor(state, date)
        val rawWeek = weekOfCycleFor(dayNum)
        val effectiveWeek = state.holdWeekLevel?.let { minOf(rawWeek, it) } ?: rawWeek
        val base = ScheduleCatalog.baseMealTargetsForWeek(effectiveWeek).toMutableMap()
        val baseTotal = base.values.sum()
        // Never let base total drop below persistedCalorieFloor (e.g., after reset!)
        if (state.persistedCalorieFloor > baseTotal) {
            val diff = state.persistedCalorieFloor - baseTotal
            val half = (diff / 2)
            base[MealType.PHU_1] = (base[MealType.PHU_1] ?: 0) + half
            base[MealType.PHU_2] = (base[MealType.PHU_2] ?: 0) + (diff - half)
        }
        // Apply weight-check offset (+200 split into 2 snacks)
        if (state.calorieOffsetPerDay > 0) {
            val half = state.calorieOffsetPerDay / 2
            base[MealType.PHU_1] = (base[MealType.PHU_1] ?: 0) + half
            base[MealType.PHU_2] = (base[MealType.PHU_2] ?: 0) + (state.calorieOffsetPerDay - half)
        }
        return base
    }

    fun effectiveDailyCalorieTarget(state: SystemState, record: DailyRecord, date: LocalDate): Int {
        val targets = mealTargetsForDate(state, date)
        val nonSkippedSum = targets.entries.filter { (m, _) -> !record.skippedKeys.contains(m.id) }.sumOf { it.value }
        return if (record.sickMode) (nonSkippedSum * 0.8).toInt() else nonSkippedSum
    }

    fun requiredMinCalories80(state: SystemState, record: DailyRecord, date: LocalDate): Int {
        val target = effectiveDailyCalorieTarget(state, record, date)
        return (target * 0.8).toInt()
    }

    fun addLog(state: SystemState, nowSnap: TimeUtils.ClockSnapshot, text: String) {
        val stamp = "${TimeUtils.formatShort(nowSnap.date)} ${TimeUtils.formatTime(nowSnap.time)}"
        state.logs.add("$stamp | $text")
        if (state.logs.size > 400) {
            state.logs.removeAt(0)
        }
    }

    fun addXp(state: SystemState, record: DailyRecord?, delta: Int): Boolean {
        val oldLevel = levelFromXp(state.xp)
        val nextXp = (state.xp + delta).coerceAtLeast(0)
        val actual = nextXp - state.xp
        state.xp = nextXp
        if (record != null) record.xpEarnedToday += actual
        val newLevel = levelFromXp(state.xp)
        if (newLevel > oldLevel) {
            state.pendingLevelRewards += (newLevel - oldLevel)
            return true
        }
        return false
    }

    /** Promote any overdue penalties from past dates into doubled Debt (mục 12.3) */
    fun processOverduePenalties(state: SystemState, nowSnap: TimeUtils.ClockSnapshot): List<String> {
        val todayIso = TimeUtils.formatIso(nowSnap.date)
        val nowMin = nowSnap.hour * 60 + nowSnap.minute
        val alerts = mutableListOf<String>()
        for (i in state.penalties.indices) {
            val p = state.penalties[i]
            if (p.completed || p.waived) continue
            val isPastDue = when {
                todayIso > p.dueDateIso -> true
                todayIso == p.dueDateIso && nowMin > (p.dueTimeMin + p.waitExtensions * 5) -> true
                else -> false
            }
            if (isPastDue) {
                val overdueDaysFromAssign = TimeUtils.daysBetween(TimeUtils.parseIso(p.dueDateIso), nowSnap.date).coerceAtLeast(1)
                if (overdueDaysFromAssign > p.overdueDays) {
                    val steps = overdueDaysFromAssign - p.overdueDays
                    var mult = p.multiplier
                    repeat(steps) { mult *= 2 }
                    val newDueDate = TimeUtils.formatIso(nowSnap.date)
                    val updated = p.copy(
                        isDebt = true,
                        multiplier = mult,
                        overdueDays = overdueDaysFromAssign,
                        dueDateIso = newDueDate,
                        dueTimeMin = 23 * 60 + 59
                    )
                    state.penalties[i] = updated
                    val def = ScheduleCatalog.penaltyCard(p.cardNumber)
                    alerts.add("Thẻ ${p.cardNumber} (${def.title}) quá hạn → thành NỢ ×$mult.")
                    addLog(state, nowSnap, "quá hạn | thẻ ${p.cardNumber} thành nợ ×$mult")
                }
            }
        }
        return alerts
    }

    /** Check current debt & reset warning status (mục 12.7) */
    data class DebtMetrics(
        val physicalSets: Int,
        val screenHours: Int,
        val studyMinutes: Int,
        val studyProblems: Int
    )

    fun computeActiveDebtMetrics(state: SystemState): DebtMetrics {
        var phys = 0
        var screen = 0
        var studyMin = 0
        var studyProb = 0
        state.penalties.filter { !it.completed && !it.waived && it.isDebt }.forEach { p ->
            when (p.cardNumber) {
                1, 2 -> phys += p.multiplier
                3 -> phys += p.multiplier // 1 card of plank 3×30s counts toward physical sets cap
                4 -> studyProb += 3 * p.multiplier
                6 -> studyMin += 20 * p.multiplier
                5 -> studyMin += 20 * p.multiplier // conservative equivalent
                7, 8 -> screen += p.multiplier
            }
        }
        return DebtMetrics(phys, screen, studyMin, studyProb)
    }

    fun computeAllActivePenaltyLoad(state: SystemState): DebtMetrics {
        var phys = 0
        var screen = 0
        var studyMin = 0
        var studyProb = 0
        state.penalties.filter { !it.completed && !it.waived }.forEach { p ->
            when (p.cardNumber) {
                1, 2, 3 -> phys += p.multiplier
                4 -> studyProb += 3 * p.multiplier
                5, 6 -> studyMin += 20 * p.multiplier
                7, 8 -> screen += p.multiplier
            }
        }
        return DebtMetrics(phys, screen, studyMin, studyProb)
    }

    fun getResetWarnings(state: SystemState): List<String> {
        val warnings = mutableListOf<String>()
        if (state.xp in 1..60) {
            warnings.add("XP thấp (${state.xp} ≤ 60) — cẩn thận tụt về 0!")
        }
        val d = computeActiveDebtMetrics(state)
        if (d.physicalSets >= 2) warnings.add("Nợ thể lực ${d.physicalSets}/$CAP_PHYSICAL_SETS hiệp")
        if (d.screenHours >= 2) warnings.add("Nợ màn hình ${d.screenHours}/$CAP_SCREEN_HOURS giờ")
        if (d.studyMinutes >= 30) warnings.add("Nợ học thêm ${d.studyMinutes}/$CAP_STUDY_MINUTES phút")
        if (d.studyProblems >= 5) warnings.add("Nợ bài tập ${d.studyProblems}/$CAP_STUDY_PROBLEMS bài")
        if (state.errorStreak >= 2) warnings.add("Chuỗi lỗi liên tiếp ${state.errorStreak} ngày (3 ngày mở Vùng trừng phạt)")
        return warnings
    }

    /** Opening day logic (mục 3 & 11): mark tasks already past frame as skipped (⏭) */
    fun openDay(state: SystemState, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): Pair<DailyRecord, List<String>> {
        processOverduePenalties(state, nowSnap)
        val record = getOrCreateDailyRecord(state, nowSnap.date)
        val tpl = ScheduleCatalog.dayTemplateFor(nowSnap.date.dayOfWeek)
        val openMin = nowSnap.hour * 60 + nowSnap.minute
        val skippedLabels = mutableListOf<String>()

        if (record.openedAtMin == null) {
            record.openedAtMin = openMin
            // Meals skip if strictly past windowEnd + 30 min
            MealType.values().forEach { m ->
                if (openMin > m.onTimeEndMin && !record.meals.containsKey(m.id)) {
                    record.skippedKeys.add(m.id)
                    skippedLabels.add(m.label)
                }
            }
            // Main study skip if past end of window
            if (openMin > tpl.mainStudyEndMin && !record.mainStudyDone && record.mainStudySession == null) {
                if (!hasPendingDeferredFor(state, "hoc_chinh", nowSnap.date)) {
                    record.skippedKeys.add("hoc_chinh")
                    skippedLabels.add("học chính ${tpl.mainSubject}")
                    if (tpl.hasEnglish && !record.englishDone && !hasPendingDeferredFor(state, "tieng_anh", nowSnap.date)) {
                        record.skippedKeys.add("tieng_anh")
                        skippedLabels.add("Tiếng Anh")
                    }
                }
            }
            // Side study (T4, T6, T7 from day 8)
            if (tpl.isSideEligible && record.dayOfCycle >= 8 && tpl.sideStudyEndMin != null) {
                if (openMin > tpl.sideStudyEndMin && !record.sideStudyDone && record.sideStudySession == null) {
                    if (!hasPendingDeferredFor(state, "mon_phu", nowSnap.date)) {
                        record.skippedKeys.add("mon_phu")
                        skippedLabels.add("môn phụ")
                    }
                }
            }
            // Workout skip if past window end
            if (openMin > tpl.workoutEndMin && !record.workoutDone) {
                if (!hasPendingDeferredFor(state, "van_dong", nowSnap.date)) {
                    record.skippedKeys.add("van_dong")
                    skippedLabels.add("vận động")
                }
            }

            // Update persisted workout sets (Week 1 = 2 sets, Week 2-3 = 3 sets)
            val week = weekOfCycleFor(record.dayOfCycle)
            val recSets = if (week >= 2) 3 else 2
            if (recSets > state.persistedWorkoutSets) {
                state.persistedWorkoutSets = recSets
            }

            val calTarget = effectiveDailyCalorieTarget(state, record, nowSnap.date)
            val calMin80 = (calTarget * 0.8).toInt()
            val logBody = buildString {
                append("mở hệ thống | Ngày ${record.dayOfCycle}/21")
                if (skippedLabels.isNotEmpty()) {
                    append(" | bỏ qua vì đã qua giờ: ${skippedLabels.joinToString(", ")}")
                    append(" | mục tiêu calo hôm nay ${TimeUtils.formatDotNumber(calTarget)} (đủ từ ${TimeUtils.formatDotNumber(calMin80)})")
                }
            }
            addLog(state, nowSnap, logBody)
        }
        return record to skippedLabels
    }

    private fun ensureOpened(state: SystemState, nowSnap: TimeUtils.ClockSnapshot): DailyRecord {
        val record = getOrCreateDailyRecord(state, nowSnap.date)
        if (record.openedAtMin == null) {
            openDay(state, nowSnap)
        }
        return record
    }

    fun hasPendingDeferredFor(state: SystemState, taskKey: String, date: LocalDate): Boolean {
        val iso = TimeUtils.formatIso(date)
        return state.deferredTasks.any { it.taskKey == taskKey && it.dueDateIso == iso && !it.completed }
    }

    fun isTaskDeferredFromYesterday(state: SystemState, taskKey: String, date: LocalDate): Boolean =
        hasPendingDeferredFor(state, taskKey, date)

    fun isSideSubjectDue(record: DailyRecord, date: LocalDate): Boolean {
        val tpl = ScheduleCatalog.dayTemplateFor(date.dayOfWeek)
        return tpl.isSideEligible && record.dayOfCycle >= 8
    }

    /** Check Meal (mục 7.3) */
    fun logMeal(
        state: SystemState,
        mealType: MealType,
        calories: Int,
        description: String,
        hasProtein: Boolean = true,
        customTimeMin: Int? = null,
        photoRef: String = "",
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()
    ): String {
        val record = ensureOpened(state, nowSnap)
        val targets = mealTargetsForDate(state, nowSnap.date)
        val target = targets[mealType] ?: 400
        val checkedMin = customTimeMin ?: (nowSnap.hour * 60 + nowSnap.minute)
        val selfReported = customTimeMin != null
        val wasSkipped = record.skippedKeys.contains(mealType.id)

        // Reverse previous XP/STR if re-logging same meal
        record.meals[mealType.id]?.let { old ->
            state.xp = (state.xp - old.xpEarned).coerceAtLeast(0)
            state.strength = (state.strength - old.strEarned).coerceAtLeast(0)
            record.xpEarnedToday -= old.xpEarned
            record.strEarnedToday -= old.strEarned
        }

        val onTime = !wasSkipped && checkedMin in mealType.onTimeStartMin..mealType.onTimeEndMin
        val status: String
        var xp = 0
        var str = 0
        val ratio = if (target > 0) calories.toDouble() / target else 1.0

        if (state.noCalorieCountingMode) {
            status = "ĐẠT"
            if (mealType.isMain) {
                xp += 10; str += 2
            } else {
                xp += 5; str += 1
            }
        } else if (mealType.isMain) {
            when {
                ratio >= 0.8 -> { status = "ĐẠT"; xp += 10; str += 2 }
                ratio >= 0.6 -> { status = "GẦN ĐẠT"; xp += 5; str += 1 }
                else -> { status = "CHƯA ĐẠT" }
            }
        } else {
            status = "ĐẠT"
            xp += 5; str += 1
        }
        if (onTime && xp > 0) xp += 5

        val entry = MealEntry(
            mealType = mealType,
            calories = calories.coerceAtLeast(0),
            description = description.trim().ifEmpty { mealType.label },
            checkedAtMin = checkedMin,
            status = status,
            onTime = onTime,
            xpEarned = xp,
            strEarned = str,
            hasProtein = hasProtein,
            photoRef = photoRef,
            selfReportedTime = selfReported
        )
        record.meals[mealType.id] = entry
        val leveled = addXp(state, record, xp)
        state.strength += str
        record.strEarnedToday += str

        // 100% daily calorie bonus -> Thể lực +2 (once per day)
        val effTarget = effectiveDailyCalorieTarget(state, record, nowSnap.date)
        var fullCalBonus = false
        if (!state.noCalorieCountingMode && !record.fullCalorieBonusGranted && record.totalCalories >= effTarget && effTarget > 0) {
            record.fullCalorieBonusGranted = true
            state.strength += 2
            record.strEarnedToday += 2
            fullCalBonus = true
        }

        val lowEst = TimeUtils.roundToNearest5AwayFromZero(calories * 0.85)
        val highEst = TimeUtils.roundToNearest5AwayFromZero(calories * 1.15)
        val remainMeals = MealType.values().filter {
            !record.meals.containsKey(it.id) && !record.skippedKeys.contains(it.id)
        }.joinToString(", ") { it.label.replace("Ăn ", "") }.ifEmpty { "Không còn" }

        val logLine = "${mealType.id} | ${entry.description} ~$calories/$target kcal | $status | +$xp XP" +
            (if (selfReported) " (tự ghi ${TimeUtils.formatTimeMinutes(checkedMin)})" else "")
        addLog(state, nowSnap, logLine)

        val sb = StringBuilder()
        val icon = when (status) { "ĐẠT" -> "✅"; "GẦN ĐẠT" -> "⚠"; else -> "✖" }
        sb.append("[HỆ THỐNG] $icon ${mealType.label}: $status")
        if (!state.noCalorieCountingMode) {
            sb.append(" — ~$calories kcal ($lowEst–$highEst) / $target")
        }
        sb.append('\n')
        sb.append("${entry.description}. +$xp XP · Thể lực +$str")
        if (onTime && xp > 0) sb.append(" (đúng giờ)")
        if (fullCalBonus) sb.append(" · Đủ 100% calo +2 TL!")
        if (leveled) sb.append(" · ▲ LÊN CẤP ${levelFromXp(state.xp)}!")
        if (mealType.isMain && !hasProtein) {
            sb.append("\nNhắc nhẹ: bữa chính nên có ít nhất 1 món đạm (trứng, thịt, cá, đậu phụ, sữa).")
        }
        if (!state.noCalorieCountingMode && status == "GẦN ĐẠT") {
            val need = (target * 0.8).toInt() - calories
            if (need > 0) sb.append("\nCần bù khoảng ~$need kcal ở bữa sau.")
        }
        sb.append('\n')
        if (!state.noCalorieCountingMode) {
            sb.append("Hôm nay: ${TimeUtils.formatDotNumber(record.totalCalories)}/${TimeUtils.formatDotNumber(effTarget)} kcal · ")
        }
        sb.append("Còn: $remainMeals")
        return sb.toString()
    }

    /** Deadline override (mục 8.2 & 11) */
    fun setDeadlineOverride(state: SystemState, subject: String, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val record = ensureOpened(state, nowSnap)
        val clean = subject.trim().ifEmpty { "Dự án lớp" }
        record.deadlineOverrideSubject = clean
        record.skippedKeys.remove("hoc_chinh")
        addLog(state, nowSnap, "deadline | đổi học chính hôm nay sang $clean")
        return "[HỆ THỐNG] Đã chuyển học chính hôm nay sang deadline: $clean. Vẫn áp dụng bắt đầu–xong và luật 30 phút."
    }

    /** Start Study (mục 8.2 & 10) */
    fun startStudy(
        state: SystemState,
        isSide: Boolean,
        subject: String,
        topic: String,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        epochMs: Long = System.currentTimeMillis()
    ): String {
        val record = ensureOpened(state, nowSnap)
        val tpl = ScheduleCatalog.dayTemplateFor(nowSnap.date.dayOfWeek)
        val expected = record.deadlineOverrideSubject ?: tpl.mainSubject
        val actualSubj = subject.trim().ifEmpty { if (isSide) "Lập trình" else expected }

        val session = StudySession(
            isSide = isSide,
            subject = actualSubj,
            topic = topic.trim().ifEmpty { "Tự học theo lịch" },
            startEpochMs = epochMs,
            startMinOfDay = nowSnap.hour * 60 + nowSnap.minute,
            isDeadlineOverride = !isSide && record.deadlineOverrideSubject != null
        )
        if (isSide) {
            record.sideStudySession = session
            record.skippedKeys.remove("mon_phu")
        } else {
            record.mainStudySession = session
            record.skippedKeys.remove("hoc_chinh")
        }
        val label = if (isSide) "bắt đầu phụ" else "bắt đầu học"
        addLog(state, nowSnap, "$label | $actualSubj – ${session.topic}")
        val minAfter30 = TimeUtils.formatTimeMinutes(session.startMinOfDay + 30)

        val mismatchNote = if (!isSide && record.deadlineOverrideSubject == null &&
            !expected.lowercase().contains(actualSubj.lowercase().take(3)) &&
            !actualSubj.lowercase().contains(expected.lowercase().take(3))
        ) {
            "\nLưu ý: lịch hôm nay là $expected. Nếu có hạn nộp, dùng \"deadline $actualSubj\"."
        } else ""

        return "[HỆ THỐNG] Bắt đầu ${if (isSide) "môn phụ" else "học chính"}: $actualSubj — ${session.topic}.\n" +
            "Luật 30 phút: hoàn thành sau $minAfter30.$mismatchNote"
    }

    /** Finish Study with strict 30-min rule & anti-cheat fake-check (mục 8.2 & 10) */
    fun finishStudy(
        state: SystemState,
        isSide: Boolean,
        correctCount: Int = 0,
        totalQuestions: Int = 0,
        photoHash: String = "",
        quickAnswerDone: Boolean = false,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        epochMs: Long = System.currentTimeMillis()
    ): Pair<Boolean, String> {
        val record = ensureOpened(state, nowSnap)
        val session = if (isSide) record.sideStudySession else record.mainStudySession
        if (session == null) {
            return false to "[HỆ THỐNG] Chưa có buổi bắt đầu ${if (isSide) "môn phụ" else "học chính"}. Gửi \"bắt đầu ${if (isSide) "phụ" else "học"}\" trước."
        }
        if (session.completed) {
            return false to "[HỆ THỐNG] Buổi học này đã được xác nhận hoàn thành."
        }

        // Duplicate photo check -> fake check
        if (photoHash.isNotEmpty() && state.usedPhotoHashes.contains(photoHash)) {
            return false to triggerFakeCheck(state, record, nowSnap, "Ảnh trùng với ảnh đã nộp trước đó")
        }

        val elapsedMin = ((epochMs - session.startEpochMs) / 60_000L).toInt().coerceAtLeast(0)
        if (elapsedMin < 30) {
            val newWarnings = session.earlyFinishWarnings + 1
            val updated = session.copy(earlyFinishWarnings = newWarnings)
            if (isSide) record.sideStudySession = updated else record.mainStudySession = updated
            return if (newWarnings >= 2) {
                false to triggerFakeCheck(state, record, nowSnap, "Gửi xong sớm dưới 30 phút lần 2 trong cùng buổi ($elapsedMin')")
            } else {
                val readyAt = TimeUtils.formatTimeMinutes(session.startMinOfDay + 30)
                false to "[HỆ THỐNG] Mới $elapsedMin phút. Làm tiếp, gửi lại sau $readyAt. (Lần đầu chưa tính lỗi; lần 2 sẽ là check giả!)"
            }
        }

        if (photoHash.isNotEmpty()) state.usedPhotoHashes.add(photoHash)
        val tpl = ScheduleCatalog.dayTemplateFor(nowSnap.date.dayOfWeek)
        val onTime = if (isSide) {
            val st = tpl.sideStudyStartMin ?: session.startMinOfDay
            !record.skippedKeys.contains("mon_phu") && kotlin.math.abs(session.startMinOfDay - st) <= 60
        } else {
            !record.skippedKeys.contains("hoc_chinh") && kotlin.math.abs(session.startMinOfDay - tpl.mainStudyStartMin) <= 60
        }

        val isAnswerBased = session.subject.lowercase().contains("toán") || session.subject.lowercase().contains("lập trình")
        var xp = if (isSide) 15 else 20
        var intel = 1 // base +1 TT for main/side study
        if (onTime) xp += 5
        var streakNote = ""

        if (isAnswerBased && totalQuestions > 0) {
            val ratio = correctCount.toDouble() / totalQuestions
            if (ratio >= 0.8) xp += 10
            // Correct streak calculation (mục 12.6)
            val wrong = (totalQuestions - correctCount).coerceAtLeast(0)
            if (wrong == 0) {
                state.correctStreak += correctCount
            } else {
                // If user submits summary with wrong answers, worst-case streak ends at 0 unless we know order.
                // Let user log exact streak or reset conservatively when any wrong exists:
                state.correctStreak = 0
            }
            val streakBonus = intelligenceBonusForStreak(state.correctStreak)
            intel += streakBonus
            streakNote = if (streakBonus > 0) " · chuỗi đúng ${state.correctStreak} (+$streakBonus TT)" else " · chuỗi đúng về 0"
        } else if (!isAnswerBased) {
            // Non-fixed-answer subjects: Triết, Vẽ, Đồ họa get +2 extra TT (mục 12.6)
            intel += 2
            if (quickAnswerDone) {
                xp += 5
                intel += 1
            }
        }

        val doneSession = session.copy(
            completed = true,
            durationMinutes = elapsedMin,
            correctCount = correctCount,
            totalQuestions = totalQuestions,
            photoHash = photoHash,
            quickAnswerDone = quickAnswerDone
        )
        if (isSide) record.sideStudySession = doneSession else record.mainStudySession = doneSession
        // Mark deferred done if applicable
        markDeferredCompleted(state, if (isSide) "mon_phu" else "hoc_chinh", nowSnap.date)

        val leveled = addXp(state, record, xp)
        state.intelligence += intel
        record.intEarnedToday += intel

        val logKind = if (isSide) "xong phụ" else "xong học"
        val scorePart = if (isAnswerBased && totalQuestions > 0) " $correctCount/$totalQuestions đúng" else ""
        addLog(state, nowSnap, "$logKind | ${session.subject} $elapsedMin'$scorePart | đạt | +$xp XP · TT +$intel")

        val extra = if (leveled) "\n▲ LÊN CẤP ${levelFromXp(state.xp)}! Hãy chọn thưởng lên cấp." else ""
        return true to "[HỆ THỐNG] ✅ Xong ${if (isSide) "môn phụ" else "học chính"}: ${session.subject} ($elapsedMin'$scorePart)\n" +
            "+$xp XP · Trí tuệ +$intel$streakNote${if (onTime) " (đúng giờ)" else ""}$extra"
    }

    /** Alternative exact grading submission for Toán/Lập trình (per-problem true/false order!) */
    fun finishStudyWithAnswers(
        state: SystemState,
        isSide: Boolean,
        results: List<Boolean>,
        photoHash: String = "",
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        epochMs: Long = System.currentTimeMillis()
    ): Pair<Boolean, String> {
        val record = ensureOpened(state, nowSnap)
        val session = (if (isSide) record.sideStudySession else record.mainStudySession)
            ?: return false to "[HỆ THỐNG] Chưa có buổi bắt đầu."
        val elapsedMin = ((epochMs - session.startEpochMs) / 60_000L).toInt().coerceAtLeast(0)
        if (elapsedMin < 30 || (photoHash.isNotEmpty() && state.usedPhotoHashes.contains(photoHash))) {
            return finishStudy(state, isSide, 0, 0, photoHash, false, nowSnap, epochMs)
        }
        // Compute exact sequential streak matching mục 12.6 example!
        var streak = state.correctStreak
        results.forEach { ok -> streak = if (ok) streak + 1 else 0 }
        val correct = results.count { it }
        val total = results.size
        // Temporarily override via custom finish
        val oldStreak = state.correctStreak
        val res = finishStudy(state, isSide, correct, total, photoHash, false, nowSnap, epochMs)
        if (res.first) {
            // Recompute exact streak & delta TT from previous streak logic
            val appliedBonus = if (total > 0 && correct == total) {
                intelligenceBonusForStreak(oldStreak + correct)
            } else 0
            val exactBonus = intelligenceBonusForStreak(streak)
            val diff = exactBonus - appliedBonus
            state.correctStreak = streak
            state.intelligence += diff
            record.intEarnedToday += diff
            val corrected = res.second.replace("chuỗi đúng về 0", "chuỗi đúng $streak (+$exactBonus TT)")
            return true to corrected
        }
        return res
    }

    /** Trigger fake check (mục 10): 2 errors, −30 XP, open Vùng trừng phạt */
    fun triggerFakeCheck(state: SystemState, record: DailyRecord, nowSnap: TimeUtils.ClockSnapshot, reason: String): String {
        record.fakeCheckCount += 1
        state.xp = (state.xp - 30).coerceAtLeast(0)
        record.xpEarnedToday -= 30
        state.penaltyZoneActive = true
        state.penaltyZoneReason = "Check giả: $reason (${TimeUtils.formatShort(nowSnap.date)})"
        addLog(state, nowSnap, "CHECK GIẢ | $reason | +2 lỗi · −30 XP · mở Vùng trừng phạt")
        return "[HỆ THỐNG] ⚠ CHECK GIẢ: $reason.\n+2 lỗi · −30 XP (XP còn ${state.xp}) · Đã mở VÙNG TRỪNG PHẠT."
    }

    /** Check English 15' (mục 8.1 & 12.6) */
    fun checkEnglish(
        state: SystemState,
        note: String,
        photoHash: String = "",
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()
    ): String {
        val record = ensureOpened(state, nowSnap)
        if (record.englishDone) return "[HỆ THỐNG] Tiếng Anh hôm nay đã hoàn thành rồi."
        if (photoHash.isNotEmpty() && state.usedPhotoHashes.contains(photoHash)) {
            return triggerFakeCheck(state, record, nowSnap, "Ảnh Tiếng Anh trùng ảnh cũ")
        }
        if (photoHash.isNotEmpty()) state.usedPhotoHashes.add(photoHash)
        val tpl = ScheduleCatalog.dayTemplateFor(nowSnap.date.dayOfWeek)
        val curMin = nowSnap.hour * 60 + nowSnap.minute
        val onTime = !record.skippedKeys.contains("tieng_anh") &&
            curMin in (tpl.mainStudyStartMin - 60)..(tpl.mainStudyEndMin + 60)
        val xp = 10 + if (onTime) 5 else 0
        record.englishDone = true
        record.englishNote = note.ifEmpty { "App Tiếng Anh 15'" }
        record.englishOnTime = onTime
        record.englishPhotoHash = photoHash
        markDeferredCompleted(state, "tieng_anh", nowSnap.date)
        val leveled = addXp(state, record, xp)
        state.intelligence += 1
        record.intEarnedToday += 1
        addLog(state, nowSnap, "tiếng anh | ${record.englishNote} | đạt | +$xp XP · TT +1")
        return "[HỆ THỐNG] ✅ Tiếng Anh: đạt (${record.englishNote}). +$xp XP · Trí tuệ +1" +
            (if (onTime) " (đúng giờ)" else "") +
            (if (leveled) "\n▲ LÊN CẤP ${levelFromXp(state.xp)}!" else "")
    }

    /** Check Workout / Exercise (mục 9 & 9.1) — NO 30-min rule! */
    fun logWorkout(
        state: SystemState,
        description: String,
        durationMinutes: Int,
        kind: String, // "SESSION", "HEAVY", "LIGHT"
        exercisesCompleted: Int = 0,
        routineCode: String = "",
        maxRepsHit: Boolean = false,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()
    ): String {
        val record = ensureOpened(state, nowSnap)
        val tpl = ScheduleCatalog.dayTemplateFor(nowSnap.date.dayOfWeek)
        val curMin = nowSnap.hour * 60 + nowSnap.minute
        val onTime = !record.skippedKeys.contains("van_dong") &&
            curMin in (tpl.workoutStartMin - 60)..(tpl.workoutEndMin + 60)

        val baseXp = if (kind == "SESSION") 20 else 10
        val xp = baseXp + if (onTime) 5 else 0
        val str = when (kind) {
            "SESSION" -> exercisesCompleted.coerceIn(1, 4)
            "HEAVY" -> 3
            else -> 1
        }

        val entry = WorkoutEntry(
            description = description.trim().ifEmpty { "Vận động" },
            durationMinutes = durationMinutes.coerceAtLeast(1),
            kind = kind,
            exercisesCompleted = exercisesCompleted,
            maxRepsHit = maxRepsHit,
            routineCode = routineCode,
            xpEarned = xp,
            strEarned = str,
            onTime = onTime
        )
        record.workouts.add(entry)
        if (routineCode.isNotEmpty()) {
            state.lastRoutineMaxRepsHit[routineCode] = maxRepsHit
        }
        markDeferredCompleted(state, "van_dong", nowSnap.date)

        val leveled = addXp(state, record, xp)
        state.strength += str
        record.strEarnedToday += str

        addLog(state, nowSnap, "check vận động | ${entry.description} (${durationMinutes}') | đạt | +$xp XP · TL +$str")
        val nextTip = if (routineCode.isNotEmpty() && maxRepsHit) {
            "\nTốt! Buổi $routineCode tiếp theo gợi ý +2 lần hoặc lên biến thể khó hơn."
        } else ""
        return "[HỆ THỐNG] ✅ Vận động: đạt — ${entry.description} (${durationMinutes}').\n" +
            "+$xp XP · Thể lực +$str${if (onTime) " (đúng giờ)" else ""}$nextTip" +
            (if (leveled) "\n▲ LÊN CẤP ${levelFromXp(state.xp)}!" else "")
    }

    /** Sunday Weigh-in & Weekly Calorie Adjustment (mục 7.1 & 12.6) */
    fun logWeight(state: SystemState, kg: Double, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val record = ensureOpened(state, nowSnap)
        val prev = state.weightHistory.lastOrNull()?.kg ?: 37.0
        val delta = ((kg - prev) * 100).toInt() / 100.0
        record.weighedIn = true
        record.weightKg = kg
        state.weightHistory.add(WeightEntry(TimeUtils.formatIso(nowSnap.date), kg, delta))

        var xpMsg = ""
        val adjMsg: String
        when {
            delta < 0.2 -> {
                state.calorieOffsetPerDay += 200
                state.noGainWeeksConsecutive += 1
                adjMsg = "Tăng dưới 0,2 kg → cộng +200 kcal/ngày (chia vào 2 bữa phụ) từ đầu tuần kế tiếp."
            }
            delta <= 0.7 -> {
                state.noGainWeeksConsecutive = 0
                state.holdWeekLevel = null
                val leveled = addXp(state, record, 50)
                xpMsg = " · +50 XP" + if (leveled) " ▲ LÊN CẤP!" else ""
                adjMsg = "Đạt tốc độ lành mạnh (0,2–0,7 kg/tuần) → tiếp tục theo bảng năng lượng."
            }
            else -> {
                state.noGainWeeksConsecutive = 0
                state.holdWeekLevel = weekOfCycleFor(record.dayOfCycle)
                adjMsg = "Tăng trên 0,7 kg → giữ nguyên mức tuần hiện tại, chưa tăng thêm."
            }
        }
        val doctorNote = if (state.noGainWeeksConsecutive >= 2) {
            "\n⚠ Cảnh báo sức khỏe: 2 tuần liền không tăng cân — nên đi khám (xét nghiệm máu, tiêu hóa)."
        } else ""
        val deltaStr = (if (delta >= 0) "+" else "") + TimeUtils.formatWeight(delta)
        addLog(state, nowSnap, "cân | ${TimeUtils.formatWeight(kg)} kg ($deltaStr)")
        return "[HỆ THỐNG] ⚖ Cân nặng: ${TimeUtils.formatWeight(kg)} kg ($deltaStr kg so với ${TimeUtils.formatWeight(prev)} kg)$xpMsg\n$adjMsg$doctorNote"
    }

    /** Defer a non-meal task using Thẻ hoãn (mục 11 & 12.6) */
    fun deferTask(
        state: SystemState,
        taskKey: String,
        reason: String,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()
    ): String {
        val record = ensureOpened(state, nowSnap)
        if (taskKey in MealType.values().map { it.id }) {
            return "[HỆ THỐNG] Không dùng Thẻ hoãn cho bữa ăn."
        }
        if (state.getItemCount(vn.hethong.app.data.ItemType.HOAN) <= 0) {
            return "[HỆ THỐNG] Không còn Thẻ hoãn."
        }
        // Cannot re-defer a task deferred from yesterday!
        if (hasPendingDeferredFor(state, taskKey, nowSnap.date)) {
            return "[HỆ THỐNG] Việc này đã hoãn 1 lần hôm trước rồi, không thể hoãn tiếp."
        }
        if (record.deferredKeys.containsKey(taskKey)) {
            return "[HỆ THỐNG] Việc này đã được hoãn trong hôm nay."
        }
        val label = when (taskKey) {
            "hoc_chinh" -> "Học chính"
            "tieng_anh" -> "Tiếng Anh"
            "van_dong" -> "Vận động"
            "mon_phu" -> "Môn phụ"
            else -> return "[HỆ THỐNG] Chọn việc cần hoãn: hoc_chinh, tieng_anh, van_dong, mon_phu."
        }
        state.addItem(vn.hethong.app.data.ItemType.HOAN, -1)
        val cleanReason = reason.trim().ifEmpty { "Bận đột xuất" }
        record.deferredKeys[taskKey] = cleanReason
        val tomorrowIso = TimeUtils.formatIso(nowSnap.date.plusDays(1))
        state.deferredTasks.add(
            DeferredTask(
                taskKey = taskKey,
                label = label,
                reason = cleanReason,
                fromDateIso = TimeUtils.formatIso(nowSnap.date),
                dueDateIso = tomorrowIso
            )
        )
        addLog(state, nowSnap, "dùng vật phẩm | Thẻ hoãn: $label – $cleanReason | còn: ${state.getItemCount(vn.hethong.app.data.ItemType.HOAN)}")
        return "[HỆ THỐNG] ⏸ Đã hoãn $label sang ngày mai (${TimeUtils.formatShort(nowSnap.date.plusDays(1))}). Còn Thẻ hoãn ×${state.getItemCount(vn.hethong.app.data.ItemType.HOAN)}."
    }

    private fun markDeferredCompleted(state: SystemState, taskKey: String, date: LocalDate) {
        val iso = TimeUtils.formatIso(date)
        state.deferredTasks.indices.forEach { i ->
            val d = state.deferredTasks[i]
            if (d.taskKey == taskKey && d.dueDateIso == iso && !d.completed) {
                state.deferredTasks[i] = d.copy(completed = true)
            }
        }
    }

    /** Sick Mode (mục 11) */
    fun activateSickMode(state: SystemState, description: String, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val record = ensureOpened(state, nowSnap)
        record.sickMode = true
        record.sickNote = description.trim().ifEmpty { "Mệt, cần nghỉ" }
        state.consecutiveSickDays += 1
        val doc = if (state.consecutiveSickDays > 2) "\n⚠ Đã ốm quá 2 ngày liên tiếp — nên đi khám bác sĩ." else ""
        addLog(state, nowSnap, "ốm | ${record.sickNote} | giữ ăn 80% calo, không tính lỗi việc khác")
        return "[HỆ THỐNG] Đã bật chế độ ỐM (${record.sickNote}). Hôm nay giữ ăn uống (mục tiêu 80% calo) và nghỉ ngơi; không xét lỗi học/tập/reset 3–4.$doc"
    }

    /** Complete a penalty card (mục 12.2) */
    fun completePenalty(state: SystemState, cardNumber: Int, proof: String, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val idx = state.penalties.indexOfFirst { !it.completed && !it.waived && it.cardNumber == cardNumber }
        if (idx < 0) return "[HỆ THỐNG] Không tìm thấy thẻ phạt số $cardNumber đang chờ."
        val p = state.penalties[idx]
        val nowMin = nowSnap.hour * 60 + nowSnap.minute
        // Physical card safety check (mục 12.5): warn after 22:30
        if (cardNumber in 1..3 && nowMin > 22 * 60 + 30) {
            return "[HỆ THỐNG] ⚠ Luật an toàn: không làm thẻ thể lực sau 22:30. Hãy nghỉ ngơi và hoàn thành vào ngày mai."
        }
        state.penalties[idx] = p.copy(completed = true, proofNote = proof.ifEmpty { "Đã hoàn thành" })
        addLog(state, nowSnap, "xong phạt | thẻ $cardNumber${if (proof.isNotEmpty()) " ($proof)" else ""}")
        return "[HỆ THỐNG] ✅ Đã hoàn thành Thẻ phạt $cardNumber (${ScheduleCatalog.penaltyCard(cardNumber).title})."
    }

    /** Waive penalty using Thẻ miễn phạt (mục 12.6) */
    fun waivePenaltyWithItem(state: SystemState, cardNumber: Int, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        if (state.getItemCount(vn.hethong.app.data.ItemType.MIEN_PHAT) <= 0) {
            return "[HỆ THỐNG] Bạn không có Thẻ miễn phạt."
        }
        val idx = state.penalties.indexOfFirst { !it.completed && !it.waived && it.cardNumber == cardNumber }
        if (idx < 0) return "[HỆ THỐNG] Không tìm thấy thẻ phạt/nợ số $cardNumber."
        state.addItem(vn.hethong.app.data.ItemType.MIEN_PHAT, -1)
        state.penalties[idx] = state.penalties[idx].copy(waived = true, proofNote = "Miễn bằng Thẻ miễn phạt")
        addLog(state, nowSnap, "dùng vật phẩm | Thẻ miễn phạt: xóa thẻ $cardNumber | còn: ${state.getItemCount(vn.hethong.app.data.ItemType.MIEN_PHAT)}")
        return "[HỆ THỐNG] Đã xóa Thẻ phạt $cardNumber bằng Thẻ miễn phạt. Còn ×${state.getItemCount(vn.hethong.app.data.ItemType.MIEN_PHAT)}."
    }

    /** Use Thẻ chờ đợi (+5 min deadline) */
    fun useWaitCardOnPenalty(state: SystemState, cardNumber: Int, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        if (state.getItemCount(vn.hethong.app.data.ItemType.CHO_DOI) <= 0) {
            return "[HỆ THỐNG] Bạn không có Thẻ chờ đợi."
        }
        val idx = state.penalties.indexOfFirst { !it.completed && !it.waived && it.cardNumber == cardNumber }
        if (idx < 0) return "[HỆ THỐNG] Không tìm thấy thẻ phạt số $cardNumber."
        val p = state.penalties[idx]
        state.addItem(vn.hethong.app.data.ItemType.CHO_DOI, -1)
        val ext = p.waitExtensions + 1
        state.penalties[idx] = p.copy(waitExtensions = ext)
        val newDue = TimeUtils.formatTimeMinutes(p.dueTimeMin + ext * 5)
        addLog(state, nowSnap, "dùng vật phẩm | Thẻ chờ đợi: thẻ $cardNumber lùi hạn +5' → $newDue")
        return "[HỆ THỐNG] Đã cộng +5 phút cho Thẻ phạt $cardNumber (hạn mới $newDue). Còn Thẻ chờ đợi ×${state.getItemCount(vn.hethong.app.data.ItemType.CHO_DOI)}."
    }

    fun useWaitCardOnChallenge(state: SystemState, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val record = getOrCreateDailyRecord(state, nowSnap.date)
        val ch = record.activeChallenge
        if (ch == null || ch.finished) return "[HỆ THỐNG] Không có thử thách đang chạy."
        if (state.getItemCount(vn.hethong.app.data.ItemType.CHO_DOI) <= 0) return "[HỆ THỐNG] Bạn không có Thẻ chờ đợi."
        state.addItem(vn.hethong.app.data.ItemType.CHO_DOI, -1)
        record.activeChallenge = ch.copy(waitExtensions = ch.waitExtensions + 1)
        addLog(state, nowSnap, "dùng vật phẩm | Thẻ chờ đợi: +5' thử thách ${ch.type}")
        return "[HỆ THỐNG] Đã cộng +5 phút vào quỹ giờ thử thách ${ch.type}."
    }

    fun useHintCard(state: SystemState, problemLabel: String, tier: Int, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val record = getOrCreateDailyRecord(state, nowSnap.date)
        if (record.activeChallenge != null && !record.activeChallenge!!.finished) {
            return "[HỆ THỐNG] Không được dùng Thẻ gợi ý bài trong lượt Thử thách!"
        }
        if (tier == 1) {
            if (state.getItemCount(vn.hethong.app.data.ItemType.GOI_Y) <= 0) {
                return "[HỆ THỐNG] Không còn Thẻ gợi ý bài."
            }
            state.addItem(vn.hethong.app.data.ItemType.GOI_Y, -1)
            addLog(state, nowSnap, "dùng vật phẩm | Thẻ gợi ý bài: $problemLabel (nấc 1)")
        } else {
            addLog(state, nowSnap, "dùng vật phẩm | Thẻ gợi ý bài: $problemLabel (nấc 2)")
        }
        val match = ScheduleCatalog.PRACTICE_PROBLEMS.firstOrNull {
            problemLabel.lowercase().contains(it.topic.lowercase()) || problemLabel.lowercase().contains(it.subject.lowercase())
        }
        val hintText = if (match != null) {
            if (tier == 1) "Nấc 1 (${match.topic}): ${match.hint1}" else "Nấc 2 (${match.topic}): ${match.hint2}"
        } else {
            if (tier == 1) "Nấc 1: Xác định dạng bài, liệt kê dữ kiện và chọn công thức/cấu trúc điều khiển gốc."
            else "Nấc 2: Chia bài thành từng bước biến đổi nhỏ, kiểm tra điều kiện biên/mẫu số (không có đáp số cuối)."
        }
        return "[HỆ THỐNG] 💡 $hintText"
    }

    /** Claim level-up reward (mục 12.6 — never Miễn phạt!) */
    fun claimLevelReward(state: SystemState, type: vn.hethong.app.data.ItemType, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        if (state.pendingLevelRewards <= 0) return "[HỆ THỐNG] Hiện không có lượt chọn thưởng lên cấp."
        if (type == vn.hethong.app.data.ItemType.MIEN_PHAT) {
            return "[HỆ THỐNG] Thẻ miễn phạt không nằm trong thưởng lên cấp (chỉ có khi quay ngày hoàn hảo 94–99)."
        }
        state.pendingLevelRewards -= 1
        state.addItem(type, 1)
        addLog(state, nowSnap, "chọn thưởng lên cấp | ${type.title}")
        return "[HỆ THỐNG] Đã nhận ${type.title} ×1 (hiện có ×${state.getItemCount(type)}). Lượt chọn còn lại: ${state.pendingLevelRewards}."
    }

    /** Start Challenge Card (mục 12.9) */
    fun startChallenge(
        state: SystemState,
        requestedType: String?, // null = random from RNG table
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        epochMs: Long = System.currentTimeMillis()
    ): Pair<Boolean, String> {
        val record = ensureOpened(state, nowSnap)
        if (record.challengeUsed) return false to "[HỆ THỐNG] Mỗi ngày chỉ dùng tối đa 1 Thẻ thử thách."
        if (state.getItemCount(vn.hethong.app.data.ItemType.THU_THACH) <= 0) {
            return false to "[HỆ THỐNG] Không còn Thẻ thử thách."
        }
        val safeForPhysical = !record.sickMode && !record.healthDizzyOrPain &&
            nowSnap.hour * 60 + nowSnap.minute <= 22 * 60 + 30 &&
            record.totalCalories >= requiredMinCalories80(state, record, nowSnap.date)

        var chosenType = requestedType?.trim()
        var rollInfo = ""
        if (chosenType.isNullOrEmpty() || chosenType.equals("ngẫu nhiên", ignoreCase = true)) {
            val (r, c) = nowSnap.rollRowCol()
            val cur = RngTable.Cursor(r, c)
            var d = cur.nextDigit()
            while (d == 4 && !safeForPhysical) {
                d = cur.nextDigit()
            }
            chosenType = when (d) {
                0, 1 -> "Toán"
                2, 3 -> "Lập trình"
                4 -> "Thể lực"
                5 -> "Tiếng Anh"
                6 -> "Triết"
                7 -> "Vẽ nhanh"
                8 -> "Gõ phím"
                else -> "Toán" // 9 = player picks, default Toán in UI prompt
            }
            rollInfo = " (dòng ${String.format("%02d", r)} cột $c → số $d)"
        }
        if (chosenType == "Thể lực" && !safeForPhysical) {
            return false to "[HỆ THỐNG] ⚠ Không an toàn để mở thử thách Thể lực lúc này (đang đói, ốm, mệt hoặc sau 22:30)."
        }
        val pair = ScheduleCatalog.CHALLENGE_TYPES.firstOrNull {
            it.first.equals(chosenType, ignoreCase = true) || chosenType.lowercase().contains(it.first.lowercase().take(4))
        } ?: ScheduleCatalog.CHALLENGE_TYPES.first()

        state.addItem(vn.hethong.app.data.ItemType.THU_THACH, -1)
        record.challengeUsed = true
        record.activeChallenge = ChallengeSession(
            dateIso = TimeUtils.formatIso(nowSnap.date),
            type = pair.first,
            startEpochMs = epochMs,
            totalAllowedMinutes = pair.second
        )
        val endMin = nowSnap.hour * 60 + nowSnap.minute + pair.second
        addLog(state, nowSnap, "mở thử thách ${pair.first} | quỹ ${pair.second}'$rollInfo")
        return true to "[HỆ THỐNG] ⚔ Bắt đầu thử thách ${pair.first}$rollInfo — Quỹ giờ ${pair.second}' (đến ${TimeUtils.formatTimeMinutes(endMin)}).\nẢi 1: cần hoàn thành 3 thử thách (5 XP/bài)."
    }

    fun recordChallengeTaskDone(
        state: SystemState,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        epochMs: Long = System.currentTimeMillis()
    ): String {
        val record = ensureOpened(state, nowSnap)
        val ch = record.activeChallenge ?: return "[HỆ THỐNG] Không có thử thách đang chạy."
        if (ch.finished) return "[HỆ THỐNG] Thử thách hôm nay đã kết thúc."
        val allowedMs = (ch.totalAllowedMinutes + ch.waitExtensions * 5) * 60_000L
        if (epochMs - ch.startEpochMs > allowedMs) {
            record.activeChallenge = ch.copy(finished = true)
            return "[HỆ THỐNG] Hết giờ! Thử thách ${ch.type} đã dừng. Tổng +${ch.totalXpEarned} XP · +${ch.totalStatEarned} chỉ số."
        }
        val xpGain = ch.xpPerTaskForStage(ch.currentStage)
        var newDone = ch.stageTasksDone + 1
        var newStage = ch.currentStage
        var statGain = 0
        var finished = false
        val req = ch.tasksRequiredForStage(ch.currentStage)

        if (newDone >= req) {
            statGain = 1
            if (ch.type == "Thể lực") {
                state.strength += 1
                record.strEarnedToday += 1
            } else {
                state.intelligence += 1
                record.intEarnedToday += 1
            }
            if (newStage >= ch.maxStages) {
                finished = true
            } else {
                newStage += 1
                newDone = 0
            }
        }
        addXp(state, record, xpGain)
        record.activeChallenge = ch.copy(
            currentStage = newStage,
            stageTasksDone = newDone,
            totalXpEarned = ch.totalXpEarned + xpGain,
            totalStatEarned = ch.totalStatEarned + statGain,
            finished = finished
        )
        val statName = if (ch.type == "Thể lực") "Thể lực" else "Trí tuệ"
        val msg = when {
            finished -> "[HỆ THỐNG] ★ PHÁ ĐẢO TẤT CẢ ${ch.maxStages} ẢI ${ch.type}! +$xpGain XP (+$statGain $statName). Tổng: +${ch.totalXpEarned + xpGain} XP."
            statGain > 0 -> "[HỆ THỐNG] ★ QUA ẢI ${ch.currentStage}! +$xpGain XP · $statName +1. Mở Ải $newStage (${ch.tasksRequiredForStage(newStage)} bài, ${ch.xpPerTaskForStage(newStage)} XP/bài)."
            else -> "[HỆ THỐNG] Đạt bài $newDone/$req Ải ${ch.currentStage} (+$xpGain XP)."
        }
        if (finished) addLog(state, nowSnap, "thử thách ${ch.type} | phá đảo | +${ch.totalXpEarned + xpGain} XP · $statName +${ch.totalStatEarned + statGain}")
        return msg
    }

    fun finishChallengeEarly(state: SystemState, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        val record = ensureOpened(state, nowSnap)
        val ch = record.activeChallenge ?: return "[HỆ THỐNG] Không có thử thách đang chạy."
        record.activeChallenge = ch.copy(finished = true)
        addLog(state, nowSnap, "thử thách ${ch.type} | dừng ở ải ${ch.currentStage} | +${ch.totalXpEarned} XP · +${ch.totalStatEarned} chỉ số")
        return "[HỆ THỐNG] Kết thúc thử thách ${ch.type}: +${ch.totalXpEarned} XP · +${ch.totalStatEarned} chỉ số."
    }

    /** Close Punishment Zone (mục 12.4) */
    fun closePenaltyZone(state: SystemState, nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()): String {
        if (!state.penaltyZoneActive) return "[HỆ THỐNG] Vùng trừng phạt không mở."
        val pendingCount = state.penalties.count { !it.completed && !it.waived }
        if (pendingCount > 0) {
            return "[HỆ THỐNG] Vẫn còn $pendingCount thẻ phạt chưa xong. Hoàn thành trước khi đóng Vùng trừng phạt."
        }
        val rec = getOrCreateDailyRecord(state, nowSnap.date)
        if (!rec.makeupStudyDone) {
            return "[HỆ THỐNG] Cần hoàn thành 30 phút học bù môn bị lỡ trước khi đóng Vùng trừng phạt."
        }
        state.penaltyZoneActive = false
        state.penaltyZoneReason = ""
        addLog(state, nowSnap, "xong vùng phạt | đã đóng Vùng trừng phạt")
        return "[HỆ THỐNG] ✅ Đã đóng Vùng trừng phạt."
    }

    /** Build exact ordered task list for UI & CLI (mục 15) */
    fun buildDailyTasks(state: SystemState, date: LocalDate): List<DailyTaskItem> {
        val record = getOrCreateDailyRecord(state, date)
        val tpl = ScheduleCatalog.dayTemplateFor(date.dayOfWeek)
        val targets = mealTargetsForDate(state, date)
        val list = mutableListOf<DailyTaskItem>()

        // Sunday weigh-in first
        if (date.dayOfWeek == DayOfWeek.SUNDAY) {
            list.add(
                DailyTaskItem(
                    key = "can",
                    title = "Cân nặng sáng CN",
                    subtitle = if (record.weighedIn && record.weightKg != null) "${TimeUtils.formatWeight(record.weightKg!!)} kg" else "Sau vệ sinh, trước ăn",
                    state = if (record.weighedIn) TaskState.DONE else TaskState.PENDING,
                    category = "weight"
                )
            )
        }

        // 5 meals
        MealType.values().forEach { m ->
            val entry = record.meals[m.id]
            val target = targets[m] ?: 0
            val st = when {
                entry != null -> TaskState.DONE
                record.skippedKeys.contains(m.id) -> TaskState.SKIPPED
                else -> TaskState.PENDING
            }
            val sub = when {
                entry != null && state.noCalorieCountingMode -> "Đã ăn (${entry.status})"
                entry != null -> "~${entry.calories}/$target kcal · ${entry.status}"
                st == TaskState.SKIPPED -> "Bỏ qua (qua giờ lúc mở)"
                state.noCalorieCountingMode -> m.windowLabel
                else -> "${m.windowLabel} — $target kcal"
            }
            list.add(DailyTaskItem(m.id, m.label, sub, st, "meal"))
        }

        // Total calories >= 80%
        val effTarget = effectiveDailyCalorieTarget(state, record, date)
        val req80 = (effTarget * 0.8).toInt()
        val calDone = if (state.noCalorieCountingMode) {
            MealType.values().filter { it.isMain && !record.skippedKeys.contains(it.id) }.all { record.meals.containsKey(it.id) }
        } else {
            record.totalCalories >= req80
        }
        list.add(
            DailyTaskItem(
                key = "calo",
                title = if (state.noCalorieCountingMode) "Đủ bữa chính" else "Đủ calo (≥80%)",
                subtitle = if (state.noCalorieCountingMode) "Chế độ không đếm số kcal"
                else "${TimeUtils.formatDotNumber(record.totalCalories)} / ${TimeUtils.formatDotNumber(effTarget)} kcal (cần ≥${TimeUtils.formatDotNumber(req80)})",
                state = if (calDone) TaskState.DONE else if (record.eodCompleted) TaskState.MISSED else TaskState.PENDING,
                category = "calorie"
            )
        )

        // Main study
        val mainSubj = record.deadlineOverrideSubject ?: tpl.mainSubject
        val mainState = when {
            record.mainStudyDone -> TaskState.DONE
            record.deferredKeys.containsKey("hoc_chinh") -> TaskState.DEFERRED
            record.skippedKeys.contains("hoc_chinh") -> TaskState.SKIPPED
            record.eodCompleted -> TaskState.MISSED
            else -> TaskState.PENDING
        }
        val mainSub = when {
            record.mainStudyDone -> "${record.mainStudySession!!.subject} ${record.mainStudySession!!.durationMinutes}'"
            record.mainStudySession != null -> "Đang học ${record.mainStudySession!!.subject} (${record.mainStudySession!!.topic})"
            mainState == TaskState.DEFERRED -> "Đã hoãn: ${record.deferredKeys["hoc_chinh"]}"
            mainState == TaskState.SKIPPED -> "Bỏ qua (qua giờ)"
            else -> "${TimeUtils.formatTimeMinutes(tpl.mainStudyStartMin)} — $mainSubj${if (tpl.isLightStudy) "" else " 45'"}"
        }
        list.add(DailyTaskItem("hoc_chinh", if (tpl.isLightStudy) "Học nhẹ" else "Học chính", mainSub, mainState, "study"))

        // English (except Sunday)
        if (tpl.hasEnglish) {
            val engState = when {
                record.englishDone -> TaskState.DONE
                record.deferredKeys.containsKey("tieng_anh") -> TaskState.DEFERRED
                record.skippedKeys.contains("tieng_anh") -> TaskState.SKIPPED
                record.eodCompleted -> TaskState.MISSED
                else -> TaskState.PENDING
            }
            val engSub = when {
                record.englishDone -> record.englishNote
                engState == TaskState.DEFERRED -> "Đã hoãn: ${record.deferredKeys["tieng_anh"]}"
                engState == TaskState.SKIPPED -> "Bỏ qua (qua giờ)"
                else -> "App hoặc lớp online (T2, T3)"
            }
            list.add(DailyTaskItem("tieng_anh", "Tiếng Anh 15'", engSub, engState, "english"))
        }

        // Workout
        val woState = when {
            record.workoutDone -> TaskState.DONE
            record.deferredKeys.containsKey("van_dong") -> TaskState.DEFERRED
            record.skippedKeys.contains("van_dong") -> TaskState.SKIPPED
            record.eodCompleted -> TaskState.MISSED
            else -> TaskState.PENDING
        }
        val woSub = when {
            record.workoutDone -> record.workouts.joinToString(" · ") { "${it.description} (${it.durationMinutes}')" }
            woState == TaskState.DEFERRED -> "Đã hoãn: ${record.deferredKeys["van_dong"]}"
            woState == TaskState.SKIPPED -> "Bỏ qua (qua giờ)"
            else -> "Gợi ý: ${tpl.workoutSuggestion} (10–15'+ bất kỳ)"
        }
        list.add(DailyTaskItem("van_dong", "Vận động", woSub, woState, "workout"))

        // Side subject (T4, T6, T7 from day 8)
        if (isSideSubjectDue(record, date)) {
            val sideState = when {
                record.sideStudyDone -> TaskState.DONE
                record.deferredKeys.containsKey("mon_phu") -> TaskState.DEFERRED
                record.skippedKeys.contains("mon_phu") -> TaskState.SKIPPED
                record.eodCompleted -> TaskState.MISSED
                else -> TaskState.PENDING
            }
            val sideSub = when {
                record.sideStudyDone -> "${record.sideStudySession!!.subject} ${record.sideStudySession!!.durationMinutes}'"
                record.sideStudySession != null -> "Đang học ${record.sideStudySession!!.subject}"
                sideState == TaskState.DEFERRED -> "Đã hoãn: ${record.deferredKeys["mon_phu"]}"
                sideState == TaskState.SKIPPED -> "Bỏ qua (qua giờ)"
                else -> "${TimeUtils.formatTimeMinutes(tpl.sideStudyStartMin ?: 9 * 60 + 15)} — Lập trình / Đồ họa 30'"
            }
            list.add(DailyTaskItem("mon_phu", "Môn phụ", sideSub, sideState, "side"))
        }

        // End of day
        val eodTimeLabel = TimeUtils.formatTimeMinutes(tpl.eodMin + record.eodWaitExtensions * 5)
        list.add(
            DailyTaskItem(
                key = "eod",
                title = "Check cuối ngày",
                subtitle = if (record.eodCompleted) "Đã tổng kết (${record.eodErrorsCount} lỗi)" else "Giờ dự kiến $eodTimeLabel (hạn 23:59)",
                state = if (record.eodCompleted) TaskState.DONE else TaskState.PENDING,
                category = "eod"
            )
        )

        // Active penalties / debt at bottom
        state.penalties.filter { !it.completed && !it.waived }.forEach { p ->
            val def = ScheduleCatalog.penaltyCard(p.cardNumber)
            val prefix = if (p.isDebt) "NỢ ×${p.multiplier}" else "Phạt"
            val dueStr = "${TimeUtils.formatTimeMinutes(p.dueTimeMin + p.waitExtensions * 5)} ${TimeUtils.formatShort(TimeUtils.parseIso(p.dueDateIso))}"
            val qty = if (p.multiplier > 1) " (×${p.multiplier})" else ""
            list.add(
                DailyTaskItem(
                    key = "penalty_${p.id}",
                    title = "$prefix — Thẻ ${p.cardNumber}$qty",
                    subtitle = "${def.title} · hạn $dueStr",
                    state = TaskState.PENDING,
                    category = "penalty"
                )
            )
        }
        return list
    }

    /** End-of-day Summary, Penalty Card Draw, Perfect Day Roll, and Reset Check (mục 12) */
    fun runEndOfDay(
        state: SystemState,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn(),
        isCatchUp: Boolean = false,
        confirmNoMainMealsAte: Set<MealType> = emptySet(),
        confirmActuallyAteMainMeals: Set<MealType> = emptySet(),
        confirmDidNotStudy: Boolean = false,
        confirmStudiedForgotCheck: Boolean = false,
        skipConfirmationPrompt: Boolean = false,
        updateLeaderboard: Boolean = true,
        forcedRowCol: Pair<Int, Int>? = null
    ): EodResult {
        val targetDate = if (isCatchUp) nowSnap.date.minusDays(1) else nowSnap.date
        val record = getOrCreateDailyRecord(state, targetDate)
        val tpl = ScheduleCatalog.dayTemplateFor(targetDate.dayOfWeek)
        val oldXp = state.xp
        val oldLevel = levelFromXp(oldXp)

        // 1. Check Reset #3/#4 confirmation prompts (mục 12.7) before wiping anything!
        val missedMainMeals = MealType.values().filter { m ->
            m.isMain && !record.meals.containsKey(m.id) &&
                !record.skippedKeys.contains(m.id) &&
                !confirmActuallyAteMainMeals.contains(m) &&
                !confirmNoMainMealsAte.contains(m)
        }
        val mainStudyMissingUnresolved = !record.sickMode &&
            !record.mainStudyDone &&
            !record.skippedKeys.contains("hoc_chinh") &&
            !record.deferredKeys.containsKey("hoc_chinh") &&
            record.deadlineOverrideSubject == null &&
            !confirmDidNotStudy && !confirmStudiedForgotCheck

        if (!skipConfirmationPrompt && !record.sickMode && (missedMainMeals.isNotEmpty() || mainStudyMissingUnresolved)) {
            return EodResult(
                summaryText = "[HỆ THỐNG] Cần xác nhận trước khi chốt tổng kết để tránh reset nhầm.",
                errorsCount = 0, errorsList = emptyList(), isPerfectDay = false,
                perfectRollDigits = null, perfectRollItemLabel = null,
                drawnPenalties = emptyList(), drawExplanation = "",
                leveledUp = false, newLevel = oldLevel,
                resetTriggered = false, resetReason = "",
                needsConfirmMissedMeal = missedMainMeals,
                needsConfirmMissedStudy = mainStudyMissingUnresolved
            )
        }

        // 2. Count errors (mục 12.1)
        val errors = mutableListOf<String>()
        if (record.fakeCheckCount > 0) {
            repeat(record.fakeCheckCount) {
                errors.add("Check giả (lỗi 1/2)")
                errors.add("Check giả (lỗi 2/2)")
            }
        }
        MealType.values().filter { it.isMain }.forEach { m ->
            if (!record.meals.containsKey(m.id) && !record.skippedKeys.contains(m.id)) {
                errors.add("Thiếu ${m.label}")
            }
        }
        val req80 = requiredMinCalories80(state, record, targetDate)
        val calOk = if (state.noCalorieCountingMode) {
            MealType.values().filter { it.isMain && !record.skippedKeys.contains(it.id) }.all { record.meals.containsKey(it.id) }
        } else record.totalCalories >= req80
        if (!calOk) errors.add("Thiếu năng lượng")

        if (!record.sickMode) {
            if (!record.mainStudyDone && !record.skippedKeys.contains("hoc_chinh") && !record.deferredKeys.containsKey("hoc_chinh")) {
                errors.add(if (tpl.isLightStudy) "Thiếu học nhẹ" else "Thiếu học chính")
            }
            if (tpl.hasEnglish && !record.englishDone && !record.skippedKeys.contains("tieng_anh") && !record.deferredKeys.containsKey("tieng_anh")) {
                errors.add("Thiếu Tiếng Anh")
            }
            if (!record.workoutDone && !record.skippedKeys.contains("van_dong") && !record.deferredKeys.containsKey("van_dong")) {
                errors.add("Thiếu vận động")
            }
            if (isSideSubjectDue(record, targetDate) && !record.sideStudyDone && !record.skippedKeys.contains("mon_phu") && !record.deferredKeys.containsKey("mon_phu")) {
                errors.add("Thiếu môn phụ")
            }
            // Any deferred task from yesterday still incomplete today -> 1 error each (mục 11)
            val iso = TimeUtils.formatIso(targetDate)
            state.deferredTasks.filter { it.dueDateIso == iso && !it.completed }.forEach { dt ->
                errors.add("Không hoàn thành việc đã hoãn: ${dt.label}")
            }
        }
        if (isCatchUp) {
            errors.add("Bỏ check cuối ngày đúng hạn (tổng kết bù)")
        }

        // Check reset conditions (mục 12.7)
        val debt = computeActiveDebtMetrics(state)
        val resetReason: String? = when {
            state.xp <= 0 && (record.fakeCheckCount > 0 || state.logs.any { it.contains("−20 XP") || it.contains("−30 XP") }) -> "Mất hết XP về 0"
            debt.physicalSets >= CAP_PHYSICAL_SETS || debt.screenHours >= CAP_SCREEN_HOURS ||
                debt.studyMinutes >= CAP_STUDY_MINUTES || debt.studyProblems >= CAP_STUDY_PROBLEMS -> "Nợ chạm trần quy định"
            !record.sickMode && confirmNoMainMealsAte.isNotEmpty() -> "Bỏ bữa chính (${confirmNoMainMealsAte.joinToString(", ") { it.label }})"
            !record.sickMode && confirmDidNotStudy -> "Không học chính cả ngày (${TimeUtils.formatShort(targetDate)})"
            else -> null
        }

        if (resetReason != null) {
            val resetText = executeReset(state, resetReason, targetDate, nowSnap)
            return EodResult(
                summaryText = resetText,
                errorsCount = errors.size, errorsList = errors, isPerfectDay = false,
                perfectRollDigits = null, perfectRollItemLabel = null,
                drawnPenalties = emptyList(), drawExplanation = "",
                leveledUp = false, newLevel = 1,
                resetTriggered = true, resetReason = resetReason
            )
        }

        // Compute leaderboard first (single clock call!) so perfect-day roll reuses cursor!
        val cursor: RngTable.Cursor = if (updateLeaderboard) {
            LeaderboardEngine.computeUpToNow(
                lb = state.leaderboard,
                yourXp = state.xp,
                nowSnap = nowSnap,
                forcedRowCol = forcedRowCol
            )
        } else {
            val (r, c) = forcedRowCol ?: nowSnap.rollRowCol()
            RngTable.Cursor(r, c)
        }

        record.eodCompleted = true
        record.eodIsCatchUp = isCatchUp
        record.eodErrorsCount = errors.size
        record.eodErrorList = errors.toMutableList()

        val drawnPenalties = mutableListOf<ActivePenalty>()
        var drawExplanation = ""
        var perfectDigits: Int? = null
        var perfectItemLabel: String? = null
        val isPerfect = errors.isEmpty()

        if (isPerfect) {
            // Perfect Day (mục 12.6 & 12.3): +30 XP, Kỷ luật +1, errorStreak=0, erase 1 oldest debt, roll 2 RNG digits!
            addXp(state, record, 30)
            state.discipline += 1
            record.discEarnedToday += 1
            state.perfectStreak += 1
            state.errorStreak = 0
            if (!record.sickMode) state.consecutiveSickDays = 0

            // Erase 1 oldest debt card
            val oldestDebtIdx = state.penalties.indexOfFirst { !it.completed && !it.waived && it.isDebt }
            if (oldestDebtIdx >= 0) {
                state.penalties[oldestDebtIdx] = state.penalties[oldestDebtIdx].copy(waived = true, proofNote = "Xóa nợ nhờ ngày hoàn hảo")
            }

            // Roll 2 digits from RNG cursor
            val roll = cursor.nextTwoDigits()
            perfectDigits = roll
            val rolledItem = when (roll) {
                in 0..29 -> null
                in 30..49 -> vn.hethong.app.data.ItemType.CHO_DOI
                in 50..67 -> vn.hethong.app.data.ItemType.GOI_Y
                in 68..81 -> vn.hethong.app.data.ItemType.HOAN
                in 82..93 -> vn.hethong.app.data.ItemType.THU_THACH
                else -> vn.hethong.app.data.ItemType.MIEN_PHAT
            }
            if (rolledItem != null) {
                state.addItem(rolledItem, 1)
                perfectItemLabel = rolledItem.title
            } else {
                perfectItemLabel = "Ô trống"
            }
            record.perfectRollInfo = String.format("%02d → %s", roll, perfectItemLabel)
            addLog(state, nowSnap, "quay thẻ ngày hoàn hảo | ${record.perfectRollInfo}")
        } else {
            // Error day: draw penalty cards (mục 12.2)
            state.perfectStreak = 0
            val bonusFromStreak = state.errorStreak.coerceAtMost(3)
            val totalToDraw = errors.size + bonusFromStreak
            state.errorStreak += 1

            // Open Punishment Zone if >=4 errors today OR fake check OR 3 consecutive error days (mục 12.4)
            if (errors.size >= 4 || record.fakeCheckCount > 0 || state.errorStreak >= 3) {
                state.penaltyZoneActive = true
                state.penaltyZoneReason = when {
                    record.fakeCheckCount > 0 -> "Có check giả"
                    errors.size >= 4 -> "${errors.size} lỗi trong 1 ngày"
                    else -> "3 ngày có lỗi liên tiếp"
                }
            }

            val minute = nowSnap.minute
            val forbidPhysical = !calOk || record.sickMode || record.healthDizzyOrPain
            val existingNumbersToday = mutableSetOf<Int>()
            val drawnNums = mutableListOf<Int>()
            var capPenaltyCount = 0

            val load = computeAllActivePenaltyLoad(state)
            var curPhys = load.physicalSets
            var curScreen = load.screenHours
            var curStudyMin = load.studyMinutes
            var curStudyProb = load.studyProblems

            val tomorrowIso = TimeUtils.formatIso(targetDate.plusDays(1))

            for (i in 0 until totalToDraw) {
                var num = ((minute + 7 * i) % 10) + 1
                var safetyGuard = 0
                while (safetyGuard < 12 && (num in existingNumbersToday || (forbidPhysical && num in 1..3))) {
                    num = (num % 10) + 1
                    safetyGuard++
                }
                existingNumbersToday.add(num)
                drawnNums.add(num)

                // Check daily cap for new penalty cards (mục 12.3): excess becomes −20 XP
                val exceedsCap = when (num) {
                    1, 2, 3 -> curPhys + 1 > CAP_PHYSICAL_SETS
                    4 -> curStudyProb + 3 > CAP_STUDY_PROBLEMS
                    5, 6 -> curStudyMin + 20 > CAP_STUDY_MINUTES
                    7, 8 -> curScreen + 1 > CAP_SCREEN_HOURS
                    else -> false
                }
                if (exceedsCap) {
                    capPenaltyCount += 1
                    addXp(state, record, -20)
                    addLog(state, nowSnap, "vượt trần phạt | thẻ $num → đổi thành −20 XP")
                } else {
                    when (num) {
                        1, 2, 3 -> curPhys += 1
                        4 -> curStudyProb += 3
                        5, 6 -> curStudyMin += 20
                        7, 8 -> curScreen += 1
                    }
                    val dueTime = if (num in 1..3) 22 * 60 + 30 else 23 * 60 + 59
                    val pen = ActivePenalty(
                        id = UUID.randomUUID().toString().take(8),
                        cardNumber = num,
                        assignedDateIso = TimeUtils.formatIso(targetDate),
                        dueDateIso = tomorrowIso,
                        dueTimeMin = dueTime
                    )
                    state.penalties.add(pen)
                    drawnPenalties.add(pen)
                }
            }
            drawExplanation = "phút ${String.format("%02d", minute)} → thẻ ${drawnNums.joinToString(", ")}" +
                (if (forbidPhysical) " (cấm thẻ thể lực vì an toàn)" else "") +
                (if (capPenaltyCount > 0) " · $capPenaltyCount thẻ vượt trần → −${capPenaltyCount * 20} XP" else "")
            record.eodDrawInfo = drawExplanation

            // XP dropped to 0 due to penalty cap conversion -> trigger reset!
            if (state.xp <= 0 && capPenaltyCount > 0) {
                val resetText = executeReset(state, "XP tụt về 0 vì phạt vượt trần", targetDate, nowSnap)
                return EodResult(
                    summaryText = resetText,
                    errorsCount = errors.size, errorsList = errors, isPerfectDay = false,
                    perfectRollDigits = null, perfectRollItemLabel = null,
                    drawnPenalties = drawnPenalties, drawExplanation = drawExplanation,
                    leveledUp = false, newLevel = 1,
                    resetTriggered = true, resetReason = "XP tụt về 0 vì phạt vượt trần"
                )
            }
        }

        // Day 21 completion (mục 12.6 & 16)
        var cycleCompleted = false
        if (record.dayOfCycle == 21 && state.titleUnlocked.isEmpty()) {
            state.titleUnlocked = "Người thức tỉnh"
            cycleCompleted = true
        }

        val newLevel = levelFromXp(state.xp)
        val leveledUp = newLevel > oldLevel
        val rankLetter = rankLetterFromLevel(newLevel)
        val rankedRows = LeaderboardEngine.buildRankedRows(state.leaderboard, state.xp, nowSnap, record.xpEarnedToday)
        val yourRank = rankedRows.first { it.isYou }.rank

        val xpDiff = state.xp - oldXp
        val calTarget = effectiveDailyCalorieTarget(state, record, targetDate)
        val penLog = if (drawnPenalties.isEmpty()) "không" else drawnPenalties.joinToString(",") { "thẻ ${it.cardNumber}" }
        addLog(
            state, nowSnap,
            "TỔNG KẾT ngày ${record.dayOfCycle}/21 | ${errors.size} lỗi (${if (errors.isEmpty()) "hoàn hảo" else errors.joinToString(", ")}) | " +
                "calo ~${record.totalCalories}/$calTarget | ${TimeUtils.formatSigned(xpDiff)} XP → ${state.xp}, Cấp $newLevel ($rankLetter) | " +
                "TL ${state.strength} · TT ${state.intelligence} · KL ${state.discipline} · chuỗi đúng ${state.correctStreak} | " +
                "hoàn hảo ${state.perfectStreak} · lỗi liên tiếp ${state.errorStreak} | hạng $yourRank/9 | phạt: $penLog"
        )

        // Build formatted summary text matching mục 15
        val sb = StringBuilder()
        sb.append("[HỆ THỐNG] TỔNG KẾT\n")
        sb.append("Ngày ${record.dayOfCycle} - ${TimeUtils.formatTime(nowSnap.time)} - ${TimeUtils.vnDayOfWeekName(targetDate)} - ${TimeUtils.formatShort(targetDate)}\n\n")
        sb.append("XP: ${TimeUtils.formatDotNumber(state.xp)} (${TimeUtils.formatSigned(record.xpEarnedToday)})\n")
        sb.append("Cấp độ: $newLevel${if (leveledUp) " ▲ Lên cấp!" else ""}\n")
        sb.append("Cấp bậc: $rankLetter\n\n")
        sb.append("Chỉ số:\n+ Thể lực: ${state.strength} (+${record.strEarnedToday})\n+ Trí tuệ: ${state.intelligence} (+${record.intEarnedToday}, chuỗi đúng: ${state.correctStreak})\n+ Kỷ luật: ${state.discipline}\n\n")
        sb.append("Kết quả: ${errors.size} lỗi · chuỗi lỗi ${state.errorStreak} · chuỗi hoàn hảo ${state.perfectStreak} · hạng $yourRank/9")
        if (isPerfect) {
            sb.append("\nQuay thẻ: ${record.perfectRollInfo}")
        } else if (drawnPenalties.isNotEmpty() || drawExplanation.isNotEmpty()) {
            sb.append("\nRút phạt: $drawExplanation")
        }
        if (!calOk) {
            sb.append("\nNhiệm vụ bù (không phải phạt): ăn 1 bữa phụ nhỏ trước khi ngủ nếu còn sớm và không đầy bụng.")
        }
        if (cycleCompleted) {
            sb.append("\n★ CHÚC MỪNG HOÀN THÀNH 21 NGÀY! Danh hiệu: Người thức tỉnh.")
        }

        // Weekly report on Sunday (mục 16)
        val weeklyReport = if (targetDate.dayOfWeek == DayOfWeek.SUNDAY) {
            buildWeeklyReport(state, targetDate, yourRank)
        } else null

        return EodResult(
            summaryText = sb.toString(),
            errorsCount = errors.size,
            errorsList = errors,
            isPerfectDay = isPerfect,
            perfectRollDigits = perfectDigits,
            perfectRollItemLabel = perfectItemLabel,
            drawnPenalties = drawnPenalties,
            drawExplanation = drawExplanation,
            leveledUp = leveledUp,
            newLevel = newLevel,
            resetTriggered = false,
            resetReason = "",
            weeklyReport = weeklyReport,
            cycleCompleted = cycleCompleted
        )
    }

    /** Reset (mục 12.7) — optionally also reset leaderboard for Full Reset */
    fun executeReset(
        state: SystemState,
        reason: String,
        targetDate: LocalDate,
        nowSnap: TimeUtils.ClockSnapshot,
        fullSeasonReset: Boolean = false
    ): String {
        val currentTarget = mealTargetsForDate(state, targetDate).values.sum()
        if (currentTarget > state.persistedCalorieFloor) {
            state.persistedCalorieFloor = currentTarget
        }
        val keptCalories = state.persistedCalorieFloor
        val keptSets = state.persistedWorkoutSets
        val keptWeight = state.currentWeightKg
        val nextDay = targetDate.plusDays(1)

        state.resetCount += 1
        state.xp = 0
        state.strength = 0
        state.intelligence = 0
        state.discipline = 0
        state.correctStreak = 0
        state.perfectStreak = 0
        state.errorStreak = 0
        state.pendingLevelRewards = 0
        state.penaltyZoneActive = false
        state.penaltyZoneReason = ""
        state.titleUnlocked = ""
        state.consecutiveSickDays = 0
        state.inventory.keys.forEach { state.inventory[it] = 0 }
        state.inventory[vn.hethong.app.data.ItemType.HOAN.id] = 2
        state.penalties.clear()
        state.deferredTasks.clear()
        state.dailyRecords.clear()
        state.usedPhotoHashes.clear()
        state.cycleNumber += 1
        state.cycleStartDateIso = TimeUtils.formatIso(nextDay)

        if (fullSeasonReset) {
            val nextSeason = state.leaderboard.season + 1
            state.leaderboard = LeaderboardEngine.createSeason2State(nextSeason, TimeUtils.formatIso(nextDay))
            state.logs.clear()
        } else {
            // Keep weight history, familiar foods, logs of weigh-ins & reset marker
            val weightLogs = state.logs.filter { it.contains("| cân |") }.toMutableList()
            state.logs.clear()
            state.logs.addAll(weightLogs)
        }
        addLog(state, nowSnap, "RESET lần ${state.resetCount} | lý do: $reason | lượt mới: Ngày 1 = ${TimeUtils.formatShort(nextDay)} | giữ: calo $keptCalories, tập $keptSets hiệp, cân ${TimeUtils.formatWeight(keptWeight)} kg, món quen")

        return buildString {
            append("[HỆ THỐNG] ⚠ ĐIỀU KIỆN RESET ĐÃ KÍCH HOẠT\n\n")
            append("Lý do: $reason (${TimeUtils.formatShort(targetDate)})\n\n")
            append("Toàn bộ tiến trình đã bị xóa:\nXP: 0\nCấp độ: 1\nCấp bậc: E\nChỉ số: Thể lực 0 · Trí tuệ 0 · Kỷ luật 0\nVật phẩm: Thẻ hoãn ×2\n\n")
            append("Giữ lại: mức ăn ${TimeUtils.formatDotNumber(keptCalories)} kcal · mức tập $keptSets hiệp · cân nặng ${TimeUtils.formatWeight(keptWeight)} kg · món quen\n\n")
            if (fullSeasonReset) {
                append("Bảng xếp hạng: Mùa giải ${state.leaderboard.season} mở lại từ điểm xuất phát.\n\n")
            } else {
                append("Bảng xếp hạng: người chơi khác vẫn giữ điểm, Bạn xuống cuối bảng với 0 XP.\n\n")
            }
            append("Lượt mới bắt đầu ngày mai (${TimeUtils.formatShort(nextDay)}): Ngày 1/21.")
        }
    }

    /** Weekly Report (mục 16) */
    fun buildWeeklyReport(state: SystemState, sunday: LocalDate, currentRank: Int): String {
        val weekStart = sunday.minusDays(6)
        val weekRecords = (0..6).mapNotNull { state.dailyRecords[TimeUtils.formatIso(weekStart.plusDays(it.toLong()))] }
        val perfectDays = weekRecords.count { it.eodCompleted && it.eodErrorsCount == 0 }
        val totalErrors = weekRecords.sumOf { it.eodErrorsCount }
        val weekXp = weekRecords.sumOf { it.xpEarnedToday }
        val wNow = state.weightHistory.lastOrNull()
        val wDelta = wNow?.deltaKg ?: 0.0
        val nextKcal = mealTargetsForDate(state, sunday.plusDays(1)).values.sum()
        val startRank = state.weeklyRankSnapshot[TimeUtils.formatIso(weekStart)] ?: currentRank
        state.weeklyRankSnapshot[TimeUtils.formatIso(sunday.plusDays(1))] = currentRank

        val lvl = levelFromXp(state.xp)
        val rankLetter = rankLetterFromLevel(lvl)
        val bestWin = if (perfectDays > 0) "Giữ được $perfectDays ngày hoàn hảo" else if (weekXp > 0) "Tích lũy ${TimeUtils.formatSigned(weekXp)} XP trong tuần" else "Bắt đầu thiết lập nhịp sinh hoạt"
        val fixNext = if (totalErrors > 0) "Giảm tổng lỗi ($totalErrors lỗi) bằng cách check đều đúng khung giờ" else "Duy trì nhịp ăn đủ 5 bữa và tập đúng lịch"

        return buildString {
            append("[HỆ THỐNG] BÁO CÁO TUẦN (${TimeUtils.formatShort(weekStart)} – ${TimeUtils.formatShort(sunday)})\n")
            append("• Cân nặng: ${TimeUtils.formatWeight(state.currentWeightKg)} kg (${if (wDelta >= 0) "+" else ""}${TimeUtils.formatWeight(wDelta)} kg)\n")
            append("• Calo tuần sau: ${TimeUtils.formatDotNumber(nextKcal)} kcal/ngày\n")
            append("• Ngày hoàn hảo: $perfectDays/7 · Tổng lỗi: $totalErrors\n")
            append("• XP tuần: ${TimeUtils.formatSigned(weekXp)} · Cấp $lvl ($rankLetter)\n")
            append("• Hạng BXH: #$startRank → #$currentRank/9\n")
            append("• Chỉ số: TL ${state.strength} · TT ${state.intelligence} · KL ${state.discipline}\n")
            append("• Làm tốt nhất: $bestWin\n")
            append("• Cần sửa: $fixNext")
        }
    }
}
