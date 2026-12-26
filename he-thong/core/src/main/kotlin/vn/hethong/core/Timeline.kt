package vn.hethong.core

import java.time.LocalDate

// ---------------------------------------------------------------------------
// Lịch tháng
// ---------------------------------------------------------------------------

/** Kết quả của một ô trên lịch tháng. */
enum class DayFace(val label: String) {
    PERFECT("hoàn hảo"),
    CLEAN("không lỗi"),
    FAULTY("có lỗi"),
    PAUSED("tạm dừng"),
    TODAY("hôm nay"),
    /** Ngày đã qua mà chưa tổng kết. */
    OPEN("chưa tổng kết"),
    FUTURE("chưa tới"),
    /** Trước ngày bắt đầu. */
    BEFORE("trước khi chơi"),
}

fun GameState.face(date: LocalDate, today: LocalDate): DayFace {
    if (date < cycle.startDate) return DayFace.BEFORE
    val rec = record(date)
    val report = rec?.report
    val past = old[date.toString()]
    return when {
        report != null -> if (report.perfect) DayFace.PERFECT else if (report.faults.isEmpty()) DayFace.CLEAN else DayFace.FAULTY
        rec?.paused == true || past?.paused == true -> DayFace.PAUSED
        past != null -> if (past.perfect) DayFace.PERFECT else if (past.faults == 0) DayFace.CLEAN else DayFace.FAULTY
        date == today -> DayFace.TODAY
        date < today -> DayFace.OPEN
        else -> DayFace.FUTURE
    }
}

// ---------------------------------------------------------------------------
// Thời gian biểu của một ngày
// ---------------------------------------------------------------------------

/** Một mốc trong thời gian biểu. */
data class TimeEntry(val at: Int, val end: Int?, val title: String, val detail: String, val kind: Kind) {
    enum class Kind { WAKE, NOTE, CLASS, MOVE, MEAL, STUDY, NIGHT, SLEEP }

    val timeText: String get() = if (end == null) hourText(at) else "${hourText(at)}–${hourText(end)}"
}

/** Lịch của một ngày cụ thể (mục 5): giờ học, giờ ăn, lớp, vận động, giờ ngủ. */
fun GameState.timeline(date: LocalDate): List<TimeEntry> {
    val day = plan.day(date)
    val kcal = recordOrPreview(date).kcal
    return buildList {
        add(TimeEntry(day.wake, null, "Dậy", if (date.dayOfWeek.value == 7) "cân sau khi đi vệ sinh, trước khi ăn" else "", TimeEntry.Kind.WAKE))
        Meal.entries.forEach { meal ->
            val slot = plan.slot(meal)
            val at = day.mealAt[meal]
            val detail = listOfNotNull(if (at == null) null else "khung ${slot.text}", if (options.hideKcal) null else "${kcal[meal]} calo")
            add(TimeEntry(at ?: slot.start, if (at == null) slot.end else null, meal.label, detail.joinToString(" · "), TimeEntry.Kind.MEAL))
        }
        day.classes.forEach { add(TimeEntry(it.slot.start, it.slot.end, it.name, it.note, TimeEntry.Kind.CLASS)) }
        val subject = mainSubject(date)
        add(
            TimeEntry(
                day.study.start, day.study.end, if (day.light) "Học nhẹ ${subject.label}" else "Học chính ${subject.label}",
                "${day.studyMinutes} phút" + if (day.english) " + Tiếng Anh ${day.englishMinutes} phút" else "", TimeEntry.Kind.STUDY,
            ),
        )
        day.side?.let { side ->
            add(TimeEntry(side.start, side.end, "Môn phụ", if (hasSide(date)) "Lập trình hoặc Đồ họa, 30 phút" else "có từ Ngày ${Rules.SIDE_FROM_DAY}", TimeEntry.Kind.STUDY))
        }
        if (hasMedia(date)) add(TimeEntry(day.study.end, null, "Media", "30 phút, không bắt buộc", TimeEntry.Kind.STUDY))
        // Giờ thể dục ở trường trùng luôn giờ lớp thì không ghi thêm một dòng.
        val move = moveSlot(date)
        if (day.classes.none { it.slot == move }) add(TimeEntry(move.start, move.end, "Vận động", moveHint(date), TimeEntry.Kind.MOVE))
        day.notes.forEach { add(TimeEntry(it.at, it.end, it.text, "", TimeEntry.Kind.NOTE)) }
        add(TimeEntry(nightAt(date), null, "Tổng kết cuối ngày", if (date.dayOfWeek.value == 7) "kèm báo cáo tuần" else "", TimeEntry.Kind.NIGHT))
        add(TimeEntry(day.sleep, null, "Ngủ", "", TimeEntry.Kind.SLEEP))
    }.sortedWith(compareBy({ it.at }, { it.kind.ordinal }))
}

// ---------------------------------------------------------------------------
// Lời nhắc
// ---------------------------------------------------------------------------

/** Một lời nhắc. [slot] giống nhau thì lời nhắc sau thay lời nhắc trước. */
data class Reminder(val atMs: Long, val slot: String, val title: String, val text: String)

/**
 * Các lời nhắc có giờ hiện nằm trong ([fromMs], [toMs]], tính theo trạng thái hiện tại: việc đã xong,
 * đã hoãn hoặc đã bỏ qua thì không nhắc nữa.
 */
fun GameState.reminders(fromMs: Long, toMs: Long): List<Reminder> {
    if (!options.notifications) return emptyList()
    val first = Moment(fromMs).date
    val last = Moment(toMs).date
    val all = generateSequence(first) { it.plusDays(1) }.takeWhile { it <= last }.flatMap { dayReminders(it) } + workReminders()
    return all.filter { it.atMs in (fromMs + 1)..toMs }.sortedBy { it.atMs }.toList()
}

private fun GameState.dayReminders(date: LocalDate): List<Reminder> {
    if (date < cycle.startDate) return emptyList()
    val rec = recordOrPreview(date)
    if (rec.closed) return emptyList()
    val day = plan.day(date)
    val zero = Moment.at(date, "00:00").epochMs
    val todo = missions(date).filter { it.mark == Mark.TODO && it.carried == null }.map { it.id }.toSet()
    val o = options
    return buildList {
        fun add(minute: Int, id: MissionId, title: String, text: String) {
            add(Reminder(zero + (minute + (rec.grace[id] ?: 0)) * 60_000L, id.name, title, text))
        }
        if (rec.openedAt == null && o.remindMeals) {
            val n = cycle.dayOf(date)
            add(
                Reminder(
                    zero + day.wake * 60_000L, "MO_NGAY", "Ngày $n, ${date.weekdayText()}",
                    (if (MissionId.CAN in todo) "Cân trước khi ăn. " else "") + "Mở hệ thống để nhận nhiệm vụ.",
                ),
            )
        }
        if (o.remindMeals) {
            Meal.entries.filter { it.mission in todo }.forEach { meal ->
                val slot = plan.slot(meal)
                val amount = if (o.hideKcal) "" else " · ${rec.mealTarget(meal)} calo"
                add(maxOf(day.mealAt[meal] ?: slot.start, day.wake + 5), meal.mission, meal.label, "Khung ${slot.text}$amount")
                if (meal.main) add(slot.end + 15, meal.mission, "Chưa ghi ${meal.spoken}", "Đúng giờ đến ${clockText(slot.end + Rules.MEAL_GRACE)}. Bỏ một bữa chính là mở Vùng trừng phạt.")
            }
        }
        if (o.remindStudy) {
            val busy = sessions.any { it.kind == SessionKind.HOC && it.date == date.toString() }
            if (MissionId.HOC in todo && !busy) {
                add(day.study.start, MissionId.HOC, "Học ${mainSubject(date).label} ${day.studyMinutes} phút", if (day.english) "Rồi Tiếng Anh ${day.englishMinutes} phút." else "Ngày nhẹ, học xong nghỉ.")
                add(day.study.start + 45, MissionId.HOC, "Chưa bắt đầu học", "Bắt đầu trước ${clockText(day.study.start + Rules.ON_TIME_MINUTES)} vẫn tính đúng giờ.")
            }
            if (MissionId.MON_PHU in todo) add(day.side!!.start, MissionId.MON_PHU, "Môn phụ 30 phút", "Lập trình hoặc Đồ họa.")
        }
        if (o.remindMove && MissionId.VAN_DONG in todo) {
            val train = trainOf(date)
            val start = moveSlot(date).start
            if (train == null) add(start, MissionId.VAN_DONG, "Vận động", "Gợi ý: ${day.hint}. Vận động bất kỳ 10 phút cũng đạt.")
            else add(start, MissionId.VAN_DONG, "Tập ${train.text}", workouts(date).first().run { drills - done }.joinToString(", ") { it.label } + ". Camera đếm đủ mới đạt.")
        }
        if (o.remindNight) {
            val cards = waitingPenalties.filter { it.dueDate == date }
            if (cards.isNotEmpty()) {
                val names = cards.joinToString(", ") { it.kind.short.lowercase() }
                add(Reminder(zero + hm(19, 30) * 60_000L, "PHAT", "Còn ${cards.size} hình phạt hôm nay", "$names. Hạn 23:59, quá hạn là nhân đôi."))
            }
            add(nightAt(date), MissionId.CUOI_NGAY, "Tổng kết cuối ngày", if (date.dayOfWeek.value == 7) "Chốt ngày kèm báo cáo tuần." else "Chốt ngày trước 23:59.")
            add(hm(23, 20), MissionId.CUOI_NGAY, "Còn 40 phút để tổng kết", "Quá 23:59 là thêm 1 lỗi.")
        }
    }
}

/** Buổi đang làm: báo khi đủ giờ để nộp. */
private fun GameState.workReminders(): List<Reminder> = sessions.map { session ->
    Reminder(
        session.startMs + session.minMinutes * 60_000L, "BUOI_${session.kind}", "Đủ ${durationText(session.minMinutes)}",
        when (session.kind) {
            SessionKind.MAN_HINH -> "Xong khung cắt màn hình. Mở app để xác nhận."
            SessionKind.THE_PHAT -> "Hình phạt đủ giờ. Mở app để nộp."
            else -> "Mở app để nộp bài, hoặc học tiếp cho trọn buổi."
        },
    )
}
