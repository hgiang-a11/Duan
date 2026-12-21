package vn.hethong.app.data

import java.time.DayOfWeek
import java.time.LocalDate

data class SchoolClass(val timeRange: String, val name: String, val note: String = "")

data class DayTemplate(
    val wake: String,
    val commuteNote: String,
    val sleep: String,
    val mainSubject: String,
    val mainStudyStartMin: Int,
    val mainStudyEndMin: Int,
    val sideStudyStartMin: Int?,
    val sideStudyEndMin: Int?,
    val workoutSuggestion: String,
    val workoutRoutineCode: String, // "A", "B", "C", ""
    val workoutStartMin: Int,
    val workoutEndMin: Int,
    val eodMin: Int,
    val isLightStudy: Boolean = false,
    val hasEnglish: Boolean = true,
    val isSideEligible: Boolean = false,
    val timelineSummary: List<Pair<String, String>>
)

data class ExerciseDef(val name: String, val minReps: Int, val maxReps: Int, val unit: String, val tip: String)

data class PracticeProblem(
    val subject: String,
    val topic: String,
    val prompt: String,
    val hint1: String,
    val hint2: String
)

data class BotProfile(
    val id: Int,
    val name: String,
    val age: Int,
    val city: String,
    val country: String,
    val offsetHoursFromVn: Int,
    val offsetLabel: String,
    val role: String,
    val bio: String,
    val traitName: String,
    val traitDesc: String,
    val baseB: Int,
    val startXp: Int,
    val shiftsText: String,
    val eventNames: List<String>,
    val eventFuncs: List<String>,
    val eventDays: List<Int>
)

object ScheduleCatalog {

    val SCHOOL_CLASSES: Map<DayOfWeek, List<SchoolClass>> = mapOf(
        DayOfWeek.MONDAY to listOf(
            SchoolClass("07:00–10:35", "Triết học Mác-Lênin", "PTIT Thủ Đức"),
            SchoolClass("13:00–16:35", "Nhập môn Công nghệ số và Ứng dụng AI", "PTIT Thủ Đức"),
            SchoolClass("18:00–21:35", "Tiếng Anh bổ trợ", "Học trực tuyến ở nhà")
        ),
        DayOfWeek.TUESDAY to listOf(
            SchoolClass("07:00–10:35", "Nhập môn Đa phương tiện", "PTIT Thủ Đức"),
            SchoolClass("18:00–21:35", "Tiếng Anh bổ trợ", "Học trực tuyến ở nhà")
        ),
        DayOfWeek.WEDNESDAY to listOf(
            SchoolClass("13:00–16:35", "Toán cao cấp 1", "PTIT Thủ Đức")
        ),
        DayOfWeek.THURSDAY to listOf(
            SchoolClass("07:00–10:35", "Giáo dục thể chất", "Khi có buổi theo lịch trường"),
            SchoolClass("13:00–16:35", "Cơ sở tạo hình", "PTIT Thủ Đức")
        ),
        DayOfWeek.FRIDAY to emptyList(),
        DayOfWeek.SATURDAY to emptyList(),
        DayOfWeek.SUNDAY to emptyList()
    )

    fun dayTemplateFor(dayOfWeek: DayOfWeek): DayTemplate = when (dayOfWeek) {
        DayOfWeek.MONDAY -> DayTemplate(
            wake = "05:15",
            commuteNote = "6:00 đi · về ~17:45",
            sleep = "22:45",
            mainSubject = "Triết",
            mainStudyStartMin = 11 * 60 + 30,
            mainStudyEndMin = 12 * 60 + 30,
            sideStudyStartMin = null,
            sideStudyEndMin = null,
            workoutSuggestion = "Đi bộ nhẹ 10–15'",
            workoutRoutineCode = "",
            workoutStartMin = 10 * 60 + 40,
            workoutEndMin = 10 * 60 + 55,
            eodMin = 22 * 60,
            hasEnglish = true,
            isSideEligible = false,
            timelineSummary = listOf(
                "05:15" to "Dậy",
                "06:00" to "Đi học · Ăn sáng 6:00–7:00",
                "07:00–10:35" to "Lớp Triết học Mác-Lênin",
                "10:40" to "Vận động: đi bộ nhẹ 10–15'",
                "11:00" to "Ăn trưa (ở trường)",
                "11:30–12:30" to "Học chính: Triết 45' + Tiếng Anh 15' (thư viện)",
                "12:30" to "Phụ 1 (ở trường)",
                "13:00–16:35" to "Lớp Công nghệ số và AI · về ~17:45",
                "18:00–21:35" to "Lớp Tiếng Anh online · Ăn tối & Phụ 2",
                "22:00" to "Check cuối ngày · Ngủ 22:45"
            )
        )
        DayOfWeek.TUESDAY -> DayTemplate(
            wake = "05:15",
            commuteNote = "6:00 đi · về ~11:20",
            sleep = "22:45",
            mainSubject = "Toán",
            mainStudyStartMin = 13 * 60 + 30,
            mainStudyEndMin = 14 * 60 + 30,
            sideStudyStartMin = null,
            sideStudyEndMin = null,
            workoutSuggestion = "Tập A – Đẩy",
            workoutRoutineCode = "A",
            workoutStartMin = 14 * 60 + 30,
            workoutEndMin = 15 * 60 + 10,
            eodMin = 22 * 60,
            hasEnglish = true,
            isSideEligible = false,
            timelineSummary = listOf(
                "05:15" to "Dậy",
                "06:00" to "Đi học · Ăn sáng 6:00–7:00",
                "07:00–10:35" to "Lớp Đa phương tiện · về ~11:20",
                "11:30" to "Ăn trưa · 12:15–13:00 ngủ trưa",
                "13:00" to "Phụ 1",
                "13:30–14:30" to "Học chính: Toán 45' + Tiếng Anh 15'",
                "14:30–15:10" to "Vận động: Tập A – Đẩy",
                "18:00–21:35" to "Lớp Tiếng Anh online · Ăn tối & Phụ 2",
                "22:00" to "Check cuối ngày · Ngủ 22:45"
            )
        )
        DayOfWeek.WEDNESDAY -> DayTemplate(
            wake = "06:45",
            commuteNote = "12:00 đi · về ~17:45",
            sleep = "22:30",
            mainSubject = "Vẽ",
            mainStudyStartMin = 8 * 60,
            mainStudyEndMin = 9 * 60,
            sideStudyStartMin = 9 * 60 + 15,
            sideStudyEndMin = 9 * 60 + 45,
            workoutSuggestion = "Tập B – Kéo",
            workoutRoutineCode = "B",
            workoutStartMin = 10 * 60,
            workoutEndMin = 10 * 60 + 40,
            eodMin = 22 * 60,
            hasEnglish = true,
            isSideEligible = true,
            timelineSummary = listOf(
                "06:45" to "Dậy · Ăn sáng ngay (trước 7:30 đúng giờ)",
                "08:00–09:00" to "Học chính: Vẽ 45' + Tiếng Anh 15'",
                "09:15–09:45" to "Môn phụ (từ Ngày 8)",
                "10:00–10:40" to "Vận động: Tập B – Kéo",
                "11:00" to "Ăn trưa · 12:00 đi học",
                "12:45" to "Phụ 1 (ở trường)",
                "13:00–16:35" to "Lớp Toán cao cấp 1 · về ~17:45",
                "18:00–19:00" to "Ăn tối · tối rảnh",
                "19:00–21:00" to "Phụ 2",
                "22:00" to "Check cuối ngày · Ngủ 22:30"
            )
        )
        DayOfWeek.THURSDAY -> DayTemplate(
            wake = "05:15",
            commuteNote = "6:00 đi · về ~17:45",
            sleep = "23:00",
            mainSubject = "Toán",
            mainStudyStartMin = 11 * 60 + 30,
            mainStudyEndMin = 12 * 60 + 30,
            sideStudyStartMin = null,
            sideStudyEndMin = null,
            workoutSuggestion = "Thể dục ở trường 7:00 (nếu có buổi)",
            workoutRoutineCode = "",
            workoutStartMin = 7 * 60,
            workoutEndMin = 10 * 60 + 35,
            eodMin = 22 * 60,
            hasEnglish = true,
            isSideEligible = false,
            timelineSummary = listOf(
                "05:15" to "Dậy",
                "06:00" to "Đi học · Ăn sáng 6:00–7:00",
                "07:00–10:35" to "Giáo dục thể chất (nếu có buổi) = Vận động",
                "11:00" to "Ăn trưa (ở trường)",
                "11:30–12:30" to "Học chính: Toán 45' + Tiếng Anh 15' (thư viện)",
                "12:30" to "Phụ 1 (ở trường)",
                "13:00–16:35" to "Lớp Cơ sở tạo hình · về ~17:45",
                "18:00–19:00" to "Ăn tối · tối rảnh",
                "19:00–21:00" to "Phụ 2",
                "22:00" to "Check cuối ngày · Ngủ 23:00"
            )
        )
        DayOfWeek.FRIDAY -> DayTemplate(
            wake = "07:00",
            commuteNote = "Không có lớp",
            sleep = "23:00",
            mainSubject = "Vẽ",
            mainStudyStartMin = 8 * 60 + 30,
            mainStudyEndMin = 9 * 60 + 30,
            sideStudyStartMin = 9 * 60 + 45,
            sideStudyEndMin = 10 * 60 + 15,
            workoutSuggestion = "Tập C – Chân",
            workoutRoutineCode = "C",
            workoutStartMin = 10 * 60 + 30,
            workoutEndMin = 11 * 60 + 10,
            eodMin = 22 * 60,
            hasEnglish = true,
            isSideEligible = true,
            timelineSummary = listOf(
                "07:00" to "Dậy · Ăn sáng ngay (trước 7:30 đúng giờ)",
                "08:30–09:30" to "Học chính: Vẽ 45' + Tiếng Anh 15'",
                "09:45–10:15" to "Môn phụ (từ Ngày 8)",
                "10:30–11:10" to "Vận động: Tập C – Chân",
                "11:15" to "Ăn trưa · chiều dự án lớp / nghỉ",
                "13:00" to "Phụ 1",
                "18:00–19:00" to "Ăn tối · 19:00–21:00 Phụ 2",
                "22:00" to "Check cuối ngày · Ngủ 23:00"
            )
        )
        DayOfWeek.SATURDAY -> DayTemplate(
            wake = "07:00",
            commuteNote = "Không có lớp",
            sleep = "23:00",
            mainSubject = "Triết",
            mainStudyStartMin = 9 * 60,
            mainStudyEndMin = 10 * 60,
            sideStudyStartMin = 10 * 60 + 15,
            sideStudyEndMin = 10 * 60 + 45,
            workoutSuggestion = "Giãn cơ + đi bộ nhẹ 10–15'",
            workoutRoutineCode = "",
            workoutStartMin = 8 * 60 + 15,
            workoutEndMin = 8 * 60 + 30,
            eodMin = 22 * 60,
            hasEnglish = true,
            isSideEligible = true,
            timelineSummary = listOf(
                "07:00" to "Dậy · Ăn sáng ngay (trước 7:30 đúng giờ)",
                "08:15" to "Vận động: giãn cơ + đi bộ nhẹ 10–15'",
                "09:00–10:00" to "Học chính: Triết 45' + Tiếng Anh 15'",
                "10:15–10:45" to "Môn phụ (từ Ngày 8)",
                "11:00–12:00" to "Ăn trưa · chiều dự án lớp / nghỉ",
                "12:00–14:00" to "Phụ 1",
                "18:00–19:00" to "Ăn tối · 19:00–21:00 Phụ 2",
                "22:00" to "Check cuối ngày · Ngủ 23:00"
            )
        )
        DayOfWeek.SUNDAY -> DayTemplate(
            wake = "07:00",
            commuteNote = "Ngày nhẹ, không ngắt nhịp",
            sleep = "22:00",
            mainSubject = "Vẽ nhẹ 30'",
            mainStudyStartMin = 9 * 60,
            mainStudyEndMin = 9 * 60 + 30,
            sideStudyStartMin = null,
            sideStudyEndMin = null,
            workoutSuggestion = "Đi bộ chậm + giãn cơ 10'",
            workoutRoutineCode = "",
            workoutStartMin = 8 * 60 + 45,
            workoutEndMin = 8 * 60 + 55,
            eodMin = 21 * 60 + 30,
            isLightStudy = true,
            hasEnglish = false,
            isSideEligible = false,
            timelineSummary = listOf(
                "07:00" to "Dậy · Cân (sau vệ sinh, trước ăn) · Ăn sáng",
                "08:45" to "Vận động: đi bộ chậm + giãn cơ 10'",
                "09:00–09:30" to "Học nhẹ: Vẽ 30' (không cần Tiếng Anh)",
                "11:00–12:00" to "Ăn trưa · 12:00–14:00 Phụ 1",
                "18:00–19:00" to "Ăn tối · 19:00–21:00 Phụ 2",
                "21:30" to "Check cuối ngày + Báo cáo tuần · Ngủ 22:00"
            )
        )
    }

    /** Base calorie targets per week (mục 7.1) */
    fun baseMealTargetsForWeek(week: Int): Map<MealType, Int> = when (week.coerceIn(1, 3)) {
        1 -> mapOf(
            MealType.SANG to 450,
            MealType.TRUA to 600,
            MealType.PHU_1 to 250,
            MealType.TOI to 550,
            MealType.PHU_2 to 150
        )
        2 -> mapOf(
            MealType.SANG to 500,
            MealType.TRUA to 650,
            MealType.PHU_1 to 300,
            MealType.TOI to 600,
            MealType.PHU_2 to 200
        )
        else -> mapOf(
            MealType.SANG to 550,
            MealType.TRUA to 700,
            MealType.PHU_1 to 350,
            MealType.TOI to 650,
            MealType.PHU_2 to 250
        )
    }

    val DEFAULT_FAMILIAR_FOODS: List<FamiliarFood> = listOf(
        FamiliarFood("Cơm trắng (xin thêm 1 chén)", 200, "1 chén", false),
        FamiliarFood("Trứng gà", 85, "1 quả", true),
        FamiliarFood("Sữa tươi 180 ml", 130, "1 hộp", true),
        FamiliarFood("Chuối", 100, "1 quả", false),
        FamiliarFood("Bánh mì ổ không nhân", 275, "1 ổ", false),
        FamiliarFood("Bánh mì trứng/thịt", 450, "1 ổ", true),
        FamiliarFood("Xôi gói vừa", 475, "1 gói", false),
        FamiliarFood("Đậu phộng rang (30g)", 170, "1 nắm", true),
        FamiliarFood("Bơ đậu phộng", 95, "1 muỗng canh", true),
        FamiliarFood("Khoai lang củ vừa", 175, "1 củ", false),
        FamiliarFood("Sữa đậu nành có đường", 135, "1 ly", true),
        FamiliarFood("Cơm tấm sườn + trứng", 720, "1 đĩa", true)
    )

    val WORKOUT_ROUTINES: Map<String, Pair<String, List<ExerciseDef>>> = mapOf(
        "A" to ("A — Đẩy: ngực, vai, tay sau" to listOf(
            ExerciseDef("Hít đất", 8, 12, "lần", "Chống tay bàn/giường → 3×12 xuống gối → hít đất thường"),
            ExerciseDef("Hít đất chữ V", 6, 10, "lần", "Mông nâng cao, đẩy bằng vai"),
            ExerciseDef("Nhún tay sau với ghế", 8, 12, "lần", "Co chân cho dễ, hạ vai có kiểm soát"),
            ExerciseDef("Đẩy balo qua đầu", 10, 12, "lần", "Balo 3–5 kg, siết bụng giữ lưng thẳng"),
            ExerciseDef("Plank", 20, 40, "giây", "Giữ thẳng người trên khuỷu tay")
        )),
        "B" to ("B — Kéo: lưng, tay trước, bụng" to listOf(
            ExerciseDef("Kéo balo cúi người", 10, 12, "lần", "Lưng thẳng, kéo khuỷu tay sát sườn"),
            ExerciseDef("Kéo người dưới gầm bàn / từng tay", 10, 12, "lần/bên", "Chỉ dùng gầm bàn thật chắc; an toàn nhất kéo balo từng tay"),
            ExerciseDef("Siêu nhân", 10, 12, "lần", "Nằm sấp, nâng tay chân, giữ 2 giây"),
            ExerciseDef("Cuốn tay (balo/chai nước)", 10, 12, "lần", "Cố định khuỷu tay"),
            ExerciseDef("Bọ chết", 8, 10, "lần/bên", "Nằm ngửa, ép lưng dưới xuống sàn, duỗi tay chân đối bên")
        )),
        "C" to ("C — Chân, mông, bụng dưới" to listOf(
            ExerciseDef("Squat", 12, 15, "lần", "Ngồi xuống đứng lên; tuần 2–3 đeo balo"),
            ExerciseDef("Chùng chân tại chỗ", 8, 10, "lần/chân", "Gối trước vuông góc, thân thẳng"),
            ExerciseDef("Nâng hông nằm ngửa", 12, 15, "lần", "Siết mông 1 giây ở đỉnh"),
            ExerciseDef("Bước lên ghế chắc chắn", 8, 10, "lần/chân", "Kiểm tra ghế thật vững trước khi bước"),
            ExerciseDef("Nhón gót", 15, 20, "lần", "Lên hết biên độ, hạ chậm"),
            ExerciseDef("Nâng chân nằm ngửa", 8, 12, "lần", "Không để lưng dưới võng lên")
        ))
    )

    val WARMUP_ITEMS: List<String> = listOf(
        "Xoay cổ, vai, hông, gối",
        "Đi hoặc chạy nhẹ tại chỗ 1 phút",
        "10 squat nhẹ",
        "10 vòng tay"
    )

    val SAFETY_SIGNS: List<String> = listOf(
        "Chóng mặt hoặc ngất",
        "Tim đập nhanh khi đang nghỉ",
        "Khó thở",
        "Phù chân",
        "Tiêu chảy kéo dài",
        "Cân giảm 2 tuần liên tiếp dù ăn đủ"
    )

    val PENALTY_CARDS: List<PenaltyCardDef> = listOf(
        PenaltyCardDef(1, PenaltyCategory.PHYSICAL, "Thể lực: 1 hiệp 10 cái hít đất (kiểu đang tập)", 10, "cái hít đất"),
        PenaltyCardDef(2, PenaltyCategory.PHYSICAL, "Thể lực: 1 hiệp 15 cái squat", 15, "cái squat"),
        PenaltyCardDef(3, PenaltyCategory.PHYSICAL, "Thể lực: plank 3 lần × 30 giây", 90, "giây plank (3×30s)"),
        PenaltyCardDef(4, PenaltyCategory.STUDY, "Học: giải thêm 3 bài (Toán hoặc lập trình)", 3, "bài"),
        PenaltyCardDef(5, PenaltyCategory.STUDY, "Học: viết tóm tắt 1 trang môn bị lỡ, gửi ảnh", 1, "trang tóm tắt"),
        PenaltyCardDef(6, PenaltyCategory.STUDY, "Học: học bù 20 phút môn bị lỡ (bắt đầu–xong)", 20, "phút học bù"),
        PenaltyCardDef(7, PenaltyCategory.SCREEN, "Màn hình: cắt mạng xã hội 1 giờ", 1, "giờ cắt MXH"),
        PenaltyCardDef(8, PenaltyCategory.SCREEN, "Màn hình: không game, phim, video giải trí 1 giờ", 1, "giờ không giải trí"),
        PenaltyCardDef(9, PenaltyCategory.DISCIPLINE, "Kỷ luật: dọn bàn học + sắp xếp thư mục 15 phút", 15, "phút dọn dẹp"),
        PenaltyCardDef(10, PenaltyCategory.DISCIPLINE, "Kỷ luật: viết 3 dòng \"vì sao lỡ – lần sau sửa thế nào\"", 3, "dòng tự kiểm")
    )

    fun penaltyCard(num: Int): PenaltyCardDef =
        PENALTY_CARDS.firstOrNull { it.number == num } ?: PENALTY_CARDS.first()

    val CHALLENGE_TYPES: List<Pair<String, Int>> = listOf(
        "Toán" to 30,
        "Lập trình" to 40,
        "Thể lực" to 15,
        "Tiếng Anh" to 20,
        "Triết" to 20,
        "Vẽ nhanh" to 30,
        "Gõ phím" to 10
    )

    val CHALLENGE_RULES_TEXT: Map<String, String> = mapOf(
        "Toán" to "30' · 1 bước → nhiều bước → trộn chương → biến đổi khéo (giới hạn, đạo hàm, tích phân, đại số)",
        "Lập trình" to "40' · in/rẽ nhánh/vòng lặp → mảng/chuỗi → hàm/đệ quy → thuật toán nhỏ",
        "Thể lực" to "15' · tối đa 3 ải · 3 bài nhẹ × 1 hiệp → tăng bài & thêm 2–3 lần (tuân thủ an toàn!)",
        "Tiếng Anh" to "20' · dịch từ vựng → ngữ pháp → dịch câu → viết đoạn 5 câu",
        "Triết" to "20' · nêu khái niệm → so sánh, giải thích → vận dụng đời sống",
        "Vẽ nhanh" to "30' · khối phối cảnh 1 điểm → 2 điểm → bố cục nhỏ có sáng tối",
        "Gõ phím" to "10' · đạt tốc độ nền → nền +3 → +6 → +9 từ/phút (chính xác ≥95%)"
    )

    val PRACTICE_PROBLEMS: List<PracticeProblem> = listOf(
        PracticeProblem("Toán", "Giới hạn", "Tính lim(x→2) (x² − 4) / (x − 2)", "Phân tích tử số theo hằng đẳng thức hiệu hai bình phương.", "Rút gọn (x − 2) rồi thay x = 2 vào biểu thức còn lại."),
        PracticeProblem("Toán", "Đạo hàm", "Tính đạo hàm y = 3x⁴ − 5x² + 7x − 1", "Áp dụng công thức (xⁿ)' = n·xⁿ⁻¹ cho từng hạng tử.", "Nhân hệ số với số mũ và giảm số mũ đi 1; đạo hàm hằng số = 0."),
        PracticeProblem("Toán", "Đạo hàm hợp", "Tính đạo hàm y = (2x + 1)⁵", "Dùng quy tắc hàm hợp (uⁿ)' = n·uⁿ⁻¹·u'.", "Đặt u = 2x + 1, tính u' rồi nhân vào."),
        PracticeProblem("Toán", "Tích phân", "Tính ∫(0→2) (3x² + 2x) dx", "Tìm nguyên hàm của từng hạng tử bằng công thức ∫xⁿ dx = xⁿ⁺¹/(n+1).", "Thay cận trên trừ cận dưới theo định lý Newton–Leibniz."),
        PracticeProblem("Toán", "Đại số tuyến tính", "Tính định thức ma trận 2×2: [[3, 2], [1, 4]]", "Công thức định thức 2×2: a·d − b·c.", "Nhân đường chéo chính rồi trừ tích đường chéo phụ."),
        PracticeProblem("Lập trình", "Vòng lặp", "In tổng các số chẵn từ 1 đến n (n nhập từ bàn phím).", "Dùng vòng lặp for từ 1 đến n và kiểm tra điều kiện chia hết cho 2.", "Khởi tạo sum = 0; nếu i % 2 == 0 thì sum += i; in sum."),
        PracticeProblem("Lập trình", "Mảng", "Tìm giá trị lớn nhất và vị trí đầu tiên của nó trong mảng n phần tử.", "Gán maxVal = a[0], maxIdx = 0 trước vòng lặp.", "Duyệt i từ 1 đến n-1; nếu a[i] > maxVal thì cập nhật cả maxVal và maxIdx."),
        PracticeProblem("Lập trình", "Hàm / Đệ quy", "Viết hàm đệ quy tính giai thừa n! với n ≥ 0.", "Xác định điều kiện dừng: n == 0 hoặc n == 1.", "Công thức đệ quy: fact(n) = n * fact(n - 1)."),
        PracticeProblem("Lập trình", "Chuỗi", "Đếm số nguyên âm (a, e, i, o, u) trong một chuỗi không phân biệt hoa thường.", "Chuyển chuỗi về chữ thường trước khi duyệt.", "Dùng biến đếm count; kiểm tra ký tự có nằm trong tập nguyên âm không.")
    )

    val QUICK_QUESTIONS: List<Pair<String, String>> = listOf(
        "Triết" to "Nêu ngắn gọn mối quan hệ giữa vật chất và ý thức trong thực tiễn học tập hôm nay.",
        "Triết" to "Ví dụ một cặp phạm trù nguyên nhân – kết quả từ việc lên kế hoạch hôm nay.",
        "Vẽ" to "Nguồn sáng chính trong bài vẽ hôm nay đặt ở hướng nào và vùng tối nằm ở đâu?",
        "Vẽ" to "Tỉ lệ chiều cao/chiều rộng hoặc đường tầm mắt trong bài vẽ hôm nay có gì cần sửa?",
        "Đồ họa" to "Điểm nhấn thị giác (focal point) trong sản phẩm hôm nay là gì?"
    )

    val BOT_PROFILES: List<BotProfile> = listOf(
        BotProfile(
            id = 1, name = "Ethan Walker", age = 20, city = "Toronto", country = "Canada",
            offsetHoursFromVn = -12, offsetLabel = "chậm 12 giờ",
            role = "Sinh viên kỹ thuật cơ khí năm 2",
            bio = "Dậy 5:30 chạy bộ, học ở thư viện 8h–21h, ngủ 22:30 (giờ Toronto). Kỷ luật như cỗ máy, hơi tự tin quá mức.",
            traitName = "Cỗ máy", traitDesc = "Sau 1 ca không tăng (không thuộc biến cố), ca cày kế tiếp tự động Ổn định.",
            baseB = 30, startXp = 600, shiftsText = "Ca 7, 8, 1, 2, 3 — mọi ngày (18:00–09:00 VN)",
            eventNames = listOf("Deadline đồ án nhóm", "Cúm mùa đông Toronto", "Được nhận thực tập hè"),
            eventFuncs = listOf("Uể oải", "Nghỉ", "Hăng say"),
            eventDays = listOf(2, 2, 1)
        ),
        BotProfile(
            id = 2, name = "Mia Chen", age = 19, city = "Singapore", country = "Singapore",
            offsetHoursFromVn = 1, offsetLabel = "nhanh 1 giờ",
            role = "Sinh viên y năm 1",
            bio = "Dậy 6:00, sáng lên giảng đường, chiều tối học nhóm, ngủ 23:00 (giờ Singapore). Chủ nhật đi chơi gia đình. Cầu toàn: hoặc xuất sắc, hoặc tự trách rồi buông.",
            traitName = "Cầu toàn", traitDesc = "Sau 1 ca không tăng (không thuộc biến cố), ca kế tiếp quay bảng Tự ép (0–6 Bùng nổ · 7–9 Mất động lực).",
            baseB = 35, startXp = 0, shiftsText = "Ca 4, 5, 6, 7 — mọi ngày (09:00–21:00 VN)",
            eventNames = listOf("Sốt", "Ca trực ở bệnh viện", "Tuần kiểm tra"),
            eventFuncs = listOf("Nghỉ", "Uể oải", "Bùng nổ"),
            eventDays = listOf(2, 1, 3) // Mia #3: day 1-2 Bùng nổ, day 3 Nghỉ
        ),
        BotProfile(
            id = 3, name = "Lucas Brandt", age = 22, city = "Munich", country = "Đức",
            offsetHoursFromVn = -6, offsetLabel = "chậm 6 giờ",
            role = "Học nghề lập trình",
            bio = "Cú đêm; chiều học ở công ty, tối code đến 2h sáng, dậy 10h (giờ Munich). Tối T6, T7 đi tiệc hoặc code xuyên đêm.",
            traitName = "Cú đêm", traitDesc = "Sau 1 ca Bùng nổ (kể cả biến cố), ca cày kế tiếp không thuộc biến cố tự động Uể oải (ngủ bù).",
            baseB = 35, startXp = 185, shiftsText = "Ca 8, 1, 2, 3 — mọi ngày (21:00–09:00 VN)",
            eventNames = listOf("Hackathon xuyên đêm", "Laptop hỏng", "Cãi nhau với thầy hướng dẫn"),
            eventFuncs = listOf("Bùng nổ", "Nghỉ", "Sụp đổ"),
            eventDays = listOf(1, 2, 1)
        ),
        BotProfile(
            id = 4, name = "Kevin Tran", age = 18, city = "San Jose", country = "Mỹ",
            offsetHoursFromVn = -15, offsetLabel = "chậm 15 giờ",
            role = "Sinh viên năm nhất khoa học máy tính (gốc Việt)",
            bio = "Sáng trưa học trường, chiều tối làm thêm tiệm trà sữa, khuya về học tiếp (giờ San Jose). Coi Bạn là đối thủ ngang tài nên luôn bám sát.",
            traitName = "Đối thủ song hành", traitDesc = "b tăng theo tuần mùa giải 2 (40→45→55→60). Hàm Đuổi theo: Bạn hơn thì b + (U−x)/10 (tối đa 2,5×b).",
            baseB = 40, startXp = 0, shiftsText = "Ca 1, 2, 5 — mọi ngày (00–06h & 12–15h VN)",
            eventNames = listOf("Tiệm trà sữa thiếu người, tăng ca", "Thức khuya chơi game", "Được 10 điểm bài kiểm tra"),
            eventFuncs = listOf("Uể oải", "Nghỉ", "Bùng nổ"),
            eventDays = listOf(2, 1, 1)
        ),
        BotProfile(
            id = 5, name = "Sofia Rossi", age = 21, city = "Florence", country = "Ý",
            offsetHoursFromVn = -6, offsetLabel = "chậm 6 giờ",
            role = "Sinh viên mỹ thuật",
            bio = "Sáng vẽ ở xưởng, chiều làm thêm quán cà phê, tối học (giờ Florence). Học theo cảm hứng: có hứng cày rất mạnh.",
            traitName = "Cảm hứng", traitDesc = "Sau 1 ca Bùng nổ (trừ khi đang trong Cảm hứng), 3 ca tiếp theo quay bảng Cảm hứng (0–4 Hăng say · 5–7 Bùng nổ · 8–9 Theo đà).",
            baseB = 40, startXp = 0, shiftsText = "Ca 6, 1, 2 — mọi ngày (15–18h & 00–06h VN)",
            eventNames = listOf("Chuẩn bị triển lãm tranh", "Bán được bức tranh đầu tiên", "Bí ý tưởng"),
            eventFuncs = listOf("Uể oải", "Bùng nổ", "Nghỉ"),
            eventDays = listOf(3, 1, 2)
        ),
        BotProfile(
            id = 6, name = "Noah Kim", age = 23, city = "Seattle", country = "Mỹ",
            offsetHoursFromVn = -15, offsetLabel = "chậm 15 giờ",
            role = "Đi làm giờ hành chính, học buổi tối",
            bio = "Làm 9h–17h, học 19h–22h, cuối tuần học cả ngày (giờ Seattle). \"Con rùa\": chậm mà chắc.",
            traitName = "Con rùa", traitDesc = "Bảng thường không có ô trừ điểm; chỉ bị trừ khi gặp biến cố.",
            baseB = 55, startXp = 230, shiftsText = "T3–T7: Ca 4, 5 · CN–T2: Ca 1, 2, 3, 4",
            eventNames = listOf("Tăng ca cuối quý", "Được sếp cho nghỉ phép", "Kiệt sức vì công việc"),
            eventFuncs = listOf("Uể oải", "Bùng nổ", "Mất động lực"),
            eventDays = listOf(3, 1, 1)
        ),
        BotProfile(
            id = 7, name = "Hannah Brooks", age = 19, city = "Manchester", country = "Anh",
            offsetHoursFromVn = -7, offsetLabel = "chậm 7 giờ",
            role = "Sinh viên tâm lý học",
            bio = "Sáng trưa học, chiều bơi, tối đọc sách (giờ Manchester). Xuất phát quá mạnh nên dễ kiệt sức rồi học cách đi chậm mà đều.",
            traitName = "Độ mỏi", traitDesc = "Hăm hở: mỗi ca Hăng say/Bùng nổ/Theo đà +1 mỏi. Chạm 15 → Kiệt sức 16 ca → Cân bằng đến hết mùa (mới có biến cố).",
            baseB = 40, startXp = 0, shiftsText = "Ca 6, 7, 8, 1 — mọi ngày (15:00–03:00 VN)",
            eventNames = listOf("Giải bơi của trường", "Bài luận được thầy khen", "Nhớ nhà"),
            eventFuncs = listOf("Nghỉ", "Bùng nổ", "Uể oải"),
            eventDays = listOf(1, 1, 2)
        ),
        BotProfile(
            id = 8, name = "Daniel Reyes", age = 20, city = "Manila", country = "Philippines",
            offsetHoursFromVn = 1, offsetLabel = "nhanh 1 giờ",
            role = "Sinh viên kinh tế",
            bio = "Sáng học, chiều phụ quán ăn gia đình, tối học tiếp; Chủ nhật đi lễ (giờ Manila). Hay vắng vì việc nhà rồi quay lại cày bù rất mạnh.",
            traitName = "Người trở lại", traitDesc = "Càng nhiều ca liền không tăng (n), Cày bù càng mạnh: 50 + 10×n (tối đa +150).",
            baseB = 50, startXp = 0, shiftsText = "T2–T7: Ca 3, 4, 7 · CN: Ca 4, 7",
            eventNames = listOf("Bão ở Manila, mất điện", "Về quê dự đám cưới anh họ", "Thắng cuộc thi ý tưởng kinh doanh"),
            eventFuncs = listOf("Nghỉ", "Nghỉ", "Bùng nổ"),
            eventDays = listOf(2, 3, 1)
        )
    )

    fun botProfile(id: Int): BotProfile = BOT_PROFILES.first { it.id == id }

    /** Kevin's b curve based on Season 2 date (bangxephang.txt mục 6 #4) */
    fun kevinBaseB(date: LocalDate): Int = when {
        date < LocalDate.of(2026, 12, 5) -> 40
        date < LocalDate.of(2026, 12, 12) -> 45
        date < LocalDate.of(2026, 12, 19) -> 55
        else -> 60
    }

    /** Scheduled shifts for a bot on a specific VN date (bangxephang.txt mục 1) */
    fun isBotScheduled(botId: Int, vnDate: LocalDate, shift: Int): Boolean {
        val dow = vnDate.dayOfWeek
        return when (botId) {
            1 -> shift in listOf(7, 8, 1, 2, 3)
            2 -> shift in listOf(4, 5, 6, 7)
            3 -> shift in listOf(8, 1, 2, 3)
            4 -> shift in listOf(1, 2, 5)
            5 -> shift in listOf(6, 1, 2)
            6 -> {
                if (dow == DayOfWeek.SUNDAY || dow == DayOfWeek.MONDAY) shift in listOf(1, 2, 3, 4)
                else shift in listOf(4, 5)
            }
            7 -> shift in listOf(6, 7, 8, 1)
            8 -> {
                if (dow == DayOfWeek.SUNDAY) shift in listOf(4, 7)
                else shift in listOf(3, 4, 7)
            }
            else -> false
        }
    }
}
