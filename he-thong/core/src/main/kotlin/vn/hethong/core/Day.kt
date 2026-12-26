package vn.hethong.core

import java.time.LocalDate

/** Hệ thống đang ở bước nào. */
sealed interface Phase {
    /** Chưa tới ngày bắt đầu. */
    data class Waiting(val start: LocalDate) : Phase

    /** Còn ngày trước chưa tổng kết: phải tổng kết bù trước (mục 11). */
    data class CatchUp(val date: LocalDate, val late: Boolean, val left: Int) : Phase

    /** Nhiều ngày liền không có ghi nhận nào: hỏi người chơi 1 câu trước để không xóa nhầm (mục 12.7). */
    data class Gap(val from: LocalDate, val days: Int) : Phase

    /** Hôm nay chưa mở hệ thống. */
    data object Unopened : Phase
    data object Running : Phase
    data object Closed : Phase
}

/** Hạn tổng kết ngày: hết 23:59, cộng thêm Thẻ chờ đợi. */
internal fun GameState.nightDeadline(date: LocalDate): Long =
    Moment.at(date.plusDays(1), "00:00").epochMs + (record(date)?.grace?.get(MissionId.CUOI_NGAY) ?: 0) * 60_000L

fun GameState.phase(now: Moment): Phase {
    val start = cycle.startDate
    if (now.date < start) return Phase.Waiting(start)
    // Các ngày đã chuyển sang bản rút gọn đều đã chốt, không cần soát lại.
    val from = oldUntil?.let { maxOf(start, LocalDate.parse(it).plusDays(1)) } ?: start
    val open = generateSequence(from) { it.plusDays(1) }.takeWhile { it < now.date }
        .filter { record(it)?.closed != true }.toList()
    if (open.isNotEmpty()) {
        val first = open.first()
        val empty = open.takeWhile { record(it) == null }
        val answered = empty.isNotEmpty() && gapAnswered?.let { LocalDate.parse(it) >= empty.last() } == true
        if (empty.size >= 2 && !answered) return Phase.Gap(first, empty.size)
        return Phase.CatchUp(first, late = now.epochMs >= nightDeadline(first), left = open.size)
    }
    val today = record(now.date)
    return when {
        today?.closed == true -> Phase.Closed
        today?.openedAt == null -> Phase.Unopened
        else -> Phase.Running
    }
}

/** Ngày thứ mấy kể từ ngày bắt đầu. Ngày đã tổng kết thì lấy số đã ghi lúc đó. */
fun GameState.dayNumber(date: LocalDate): Int = record(date)?.report?.dayNumber ?: old[date.toString()]?.number?.takeIf { it > 0 } ?: cycle.dayOf(date)

/** Việc nào trong lịch đã qua giờ dự kiến lúc [minute] (mục 11). */
fun GameState.overdueMissions(date: LocalDate, minute: Int): Set<MissionId> {
    val day = plan.day(date)
    return buildSet {
        Meal.entries.forEach { if (minute > plan.slot(it).end + Rules.MEAL_GRACE) add(it.mission) }
        if (minute > day.study.end) {
            add(MissionId.HOC)
            if (day.english) add(MissionId.TIENG_ANH)
        }
        if (minute > moveSlot(date).end) add(MissionId.VAN_DONG)
        if (hasSide(date) && minute > day.side!!.end) add(MissionId.MON_PHU)
    }
}

/** Tên các việc bỏ qua, gọn như mẫu nhật ký: "ăn sáng, học chính Vẽ + Tiếng Anh, vận động". */
fun GameState.skippedText(date: LocalDate): String {
    val rec = recordOrPreview(date)
    val day = plan.day(date)
    return buildList {
        Meal.entries.filter { it.mission in rec.skipped }.forEach { add(it.label.lowercase()) }
        if (MissionId.HOC in rec.skipped) {
            add("${if (day.light) "học nhẹ" else "học chính"} ${day.subject.label}" + if (MissionId.TIENG_ANH in rec.skipped) " + Tiếng Anh" else "")
        }
        if (MissionId.VAN_DONG in rec.skipped) add("vận động")
        if (MissionId.MON_PHU in rec.skipped) add("môn phụ")
    }.joinToString(", ")
}

/** Mở hệ thống đầu ngày (mục 3, 11). */
fun Game.openDay(): Reply {
    val current = phase
    if (current !is Phase.Unopened) return blockedReply(current) ?: Reply(Tone.INFO, "Hôm nay đã mở hệ thống lúc ${clockText(rec.openedAt ?: now.minute)}")
    settle()
    syncKcal(today)
    syncStage(today)
    val skipped = s.overdueMissions(today, now.minute)
    val train = s.trainDue(today)
    edit(today) { it.copy(openedAt = now.minute, skipped = skipped, kcal = s.kcalPlan.current ?: it.kcal, train = train) }
    refreshRace()
    val number = s.cycle.dayOf(today)
    val target = rec.kcalTarget
    val skippedText = s.skippedText(today)
    log(
        "mở hệ thống | Ngày $number" + if (skipped.isEmpty()) "" else
            " | bỏ qua vì đã qua giờ: $skippedText | mục tiêu calo hôm nay ${target.grouped()} (đủ khi từ ${rec.kcalEnough.grouped()})",
    )
    return Reply(
        Tone.OK, "Ngày $number - ${clockText(now.minute)} - ${today.weekdayText()} - ${today.dayMonth()}",
        if (skipped.isEmpty()) null else "Bỏ qua vì đã qua giờ: $skippedText. Không tính lỗi.",
        if (skipped.isEmpty() || s.options.hideKcal) null else "Mục tiêu calo hôm nay còn ${target.grouped()}, đủ khi từ ${rec.kcalEnough.grouped()}.",
    )
}

/** Áp mức ăn của tuần mới. */
internal fun Game.syncKcal(date: LocalDate) {
    val week = s.cycle.weekOf(date)
    val plan = s.kcalPlan
    if (plan.current != null && plan.cycle == s.cycle.number && plan.week == week) return
    s = s.copy(kcalPlan = KcalPlan(current = s.kcalFor(date), cycle = s.cycle.number, week = week, pending = null))
}

internal fun Game.blockedReply(p: Phase): Reply? = when (p) {
    is Phase.Waiting -> Reply(
        Tone.INFO, "Bắt đầu chơi từ ${p.start.weekdayText()} ${p.start.dayMonth()}", "Chưa tới ngày bắt đầu nên chưa ghi được việc nào.",
    )
    is Phase.CatchUp -> Reply(
        Tone.WARN, "Chưa tổng kết ngày ${p.date.dayMonth()}", "Tổng kết ngày đó trước, rồi mới ghi được việc hôm nay.",
    )
    is Phase.Gap -> Reply(Tone.WARN, "${p.days} ngày liền không có ghi nhận", "Trả lời câu hỏi ở màn Hôm nay trước.")
    Phase.Closed -> Reply(Tone.INFO, "Hôm nay đã tổng kết", "Việc mới sẽ tính vào ngày mai.")
    Phase.Unopened, Phase.Running -> null
}

/** Gọi đầu mọi lần ghi việc trong ngày: trả về lý do từ chối, hoặc null nếu nhận. Chưa mở hệ thống thì tự mở lúc này. */
internal fun Game.refuse(): Reply? {
    val current = phase
    blockedReply(current)?.let { return it }
    if (current is Phase.Unopened) notices += openDay()
    return null
}

/** Trả lời câu hỏi về khoảng trống nhiều ngày. */
fun Game.answerGap(played: Boolean): Reply {
    val gap = phase as? Phase.Gap ?: return Reply(Tone.INFO, "Không có khoảng trống nào")
    val last = gap.from.plusDays(gap.days - 1L)
    if (played) {
        s = s.copy(gapAnswered = last.toString())
        return Reply(Tone.INFO, "Tổng kết bù từng ngày", "Bắt đầu từ ngày ${gap.from.dayMonth()}. Mỗi ngày bù tính thêm 1 lỗi vì bỏ tổng kết cuối ngày.")
    }
    // Tạm dừng: ngày vẫn đếm tiếp, chỉ dời mọi hạn đang chờ, không phạt, không nhân nợ.
    val shift = gap.days.toLong()
    fun move(iso: String) = LocalDate.parse(iso).let { if (it >= gap.from) it.plusDays(shift).toString() else iso }
    val paused = (0 until gap.days).associate { i ->
        val date = gap.from.plusDays(i.toLong()).toString()
        date to DayRecord(date = date, paused = true)
    }
    s = s.copy(
        cycle = s.cycle.copy(rest = s.cycle.rest + gap.days),
        days = s.days + paused,
        penalties = s.penalties.map { if (it.waiting) it.copy(due = move(it.due)) else it },
        carried = s.carried.map { if (it.done) it else it.copy(due = move(it.due)) },
    )
    log("tạm dừng | ${gap.days} ngày: ${gap.from.dayMonth()}–${last.dayMonth()} | không tính lỗi")
    return Reply(
        Tone.OK, "Đã tạm dừng ${gap.days} ngày", "Hôm nay là Ngày ${s.cycle.dayOf(today)}. Hạn phạt và nợ được dời theo, không nhân đôi.",
    )
}

/** Việc tự chạy theo thời gian. Gọi mỗi khi mở app và trước mỗi thao tác. */
fun Game.settle() {
    if (now.epochMs > s.lastSeenMs) s = s.copy(lastSeenMs = now.epochMs)
    if (s.playerId.isEmpty()) s = s.copy(playerId = FriendCode.newId())
    adoptTraining()
    endChallengeIfOver()
    when (phase) {
        is Phase.CatchUp, is Phase.Gap, is Phase.Waiting -> return
        else -> Unit
    }
    // Buổi học của ngày cũ không còn hiệu lực.
    s = s.copy(sessions = s.sessions.filter { it.date == today.toString() || it.penaltyId != null })
    rollPenalties(today)
    trim()
}

/** Điện thoại đang chạy lùi giờ so với lần trước (quá 10 phút). */
fun GameState.clockTurnedBack(now: Moment): Boolean = lastSeenMs - now.epochMs > 10 * 60_000L

/** Tính bù các ca đã kết thúc của bảng xếp hạng. */
fun Game.refreshRace() {
    s = s.copy(race = s.race.advance(now, s.xp).state)
}

/** Giữ dữ liệu gọn: ngày quá cũ chỉ còn kết quả, bỏ hình phạt và việc hoãn đã xong từ lâu. */
private fun Game.trim() {
    val oldest = today.minusDays(KEEP_DAYS).toString()
    val past = s.days.filterKeys { it < oldest }
    if (past.isNotEmpty()) {
        s = s.copy(
            days = s.days - past.keys,
            old = s.old + past.mapValues { (_, d) ->
                OldDay(d.report?.dayNumber ?: s.cycle.dayOf(d.day), d.report?.faults?.size ?: 0, d.report?.perfect == true, d.xpGained - d.xpLost, d.paused)
            },
            oldUntil = past.keys.max(),
        )
    }
    val recent = today.minusDays(14).toString()
    s = s.copy(
        penalties = s.penalties.filter { it.waiting || it.due >= recent },
        carried = s.carried.filter { it.due >= recent },
        photoPrints = s.photoPrints.takeLast(600),
    )
}

/** Số ngày giữ đủ chi tiết. */
private const val KEEP_DAYS = 150L
