package vn.hethong.core

import java.time.LocalDate
import kotlin.random.Random

/** Lý do chưa làm được hình phạt lúc này (luật an toàn, mục 12.5). null = làm được. */
fun GameState.penaltyBlock(penalty: Penalty, now: Moment): String? {
    if (!penalty.kind.physical) return null
    val rec = record(now.date)
    return when {
        rec?.sick != null -> "Đang ốm: hình phạt thể lực được dời, không nhân đôi."
        rec?.unwell == true -> "Đang chóng mặt hoặc đau khớp: hình phạt thể lực được dời, không nhân đôi."
        now.minute > Rules.PHYSICAL_LATEST -> "Sau 22:30 không làm hình phạt thể lực."
        else -> null
    }
}

/** Nhắc thời điểm tập an toàn: 1–3 giờ sau bữa ăn. */
fun GameState.eatingAdvice(now: Moment): String? {
    val last = record(now.date)?.meals?.values?.filter { it.at <= now.minute }?.maxOfOrNull { it.at }
        ?: return "Chưa ăn gì hôm nay. Ăn trước, tập sau bữa ăn 1–3 giờ."
    val gap = now.minute - last
    return when {
        gap < 60 -> "Vừa ăn $gap phút trước. Nên đợi đến ${clockText(last + 60)}."
        gap > 180 -> "Đã ${gap / 60} giờ chưa ăn. Ăn nhẹ trước, đừng tập lúc đói."
        else -> null
    }
}

fun GameState.penalty(id: Int): Penalty? = penalties.firstOrNull { it.id == id }

/** Hạn của hình phạt, ví dụ "23:59" hoặc "00:04 (06/12)" khi có Thẻ chờ đợi. */
fun Penalty.dueText(today: LocalDate): String {
    val minute = 23 * 60 + 59 + extraMinutes
    val day = if (minute >= 1440) dueDate.plusDays(1) else dueDate
    return clockText(minute) + if (day == today) "" else " ${day.dayMonth()}"
}

internal fun Penalty.deadlineMs(): Long = Moment.at(dueDate.plusDays(1), "00:00").epochMs + extraMinutes * 60_000L

/** Mở hình phạt cần bấm giờ (học bù, cắt màn hình, dọn bàn) hoặc cần Hệ thống giao bài. */
fun Game.startPenalty(id: Int, subject: Subject = Subject.TOAN, photos: List<String> = emptyList()): Reply {
    settle()
    val penalty = s.penalty(id)?.takeIf { it.waiting } ?: return Reply(Tone.INFO, "Hình phạt này đã xong")
    s.penaltyBlock(penalty, now)?.let { return Reply(Tone.WARN, "Chưa làm được lúc này", it) }
    if (s.sessions.any { it.penaltyId == id }) return Reply(Tone.INFO, "Hình phạt này đang chạy")
    val k = penalty.times
    val (kind, minutes) = when (penalty.kind) {
        PenaltyCard.HOC_BU -> SessionKind.THE_PHAT to 20 * k
        PenaltyCard.DON_BAN -> SessionKind.THE_PHAT to 15 * k
        PenaltyCard.MANG_XA_HOI, PenaltyCard.GIAI_TRI -> SessionKind.MAN_HINH to 60 * k
        PenaltyCard.GIAI_BAI -> {
            if (penalty.exercises.isEmpty()) {
                val target = if (subject == Subject.LAP_TRINH) Subject.LAP_TRINH else Subject.TOAN
                val exercises = Lessons.penalty(3 * k, target, s.options.codeLanguage, Random(now.epochMs))
                s = s.copy(penalties = s.penalties.map { if (it.id == id) it.copy(exercises = exercises) else it })
                log("bắt đầu phạt | hình phạt 4: giao ${exercises.size} bài ${target.label}")
            }
            return Reply(Tone.OK, "Giao ${3 * k} bài", "Trả lời đủ các bài là xong. Làm sai không bị phạt thêm.")
        }
        else -> return Reply(Tone.INFO, "Hình phạt này không cần bấm giờ")
    }
    if (kind == SessionKind.THE_PHAT) {
        s.studySession()?.let { return Reply(Tone.WARN, "Đang có buổi dở: ${it.title}", "Xong buổi đó rồi mới làm hình phạt.") }
    }
    if (penalty.kind == PenaltyCard.DON_BAN) checkPhotos(photos, "ảnh bàn học trước khi dọn")?.let { return it }
    val session = Session(
        kind = kind, date = today.toString(), subject = Subject.KHAC, topic = penalty.kind.short,
        startMs = now.epochMs, startElapsed = now.elapsedMs, startMinute = now.minute, minMinutes = minutes, penaltyId = id,
    )
    putSession(session)
    val end = clockText(session.readyAt(now).minute)
    log("bắt đầu phạt | hình phạt ${penalty.card} (${penalty.kind.short.lowercase()} ${clockText(now.minute)}–$end)")
    return Reply(Tone.OK, "Bắt đầu hình phạt ${penalty.card}: ${clockText(now.minute)}–$end", penalty.kind.text(k).replaceFirstChar { it.uppercase() })
}

fun Game.answerPenalty(id: Int, index: Int, text: String?) {
    s = s.copy(
        penalties = s.penalties.map { p ->
            if (p.id != id) p else p.copy(exercises = p.exercises.mapIndexed { i, e -> if (i == index) e.copy(given = text) else e })
        },
    )
}

/** "xong phạt [số]" + bằng chứng (mục 12.2). [counted] = camera đã đếm đủ hình phạt thể lực. */
fun Game.finishPenalty(id: Int, photos: List<String> = emptyList(), text: String = "", counted: Boolean = false): Reply {
    settle()
    val penalty = s.penalty(id)?.takeIf { it.waiting } ?: return Reply(Tone.INFO, "Hình phạt này đã xong")
    s.penaltyBlock(penalty, now)?.let { return Reply(Tone.WARN, "Chưa làm được lúc này", it) }
    val k = penalty.times
    val session = s.sessions.firstOrNull { it.penaltyId == id }
    var note = penalty.kind.text(k)
    when (penalty.kind) {
        PenaltyCard.HIT_DAT, PenaltyCard.SQUAT, PenaltyCard.PLANK ->
            if (!counted && !s.options.handTrain) return Reply(Tone.WARN, "Camera đếm đủ mới xong", "Hình phạt thể lực không xác nhận tay. Mở camera để đếm.")
        PenaltyCard.GIAI_BAI -> {
            val left = penalty.exercises.count { !it.answered }
            if (penalty.exercises.isEmpty() || left > 0) return Reply(Tone.WARN, "Còn ${if (penalty.exercises.isEmpty()) 3 * k else left} bài chưa trả lời")
            note = "giải ${penalty.exercises.size} bài, đúng ${penalty.exercises.count { it.isRight() }}"
        }
        PenaltyCard.TOM_TAT -> checkPhotos(photos, "ảnh trang tóm tắt")?.let { return it }
        PenaltyCard.BA_DONG -> {
            val lines = text.lines().count { it.trim().length >= 8 }
            if (lines < 3 * k) return Reply(Tone.WARN, "Mới có $lines/${3 * k} dòng", "Mỗi dòng trả lời một ý: vì sao lỡ, lần sau sửa thế nào.")
            note = text.lines().map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" / ")
        }
        PenaltyCard.HOC_BU, PenaltyCard.DON_BAN, PenaltyCard.MANG_XA_HOI, PenaltyCard.GIAI_TRI -> {
            if (session == null) return Reply(Tone.WARN, "Chưa bấm bắt đầu", "Hình phạt này cần bấm giờ từ lúc bắt đầu.")
            val minutes = session.minutesAt(now)
            if (minutes < session.minMinutes) return Reply(Tone.WARN, "Mới $minutes phút. Làm tiếp, gửi lại sau ${clockText(session.readyAt(now).minute)}.")
            if (penalty.kind == PenaltyCard.HOC_BU) checkPhotos(photos, "ảnh ghi chép buổi học bù")?.let { return it }
            if (penalty.kind == PenaltyCard.DON_BAN) checkPhotos(photos, "ảnh bàn học sau khi dọn")?.let { return it }
            note = "${penalty.kind.short.lowercase()} ${clockText(session.startMinute)}–${clockText(now.minute)}"
        }
    }
    s = s.copy(
        penalties = s.penalties.map { if (it.id == id) it.copy(status = PenaltyStatus.DONE, doneAt = "$today ${clockText(now.minute)}") else it },
        sessions = s.sessions.filter { it.penaltyId != id },
    )
    log("xong phạt | hình phạt ${penalty.card} ($note)")
    val left = s.waitingPenalties.size
    return Reply(
        Tone.OK, "Xong hình phạt ${penalty.card}", if (penalty.kind == PenaltyCard.GIAI_BAI) note.replaceFirstChar { it.uppercase() } + " bài" else null,
        when {
            left > 0 -> "Còn $left hình phạt"
            s.zone != null && !s.zone!!.makeupDone -> "Hết hình phạt. Còn 30 phút học bù để đóng Vùng trừng phạt."
            s.zone != null -> "Hết hình phạt. Đóng Vùng trừng phạt được rồi."
            else -> "Hết hình phạt"
        },
    )
}

/** "xong vùng phạt": đóng khi đã xong mọi hình phạt và 30 phút học bù (mục 12.4). */
fun Game.closeZone(): Reply {
    settle()
    val zone = s.zone ?: return Reply(Tone.INFO, "Không có Vùng trừng phạt đang mở")
    val left = buildList {
        if (s.waitingPenalties.isNotEmpty()) add("${s.waitingPenalties.size} hình phạt")
        if (!zone.makeupDone) add("30 phút học bù")
    }
    if (left.isNotEmpty()) return Reply(Tone.WARN, "Chưa đóng được", "Còn: ${left.joinToString(", ")}.")
    s = s.copy(zone = null)
    log("xong vùng phạt | Vùng trừng phạt đã đóng")
    return Reply(Tone.OK, "Vùng trừng phạt đã đóng", "Giải trí và mạng xã hội dùng lại bình thường.")
}

/**
 * Hình phạt quá hạn trước ngày [upTo] thành nợ và nhân đôi cho mỗi ngày trễ (mục 12.3), nhưng không vượt trần mỗi ngày
 * của loại đó, để nợ lúc nào cũng làm được trong một ngày.
 * Hình phạt còn hạn nhờ Thẻ chờ đợi thì chưa tính.
 */
internal fun Game.rollPenalties(upTo: LocalDate) {
    val messages = mutableListOf<String>()
    s.penalties.forEach { old ->
        var p = old
        while (p.waiting && p.dueDate < upTo && now.epochMs >= p.deadlineMs()) {
            p = p.copy(times = doubled(p, s.waitingPenalties.filter { it.id != p.id }), debt = true, due = p.dueDate.plusDays(1).toString(), extraMinutes = 0, exercises = emptyList())
        }
        if (p != old) {
            messages += "hình phạt ${p.card} → ${p.kind.text(p.times)}"
            s = s.copy(penalties = s.penalties.map { if (it.id == p.id) p else it }, sessions = s.sessions.filter { it.penaltyId != p.id })
        }
    }
    if (messages.isEmpty()) return
    log("quá hạn phạt | thành nợ, nhân đôi: ${messages.joinToString("; ")}", date = upTo, minute = if (upTo == today) now.minute else 0)
    notices += Reply(Tone.BAD, "Phạt quá hạn thành nợ, nhân đôi", messages.map { it.replaceFirstChar { c -> c.uppercase() } })
}

/** Dời hạn hình phạt 1 ngày, không nhân đôi: ngày ốm dời hết, ngày không khỏe chỉ dời loại thể lực. */
internal fun Game.postponePenalties(date: LocalDate, onlyPhysical: Boolean) {
    s = s.copy(
        penalties = s.penalties.map {
            if (it.waiting && it.due == date.toString() && (!onlyPhysical || it.kind.physical)) it.copy(due = date.plusDays(1).toString()) else it
        },
    )
}

/** Số thứ i khi rút lúc phút M: (M + 7×i) chia 10 lấy dư, cộng 1 (mục 12.2). */
fun rawCard(minute: Int, index: Int): Int = (minute + 7 * index) % 10 + 1

/** Tổng việc này có vượt trần mỗi ngày của loại đó không (mục 12.3). Loại kỷ luật không có trần. */
private fun PenaltyGroup.over(sum: PenaltyLoad): Boolean = when (this) {
    PenaltyGroup.THE_LUC -> sum.sets > PenaltyLoad.CAP_SETS
    PenaltyGroup.MAN_HINH -> sum.screenHours > PenaltyLoad.CAP_SCREEN_HOURS
    PenaltyGroup.HOC -> sum.studyShare > 1.0001
    PenaltyGroup.KY_LUAT -> false
}

/** Bội số mới của hình phạt quá hạn: gấp đôi, hoặc mức lớn nhất mà cộng với các hình phạt khác vẫn chưa vượt trần. */
private fun doubled(p: Penalty, others: List<Penalty>): Int {
    val rest = others.fold(PenaltyLoad()) { sum, o -> sum + o.load }
    val top = if (p.kind.group == PenaltyGroup.KY_LUAT) minOf(p.times * 2, maxOf(p.times, 4)) else p.times * 2
    return (top downTo p.times).firstOrNull { !p.kind.group.over(rest + p.kind.load * it) } ?: p.times
}

/** Rút [count] hình phạt. Trùng hoặc bị cấm thì lấy số kế tiếp. Trả về cả số lần không rút được vì hết bộ. */
internal fun drawCards(minute: Int, count: Int, banPhysical: Boolean, already: PenaltyLoad): Pair<List<DrawnCard>, Int> {
    val taken = mutableSetOf<Int>()
    val cards = mutableListOf<DrawnCard>()
    var load = already
    var lost = 0
    for (i in 0 until count) {
        val raw = rawCard(minute, i)
        val number = generateSequence(raw) { it % 10 + 1 }.take(10)
            .firstOrNull { it !in taken && !(banPhysical && PenaltyCard.of(it).physical) }
        if (number == null) {
            lost++
            continue
        }
        taken += number
        val card = PenaltyCard.of(number)
        val over = card.group.over(load + card.load)
        if (!over) load += card.load
        cards += DrawnCard(i, number, raw, over)
    }
    return cards to lost
}
