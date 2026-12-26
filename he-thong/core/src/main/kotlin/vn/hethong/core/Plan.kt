package vn.hethong.core

import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.serialization.Serializable

/**
 * Lịch theo thứ và giờ ăn (luatvalich.txt, mục 4, 5, 6). Đây là dữ liệu chứ không phải mã cứng:
 * hết học kỳ, đổi thời khóa biểu thì người chơi sửa ngay trong app.
 */
@Serializable
data class PlanConfig(
    val mealSlots: Map<Meal, Slot> = DEFAULT_MEAL_SLOTS,
    /** Khóa 1 = Thứ 2 … 7 = Chủ nhật. */
    val days: Map<Int, DayPlan> = DEFAULT_WEEK,
) {
    fun day(date: LocalDate): DayPlan = day(date.dayOfWeek)

    fun day(dow: DayOfWeek): DayPlan = days[dow.value] ?: DEFAULT_WEEK.getValue(dow.value)

    fun slot(meal: Meal): Slot = mealSlots[meal] ?: DEFAULT_MEAL_SLOTS.getValue(meal)
}

@Serializable
data class ClassSlot(val name: String, val slot: Slot, val note: String = "")

@Serializable
data class PlanNote(val at: Int, val text: String, val end: Int? = null)

@Serializable
data class DayPlan(
    val wake: Int,
    val sleep: Int,
    val nightCheck: Int,
    val study: Slot,
    val subject: Subject,
    /** Phút của môn chính (45), Chủ nhật học nhẹ 30. */
    val studyMinutes: Int = 45,
    val english: Boolean = true,
    val move: Slot,
    val moveHint: String,
    /** Buổi A, B, C của lịch cũ. Chỉ để đọc lịch đã lưu. */
    val workout: WorkoutPlan? = null,
    /** Giờ tập khi thứ này có buổi, null là theo bảng [CamPlan.HOURS]. */
    val train: Slot? = null,
    /** Giờ môn phụ (từ Ngày 8), null nếu thứ này không có. */
    val side: Slot? = null,
    val classes: List<ClassSlot> = emptyList(),
    /** Lớp tiếng Anh trực tuyến có thể thay cho 15 phút trên app (mục 8.1). */
    val englishClass: Slot? = null,
    /** Giờ ăn gợi ý riêng của thứ này, nếu khác đầu khung. */
    val mealAt: Map<Meal, Int> = emptyMap(),
    val notes: List<PlanNote> = emptyList(),
) {
    val light: Boolean get() = studyMinutes < 45
    val englishMinutes: Int get() = if (english) 15 else 0

    /** Gợi ý vận động của ngày trống. Lịch lưu từ bản cũ còn ghi "Tập A – Đẩy" thì đổi thành đi bộ. */
    val hint: String get() = if (workout != null) LIGHT_MOVE else moveHint
}

const val LIGHT_MOVE = "đi bộ nhẹ 10–15 phút"

/** Buổi tập của lịch cũ. */
@Serializable
enum class WorkoutPlan(val title: String, val focus: String) {
    A("Tập A – Đẩy", "ngực, vai, tay sau"),
    B("Tập B – Kéo", "lưng, tay trước, bụng"),
    C("Tập C – Chân", "chân, mông, bụng dưới"),
}

val DEFAULT_MEAL_SLOTS: Map<Meal, Slot> = mapOf(
    Meal.SANG to Slot(hm(6), hm(7)),
    Meal.TRUA to Slot(hm(11), hm(12)),
    Meal.PHU1 to Slot(hm(12), hm(14)),
    Meal.TOI to Slot(hm(18), hm(19)),
    Meal.PHU2 to Slot(hm(19), hm(21)),
)

val DEFAULT_WEEK: Map<Int, DayPlan> = mapOf(
    1 to DayPlan(
        wake = hm(5, 15), sleep = hm(22, 45), nightCheck = hm(22),
        study = Slot(hm(11, 30), hm(12, 30)), subject = Subject.TRIET,
        move = Slot(hm(10, 40), hm(10, 55)), moveHint = LIGHT_MOVE,
        classes = listOf(
            ClassSlot("Triết học Mác-Lênin", Slot(hm(7), hm(10, 35))),
            ClassSlot("Nhập môn Công nghệ số và Ứng dụng AI", Slot(hm(13), hm(16, 35))),
            ClassSlot("Tiếng Anh bổ trợ", Slot(hm(18), hm(21, 35)), "trực tuyến, ở nhà"),
        ),
        englishClass = Slot(hm(18), hm(21, 35)),
        mealAt = mapOf(Meal.TRUA to hm(11), Meal.PHU1 to hm(12, 30)),
        notes = listOf(PlanNote(hm(6), "Đi học, ăn sáng trước giờ vào lớp"), PlanNote(hm(17, 45), "Khoảng giờ này về nhà")),
    ),
    2 to DayPlan(
        wake = hm(5, 15), sleep = hm(22, 45), nightCheck = hm(22),
        study = Slot(hm(13, 30), hm(14, 30)), subject = Subject.TOAN,
        move = Slot(hm(14, 30), hm(15, 10)), moveHint = LIGHT_MOVE,
        classes = listOf(
            ClassSlot("Nhập môn Đa phương tiện", Slot(hm(7), hm(10, 35))),
            ClassSlot("Tiếng Anh bổ trợ", Slot(hm(18), hm(21, 35)), "trực tuyến, ở nhà"),
        ),
        englishClass = Slot(hm(18), hm(21, 35)),
        mealAt = mapOf(Meal.TRUA to hm(11, 30), Meal.PHU1 to hm(13)),
        notes = listOf(
            PlanNote(hm(6), "Đi học, ăn sáng trước giờ vào lớp"),
            PlanNote(hm(11, 20), "Khoảng giờ này về nhà"),
            PlanNote(hm(12, 15), "Ngủ trưa", hm(13)),
        ),
    ),
    3 to DayPlan(
        wake = hm(6, 45), sleep = hm(22, 30), nightCheck = hm(22),
        study = Slot(hm(8), hm(9)), subject = Subject.VE,
        move = Slot(hm(10), hm(10, 40)), moveHint = LIGHT_MOVE,
        side = Slot(hm(9, 15), hm(9, 45)),
        classes = listOf(ClassSlot("Toán cao cấp 1", Slot(hm(13), hm(16, 35)))),
        mealAt = mapOf(Meal.SANG to hm(6, 50), Meal.TRUA to hm(11), Meal.PHU1 to hm(12, 45)),
        notes = listOf(PlanNote(hm(12), "Đi học"), PlanNote(hm(17, 45), "Khoảng giờ này về, tối rảnh")),
    ),
    4 to DayPlan(
        wake = hm(5, 15), sleep = hm(23), nightCheck = hm(22),
        study = Slot(hm(11, 30), hm(12, 30)), subject = Subject.TOAN,
        move = Slot(hm(7), hm(10, 35)), moveHint = "thể dục ở trường 7:00",
        classes = listOf(
            ClassSlot("Giáo dục thể chất", Slot(hm(7), hm(10, 35)), "khi có buổi, tính là Vận động"),
            ClassSlot("Cơ sở tạo hình", Slot(hm(13), hm(16, 35))),
        ),
        mealAt = mapOf(Meal.TRUA to hm(11), Meal.PHU1 to hm(12, 30)),
        notes = listOf(PlanNote(hm(6), "Đi học, ăn sáng trước giờ vào lớp"), PlanNote(hm(17, 45), "Khoảng giờ này về, tối rảnh")),
    ),
    5 to DayPlan(
        wake = hm(7), sleep = hm(23), nightCheck = hm(22),
        study = Slot(hm(8, 30), hm(9, 30)), subject = Subject.VE,
        move = Slot(hm(10, 30), hm(11, 10)), moveHint = LIGHT_MOVE,
        side = Slot(hm(9, 45), hm(10, 15)),
        mealAt = mapOf(Meal.SANG to hm(7), Meal.TRUA to hm(11, 15), Meal.PHU1 to hm(13)),
        notes = listOf(PlanNote(hm(14), "Làm dự án lớp nếu có hạn nộp, không thì nghỉ")),
    ),
    6 to DayPlan(
        wake = hm(7), sleep = hm(23), nightCheck = hm(22),
        study = Slot(hm(9), hm(10)), subject = Subject.TRIET,
        move = Slot(hm(8, 15), hm(8, 30)), moveHint = "giãn cơ + đi bộ nhẹ",
        side = Slot(hm(10, 15), hm(10, 45)),
        mealAt = mapOf(Meal.SANG to hm(7)),
        notes = listOf(PlanNote(hm(14), "Làm dự án lớp nếu có hạn nộp, không thì nghỉ")),
    ),
    7 to DayPlan(
        wake = hm(7), sleep = hm(22), nightCheck = hm(21, 30),
        study = Slot(hm(9), hm(9, 30)), subject = Subject.VE, studyMinutes = 30, english = false,
        move = Slot(hm(8, 45), hm(8, 55)), moveHint = "đi bộ chậm + giãn cơ",
        mealAt = mapOf(Meal.SANG to hm(7)),
        notes = listOf(PlanNote(hm(7), "Cân sau khi đi vệ sinh, trước khi ăn")),
    ),
)

// ---------------------------------------------------------------------------
// Mức năng lượng (mục 7.1)
// ---------------------------------------------------------------------------

@Serializable
data class KcalLevel(val sang: Int, val trua: Int, val phu1: Int, val toi: Int, val phu2: Int) {
    val total: Int get() = sang + trua + phu1 + toi + phu2

    operator fun get(meal: Meal): Int = when (meal) {
        Meal.SANG -> sang
        Meal.TRUA -> trua
        Meal.PHU1 -> phu1
        Meal.TOI -> toi
        Meal.PHU2 -> phu2
    }

    /** Cộng thêm, chia vào 2 bữa phụ. */
    fun plusSnacks(kcal: Int) = copy(phu1 = phu1 + kcal / 2, phu2 = phu2 + (kcal - kcal / 2))

    companion object {
        val WEEK1 = KcalLevel(450, 600, 250, 550, 150)
        val WEEK2 = KcalLevel(500, 650, 300, 600, 200)
        val WEEK3 = KcalLevel(550, 700, 350, 650, 250)

        fun ofWeek(week: Int) = when {
            week <= 1 -> WEEK1
            week == 2 -> WEEK2
            else -> WEEK3
        }

        /** Trần an toàn của app để việc cộng thêm hằng tuần không kéo dài vô hạn. */
        const val SAFE_MAX = 3500
    }
}

/** Cách chỉnh mức ăn sau lần cân Chủ nhật. */
@Serializable
enum class KcalAdjust(val text: String) {
    THEO_BANG("theo bảng"),
    CONG_200("cộng 200 calo/ngày vào 2 bữa phụ"),
    GIU_NGUYEN("giữ mức tuần này, chưa tăng thêm"),
}

/**
 * Mức ăn của tuần tiếp theo. Không bao giờ thấp hơn mức đang ăn: đúng với bảng gốc (mỗi tuần tăng 250)
 * và đúng luật "giữ mức calo đang ăn" khi reset.
 */
fun nextKcalLevel(week: Int, current: KcalLevel?, adjust: KcalAdjust): KcalLevel {
    val table = KcalLevel.ofWeek(week)
    val base = if (current == null || table.total >= current.total) table else current
    return when (adjust) {
        KcalAdjust.THEO_BANG -> base
        KcalAdjust.GIU_NGUYEN -> current ?: table
        KcalAdjust.CONG_200 -> if (base.total + 200 > KcalLevel.SAFE_MAX) base else base.plusSnacks(200)
    }
}
