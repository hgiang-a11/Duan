package vn.hethong.core

import kotlin.math.roundToInt

enum class FoodGroup(val label: String) {
    COM("Cơm, mì, bánh mì"),
    DAM("Thịt, cá, trứng, đậu"),
    RAU("Rau, canh"),
    PHU("Trái cây, hạt, bánh"),
    UONG("Đồ uống"),
}

/**
 * Một món với số calo ước lượng cho 1 đơn vị ([unit]). [per100] là calo cho 100 g (hoặc 100 ml),
 * dùng khi người chơi ghi khối lượng, ví dụ "200 g cơm".
 * [one] là cách gọi đúng 1 đơn vị trong menu: "1 chén cơm". null là món mỗi nơi nấu một khác (phở, xôi, cơm phần…):
 * không nằm trong menu, muốn ghi thì chụp cho Claude đo, số ở đây chỉ để tạm tính khi không nhờ Claude được.
 */
class Food(
    val name: String,
    val unit: String,
    val kcal: Int,
    val group: FoodGroup,
    val protein: Boolean = false,
    val per100: Int? = null,
    aliases: String = "",
    val one: String? = null,
) {
    internal val keys: List<String> = (listOf(name.lowercase()) + aliases.split('|').filter { it.isNotBlank() })
}

/** Một món đã chọn trong bữa: [count] đơn vị. [mine] = lấy từ món quen, không phải bảng chung. */
data class Portion(val name: String, val amount: String, val kcal: Int, val protein: Boolean, val count: Double = 1.0, val mine: Boolean = false) {
    val text: String get() = if (amount.isEmpty()) name else "$name $amount"
}

object Foods {
    private fun f(name: String, unit: String, kcal: Int, group: FoodGroup, protein: Boolean = false, per100: Int? = null, alias: String = "", one: String? = null) =
        Food(name, unit, kcal, group, protein, per100, alias, one)

    /** Số của mục 7.2 trong luatvalich.txt được giữ nguyên (lấy giữa khoảng). Các món khác là ước lượng phần ăn phổ biến. */
    val ALL: List<Food> = listOf(
        f("Cơm trắng", "chén", 200, FoodGroup.COM, per100 = 130, alias = "cơm|chén cơm|bát cơm", one = "1 chén cơm"),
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
        f("Mì gói", "gói", 350, FoodGroup.COM, alias = "mì tôm|mì ăn liền|mì", one = "1 gói mì"),
        f("Bánh mì không", "ổ", 275, FoodGroup.COM, per100 = 275, alias = "bánh mì ổ không|bánh mì", one = "1 ổ bánh mì không"),
        f("Bánh mì thịt", "ổ", 450, FoodGroup.COM, true, alias = "bánh mì kẹp thịt|bánh mì chả|bánh mì xíu mại"),
        f("Bánh mì trứng", "ổ", 450, FoodGroup.COM, true, alias = "bánh mì ốp la"),
        f("Bánh mì lát", "lát", 75, FoodGroup.COM, per100 = 265, alias = "sandwich|bánh mì sandwich", one = "1 lát bánh mì"),
        f("Xôi", "gói", 475, FoodGroup.COM, alias = "gói xôi|xôi đậu|xôi gấc|xôi bắp"),
        f("Xôi mặn", "gói", 520, FoodGroup.COM, true, alias = "xôi gà|xôi thịt"),
        f("Bánh bao", "cái", 280, FoodGroup.COM, true, one = "1 cái bánh bao"),
        f("Bánh cuốn", "đĩa", 350, FoodGroup.COM, true, alias = "bánh ướt"),
        f("Bánh giò", "cái", 350, FoodGroup.COM, true, one = "1 cái bánh giò"),
        f("Bánh xèo", "cái", 350, FoodGroup.COM, true),
        f("Cháo thịt", "tô", 300, FoodGroup.COM, true, alias = "cháo|cháo gà|cháo cá|cháo sườn"),
        f("Nui xào", "đĩa", 520, FoodGroup.COM, true, alias = "nui"),
        f("Hamburger", "cái", 400, FoodGroup.COM, true, alias = "burger"),
        f("Pizza", "miếng", 270, FoodGroup.COM, true),

        f("Trứng gà", "quả", 80, FoodGroup.DAM, true, per100 = 155, alias = "trứng|trứng luộc|hột gà|trứng vịt", one = "1 trứng gà"),
        f("Trứng chiên", "quả", 95, FoodGroup.DAM, true, per100 = 195, alias = "trứng ốp la|ốp la|trứng rán", one = "1 trứng chiên"),
        f("Trứng vịt lộn", "quả", 180, FoodGroup.DAM, true, alias = "hột vịt lộn", one = "1 trứng vịt lộn"),
        f("Sườn nướng", "miếng", 240, FoodGroup.DAM, true, per100 = 270, alias = "sườn|sườn ram|sườn rim|sườn cốt lết|cốt lết", one = "1 miếng sườn nướng"),
        f("Thịt kho", "phần 100 g", 260, FoodGroup.DAM, true, per100 = 260, alias = "thịt kho tàu|thịt kho trứng", one = "100 g thịt kho"),
        f("Thịt heo", "phần 100 g", 240, FoodGroup.DAM, true, per100 = 240, alias = "thịt lợn|thịt luộc|thịt nạc|thịt|heo quay|thịt nướng", one = "100 g thịt heo"),
        f("Thịt ba chỉ", "phần 100 g", 350, FoodGroup.DAM, true, per100 = 350, alias = "ba chỉ|ba rọi", one = "100 g thịt ba chỉ"),
        f("Thịt bò", "phần 100 g", 220, FoodGroup.DAM, true, per100 = 220, alias = "bò xào|bò|bít tết", one = "100 g thịt bò"),
        f("Gà", "phần 100 g", 200, FoodGroup.DAM, true, per100 = 200, alias = "thịt gà|gà luộc|gà kho|gà nướng|gà xào", one = "100 g thịt gà"),
        f("Ức gà", "phần 100 g", 165, FoodGroup.DAM, true, per100 = 165, one = "100 g ức gà"),
        f("Đùi gà", "cái", 220, FoodGroup.DAM, true, per100 = 210, one = "1 cái đùi gà"),
        f("Gà rán", "miếng", 290, FoodGroup.DAM, true, per100 = 270, alias = "gà chiên", one = "1 miếng gà rán"),
        f("Cá kho", "khúc", 180, FoodGroup.DAM, true, per100 = 170, alias = "cá", one = "1 khúc cá kho"),
        f("Cá chiên", "khúc", 220, FoodGroup.DAM, true, per100 = 220, alias = "cá rán", one = "1 khúc cá chiên"),
        f("Cá hồi", "phần 100 g", 205, FoodGroup.DAM, true, per100 = 205, one = "100 g cá hồi"),
        f("Tôm", "phần 100 g", 100, FoodGroup.DAM, true, per100 = 100, alias = "tép", one = "100 g tôm"),
        f("Mực", "phần 100 g", 110, FoodGroup.DAM, true, per100 = 110, one = "100 g mực"),
        f("Đậu phụ", "miếng", 100, FoodGroup.DAM, true, per100 = 100, alias = "đậu hũ|đậu khuôn|tàu hũ", one = "1 miếng đậu phụ"),
        f("Chả lụa", "lát", 70, FoodGroup.DAM, true, per100 = 230, alias = "chả|giò lụa|giò", one = "1 lát chả lụa"),
        f("Xúc xích", "cây", 130, FoodGroup.DAM, true, per100 = 290, one = "1 cây xúc xích"),
        f("Nem rán", "cái", 110, FoodGroup.DAM, true, alias = "chả giò|nem", one = "1 cái nem rán"),
        f("Thịt hộp, cá hộp", "hộp", 360, FoodGroup.DAM, true, per100 = 210, alias = "cá hộp|thịt hộp|pate", one = "1 hộp cá hoặc thịt"),

        f("Rau luộc", "đĩa", 50, FoodGroup.RAU, per100 = 30, alias = "rau|rau sống|salad", one = "1 đĩa rau luộc"),
        f("Rau xào", "đĩa", 110, FoodGroup.RAU, per100 = 75, one = "1 đĩa rau xào"),
        f("Canh rau", "tô", 60, FoodGroup.RAU, alias = "canh|tô canh", one = "1 tô canh rau"),
        f("Canh chua", "tô", 120, FoodGroup.RAU, true, one = "1 tô canh chua"),
        f("Canh thịt", "tô", 140, FoodGroup.RAU, true, alias = "canh xương|canh sườn", one = "1 tô canh thịt"),

        f("Chuối", "quả", 100, FoodGroup.PHU, per100 = 89, one = "1 quả chuối"),
        f("Bơ đậu phộng", "muỗng", 95, FoodGroup.PHU, per100 = 590, alias = "bơ lạc", one = "1 muỗng bơ đậu phộng"),
        f("Đậu phộng", "nắm", 170, FoodGroup.PHU, true, per100 = 570, alias = "lạc|đậu phộng rang|lạc rang", one = "1 nắm đậu phộng"),
        f("Hạt điều", "nắm", 170, FoodGroup.PHU, per100 = 560, alias = "hạnh nhân|hạt dinh dưỡng|hạt", one = "1 nắm hạt điều"),
        f("Khoai lang", "củ", 175, FoodGroup.PHU, per100 = 86, alias = "khoai", one = "1 củ khoai lang"),
        f("Bắp luộc", "trái", 160, FoodGroup.PHU, per100 = 96, alias = "bắp|ngô|ngô luộc", one = "1 trái bắp luộc"),
        f("Sữa chua", "hộp", 100, FoodGroup.PHU, true, per100 = 100, alias = "yaourt|yogurt|da ua", one = "1 hộp sữa chua"),
        f("Phô mai", "miếng", 60, FoodGroup.PHU, true, per100 = 330, alias = "phomai|cheese", one = "1 miếng phô mai"),
        f("Yến mạch", "phần 40 g", 150, FoodGroup.PHU, per100 = 380, alias = "bột yến mạch|ngũ cốc", one = "40 g yến mạch"),
        f("Bánh quy", "cái", 50, FoodGroup.PHU, per100 = 480, alias = "bánh quy bơ", one = "1 cái bánh quy"),
        f("Bánh ngọt", "cái", 250, FoodGroup.PHU, per100 = 350, alias = "bánh bông lan|bánh kem|bánh su", one = "1 cái bánh ngọt"),
        f("Bánh flan", "cái", 130, FoodGroup.PHU, alias = "flan|caramen", one = "1 cái bánh flan"),
        f("Chè", "ly", 300, FoodGroup.PHU),
        f("Táo", "quả", 80, FoodGroup.PHU, per100 = 52, one = "1 quả táo"),
        f("Cam", "quả", 65, FoodGroup.PHU, per100 = 47, alias = "quýt", one = "1 quả cam"),
        f("Xoài", "quả", 130, FoodGroup.PHU, per100 = 60, one = "1 quả xoài"),
        f("Ổi", "quả", 110, FoodGroup.PHU, per100 = 68, one = "1 quả ổi"),
        f("Quả bơ", "quả", 320, FoodGroup.PHU, per100 = 160, alias = "trái bơ", one = "1 quả bơ"),
        f("Dưa hấu", "miếng", 60, FoodGroup.PHU, per100 = 30, one = "1 miếng dưa hấu"),
        f("Khoai tây chiên", "phần", 320, FoodGroup.PHU, per100 = 310),
        f("Bánh tráng trộn", "bịch", 300, FoodGroup.PHU),
        f("Sô-cô-la", "thanh", 230, FoodGroup.PHU, per100 = 540, alias = "socola|chocolate", one = "1 thanh sô-cô-la"),

        f("Sữa tươi", "hộp 180 ml", 130, FoodGroup.UONG, true, per100 = 72, alias = "sữa|hộp sữa|sữa hộp|ly sữa", one = "1 hộp sữa tươi 180 ml"),
        f("Sữa đậu nành", "ly", 135, FoodGroup.UONG, true, per100 = 54, one = "1 ly sữa đậu nành"),
        f("Sữa sô-cô-la", "hộp 180 ml", 150, FoodGroup.UONG, true, per100 = 83, alias = "milo|sữa socola|sữa lúa mạch", one = "1 hộp sữa sô-cô-la 180 ml"),
        f("Sinh tố bơ", "ly", 350, FoodGroup.UONG, alias = "sinh tố", one = "1 ly sinh tố bơ"),
        f("Trà sữa", "ly", 400, FoodGroup.UONG, one = "1 ly trà sữa"),
        f("Nước mía", "ly", 180, FoodGroup.UONG, one = "1 ly nước mía"),
        f("Nước cam", "ly", 110, FoodGroup.UONG, alias = "nước ép", one = "1 ly nước cam"),
        f("Cà phê sữa", "ly", 130, FoodGroup.UONG, alias = "bạc xỉu|cafe sữa", one = "1 ly cà phê sữa"),
        f("Nước ngọt", "lon", 140, FoodGroup.UONG, alias = "coca|pepsi|7up|sting", one = "1 lon nước ngọt"),
    )

    /** Những món đếm được, hiện trong menu lúc ghi bữa. */
    val MENU: List<Food> = ALL.filter { it.one != null }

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
            return Portion(dish.name, countText(count, dish.unit), (dish.kcal * count).roundToInt(), dish.protein, count, mine = true)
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
        return portion(food, count)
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
        Portion(food.name, countText(count, food.unit), (food.kcal * count).roundToInt(), food.protein, count)

    /** "550–750": khoảng ước lượng ±15%, làm tròn 50. */
    fun rangeText(kcal: Int): String {
        fun round50(v: Double) = ((v / 50).roundToInt() * 50).coerceAtLeast(0)
        return "${round50(kcal * 0.85).grouped()}–${round50(kcal * 1.15).grouped()}"
    }
}
