package vn.hethong.core

import java.time.LocalDate

/** Chơi thử theo giờ giả: mỗi lần gọi [at] là một lần mở app. */
class Play(var state: GameState) {
    val replies = mutableListOf<Reply>()
    val notices = mutableListOf<Reply>()

    fun <T> at(date: String, time: String, block: Game.() -> T): T {
        val game = Game(state, Moment.at(date, time))
        val result = game.block()
        state = game.s
        notices += game.notices
        if (result is Reply) replies += result
        return result
    }

    fun record(date: String): DayRecord = state.record(LocalDate.parse(date))!!
}

/** Lượt 2 của tài liệu gốc: Thứ 7, 28/11/2026 → Thứ 6, 18/12/2026. */
fun cycleTwo(): GameState = GameState.fresh(LocalDate.parse("2026-11-28")).let { it.copy(cycle = it.cycle.copy(number = 2)) }

var photoCount = 0

/** Dấu vân của một ảnh mới, không trùng ảnh nào trước đó. */
fun newPhoto(): List<String> = listOf("anh${photoCount++}")

fun StudyRequest(kind: SessionKind, subject: Subject): StudyRequest = StudyRequest(kind = kind, subject = subject, topic = "")

/** Làm trọn một ngày không lỗi. */
fun Play.perfectDay(date: String, closeAt: String = "22:06") {
    val day = LocalDate.parse(date)
    val plan = state.plan.day(day)
    at(date, "05:20") { openDay() }
    Meal.entries.forEach { meal ->
        at(date, clockText(state.plan.slot(meal).start + 5)) { checkMeal(meal, rec.mealTarget(meal), "đủ bữa", true) }
    }
    fun study(kind: SessionKind, subject: Subject, start: Int) {
        at(date, clockText(start)) { startStudy(StudyRequest(kind, subject)) }
        at(date, clockText(start + 45)) {
            s.studySession()!!.exercises.forEachIndexed { i, e -> answer(kind, i, e.answers.first()) }
            finishStudy(newPhoto())
        }
    }
    study(SessionKind.HOC, plan.subject, plan.study.start)
    if (plan.english) at(date, clockText(plan.study.end)) { checkEnglish(newPhoto()) }
    if (state.hasSide(day)) study(SessionKind.MON_PHU, Subject.DO_HOA, plan.side!!.start)
    at(date, clockText(plan.move.start + 5)) { checkMove(MoveKind.NHE, "đi bộ", 15) }
    at(date, closeAt) { closeDay(today) }
}
