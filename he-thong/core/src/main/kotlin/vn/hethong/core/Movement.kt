package vn.hethong.core

import java.time.LocalDate

/**
 * Ghi vận động (mục 9.1): vận động bất kỳ, cộng dồn từ 10 phút là đạt.
 * XP và Thể lực lấy mức cao nhất trong ngày chứ không cộng dồn, để không ai bị thưởng vì tập quá sức.
 * [counted] = camera đã đếm đủ bài: tính theo số cái nên không ghi số phút.
 */
fun Game.checkMove(kind: MoveKind, text: String, minutes: Int, exercises: Int = 0, counted: Boolean = false): Reply {
    refuse()?.let { return it }
    val clean = text.trim().ifEmpty { kind.label.lowercase() }
    if (minutes <= 0) return Reply(Tone.WARN, "Khoảng bao nhiêu phút?", "Ví dụ: phụ khiêng đồ 20 phút.")
    if (minutes > 600) return Reply(Tone.WARN, "Số phút chưa hợp lý")
    // Mô tả đã nói số phút ("đi bộ 15 phút") thì không ghi thêm lần nữa.
    val told = counted || Regex("(^|\\D)$minutes\\s*(phút|p\\b|')").containsMatchIn(clean)
    val what = if (told) clean else "$clean $minutes phút"
    val short = if (told) clean else "$clean $minutes'"
    val before = rec
    val day = s.plan.day(today)

    val owed = s.carriedTo(today).firstOrNull { it.mission == MissionId.VAN_DONG && !it.done }
    if (owed != null && before.moveXp > 0) {
        if (minutes < Rules.MOVE_MINUTES) return Reply(Tone.WARN, "Việc hoãn cần từ ${Rules.MOVE_MINUTES} phút")
        val stats = Stats(strength = kind.strength(exercises))
        markCarried(MissionId.VAN_DONG, short)
        gain(kind.xp, stats)
        log("check vận động | bù việc hoãn ${LocalDate.parse(owed.from).dayMonth()}: $what | đạt | ${gainLine(kind.xp, stats)}")
        return Reply(Tone.OK, "Vận động hoãn từ ${LocalDate.parse(owed.from).dayMonth()}: xong", gainLine(kind.xp, stats))
    }

    val moves = before.moves + MoveLog(kind, short, minutes, now.minute, exercises)
    val total = moves.sumOf { it.minutes }
    if (total < Rules.MOVE_MINUTES) {
        edit(today) { it.copy(moves = moves) }
        log("check vận động | $what | cộng dồn $total/${Rules.MOVE_MINUTES} phút")
        return Reply(Tone.INFO, "Đã ghi $minutes phút", "Cộng dồn $total/${Rules.MOVE_MINUTES} phút. Thêm ${Rules.MOVE_MINUTES - total} phút nữa là đạt.")
    }
    val grace = before.grace[MissionId.VAN_DONG] ?: 0
    val inFrame = MissionId.VAN_DONG !in before.skipped &&
        now.minute in (day.move.start - Rules.ON_TIME_MINUTES)..(day.move.end + Rules.ON_TIME_MINUTES + grace)
    val onTime = before.moveOnTime || inFrame
    val xp = moves.maxOf { it.kind.xp } + if (onTime) Rules.XP_ON_TIME else 0
    val strength = moves.maxOf { it.kind.strength(it.exercises) }
    val dXp = (xp - before.moveXp).coerceAtLeast(0)
    val dStrength = (strength - before.moveStrength).coerceAtLeast(0)
    edit(today) {
        it.copy(moves = moves, moveXp = maxOf(xp, it.moveXp), moveStrength = maxOf(strength, it.moveStrength), moveOnTime = onTime)
    }
    gain(dXp, Stats(strength = dStrength))
    val reward = gainLine(dXp, Stats(strength = dStrength))
    log("check vận động | $what | đạt" + if (reward.isEmpty()) "" else " | $reward")
    return Reply(
        Tone.OK, "Vận động: ĐẠT", what.replaceFirstChar(Char::uppercase),
        reward.ifEmpty { "Hôm nay đã nhận đủ XP vận động. Nghỉ ngơi cho cơ hồi phục." },
    )
}

/** Xong buổi tập theo bài gợi ý (mục 9.1). Làm ít hiệp hơn vẫn đạt. */
fun Game.finishWorkout(done: Map<String, List<Int>>, minutes: Int): Reply {
    refuse()?.let { return it }
    val real = done.mapValues { (_, reps) -> reps.map { it.coerceIn(0, 300) } }.filterValues { reps -> reps.any { it > 0 } }
    if (real.isEmpty()) return Reply(Tone.WARN, "Chưa ghi hiệp nào", "Nhập số lần của ít nhất 1 hiệp.")
    s = s.copy(training = Workouts.record(s.training, s.cycle.weekOf(today), real))
    return checkMove(MoveKind.BUOI_TAP, Workouts.describe(real), minutes.coerceAtLeast(Rules.MOVE_MINUTES), exercises = real.size)
}

// ---------------------------------------------------------------------------
// Linh hoạt (mục 11)
// ---------------------------------------------------------------------------

/** "hoãn [việc] – [lý do]": dùng 1 Thẻ hoãn, dời việc sang ngày mai. */
fun Game.defer(mission: MissionId, reason: String): Reply {
    refuse()?.let { return it }
    if (!mission.deferrable) return Reply(Tone.WARN, "Không hoãn được ${mission.spoken}", "Thẻ hoãn dùng cho Học chính, Tiếng Anh, Vận động, Môn phụ.")
    if (s.item(Item.HOAN) <= 0) return Reply(Tone.WARN, "Hết Thẻ hoãn", "Có thêm khi lên cấp hoặc quay được ở ngày hoàn hảo.")
    val record = rec
    val item = s.missions(today).firstOrNull { it.id == mission && it.carried == null }
        ?: return Reply(Tone.WARN, "Hôm nay không có việc này")
    if (item.mark != Mark.TODO) return Reply(Tone.WARN, "${mission.label} hôm nay không cần hoãn")
    if (reason.isBlank()) return Reply(Tone.WARN, "Lý do hoãn là gì?")
    s.studySession()?.let { session ->
        if ((session.kind == SessionKind.HOC && mission == MissionId.HOC) || (session.kind == SessionKind.MON_PHU && mission == MissionId.MON_PHU)) dropSession(session)
    }
    val tomorrow = today.plusDays(1)
    addItem(Item.HOAN, -1)
    edit(today) { it.copy(deferred = record.deferred + (mission to reason.trim())) }
    s = s.copy(
        carried = s.carried + Carried(
            mission, today.toString(), tomorrow.toString(),
            subject = if (mission == MissionId.HOC) s.mainSubject(today) else null, reason = reason.trim(),
        ),
    )
    log("hoãn | ${mission.label} → ${tomorrow.dayMonth()} | lý do: ${reason.trim()} | còn: ${s.itemsLogText()}")
    return Reply(
        Tone.OK, "Đã dời ${mission.label} sang ${tomorrow.dayMonth()}", "Không tính lỗi hôm nay. Ngày mai phải làm, không hoãn tiếp được.",
        "Thẻ hoãn còn ×${s.item(Item.HOAN)}",
    )
}

/** "ốm – [mô tả]": hôm nay chỉ giữ ăn uống (80%) và nghỉ. */
fun Game.reportSick(text: String): Reply {
    refuse()?.let { return it }
    if (rec.sick != null) return Reply(Tone.INFO, "Hôm nay đã báo ốm")
    edit(today) { it.copy(sick = text.trim().ifEmpty { "không khỏe" }) }
    log("ốm | ${text.trim().ifEmpty { "không khỏe" }} | mục tiêu calo hôm nay ${rec.kcalTarget.grouped()}")
    val days = s.sickDays(today)
    return Reply(
        Tone.OK, "Đã ghi ốm. Hôm nay nghỉ", "Chỉ giữ ăn uống" + (if (s.options.hideKcal) "" else ", mục tiêu còn ${rec.kcalTarget.grouped()} calo") + ". Các việc khác không tính lỗi.",
        "Hình phạt đến hạn hôm nay được dời sang mai, không nhân đôi.",
        if (days > 2) "Đã ốm $days ngày liền. Nên đi khám." else null,
    )
}

fun Game.recover(): Reply {
    refuse()?.let { return it }
    if (rec.sick == null && !rec.unwell) return Reply(Tone.INFO, "Hôm nay không báo ốm")
    edit(today) { it.copy(sick = null, unwell = false) }
    log("bỏ báo ốm")
    return Reply(Tone.OK, "Đã bỏ báo ốm", "Các việc hôm nay tính như thường.")
}

/** Chóng mặt, đau khớp: cấm hình phạt thể lực và thử thách thể lực trong ngày (mục 12.5). */
fun Game.reportUnwell(): Reply {
    refuse()?.let { return it }
    edit(today) { it.copy(unwell = true) }
    log("không khỏe | chóng mặt hoặc đau khớp: dừng mọi việc thể lực hôm nay")
    return Reply(
        Tone.WARN, "Dừng mọi việc thể lực hôm nay", "Hình phạt thể lực được dời, không nhân đôi.",
        "Ngất, tim đập nhanh khi nghỉ, khó thở, phù chân hoặc tiêu chảy kéo dài: đi khám ngay.",
    )
}

/** Số ngày ốm liên tiếp tính đến [date]. */
fun GameState.sickDays(date: LocalDate): Int =
    generateSequence(date) { it.minusDays(1) }.takeWhile { record(it)?.sick != null }.count()

/** Đoán loại vận động từ chữ. Trả về loại và số bài (với buổi tập). */
fun guessMove(text: String): Pair<MoveKind, Int> {
    val t = " ${text.unaccent().lowercase()} "
    fun has(vararg keys: String) = keys.any { " $it" in t }
    val drills = Workouts.DRILLS.count { it.name.unaccent().lowercase() in t }
    return when {
        has("the duc o truong", "gio the duc", "giao duc the chat", "gdtc") -> MoveKind.O_TRUONG to 0
        drills > 0 -> MoveKind.BUOI_TAP to drills
        has("khuan", "khieng", "vac", "be do", "chay", "nhay", "bong", "da cau", "cau long", "boi", "leo", "dap xe", "xe dap", "vo ", "the thao", "chuyen do") -> MoveKind.DOI_THUONG to 0
        has("tap a", "tap b", "tap c", "tap ta", "gym", "buoi tap", "khang luc", "keo xa") -> MoveKind.BUOI_TAP to 1
        else -> MoveKind.NHE to 0
    }
}
