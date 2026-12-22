package vn.hethong.core

import kotlin.random.Random

/** Lý do chưa an toàn để chơi thử thách Thể lực (mục 12.9). null = được. */
fun GameState.physicalChallengeBlock(now: Moment): String? {
    val rec = record(now.date)
    val lastMeal = rec?.meals?.filterKeys { it.main }?.values?.maxOfOrNull { it.at }
    return when {
        rec?.sick != null || rec?.unwell == true -> "Đang ốm hoặc không khỏe."
        now.minute > Rules.PHYSICAL_LATEST -> "Đã sau 22:30."
        lastMeal == null -> "Chưa ăn bữa chính nào hôm nay."
        now.minute - lastMeal < 60 -> "Bữa chính gần nhất chưa được 1 giờ. Đợi đến ${clockText(lastMeal + 60)}."
        now.minute - lastMeal > 180 -> "Bữa chính gần nhất đã quá 3 giờ. Ăn rồi quay lại sau 1 giờ."
        else -> null
    }
}

/** Kết quả quay loại thử thách ngẫu nhiên. [type] = null nghĩa là ra số 9: người chơi tự chọn. */
data class ChallengeRoll(val digits: List<Int>, val type: ChallengeType?)

/** "dùng thẻ thử thách ngẫu nhiên": đọc bảng số, ra Thể lực mà không an toàn thì đọc số kế tiếp. */
fun GameState.rollChallenge(now: Moment): ChallengeRoll {
    val reader = RandomTable.reader(now)
    val safe = physicalChallengeBlock(now) == null
    val digits = mutableListOf<Int>()
    while (true) {
        val digit = reader.next()
        digits += digit
        val type = ChallengeType.ofDigit(digit)
        if (type == ChallengeType.THE_LUC && !safe) continue
        return ChallengeRoll(digits, type)
    }
}

/** Dùng Thẻ thử thách. Giờ bắt đầu là lúc giao Ải 1. */
fun Game.startChallenge(type: ChallengeType, roll: ChallengeRoll? = null): Reply {
    refuse()?.let { return it }
    if (s.challenge?.over(now) == false) return Reply(Tone.INFO, "Đang có thử thách ${s.challenge!!.type.label}")
    if (s.item(Item.THU_THACH) <= 0) return Reply(Tone.WARN, "Chưa có Thẻ thử thách", "Chọn khi lên cấp hoặc quay được ở ngày hoàn hảo.")
    if (rec.challengeUsed) return Reply(Tone.WARN, "Hôm nay đã dùng 1 Thẻ thử thách", "Mỗi ngày tối đa 1 thẻ.")
    if (type == ChallengeType.THE_LUC) s.physicalChallengeBlock(now)?.let { return Reply(Tone.WARN, "Chưa an toàn cho thử thách Thể lực", it) }
    if (type == ChallengeType.GO_PHIM && s.typingBase == null) return Reply(Tone.WARN, "Chưa đo tốc độ nền", "Gõ thử 1 đoạn để đo trước, chưa tốn thẻ.")
    addItem(Item.THU_THACH, -1)
    edit(today) { it.copy(challengeUsed = true) }
    val seed = now.epochMs
    s = s.copy(
        challenge = Challenge(
            type = type, date = today.toString(), startMs = now.epochMs, startElapsed = now.elapsedMs, startMinute = now.minute,
            tasks = Lessons.gate(type, 1, s.options.codeLanguage, s.typingBase ?: 0, Random(seed)), seed = seed,
        ),
    )
    val end = clockText(now.minute + type.minutes)
    log(
        "dùng thẻ thử thách | ${type.label} ${clockText(now.minute)}–$end" +
            (roll?.let { " | quay ${it.digits.joinToString(" → ")}" } ?: "") + " | còn: ${s.itemsLogText()}",
    )
    return Reply(Tone.REWARD, "Thử thách ${type.label}: ${type.minutes} phút", "Ải 1 có 3 thử thách, 5 XP mỗi thử thách. Kết thúc lúc $end.")
}

fun Game.setTypingBase(wordsPerMinute: Int) {
    s = s.copy(typingBase = wordsPerMinute.coerceIn(5, 200))
    log("đo tốc độ gõ nền | ${s.typingBase} từ/phút")
}

/** Nộp một thử thách. Sai thì làm lại trong thời gian còn lại. */
fun Game.submitTask(index: Int, answer: String, photos: List<String> = emptyList()): Reply {
    endChallengeIfOver()
    val c = s.challenge?.takeIf { !it.finished } ?: return Reply(Tone.WARN, "Hết giờ thử thách", "Bài gửi sau giờ kết thúc không tính.")
    val task = c.tasks.getOrNull(index) ?: return Reply(Tone.WARN, "Không có thử thách này")
    if (index in c.solved) return Reply(Tone.INFO, "Thử thách này đã đạt")
    if (task.format == AnswerFormat.PHOTO) checkPhotos(photos, "ảnh bài vẽ")?.let { return it }
    val filled = task.copy(given = answer)
    if (!filled.isRight()) {
        // Chọn đáp án sai thì đổi câu khác cùng ải, để không đoán mò từng đáp án.
        val next = if (task.format == AnswerFormat.CHOICE) {
            val used = c.tasks.map { it.prompt }.toSet()
            val pool = Lessons.gate(c.type, c.gate, s.options.codeLanguage, s.typingBase ?: 0, Random(now.epochMs)).filter { it.format == AnswerFormat.CHOICE }
            pool.firstOrNull { it.prompt !in used } ?: task
        } else {
            filled
        }
        s = s.copy(challenge = c.copy(tasks = c.tasks.mapIndexed { i, t -> if (i == index) next else t }))
        val why = if (task.format == AnswerFormat.ESSAY) sentenceProblems(answer, task.criteria).joinToString(", ") else null
        return Reply(Tone.WARN, "Chưa đúng", why ?: if (task.format == AnswerFormat.CHOICE) "Đổi sang câu khác cùng ải." else "Làm lại được khi còn giờ.")
    }
    val points = Challenge.pointsAt(c.gate)
    val solved = c.solved + index
    val full = solved.size == c.tasks.size
    val stat = if (full) c.type.stat else Stats()
    gain(points, stat)
    val tasks = c.tasks.mapIndexed { i, t -> if (i == index) filled else t }
    var next = c.copy(tasks = tasks, solved = solved, xp = c.xp + points, stats = c.stats + stat)
    if (!full) {
        s = s.copy(challenge = next)
        return Reply(Tone.OK, "Đạt ${solved.size}/${c.tasks.size}", "+$points XP")
    }
    next = next.copy(passed = c.passed + GateScore(tasks.size, tasks.size, tasks.size * points))
    if (c.gate == c.type.gates) {
        s = s.copy(challenge = next.copy(finished = true))
        logChallenge()
        return Reply(Tone.REWARD, "Qua trọn ${c.type.gates} ải!", "Tổng ${gainLine(next.xp, next.stats)}")
    }
    val gate = c.gate + 1
    s = s.copy(
        challenge = next.copy(
            gate = gate, solved = emptySet(),
            tasks = Lessons.gate(c.type, gate, s.options.codeLanguage, s.typingBase ?: 0, Random(c.seed + gate)),
        ),
    )
    return Reply(
        Tone.REWARD, "Qua ải ${c.gate}", gainLine(points, stat),
        "Ải $gate: ${Challenge.tasksAt(gate)} thử thách, ${Challenge.pointsAt(gate)} XP mỗi thử thách",
    )
}

/** Dừng sớm: giữ phần đã làm, không bị phạt. */
fun Game.stopChallenge(): Reply {
    val c = s.challenge?.takeIf { !it.finished } ?: return Reply(Tone.INFO, "Không có thử thách nào đang chạy")
    s = s.copy(challenge = c.copy(finished = true))
    logChallenge()
    return Reply(Tone.OK, "Dừng thử thách", s.challenge!!.summary, gainLine(c.xp, c.stats).ifEmpty { "Không qua cũng không bị phạt" })
}

internal fun Game.endChallengeIfOver() {
    val c = s.challenge ?: return
    // Chờ 5 phút sau hạn để còn kịp dùng Thẻ chờ đợi, nhưng bài nộp trễ vẫn không tính.
    if (c.finished || c.leftMs(now) > 0) return
    s = s.copy(challenge = c.copy(finished = true))
    logChallenge()
    notices += Reply(Tone.INFO, "Hết giờ thử thách ${c.type.label}", s.challenge!!.summary, gainLine(c.xp, c.stats).ifEmpty { "Không qua cũng không bị phạt" })
}

private fun Game.logChallenge() {
    val c = s.challenge ?: return
    log("thử thách ${c.type.label} | ${clockText(c.startMinute)}–${clockText(c.startMinute + c.budgetMinutes)} | ${c.summary} | ${gainLine(c.xp, c.stats).ifEmpty { "+0 XP" }}")
}

fun Game.dismissChallenge() {
    if (s.challenge?.finished == true) s = s.copy(challenge = null)
}
