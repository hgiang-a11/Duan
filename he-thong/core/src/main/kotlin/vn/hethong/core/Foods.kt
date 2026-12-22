package vn.hethong.core

import kotlin.math.roundToInt

enum class FoodGroup(val label: String) {
    COM("Cơm, bún, bánh"),
    DAM("Món đạm"),
    RAU("Rau, canh"),
    PHU("Bữa phụ"),
    UONG("Đồ uống"),
}

/**
 * Một món với số calo ước lượng cho 1 đơn vị ([unit]). [per100] là calo cho 100 g (hoặc 100 ml),
 * dùng khi người chơi ghi khối lượng, ví dụ "200 g cơm".
 */
class Food(
    val name: String,
    val unit: String,
    val kcal: Int,
    val group: FoodGroup,
    val protein: Boolean = false,
    val per100: Int? = null,
    aliases: String = "",
) {
    internal val keys: List<String> = (listOf(name.lowercase()) + aliases.split('|').filter { it.isNotBlank() })
}

/** Một món đã chọn trong bữa. */
data class Portion(val name: String, val amount: String, val kcal: Int, val protein: Boolean) {
    val text: String get() = if (amount.isEmpty()) name else "$name $amount"
}

object Foods {
    private fun f(name: String, unit: String, kcal: Int, group: FoodGroup, protein: Boolean = false, per100: Int? = null, alias: String = "") =
        Food(name, unit, kcal, group, protein, per100, alias)

    /** Số của mục 7.2 trong luatvalich.txt được giữ nguyên (lấy giữa khoảng). Các món khác là ước lượng phần ăn phổ biến. */
    val ALL: List<Food> = listOf(
        f("Cơm trắng", "chén", 200, FoodGroup.COM, per100 = 130, alias = "cơm|chén cơm|bát cơm"),
        f("Cơm tấm sườn", "đĩa", 640, FoodGroup.COM, true, alias = "cơm sườn"),
        f("Cơm gà", "đĩa", 600, FoodGroup.COM, true),
        f("Cơm chiên", "đĩa", 550, FoodGroup.COM, true, alias = "cơm rang"),
        f("Cơm phần (mặn, rau, canh)", "phần", 650, FoodGroup.COM, true, alias = "cơm hộp|cơm bình dân|cơm phần|cơm văn phòng"),
        f("Phở bò", "tô", 450, FoodGroup.COM, true, alias = "phở"),
        f("Phở gà", "tô", 420, FoodGroup.COM, true),
        f("Bún bò", "tô", 500, FoodGroup.COM, true, alias = "bún bò huế"),
        f("Bún thịt nướng", "tô", 480, FoodGroup.COM, true),
        f("Bún chả", "phần", 500, FoodGroup.COM, true),
        f("Bún riêu", "tô", 420, FoodGroup.COM, true),
        f("Bún đậu", "phần", 550, FoodGroup.COM, true, alias = "bún đậu mắm tôm"),
        f("Hủ tiếu", "tô", 420, FoodGroup.COM, true, alias = "hủ tíu"),
        f("Mì Quảng", "tô", 480, FoodGroup.COM, true),
        f("Bánh canh", "tô", 400, FoodGroup.COM, true),
        f("Miến gà", "tô", 380, FoodGroup.COM, true, alias = "miến"),
        f("Mì xào bò", "đĩa", 580, FoodGroup.COM, true, alias = "mì xào"),
        f("Mì gói", "gói", 350, FoodGroup.COM, alias = "mì tôm|mì ăn liền|mì"),
        f("Bánh mì không", "ổ", 275, FoodGroup.COM, per100 = 275, alias = "bánh mì ổ không|bánh mì"),
        f("Bánh mì thịt", "ổ", 450, FoodGroup.COM, true, alias = "bánh mì kẹp thịt|bánh mì chả|bánh mì xíu mại"),
        f("Bánh mì trứng", "ổ", 450, FoodGroup.COM, true, alias = "bánh mì ốp la"),
        f("Bánh mì lát", "lát", 75, FoodGroup.COM, per100 = 265, alias = "sandwich|bánh mì sandwich"),
        f("Xôi", "gói", 475, FoodGroup.COM, alias = "gói xôi|xôi đậu|xôi gấc|xôi bắp"),
        f("Xôi mặn", "gói", 520, FoodGroup.COM, true, alias = "xôi gà|xôi thịt"),
        f("Bánh bao", "cái", 280, FoodGroup.COM, true),
        f("Bánh cuốn", "đĩa", 350, FoodGroup.COM, true, alias = "bánh ướt"),
        f("Bánh giò", "cái", 350, FoodGroup.COM, true),
        f("Bánh xèo", "cái", 350, FoodGroup.COM, true),
        f("Cháo thịt", "tô", 300, FoodGroup.COM, true, alias = "cháo|cháo gà|cháo cá|cháo sườn"),
        f("Nui xào", "đĩa", 520, FoodGroup.COM, true, alias = "nui"),
        f("Hamburger", "cái", 400, FoodGroup.COM, true, alias = "burger"),
        f("Pizza", "miếng", 270, FoodGroup.COM, true),

        f("Trứng gà", "quả", 80, FoodGroup.DAM, true, per100 = 155, alias = "trứng|trứng luộc|hột gà|trứng vịt"),
        f("Trứng chiên", "quả", 95, FoodGroup.DAM, true, per100 = 195, alias = "trứng ốp la|ốp la|trứng rán"),
        f("Trứng vịt lộn", "quả", 180, FoodGroup.DAM, true, alias = "hột vịt lộn"),
        f("Sườn nướng", "miếng", 240, FoodGroup.DAM, true, per100 = 270, alias = "sườn|sườn ram|sườn rim|sườn cốt lết|cốt lết"),
        f("Thịt kho", "phần", 280, FoodGroup.DAM, true, per100 = 260, alias = "thịt kho tàu|thịt kho trứng"),
        f("Thịt heo", "phần 100 g", 240, FoodGroup.DAM, true, per100 = 240, alias = "thịt lợn|thịt luộc|thịt nạc|thịt|heo quay|thịt nướng"),
        f("Thịt ba chỉ", "phần 100 g", 350, FoodGroup.DAM, true, per100 = 350, alias = "ba chỉ|ba rọi"),
        f("Thịt bò", "phần 100 g", 220, FoodGroup.DAM, true, per100 = 220, alias = "bò xào|bò|bít tết"),
        f("Gà", "phần 100 g", 200, FoodGroup.DAM, true, per100 = 200, alias = "thịt gà|gà luộc|gà kho|gà nướng|gà xào"),
        f("Ức gà", "phần 100 g", 165, FoodGroup.DAM, true, per100 = 165),
        f("Đùi gà", "cái", 220, FoodGroup.DAM, true, per100 = 210),
        f("Gà rán", "miếng", 290, FoodGroup.DAM, true, per100 = 270, alias = "gà chiên"),
        f("Cá kho", "khúc", 180, FoodGroup.DAM, true, per100 = 170, alias = "cá"),
        f("Cá chiên", "khúc", 220, FoodGroup.DAM, true, per100 = 220, alias = "cá rán"),
        f("Cá hồi", "phần 100 g", 205, FoodGroup.DAM, true, per100 = 205),
        f("Tôm", "phần 100 g", 100, FoodGroup.DAM, true, per100 = 100, alias = "tép"),
        f("Mực", "phần 100 g", 110, FoodGroup.DAM, true, per100 = 110),
        f("Đậu phụ", "miếng", 100, FoodGroup.DAM, true, per100 = 100, alias = "đậu hũ|đậu khuôn|tàu hũ"),
        f("Chả lụa", "lát", 70, FoodGroup.DAM, true, per100 = 230, alias = "chả|giò lụa|giò"),
        f("Xúc xích", "cây", 130, FoodGroup.DAM, true, per100 = 290),
        f("Nem rán", "cái", 110, FoodGroup.DAM, true, alias = "chả giò|nem"),
        f("Thịt hộp, cá hộp", "nửa hộp", 180, FoodGroup.DAM, true, per100 = 210, alias = "cá hộp|thịt hộp|pate"),

        f("Rau luộc", "đĩa", 50, FoodGroup.RAU, per100 = 30, alias = "rau|rau sống|salad"),
        f("Rau xào", "đĩa", 110, FoodGroup.RAU, per100 = 75),
        f("Canh rau", "tô", 60, FoodGroup.RAU, alias = "canh|tô canh"),
        f("Canh chua", "tô", 120, FoodGroup.RAU, true),
        f("Canh thịt", "tô", 140, FoodGroup.RAU, true, alias = "canh xương|canh sườn"),

        f("Chuối", "quả", 100, FoodGroup.PHU, per100 = 89),
        f("Bơ đậu phộng", "muỗng", 95, FoodGroup.PHU, per100 = 590, alias = "bơ lạc"),
        f("Đậu phộng", "nắm", 170, FoodGroup.PHU, true, per100 = 570, alias = "lạc|đậu phộng rang|lạc rang"),
        f("Hạt điều", "nắm", 170, FoodGroup.PHU, per100 = 560, alias = "hạnh nhân|hạt dinh dưỡng|hạt"),
        f("Khoai lang", "củ", 175, FoodGroup.PHU, per100 = 86, alias = "khoai"),
        f("Bắp luộc", "trái", 160, FoodGroup.PHU, per100 = 96, alias = "bắp|ngô|ngô luộc"),
        f("Sữa chua", "hộp", 100, FoodGroup.PHU, true, per100 = 100, alias = "yaourt|yogurt|da ua"),
        f("Phô mai", "miếng", 60, FoodGroup.PHU, true, per100 = 330, alias = "phomai|cheese"),
        f("Yến mạch", "phần 40 g", 150, FoodGroup.PHU, per100 = 380, alias = "bột yến mạch|ngũ cốc"),
        f("Bánh quy", "cái", 50, FoodGroup.PHU, per100 = 480, alias = "bánh quy bơ"),
        f("Bánh ngọt", "cái", 250, FoodGroup.PHU, per100 = 350, alias = "bánh bông lan|bánh kem|bánh su"),
        f("Bánh flan", "cái", 130, FoodGroup.PHU, alias = "flan|caramen"),
        f("Chè", "ly", 300, FoodGroup.PHU),
        f("Táo", "quả", 80, FoodGroup.PHU, per100 = 52),
        f("Cam", "quả", 65, FoodGroup.PHU, per100 = 47, alias = "quýt"),
        f("Xoài", "quả", 130, FoodGroup.PHU, per100 = 60),
        f("Ổi", "quả", 110, FoodGroup.PHU, per100 = 68),
        f("Quả bơ", "nửa quả", 160, FoodGroup.PHU, per100 = 160, alias = "trái bơ"),
        f("Dưa hấu", "miếng", 60, FoodGroup.PHU, per100 = 30),
        f("Khoai tây chiên", "phần", 320, FoodGroup.PHU, per100 = 310),
        f("Bánh tráng trộn", "bịch", 300, FoodGroup.PHU),
        f("Sô-cô-la", "thanh", 230, FoodGroup.PHU, per100 = 540, alias = "socola|chocolate"),

        f("Sữa tươi", "hộp 180 ml", 130, FoodGroup.UONG, true, per100 = 72, alias = "sữa|hộp sữa|sữa hộp|ly sữa"),
        f("Sữa đậu nành", "ly", 135, FoodGroup.UONG, true, per100 = 54),
        f("Sữa sô-cô-la", "hộp 180 ml", 150, FoodGroup.UONG, true, per100 = 83, alias = "milo|sữa socola|sữa lúa mạch"),
        f("Sinh tố bơ", "ly", 350, FoodGroup.UONG, alias = "sinh tố"),
        f("Trà sữa", "ly", 400, FoodGroup.UONG),
        f("Nước mía", "ly", 180, FoodGroup.UONG),
        f("Nước cam", "ly", 110, FoodGroup.UONG, alias = "nước ép"),
        f("Cà phê sữa", "ly", 130, FoodGroup.UONG, alias = "bạc xỉu|cafe sữa"),
        f("Nước ngọt", "lon", 140, FoodGroup.UONG, alias = "coca|pepsi|7up|sting"),
    )

    /** Gợi ý bữa phụ (mục 7.2). */
    val SNACK_IDEAS = listOf(
        "sữa + chuối", "bánh mì + bơ đậu phộng", "xôi nhỏ", "đậu phộng + sữa",
    )

    fun search(query: String): List<Food> {
        val q = query.trim().unaccent().lowercase()
        if (q.isEmpty()) return ALL
        return ALL.filter { food -> food.keys.any { it.unaccent().lowercase().contains(q) } }
            .sortedBy { food -> if (food.keys.any { it.unaccent().lowercase().startsWith(q) }) 0 else 1 }
    }

    /**
     * Hiểu câu ghi món, ví dụ "1 hộp sữa + 1 chuối", "200 g cơm, 2 trứng", "cơm 2 chén, sườn".
     * Món quen đã lưu được ưu tiên hơn bảng chung. Phần không hiểu được trả về trong [Parsed.unknown].
     */
    fun parse(text: String, saved: List<SavedDish> = emptyList()): Parsed {
        val portions = mutableListOf<Portion>()
        val unknown = mutableListOf<String>()
        // Dấu phẩy nằm giữa 2 chữ số là số thập phân ("1,5 chén"), không phải chỗ ngắt món.
        text.split(Regex("(?<!\\d),|,(?!\\d)|[+;\\n]|\\s(?:và|với|kèm|cùng|va|voi)\\s")).map { it.trim() }.filter { it.isNotEmpty() }.forEach { part ->
            val portion = parsePart(part, saved)
            if (portion != null) portions += portion else unknown += part
        }
        return Parsed(portions, unknown)
    }

    data class Parsed(val portions: List<Portion>, val unknown: List<String>) {
        val kcal: Int get() = portions.sumOf { it.kcal }
    }

    private val NUMBER_WORDS = mapOf(
        "nửa" to 0.5, "nua" to 0.5, "một" to 1.0, "mot" to 1.0, "hai" to 2.0, "ba" to 3.0, "bốn" to 4.0, "bon" to 4.0, "năm" to 5.0,
    )

    private fun parsePart(part: String, saved: List<SavedDish>): Portion? {
        val lower = part.lowercase()
        val weight = Regex("(\\d+(?:[.,]\\d+)?)\\s*(kg|gram|gam|gr|g|ml|lít|lit|l)(?![\\p{L}])").find(lower)
        val fraction = Regex("(\\d+)\\s*/\\s*(\\d+)").find(lower)
        val number = Regex("\\d+(?:[.,]\\d+)?").find(lower)
        val firstWord = lower.substringBefore(' ')
        val count = when {
            weight != null -> 1.0
            fraction != null -> {
                val (a, b) = fraction.destructured
                if (b.toInt() == 0) 1.0 else a.toDouble() / b.toDouble()
            }
            number != null -> number.value.replace(',', '.').toDouble()
            firstWord in NUMBER_WORDS && lower.contains(' ') && !lower.startsWith("ba chỉ") && !lower.startsWith("ba rọi") ->
                NUMBER_WORDS.getValue(firstWord)
            else -> 1.0
        }.coerceIn(0.1, 30.0)

        val dish = saved.filter { contains(lower, it.name.lowercase()) }.maxByOrNull { it.name.length }
        if (dish != null && weight == null) {
            return Portion(dish.name, countText(count, ""), (dish.kcal * count).roundToInt(), dish.protein)
        }

        val food = ALL.flatMap { food -> food.keys.map { it to food } }
            .filter { (key, _) -> contains(lower, key) }
            .maxByOrNull { (key, _) -> key.length }?.second ?: return null

        if (weight != null) {
            val (value, unit) = weight.destructured
            val grams = value.replace(',', '.').toDouble() * if (unit == "kg" || unit == "l" || unit == "lít" || unit == "lit") 1000 else 1
            val per100 = food.per100
            if (per100 != null) {
                val name = if (unit == "ml" || unit.startsWith("l")) "ml" else "g"
                return Portion(food.name, "${grams.roundToInt()} $name", (per100 * grams / 100).roundToInt(), food.protein)
            }
        }
        return Portion(food.name, countText(count, food.unit), (food.kcal * count).roundToInt(), food.protein)
    }

    /** Gõ có dấu thì so có dấu ("bò" khác "bơ"), gõ không dấu thì so không dấu. */
    private fun contains(text: String, key: String): Boolean {
        val k = if (text.unaccent() == text) key.unaccent() else key
        return Regex("(?<![\\p{L}])${Regex.escape(k)}(?![\\p{L}])").containsMatchIn(text)
    }

    fun countText(count: Double, unit: String): String {
        val n = when {
            count == 0.5 -> "½"
            count == count.toInt().toDouble() -> "${count.toInt()}"
            else -> "%.1f".format(java.util.Locale.US, count).replace('.', ',')
        }
        return if (unit.isEmpty()) (if (count == 1.0) "" else "×$n") else "$n $unit"
    }

    fun portion(food: Food, count: Double): Portion =
        Portion(food.name, countText(count, food.unit), (food.kcal * count).roundToInt(), food.protein)

    /** "550–750": khoảng ước lượng ±15%, làm tròn 50. */
    fun rangeText(kcal: Int): String {
        fun round50(v: Double) = ((v / 50).roundToInt() * 50).coerceAtLeast(0)
        return "${round50(kcal * 0.85).grouped()}–${round50(kcal * 1.15).grouped()}"
    }
}
