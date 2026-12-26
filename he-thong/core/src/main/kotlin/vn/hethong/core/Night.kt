package vn.hethong.core

import java.time.LocalDate

/** Bữa chính chưa ghi: có ăn mà quên ghi, hay không ăn. */
data class MealAnswer(val ate: Boolean, val kcal: Int = 0, val text: String = "", val protein: Boolean = true)

/** Câu trả lời lúc tổng kết cho các việc chưa rõ (mục 12.7). */
data class NightAnswers(
    val meals: Map<Meal, MealAnswer> = emptyMap(),
    /** Học chính chưa ghi: thật ra có học không. */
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

/** Giờ sớm nhất được tổng kết ngày: 60 phút trước giờ dự kiến. */
fun GameState.nightOpensAt(date: LocalDate): Int = nightAt(date) - Rules.ON_TIME_MINUTES

/** Chưa đến lúc hoặc không phải lúc tổng kết ngày này. null = được. */
fun GameState.nightBlock(date: LocalDate, now: Moment): String? = when (val p = phase(now)) {
    is Phase.CatchUp -> if (p.date == date) null else "Tổng kết ngày ${p.date.dayMonth()} trước."
    Phase.Running, Phase.Unopened ->
        if (date != now.date) "Ngày này không cần tổng kết."
        else if (now.minute < nightOpensAt(date)) "Tổng kết mở từ ${clockText(nightOpensAt(date))}." else null
    Phase.Closed -> "Hôm nay đã tổng kết."
    is Phase.Waiting -> "Chưa tới ngày bắt đầu."
    is Phase.Gap -> "Trả lời câu hỏi về ${p.days} ngày trống trước."
}

/** Xem trước kết quả mà chưa ghi gì, để cảnh báo lỗi nặng trước khi người chơi xác nhận. */
fun GameState.previewNight(date: LocalDate, answers: NightAnswers, now: Moment): NightReport? {
    val game = Game(this, now)
    game.closeDay(date, answers)
    return game.s.lastReport?.takeIf { it.date == date.toString() }
}

/** Tổng kết cuối ngày: chốt điểm, phạt, thưởng (mục 12). */
fun Game.closeDay(date: LocalDate, answers: NightAnswers = NightAnswers()): Reply {
    s.nightBlock(date, now)?.let { return Reply(Tone.INFO, "Chưa tổng kết được", it) }
    val late = phase.let { it is Phase.CatchUp && it.late }
    if (phase is Phase.Unopened) notices += openDay()
    if (s.record(date)?.openedAt == null) {
        // Cả ngày không ghi gì: không có gì được bỏ qua.
        if (s.kcalPlan.week != s.cycle.weekOf(date) || s.kcalPlan.cycle != s.cycle.number) syncKcal(date)
        syncStage(date)
        val train = s.trainDue(date)
        edit(date) { it.copy(kcal = s.kcalPlan.current ?: it.kcal, train = train) }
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

    // Lỗi nặng: không xóa tiến trình nữa mà mở Vùng trừng phạt.
    val skippedMeals = questions.meals.filter { answers.meals[it]?.ate != true }
    val heavy = buildList {
        s.debtLoad.capReached()?.let { add(it) }
        if (!sick && skippedMeals.isNotEmpty()) add("bỏ ${skippedMeals.joinToString(", ") { it.spoken }}")
        if (!sick && questions.study && answers.studied != true) add("cả ngày không học")
    }

    // XP và chỉ số lúc tổng kết.
    val nightAt = s.nightAt(date)
    val grace = before.grace[MissionId.CUOI_NGAY] ?: 0
    val nightOnTime = !late && date == today &&
        now.minute in (nightAt - Rules.ON_TIME_MINUTES)..(nightAt + Rules.ON_TIME_MINUTES + grace)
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

    // Rút hình phạt cho hôm sau.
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
        if (before.fakeChecks > 0) add("có khai gian")
        if (faults.isNotEmpty() && faultStreak >= 3) add("$faultStreak ngày có lỗi liên tiếp")
        if (s.recordOrPreview(date).wiped) add("XP bị trừ về 0")
        addAll(heavy)
    }
    s = s.copy(
        penalties = s.penalties + fresh, nextPenaltyId = nextId,
        faultStreak = faultStreak, perfectStreak = perfectStreak,
        zone = if (zoneReasons.isEmpty()) s.zone else Zone(date.toString(), zoneReasons, makeupDone = false),
        sessions = s.sessions.filter { it.penaltyId != null },
    )
    if (sick) postponePenalties(date, onlyPhysical = false) else if (before.unwell) postponePenalties(date, onlyPhysical = true)

    val record = s.recordOrPreview(date)
    val required = lines.filter { it.required }
    val report = NightReport(
        date = date.toString(), dayNumber = number, cycle = s.cycle.number, closedAt = now.minute, late = late,
        done = required.count { it.mark == Mark.DONE } + if (late) 0 else 1, total = required.size + 1,
        faults = faults, eaten = record.eaten, kcalTarget = record.kcalTarget,
        xpBefore = s.xp - record.xpGained + record.xpLost, xpAfter = s.xp, gained = record.gained, statsAfter = s.stats,
        drawMinute = if (count > 0) now.minuteOfHour else null, cards = cards, overCapCount = overCap,
        roll = roll, rollItem = prize, pardoned = pardoned?.card, zoneOpened = zoneReasons,
        perfectStreak = perfectStreak, faultStreak = faultStreak, place = s.place, players = s.players,
        underfed = !record.fed && record.kcalTarget > 0,
        lines = lines.map { ReportLine(it.id, it.mark, it.title, it.detail, it.required, carried = it.carried != null) } +
            ReportLine(MissionId.CUOI_NGAY, if (late) Mark.MISSED else Mark.DONE, "Tổng kết cuối ngày", if (late) "tổng kết bù" else ""),
        perfect = perfect, health = nightHealth(date),
        rightStreak = s.rightStreak, items = s.items, rewardsWaiting = s.rewardsWaiting,
        cardsDue = if (fresh.isEmpty()) null else due.toString(),
    )
    val weekly = if (date.dayOfWeek.value == 7) weekReport(date, report) else null
    val full = report.copy(week = weekly)
    edit(date) { it.copy(report = full) }
    s = s.copy(lastReport = full, carried = s.carried.filter { it.due != date.toString() || it.done })
    log(summaryLine(full, fresh), date)

    return Reply(
        if (faults.isEmpty()) Tone.REWARD else Tone.WARN, "Tổng kết Ngày $number",
        if (faults.isEmpty()) "0 lỗi" else "${faults.size} lỗi: ${faults.joinToString(", ") { it.text }}",
        "XP: ${s.xp.grouped()} (${(full.xpAfter - full.xpBefore).signed()}) · hạng ${full.place}/${full.players}",
    )
}

/** Bữa có ăn nhưng quên ghi: chỉ cộng calo, vẫn 1 lỗi. */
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
            line.id.meal != null && rec.meals[line.id.meal]?.recalled == true -> "quên ghi ${line.id.meal!!.spoken}"
            line.id.meal != null -> "thiếu ${line.id.meal!!.spoken}"
            else -> "thiếu ${line.title.lowercase().replace("tiếng anh", "Tiếng Anh")}"
        }
        add(Fault(line.id, text))
    }
    repeat(rec.fakeChecks) { add(Fault(null, "khai gian")); add(Fault(null, "khai gian")) }
    if (late) add(Fault(MissionId.CUOI_NGAY, "bỏ tổng kết cuối ngày"))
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
    fun cards(list: List<Penalty>) = list.joinToString(", ") { "hình phạt ${it.card}${if (it.times > 1) " ×${it.times}" else ""} (hạn 23:59 ${it.dueDate.dayMonth()})" }.ifEmpty { "không" }
    val faults = if (r.faults.isEmpty()) "0 lỗi" else "${r.faults.size} lỗi (${r.faults.joinToString(", ") { it.text }})"
    return "TỔNG KẾT ngày ${r.dayNumber} | ${r.done}/${r.total} việc, $faults" +
        " | calo ~${r.eaten.grouped()}/${r.kcalTarget.grouped()}" +
        " | ${(r.xpAfter - r.xpBefore).signed()} XP → ${r.xpAfter.grouped()}, Cấp độ ${levelForXp(r.xpAfter)}, Cấp bậc ${Rank.ofXp(r.xpAfter).letter}" +
        " | TL ${r.statsAfter.strength} · TT ${r.statsAfter.wisdom} · KL ${r.statsAfter.discipline} · chuỗi đúng ${s.rightStreak}" +
        " | hoàn hảo ${r.perfectStreak} · lỗi liên tiếp ${r.faultStreak} | hạng ${r.place}/${r.players}" +
        " | phạt: ${cards(open)} | nợ: ${cards(debts)} | vật phẩm: ${s.itemsLogText()}"
}

// ---------------------------------------------------------------------------
// Reset bằng nút trong Cài đặt
// ---------------------------------------------------------------------------

/**
 * Chơi lại từ Ngày 1, chỉ khi người chơi tự bấm. Xóa XP, chỉ số, vật phẩm, hình phạt, lịch sử ngày; mở mùa giải mới.
 * Giữ hồ sơ, mức ăn, cân nặng, món quen, lịch, bạn bè, cài đặt. Lịch tập về lại tuần 1.
 */
fun Game.fullReset(start: LocalDate): Reply {
    if (start < today) return Reply(Tone.WARN, "Ngày bắt đầu phải từ hôm nay")
    val before = s
    val kcal = before.kcalPlan.current
    val line = "RESET lần ${before.resets + 1} | lý do: người chơi yêu cầu | Ngày 1 = ${start.dayMonth()} | giữ: " +
        (kcal?.let { "calo ${it.total.grouped()}, " } ?: "") + "cân, món quen"
    s = GameState(
        version = before.version,
        playerName = before.playerName,
        cycle = Cycle(before.cycle.number + 1, start.toString()),
        typingBase = before.typingBase,
        weights = before.weights,
        kcalPlan = KcalPlan(current = kcal, pending = before.kcalPlan.pending),
        training = before.training,
        dishes = before.dishes,
        race = RaceState.newSeason(before.race.season + 1, start),
        log = before.log.filter { it.text.startsWith("cân |") } + LogEntry(today.toString(), now.minute, line),
        plan = before.plan,
        options = before.options,
        resets = before.resets + 1,
        photoPrints = before.photoPrints,
        lastSeenMs = before.lastSeenMs,
        playerId = before.playerId,
        playerFace = before.playerFace,
        playerAge = before.playerAge,
        playerJob = before.playerJob,
        playerPhoto = before.playerPhoto,
        friends = before.friends,
    )
    log("mùa giải ${s.race.season} | bắt đầu ${start.dayMonth()} | 8 người chơi ảo về điểm xuất phát")
    return Reply(Tone.OK, "Đã chơi lại từ đầu", "Ngày 1 là ${start.weekdayText()} ${start.dayMonth()}. Mùa giải ${s.race.season} mở cùng ngày.")
}
