package vn.hethong.core

/** "chọn thưởng [tên thẻ]" khi lên cấp (mục 12.6). */
fun Game.chooseReward(item: Item): Reply {
    if (s.rewardsWaiting <= 0) return Reply(Tone.INFO, "Chưa có phần thưởng nào đang chờ")
    if (item !in Item.REWARDS) return Reply(Tone.WARN, "${item.label} không chọn được khi lên cấp", "Chỉ có khi quay thẻ ngày hoàn hảo.")
    addItem(item)
    s = s.copy(rewardsWaiting = s.rewardsWaiting - 1)
    log("chọn thưởng lên cấp | ${item.label} | vật phẩm: ${s.itemsLogText()}")
    return Reply(
        Tone.REWARD, "Nhận ${item.label}", "Đang có: ${s.itemsText()}",
        if (s.rewardsWaiting > 0) "Còn ${s.rewardsWaiting} lượt chọn" else null,
    )
}

/** "dùng thẻ miễn phạt [số]": xóa 1 hình phạt bất kỳ, kể cả nợ. */
fun Game.pardon(penaltyId: Int): Reply {
    settle()
    if (s.item(Item.MIEN_PHAT) <= 0) return Reply(Tone.WARN, "Chưa có Thẻ miễn phạt", "Chỉ có khi quay thẻ ngày hoàn hảo.")
    val penalty = s.penalty(penaltyId)?.takeIf { it.waiting } ?: return Reply(Tone.INFO, "Hình phạt này đã xong")
    addItem(Item.MIEN_PHAT, -1)
    waive(penaltyId)
    log("dùng vật phẩm | Thẻ miễn phạt: xóa hình phạt ${penalty.card} | còn: ${s.itemsLogText()}")
    return Reply(Tone.OK, "Đã xóa hình phạt ${penalty.card}", penalty.kind.text(penalty.times).replaceFirstChar { it.uppercase() })
}

internal fun Game.waive(id: Int) {
    s = s.copy(
        penalties = s.penalties.map { if (it.id == id) it.copy(status = PenaltyStatus.WAIVED) else it },
        sessions = s.sessions.filter { it.penaltyId != id },
    )
}

/**
 * Thẻ gợi ý bài: 1 thẻ cho 1 bài, nấc 1 là hướng giải, "gợi ý tiếp" ra nấc 2 (không tốn thêm thẻ).
 * Dùng được trong lúc làm hoặc sau khi chấm. Không bao giờ đưa đáp số.
 */
fun Game.hint(index: Int, graded: Boolean): Reply {
    settle()
    val session = s.studySession()
    val exercises = if (graded) s.lastLesson?.exercises else session?.exercises
    val exercise = exercises?.getOrNull(index) ?: return Reply(Tone.WARN, "Không có bài ${index + 1}")
    if (exercise.hint1.isEmpty()) return Reply(Tone.INFO, "Bài này không có gợi ý sẵn", "Thẻ gợi ý chỉ dùng cho bài Hệ thống giao.")
    if (exercise.hintsOpen >= 2) return Reply(Tone.INFO, "Đã mở hết 2 nấc gợi ý của bài ${index + 1}")
    if (exercise.hintsOpen == 0) {
        if (s.item(Item.GOI_Y) <= 0) return Reply(Tone.WARN, "Chưa có Thẻ gợi ý bài", "Chọn khi lên cấp hoặc quay được ở ngày hoàn hảo.")
        addItem(Item.GOI_Y, -1)
    }
    val next = exercise.copy(hintsOpen = exercise.hintsOpen + 1)
    val list = exercises.mapIndexed { i, e -> if (i == index) next else e }
    if (graded) s = s.copy(lastLesson = s.lastLesson!!.copy(exercises = list)) else putSession(session!!.copy(exercises = list))
    log("dùng vật phẩm | Thẻ gợi ý bài: bài ${index + 1} (nấc ${next.hintsOpen}) | còn: ${s.itemsLogText()}")
    return Reply(Tone.OK, "Bài ${index + 1}, nấc ${next.hintsOpen}", if (next.hintsOpen == 1) next.hint1 else next.hint2)
}

/** Việc có thể cộng thêm 5 phút bằng Thẻ chờ đợi (mục 12.6). */
sealed interface WaitTarget {
    data class PenaltyDue(val id: Int) : WaitTarget
    data object ChallengeTime : WaitTarget
    data class Frame(val mission: MissionId) : WaitTarget
    data object NightCheck : WaitTarget
}

/** Những hạn đang dùng được Thẻ chờ đợi lúc này: chưa tới hạn, hoặc quá hạn chưa đến 5 phút. */
fun GameState.waitTargets(now: Moment): List<Pair<WaitTarget, String>> = buildList {
    val late = 5 * 60_000L
    challenge?.takeIf { !it.finished && it.leftMs(now) > -late }?.let { add(WaitTarget.ChallengeTime to "Quỹ giờ thử thách ${it.type.label}") }
    waitingPenalties.filter { now.epochMs < it.deadlineMs() + late }
        .forEach { add(WaitTarget.PenaltyDue(it.id) to "Hạn hình phạt ${it.card} (${it.dueText(now.date)})") }
    val rec = record(now.date)
    if (rec != null && !rec.closed && rec.openedAt != null) {
        val day = plan.day(now.date)
        fun frame(id: MissionId, end: Int, text: String) {
            val limit = end + (rec.grace[id] ?: 0)
            if (id !in rec.skipped && id !in rec.deferred && now.minute <= limit + 5) add(WaitTarget.Frame(id) to "$text (đến ${clockText(limit)})")
        }
        Meal.entries.filter { it !in rec.meals }.forEach { frame(it.mission, plan.slot(it).end + Rules.MEAL_GRACE, "Khung đúng giờ ${it.spoken}") }
        if (rec.study == null && session(SessionKind.HOC) == null) frame(MissionId.HOC, day.study.start + Rules.ON_TIME_MINUTES, "Khung đúng giờ học chính")
        if (day.english && rec.english == null) {
            // Có thể có 2 khung: liền buổi học chính, và giờ lớp trực tuyến. Lấy khung chưa hết.
            val extra = rec.grace[MissionId.TIENG_ANH] ?: 0
            val ends = listOfNotNull(day.study, day.englishClass).map { it.end + Rules.ON_TIME_MINUTES }
            frame(MissionId.TIENG_ANH, ends.firstOrNull { now.minute <= it + extra + 5 } ?: ends.last(), "Khung đúng giờ Tiếng Anh")
        }
        // Buổi tập đúng giờ tới tận giờ muộn nhất được tập thì thêm phút cũng không tập được nữa.
        val moveEnd = moveFrame(now.date).last
        if (rec.moveXp == 0 && (trainOf(now.date) == null || moveEnd < Rules.PHYSICAL_LATEST)) frame(MissionId.VAN_DONG, moveEnd, "Khung đúng giờ vận động")
        if (hasSide(now.date) && rec.side == null && session(SessionKind.MON_PHU) == null) frame(MissionId.MON_PHU, day.side!!.start + Rules.ON_TIME_MINUTES, "Khung đúng giờ môn phụ")
        add(WaitTarget.NightCheck to "Hạn tổng kết cuối ngày (${clockText(1439 + (rec.grace[MissionId.CUOI_NGAY] ?: 0))})")
    }
    // Sau nửa đêm chưa quá 5 phút: vẫn cứu được hạn tổng kết hôm qua.
    val yesterday = now.date.minusDays(1)
    val old = record(yesterday)
    if (yesterday >= cycle.startDate && old != null && !old.closed && now.epochMs < nightDeadline(yesterday) + late) {
        add(WaitTarget.NightCheck to "Hạn tổng kết ngày ${yesterday.dayMonth()}")
    }
}

/** "dùng thẻ chờ đợi [việc]". */
fun Game.useWait(target: WaitTarget): Reply {
    if (s.item(Item.CHO_DOI) <= 0) return Reply(Tone.WARN, "Chưa có Thẻ chờ đợi")
    val name = s.waitTargets(now).firstOrNull { it.first == target }?.second
        ?: return Reply(Tone.WARN, "Hạn này đã chốt", "Thẻ chờ đợi dùng trước hạn, hoặc chậm nhất 5 phút sau hạn.")
    addItem(Item.CHO_DOI, -1)
    val result = when (target) {
        is WaitTarget.PenaltyDue -> {
            s = s.copy(penalties = s.penalties.map { if (it.id == target.id) it.copy(extraMinutes = it.extraMinutes + 5) else it })
            val p = s.penalty(target.id)!!
            "hạn hình phạt ${p.card} lùi đến ${p.dueText(today)}"
        }
        WaitTarget.ChallengeTime -> {
            s = s.copy(challenge = s.challenge?.let { it.copy(extraMinutes = it.extraMinutes + 5) })
            "quỹ giờ thử thách thêm 5 phút"
        }
        is WaitTarget.Frame -> {
            edit(today) { it.copy(grace = it.grace + (target.mission to (it.grace[target.mission] ?: 0) + 5)) }
            "khung đúng giờ ${target.mission.spoken} thêm 5 phút"
        }
        WaitTarget.NightCheck -> {
            val date = if (s.record(today)?.openedAt != null) today else today.minusDays(1)
            edit(date) { it.copy(grace = it.grace + (MissionId.CUOI_NGAY to (it.grace[MissionId.CUOI_NGAY] ?: 0) + 5)) }
            "hạn tổng kết ngày ${date.dayMonth()} lùi đến ${clockText(1439 + (s.record(date)!!.grace[MissionId.CUOI_NGAY] ?: 0))}"
        }
    }
    log("dùng vật phẩm | Thẻ chờ đợi: $result | còn: ${s.itemsLogText()}")
    return Reply(Tone.OK, "Thêm 5 phút", "$name → ${result}.", "Còn: ${s.itemsText()}")
}
