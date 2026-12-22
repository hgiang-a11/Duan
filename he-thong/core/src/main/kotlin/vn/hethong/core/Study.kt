package vn.hethong.core

import java.time.LocalDate
import kotlin.random.Random

/** Yêu cầu mở một buổi học. */
class StudyRequest(
    val kind: SessionKind,
    val subject: Subject,
    val topic: String = "",
    val math: MathChapter? = null,
    val code: CodeChapter? = null,
    /** Số bài Hệ thống giao (Toán, lập trình). */
    val count: Int = 4,
    /** Làm bài của lớp hoặc sách, tự chấm: số bài. 0 = Hệ thống giao. */
    val ownCount: Int = 0,
    val deadline: Boolean = false,
    /** Với việc hoãn từ hôm trước: việc nào. */
    val mission: MissionId? = null,
    val penaltyId: Int? = null,
)

/** Buổi học đang mở (không tính khung giờ cắt màn hình, vì cái đó chạy song song được). */
fun GameState.studySession(): Session? = sessions.firstOrNull { it.kind != SessionKind.MAN_HINH }

internal fun Game.putSession(session: Session) {
    s = s.copy(sessions = s.sessions.filter { it.key != session.key } + session)
}

internal fun Game.dropSession(session: Session) {
    s = s.copy(sessions = s.sessions.filter { it.key != session.key })
}

internal val Session.key: String get() = "$kind/${penaltyId ?: ""}"

/** Tên gọi của buổi học trong nhật ký và thông báo. */
val Session.title: String
    get() = when (kind) {
        SessionKind.HOC -> "Học chính ${subject.label}"
        SessionKind.MON_PHU -> "Môn phụ ${subject.label}"
        SessionKind.MEDIA -> "Media"
        SessionKind.HOAN -> "${mission?.label ?: "Việc hoãn"} (hoãn)"
        SessionKind.VUNG_PHAT -> "Học bù Vùng trừng phạt"
        SessionKind.THE_PHAT -> "Thẻ phạt"
        SessionKind.MAN_HINH -> "Cắt màn hình"
    }

/** Bắt đầu buổi học (mục 8.2). Môn có đáp án thì Hệ thống giao bài ngay lúc này. */
fun Game.startStudy(ask: StudyRequest): Reply {
    refuse()?.let { return it }
    s.studySession()?.let { return Reply(Tone.WARN, "Đang có buổi dở: ${it.title}", "Xong hoặc hủy buổi đó rồi mới bắt đầu buổi mới.") }
    val record = rec
    val day = s.plan.day(today)
    val minutes = Rules.MIN_STUDY_MINUTES
    when (ask.kind) {
        SessionKind.HOC -> {
            if (record.study != null) return Reply(Tone.INFO, "Học chính hôm nay đã xong")
            if (MissionId.HOC in record.deferred) return Reply(Tone.INFO, "Học chính hôm nay đã dời sang ngày mai")
            val planned = s.mainSubject(today)
            if (ask.subject != planned && !ask.deadline) {
                return Reply(
                    Tone.WARN, "Nhầm môn: hôm nay học ${planned.label}",
                    "Có bài hoặc dự án sắp đến hạn thì chọn \"Bài sắp đến hạn\" để đổi môn.",
                )
            }
            if (ask.deadline) edit(today) { it.copy(deadline = ask.subject) }
        }
        SessionKind.MON_PHU -> {
            if (!s.hasSide(today)) return Reply(Tone.INFO, "Hôm nay không có môn phụ", "Môn phụ có vào Thứ 4, 6, 7, từ Ngày ${Rules.SIDE_FROM_DAY} của lượt.")
            if (record.side != null) return Reply(Tone.INFO, "Môn phụ hôm nay đã xong")
            if (MissionId.MON_PHU in record.deferred) return Reply(Tone.INFO, "Môn phụ hôm nay đã dời sang ngày mai")
        }
        SessionKind.MEDIA -> {
            if (!s.hasMedia(today)) return Reply(Tone.INFO, "Hôm nay không có buổi Media")
            if (record.media != null) return Reply(Tone.INFO, "Media hôm nay đã xong")
        }
        SessionKind.HOAN -> {
            val work = s.carriedTo(today).firstOrNull { it.mission == ask.mission && !it.done }
                ?: return Reply(Tone.INFO, "Không có việc hoãn này")
            if (work.mission != MissionId.HOC && work.mission != MissionId.MON_PHU) return Reply(Tone.INFO, "Việc này không cần bấm giờ")
        }
        SessionKind.VUNG_PHAT -> {
            val zone = s.zone ?: return Reply(Tone.INFO, "Không có Vùng trừng phạt đang mở")
            if (zone.makeupDone) return Reply(Tone.INFO, "Đã xong 30 phút học bù")
        }
        SessionKind.THE_PHAT, SessionKind.MAN_HINH -> return Reply(Tone.INFO, "Mở từ mục Phạt")
    }
    val graded = ask.subject.graded && !ask.deadline && ask.kind != SessionKind.VUNG_PHAT
    val rnd = Random(now.epochMs)
    val side = ask.kind == SessionKind.MON_PHU || (ask.kind == SessionKind.HOAN && ask.mission == MissionId.MON_PHU)
    val count = if (side) ask.count.coerceIn(2, 3) else ask.count.coerceIn(3, 5)
    val exercises = when {
        !graded -> emptyList()
        ask.ownCount > 0 -> List(ask.ownCount.coerceIn(1, 20)) { i ->
            Exercise(ask.subject, "Bài của lớp", 1, "Bài ${i + 1}", AnswerFormat.PHOTO)
        }
        ask.subject == Subject.TOAN -> Lessons.math(ask.math ?: MathChapter.GIOI_HAN, count, rnd)
        else -> Lessons.code(ask.code ?: CodeChapter.CO_BAN, count, s.options.codeLanguage, rnd)
    }
    val topic = ask.topic.trim().ifEmpty {
        when {
            !graded || ask.ownCount > 0 -> ""
            ask.subject == Subject.TOAN -> (ask.math ?: MathChapter.GIOI_HAN).label
            else -> (ask.code ?: CodeChapter.CO_BAN).label
        }
    }
    val session = Session(
        kind = ask.kind, date = today.toString(), subject = ask.subject, topic = topic,
        startMs = now.epochMs, startElapsed = now.elapsedMs, startMinute = now.minute, minMinutes = minutes,
        exercises = exercises, ownProblems = graded && ask.ownCount > 0, mission = ask.mission, deadline = ask.deadline,
    )
    putSession(session)
    val name = when (ask.kind) {
        SessionKind.HOC -> "bắt đầu học"
        SessionKind.MON_PHU -> "bắt đầu phụ"
        else -> "bắt đầu ${session.title.lowercase()}"
    }
    log("$name | ${ask.subject.label}${if (topic.isEmpty()) "" else " – $topic"}" + if (ask.deadline) " (bài sắp đến hạn)" else "")
    val planned = when (ask.kind) {
        SessionKind.HOC -> day.studyMinutes
        else -> minutes
    }
    return Reply(
        Tone.OK, "Bắt đầu lúc ${clockText(now.minute)}: ${ask.subject.label}${if (topic.isEmpty()) "" else " – $topic"}",
        if (exercises.isNotEmpty()) "Giao ${exercises.size} bài. Trong lúc làm không có gợi ý, trừ khi dùng Thẻ gợi ý bài." else null,
        "Kế hoạch $planned phút, nhận \"xong\" từ ${clockText(session.readyAt(now).minute)}.",
    )
}

/** Ghi câu trả lời khi đang làm bài, để tắt app mở lại không mất. */
fun Game.answer(kind: SessionKind, index: Int, text: String?, penaltyId: Int? = null) {
    val session = s.sessions.firstOrNull { it.kind == kind && it.penaltyId == penaltyId } ?: return
    if (index !in session.exercises.indices) return
    putSession(session.copy(exercises = session.exercises.mapIndexed { i, e -> if (i == index) e.copy(given = text) else e }))
}

fun Game.cancelSession(session: Session): Reply {
    dropSession(session)
    log("hủy buổi | ${session.title}")
    return Reply(Tone.INFO, "Đã hủy buổi", "Chưa tính lỗi. Còn làm lại được trước khi check cuối ngày.")
}

/** Cần ảnh khi nộp không: môn không cố định đáp án, bài của lớp tự chấm, bài sắp đến hạn. */
fun GameState.needsPhoto(session: Session): Boolean = options.requirePhoto && when (session.kind) {
    SessionKind.MAN_HINH -> false
    else -> session.exercises.isEmpty() || session.ownProblems
}

/** Xong buổi học (mục 8.2, 10). [photos] là dấu vân của các ảnh gửi kèm. */
fun Game.finishStudy(photos: List<String> = emptyList()): Reply {
    val session = s.studySession() ?: return Reply(Tone.WARN, "Chưa có buổi học nào đang mở", "Bắt đầu học trước, Hệ thống mới tính giờ.")
    blockedReply(phase)?.let { return it }
    if (session.kind == SessionKind.THE_PHAT) return finishPenalty(session.penaltyId ?: -1, photos = photos)

    val minutes = session.minutesAt(now)
    if (minutes < session.minMinutes) {
        val ready = clockText(session.readyAt(now).minute)
        if (session.earlyTries == 1) {
            putSession(session.copy(earlyTries = 2))
            return fakeCheck("gửi \"xong\" sớm lần 2 trong cùng buổi ${session.title}", "Buổi học vẫn chạy, làm tiếp và gửi lại sau $ready.")
        }
        if (session.earlyTries == 0) putSession(session.copy(earlyTries = 1))
        return Reply(
            Tone.WARN, "Mới $minutes phút. Làm tiếp, gửi lại sau $ready.",
            if (session.earlyTries == 0) "Lần này chưa tính lỗi. Đòi xong sớm lần nữa là check giả." else null,
        )
    }
    if (s.needsPhoto(session)) {
        if (photos.isEmpty()) return Reply(Tone.WARN, "Cần 1 ảnh", listOf("Chụp ghi chép, bài vẽ hoặc bài giải của buổi này."), needsPhoto = true)
        if (photos.any { isKnownPhoto(it) }) {
            if (session.photoTries > 0) return fakeCheck("ảnh trùng ảnh cũ trong buổi ${session.title}", "Chụp ảnh mới rồi nộp lại.")
            putSession(session.copy(photoTries = 1))
            return Reply(Tone.WARN, "Ảnh này đã gửi trước đây", listOf("Chụp 1 ảnh khác của buổi hôm nay. Gửi ảnh trùng lần nữa là check giả."), needsPhoto = true)
        }
    }
    val graded = session.exercises.isNotEmpty()
    if (graded && session.exercises.none { it.answered }) return Reply(Tone.WARN, "Chưa trả lời bài nào", "Làm sai không bị phạt, bỏ trống hết thì không tính.")
    rememberPhotos(photos)
    return completeStudy(session, minutes)
}

private fun Game.completeStudy(session: Session, minutes: Int): Reply {
    val graded = session.exercises.isNotEmpty()
    val results = session.exercises.map { it.isRight() }
    val right = results.count { it }
    val total = results.size
    val eighty = graded && right * 100 >= total * 80
    val record = rec
    val day = s.plan.day(today)

    var wisdom = 1
    var streak = s.rightStreak
    if (graded) {
        results.forEach { streak = if (it) streak + 1 else 0 }
        wisdom += streakWisdom(streak)
        s = s.copy(rightStreak = streak, lastLesson = Lesson(today.toString(), session.subject, session.exercises))
    } else if (session.subject in OPEN_SUBJECTS) {
        wisdom += 2
    }

    val mission = when (session.kind) {
        SessionKind.HOC -> MissionId.HOC
        SessionKind.MON_PHU -> MissionId.MON_PHU
        SessionKind.MEDIA -> MissionId.MEDIA
        else -> session.mission
    }
    val slot = when (session.kind) {
        SessionKind.HOC -> day.study
        SessionKind.MON_PHU -> day.side
        else -> null
    }
    val grace = mission?.let { record.grace[it] } ?: 0
    val onTime = slot != null && mission !in record.skipped &&
        session.startMinute in (slot.start - Rules.ON_TIME_MINUTES)..(slot.start + Rules.ON_TIME_MINUTES + grace)

    if (session.kind == SessionKind.VUNG_PHAT) {
        dropSession(session)
        s = s.copy(zone = s.zone?.copy(makeupDone = true))
        log("học bù Vùng trừng phạt | ${session.subject.label} $minutes' | đạt")
        return Reply(Tone.OK, "Xong $minutes phút học bù", if (s.waitingPenalties.isEmpty()) "Đóng Vùng trừng phạt được rồi." else "Còn ${s.waitingPenalties.size} thẻ phạt phải làm.")
    }

    val base = if (mission == MissionId.HOC) Rules.XP_STUDY else Rules.XP_SIDE
    val xp = base + (if (onTime) Rules.XP_ON_TIME else 0) + (if (eighty) Rules.XP_STUDY_RIGHT else 0)
    val entry = StudyLog(
        subject = session.subject, topic = session.topic, minutes = minutes, at = session.startMinute,
        right = if (graded) right else null, total = if (graded) total else null,
        onTime = onTime, xp = xp, wisdom = wisdom, deadline = session.deadline,
        quickAsk = if (graded || session.deadline) null else Lessons.quick(session.subject, Random(now.epochMs)),
    )
    dropSession(session)
    when (session.kind) {
        SessionKind.HOC -> edit(today) { it.copy(study = entry) }
        SessionKind.MON_PHU -> edit(today) { it.copy(side = entry) }
        SessionKind.MEDIA -> edit(today) { it.copy(media = entry) }
        SessionKind.HOAN -> markCarried(session.mission!!, entry.resultText)
        else -> Unit
    }
    gain(xp, Stats(wisdom = wisdom))
    val name = when (session.kind) {
        SessionKind.HOC -> "xong học"
        SessionKind.MON_PHU -> "xong phụ"
        else -> "xong ${session.title.lowercase()}"
    }
    val detail = "${session.subject.label} $minutes'" + (if (session.topic.isEmpty()) "" else " (${session.topic})") + if (graded) " · đúng $right/$total" else ""
    log("$name | $detail | đạt | ${gainLine(xp, Stats(wisdom = wisdom))}" + if (graded) " · chuỗi đúng $streak" else "")
    return Reply(
        Tone.OK, if (graded) "${session.subject.label}: đúng $right/$total bài" else "Xong ${session.subject.label} $minutes phút",
        if (graded) results.withIndex().joinToString(" · ") { (i, ok) -> "Bài ${i + 1} ${if (ok) "đúng" else "sai"}" } else null,
        gainLine(xp, Stats(wisdom = wisdom)),
        if (graded) "Chuỗi đúng: $streak" + (if (right < total) ". Muốn biết sai ở đâu thì dùng Thẻ gợi ý bài." else "") else null,
    )
}

/** Môn không cố định đáp án: mỗi buổi thêm +2 Trí tuệ (mục 12.6). */
private val OPEN_SUBJECTS = setOf(Subject.TRIET, Subject.VE, Subject.DO_HOA)

/** Trả lời câu hỏi nhanh. Không bắt buộc, sai không mất gì. */
fun Game.answerQuick(mission: MissionId, answer: String): Reply {
    val entry = when (mission) {
        MissionId.HOC -> rec.study
        MissionId.MON_PHU -> rec.side
        else -> null
    }
    val ask = entry?.quickAsk
    if (entry == null || ask == null || entry.quick != null || s.record(today)?.closed == true) return Reply(Tone.INFO, "Không có câu hỏi nhanh nào đang chờ")
    val right = ask.isRight(answer)
    val next = entry.copy(quick = right, quickAsk = ask.copy(given = answer))
    edit(today) { if (mission == MissionId.HOC) it.copy(study = next) else it.copy(side = next) }
    if (right) gain(Rules.XP_QUICK, Stats(wisdom = 1))
    log("câu hỏi nhanh | ${entry.subject.label} | ${if (right) "đúng | ${gainLine(Rules.XP_QUICK, Stats(wisdom = 1))}" else "chưa đúng"}")
    return if (right) Reply(Tone.OK, "Đúng", gainLine(Rules.XP_QUICK, Stats(wisdom = 1)))
    else Reply(Tone.INFO, "Chưa đúng", "Không mất gì. Xem lại phần này trong giáo trình.")
}

/** Check Tiếng Anh: 15 phút trên app, hoặc lớp trực tuyến Thứ 2, Thứ 3 (mục 8.1). */
fun Game.checkEnglish(photos: List<String>, online: Boolean = false): Reply {
    refuse()?.let { return it }
    val day = s.plan.day(today)
    val record = rec
    val owed = s.carriedTo(today).firstOrNull { it.mission == MissionId.TIENG_ANH && !it.done }
    if (!day.english && owed == null) return Reply(Tone.INFO, "Hôm nay không có Tiếng Anh")
    if (record.english != null && owed == null) return Reply(Tone.INFO, "Tiếng Anh hôm nay đã xong")
    if (MissionId.TIENG_ANH in record.deferred && owed == null) return Reply(Tone.INFO, "Tiếng Anh hôm nay đã dời sang ngày mai")
    checkPhotos(photos, "ảnh app học hoặc ảnh lớp trực tuyến hôm nay")?.let { return it }

    // Việc hoãn từ hôm qua được tính trước.
    if (owed != null) {
        markCarried(MissionId.TIENG_ANH, if (online) "lớp trực tuyến" else "trên app")
        gain(Rules.XP_ENGLISH, Stats(wisdom = 1))
        log("check tiếng anh | bù việc hoãn ${LocalDate.parse(owed.from).dayMonth()} | đạt | ${gainLine(Rules.XP_ENGLISH, Stats(wisdom = 1))}")
        return Reply(
            Tone.OK, "Tiếng Anh hoãn từ ${LocalDate.parse(owed.from).dayMonth()}: xong", gainLine(Rules.XP_ENGLISH, Stats(wisdom = 1)),
            if (day.english && record.english == null) "Còn 15 phút Tiếng Anh của hôm nay." else null,
        )
    }
    val frames = listOfNotNull(day.study, day.englishClass)
    val grace = record.grace[MissionId.TIENG_ANH] ?: 0
    val onTime = MissionId.TIENG_ANH !in record.skipped &&
        frames.any { now.minute in (it.start - Rules.ON_TIME_MINUTES)..(it.end + Rules.ON_TIME_MINUTES + grace) }
    val xp = Rules.XP_ENGLISH + if (onTime) Rules.XP_ON_TIME else 0
    edit(today) {
        it.copy(
            english = StudyLog(
                subject = Subject.TIENG_ANH, topic = if (online) "lớp trực tuyến" else "", minutes = 15, at = now.minute,
                onTime = onTime, xp = xp, wisdom = 1,
            ),
        )
    }
    gain(xp, Stats(wisdom = 1))
    log("check tiếng anh | ${if (online) "lớp trực tuyến" else "trên app"} | đạt | ${gainLine(xp, Stats(wisdom = 1))}")
    return Reply(Tone.OK, "Tiếng Anh: ĐẠT", gainLine(xp, Stats(wisdom = 1)))
}

/** "deadline [môn]": đổi học chính hôm nay sang bài hoặc dự án sắp đến hạn. */
fun Game.setDeadline(subject: Subject?): Reply {
    refuse()?.let { return it }
    if (rec.study != null) return Reply(Tone.INFO, "Học chính hôm nay đã xong")
    edit(today) { it.copy(deadline = subject) }
    if (subject == null) return Reply(Tone.INFO, "Quay lại môn trong lịch: ${s.plan.day(today).subject.label}")
    log("deadline | học chính đổi sang bài ${subject.label} sắp đến hạn")
    return Reply(Tone.OK, "Học chính hôm nay: bài ${subject.label} sắp đến hạn", "Vẫn bấm giờ, đủ 30 phút, gửi ảnh tiến độ.")
}

// ---------------------------------------------------------------------------
// Ảnh và check giả (mục 10)
// ---------------------------------------------------------------------------

/**
 * Dấu vân ảnh có dạng "mã băm|vân nhìn" (vân nhìn là 64 bit viết dạng hệ 16).
 * Trùng khi mã băm giống hệt, hoặc vân nhìn lệch không quá 4 bit (chụp màn hình lại, lưu lại, đổi cỡ).
 */
fun Game.isKnownPhoto(print: String): Boolean = s.photoPrints.any { samePhoto(it, print) }

internal fun samePhoto(a: String, b: String): Boolean {
    val (hashA, lookA) = a.split('|').let { it[0] to it.getOrNull(1) }
    val (hashB, lookB) = b.split('|').let { it[0] to it.getOrNull(1) }
    if (hashA == hashB) return true
    val x = lookA?.toULongOrNull(16) ?: return false
    val y = lookB?.toULongOrNull(16) ?: return false
    // Ảnh gần như một màu cho vân toàn 0 hoặc toàn 1, không đủ chắc để kết luận.
    if (x.countOneBits() !in 6..58 || y.countOneBits() !in 6..58) return false
    return (x xor y).countOneBits() <= 4
}

internal fun Game.rememberPhotos(photos: List<String>) {
    s = s.copy(photoPrints = s.photoPrints + photos)
}

/** Kiểm tra ảnh cho các check không có buổi bấm giờ. null nghĩa là dùng được (và đã ghi nhớ dấu vân). */
internal fun Game.checkPhotos(photos: List<String>, what: String): Reply? {
    if (!s.options.requirePhoto && photos.isEmpty()) return null
    if (photos.isEmpty()) return Reply(Tone.WARN, "Cần 1 ảnh", listOf(what.replaceFirstChar { it.uppercase() } + "."), needsPhoto = true)
    if (photos.any { isKnownPhoto(it) }) return Reply(Tone.WARN, "Ảnh này đã gửi trước đây", listOf("Chụp ảnh khác: $what."), needsPhoto = true)
    rememberPhotos(photos)
    return null
}

/** Check giả = 2 lỗi, −30 XP, mở Vùng trừng phạt. */
internal fun Game.fakeCheck(why: String, next: String): Reply {
    edit(today) { it.copy(fakeChecks = it.fakeChecks + 1) }
    lose(-Rules.XP_FAKE)
    log("check giả | $why | 2 lỗi | −${-Rules.XP_FAKE} XP | mở Vùng trừng phạt")
    return Reply(
        Tone.BAD, "CHECK GIẢ", "Lý do: $why.",
        "2 lỗi · −${-Rules.XP_FAKE} XP · mở Vùng trừng phạt khi tổng kết",
        if (s.xp == 0) "XP đã về 0: điều kiện reset khi tổng kết." else null,
        next,
    )
}

// ---------------------------------------------------------------------------
// Việc hoãn từ hôm trước
// ---------------------------------------------------------------------------

internal fun Game.markCarried(mission: MissionId, text: String) {
    s = s.copy(
        carried = s.carried.map {
            if (it.mission == mission && it.due == today.toString() && !it.done) it.copy(doneText = text.ifEmpty { "xong" }) else it
        },
    )
}
