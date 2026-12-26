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
fun cycleTwo(): GameState = GameState.fresh(LocalDate.parse("2026-11-28"))

var photoCount = 0

/** Dấu vân của một ảnh mới, không trùng ảnh nào trước đó. */
fun newPhoto(): List<String> = listOf("anh${photoCount++}")

fun StudyRequest(kind: SessionKind, subject: Subject): StudyRequest = StudyRequest(kind = kind, subject = subject, topic = "")

/** Camera đếm được [times] cái, mỗi cái cách nhau 3 giây kể từ [time]. Bài đếm từng chân thì hai chân thay nhau. */
fun Play.count(job: CamJob, date: String, time: String, times: Int): CamStep {
    val start = Moment.at(date, time).epochMs
    return (0 until times).map { i ->
        val game = Game(state, Moment(start + i * 3000L))
        game.countRep(job, if (job.drill == CamDrill.LUNGE) Leg.entries[i % 2] else null).also { state = game.s; notices += game.notices }
    }.last()
}

/** Camera đếm đủ mọi bài còn thiếu của các buổi phải tập hôm đó. */
fun Play.train(date: String, time: String): CamStep.DrillDone {
    val day = LocalDate.parse(date)
    val left = state.workouts(day).flatMap { it.drills - it.done }.distinct().map { CamJob.Train(it) }
    return left.map { count(it, date, time, state.camGoal(it)!!.total - state.camTally(it, day).reps.sum()) }.last() as CamStep.DrillDone
}

/** Làm trọn một ngày không lỗi. [train] = false thì bỏ buổi tập của ngày đó. */
fun Play.perfectDay(date: String, closeAt: String = "22:06", train: Boolean = true) {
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
    val moveAt = clockText(state.moveSlot(day).start + 5)
    if (state.trainOf(day) == null) at(date, moveAt) { checkMove(MoveKind.NHE, "đi bộ", 15) } else if (train) train(date, moveAt)
    at(date, closeAt) { closeDay(today) }
}
