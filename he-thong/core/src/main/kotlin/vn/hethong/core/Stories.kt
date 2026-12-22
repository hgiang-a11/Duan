package vn.hethong.core

import java.time.LocalDate

/**
 * Lý do đời thường của từng ca, chỉ kể khi người chơi hỏi (bangxephang.txt, mục 2). Câu chuyện chọn theo
 * ngày và ca nên hỏi lại vẫn ra đúng câu cũ, và không bao giờ trái với con số.
 */
internal object Stories {
    private class Life(
        val events: List<String>,
        /** Ca chạy hàm tự động do nét riêng. */
        val auto: String = "",
        /** Ca quay bảng đặc biệt (Mia Tự ép, Sofia Cảm hứng, Hannah Kiệt sức). */
        val special: Map<Move, String> = emptyMap(),
        val moves: Map<Move, List<String>>,
    )

    private val LIVES: Map<Int, Life> = mapOf(
        Rival.ETHAN to Life(
            events = listOf(
                "Hạn nộp đồ án nhóm dồn về, phần học riêng chỉ còn một nửa.",
                "Nằm nhà vì cúm, không mở sách.",
                "Vừa nhận tin đậu thực tập hè nên học hăng hẳn.",
            ),
            auto = "Ca trước bị lỡ nên ca này quay lại đúng kế hoạch, không bỏ hai lần liền.",
            moves = mapOf(
                Move.ON_DINH to listOf("Ngồi thư viện đúng giờ như mọi hôm, làm hết phần đã định.", "Chạy bộ xong là vào bàn học, không nhanh không chậm."),
                Move.HANG_SAY to listOf("Hiểu ra bài cơ học đang kẹt nên học lố giờ.", "Xong việc sớm, làm luôn bài của ngày mai."),
                Move.THEO_DA to listOf("Nối nhịp ca trước, giải thêm vài bài."),
                Move.LAI_KEP to listOf("Kiến thức cũ dồn lại, ca này học đâu nhớ đó."),
                Move.MAT_DONG_LUC to listOf("Bản vẽ kỹ thuật bị trả về, bỏ ngang cả buổi.", "Dậy trễ một hôm, bực mình rồi bỏ ca."),
            ),
        ),
        Rival.MIA to Life(
            events = listOf(
                "Sốt, nghỉ ở nhà.",
                "Trực ở bệnh viện, tranh thủ học được một nửa.",
                "Đang tuần kiểm tra, học dồn gấp đôi.",
            ),
            special = mapOf(
                Move.BUNG_NO to "Tự trách ca trước nên ép mình học bù, làm gấp đôi.",
                Move.MAT_DONG_LUC to "Ép mình quá sức rồi đuối, bỏ dở giữa chừng.",
            ),
            moves = mapOf(
                Move.SUP_DO to listOf("Làm sai một câu dễ rồi tự trách, buông cả ca.", "Điểm thực hành thấp hơn mong đợi, gấp sách lại."),
                Move.ON_DINH to listOf("Lên giảng đường rồi học nhóm, đều như kế hoạch.", "Ôn lại bài giải phẫu, không có gì đặc biệt."),
                Move.HANG_SAY to listOf("Học nhóm vào guồng, giảng lại bài cho cả nhóm.", "Thuộc xong một chương, làm luôn chương kế."),
                Move.BUNG_NO to listOf("Làm trọn bộ đề không sai câu nào.", "Được trợ giảng khen, học liền mạch đến hết ca."),
                Move.THEO_DA to listOf("Giữ đà ca trước, thêm vài trang nữa."),
                Move.NGHI to listOf("Chủ nhật đi chơi với gia đình, không mở sách."),
                Move.UE_OAI to listOf("Chủ nhật, vừa học vừa trông em.", "Đi chơi về mệt, chỉ xem lại ghi chép."),
            ),
        ),
        Rival.LUCAS to Life(
            events = listOf(
                "Đang ở cuộc thi lập trình xuyên đêm, code không nghỉ.",
                "Laptop hỏng, phải chờ sửa.",
                "Cãi nhau với thầy hướng dẫn, bỏ hết mọi thứ.",
            ),
            auto = "Ca trước thức quá đà nên ca này ngủ bù.",
            moves = mapOf(
                Move.NGHI to listOf("Ra quán với bạn học nghề, không mở máy.", "Ngủ quên từ tối."),
                Move.MAT_DONG_LUC to listOf("Dính một lỗi tìm mãi không ra, tắt máy bỏ đi.", "Xem phim đến khuya, bỏ ca."),
                Move.ON_DINH to listOf("Code đều tay, không có gì nổi bật.", "Xong việc công ty giao rồi học thêm một chút."),
                Move.HANG_SAY to listOf("Sửa xong lỗi treo mấy hôm nay, code tiếp cho đã.", "Vừa học được một công cụ mới nên hăng."),
                Move.BUNG_NO to listOf("Code xuyên đêm, xong cả một chức năng.", "Pha ba ly cà phê rồi ngồi một mạch."),
                Move.THEO_DA to listOf("Đang trớn, làm tiếp từ chỗ ca trước dừng."),
                Move.UE_OAI to listOf("Đi tiệc về muộn, chỉ đọc lướt."),
            ),
        ),
        Rival.KEVIN to Life(
            events = listOf(
                "Tiệm trà sữa thiếu người, phải tăng ca.",
                "Tối qua chơi game đến sáng, giờ ngủ bù.",
                "Được 10 điểm bài kiểm tra, phấn khởi học gấp đôi.",
            ),
            moves = mapOf(
                Move.MAT_DONG_LUC to listOf("Gặp khách khó tính ở tiệm, về nhà không còn tâm trạng học.", "Nộp bài trễ, nản rồi bỏ ca."),
                Move.UE_OAI to listOf("Tan ca làm thêm muộn, học được một lúc thì gục."),
                Move.ON_DINH to listOf("Làm hết bài tập trên lớp như thường.", "Học trên xe buýt đi làm rồi về học nốt."),
                Move.HANG_SAY to listOf("Chương trình chạy đúng ngay lần đầu, vui quá làm thêm."),
                Move.DUOI_THEO to listOf("Nhìn bảng xếp hạng thấy Bạn, quyết không để thua.", "Đặt mục tiêu bám sát Bạn nên học thêm một tiếng."),
                Move.THEO_DA to listOf("Giữ nhịp ca trước, nhích thêm một chút."),
            ),
        ),
        Rival.SOFIA to Life(
            events = listOf(
                "Bận chuẩn bị triển lãm tranh, học được ít.",
                "Bán được bức tranh đầu tiên, hứng khởi làm gấp đôi.",
                "Bí ý tưởng, bỏ ra ngoài đi dạo.",
            ),
            special = mapOf(
                Move.HANG_SAY to "Vẫn đang có hứng, tay không muốn dừng.",
                Move.BUNG_NO to "Đỉnh của cơn cảm hứng, làm gấp đôi thường ngày.",
                Move.THEO_DA to "Cảm hứng còn đó, vẽ tiếp thêm một chút.",
            ),
            moves = mapOf(
                Move.NGHI to listOf("Quán cà phê đông khách, về đến nhà là ngủ."),
                Move.UE_OAI to listOf("Pha mãi không ra màu, ngồi cho hết giờ."),
                Move.MAT_DONG_LUC to listOf("Xé bản vẽ hỏng rồi bỏ ca."),
                Move.ON_DINH to listOf("Vẽ nghiên cứu ở xưởng như mọi ngày.", "Đọc xong phần lịch sử mỹ thuật của tuần."),
                Move.HANG_SAY to listOf("Trời Florence đẹp, vẽ liền mấy bức.", "Tìm được bảng màu ưng ý."),
                Move.BUNG_NO to listOf("Cảm hứng ập đến, vẽ quên cả giờ.", "Xong một bức tranh lớn chỉ trong một ca."),
            ),
        ),
        Rival.NOAH to Life(
            events = listOf(
                "Cuối quý phải tăng ca, về đến nhà đã khuya.",
                "Được sếp cho nghỉ phép, học cả buổi.",
                "Kiệt sức vì công việc, bỏ ca.",
            ),
            moves = mapOf(
                Move.UE_OAI to listOf("Họp muộn, tối chỉ học được một phần."),
                Move.ON_DINH to listOf("Tan làm, ăn tối rồi học đúng giờ như mọi ngày.", "Không nhanh, nhưng hôm nào cũng học."),
                Move.THEO_DA to listOf("Về sớm hơn hôm trước một chút, học thêm một bài."),
                Move.HANG_SAY to listOf("Cuối tuần rảnh, học cả buổi.", "Ngồi quán cà phê ở Seattle học hết một chương."),
                Move.BUNG_NO to listOf("Cuối tuần không hẹn ai, học liền một mạch."),
            ),
        ),
        Rival.HANNAH to Life(
            events = listOf(
                "Đang thi giải bơi của trường.",
                "Bài luận được thầy khen, học gấp đôi.",
                "Nhớ nhà, học không vào.",
            ),
            special = mapOf(
                Move.NGHI to "Kiệt sức sau những ngày quá hăng, nằm nghỉ cả buổi.",
                Move.MAT_DONG_LUC to "Kiệt sức, mở sách ra rồi gấp lại bỏ ca.",
                Move.UE_OAI to "Còn mệt, chỉ học được một nửa.",
            ),
            moves = mapOf(
                Move.NGHI to listOf("Chủ động nghỉ một ca cho lại sức."),
                Move.UE_OAI to listOf("Học nhẹ, không ép mình."),
                Move.ON_DINH to listOf("Bơi xong về học như kế hoạch.", "Học đều, nghỉ đúng lúc."),
                Move.HANG_SAY to listOf("Hăng hái đọc trước bài của tuần sau.", "Vừa học vừa giảng cho bạn cùng phòng."),
                Move.BUNG_NO to listOf("Học đến khuya mà chưa thấy mệt.", "Tự đặt thêm mục tiêu rồi làm hết luôn."),
                Move.THEO_DA to listOf("Không muốn đứt nhịp, học thêm một chút."),
            ),
        ),
        Rival.DANIEL to Life(
            events = listOf(
                "Bão ở Manila, mất điện.",
                "Về quê dự đám cưới anh họ.",
                "Thắng cuộc thi ý tưởng kinh doanh, học gấp đôi.",
            ),
            moves = mapOf(
                Move.NGHI to listOf("Quán ăn của gia đình đông khách, phải phụ cả buổi."),
                Move.UE_OAI to listOf("Vừa trông quán vừa đọc, được một nửa."),
                Move.ON_DINH to listOf("Quán vắng, học đủ buổi.", "Học xong phần kinh tế vi mô của ngày."),
                Move.CAY_BU to listOf("Việc nhà vừa xong, quay lại học bù thật mạnh."),
                Move.HANG_SAY to listOf("Có người phụ quán thay, ngồi học thoải mái.", "Nhóm học tối nay rất vào."),
            ),
        ),
    )

    fun of(result: ShiftResult, date: LocalDate, shift: Int): String {
        val rival = rival(result.rival)
        val life = LIVES.getValue(result.rival)
        val base = when {
            result.event != null -> {
                val index = rival.events.indexOfFirst { it.short == result.event }
                if (result.rival == Rival.MIA && index == 2 && result.move == Move.NGHI) "Thi xong, ngủ bù cả ngày." else life.events[index]
            }
            result.auto -> life.auto
            result.special && result.move in life.special -> life.special.getValue(result.move)
            else -> {
                val all = life.moves[result.move] ?: listOf("Học theo sức của mình.")
                all[((date.toEpochDay() * 8 + shift) % all.size).toInt()]
            }
        }
        val loses = result.move == Move.MAT_DONG_LUC || result.move == Move.SUP_DO
        val tail = when {
            loses && result.points < 0 -> " Bị trừ ${-result.points} điểm."
            loses -> " Đang 0 điểm nên không bị trừ thêm."
            result.points == 0 && result.move != Move.NGHI -> " Đã chạm mức tối đa ${RaceState.DAILY_CAP} điểm trong ngày."
            else -> ""
        }
        return base + tail
    }
}

/** Một ca của một người chơi ảo, kèm lý do. */
data class RivalShift(val date: LocalDate, val shift: Int, val result: ShiftResult, val story: String) {
    /** "15–18h" theo giờ nơi người đó sống. */
    val localHours: String
        get() {
            val from = Math.floorMod((shift - 1) * 3 + rival(result.rival).offset, 24)
            return "${from.toString().padStart(2, '0')}–${((from + 3) % 24).toString().padStart(2, '0')}h"
        }
}

/** Các ca gần nhất của một người, mới nhất trước. */
fun RaceState.shiftsOf(id: Int): List<RivalShift> = recent.asReversed().mapNotNull { log ->
    val result = log.results.firstOrNull { it.rival == id } ?: return@mapNotNull null
    val date = LocalDate.parse(log.date)
    RivalShift(date, log.shift, result, Stories.of(result, date, log.shift))
}

/** Giờ hiện tại ở nơi người đó sống. */
fun Rival.localClock(now: Moment): String = clockText(now.minute + offset * 60)

/** Trả lời "vì sao [tên] …": chỉ nói về đúng người đó. */
fun RaceState.whyText(id: Int, question: String, now: Moment): String {
    val rival = rival(id)
    val all = shiftsOf(id)
    val asked = question.unaccent().lowercase()
    val picked = when {
        listOf("tru", "giam", "tut").any { it in asked.split(' ') } -> all.filter { it.result.points < 0 }
        listOf("tang", "nhieu", "nhanh", "cao").any { it in asked.split(' ') } -> all.filter { it.result.points > 0 }.sortedByDescending { it.result.points }
        else -> all
    }
    val head = "[HỆ THỐNG] ${rival.name} — ${rival.city} đang là ${rival.localClock(now)}"
    if (all.isEmpty()) return "$head\nMùa giải mới bắt đầu, chưa có ca nào của ${rival.firstName}."
    if (picked.isEmpty()) return "$head\nMấy ngày gần đây ${rival.firstName} không bị trừ điểm lần nào."
    return head + "\n" + picked.take(2).joinToString("\n") {
        val day = if (it.date == now.date) "hôm nay" else "ngày ${it.date.dayMonth()}"
        "Ca ${shiftRange(it.shift)} $day: ${it.result.points.signed()} ${it.result.move.label}. ${it.story}"
    }
}
