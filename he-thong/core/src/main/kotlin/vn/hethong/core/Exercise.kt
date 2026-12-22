package vn.hethong.core

import java.text.Normalizer
import kotlin.math.abs
import kotlinx.serialization.Serializable

/** Cách trả lời một bài. */
@Serializable
enum class AnswerFormat {
    /** Số nguyên, phân số hoặc số thập phân. */
    NUMBER,
    /** Chữ ngắn, so khớp không phân biệt hoa thường và khoảng trắng thừa. */
    TEXT,
    /** Chọn 1 đáp án. */
    CHOICE,
    /** Xếp các từ thành câu. */
    WORDS,
    /** Tự viết một câu tiếng Anh: máy kiểm tra độ dài, từ bắt buộc, viết hoa và dấu câu. */
    ESSAY,
    /** Vẽ rồi gửi ảnh, tự đối chiếu từng tiêu chí. */
    PHOTO,
    /** Tập đủ số lần. */
    REPS,
    /** Gõ phím đạt tốc độ và độ chính xác. */
    TYPING,
}

/**
 * Một bài do Hệ thống giao. Đề có thể chứa công thức đặt trong ⟦ ⟧ (xem [MathMarkup]).
 * Gợi ý có 2 nấc và không bao giờ chứa đáp số (mục 12.6).
 */
@Serializable
data class Exercise(
    val subject: Subject,
    val chapter: String,
    val level: Int,
    val prompt: String,
    val format: AnswerFormat,
    val answers: List<String> = emptyList(),
    val code: String? = null,
    val choices: List<String> = emptyList(),
    val words: List<String> = emptyList(),
    val criteria: List<String> = emptyList(),
    val target: Int = 0,
    val hint1: String = "",
    val hint2: String = "",
    val given: String? = null,
    /** Số nấc gợi ý đã mở (0, 1, 2). */
    val hintsOpen: Int = 0,
) {
    val answered: Boolean get() = !given.isNullOrBlank()

    fun isRight(answer: String? = given): Boolean {
        val text = answer?.trim().orEmpty()
        if (text.isEmpty()) return false
        return when (format) {
            AnswerFormat.NUMBER -> {
                val expected = Fraction.parse(answers.first())
                expected != null && Fraction.readings(text).any { it == expected }
            }
            AnswerFormat.CHOICE -> text == answers.first()
            AnswerFormat.TEXT, AnswerFormat.WORDS -> answers.any { sameText(it, text) }
            AnswerFormat.ESSAY -> sentenceProblems(text, criteria).isEmpty()
            AnswerFormat.PHOTO, AnswerFormat.REPS -> text == DONE
            AnswerFormat.TYPING -> {
                val (speed, accuracy) = text.split('/').mapNotNull { it.toIntOrNull() }.let { (it.getOrNull(0) ?: 0) to (it.getOrNull(1) ?: 0) }
                speed >= target && accuracy >= 95
            }
        }
    }

    companion object {
        const val DONE = "đạt"
    }
}

/** So chữ: bỏ hoa thường, dấu câu cuối, khoảng trắng thừa, và coi dạng rút gọn tiếng Anh như dạng đầy đủ. */
internal fun sameText(a: String, b: String): Boolean = tidy(a) == tidy(b)

private val CONTRACTIONS = listOf(
    "n't" to " not", "'re" to " are", "'m" to " am", "'ll" to " will", "'ve" to " have",
    "it's" to "it is", "that's" to "that is", "there's" to "there is", "he's" to "he is", "she's" to "she is", "let's" to "let us",
)

private fun tidy(text: String): String {
    var t = text.lowercase().replace('’', '\'').replace('‘', '\'')
    t = t.replace("can't", "can not").replace("cannot", "can not").replace("won't", "will not")
    CONTRACTIONS.forEach { (short, long) -> t = t.replace(short, long) }
    return t.replace(Regex("[.,!?;:\"]"), " ").replace(Regex("\\s+"), " ").trim()
}

/** Những điều còn thiếu của một câu tiếng Anh tự viết; rỗng nghĩa là đạt. */
fun sentenceProblems(text: String, mustUse: List<String>): List<String> {
    val sentence = text.trim()
    val words = sentence.split(Regex("\\s+")).filter { it.any(Char::isLetter) }
    return buildList {
        if (words.size < 6) add("mới có ${words.size}/6 từ")
        mustUse.filter { !Regex("\\b${Regex.escape(it)}", RegexOption.IGNORE_CASE).containsMatchIn(sentence) }
            .forEach { add("chưa dùng \"$it\"") }
        if (sentence.firstOrNull()?.isUpperCase() != true) add("chưa viết hoa đầu câu")
        if (sentence.lastOrNull() !in listOf('.', '!', '?')) add("thiếu dấu kết thúc câu")
        if (words.size >= 6 && words.map { it.lowercase() }.toSet().size < words.size / 2 + 1) add("lặp từ quá nhiều")
    }
}

// ---------------------------------------------------------------------------
// Phân số chính xác
// ---------------------------------------------------------------------------

class Fraction private constructor(val num: Long, val den: Long) {
    operator fun plus(o: Fraction) = of(num * o.den + o.num * den, den * o.den)
    operator fun minus(o: Fraction) = of(num * o.den - o.num * den, den * o.den)
    operator fun times(o: Fraction) = of(num * o.num, den * o.den)
    operator fun div(o: Fraction) = of(num * o.den, den * o.num)

    override fun equals(other: Any?) = other is Fraction && num == other.num && den == other.den
    override fun hashCode() = (31 * num + den).hashCode()
    override fun toString(): String = if (den == 1L) "$num" else "$num/$den"

    companion object {
        fun of(num: Long, den: Long = 1): Fraction {
            require(den != 0L) { "Mẫu bằng 0" }
            val sign = if (den < 0) -1 else 1
            val g = gcd(abs(num), abs(den)).coerceAtLeast(1)
            return Fraction(sign * num / g, sign * den / g)
        }

        fun of(num: Int, den: Int = 1): Fraction = of(num.toLong(), den.toLong())

        private tailrec fun gcd(a: Long, b: Long): Long = if (b == 0L) a else gcd(b, a % b)

        /** Đọc "3/4", "−1,5", "0.5", "7". */
        fun parse(text: String): Fraction? {
            val t = text.trim().replace('−', '-').replace('–', '-').replace(" ", "").removePrefix("+")
            if (t.isEmpty()) return null
            val parts = t.split('/')
            if (parts.size > 2) return null
            val top = decimal(parts[0]) ?: return null
            if (parts.size == 1) return top
            val bottom = decimal(parts[1]) ?: return null
            return if (bottom.num == 0L) null else top / bottom
        }

        /** Mọi cách hiểu hợp lý: "12.345" có thể là số thập phân, cũng có thể là mười hai nghìn. */
        fun readings(text: String): List<Fraction> {
            val t = text.trim().replace(" ", "")
            val grouped = if (Regex("[-−–+]?\\d{1,3}([.,]\\d{3})+").matches(t)) parse(t.replace(".", "").replace(",", "")) else null
            return listOfNotNull(parse(t), grouped)
        }

        private fun decimal(text: String): Fraction? {
            val m = Regex("(-?)(\\d{1,12})(?:[.,](\\d{1,6}))?").matchEntire(text) ?: return null
            val (minus, whole, frac) = m.destructured
            var den = 1L
            repeat(frac.length) { den *= 10 }
            val num = whole.toLong() * den + (frac.toLongOrNull() ?: 0)
            return of(if (minus.isEmpty()) num else -num, den)
        }
    }
}

// ---------------------------------------------------------------------------
// Công thức
// ---------------------------------------------------------------------------

/** Cây công thức để giao diện vẽ phân số, mũ, giới hạn, tích phân, ma trận. */
sealed interface MathNode {
    data class Text(val text: String) : MathNode
    data class Row(val items: List<MathNode>) : MathNode
    data class Fraction(val top: MathNode, val bottom: MathNode) : MathNode
    data class Sup(val text: MathNode) : MathNode
    data class Sub(val text: MathNode) : MathNode
    data class Root(val inner: MathNode) : MathNode
    data class Limit(val under: MathNode) : MathNode
    data class Integral(val low: MathNode, val high: MathNode) : MathNode
    /** Dấu bao: '[' ma trận, '|' định thức, '{' hệ phương trình. */
    data class Grid(val rows: List<List<MathNode>>, val fence: Char) : MathNode
}

/**
 * Cú pháp ngắn: \frac{a}{b} · x^{2} · a_{1} · \sqrt{x} · \lim{x→2} · \int{0}{1} ·
 * \mat{1&2\\3&4} · \det{…} · \sys{…\\…}. Các chữ khác giữ nguyên.
 */
object MathMarkup {
    const val OPEN = '⟦'
    const val CLOSE = '⟧'

    /** Tách câu thành các đoạn chữ thường (false) và công thức (true). */
    fun split(prompt: String): List<Pair<Boolean, String>> = buildList {
        var rest = prompt
        while (rest.isNotEmpty()) {
            val open = rest.indexOf(OPEN)
            if (open < 0) {
                add(false to rest)
                break
            }
            val close = rest.indexOf(CLOSE, open)
            check(close > open) { "Thiếu dấu đóng công thức: $prompt" }
            if (open > 0) add(false to rest.substring(0, open))
            add(true to rest.substring(open + 1, close))
            rest = rest.substring(close + 1)
        }
    }

    fun parse(source: String): MathNode = Parser(source).row(null)

    /** Viết công thức trên một dòng chữ thường, dùng cho nhật ký và ô lệnh. */
    fun plain(prompt: String): String = split(prompt).joinToString("") { (math, text) -> if (math) flat(parse(text)) else text }

    private fun flat(node: MathNode): String = when (node) {
        is MathNode.Text -> node.text
        is MathNode.Row -> node.items.joinToString("") { flat(it) }
        is MathNode.Fraction -> "(${flat(node.top)})/(${flat(node.bottom)})"
        is MathNode.Sup -> flat(node.text).let { s -> if (s.all { it in SUPERS }) s.map { SUPERS.getValue(it) }.joinToString("") else "^($s)" }
        is MathNode.Sub -> flat(node.text).let { s -> if (s.all { it in SUBS }) s.map { SUBS.getValue(it) }.joinToString("") else "_($s)" }
        is MathNode.Root -> "√(${flat(node.inner)})"
        is MathNode.Limit -> "lim(${flat(node.under)}) "
        is MathNode.Integral -> "∫(${flat(node.low)}→${flat(node.high)}) "
        is MathNode.Grid -> node.rows.joinToString("; ", "[", "]") { row -> row.joinToString(", ") { flat(it) } }
    }

    private val SUPERS = "0123456789−n".zip("⁰¹²³⁴⁵⁶⁷⁸⁹⁻ⁿ").toMap()
    private val SUBS = "0123456789".zip("₀₁₂₃₄₅₆₇₈₉").toMap()

    private class Parser(private val s: String) {
        private var i = 0

        fun row(end: Char?): MathNode {
            val items = mutableListOf<MathNode>()
            val text = StringBuilder()
            fun flush() {
                if (text.isNotEmpty()) items += MathNode.Text(text.toString())
                text.clear()
            }
            while (i < s.length) {
                val c = s[i]
                if (c == end) break
                when (c) {
                    '^' -> { flush(); i++; items += MathNode.Sup(group()) }
                    '_' -> { flush(); i++; items += MathNode.Sub(group()) }
                    '\\' -> { flush(); items += command() }
                    else -> { text.append(c); i++ }
                }
            }
            flush()
            return items.singleOrNull() ?: MathNode.Row(items)
        }

        private fun group(): MathNode {
            if (i < s.length && s[i] == '{') {
                i++
                val inner = row('}')
                i++
                return inner
            }
            return MathNode.Text(s[i++].toString())
        }

        private fun raw(): String {
            check(s[i] == '{') { "Thiếu { trong công thức: $s" }
            var depth = 0
            val start = i + 1
            while (true) {
                when (s[i]) {
                    '{' -> depth++
                    '}' -> if (--depth == 0) return s.substring(start, i++)
                }
                i++
            }
        }

        private fun command(): MathNode {
            i++
            val start = i
            while (i < s.length && s[i].isLetter()) i++
            return when (val name = s.substring(start, i)) {
                "frac" -> MathNode.Fraction(group(), group())
                "sqrt" -> MathNode.Root(group())
                "lim" -> MathNode.Limit(group())
                "int" -> MathNode.Integral(group(), group())
                "mat" -> grid('[')
                "det" -> grid('|')
                "sys" -> grid('{')
                else -> error("Lệnh công thức lạ: $name")
            }
        }

        private fun grid(fence: Char): MathNode =
            MathNode.Grid(raw().split("\\\\").map { line -> line.split('&').map { parse(it.trim()) } }, fence)
    }
}

/** Bỏ dấu tiếng Việt: "Đồ họa" → "do hoa". */
fun String.unaccent(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD).replace(Regex("\\p{Mn}+"), "")
        .replace('đ', 'd').replace('Đ', 'D')
