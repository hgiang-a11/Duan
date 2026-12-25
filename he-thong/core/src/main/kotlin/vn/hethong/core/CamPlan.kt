package vn.hethong.core

import java.time.DayOfWeek
import java.time.LocalDate

// ---------------------------------------------------------------------------
// Bảng số của phần tập đếm bằng camera. Muốn chỉnh số nào thì chỉ cần sửa trong file này.
// ---------------------------------------------------------------------------

/** Ba giai đoạn của lịch tập. Tuần 1 bắt đầu từ Ngày 1 của hệ thống. */
enum class Stage(val label: String) { DAU("tuần 1–4"), GIUA("tuần 5–8"), SAU("từ tuần 9") }

/** Ba buổi tập trong tuần. */
enum class Routine(val label: String) { DAY("Đẩy"), CHAN("Chân"), BUNG("Bụng") }

/** Số hiệp × số cái mỗi hiệp. */
data class SetGoal(val sets: Int, val reps: Int) {
    val text: String get() = "$sets hiệp × $reps cái"
    val total: Int get() = sets * reps
}

/**
 * Bài tập camera đếm được. [goals] là số hiệp × số cái của từng giai đoạn, [fine] là số cái mỗi hiệp khi bị phạt.
 *
 * Góc tính bằng độ. Một cái là góc chính (khuỷu tay hoặc gối) đi từ trên [open], xuống dưới [deep], rồi lại lên trên [open].
 * [straight] là góc vai–hông–mắt cá nhỏ nhất để lưng còn được coi là thẳng, null là không xét.
 */
enum class CamDrill(
    val label: String,
    val routine: Routine,
    val goals: List<SetGoal>,
    val fine: Int,
    val open: Int,
    val deep: Int,
    val straight: Int?,
) {
    HIT_DAT("Hít đất", Routine.DAY, listOf(SetGoal(2, 5), SetGoal(3, 8), SetGoal(3, 12)), fine = 10, open = 160, deep = 90, straight = 160),
    SQUAT("Squat", Routine.CHAN, listOf(SetGoal(2, 10), SetGoal(3, 12), SetGoal(4, 15)), fine = 15, open = 160, deep = 100, straight = null),
}

object CamPlan {
    /** Nghỉ giữa hai hiệp (giây): chưa đủ mức đầu thì chưa đếm hiệp mới, tới mức sau thì nhắc vào hiệp. */
    val REST = 60..90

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
}

/**
 * Giai đoạn đang tập. Phải làm đủ 80% số buổi của giai đoạn trước mới được lên giai đoạn mới. Hiện mới có 2 bài đếm
 * bằng camera nên chưa buổi nào tính là đủ bài: dù hệ thống đã sang tuần nào, mọi người vẫn ở giai đoạn đầu.
 */
val GameState.stage: Stage get() = Stage.DAU

/** Buổi tập của ngày [date], null là ngày nghỉ. */
fun GameState.routine(date: LocalDate): Routine? = CamPlan.WEEK.getValue(stage)[date.dayOfWeek]

/** Bài đúng với thứ của ngày [date], null khi buổi hôm đó chưa có bài nào đếm được. */
fun GameState.camDrill(date: LocalDate): CamDrill? = routine(date)?.let { r -> CamDrill.entries.firstOrNull { it.routine == r } }
