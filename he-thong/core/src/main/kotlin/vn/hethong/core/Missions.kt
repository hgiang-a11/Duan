package vn.hethong.core

import java.time.LocalDate

/** Một ô trong danh sách nhiệm vụ. */
data class Mission(
    val id: MissionId,
    val mark: Mark,
    val title: String,
    val detail: String = "",
    /** Thiếu thì tính 1 lỗi. */
    val required: Boolean = true,
    val slot: Slot? = null,
    /** Việc này được hoãn từ hôm trước sang. */
    val carried: Carried? = null,
) {
    /** Đúng cách viết ở mục 15: "☐ Ăn trưa 11:00–12:00 — 600 kcal", "☑ Học chính — Toán 5/5 đúng". */
    val line: String
        get() {
            val withHour = carried == null && (id.meal != null || id == MissionId.HOC || id == MissionId.TIENG_ANH || id == MissionId.MON_PHU || id == MissionId.CUOI_NGAY)
            val separator = when {
                detail.isEmpty() -> ""
                id == MissionId.DU_CALO -> ": "
                mark == Mark.TODO && withHour -> " "
                else -> " — "
            }
            return "${mark.symbol} $title$separator$detail"
        }
}

private const val PASSED = "đã qua giờ lúc mở hệ thống"
private const val MOVED = "dời sang ngày mai"
private const val NEXT_FREE = "dời sang ngày trống kế tiếp"

/** Mức ăn của một ngày: mức đang áp dụng, hoặc mức sẽ áp dụng khi sang tuần mới. */
fun GameState.kcalFor(date: LocalDate): KcalLevel {
    val week = cycle.weekOf(date)
    val current = kcalPlan.current
    return if (current != null && kcalPlan.cycle == cycle.number && kcalPlan.week == week) current
    else nextKcalLevel(week, current, kcalPlan.pending ?: KcalAdjust.THEO_BANG)
}

/** Bản ghi của ngày, hoặc bản xem trước nếu ngày đó chưa có gì. */
fun GameState.recordOrPreview(date: LocalDate): DayRecord =
    record(date) ?: DayRecord(date = date.toString(), kcal = kcalFor(date))

/** Thứ này có môn phụ không (từ Ngày 8). */
fun GameState.hasSide(date: LocalDate): Boolean = plan.day(date).side != null && cycle.playedOf(date) >= Rules.SIDE_FROM_DAY

fun GameState.hasMedia(date: LocalDate): Boolean = options.mediaSaturday && date.dayOfWeek.value == 6

/** Môn học chính của ngày, đã tính "deadline". */
fun GameState.mainSubject(date: LocalDate): Subject = recordOrPreview(date).deadline ?: plan.day(date).subject

/** Việc hoãn từ hôm trước phải làm trong ngày này. */
fun GameState.carriedTo(date: LocalDate): List<Carried> = carried.filter { it.due == date.toString() }

/** Danh sách nhiệm vụ đúng thứ tự mục 15. [closing] = đang tổng kết: ô chưa làm thành ☒. */
fun GameState.missions(date: LocalDate, closing: Boolean = false): List<Mission> {
    val rec = recordOrPreview(date)
    val day = plan.day(date)
    val sick = rec.sick != null
    val hide = options.hideKcal

    fun mark(id: MissionId, done: Boolean, required: Boolean = true): Mark = when {
        done -> Mark.DONE
        id in rec.skipped -> Mark.SKIPPED
        id in rec.deferred -> Mark.DEFERRED
        closing && required -> Mark.MISSED
        else -> Mark.TODO
    }

    fun work(id: MissionId, title: String, done: StudyLog?, todo: String, slot: Slot?): Mission {
        val mark = if (sick && done == null) Mark.SKIPPED else mark(id, done != null)
        val detail = when {
            done != null -> done.resultText
            sick -> "nghỉ ốm"
            mark == Mark.SKIPPED -> PASSED
            mark == Mark.DEFERRED -> MOVED
            closing -> ""
            else -> todo
        }
        return Mission(id, mark, title, detail, required = mark != Mark.SKIPPED && mark != Mark.DEFERRED, slot = slot)
    }

    return buildList {
        if (date.dayOfWeek.value == 7) {
            add(
                Mission(
                    MissionId.CAN, if (rec.weight != null) Mark.DONE else Mark.TODO, "Cân",
                    rec.weight?.let { "${it.kgText()} kg" } ?: "sau khi đi vệ sinh, trước khi ăn", required = false,
                ),
            )
        }
        Meal.entries.forEach { meal ->
            val log = rec.meals[meal]
            val checked = log != null && !log.recalled
            val slot = plan.slot(meal)
            val mark = mark(meal.mission, checked, meal.main)
            val detail = when {
                log != null && hide -> log.verdict?.label?.lowercase() ?: "đã ăn"
                log != null -> "~${log.kcal.grouped()} calo" + if (log.recalled) " (quên ghi)" else ""
                mark == Mark.SKIPPED -> PASSED
                closing -> ""
                hide -> slot.text
                else -> "${slot.text} — ${rec.mealTarget(meal)} calo"
            }
            add(Mission(meal.mission, mark, meal.label, detail, required = meal.main && mark != Mark.SKIPPED, slot = slot))
        }
        if (rec.kcalTarget > 0) {
            val detail = when {
                hide -> if (rec.fed) "đã ăn đủ" else "ăn đủ các bữa"
                rec.eaten == 0 -> "≥${rec.kcalEnough.grouped()}/${rec.kcalTarget.grouped()} calo"
                else -> "${rec.eaten.grouped()}/${rec.kcalTarget.grouped()} calo"
            }
            add(Mission(MissionId.DU_CALO, mark(MissionId.DU_CALO, rec.fed), if (hide) "Ăn đủ bữa" else "Đủ calo", detail))
        }
        val subject = mainSubject(date)
        add(
            work(
                MissionId.HOC, if (day.light) "Học nhẹ" else "Học chính", rec.study,
                "${hourText(day.study.start)} — ${subject.label} ${day.studyMinutes}'" + if (rec.deadline != null) " (sắp đến hạn)" else "",
                day.study,
            ),
        )
        if (day.english) add(work(MissionId.TIENG_ANH, "Tiếng Anh", rec.english, "${day.englishMinutes}'", day.study))
        val moved = rec.moveXp > 0
        val train = trainOf(date)
        // Đau, chóng mặt thì buổi tập được dời. Ngày trống thì vẫn đi bộ nhẹ được nên giữ nguyên.
        val away = sick || rec.unwell && train != null
        val moveMark = if (away && !moved) Mark.SKIPPED else mark(MissionId.VAN_DONG, moved)
        add(
            Mission(
                MissionId.VAN_DONG, moveMark, "Vận động",
                when {
                    moved -> rec.moves.joinToString(", ") { it.text }
                    away && train != null -> "${if (sick) "nghỉ ốm" else "không khỏe"}, buổi ${train.routine.label} $NEXT_FREE"
                    away && rec.moves.isEmpty() -> "nghỉ ốm"
                    moveMark == Mark.SKIPPED && train != null -> PASSED
                    moveMark == Mark.DEFERRED && train != null -> MOVED
                    train != null -> {
                        val work = workouts(date).first()
                        when {
                            work.done.isNotEmpty() -> "${train.text}: xong ${work.done.size}/${work.drills.size} bài"
                            closing -> ""
                            else -> "${hourText(moveSlot(date).start)}, ${moveHint(date)}"
                        }
                    }
                    rec.moves.isNotEmpty() -> rec.moves.joinToString(", ") { it.text } + " (${rec.moveMinutes}/${Rules.MOVE_MINUTES} phút)"
                    moveMark == Mark.SKIPPED -> PASSED
                    moveMark == Mark.DEFERRED -> MOVED
                    closing -> ""
                    else -> "gợi ý: ${day.hint} (vận động bất kỳ 10–15' cũng đạt)"
                },
                required = moveMark != Mark.SKIPPED && moveMark != Mark.DEFERRED, slot = moveSlot(date),
            ),
        )
        if (hasSide(date)) {
            add(work(MissionId.MON_PHU, "Môn phụ", rec.side, "${hourText(day.side!!.start)} — Lập trình hoặc Đồ họa 30'", day.side))
        }
        if (hasMedia(date)) {
            add(Mission(MissionId.MEDIA, if (rec.media != null) Mark.DONE else Mark.TODO, "Media", rec.media?.resultText ?: "30' buổi sáng, không bắt buộc", required = false))
        }
        carriedTo(date).forEach { work ->
            val owed = trainIn(work)
            val rest = sick || rec.unwell && owed != null
            val carriedMark = when {
                work.done -> Mark.DONE
                rest -> Mark.SKIPPED
                closing -> Mark.MISSED
                else -> Mark.TODO
            }
            add(
                Mission(
                    work.mission, carriedMark, "${work.mission.label} (hoãn từ ${LocalDate.parse(work.from).dayMonth()})",
                    when {
                        work.done -> work.doneText.orEmpty()
                        rest -> if (sick) "nghỉ ốm" else "không khỏe"
                        closing -> ""
                        else -> (if (owed != null) "buổi ${owed.routine.label}, " else "") + "phải làm hôm nay, không hoãn tiếp"
                    },
                    required = carriedMark != Mark.SKIPPED, carried = work,
                ),
            )
        }
        add(
            Mission(
                MissionId.CUOI_NGAY, if (rec.report != null) (if (rec.report.late) Mark.MISSED else Mark.DONE) else Mark.TODO,
                "Tổng kết cuối ngày", if (closing) "" else hourText(nightAt(date)), slot = Slot(nightAt(date), nightAt(date)),
            ),
        )
    }
}

/** "Toán 5/5 đúng", "Vẽ 48'" */
val StudyLog.resultText: String
    get() = when {
        subject == Subject.TIENG_ANH -> topic
        right != null && total != null -> "${subject.label} $right/$total đúng"
        else -> "${subject.label} $minutes'"
    } + if (deadline) " (bài sắp đến hạn)" else ""

/** Nợ phạt sắp chạm trần, chạm trần là mở Vùng trừng phạt. Rỗng nếu an toàn. */
fun GameState.debtWarnings(): List<String> = buildList {
    val debt = debtLoad
    if (debt.sets >= 2) add("nợ thể lực ${debt.sets}/${PenaltyLoad.CAP_SETS} hiệp")
    if (debt.screenHours >= 2) add("nợ màn hình ${debt.screenHours}/${PenaltyLoad.CAP_SCREEN_HOURS} giờ")
    if (debt.studyMinutes >= 30) add("nợ học thêm ${debt.studyMinutes}/${PenaltyLoad.CAP_STUDY_MINUTES} phút")
    if (debt.studyProblems >= 5) add("nợ học thêm ${debt.studyProblems}/${PenaltyLoad.CAP_STUDY_PROBLEMS} bài")
}

/** Nợ một loại đã chạm trần: tổng kết mà chưa trả bớt thì mở Vùng trừng phạt. */
val GameState.debtFull: Boolean get() = debtLoad.capReached() != null

/** Nợ một loại đã chạm trần: lỗi nặng. */
internal fun PenaltyLoad.capReached(): String? = when {
    sets >= PenaltyLoad.CAP_SETS -> "nợ thể lực $sets hiệp, chạm trần ${PenaltyLoad.CAP_SETS} hiệp"
    screenHours >= PenaltyLoad.CAP_SCREEN_HOURS -> "nợ màn hình $screenHours giờ, chạm trần ${PenaltyLoad.CAP_SCREEN_HOURS} giờ"
    studyMinutes >= PenaltyLoad.CAP_STUDY_MINUTES -> "nợ học thêm $studyMinutes phút, chạm trần ${PenaltyLoad.CAP_STUDY_MINUTES} phút"
    studyProblems >= PenaltyLoad.CAP_STUDY_PROBLEMS -> "nợ học thêm $studyProblems bài, chạm trần ${PenaltyLoad.CAP_STUDY_PROBLEMS} bài"
    else -> null
}
