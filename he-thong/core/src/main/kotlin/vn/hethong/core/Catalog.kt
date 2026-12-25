package vn.hethong.core

import kotlinx.serialization.Serializable

/** Khung thời gian trong ngày, tính bằng phút. */
@Serializable
data class Slot(val start: Int, val end: Int) {
    val text: String get() = "${hourText(start)}–${hourText(end)}"
}

internal fun hm(hour: Int, minute: Int = 0): Int = hour * 60 + minute

// ---------------------------------------------------------------------------
// Bữa ăn
// ---------------------------------------------------------------------------

@Serializable
enum class Meal(val label: String, val shortLabel: String, val main: Boolean) {
    SANG("Ăn sáng", "Sáng", true),
    TRUA("Ăn trưa", "Trưa", true),
    PHU1("Phụ 1", "Phụ 1", false),
    TOI("Ăn tối", "Tối", true),
    PHU2("Phụ 2", "Phụ 2", false);

    /** Cách gọi trong câu: "bữa sáng", "bữa phụ 1". */
    val spoken: String get() = "bữa ${shortLabel.lowercase()}"
}

@Serializable
enum class MealVerdict(val label: String) {
    DAT("ĐẠT"),
    GAN_DAT("GẦN ĐẠT"),
    CHUA_DAT("CHƯA ĐẠT"),
}

// ---------------------------------------------------------------------------
// Môn học
// ---------------------------------------------------------------------------

/** [graded] = môn có đáp án (mục 8.1): Hệ thống giao bài và chấm đúng sai. */
@Serializable
enum class Subject(val label: String, val graded: Boolean = false) {
    TRIET("Triết"),
    TOAN("Toán", graded = true),
    VE("Vẽ"),
    TIENG_ANH("Tiếng Anh"),
    LAP_TRINH("Lập trình", graded = true),
    DO_HOA("Đồ họa"),
    MEDIA("Media"),
    KHAC("Môn khác"),
}

// ---------------------------------------------------------------------------
// Việc trong ngày
// ---------------------------------------------------------------------------

@Serializable
enum class MissionId(val label: String) {
    CAN("Cân"),
    AN_SANG("Ăn sáng"),
    AN_TRUA("Ăn trưa"),
    AN_PHU1("Phụ 1"),
    AN_TOI("Ăn tối"),
    AN_PHU2("Phụ 2"),
    DU_CALO("Đủ calo"),
    HOC("Học chính"),
    TIENG_ANH("Tiếng Anh"),
    VAN_DONG("Vận động"),
    MON_PHU("Môn phụ"),
    MEDIA("Media"),
    CUOI_NGAY("Tổng kết cuối ngày");

    /** Chỉ những việc này được dời bằng Thẻ hoãn (mục 11: không dùng cho bữa ăn). */
    val deferrable: Boolean get() = this == HOC || this == TIENG_ANH || this == VAN_DONG || this == MON_PHU

    /** Cách gọi giữa câu: "học chính", nhưng tên riêng thì vẫn viết hoa: "Tiếng Anh". */
    val spoken: String get() = if (this == TIENG_ANH) label else label.lowercase()
}

val Meal.mission: MissionId
    get() = when (this) {
        Meal.SANG -> MissionId.AN_SANG
        Meal.TRUA -> MissionId.AN_TRUA
        Meal.PHU1 -> MissionId.AN_PHU1
        Meal.TOI -> MissionId.AN_TOI
        Meal.PHU2 -> MissionId.AN_PHU2
    }

val MissionId.meal: Meal? get() = Meal.entries.firstOrNull { it.mission == this }

/** Ký hiệu ô (mục 15). */
@Serializable
enum class Mark(val symbol: String) {
    TODO("☐"),
    DONE("☑"),
    MISSED("☒"),
    DEFERRED("⏸"),
    SKIPPED("⏭"),
}

// ---------------------------------------------------------------------------
// Vận động
// ---------------------------------------------------------------------------

@Serializable
enum class MoveKind(val label: String, val xp: Int) {
    /** Buổi tập: Thể lực +1 mỗi bài, tối đa +4. */
    BUOI_TAP("Buổi tập", 20),
    /** Khuân đồ, chạy nhảy, thể thao: Thể lực +3. */
    DOI_THUONG("Vận động mạnh", 10),
    /** Giờ thể dục ở trường: Thể lực +3. */
    O_TRUONG("Thể dục ở trường", 10),
    /** Đi bộ, giãn cơ: Thể lực +1. */
    NHE("Vận động nhẹ", 10);

    fun strength(exercises: Int): Int = when (this) {
        BUOI_TAP -> exercises.coerceIn(1, 4)
        DOI_THUONG, O_TRUONG -> 3
        NHE -> 1
    }
}

// ---------------------------------------------------------------------------
// Vật phẩm
// ---------------------------------------------------------------------------

@Serializable
enum class Item(val label: String, val use: String) {
    HOAN("Thẻ hoãn", "Dời 1 việc sang hôm sau, không tính lỗi. Mỗi việc chỉ hoãn được 1 lần."),
    MIEN_PHAT("Thẻ miễn phạt", "Xóa 1 hình phạt bất kỳ, kể cả nợ. Chỉ có khi quay thẻ ngày hoàn hảo."),
    THU_THACH("Thẻ thử thách", "Mở một lượt nhiều ải, qua mỗi ải XP nhân đôi. Mỗi ngày tối đa 1 thẻ."),
    GOI_Y("Thẻ gợi ý bài", "Gợi ý 1 bài Toán hoặc lập trình, 2 nấc. Không bao giờ đưa đáp số."),
    CHO_DOI("Thẻ chờ đợi", "Cộng 5 phút vào hạn của 1 việc có hạn giờ.");

    companion object {
        /** Chọn khi lên cấp (mục 12.6): không có Thẻ miễn phạt. */
        val REWARDS = listOf(HOAN, GOI_Y, CHO_DOI, THU_THACH)
    }
}

/** Kết quả quay thẻ ngày hoàn hảo (mục 12.6). null = ô trống. */
fun perfectRollItem(number: Int): Item? = when (number) {
    in 0..29 -> null
    in 30..49 -> Item.CHO_DOI
    in 50..67 -> Item.GOI_Y
    in 68..81 -> Item.HOAN
    in 82..93 -> Item.THU_THACH
    else -> Item.MIEN_PHAT
}

fun Item?.rarityText(): String = when (this) {
    null -> "—"
    Item.CHO_DOI, Item.GOI_Y -> "Thường"
    Item.HOAN, Item.THU_THACH -> "Hiếm"
    Item.MIEN_PHAT -> "Huyền thoại"
}

// ---------------------------------------------------------------------------
// Cấp độ, cấp bậc
// ---------------------------------------------------------------------------

/** Tổng XP cần để đạt cấp L = 50 × L × (L − 1). */
fun xpForLevel(level: Int): Int = 50 * level * (level - 1)

fun levelForXp(xp: Int): Int {
    var level = 1
    while (xpForLevel(level + 1) <= xp) level++
    return level
}

@Serializable
enum class Rank(val letter: String, val fromLevel: Int) {
    E("E", 1), D("D", 5), C("C", 10), B("B", 15), A("A", 20), S("S", 25);

    companion object {
        fun ofLevel(level: Int): Rank = entries.last { level >= it.fromLevel }
        fun ofXp(xp: Int): Rank = ofLevel(levelForXp(xp))
    }
}

/** Thưởng Trí tuệ theo chuỗi đúng lúc kết thúc buổi (mục 12.6). */
fun streakWisdom(streak: Int): Int = when {
    streak <= 0 -> 0
    streak <= 5 -> 2
    streak <= 10 -> 5
    streak <= 15 -> 9
    streak <= 20 -> 14
    streak <= 30 -> 20
    else -> 25
}

// ---------------------------------------------------------------------------
// Hình phạt
// ---------------------------------------------------------------------------

enum class PenaltyGroup(val label: String) {
    THE_LUC("Thể lực"),
    HOC("Học"),
    MAN_HINH("Màn hình"),
    KY_LUAT("Kỷ luật"),
}

/**
 * Lượng việc của một hình phạt, dùng để so với trần mỗi ngày (mục 12.3).
 * Plank (3 lần × 30 giây) tính như 1 hiệp để cùng nhịp nhân đôi với các hình phạt thể lực khác.
 */
data class PenaltyLoad(
    val sets: Int = 0,
    val screenHours: Int = 0,
    val studyMinutes: Int = 0,
    val studyProblems: Int = 0,
) {
    operator fun plus(o: PenaltyLoad) = PenaltyLoad(
        sets + o.sets,
        screenHours + o.screenHours,
        studyMinutes + o.studyMinutes,
        studyProblems + o.studyProblems,
    )

    operator fun times(k: Int) = PenaltyLoad(sets * k, screenHours * k, studyMinutes * k, studyProblems * k)

    /** Phần của trần học thêm đã dùng: 45 phút hoặc 9 bài. */
    val studyShare: Double get() = studyMinutes / CAP_STUDY_MINUTES.toDouble() + studyProblems / CAP_STUDY_PROBLEMS.toDouble()

    companion object {
        const val CAP_SETS = 3
        const val CAP_SCREEN_HOURS = 3
        const val CAP_STUDY_MINUTES = 45
        const val CAP_STUDY_PROBLEMS = 9
    }
}

enum class PenaltyCard(
    val number: Int,
    val group: PenaltyGroup,
    val short: String,
    val load: PenaltyLoad,
    private val describe: (Int) -> String,
) {
    HIT_DAT(1, PenaltyGroup.THE_LUC, "Hít đất", PenaltyLoad(sets = 1), { k ->
        "$k hiệp × 10 cái hít đất (kiểu đang tập)"
    }),
    SQUAT(2, PenaltyGroup.THE_LUC, "Squat", PenaltyLoad(sets = 1), { k -> "$k hiệp × 15 cái squat" }),
    PLANK(3, PenaltyGroup.THE_LUC, "Plank", PenaltyLoad(sets = 1), { k -> "plank ${3 * k} lần × 30 giây" }),
    GIAI_BAI(4, PenaltyGroup.HOC, "Giải thêm bài", PenaltyLoad(studyProblems = 3), { k ->
        "giải thêm ${3 * k} bài Toán hoặc lập trình (Hệ thống giao)"
    }),
    TOM_TAT(5, PenaltyGroup.HOC, "Viết tóm tắt", PenaltyLoad(studyMinutes = 20), { k ->
        "viết tóm tắt $k trang môn bị lỡ, gửi ảnh"
    }),
    HOC_BU(6, PenaltyGroup.HOC, "Học bù", PenaltyLoad(studyMinutes = 20), { k ->
        "học bù ${20 * k} phút môn bị lỡ"
    }),
    MANG_XA_HOI(7, PenaltyGroup.MAN_HINH, "Cắt mạng xã hội", PenaltyLoad(screenHours = 1), { k ->
        "cắt mạng xã hội $k giờ"
    }),
    GIAI_TRI(8, PenaltyGroup.MAN_HINH, "Không giải trí", PenaltyLoad(screenHours = 1), { k ->
        "không game, phim, video giải trí $k giờ"
    }),
    DON_BAN(9, PenaltyGroup.KY_LUAT, "Dọn bàn học", PenaltyLoad(), { k ->
        "dọn bàn học + sắp xếp thư mục ${15 * k} phút, chụp ảnh trước và sau"
    }),
    BA_DONG(10, PenaltyGroup.KY_LUAT, "Viết 3 dòng", PenaltyLoad(), { k ->
        "viết ${3 * k} dòng \"vì sao lỡ – lần sau sửa thế nào\""
    });

    fun text(times: Int): String = describe(times)

    val physical: Boolean get() = group == PenaltyGroup.THE_LUC

    companion object {
        fun of(number: Int): PenaltyCard = entries.first { it.number == number }
    }
}

// ---------------------------------------------------------------------------
// Các con số của luật
// ---------------------------------------------------------------------------

object Rules {
    const val MIN_STUDY_MINUTES = 30
    const val ON_TIME_MINUTES = 60
    const val MEAL_GRACE = 30
    const val MOVE_MINUTES = 10
    const val SIDE_FROM_DAY = 8

    const val XP_ON_TIME = 5
    const val XP_MEAL_OK = 10
    const val XP_MEAL_NEAR = 5
    const val XP_SNACK = 5
    const val XP_STUDY = 20
    const val XP_STUDY_RIGHT = 10
    const val XP_ENGLISH = 10
    const val XP_SIDE = 15
    const val XP_QUICK = 5
    const val XP_PERFECT = 30
    const val XP_WEIGHT = 50
    const val XP_FAKE = -30
    const val XP_OVER_CAP = -20

    val PHYSICAL_LATEST = hm(22, 30)
    val DAY_END = hm(23, 59)
}
