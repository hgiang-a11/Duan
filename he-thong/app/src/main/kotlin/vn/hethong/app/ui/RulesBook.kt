package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Sổ luật: tóm tắt luatvalich.txt và bangxephang.txt, số liệu lấy thẳng từ bộ luật nên luôn khớp. */
@Composable
fun RulesPage(model: AppModel) {
    PageFrame("Luật chơi", { model.back() }, note = "Chạm vào từng mục để mở") {
        Chapter("Mỗi ngày", Icon.TODAY, true) {
            Line("Ngày đếm liên tục từ hôm bắt đầu và chạy mãi. Thức dậy thì mở ngày để nhận nhiệm vụ.")
            Line("Việc nào đã qua giờ lúc mở hệ thống thì tự bỏ qua, không tính lỗi. Vẫn làm thì vẫn có XP (điểm kinh nghiệm).")
            Line("Việc bắt buộc: 3 bữa chính, đủ calo, học chính, Tiếng Anh, vận động, môn phụ từ Ngày ${Rules.SIDE_FROM_DAY}, tổng kết cuối ngày. Thiếu 1 việc là 1 lỗi.")
            Line("Làm trong khoảng ${Rules.ON_TIME_MINUTES} phút quanh giờ dự kiến là đúng giờ, +${Rules.XP_ON_TIME} XP. Bữa ăn: trong khung, hoặc lệch tối đa ${Rules.MEAL_GRACE} phút.")
            Line("Tổng kết trước 23:59. Quá giờ thì tổng kết bù và thêm 1 lỗi.")
        }
        Chapter("Ăn", Icon.MEAL) {
            Line("5 lần ăn mỗi ngày. Bữa chính đạt khi ăn từ 80% mục tiêu của bữa, gần đạt từ 60%.")
            Line("Cả ngày đủ calo khi ăn từ 80% mục tiêu ngày. Thiếu là 1 lỗi.")
            Table(listOf("Bữa", "Tuần 1", "Tuần 2", "Tuần 3"), listOf(KcalLevel.WEEK1, KcalLevel.WEEK2, KcalLevel.WEEK3).let { w ->
                listOf(
                    listOf("Sáng") + w.map { "${it.sang}" }, listOf("Trưa") + w.map { "${it.trua}" }, listOf("Phụ 1") + w.map { "${it.phu1}" },
                    listOf("Tối") + w.map { "${it.toi}" }, listOf("Phụ 2") + w.map { "${it.phu2}" }, listOf("Cả ngày") + w.map { it.total.grouped() },
                )
            })
            Line("Cân sáng Chủ nhật để chỉnh mức ăn tuần sau: tăng dưới 0,2 kg thì cộng 200 calo mỗi ngày, tăng 0,2–0,7 kg thì theo bảng, tăng trên 0,7 kg thì giữ mức cũ.")
            Line("Số calo ước lượng có thể lệch 20–30%.")
        }
        Chapter("Học", Icon.BOOK) {
            Line("Từ lúc bắt đầu tới lúc nộp phải đủ ${Rules.MIN_STUDY_MINUTES} phút. Nộp sớm lần đầu thì nhắc, nộp sớm lần hai là khai gian.")
            Line("Toán và lập trình: Hệ thống giao bài và chấm đúng sai, không chỉ chỗ sai, không đưa đáp số. Muốn gợi ý thì dùng Thẻ gợi ý bài.")
            Line("Làm sai không bị phạt. Đúng từ 80% số bài thì được thêm ${Rules.XP_STUDY_RIGHT} XP.")
            Line("Có bài trên lớp sắp nộp thì được học môn đó thay môn chính.")
        }
        Chapter("Vận động", Icon.BARBELL) {
            Line("Ngày có buổi tập thì camera đếm đủ mọi bài mới đạt, không ghi tay. Ngày trống thì vận động bất kỳ từ ${Rules.MOVE_MINUTES} phút là đạt, cộng dồn trong ngày được.")
            Line("Tuần 1 bắt đầu từ Ngày 1 của hệ thống, thứ nào thì tập buổi của thứ đó:")
            Table(listOf("Thứ") + Stage.entries.map { it.label }, DayOfWeek.entries.map { dow -> listOf(dow.shortVietnamese()) + Stage.entries.map { CamPlan.WEEK.getValue(it)[dow]?.label ?: if (dow == DayOfWeek.SUNDAY) "đi bộ" else "–" } })
            Line("Số hiệp × số cái. Làm từ dễ đến khó, nghỉ ${CamPlan.REST.first}–${CamPlan.REST.last} giây giữa hiệp:")
            Table(listOf("Bài") + Stage.entries.map { it.label }, CamDrill.entries.map { drill -> listOf(drill.label) + drill.goals.map { it?.short ?: "–" } }, first = 0.37f)
            Line("Thế nào là 1 cái, góc tính bằng độ:")
            Table(listOf("Bài", "Tính 1 cái"), CamDrill.entries.map { listOf(it.label, if (it.timed) "${it.joint} từ ${it.open}° thì đồng hồ chạy" else "${it.openText.replaceFirstChar(Char::uppercase)}, tới ${it.deepText}, rồi về lại") }, first = 0.3f)
            Line("Máy đo lệch vài độ nên mỗi mức được nới ${CamPlan.GIVE}°. Hít đất quay từ trước mặt nên không xét được lưng thẳng hay võng, tự giữ người thẳng.")
            Line("Mỗi giai đoạn ${CamPlan.STAGE_WEEKS} tuần. Đủ từ ${CamPlan.PASS_PERCENT}% số buổi thì lên giai đoạn sau, chưa đủ thì tập thêm 1 tuần rồi xét lại.")
            Line("Ốm, đau, chóng mặt thì buổi tập dời sang ngày trống kế tiếp, không tính lỗi. Sau ${clockText(Rules.PHYSICAL_LATEST)} không tập nữa.")
            Line("Thoát giữa chừng thì số đã đếm giữ tới hết ngày. Hình từ camera chỉ xử lý trong máy, không lưu, không gửi đi đâu. Đếm bằng camera cần Android 9 trở lên, máy cũ hơn thì ghi tay.")
            Line("Chóng mặt, tim đập nhanh, khó thở thì dừng ngay và đi khám.")
        }
        Chapter("Điểm XP và chỉ số", Icon.STAR) {
            Table(
                listOf("Việc", "XP"),
                listOf(
                    listOf("Bữa chính đạt", "+${Rules.XP_MEAL_OK}"), listOf("Bữa chính gần đạt, bữa phụ", "+${Rules.XP_MEAL_NEAR}"),
                    listOf("Học chính, học nhẹ", "+${Rules.XP_STUDY}"), listOf("Đúng từ 80% số bài", "+${Rules.XP_STUDY_RIGHT}"),
                    listOf("Tiếng Anh", "+${Rules.XP_ENGLISH}"), listOf("Môn phụ", "+${Rules.XP_SIDE}"),
                    listOf("Buổi tập", "+20"), listOf("Vận động khác", "+10"), listOf("Đúng giờ, mỗi việc", "+${Rules.XP_ON_TIME}"),
                    listOf("Trả lời câu hỏi nhanh", "+${Rules.XP_QUICK}"), listOf("Ngày hoàn hảo", "+${Rules.XP_PERFECT}"),
                    listOf("Cân tăng 0,2–0,7 kg một tuần", "+${Rules.XP_WEIGHT}"), listOf("Khai gian", "${Rules.XP_FAKE}"), listOf("Mỗi hình phạt vượt trần", "${Rules.XP_OVER_CAP}"),
                ),
            )
            Line("Thể lực tăng khi ăn đủ và vận động. Trí tuệ tăng khi học, thêm thưởng chuỗi bài đúng. Kỷ luật +1 mỗi ngày hoàn hảo.")
            Table(listOf("Cấp bậc", "Từ cấp", "Từ XP"), Rank.entries.map { listOf(it.letter, "${it.fromLevel}", xpForLevel(it.fromLevel).grouped()) })
        }
        Chapter("Hình phạt", Icon.CARD) {
            Line("Ngày có lỗi thì rút số hình phạt bằng số lỗi, cộng số ngày có lỗi liên tiếp trước đó (tối đa 3). Ngày không lỗi thì không rút.")
            Line("Rút theo phút M lúc tổng kết: hình phạt thứ i có số (M + 7 × i) chia 10 lấy dư, cộng 1, bắt đầu từ i = 0. Bị trùng hoặc bị cấm thì lấy số kế tiếp.")
            Table(listOf("Số", "Hình phạt"), PenaltyCard.entries.map { listOf("${it.number}", it.text(1).replaceFirstChar(Char::uppercase)) }, first = 0.16f)
            Line("Hình phạt và Vùng trừng phạt mở bằng phím Phạt ở góc phải khung nhiệm vụ. Hạn làm là 23:59 hôm sau. Quá hạn thành nợ và nhân đôi mỗi ngày, nhưng không vượt trần một ngày.")
            Line("Trần mỗi ngày: ${PenaltyLoad.CAP_SETS} hiệp, ${PenaltyLoad.CAP_SCREEN_HOURS} giờ cắt màn hình, ${PenaltyLoad.CAP_STUDY_MINUTES} phút hoặc ${PenaltyLoad.CAP_STUDY_PROBLEMS} bài học thêm. Phần vượt trần đổi thành ${Rules.XP_OVER_CAP} XP.")
            Line("Hình phạt thể lực chỉ làm sau bữa ăn 1–3 giờ và trước ${clockText(Rules.PHYSICAL_LATEST)}. Hôm thiếu năng lượng, ốm hay đau khớp thì không rút loại này.")
            Line("Vùng trừng phạt mở khi một ngày có từ 4 lỗi, có khai gian, hoặc 3 ngày lỗi liên tiếp. Xong mọi hình phạt và 30 phút học bù mới được giải trí.")
            Line("Một ngày hoàn hảo xóa 1 hình phạt nợ cũ nhất.")
        }
        Chapter("Vật phẩm", Icon.BAG) {
            Item.entries.forEach { Line("${it.label}: ${it.use.replaceFirstChar(Char::lowercase)}") }
            Line("Mỗi lần lên cấp được chọn 1 thẻ (trừ Thẻ miễn phạt). Ngày hoàn hảo được quay 1 lần:")
            Table(
                listOf("Số quay", "Kết quả"),
                listOf(listOf("00–29", "Ô trống"), listOf("30–49", "Thẻ chờ đợi"), listOf("50–67", "Thẻ gợi ý bài"), listOf("68–81", "Thẻ hoãn"), listOf("82–93", "Thẻ thử thách"), listOf("94–99", "Thẻ miễn phạt")),
            )
        }
        Chapter("Thử thách", Icon.BOLT) {
            Line("Mỗi ngày tối đa 1 thẻ. Ải 1 có 3 thử thách, ải 4 có 6. Mỗi thử thách đạt được 5, 10, 20, rồi 40 XP theo ải.")
            Line("Hết giờ thì dừng, phần đã làm vẫn tính. Không qua cũng không bị phạt.")
            Table(listOf("Loại", "Quỹ giờ"), ChallengeType.entries.map { listOf(it.label, "${it.minutes} phút") })
        }
        Chapter("Trang bị", Icon.SHIELD) {
            Line("Mỗi lần lên hạng mở một món trang bị. Mặc vào ô trang bị trong túi thì có hiệu ứng: hiệu ứng tốt cộng chỉ số, hiệu ứng xấu trừ chỉ số. Bấm nút Hiệu ứng trong túi để xem.")
            Line("Hiệu ứng chỉ đổi chỉ số hiện trên túi, không đổi luật, không giảm phạt.")
            Table(listOf("Trang bị", "Từ hạng", "Tổng"), Gear.entries.map { listOf(it.label, it.rank.letter, "${it.bonus.strength}/${it.bonus.wisdom}/${it.bonus.discipline}") })
            Line("Ba số ở cột cuối là Thể lực, Trí tuệ, Kỷ luật.")
        }
        Chapter("Lỗi nặng và reset", Icon.WARN) {
            Line("App không bao giờ tự reset. Lúc tổng kết mà có một trong bốn lỗi nặng thì mở Vùng trừng phạt:")
            Line("1. XP bị trừ về 0.")
            Line("2. Nợ phạt của một loại chạm trần.")
            Line("3. Có bữa chính không ăn.")
            Line("4. Cả ngày không học chính, mà không hoãn, không có bài sắp nộp, không ốm.")
            Line("Muốn về Ngày 1 thì bấm Reset trong Cài đặt. Mất XP, cấp, chỉ số, vật phẩm, trang bị, hình phạt. Lịch tập về tuần 1. Giữ hồ sơ, mức ăn, cân nặng, món quen, lịch, bạn bè.")
        }
        Chapter("Bảng xếp hạng", Icon.BOARD) {
            Line("8 người chơi ảo sống ở nhiều múi giờ, mỗi người có lịch học và tính cách riêng.")
            Line("Mỗi ngày chia 8 ca, mỗi ca 3 giờ. Hệ thống đọc bảng số ngẫu nhiên để biết ca đó họ học thế nào, rồi cộng hoặc trừ điểm.")
            Line("Điểm được tính khi mở hệ thống đầu ngày, khi tổng kết và khi mở bảng xếp hạng.")
            Line("Bạn bè ở máy khác cũng đứng trong bảng, theo điểm trong tin nhắn gửi ID gần nhất của họ.")
        }
        Chapter("An toàn", Icon.SHIELD) {
            Line("Không bao giờ phạt bằng nhịn ăn, thức khuya, dậy sớm hơn, gây đau hay tiền bạc.")
            Line("Ốm thì chỉ cần ăn (mục tiêu còn 80%) và nghỉ. Ốm quá 2 ngày thì đi khám.")
            Line("Đếm calo làm căng thẳng thì bật \"Không đếm calo\" trong Cài đặt.")
        }
    }
}

@Composable
private fun Chapter(title: String, icon: Icon, start: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    var open by remember { mutableStateOf(start) }
    Plate {
        TapRow({ open = !open }) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Glyph(icon, if (open) Ink.Gold else Ink.Soft, 24.dp)
                Spacer(Modifier.width(13.dp))
                Label(title, Type.Head, if (open) Ink.Gold else Ink.Bright, Modifier.weight(1f), maxLines = 2)
                Glyph(if (open) Icon.MINUS else Icon.PLUS, Ink.Faint, 18.dp)
            }
        }
        if (open) {
            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(9.dp), content = content)
        }
    }
}

@Composable
private fun Line(text: String) = Txt(text, Type.Body)

/** Bảng nhỏ: cột đầu rộng hơn, các cột sau canh đều. */
@Composable
private fun Table(head: List<String>, rows: List<List<String>>, first: Float = 0f) {
    Column(Modifier.padding(vertical = 2.dp)) {
        (listOf(head) + rows).forEachIndexed { i, row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp)) {
                row.forEachIndexed { k, cell ->
                    val share = if (first > 0f) (if (k == 0) first else (1f - first) / (row.size - 1)) else if (k == 0) (if (head.size == 2) 2.4f else 1.4f) else 1f
                    Txt(cell, if (i == 0) Type.SmallStrong else if (k == 0) Type.Body else Type.Strong, if (i == 0) Ink.Soft else Ink.Text, Modifier.weight(share))
                }
            }
            if (i < rows.size) InkLine()
        }
    }
}
