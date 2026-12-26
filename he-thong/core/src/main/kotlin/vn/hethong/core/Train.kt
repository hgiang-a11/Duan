package vn.hethong.core

import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Buổi tập của từng ngày. Các con số nằm ở CamPlan.
// ---------------------------------------------------------------------------

/** Buổi tập của một ngày, chốt lúc mở ngày. */
@Serializable
data class TrainDay(
    val routine: Routine,
    val stage: Stage,
    /** Buổi này dời từ ngày nào sang, vì hôm đó ốm, đau hoặc chóng mặt. null là buổi đúng lịch. */
    val from: String? = null,
    /** Camera đã đếm đủ mọi bài. */
    val done: Boolean = false,
)

/** Đang ở giai đoạn nào của lịch tập. */
@Serializable
data class StageMark(
    val stage: Stage = Stage.DAU,
    /** Vào tuần này thì xét xem đã được lên giai đoạn sau chưa. */
    val checkWeek: Int = CamPlan.STAGE_WEEKS + 1,
)

/** Các bài của buổi này ở một giai đoạn, từ dễ đến khó. */
fun Routine.drills(stage: Stage): List<CamDrill> = CamDrill.entries.filter { it.routine == this && it.goals[stage.ordinal] != null }

private val GameState.table: Map<DayOfWeek, Routine> get() = CamPlan.WEEK.getValue(stage)

/** Ngày này đã chốt có buổi hay không: đã mở, hoặc đã tổng kết. */
private val DayRecord.settled: Boolean get() = openedAt != null || closed

/** Buổi tập của ngày [date]. Ngày chưa mở thì tính trước theo lịch. null là ngày trống: vận động nhẹ gì cũng được. */
fun GameState.trainOf(date: LocalDate): TrainDay? =
    if (options.handTrain) null else record(date)?.takeIf { it.settled }.let { if (it != null) it.train else trainDue(date) }

/** Buổi đến lượt ngày [date]: theo bảng, còn ngày trống thì nhận buổi đang chờ dời. */
internal fun GameState.trainDue(date: LocalDate): TrainDay? =
    if (options.handTrain) null else table[date.dayOfWeek]?.let { TrainDay(it, stage) } ?: trainWaiting(date)

/** Buổi lỡ vì ốm, đau đang chờ tới ngày trống [date]. Mỗi ngày trống nhận một buổi, buổi lỡ trước làm trước. */
private fun GameState.trainWaiting(date: LocalDate): TrainDay? {
    val queue = mutableListOf<TrainDay>()
    for (back in CamPlan.WAIT_DAYS downTo 1) {
        val day = date.minusDays(back.toLong())
        val rec = record(day)
        if (rec?.paused == true) continue
        if (rec?.settled != true) {
            // Ngày chưa mở: tới lúc đó, nếu là ngày trống thì nó nhận buổi đứng đầu hàng.
            if (day.dayOfWeek !in table) queue.removeFirstOrNull()
            continue
        }
        val train = rec.train ?: continue
        if (train.from != null) queue.removeAll { it.from == train.from }
        val missed = !train.done && (rec.sick != null || rec.unwell) && MissionId.VAN_DONG !in rec.deferred
        if (missed) queue += TrainDay(train.routine, stage, from = train.from ?: rec.date)
    }
    return queue.firstOrNull()
}

// --- giờ giấc ----------------------------------------------------------------

/** Giờ tập của một thứ: giờ người chơi tự đặt, không thì giờ trong bảng. Không bao giờ quá giờ muộn nhất được tập. */
fun PlanConfig.trainSlot(dow: DayOfWeek): Slot {
    val slot = day(dow).train ?: CamPlan.HOURS.getValue(dow)
    return Slot(minOf(slot.start, Rules.PHYSICAL_LATEST - Rules.MOVE_MINUTES), minOf(slot.end, Rules.PHYSICAL_LATEST))
}

/** Khung giờ vận động của ngày: giờ tập nếu có buổi, không thì giờ vận động nhẹ. */
fun GameState.moveSlot(date: LocalDate): Slot = if (trainOf(date) != null) plan.trainSlot(date.dayOfWeek) else plan.day(date).move

/** Khung tính đúng giờ của vận động, chưa kể Thẻ chờ đợi. */
internal fun GameState.moveFrame(date: LocalDate): IntRange {
    val slot = moveSlot(date)
    val end = slot.end + Rules.ON_TIME_MINUTES
    return slot.start - Rules.ON_TIME_MINUTES..if (trainOf(date) != null) minOf(end, Rules.PHYSICAL_LATEST) else end
}

/** Hôm đó vận động gì: "buổi Đẩy, 3 bài", ngày trống thì là gợi ý trong lịch. */
fun GameState.moveHint(date: LocalDate): String = trainOf(date)?.let { "${it.text}, ${it.routine.drills(stage).size} bài" } ?: plan.day(date).hint

/** "buổi Đẩy", "buổi Đẩy dời từ 28/12" */
val TrainDay.text: String get() = "buổi ${routine.label}" + if (from == null) "" else " dời từ ${LocalDate.parse(from).dayMonth()}"

/** Giờ tổng kết dự kiến. Hôm nào tập muộn thì chờ hết giờ tập. */
fun GameState.nightAt(date: LocalDate): Int {
    val planned = plan.day(date).nightCheck
    val rec = record(date)
    val moved = rec != null && rec.train?.done != true && (rec.sick != null || rec.unwell || MissionId.VAN_DONG in rec.deferred)
    return if (moved || trainOf(date) == null) planned else maxOf(planned, plan.trainSlot(date.dayOfWeek).end + 5)
}

// --- việc phải tập trong ngày --------------------------------------------------

/** Một buổi phải tập trong ngày. */
data class Workout(
    val routine: Routine,
    val drills: List<CamDrill>,
    /** Các bài camera đã đếm đủ. */
    val done: Set<CamDrill>,
    /** Việc dùng Thẻ hoãn từ hôm trước, null là buổi của chính hôm đó. */
    val owed: Carried? = null,
) {
    /** Bài kế tiếp, null là đã đủ buổi. */
    val next: CamDrill? get() = drills.firstOrNull { it !in done }
}

/** Buổi tập nằm trong việc hoãn này. null là việc hoãn của một ngày trống: vận động gì cũng được. */
fun GameState.trainIn(work: Carried): TrainDay? =
    if (work.mission != MissionId.VAN_DONG || options.handTrain) null else record(LocalDate.parse(work.from))?.train

/** Các buổi phải tập trong ngày: buổi của hôm đó trước, rồi tới buổi hoãn từ hôm trước. */
fun GameState.workouts(date: LocalDate): List<Workout> {
    fun of(routine: Routine, owed: Carried? = null): Workout {
        val drills = routine.drills(stage)
        return Workout(routine, drills, drills.filterTo(mutableSetOf()) { camDone(CamJob.Train(it), date) }, owed)
    }
    return listOfNotNull(trainOf(date)?.let { of(it.routine) }) +
        carriedTo(date).filter { !it.done }.mapNotNull { work -> trainIn(work)?.let { of(it.routine, work) } }
}

// --- lên giai đoạn -------------------------------------------------------------

/** Kết quả các buổi trong 4 tuần gần nhất của giai đoạn đang tập. */
data class StageScore(
    val done: Int,
    /** Số buổi phải làm, không kể ngày ốm, đau, chóng mặt. */
    val planned: Int,
    /** Số buổi của trọn 4 tuần theo bảng. */
    val whole: Int,
) {
    /** Lấy số này làm gốc tính phần trăm. Phải có ít nhất 3/4 số buổi để xét, không lên mức khó hơn ngay sau khi ốm dài. */
    val base: Int get() = maxOf(planned, whole * 3 / 4)
    val passed: Boolean get() = done * 100 >= CamPlan.PASS_PERCENT * base

    /** Làm trọn 4 tuần thì cần đủ từng này buổi. */
    val need: Int get() = (whole * CamPlan.PASS_PERCENT + 99) / 100
}

/**
 * Chấm 4 tuần tính tới hết ngày trước [date]. Ngày tạm dừng không tính là ngày chơi. Ngày không được giao buổi nào, kể cả
 * những ngày chơi từ trước khi có lịch tập này, thì không tính là bỏ tập.
 */
fun GameState.stageScore(date: LocalDate): StageScore {
    var done = 0
    var planned = 0
    var days = 0
    var day = date.minusDays(1)
    while (days < CamPlan.STAGE_WEEKS * 7 && day >= cycle.startDate) {
        val rec = record(day)
        if (rec?.paused != true) {
            days++
            val train = rec?.train
            val away = rec != null && (rec.sick != null || rec.unwell)
            if (train != null && train.stage == stage && (train.done || !away)) {
                planned++
                if (train.done) done++
            }
        }
        day = day.minusDays(1)
    }
    return StageScore(done, planned, table.size * CamPlan.STAGE_WEEKS)
}

/** Đầu tuần xét giai đoạn: đủ 80% số buổi thì lên, chưa đủ thì tập thêm 1 tuần rồi xét lại. */
internal fun Game.syncStage(date: LocalDate) {
    val week = s.cycle.weekOf(date)
    val mark = s.stageMark
    val higher = Stage.entries.getOrNull(mark.stage.ordinal + 1)
    if (s.options.handTrain || higher == null || week < mark.checkWeek) return
    val score = s.stageScore(date)
    val result = "${CamPlan.STAGE_WEEKS} tuần qua đủ ${score.done}/${score.base} buổi"
    if (score.passed) {
        s = s.copy(stageMark = StageMark(higher, week + CamPlan.STAGE_WEEKS))
        log("lịch tập | lên giai đoạn ${higher.label} | $result", date)
        notices += Reply(Tone.REWARD, "Lên giai đoạn tập ${higher.label}", "$result.", "Từ nay mỗi tuần ${s.table.size} buổi, số hiệp và số cái tăng thêm.")
    } else {
        s = s.copy(stageMark = mark.copy(checkWeek = week + 1))
        log("lịch tập | tập thêm 1 tuần ở giai đoạn ${mark.stage.label} | $result", date)
        notices += Reply(Tone.INFO, "Tập thêm 1 tuần ở mức ${mark.stage.label}", "$result, cần từ ${CamPlan.PASS_PERCENT}%. Tuần sau xét lại.")
    }
}

/**
 * Dữ liệu từ bản chưa có lịch này: hôm nay đang mở dở mà chưa vận động thì giao luôn buổi của hôm nay. Các tuần đã chơi không có
 * buổi nào để chấm, nên đợi có đủ 3 tuần theo lịch mới rồi mới xét lên giai đoạn.
 */
internal fun Game.adoptTraining() {
    if (s.version >= GameState.VERSION) return
    val mark = s.stageMark
    s = s.copy(version = GameState.VERSION, stageMark = mark.copy(checkWeek = maxOf(mark.checkWeek, s.cycle.weekOf(today) + CamPlan.STAGE_WEEKS - 1)))
    val open = s.record(today)?.takeIf { it.openedAt != null && !it.closed && it.moveXp == 0 && MissionId.VAN_DONG !in it.deferred } ?: return
    s.trainDue(today)?.let { train -> edit(today) { open.copy(train = train) } }
}
