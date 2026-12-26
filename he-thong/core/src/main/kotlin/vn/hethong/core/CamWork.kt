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

/** Kết quả đếm của một bài trong ngày. */
@Serializable
data class CamTally(
    /** Số cái (hoặc số giây) của từng hiệp, hiệp cuối có thể còn dở. Bài đếm từng chân thì cộng cả hai chân. */
    val reps: List<Int> = emptyList(),
    /** Lúc xong hiệp gần nhất, để tính giờ nghỉ. */
    val restFrom: Long = 0,
    /** Trong hiệp đang tập, chân trái đã làm mấy cái. Chỉ dùng cho bài đếm từng chân. */
    val left: Int = 0,
) {
    private fun open(goal: SetGoal) = reps.isNotEmpty() && reps.last() < goal.perSet

    fun full(goal: SetGoal): Boolean = reps.size >= goal.sets && reps.all { it >= goal.perSet }

    /** Đang ở hiệp thứ mấy, tính từ 1. */
    fun setNumber(goal: SetGoal): Int = if (open(goal)) reps.size else (reps.size + 1).coerceAtMost(goal.sets)

    /** Số cái đã làm trong hiệp đang tập. */
    fun inSet(goal: SetGoal): Int = if (open(goal) || full(goal)) reps.last() else 0

    /** Trong hiệp đang tập: số cái của chân trái và của chân phải. */
    fun legs(goal: SetGoal): Pair<Int, Int> = inSet(goal).let { if (it == 0) 0 to 0 else left to it - left }

    /** Đã nghỉ được bao nhiêu mili giây kể từ hiệp vừa xong. null là không phải lúc nghỉ. */
    fun rested(goal: SetGoal, now: Moment): Long? =
        if (reps.isEmpty() || open(goal) || full(goal)) null else (now.epochMs - restFrom).takeIf { it in 0..CamPlan.REST.last * 1000L }

    /** Số mili giây còn phải nghỉ trước khi đếm hiệp mới. */
    fun restLeft(goal: SetGoal, now: Moment): Long = rested(goal, now)?.let { (CamPlan.REST.first * 1000L - it).coerceAtLeast(0) } ?: 0

    fun pause(goal: SetGoal, now: Moment): CamPause = when {
        reps.isEmpty() || open(goal) || full(goal) -> CamPause.NONE
        restLeft(goal, now) > 0 -> CamPause.REST
        rested(goal, now) != null -> CamPause.GO
        else -> CamPause.LATE
    }

    /** Thêm 1 cái. null là chân này đã đủ số cái của hiệp, phải đổi chân. */
    internal fun plusOne(goal: SetGoal, now: Moment, leg: Leg?): CamTally? {
        val before = if (open(goal)) reps.last() else 0
        val onLeft = if (open(goal)) left else 0
        val lefty = when {
            goal.count != Count.MOI_CHAN -> false
            leg != null -> leg == Leg.TRAI
            else -> onLeft * 2 <= before
        }
        if (goal.count == Count.MOI_CHAN && (if (lefty) onLeft else before - onLeft) >= goal.reps) return null
        val next = (if (open(goal)) reps.dropLast(1) else reps) + (before + 1)
        return CamTally(next, if (next.last() >= goal.perSet) now.epochMs else restFrom, if (lefty) onLeft + 1 else onLeft)
    }
}

/** Kết quả sau khi camera đếm được 1 cái. */
sealed interface CamStep {
    data object Rep : CamStep
    /** Chân này đã đủ số cái của hiệp, cái vừa rồi không tính. */
    data object Swap : CamStep
    /** Xong một hiệp, còn hiệp nữa. */
    data object SetDone : CamStep
    /**
     * Đủ hiệp và số cái của bài. [reply] là việc vừa được tự xác nhận, null là chưa đủ buổi. [next] là bài kế tiếp của buổi,
     * null là hết bài.
     */
    data class DrillDone(val reply: Reply?, val next: CamDrill? = null) : CamStep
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
val Penalty.camDrill: CamDrill? get() = CamPlan.FINES[kind]?.first

/** Phải làm mấy hiệp, mỗi hiệp mấy cái. null là đếm thử, hoặc bài chưa tới giai đoạn. */
fun GameState.camGoal(job: CamJob): SetGoal? = when (job) {
    is CamJob.Train -> job.drill.goals[stage.ordinal]
    is CamJob.Fine -> penalty(job.id)?.let { p -> CamPlan.FINES[p.kind]?.second?.let { it.copy(sets = it.sets * p.times) } }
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
        is CamJob.Train -> {
            refuse()?.let { return it }
            if (s.camGoal(job) == null) return Reply(Tone.INFO, "${job.drill.label} chưa tới giai đoạn", "Bài này có ở giai đoạn sau. Muốn làm quen thì mở Đếm thử.")
        }
        is CamJob.Fine -> if (s.penalty(job.id)?.waiting != true) return Reply(Tone.INFO, "Hình phạt này đã xong")
        is CamJob.Trial -> Unit
    }
    s.camBlock(job, now)?.let { return Reply(Tone.WARN, "Chưa tập được lúc này", it) }
    if (s.camDone(job, today)) return Reply(Tone.INFO, "Hôm nay đã đủ bài ${job.drill.label}", "Muốn tập thêm thì mở Đếm thử.")
    return Reply(Tone.OK, "Bắt đầu ${job.drill.label}")
}

/** Camera vừa đếm được 1 cái: lưu ngay để thoát ra vẫn còn, đủ hiệp và số cái thì tự xác nhận. */
fun Game.countRep(job: CamJob, leg: Leg? = null): CamStep {
    s.camBlock(job, now)?.let { return CamStep.Stopped(it) }
    if (job is CamJob.Train) refuse()?.let { return CamStep.Stopped(it.title) }
    val key = job.key ?: return CamStep.Rep
    val goal = s.camGoal(job) ?: return CamStep.Rep
    val before = s.camTally(job, today)
    if (before.full(goal)) return CamStep.Rep
    val after = before.plusOne(goal, now, leg) ?: return CamStep.Swap
    edit(today) { it.copy(cam = it.cam + (key to after)) }
    return when {
        after.full(goal) -> if (job is CamJob.Fine) CamStep.DrillDone(finishPenalty(job.id, counted = true)) else drillDone(job.drill, goal)
        after.reps.last() >= goal.perSet -> CamStep.SetDone
        else -> CamStep.Rep
    }
}

/** Vừa đủ một bài của nhiệm vụ Vận động: buổi nào đủ mọi bài thì xác nhận buổi đó. */
private fun Game.drillDone(drill: CamDrill, goal: SetGoal): CamStep {
    val replies = mutableListOf<Reply>()
    val mine = s.workouts(today).filter { drill in it.drills }
    // Ngày trống: xong một bài là đã vận động đủ. Bài của buổi hoãn từ hôm trước thì tính cho buổi đó.
    val owed = s.carriedTo(today).mapNotNull { s.trainIn(it)?.routine }
    if (s.trainOf(today) == null && drill.routine !in owed) {
        val drills = CamDrill.entries.count { it.routine !in owed && s.camDone(CamJob.Train(it), today) }
        replies += checkMove(MoveKind.BUOI_TAP, "${drill.label.lowercase()} ${goal.short}, camera đếm", Rules.MOVE_MINUTES, drills, counted = true)
    }
    mine.filter { it.next == null }.forEach { work ->
        val text = "buổi ${work.routine.label} ${work.drills.size} bài, camera đếm"
        if (work.owed == null) {
            edit(today) { it.copy(train = it.train?.copy(done = true)) }
            replies += checkMove(MoveKind.BUOI_TAP, text, Rules.MOVE_MINUTES, work.drills.size, counted = true)
        } else {
            edit(LocalDate.parse(work.owed.from)) { it.copy(train = it.train?.copy(done = true)) }
            replies += finishOwedMove(work.owed, MoveKind.BUOI_TAP, text, work.drills.size)
        }
    }
    return CamStep.DrillDone(replies.reduceOrNull { a, b -> Reply(a.tone, a.title, a.lines + b.title + b.lines) }, mine.firstNotNullOfOrNull { it.next })
}
