package vn.hethong.core

import java.time.DayOfWeek
import java.time.LocalDate
import kotlinx.serialization.Serializable

/** Hàm theo ca (bangxephang.txt, mục 3). */
@Serializable
enum class Move(val label: String) {
    ON_DINH("Ổn định"),
    HANG_SAY("Hăng say"),
    BUNG_NO("Bùng nổ"),
    THEO_DA("Theo đà"),
    LAI_KEP("Lãi kép"),
    UE_OAI("Uể oải"),
    NGHI("Nghỉ"),
    MAT_DONG_LUC("Mất động lực"),
    SUP_DO("Sụp đổ"),
    CAY_BU("Cày bù"),
    DUOI_THEO("Đuổi theo"),
}

/** Biến cố đời sống: [days] là hàm phải dùng của từng ngày liên tiếp. */
class LifeEvent(val name: String, val short: String, val days: List<Move>)

/**
 * Lý lịch cố định của một người chơi ảo (mục 1 và 6).
 * [offset] = chênh lệch giờ so với Việt Nam, chỉ để kể chuyện.
 */
class Rival(
    val id: Int,
    /** ID để tìm trong mục Kết bạn, cùng kiểu với ID của người thật. */
    val code: String,
    val name: String,
    val city: String,
    val country: String,
    val offset: Int,
    val about: String,
    val life: String,
    val traitName: String,
    val traitText: String,
    val startXp: Int,
    private val power: Int,
    val events: List<LifeEvent>,
    private val shifts: (DayOfWeek) -> List<Int>,
    private val tables: (DayOfWeek, Int, HannahPhase) -> List<Move>,
) {
    val firstName: String get() = name.substringBefore(' ')

    fun works(date: LocalDate, shift: Int): Boolean = shift in shifts(date.dayOfWeek)

    fun shiftsOf(date: LocalDate): List<Int> = shifts(date.dayOfWeek)

    fun table(date: LocalDate, shift: Int, phase: HannahPhase): List<Move> = tables(date.dayOfWeek, shift, phase)

    /** Sức mỗi ca. Riêng Kevin tăng theo tuần của mùa giải: 40, 45, 55, rồi 60. */
    fun power(seasonStart: LocalDate, date: LocalDate): Int =
        if (id != KEVIN) power else when (daysBetween(seasonStart, date) / 7) {
            0 -> 40
            1 -> 45
            2 -> 55
            else -> 60
        }

    companion object {
        const val ETHAN = 1
        const val MIA = 2
        const val LUCAS = 3
        const val KEVIN = 4
        const val SOFIA = 5
        const val NOAH = 6
        const val HANNAH = 7
        const val DANIEL = 8
    }
}

/** Giai đoạn của Hannah Brooks. */
@Serializable
enum class HannahPhase(val label: String) {
    HAM_HO("Hăm hở"),
    KIET_SUC("Kiệt sức"),
    CAN_BANG("Cân bằng"),
}

/** "NG:0-1 UO:2-5" → bảng 10 ô tra bằng 1 chữ số. */
private fun dice(spec: String): List<Move> {
    val codes = mapOf(
        "ON" to Move.ON_DINH, "HS" to Move.HANG_SAY, "BN" to Move.BUNG_NO, "TD" to Move.THEO_DA,
        "LK" to Move.LAI_KEP, "UO" to Move.UE_OAI, "NG" to Move.NGHI, "MD" to Move.MAT_DONG_LUC,
        "SD" to Move.SUP_DO, "CB" to Move.CAY_BU, "DT" to Move.DUOI_THEO,
    )
    val out = arrayOfNulls<Move>(10)
    spec.split(' ').forEach { part ->
        val (code, range) = part.split(':')
        val from = range.first() - '0'
        val to = range.last() - '0'
        for (d in from..to) {
            check(out[d] == null) { "Trùng ô $d trong bảng $spec" }
            out[d] = codes.getValue(code)
        }
    }
    return out.map { checkNotNull(it) { "Thiếu ô trong bảng $spec" } }
}

private val MIA_WEEKDAY = dice("SD:0 ON:1-2 HS:3-6 BN:7-8 TD:9")
private val MIA_SUNDAY = dice("NG:0-1 UO:2-5 ON:6-8 HS:9")
internal val MIA_TU_EP = dice("BN:0-6 MD:7-9")
private val LUCAS_NORMAL = dice("NG:0 MD:1 ON:2-3 HS:4-5 BN:6-8 TD:9")
private val LUCAS_WEEKEND = dice("NG:0-1 UO:2-3 BN:4-8 HS:9")
private val SOFIA_NORMAL = dice("NG:0 UO:1 MD:2 ON:3-5 HS:6 BN:7-8 HS:9")
internal val SOFIA_CAM_HUNG = dice("HS:0-4 BN:5-7 TD:8-9")
private val NOAH_WORK = dice("UO:0 ON:1-7 TD:8-9")
private val NOAH_WEEKEND = dice("ON:0 HS:1-5 BN:6-8 TD:9")
private val HANNAH_HAM_HO = dice("ON:0 HS:1-3 BN:4-6 TD:7-8 HS:9")
private val HANNAH_KIET_SUC = dice("NG:0-3 MD:4-6 UO:7-9")
private val HANNAH_CAN_BANG = dice("NG:0 UO:1 ON:2-5 HS:6-7 TD:8-9")
private val DANIEL_WEEKDAY = dice("NG:0 UO:1 ON:2-4 CB:5-6 HS:7-8 ON:9")
private val DANIEL_SUNDAY = dice("NG:0-3 UO:4-6 CB:7-9")
private val ETHAN_TABLE = dice("MD:0 ON:1-5 HS:6-7 TD:8 LK:9")
private val KEVIN_TABLE = dice("MD:0 UO:1 ON:2-4 HS:5 DT:6-8 TD:9")

private val SATURDAY_SUNDAY = setOf(DayOfWeek.SATURDAY, DayOfWeek.SUNDAY)
private val SUNDAY_MONDAY = setOf(DayOfWeek.SUNDAY, DayOfWeek.MONDAY)

val RIVALS: List<Rival> = listOf(
    Rival(
        id = Rival.ETHAN, code = "E7K2W9TR", name = "Ethan Walker", city = "Toronto", country = "Canada", offset = -12,
        about = "20 tuổi, sinh viên kỹ thuật cơ khí năm 2",
        life = "Dậy 5:30 chạy bộ, học ở thư viện 8h–21h, ngủ 22:30. Kỷ luật như cỗ máy, hơi tự tin quá mức.",
        traitName = "Cỗ máy", traitText = "Sau một ca không tăng, ca kế tiếp tự động Ổn định.",
        startXp = 600, power = 30,
        events = listOf(
            LifeEvent("Deadline đồ án nhóm", "Deadline đồ án", listOf(Move.UE_OAI, Move.UE_OAI)),
            LifeEvent("Cúm mùa đông Toronto", "Cúm", listOf(Move.NGHI, Move.NGHI)),
            LifeEvent("Được nhận thực tập hè", "Được nhận thực tập", listOf(Move.HANG_SAY)),
        ),
        shifts = { listOf(1, 2, 3, 7, 8) },
        tables = { _, _, _ -> ETHAN_TABLE },
    ),
    Rival(
        id = Rival.MIA, code = "M4C8H2XN", name = "Mia Chen", city = "Singapore", country = "Singapore", offset = 1,
        about = "19 tuổi, sinh viên y năm 1",
        life = "Dậy 6:00, sáng lên giảng đường, chiều tối học nhóm, ngủ 23:00, Chủ nhật đi chơi với gia đình. Cầu toàn: hoặc làm thật xuất sắc, hoặc tự trách rồi buông.",
        traitName = "Cầu toàn", traitText = "Sau một ca không tăng, ca kế tiếp quay bảng Tự ép: hoặc Bùng nổ, hoặc Mất động lực.",
        startXp = 0, power = 35,
        events = listOf(
            LifeEvent("Sốt", "Sốt", listOf(Move.NGHI, Move.NGHI)),
            LifeEvent("Ca trực ở bệnh viện", "Trực bệnh viện", listOf(Move.UE_OAI)),
            LifeEvent("Tuần kiểm tra", "Tuần kiểm tra", listOf(Move.BUNG_NO, Move.BUNG_NO, Move.NGHI)),
        ),
        shifts = { listOf(4, 5, 6, 7) },
        tables = { dow, _, _ -> if (dow == DayOfWeek.SUNDAY) MIA_SUNDAY else MIA_WEEKDAY },
    ),
    Rival(
        id = Rival.LUCAS, code = "L9B3D6VP", name = "Lucas Brandt", city = "Munich", country = "Đức", offset = -6,
        about = "22 tuổi, học nghề lập trình",
        life = "Cú đêm: chiều học ở công ty, tối code đến 2h sáng, dậy 10h. Tối Thứ 6, Thứ 7 hoặc đi tiệc, hoặc code xuyên đêm.",
        traitName = "Cú đêm", traitText = "Sau một ca Bùng nổ, ca kế tiếp tự động Uể oải vì ngủ bù.",
        startXp = 185, power = 35,
        events = listOf(
            LifeEvent("Hackathon, cuộc thi lập trình xuyên đêm", "Hackathon", listOf(Move.BUNG_NO)),
            LifeEvent("Laptop hỏng", "Laptop hỏng", listOf(Move.NGHI, Move.NGHI)),
            LifeEvent("Cãi nhau với thầy hướng dẫn", "Cãi nhau với thầy", listOf(Move.SUP_DO)),
        ),
        shifts = { listOf(1, 2, 3, 8) },
        tables = { dow, shift, _ -> if (dow in SATURDAY_SUNDAY && shift <= 3) LUCAS_WEEKEND else LUCAS_NORMAL },
    ),
    Rival(
        id = Rival.KEVIN, code = "K5T8R2JQ", name = "Kevin Tran", city = "San Jose", country = "Mỹ", offset = -15,
        about = "18 tuổi, gốc Việt, sinh viên năm nhất khoa học máy tính",
        life = "Sáng và trưa học trên trường, chiều tối làm thêm ở tiệm trà sữa, khuya về học tiếp. Khởi đầu chậm nhưng tiến bộ từng tuần, coi Bạn là đối thủ ngang tài.",
        traitName = "Đối thủ song hành", traitText = "Bạn càng bỏ xa, Kevin càng cày.",
        startXp = 0, power = 40,
        events = listOf(
            LifeEvent("Tiệm trà sữa thiếu người", "Tăng ca", listOf(Move.UE_OAI, Move.UE_OAI)),
            LifeEvent("Thức khuya chơi game", "Thức khuya chơi game", listOf(Move.NGHI)),
            LifeEvent("Được 10 điểm bài kiểm tra", "Được 10 điểm", listOf(Move.BUNG_NO)),
        ),
        shifts = { listOf(1, 2, 5) },
        tables = { _, _, _ -> KEVIN_TABLE },
    ),
    Rival(
        id = Rival.SOFIA, code = "S3R7G4YA", name = "Sofia Rossi", city = "Florence", country = "Ý", offset = -6,
        about = "21 tuổi, sinh viên mỹ thuật",
        life = "Sáng vẽ ở xưởng, chiều làm thêm ở quán cà phê, tối học. Học theo cảm hứng: có hứng thì cày rất mạnh.",
        traitName = "Cảm hứng", traitText = "Sau một ca Bùng nổ, 3 ca tiếp theo quay bảng Cảm hứng.",
        startXp = 0, power = 40,
        events = listOf(
            LifeEvent("Chuẩn bị triển lãm tranh", "Triển lãm tranh", listOf(Move.UE_OAI, Move.UE_OAI, Move.UE_OAI)),
            LifeEvent("Bán được bức tranh đầu tiên", "Bán được tranh", listOf(Move.BUNG_NO)),
            LifeEvent("Bí ý tưởng", "Bí ý tưởng", listOf(Move.NGHI, Move.NGHI)),
        ),
        shifts = { listOf(1, 2, 6) },
        tables = { _, _, _ -> SOFIA_NORMAL },
    ),
    Rival(
        id = Rival.NOAH, code = "N8K2M5UD", name = "Noah Kim", city = "Seattle", country = "Mỹ", offset = -15,
        about = "23 tuổi, đi làm giờ hành chính, học buổi tối",
        life = "Làm 9h–17h, học 19h–22h, cuối tuần học cả ngày. Chậm mà chắc.",
        traitName = "Con rùa", traitText = "Không bao giờ tự nhiên bị trừ điểm, chỉ bị trừ khi gặp biến cố.",
        startXp = 230, power = 55,
        events = listOf(
            LifeEvent("Tăng ca cuối quý", "Tăng ca cuối quý", listOf(Move.UE_OAI, Move.UE_OAI, Move.UE_OAI)),
            LifeEvent("Được sếp cho nghỉ phép", "Nghỉ phép", listOf(Move.BUNG_NO)),
            LifeEvent("Kiệt sức vì công việc", "Kiệt sức vì việc", listOf(Move.MAT_DONG_LUC)),
        ),
        shifts = { dow -> if (dow in SUNDAY_MONDAY) listOf(1, 2, 3, 4) else listOf(4, 5) },
        tables = { dow, _, _ -> if (dow in SUNDAY_MONDAY) NOAH_WEEKEND else NOAH_WORK },
    ),
    Rival(
        id = Rival.HANNAH, code = "H6B9X3ZE", name = "Hannah Brooks", city = "Manchester", country = "Anh", offset = -7,
        about = "19 tuổi, sinh viên tâm lý học",
        life = "Sáng và trưa học, chiều đi bơi, tối đọc sách. Xuất phát quá mạnh nên dễ kiệt sức, sau đó học cách đi chậm mà đều.",
        traitName = "Độ mỏi", traitText = "Càng hăng càng mỏi. Mỏi chạm 15 thì kiệt sức 16 ca, rồi mới tìm được nhịp cân bằng.",
        startXp = 0, power = 40,
        events = listOf(
            LifeEvent("Giải bơi của trường", "Giải bơi", listOf(Move.NGHI)),
            LifeEvent("Bài luận được thầy khen", "Được thầy khen", listOf(Move.BUNG_NO)),
            LifeEvent("Nhớ nhà", "Nhớ nhà", listOf(Move.UE_OAI, Move.UE_OAI)),
        ),
        shifts = { listOf(1, 6, 7, 8) },
        tables = { _, _, phase ->
            when (phase) {
                HannahPhase.HAM_HO -> HANNAH_HAM_HO
                HannahPhase.KIET_SUC -> HANNAH_KIET_SUC
                HannahPhase.CAN_BANG -> HANNAH_CAN_BANG
            }
        },
    ),
    Rival(
        id = Rival.DANIEL, code = "D2R4Y7WG", name = "Daniel Reyes", city = "Manila", country = "Philippines", offset = 1,
        about = "20 tuổi, sinh viên kinh tế",
        life = "Sáng học, chiều phụ quán ăn của gia đình, tối học tiếp, Chủ nhật đi lễ và quán đông khách. Hay vắng vì việc nhà rồi quay lại cày bù rất mạnh.",
        traitName = "Người trở lại", traitText = "Càng nhiều ca liền không tăng, ca Cày bù càng mạnh.",
        startXp = 0, power = 50,
        events = listOf(
            LifeEvent("Bão ở Manila, mất điện", "Bão, mất điện", listOf(Move.NGHI, Move.NGHI)),
            LifeEvent("Về quê dự đám cưới anh họ", "Về quê", listOf(Move.NGHI, Move.NGHI, Move.NGHI)),
            LifeEvent("Thắng cuộc thi ý tưởng kinh doanh", "Thắng cuộc thi", listOf(Move.BUNG_NO)),
        ),
        shifts = { dow -> if (dow == DayOfWeek.SUNDAY) listOf(4, 7) else listOf(3, 4, 7) },
        tables = { dow, _, _ -> if (dow == DayOfWeek.SUNDAY) DANIEL_SUNDAY else DANIEL_WEEKDAY },
    ),
)

fun rival(id: Int): Rival = RIVALS[id - 1]
