package vn.hethong.core

import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Việc đang đếm bằng camera. */
sealed interface CamJob {
    val drill: CamDrill

    /** Bài của nhiệm vụ Vận động. */
    data class Train(override val drill: CamDrill) : CamJob

    /** Hình phạt thể lực số [id]. */
    data class Fine(val id: Int, override val drill: CamDrill) : CamJob

    /** Đếm thử: không lưu, không tính vào việc nào. */
    data class Trial(override val drill: CamDrill) : CamJob
}

/** Giữa hai hiệp đang ở đoạn nào. */
enum class CamPause {
    NONE,
    /** Còn phải nghỉ, chưa đếm. */
    REST,
    /** Nghỉ đủ, vào hiệp được rồi. */
    GO,
    /** Nghỉ quá mức mà chưa vào hiệp. */
    LATE,
}

/** Kết quả đếm của một việc trong ngày. */
@Serializable
data class CamTally(
    /** Số cái của từng hiệp, hiệp cuối có thể còn dở. */
    val reps: List<Int> = emptyList(),
    /** Lúc xong hiệp gần nhất, để tính giờ nghỉ. */
    val restFrom: Long = 0,
) {
    fun full(goal: SetGoal): Boolean = reps.size >= goal.sets && reps.all { it >= goal.reps }

    /** Đang ở hiệp thứ mấy, tính từ 1. */
    fun setNumber(goal: SetGoal): Int = if (reps.isEmpty()) 1 else if (reps.last() >= goal.reps) (reps.size + 1).coerceAtMost(goal.sets) else reps.size

    /** Số cái đã làm trong hiệp đang tập. */
    fun inSet(goal: SetGoal): Int = when {
        reps.isEmpty() -> 0
        reps.last() < goal.reps || full(goal) -> reps.last()
        else -> 0
    }

    /** Đã nghỉ được bao nhiêu mili giây kể từ hiệp vừa xong. null là không phải lúc nghỉ. */
    fun rested(goal: SetGoal, now: Moment): Long? =
        if (reps.isEmpty() || reps.last() < goal.reps || full(goal)) null else (now.epochMs - restFrom).takeIf { it in 0..CamPlan.REST.last * 1000L }

    /** Số mili giây còn phải nghỉ trước khi đếm hiệp mới. */
    fun restLeft(goal: SetGoal, now: Moment): Long = rested(goal, now)?.let { (CamPlan.REST.first * 1000L - it).coerceAtLeast(0) } ?: 0

    fun pause(goal: SetGoal, now: Moment): CamPause = when {
        reps.isEmpty() || reps.last() < goal.reps || full(goal) -> CamPause.NONE
        restLeft(goal, now) > 0 -> CamPause.REST
        rested(goal, now) != null -> CamPause.GO
        else -> CamPause.LATE
    }

    internal fun plusOne(goal: SetGoal, now: Moment): CamTally {
        val next = if (reps.isEmpty() || reps.last() >= goal.reps) reps + 1 else reps.dropLast(1) + (reps.last() + 1)
        return CamTally(next, if (next.last() >= goal.reps) now.epochMs else restFrom)
    }
}

/** Kết quả sau khi camera đếm được 1 cái. */
sealed interface CamStep {
    data object Rep : CamStep
    /** Xong một hiệp, còn hiệp nữa. */
    data object SetDone : CamStep
    /** Đủ hiệp và số cái, việc đã được xác nhận. */
    data class AllDone(val reply: Reply) : CamStep
    /** Không đếm được nữa: báo ốm, quá giờ… */
    data class Stopped(val why: String) : CamStep
}

private val CamJob.key: String?
    get() = when (this) {
        is CamJob.Train -> "tap ${drill.name}"
        is CamJob.Fine -> "phat $id"
        is CamJob.Trial -> null
    }

/** Bài camera đếm được cho hình phạt này, null là hình phạt loại khác. */
val Penalty.camDrill: CamDrill?
    get() = when (kind) {
        PenaltyCard.HIT_DAT -> CamDrill.HIT_DAT
        PenaltyCard.SQUAT -> CamDrill.SQUAT
        else -> null
    }

/** Phải làm mấy hiệp, mỗi hiệp mấy cái. null là đếm thử, không có mức. */
fun GameState.camGoal(job: CamJob): SetGoal? = when (job) {
    is CamJob.Train -> job.drill.goals[stage.ordinal]
    is CamJob.Fine -> SetGoal(penalty(job.id)?.times ?: 1, job.drill.fine)
    is CamJob.Trial -> null
}

fun GameState.camTally(job: CamJob, date: LocalDate): CamTally = job.key?.let { record(date)?.cam?.get(it) } ?: CamTally()

/** Đã làm đủ trong ngày chưa. */
fun GameState.camDone(job: CamJob, date: LocalDate): Boolean = camGoal(job)?.let { camTally(job, date).full(it) } == true

/** Vì sao lúc này không tập được (luật an toàn, mục 12.5). null là tập được. */
fun GameState.camBlock(job: CamJob, now: Moment): String? {
    if (job is CamJob.Fine) penalty(job.id)?.let { return penaltyBlock(it, now) }
    val rec = record(now.date)
    return when {
        rec?.sick != null -> "Đang ốm. Hôm nay nghỉ tập."
        rec?.unwell == true -> "Đang chóng mặt hoặc đau khớp. Hôm nay nghỉ tập."
        now.minute > Rules.PHYSICAL_LATEST -> "Sau ${clockText(Rules.PHYSICAL_LATEST)} không tập thể lực nữa."
        else -> null
    }
}

/** Xin mở camera để đếm [job]. Chỉ khi câu trả lời là nhận thì mới mở. */
fun Game.startCamera(job: CamJob): Reply {
    when (job) {
        is CamJob.Train -> refuse()?.let { return it }
        is CamJob.Fine -> if (s.penalty(job.id)?.waiting != true) return Reply(Tone.INFO, "Hình phạt này đã xong")
        is CamJob.Trial -> Unit
    }
    s.camBlock(job, now)?.let { return Reply(Tone.WARN, "Chưa tập được lúc này", it) }
    if (s.camDone(job, today)) return Reply(Tone.INFO, "Hôm nay đã đủ bài ${job.drill.label}", "Muốn tập thêm thì mở Đếm thử.")
    return Reply(Tone.OK, "Bắt đầu ${job.drill.label}")
}

/** Camera vừa đếm được 1 cái: lưu ngay để thoát ra vẫn còn, đủ hiệp và số cái thì tự xác nhận. */
fun Game.countRep(job: CamJob): CamStep {
    s.camBlock(job, now)?.let { return CamStep.Stopped(it) }
    val key = job.key ?: return CamStep.Rep
    val goal = s.camGoal(job) ?: return CamStep.Rep
    val before = s.camTally(job, today)
    if (before.full(goal)) return CamStep.Rep
    val after = before.plusOne(goal, now)
    edit(today) { it.copy(cam = it.cam + (key to after)) }
    return when {
        after.full(goal) -> CamStep.AllDone(confirm(job, goal))
        after.reps.last() >= goal.reps -> CamStep.SetDone
        else -> CamStep.Rep
    }
}

private fun Game.confirm(job: CamJob, goal: SetGoal): Reply = when (job) {
    is CamJob.Fine -> finishPenalty(job.id)
    else -> checkMove(
        MoveKind.BUOI_TAP, "${job.drill.label.lowercase()} ${goal.sets}×${goal.reps}, camera đếm", Rules.MOVE_MINUTES,
        exercises = CamDrill.entries.count { s.camDone(CamJob.Train(it), today) }, counted = true,
    )
}
