package vn.hethong.core

import java.time.DayOfWeek
import kotlinx.serialization.Serializable

// ---------------------------------------------------------------------------
// Bảng số của phần tập đếm bằng camera. Muốn chỉnh số nào thì chỉ cần sửa trong file này.
// ---------------------------------------------------------------------------

/** Ba giai đoạn của lịch tập. Tuần 1 bắt đầu từ Ngày 1 của hệ thống. */
@Serializable
enum class Stage(val label: String) { DAU("tuần 1–4"), GIUA("tuần 5–8"), SAU("từ tuần 9") }

/** Ba buổi tập trong tuần. */
@Serializable
enum class Routine(val label: String) { DAY("Đẩy"), CHAN("Chân"), BUNG("Bụng") }

/** Một hiệp đếm theo gì. */
enum class Count(val label: String) { CAI("cái"), MOI_CHAN("cái mỗi chân"), GIAY("giây") }

/** Số hiệp × số cái (hoặc số giây) mỗi hiệp. */
data class SetGoal(val sets: Int, val reps: Int, val count: Count = Count.CAI) {
    val text: String get() = "$sets hiệp × $reps ${count.label}"

    /** "2×10", "2×6 mỗi chân", "2×20 giây" */
    val short: String get() = "$sets×$reps" + when (count) { Count.CAI -> ""; Count.MOI_CHAN -> " mỗi chân"; Count.GIAY -> " giây" }

    /** Đếm tới số này thì xong một hiệp. Bài đếm theo từng chân thì cộng cả hai chân. */
    val perSet: Int get() = if (count == Count.MOI_CHAN) reps * 2 else reps
    val total: Int get() = sets * perSet
}

/** Cách đặt máy. [front] là máy ở trước mặt, còn lại là bên hông. [lying] là máy nằm ngang, còn lại là dựng đứng. */
enum class Aim(val front: Boolean, val lying: Boolean, val far: String) {
    /** Trước mặt, cao ngang ngực. */
    NGUC(front = true, lying = false, far = "2–2,5 m"),
    /** Trước mặt, sát sàn. */
    SAN_TRUOC(front = true, lying = false, far = "1–1,5 m"),
    /** Bên hông, cao ngang hông. */
    HONG(front = false, lying = false, far = "2,5 m"),
    /** Bên hông, sát sàn. */
    SAN_BEN(front = false, lying = true, far = "2 m"),
}

/**
 * Bài tập camera đếm được, xếp từ dễ đến khó trong mỗi buổi.
 *
 * [goals] là số hiệp × số cái của tuần 1–4, tuần 5–8 và từ tuần 9, null là chưa tập. Góc tính bằng độ: một cái là [joint]
 * đi từ [open] tới [deep] rồi về lại [open]. [keep] là khoảng góc phải giữ suốt lúc làm. [grip] là khoảng cách hai cổ tay
 * so với bề rộng vai.
 */
enum class CamDrill(
    val label: String,
    val routine: Routine,
    val goals: List<SetGoal?>,
    val aim: Aim,
    /** Tên góc chính. */
    val joint: String,
    val open: Int,
    val deep: Int,
    val keep: IntRange? = null,
    val grip: ClosedFloatingPointRange<Float>? = null,
) {
    /** [open]: tay sát người. [deep]: tay ngang vai. [keep]: tay không cao quá mức này. */
    BAY_VAI("Bay vai ngang", Routine.DAY, listOf(SetGoal(2, 10), SetGoal(3, 12), SetGoal(3, 15)), Aim.NGUC, "Tay và thân", open = 30, deep = 80, keep = 0..100),
    HIT_DAT("Hít đất thường", Routine.DAY, listOf(SetGoal(2, 5), SetGoal(3, 8), SetGoal(3, 12)), Aim.SAN_TRUOC, "Khuỷu tay", open = 160, deep = 90),
    HIT_RONG("Hít đất rộng tay", Routine.DAY, listOf(SetGoal(2, 5), SetGoal(3, 8), SetGoal(3, 10)), Aim.SAN_TRUOC, "Khuỷu tay", open = 160, deep = 90, grip = 1.6f..9f),
    HIT_HEP("Hít đất hẹp tay", Routine.DAY, listOf(null, SetGoal(2, 5), SetGoal(3, 8)), Aim.SAN_TRUOC, "Khuỷu tay", open = 160, deep = 90, grip = 0f..1f),
    /** [keep]: góc ở hông. */
    HIT_MONG("Hít đất chổng mông", Routine.DAY, listOf(null, null, SetGoal(3, 6)), Aim.SAN_BEN, "Khuỷu tay", open = 160, deep = 100, keep = 60..110),
    SQUAT("Squat", Routine.CHAN, listOf(SetGoal(2, 10), SetGoal(3, 12), SetGoal(4, 15)), Aim.HONG, "Gối", open = 160, deep = 100),
    /** [deep]: cả hai gối cùng gập tới khoảng 80–100. */
    LUNGE("Lunge", Routine.CHAN, listOf(SetGoal(2, 6, Count.MOI_CHAN), SetGoal(3, 8, Count.MOI_CHAN), SetGoal(3, 12, Count.MOI_CHAN)), Aim.HONG, "Gối", open = 160, deep = 100),
    GAP_BUNG("Gập bụng", Routine.BUNG, listOf(SetGoal(2, 8), SetGoal(3, 12), SetGoal(3, 15)), Aim.SAN_BEN, "Hông", open = 120, deep = 80),
    NANG_CHAN("Nằm nâng chân", Routine.BUNG, listOf(SetGoal(2, 6), SetGoal(3, 8), SetGoal(3, 12)), Aim.SAN_BEN, "Hông", open = 160, deep = 110),
    /** Tính theo giây: từ [open] trở lên thì đồng hồ mới chạy. */
    PLANK("Plank", Routine.BUNG, listOf(SetGoal(2, 20, Count.GIAY), SetGoal(3, 30, Count.GIAY), SetGoal(3, 45, Count.GIAY)), Aim.SAN_BEN, "Hông", open = 165, deep = 165),
    ;

    /** Bài giữ yên tính giờ, không phải lên xuống. */
    val timed: Boolean get() = this == PLANK
}

object CamPlan {
    /** Máy đo lệch chừng này độ so với góc thật, nên mỗi mức góc được nới từng này. Đặt 0 thì tính sát từng độ. */
    const val GIVE = 5

    /** Nghỉ giữa hai hiệp (giây): chưa đủ mức đầu thì chưa đếm hiệp mới, tới mức sau thì nhắc vào hiệp. */
    val REST = 60..90

    /** Mỗi giai đoạn dài mấy tuần, và phải làm đủ bao nhiêu phần trăm số buổi thì mới lên giai đoạn sau. */
    const val STAGE_WEEKS = 4
    const val PASS_PERCENT = 80

    /** Buổi lỡ vì ốm, đau thì chờ ngày trống trong chừng này ngày. Lâu hơn thì bỏ, vì bảng lại có buổi đó rồi. */
    const val WAIT_DAYS = 6

    const val WARM_UP = "Khởi động 5 phút: xoay cổ, vai, hông, gối, đi nhẹ tại chỗ. Tập xong giãn cơ, thở chậm."

    /** Thứ nào tập buổi nào. Ngày không có tên là ngày nghỉ, riêng Chủ nhật đi bộ và giãn cơ. */
    val WEEK: Map<Stage, Map<DayOfWeek, Routine>> = mapOf(
        Stage.DAU to mapOf(
            DayOfWeek.MONDAY to Routine.DAY, DayOfWeek.WEDNESDAY to Routine.CHAN, DayOfWeek.FRIDAY to Routine.BUNG,
        ),
        Stage.GIUA to mapOf(
            DayOfWeek.MONDAY to Routine.DAY, DayOfWeek.TUESDAY to Routine.CHAN, DayOfWeek.THURSDAY to Routine.BUNG,
            DayOfWeek.FRIDAY to Routine.DAY, DayOfWeek.SATURDAY to Routine.CHAN,
        ),
        Stage.SAU to mapOf(
            DayOfWeek.MONDAY to Routine.DAY, DayOfWeek.TUESDAY to Routine.CHAN, DayOfWeek.WEDNESDAY to Routine.BUNG,
            DayOfWeek.THURSDAY to Routine.DAY, DayOfWeek.FRIDAY to Routine.CHAN, DayOfWeek.SATURDAY to Routine.BUNG,
        ),
    )

    /** Giờ tập của ngày có buổi, chọn theo thời khóa biểu trong luật. Sửa riêng được trong Cài đặt, mục Lịch theo thứ. */
    val HOURS: Map<DayOfWeek, Slot> = mapOf(
        DayOfWeek.MONDAY to Slot(hm(21, 40), hm(22, 10)),
        DayOfWeek.TUESDAY to Slot(hm(14, 30), hm(15, 10)),
        DayOfWeek.WEDNESDAY to Slot(hm(10), hm(10, 40)),
        DayOfWeek.THURSDAY to Slot(hm(20), hm(20, 40)),
        DayOfWeek.FRIDAY to Slot(hm(10, 30), hm(11, 10)),
        DayOfWeek.SATURDAY to Slot(hm(8, 15), hm(8, 55)),
        DayOfWeek.SUNDAY to Slot(hm(8, 15), hm(8, 55)),
    )

    /** Hình phạt thể lực đếm bằng camera: bài nào, mỗi lần phạt mấy hiệp, mỗi hiệp bao nhiêu. */
    val FINES: Map<PenaltyCard, Pair<CamDrill, SetGoal>> = mapOf(
        PenaltyCard.HIT_DAT to (CamDrill.HIT_DAT to SetGoal(1, 10)),
        PenaltyCard.SQUAT to (CamDrill.SQUAT to SetGoal(1, 15)),
        PenaltyCard.PLANK to (CamDrill.PLANK to SetGoal(3, 30, Count.GIAY)),
    )
}
