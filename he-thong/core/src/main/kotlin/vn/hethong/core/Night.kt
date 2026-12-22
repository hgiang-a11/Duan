package vn.hethong.core

import java.time.LocalDate

/** Bữa chính chưa check: có ăn mà quên check, hay không ăn. */
data class MealAnswer(val ate: Boolean, val kcal: Int = 0, val text: String = "", val protein: Boolean = true)

/** Câu trả lời lúc tổng kết cho các việc chưa rõ (mục 12.7). */
data class NightAnswers(
    val meals: Map<Meal, MealAnswer> = emptyMap(),
    /** Học chính chưa check: thật ra có học không. */
    val studied: Boolean? = null,
    val studyText: String = "",
)

/** Những điều phải hỏi trước khi tổng kết. */
data class NightQuestions(val meals: List<Meal>, val study: Boolean) {
    val any: Boolean get() = meals.isNotEmpty() || study
}

fun GameState.nightQuestions(date: LocalDate): NightQuestions {
    val rec = recordOrPreview(date)
    if (rec.sick != null) return NightQuestions(emptyList(), false)
    val meals = Meal.entries.filter { it.main && it.mission !in rec.skipped && it !in rec.meals }
    val study = rec.study == null && rec.deadline == null && MissionId.HOC !in rec.skipped && MissionId.HOC !in rec.deferred
    return NightQuestions(meals, study)
}

/** Giờ sớm nhất được check cuối ngày: 60 phút trước giờ dự kiến. */
fun GameState.nightOpensAt(date: LocalDate): Int = plan.day(date).nightCheck - Rules.ON_TIME_MINUTES

/** Chưa đến lúc hoặc không phải lúc tổng kết ngày này. null = được. */
fun GameState.nightBlock(date: LocalDate, now: Moment): String? = when (val p = phase(now)) {
    is Phase.CatchUp -> if (p.date == date) null else "Tổng kết ngày ${p.date.dayMonth()} trước."
    Phase.Running, Phase.Unopened ->
        if (date != now.date) "Ngày này không cần tổng kết."
        else if (now.minute < nightOpensAt(date)) "Tổng kết mở từ ${clockText(nightOpensAt(date))}." else null
    Phase.Closed -> "Hôm nay đã tổng kết."
    is Phase.Waiting -> "Lượt mới chưa bắt đầu."
    is Phase.Gap -> "Trả lời câu hỏi về ${p.days} ngày trống trước."
}

/** Xem trước kết quả mà chưa ghi gì, để cảnh báo reset trước khi người chơi xác nhận. */
fun GameState.previewNight(date: LocalDate, answers: NightAnswers, now: Moment): NightReport? {
    val game = Game(this, now)
    game.closeDay(date, answers)
    return game.s.lastReport?.takeIf { it.date == date.toString() }
}

/** Check cuối ngày: tổng kết, phạt, thưởng, reset (mục 12). */
fun Game.closeDay(date: LocalDate, answers: NightAnswers = NightAnswers()): Reply {
    s.nightBlock(date, now)?.let { return Reply(Tone.INFO, "Chưa tổng kết được", it) }
    val late = phase.let { it is Phase.CatchUp && it.late }
    if (phase is Phase.Unopened) notices += openDay()
    if (s.record(date)?.openedAt == null) {
        // Cả ngày không có check nào: không có gì được bỏ qua.
        if (s.kcalPlan.week != s.cycle.weekOf(date) || s.kcalPlan.cycle != s.cycle.number) syncKcal(date)
        edit(date) { it.copy(kcal = s.kcalPlan.current ?: it.kcal) }
    }
    s.challenge?.takeIf { !it.finished && it.date == date.toString() }?.let { stopChallenge() }
    rollPenalties(date)
    recallMeals(date, answers)

    val before = s.recordOrPreview(date)
    val questions = s.nightQuestions(date)
    val number = s.cycle.dayOf(date)
    val sick = before.sick != null
    val lines = s.missions(date, closing = true).filter { it.id != MissionId.CUOI_NGAY }
    val faults = findFaults(date, lines, late)

    // Điều kiện reset 2, 3, 4 (điều kiện 1 xét sau khi trừ XP).
    val skippedMeals = questions.meals.filter { answers.meals[it]?.ate != true }
    val reasons = buildList {
        s.debtLoad.capReached()?.let { add(it) }
        if (!sick && skippedMeals.isNotEmpty()) add("bỏ ${skippedMeals.joinToString(", ") { it.spoken }}")
        if (!sick && questions.study && answers.studied != true) add("cả ngày không học")
    }

    // XP và chỉ số lúc tổng kết.
    val plan = s.plan.day(date)
    val grace = before.grace[MissionId.CUOI_NGAY] ?: 0
    val nightOnTime = !late && date == today &&
        now.minute in (plan.nightCheck - Rules.ON_TIME_MINUTES)..(plan.nightCheck + Rules.ON_TIME_MINUTES + grace)
    if (nightOnTime) gain(Rules.XP_ON_TIME, date = date)
    if (before.kcalTarget > 0 && before.eaten >= before.kcalTarget) gain(0, Stats(strength = 2), date)
    val worked = lines.any { it.required && it.mark == Mark.DONE }
    val perfect = faults.isEmpty() && worked
    if (perfect) gain(Rules.XP_PERFECT, Stats(discipline = 1), date)

    // Bảng xếp hạng, rồi đọc tiếp cùng bảng số để quay thẻ.
    val race = s.race.advance(now, s.xp)
    s = s.copy(race = race.state)
    val roll = if (perfect) race.reader.nextTwo() else null
    val prize = roll?.let { perfectRollItem(it) }
    if (prize != null) addItem(prize)
    if (roll != null) {
        log("quay thẻ ngày hoàn hảo | ${roll.toString().padStart(2, '0')} → ${prize?.label ?: "Ô trống"} | vật phẩm: ${s.itemsLogText()}", date)
    }

    // Rút thẻ phạt cho hôm sau.
    val count = if (faults.isEmpty()) 0 else faults.size + s.faultStreak.coerceAtMost(3)
    val due = maxOf(date.plusDays(1), today)
    val already = s.waitingPenalties.fold(PenaltyLoad()) { sum, p ->
        when {
            p.dueDate > date -> sum + p.load
            now.epochMs >= p.deadlineMs() -> sum + p.load * 2
            else -> sum
        }
    }
    val (cards, lost) = drawCards(now.minuteOfHour, count, banPhysical = !before.fed || sick || before.unwell, already = already)
    val overCap = cards.count { it.overCap } + lost
    if (overCap > 0) lose(-Rules.XP_OVER_CAP * overCap, date)
    var nextId = s.nextPenaltyId
    val fresh = cards.filter { !it.overCap }.map { Penalty(id = nextId++, card = it.number, drawn = date.toString(), due = due.toString()) }

    // Chuỗi, giảm án, Vùng trừng phạt.
    val faultStreak = if (faults.isEmpty()) (if (perfect) 0 else s.faultStreak) else s.faultStreak + 1
    val perfectStreak = if (perfect) s.perfectStreak + 1 else 0
    val pardoned = if (perfect) s.penalties.filter { it.waiting && it.debt }.minByOrNull { it.drawn } else null
    if (pardoned != null) waive(pardoned.id)
    val zoneReasons = buildList {
        if (faults.size >= 4) add("${faults.size} lỗi trong 1 ngày")
        if (before.fakeChecks > 0) add("có check giả")
        if (faults.isNotEmpty() && faultStreak >= 3) add("$faultStreak ngày có lỗi liên tiếp")
    }
    s = s.copy(
        penalties = s.penalties + fresh, nextPenaltyId = nextId,
        faultStreak = faultStreak, perfectStreak = perfectStreak,
        zone = if (zoneReasons.isEmpty()) s.zone else Zone(date.toString(), zoneReasons, makeupDone = false),
        sessions = s.sessions.filter { it.penaltyId != null },
    )
    if (sick) postponePenalties(date, onlyPhysical = false) else if (before.unwell) postponePenalties(date, onlyPhysical = true)

    val record = s.recordOrPreview(date)
    val resetReason = (if (record.wiped) listOf("XP bị trừ về 0") + reasons else reasons).joinToString("; ").ifEmpty { null }
    val finished = number >= Rules.CYCLE_DAYS && resetReason == null
    val required = lines.filter { it.required }
    val report = NightReport(
        date = date.toString(), dayNumber = number, cycle = s.cycle.number, closedAt = now.minute, late = late,
        done = required.count { it.mark == Mark.DONE } + if (late) 0 else 1, total = required.size + 1,
        faults = faults, eaten = record.eaten, kcalTarget = record.kcalTarget,
        xpBefore = s.xp - record.xpGained + record.xpLost, xpAfter = s.xp, gained = record.gained, statsAfter = s.stats,
        drawMinute = if (count > 0) now.minuteOfHour else null, cards = cards, overCapCount = overCap,
        roll = roll, rollItem = prize, pardoned = pardoned?.card, zoneOpened = zoneReasons,
        perfectStreak = perfectStreak, faultStreak = faultStreak, place = s.race.playerPlace(s.xp),
        resetReason = resetReason, cycleDone = finished, underfed = !record.fed && record.kcalTarget > 0,
        lines = lines.map { ReportLine(it.id, it.mark, it.title, it.detail, it.required, carried = it.carried != null) } +
            ReportLine(MissionId.CUOI_NGAY, if (late) Mark.MISSED else Mark.DONE, "Check cuối ngày", if (late) "tổng kết bù" else ""),
        perfect = perfect, health = nightHealth(date),
        rightStreak = s.rightStreak, items = s.items, rewardsWaiting = s.rewardsWaiting,
        cardsDue = if (fresh.isEmpty()) null else due.toString(),
    )
    val weekly = if (date.dayOfWeek.value == 7 || finished) weekReport(date, report) else null
    val full = report.copy(week = weekly)
    edit(date) { it.copy(report = full) }
    s = s.copy(lastReport = full, carried = s.carried.filter { it.due != date.toString() || it.done })
    log(summaryLine(full, fresh), date)

    if (resetReason != null) {
        applyReset(resetReason, date)
        return Reply(Tone.BAD, "ĐIỀU KIỆN RESET ĐÃ KÍCH HOẠT", "Lý do: $resetReason (${date.dayMonth()})")
    }
    if (finished) finishCycle(date)
    return Reply(
        if (faults.isEmpty()) Tone.REWARD else Tone.WARN, "TỔNG KẾT Ngày $number",
        if (faults.isEmpty()) "0 lỗi" else "${faults.size} lỗi: ${faults.joinToString(", ") { it.text }}",
        "XP: ${s.xp.grouped()} (${(full.xpAfter - full.xpBefore).signed()}) · hạng ${full.place}/9",
    )
}

/** Bữa có ăn nhưng quên check: chỉ cộng calo, vẫn 1 lỗi. */
private fun Game.recallMeals(date: LocalDate, answers: NightAnswers) {
    answers.meals.filterValues { it.ate }.forEach { (meal, answer) ->
        if (meal in s.recordOrPreview(date).meals) return@forEach
        val target = s.recordOrPreview(date).mealTarget(meal)
        val kcal = if (answer.kcal > 0) answer.kcal else target * 7 / 10
        edit(date) {
            it.copy(
                meals = it.meals + (
                    meal to MealLog(
                        kcal = kcal, text = answer.text.ifBlank { "kể lại" }, at = s.plan.slot(meal).start, selfTimed = true,
                        verdict = mealVerdict(kcal, target), protein = answer.protein, recalled = true,
                    )
                    ),
            )
        }
    }
}

/** Các lỗi của ngày (mục 12.1). */
private fun Game.findFaults(date: LocalDate, lines: List<Mission>, late: Boolean): List<Fault> = buildList {
    val rec = s.recordOrPreview(date)
    lines.filter { it.required && it.mark == Mark.MISSED }.forEach { line ->
        val text = when {
            line.carried != null -> "chưa làm ${line.title.replace("(", "").replace(")", "")}"
            line.id == MissionId.DU_CALO -> "thiếu năng lượng"
            line.id.meal != null && rec.meals[line.id.meal]?.recalled == true -> "quên check ${line.id.meal!!.spoken}"
            line.id.meal != null -> "thiếu ${line.id.meal!!.spoken}"
            else -> "thiếu ${line.title.lowercase().replace("tiếng anh", "Tiếng Anh")}"
        }
        add(Fault(line.id, text))
    }
    repeat(rec.fakeChecks) { add(Fault(null, "check giả")); add(Fault(null, "check giả")) }
    if (late) add(Fault(MissionId.CUOI_NGAY, "bỏ check cuối ngày"))
}

private fun Game.nightHealth(date: LocalDate): String? {
    val days = s.sickDays(date)
    if (days > 2) return "Đã ốm $days ngày liền. Nên đi khám."
    return if (date.dayOfWeek.value == 7) s.healthNote() else null
}

/** Dòng TỔNG KẾT đúng mẫu mục 13. */
private fun Game.summaryLine(r: NightReport, fresh: List<Penalty>): String {
    val waiting = s.waitingPenalties
    val debts = waiting.filter { it.debt }
    val open = waiting.filter { !it.debt }
    fun cards(list: List<Penalty>) = list.joinToString(", ") { "thẻ ${it.card}${if (it.times > 1) " ×${it.times}" else ""} (hạn 23:59 ${it.dueDate.dayMonth()})" }.ifEmpty { "không" }
    val faults = if (r.faults.isEmpty()) "0 lỗi" else "${r.faults.size} lỗi (${r.faults.joinToString(", ") { it.text }})"
    return "TỔNG KẾT ngày ${r.dayNumber}/${Rules.CYCLE_DAYS} | ${r.done}/${r.total} việc, $faults" +
        " | calo ~${r.eaten.grouped()}/${r.kcalTarget.grouped()}" +
        " | ${(r.xpAfter - r.xpBefore).signed()} XP → ${r.xpAfter.grouped()}, Cấp độ ${levelForXp(r.xpAfter)}, Cấp bậc ${Rank.ofXp(r.xpAfter).letter}" +
        " | TL ${r.statsAfter.strength} · TT ${r.statsAfter.wisdom} · KL ${r.statsAfter.discipline} · chuỗi đúng ${s.rightStreak}" +
        " | hoàn hảo ${r.perfectStreak} · lỗi liên tiếp ${r.faultStreak} | hạng ${r.place}/9" +
        " | phạt: ${cards(open)} | nợ: ${cards(debts)} | vật phẩm: ${s.itemsLogText()}"
}

// ---------------------------------------------------------------------------
// Hết lượt, reset
// ---------------------------------------------------------------------------

const val TITLE_AWAKENED = "Người thức tỉnh"

/** Xong 21 ngày (mục 12.6): danh hiệu, sang lượt mới, giữ nguyên XP. */
private fun Game.finishCycle(date: LocalDate) {
    val next = Cycle(s.cycle.number + 1, date.plusDays(1).toString())
    log("xong lượt ${s.cycle.number} | danh hiệu $TITLE_AWAKENED | lượt ${next.number}: Ngày 1 = ${next.startDate.dayMonth()}", date)
    s = s.copy(
        cycle = next,
        titles = s.titles + TITLE_AWAKENED,
        items = if (s.item(Item.HOAN) < 2) s.items + (Item.HOAN to 2) else s.items,
        askPhaseTwo = !s.options.mediaSaturday,
    )
}

/** Trả lời đề xuất giai đoạn 2: thêm Media 30 phút sáng Thứ 7. */
fun Game.answerPhaseTwo(accept: Boolean): Reply {
    s = s.copy(askPhaseTwo = false, options = s.options.copy(mediaSaturday = accept))
    log("giai đoạn 2 | ${if (accept) "thêm Media 30 phút sáng Thứ 7" else "chưa thêm"}")
    return Reply(Tone.OK, if (accept) "Đã thêm Media 30 phút sáng Thứ 7" else "Giữ lịch như cũ", "Đổi lại được trong Cài đặt.")
}

/**
 * Xóa sạch và chơi lại (mục 12.7). Giữ mức ăn, mức tập, cân nặng, món quen, lịch, cài đặt.
 * Người chơi ảo giữ điểm.
 */
internal fun Game.applyReset(reason: String, date: LocalDate, start: LocalDate = maxOf(date.plusDays(1), today)) {
    val old = s
    val count = old.resets + 1
    val kcal = old.kcalPlan.current
    val line = "RESET lần $count | lý do: $reason | lượt mới: Ngày 1 = ${start.dayMonth()} | giữ: " +
        (kcal?.let { "calo ${it.total.grouped()}, " } ?: "") + "cân, món quen"
    s = GameState(
        playerName = old.playerName,
        cycle = Cycle(old.cycle.number + 1, start.toString()),
        items = GameState.START_ITEMS,
        typingBase = old.typingBase,
        weights = old.weights,
        kcalPlan = KcalPlan(current = kcal, pending = old.kcalPlan.pending),
        training = old.training,
        dishes = old.dishes,
        race = old.race,
        log = old.log.filter { it.text.startsWith("cân |") } + LogEntry(date.toString(), now.minute, line),
        plan = old.plan,
        options = old.options,
        resets = count,
        photoPrints = old.photoPrints,
        lastReport = old.lastReport,
        lastSeenMs = old.lastSeenMs,
    )
}

/** Reset toàn bộ theo yêu cầu: thêm mùa giải mới, 8 người chơi ảo về điểm xuất phát. */
fun Game.fullReset(start: LocalDate): Reply {
    if (start < today) return Reply(Tone.WARN, "Ngày bắt đầu phải từ hôm nay")
    applyReset("người chơi yêu cầu", today, start)
    s = s.copy(race = RaceState.newSeason(s.race.season + 1, start), lastReport = null)
    log("mùa giải ${s.race.season} | bắt đầu ${start.dayMonth()} | 8 người chơi ảo về điểm xuất phát")
    return Reply(Tone.OK, "Đã reset toàn bộ", "Lượt ${s.cycle.number} bắt đầu ${start.weekdayText()} ${start.dayMonth()}. Mùa giải ${s.race.season} mở cùng ngày.")
}
