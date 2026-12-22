package vn.hethong.core

import kotlin.random.Random

/** Chương Toán cao cấp mà Hệ thống giao bài được. */
enum class MathChapter(val label: String) {
    GIOI_HAN("Giới hạn"),
    DAO_HAM("Đạo hàm"),
    TICH_PHAN("Tích phân"),
    DAI_SO("Đại số tuyến tính"),
}

/**
 * Sinh bài Toán có đáp số chính xác. Mỗi bài lấy số ngẫu nhiên nhưng đáp số luôn được tính bằng phân số,
 * không làm tròn. 4 mức: 1 một bước · 2 nhiều bước · 3 cần đúng công thức · 4 cần biến đổi khéo.
 */
object MathBank {

    fun exercise(chapter: MathChapter, level: Int, rnd: Random): Exercise {
        val makers = when (chapter) {
            MathChapter.GIOI_HAN -> LIMITS
            MathChapter.DAO_HAM -> DERIVATIVES
            MathChapter.TICH_PHAN -> INTEGRALS
            MathChapter.DAI_SO -> ALGEBRA
        }[level - 1]
        return build(chapter, level, makers[rnd.nextInt(makers.size)](rnd))
    }

    /** Buổi học: từ dễ đến khó, không lặp lại cùng một đề. */
    fun lesson(chapter: MathChapter, count: Int, rnd: Random): List<Exercise> {
        val levels = when (count) {
            3 -> listOf(1, 2, 3)
            4 -> listOf(1, 2, 2, 3)
            else -> listOf(1, 2, 2, 3, 3)
        }
        return distinct(levels.map { level -> { exercise(chapter, level, rnd) } })
    }

    /** Ải của thử thách Toán tổng hợp: mỗi ải một mức, trộn nhiều chương. */
    fun gate(gate: Int, count: Int, rnd: Random): List<Exercise> {
        val chapters = MathChapter.entries.shuffled(rnd)
        return distinct(List(count) { i -> { exercise(chapters[i % chapters.size], gate.coerceIn(1, 4), rnd) } })
    }

    internal fun allMakers(): List<Triple<MathChapter, Int, List<(Random) -> Problem>>> =
        listOf(
            MathChapter.GIOI_HAN to LIMITS,
            MathChapter.DAO_HAM to DERIVATIVES,
            MathChapter.TICH_PHAN to INTEGRALS,
            MathChapter.DAI_SO to ALGEBRA,
        ).flatMap { (chapter, levels) -> levels.mapIndexed { i, makers -> Triple(chapter, i + 1, makers) } }

    internal fun build(chapter: MathChapter, level: Int, p: Problem) = Exercise(
        subject = Subject.TOAN, chapter = chapter.label, level = level, prompt = p.prompt,
        format = AnswerFormat.NUMBER, answers = listOf(p.answer.toString()), hint1 = p.hint1, hint2 = p.hint2,
    )

    internal fun distinct(makers: List<() -> Exercise>): List<Exercise> {
        val out = mutableListOf<Exercise>()
        makers.forEach { make ->
            var e = make()
            var tries = 0
            while (out.any { it.prompt == e.prompt && it.code == e.code } && tries++ < 20) e = make()
            out += e
        }
        return out
    }

    class Problem(val prompt: String, val answer: Fraction, val hint1: String, val hint2: String)

    // --- viết biểu thức ------------------------------------------------------

    private fun f(n: Int, d: Int = 1) = Fraction.of(n, d)
    private fun num(n: Int): String = if (n < 0) "−${-n}" else "$n"

    /** Số trong ngoặc khi âm, để thay vào biểu thức. */
    private fun par(n: Int): String = if (n < 0) "(${num(n)})" else "$n"

    /** terms: (hệ số, phần chữ). "3x^{2} − x + 5" */
    private fun sum(vararg terms: Pair<Int, String>): String {
        val out = StringBuilder()
        terms.filter { it.first != 0 }.forEach { (k, v) ->
            val a = kotlin.math.abs(k)
            val body = when {
                v.isEmpty() -> "$a"
                a == 1 -> v
                else -> "$a$v"
            }
            out.append(
                when {
                    out.isEmpty() -> if (k < 0) "−$body" else body
                    k < 0 -> " − $body"
                    else -> " + $body"
                },
            )
        }
        return out.ifEmpty { "0" }.toString()
    }

    private fun Random.nz(from: Int, to: Int): Int {
        while (true) nextInt(from, to + 1).let { if (it != 0) return it }
    }

    private fun Random.int(from: Int, to: Int) = nextInt(from, to + 1)

    private fun pow(b: Int, e: Int): Int = (1..e).fold(1) { acc, _ -> acc * b }

    // --- Giới hạn ------------------------------------------------------------

    private val LIMITS: List<List<(Random) -> Problem>> = listOf(
        listOf(
            { r ->
                val a = r.nz(-3, 4); val p = r.nz(-3, 4); val q = r.nz(-6, 6); val c = r.int(-8, 8)
                Problem(
                    "Tính ⟦\\lim{x→${num(a)}} (${sum(p to "x^{2}", q to "x", c to "")})⟧",
                    f(p * a * a + q * a + c),
                    "Đa thức liên tục tại mọi điểm nên chỉ cần thay thẳng x = ${num(a)}.",
                    "Tính bình phương trước, nhân hệ số, rồi cộng các hạng tử. Cẩn thận dấu của số âm.",
                )
            },
            { r ->
                val a = r.nz(-3, 4); val p = r.nz(-5, 5); val q = r.int(-6, 6); val s = r.nz(-4, 4)
                var t = r.int(-6, 6)
                while (s * a + t == 0) t++
                Problem(
                    "Tính ⟦\\lim{x→${num(a)}} \\frac{${sum(p to "x", q to "")}}{${sum(s to "x", t to "")}}⟧",
                    f(p * a + q, s * a + t),
                    "Mẫu khác 0 tại x = ${num(a)} nên không phải dạng vô định.",
                    "Tính riêng tử và riêng mẫu tại x = ${num(a)}, rồi rút gọn phân số.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.nz(-5, 6)
                var b = r.nz(-6, 6)
                while (b == a) b = r.nz(-6, 6)
                Problem(
                    "Tính ⟦\\lim{x→${num(a)}} \\frac{${sum(1 to "x^{2}", -(a + b) to "x", a * b to "")}}{${sum(1 to "x", -a to "")}}⟧",
                    f(a - b),
                    "Dạng 0/0: phân tích tử thành nhân tử có chứa (${sum(1 to "x", -a to "")}).",
                    "Một nghiệm của tử là ${num(a)}. Dùng Vi-ét tìm nghiệm còn lại, rút gọn với mẫu rồi mới thay số.",
                )
            },
            { r ->
                val p = r.nz(-9, 9); val s = r.nz(2, 8)
                Problem(
                    "Tính ⟦\\lim{x→+∞} \\frac{${sum(p to "x^{2}", r.nz(-9, 9) to "x", r.int(-9, 9) to "")}}{${sum(s to "x^{2}", r.int(-9, 9) to "x", r.nz(1, 9) to "")}}⟧",
                    f(p, s),
                    "Dạng ∞/∞, tử và mẫu cùng bậc 2: chia cả hai cho ⟦x^{2}⟧.",
                    "Mọi hạng tử còn ⟦x⟧ hoặc ⟦x^{2}⟧ ở mẫu đều tiến về 0. Phần còn lại là tỉ số hai hệ số cao nhất.",
                )
            },
            { r ->
                val a = r.int(2, 6)
                Problem(
                    "Tính ⟦\\lim{x→$a} \\frac{x^{3} − ${a * a * a}}{x − $a}⟧",
                    f(3 * a * a),
                    "Dạng 0/0. Dùng hằng đẳng thức ⟦a^{3} − b^{3} = (a − b)(a^{2} + ab + b^{2})⟧.",
                    "Tách ${a * a * a} thành lũy thừa bậc 3, rút gọn (x − $a), rồi thay x = $a vào ba hạng tử còn lại.",
                )
            },
        ),
        listOf(
            { r ->
                val d = r.int(2, 6); val a = r.int(1, 8); val c = d * d - a
                Problem(
                    "Tính ⟦\\lim{x→$a} \\frac{\\sqrt{${sum(1 to "x", c to "")}} − $d}{x − $a}⟧",
                    f(1, 2 * d),
                    "Dạng 0/0 có căn: nhân cả tử và mẫu với biểu thức liên hợp.",
                    "Biểu thức liên hợp là ⟦\\sqrt{${sum(1 to "x", c to "")}} + $d⟧. Sau khi nhân, tử còn đúng (x − $a) để rút gọn.",
                )
            },
            { r ->
                val a = r.int(2, 9)
                var b = r.int(2, 9)
                while (b == a) b = r.int(2, 9)
                val (top, bottom) = listOf(
                    "sin ${a}x" to "${b}x", "sin ${a}x" to "sin ${b}x", "tan ${a}x" to "${b}x", "tan ${a}x" to "sin ${b}x",
                ).random(r)
                Problem(
                    "Tính ⟦\\lim{x→0} \\frac{$top}{$bottom}⟧",
                    f(a, b),
                    "Dùng giới hạn cơ bản: ⟦\\lim{u→0} \\frac{sin u}{u} = 1⟧ (với tan cũng vậy).",
                    "Nhân và chia để dưới mỗi hàm lượng giác có đúng góc của nó, rồi gom phần hệ số còn lại.",
                )
            },
            { r ->
                val a = r.nz(-6, 9); val b = r.int(2, 8)
                if (r.nextBoolean()) {
                    Problem(
                        "Tính ⟦\\lim{x→0} \\frac{e^{${sum(a to "x")}} − 1}{${b}x}⟧",
                        f(a, b),
                        "Dùng giới hạn cơ bản: ⟦\\lim{u→0} \\frac{e^{u} − 1}{u} = 1⟧.",
                        "Đặt u bằng số mũ. Nhân và chia để mẫu đúng bằng u, phần còn lại là tỉ số hai hệ số.",
                    )
                } else {
                    Problem(
                        "Tính ⟦\\lim{x→0} \\frac{ln(1${if (a < 0) " − " else " + "}${sum(kotlin.math.abs(a) to "x")})}{${b}x}⟧",
                        f(a, b),
                        "Dùng giới hạn cơ bản: ⟦\\lim{u→0} \\frac{ln(1 + u)}{u} = 1⟧.",
                        "Đặt u là phần cộng với 1 trong logarit. Nhân và chia để mẫu đúng bằng u.",
                    )
                }
            },
            { r ->
                val a = r.int(2, 7)
                Problem(
                    "Tính ⟦\\lim{x→0} \\frac{1 − cos ${a}x}{x^{2}}⟧",
                    f(a * a, 2),
                    "Dùng công thức hạ bậc ⟦1 − cos u = 2sin^{2}\\frac{u}{2}⟧.",
                    "Đưa về bình phương của ⟦\\frac{sin u}{u}⟧ rồi gom hệ số. Nhớ bình phương cả hệ số của góc.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.nz(-9, 9) * 2 + if (r.nextBoolean()) 1 else 0; val b = r.int(-9, 9)
                val k = if (a == 0) 3 else a
                Problem(
                    "Tính ⟦\\lim{x→+∞} (\\sqrt{${sum(1 to "x^{2}", k to "x", b to "")}} − x)⟧",
                    f(k, 2),
                    "Dạng ∞ − ∞: nhân và chia với biểu thức liên hợp.",
                    "Sau khi nhân, tử là bậc 1. Chia cả tử và mẫu cho x (x > 0 nên ⟦\\sqrt{x^{2}} = x⟧), mẫu tiến về một số.",
                )
            },
            { r ->
                val a = r.nz(-4, 5); val b = r.int(2, 6)
                Problem(
                    "Biết ⟦\\lim{x→+∞} (1${if (a < 0) " − " else " + "}\\frac{${kotlin.math.abs(a)}}{x})^{${b}x} = e^{k}⟧. Tìm k.",
                    f(a * b),
                    "Dạng ⟦1^{∞}⟧: đưa về ⟦\\lim{t→∞} (1 + \\frac{1}{t})^{t} = e⟧.",
                    "Đặt t để phân số trong ngoặc thành 1/t, viết số mũ theo t. Hệ số đứng trước t chính là k.",
                )
            },
            { r ->
                val a = r.nz(-6, 7)
                Problem(
                    "Tính ⟦\\lim{x→0} \\frac{e^{${sum(a to "x")}} − 1 ${if (a < 0) "+" else "−"} ${sum(kotlin.math.abs(a) to "x")}}{x^{2}}⟧",
                    f(a * a, 2),
                    "Dạng 0/0: dùng quy tắc L'Hôpital hai lần, hoặc khai triển Maclaurin của ⟦e^{u}⟧.",
                    "Khai triển đến bậc 2: hai hạng tử đầu bị trừ hết, chỉ còn hạng tử ⟦\\frac{u^{2}}{2}⟧ chia cho ⟦x^{2}⟧.",
                )
            },
            { r ->
                val a = r.int(1, 5)
                Problem(
                    "Tính ⟦\\lim{x→0} \\frac{${sum(a to "x")} − sin ${sum(a to "x")}}{x^{3}}⟧",
                    f(a * a * a, 6),
                    "Dạng 0/0: khai triển Maclaurin của sin u đến bậc 3.",
                    "Hạng tử bậc 1 bị trừ hết. Hạng tử bậc 3 của sin u có mẫu là 3!, nhớ lập phương cả hệ số.",
                )
            },
        ),
    )

    // --- Đạo hàm --------------------------------------------------------------

    private val DERIVATIVES: List<List<(Random) -> Problem>> = listOf(
        listOf(
            { r ->
                val a = r.nz(-3, 4); val b = r.nz(-5, 5); val c = r.int(-7, 7); val d = r.int(-9, 9); val x = r.nz(-2, 3)
                Problem(
                    "Cho ⟦f(x) = ${sum(a to "x^{3}", b to "x^{2}", c to "x", d to "")}⟧. Tính ⟦f'(${num(x)})⟧.",
                    f(3 * a * x * x + 2 * b * x + c),
                    "Công thức ⟦(x^{n})' = nx^{n−1}⟧, đạo hàm của hằng số bằng 0.",
                    "Lấy đạo hàm từng hạng tử để được một tam thức bậc 2, rồi mới thay x = ${num(x)}.",
                )
            },
            { r ->
                val a = r.nz(-4, 5); val b = r.nz(-8, 8); val x = r.int(1, 3)
                Problem(
                    "Cho ⟦f(x) = ${sum(a to "x^{2}")} ${if (b < 0) "−" else "+"} \\frac{${kotlin.math.abs(b)}}{x}⟧. Tính ⟦f'($x)⟧.",
                    f(2 * a * x) - f(b, x * x),
                    "Viết ⟦\\frac{1}{x}⟧ thành ⟦x^{−1}⟧ rồi dùng công thức đạo hàm lũy thừa.",
                    "⟦(\\frac{1}{x})' = −\\frac{1}{x^{2}}⟧. Thay x = $x rồi quy đồng.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.nz(-3, 4); val b = r.nz(-5, 5); val c = r.nz(-3, 3); val d = r.nz(-6, 6); val x = r.nz(-2, 2)
                Problem(
                    "Cho ⟦f(x) = (${sum(a to "x", b to "")})(${sum(c to "x^{2}", d to "")})⟧. Tính ⟦f'(${num(x)})⟧.",
                    f(a * (c * x * x + d) + (a * x + b) * 2 * c * x),
                    "Quy tắc tích: ⟦(uv)' = u'v + uv'⟧.",
                    "Tính riêng u, v, u', v' tại x = ${num(x)} rồi ghép vào công thức, không cần khai triển.",
                )
            },
            { r ->
                val a = r.nz(-5, 5); val b = r.int(-6, 6); val c = r.nz(-3, 3); val x = r.nz(-2, 2)
                var d = r.nz(-6, 6)
                while (c * x + d == 0 || a * d - b * c == 0) d++
                Problem(
                    "Cho ⟦f(x) = \\frac{${sum(a to "x", b to "")}}{${sum(c to "x", d to "")}}⟧. Tính ⟦f'(${num(x)})⟧.",
                    f(a * d - b * c, (c * x + d) * (c * x + d)),
                    "Quy tắc thương: ⟦(\\frac{u}{v})' = \\frac{u'v − uv'}{v^{2}}⟧.",
                    "Tử của đạo hàm rút gọn thành một hằng số. Mẫu là bình phương của mẫu cũ tại x = ${num(x)}.",
                )
            },
            { r ->
                val n = r.int(3, 5); val a = r.nz(-4, 4); val x = r.int(0, 2); val inner = listOf(-1, 1, 2).random(r); val b = inner - a * x
                Problem(
                    "Cho ⟦f(x) = (${sum(a to "x", b to "")})^{$n}⟧. Tính ⟦f'($x)⟧.",
                    f(n * a * pow(inner, n - 1)),
                    "Đạo hàm hàm hợp: ⟦(u^{n})' = nu^{n−1} · u'⟧.",
                    "Tính giá trị của biểu thức trong ngoặc tại x = $x trước, rồi nâng lũy thừa và nhân thêm u'.",
                )
            },
        ),
        listOf(
            { r ->
                val k = r.int(1, 5); val a = r.nz(-6, 8); val x = r.int(0, 3); val b = k * k - a * x
                Problem(
                    "Cho ⟦f(x) = \\sqrt{${sum(a to "x", b to "")}}⟧. Tính ⟦f'($x)⟧.",
                    f(a, 2 * k),
                    "⟦(\\sqrt{u})' = \\frac{u'}{2\\sqrt{u}}⟧.",
                    "Tính căn tại x = $x trước, kết quả là một số đẹp, rồi ghép vào công thức.",
                )
            },
            { r ->
                val a = r.int(1, 6); val b = r.int(1, 7)
                Problem(
                    "Cho ⟦f(x) = ln(${sum(a to "x^{2}", b to "")})⟧. Tính ⟦f'(1)⟧.",
                    f(2 * a, a + b),
                    "⟦(ln u)' = \\frac{u'}{u}⟧.",
                    "Lấy đạo hàm của biểu thức trong logarit, chia cho chính nó, rồi thay x = 1.",
                )
            },
            { r ->
                val a = r.nz(-5, 6); val b = r.nz(-6, 6); val c = r.nz(-6, 6)
                Problem(
                    "Cho ⟦f(x) = e^{${sum(a to "x")}}(${sum(b to "x", c to "")})⟧. Tính ⟦f'(0)⟧.",
                    f(a * c + b),
                    "Kết hợp quy tắc tích và ⟦(e^{u})' = u'e^{u}⟧.",
                    "Đặt ⟦e^{u}⟧ làm nhân tử chung sau khi lấy đạo hàm. Tại x = 0 thì ⟦e^{0} = 1⟧.",
                )
            },
            { r ->
                val a = r.int(2, 7); val b = r.nz(-6, 7)
                Problem(
                    "Cho ⟦f(x) = e^{${sum(b to "x")}} · sin ${a}x⟧. Tính ⟦f'(0)⟧.",
                    f(a),
                    "Quy tắc tích, với ⟦(sin u)' = u'cos u⟧.",
                    "Tại x = 0: sin 0 = 0 và cos 0 = 1, nên một trong hai số hạng biến mất.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.int(1, 4); val c = r.int(-9, 9)
                Problem(
                    "Tìm giá trị cực đại của ⟦f(x) = ${sum(1 to "x^{3}", -3 * a * a to "x", c to "")}⟧.",
                    f(2 * a * a * a + c),
                    "Giải f'(x) = 0 rồi xét dấu f' để biết điểm nào là cực đại.",
                    "Hai nghiệm đối nhau. Hệ số bậc 3 dương nên cực đại nằm ở nghiệm bên trái. Thay nghiệm đó vào f, không phải f'.",
                )
            },
            { r ->
                var p = r.nz(-3, 3); var q = r.nz(-3, 3)
                while (p + 2 * q == 0 || 2 * p + q == 0) { p = r.nz(-3, 3); q = r.nz(-3, 3) }
                val k = p * p + p * q + q * q
                Problem(
                    "Đường cong ⟦x^{2} + xy + y^{2} = $k⟧ đi qua điểm (${num(p)}; ${num(q)}). Tính y' tại điểm đó.",
                    f(-(2 * p + q), p + 2 * q),
                    "Đạo hàm hàm ẩn: lấy đạo hàm hai vế theo x, coi y là hàm của x.",
                    "Được ⟦2x + y + xy' + 2yy' = 0⟧. Gom y' về một vế rồi thay tọa độ điểm.",
                )
            },
            { r ->
                val n = r.int(2, 4); val c = r.int(-6, 9)
                Problem(
                    "Tính tổng giá trị lớn nhất và giá trị nhỏ nhất của ⟦f(x) = ${sum(1 to "x^{3}", -3 to "x", c to "")}⟧ trên đoạn [0; $n].",
                    f(n * n * n - 3 * n + 2 * c - 2),
                    "Trên đoạn kín: so sánh giá trị tại hai đầu mút và tại nghiệm của f' nằm trong đoạn.",
                    "Chỉ một nghiệm của f' nằm trong [0; $n]. Tính 3 giá trị, chọn lớn nhất và nhỏ nhất rồi cộng.",
                )
            },
            { r ->
                val a = r.int(2, 5)
                val (name, answer) = listOf(
                    "e^{${a}x}" to f(a * a * a, 6), "sin ${a}x" to f(-a * a * a, 6), "ln(1 + ${a}x)" to f(a * a * a, 3),
                ).random(r)
                Problem(
                    "Tìm hệ số của ⟦x^{3}⟧ trong khai triển Maclaurin của ⟦f(x) = $name⟧.",
                    answer,
                    "Hệ số của ⟦x^{3}⟧ bằng ⟦\\frac{f'''(0)}{3!}⟧, hoặc thay u = ${a}x vào khai triển quen thuộc.",
                    "Nhớ lập phương hệ số ${a}. Chú ý dấu của hạng tử bậc 3 trong khai triển của hàm này.",
                )
            },
            { r ->
                val a = r.nz(-6, 6); val b = r.nz(-5, 5)
                Problem(
                    "Cho ⟦f(x) = (${sum(1 to "x", b to "")})e^{${sum(a to "x")}}⟧. Tính ⟦f''(0)⟧.",
                    f(2 * a + b * a * a),
                    "Lấy đạo hàm hai lần, mỗi lần đặt ⟦e^{u}⟧ làm nhân tử chung.",
                    "f' có dạng ⟦(…)e^{u}⟧ với ngoặc là một nhị thức bậc 1. Lặp lại quy tắc tích một lần nữa rồi thay x = 0.",
                )
            },
        ),
    )

    // --- Tích phân ---------------------------------------------------------------

    private val INTEGRALS: List<List<(Random) -> Problem>> = listOf(
        listOf(
            { r ->
                val k = r.int(1, 3); val a = r.nz(-6, 6); val b = r.nz(-6, 6); val c = r.int(-5, 5)
                Problem(
                    "Tính ⟦\\int{0}{$k} (${sum(a to "x^{2}", b to "x", c to "")}) dx⟧",
                    f(a * k * k * k, 3) + f(b * k * k, 2) + f(c * k),
                    "Nguyên hàm của ⟦x^{n}⟧ là ⟦\\frac{x^{n+1}}{n+1}⟧, rồi dùng công thức Newton – Leibniz.",
                    "Tìm nguyên hàm từng hạng tử. Cận dưới bằng 0 nên chỉ cần thay x = $k.",
                )
            },
            { r ->
                val k = r.int(2, 6); val a = r.nz(-8, 9)
                Problem(
                    "Tính ⟦\\int{1}{$k} ${if (a < 0) "−" else ""}\\frac{${kotlin.math.abs(a)}}{x^{2}} dx⟧",
                    f(a) * (f(1) - f(1, k)),
                    "Viết ⟦\\frac{1}{x^{2}}⟧ thành ⟦x^{−2}⟧ rồi lấy nguyên hàm lũy thừa.",
                    "Nguyên hàm là ⟦−\\frac{1}{x}⟧. Thay hai cận, chú ý dấu trừ, rồi nhân hệ số.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.int(1, 8); val n = r.int(2, 4)
                Problem(
                    "Tính ⟦\\int{0}{1} ${sum(a to "x")}(x^{2} + 1)^{$n} dx⟧",
                    f(a * (pow(2, n + 1) - 1), 2 * (n + 1)),
                    "Đổi biến ⟦u = x^{2} + 1⟧, khi đó ⟦du = 2x dx⟧.",
                    "Đổi luôn cận theo u: từ 1 đến 2. Còn lại là tích phân của ⟦u^{$n}⟧ nhân hệ số.",
                )
            },
            { r ->
                val (a, b, c) = listOf(Triple(3, 4, 5), Triple(4, 3, 5), Triple(6, 8, 10), Triple(8, 6, 10)).random(r)
                Problem(
                    "Tính ⟦\\int{0}{$a} x\\sqrt{x^{2} + ${b * b}} dx⟧",
                    f(c * c * c - b * b * b, 3),
                    "Đổi biến ⟦u = x^{2} + ${b * b}⟧ (hoặc đặt t bằng cả căn).",
                    "Đặt ⟦t = \\sqrt{x^{2} + ${b * b}}⟧ thì ⟦x dx = t dt⟧, cận mới là hai số nguyên. Còn tích phân của ⟦t^{2}⟧.",
                )
            },
            { r ->
                val a = r.int(1, 9); val n = r.int(2, 5)
                val (first, second) = if (r.nextBoolean()) "sin x" to "cos" else "cos x" to "sin"
                Problem(
                    "Tính ⟦\\int{0}{\\frac{π}{2}} ${if (a == 1) "" else "$a"}$first · $second^{$n}x dx⟧",
                    f(a, n + 1),
                    "Đổi biến ⟦u = $second x⟧.",
                    "du chính là $first dx (có thể kèm dấu trừ). Đổi cận theo u: chỉ còn 0 và 1.",
                )
            },
            { r ->
                val a = r.int(1, 3); val b = r.int(-2, 3); val n = r.int(2, 3)
                Problem(
                    "Tính ⟦\\int{0}{1} (${sum(a to "x", b to "")})^{$n} dx⟧",
                    f(pow(a + b, n + 1) - pow(b, n + 1), a * (n + 1)),
                    "Đổi biến u bằng biểu thức trong ngoặc, nhớ chia cho hệ số của x.",
                    "Cận mới là giá trị của u tại x = 0 và x = 1. Nguyên hàm là ⟦\\frac{u^{${n + 1}}}{${n + 1}}⟧.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.nz(-5, 7)
                var b = r.nz(-5, 7)
                while (b == a) b = r.nz(-5, 7)
                Problem(
                    "Biết ⟦\\int{0}{1} (${sum(a to "x", b to "")})e^{x} dx = m·e + n⟧ với m, n nguyên. Tính m × n.",
                    f(b * (a - b)),
                    "Tích phân từng phần: đặt u là đa thức, ⟦dv = e^{x} dx⟧.",
                    "Nguyên hàm có dạng ⟦(${sum(a to "x", b to "")} − u')e^{x}⟧. Thay hai cận, tách phần có e và phần không có e.",
                )
            },
            { r ->
                val n = r.int(1, 3); val a = r.int(1, 9)
                Problem(
                    "Biết ⟦\\int{1}{e} ${sum(a to if (n == 1) "x" else "x^{$n}")} ln x dx = p·e^{${n + 1}} + q⟧ với p, q là phân số. Tìm q.",
                    f(a, (n + 1) * (n + 1)),
                    "Tích phân từng phần: đặt u = ln x, dv là phần lũy thừa.",
                    "Sau khi từng phần còn một tích phân lũy thừa. q là phần không chứa e, đến từ cận dưới x = 1.",
                )
            },
            { r ->
                val a = r.nz(-5, 6); val b = r.nz(-6, 7)
                Problem(
                    "Biết ⟦\\int{0}{\\frac{π}{2}} (${sum(a to "x", b to "")})cos x dx = mπ + n⟧ với m, n là phân số. Tìm n.",
                    f(b - a),
                    "Tích phân từng phần: đặt u là đa thức, dv = cos x dx.",
                    "Được ⟦(${sum(a to "x", b to "")})sin x⟧ cộng thêm một hạng tử chứa cos x. Thay cận rồi tách phần không có π.",
                )
            },
        ),
        listOf(
            { r ->
                val a = r.int(1, 7)
                Problem(
                    "Tính diện tích hình phẳng giới hạn bởi ⟦y = x^{2}⟧ và ⟦y = ${sum(a to "x")}⟧.",
                    f(a * a * a, 6),
                    "Tìm hoành độ giao điểm, rồi tích phân của (hàm trên trừ hàm dưới).",
                    "Hai đường cắt nhau tại x = 0 và một điểm nữa. Trong khoảng đó đường thẳng nằm trên parabol.",
                )
            },
            { r ->
                val a = r.int(1, 9); val b = r.int(2, 7)
                Problem(
                    "Tính ⟦\\int{0}{+∞} ${if (a == 1) "" else "$a"}e^{−${b}x} dx⟧",
                    f(a, b),
                    "Tích phân suy rộng: lấy giới hạn của tích phân từ 0 đến t khi t → +∞.",
                    "Nguyên hàm có hệ số ⟦−\\frac{1}{$b}⟧. Khi x → +∞ thì ⟦e^{−${b}x}⟧ → 0, chỉ còn giá trị tại x = 0.",
                )
            },
            { r ->
                val a = r.int(1, 9); val n = r.int(3, 7)
                Problem(
                    "Tính ⟦\\int{1}{+∞} \\frac{$a}{x^{$n}} dx⟧",
                    f(a, n - 1),
                    "Tích phân suy rộng của ⟦x^{−n}⟧, hội tụ vì số mũ lớn hơn 1.",
                    "Nguyên hàm có bậc ⟦−${n - 1}⟧, tiến về 0 khi x → +∞. Chỉ còn giá trị tại x = 1, chú ý dấu.",
                )
            },
            { r ->
                val k = r.int(1, 3); val n = r.int(1, 3)
                Problem(
                    "Quay phần dưới đồ thị ⟦y = ${if (n == 1) "x" else "x^{$n}"}⟧, ⟦0 ≤ x ≤ $k⟧, quanh trục Ox được khối tròn xoay có thể tích V = mπ. Tìm m.",
                    f(pow(k, 2 * n + 1), 2 * n + 1),
                    "⟦V = π\\int{a}{b} y^{2} dx⟧.",
                    "Bình phương hàm số trước khi lấy tích phân, số mũ thành ${2 * n}. Đưa π ra ngoài.",
                )
            },
            { r ->
                val k = r.int(1, 4)
                Problem(
                    "Tính diện tích hình phẳng giới hạn bởi ⟦y = x^{2}⟧ và ⟦y = ${2 * k * k} − x^{2}⟧.",
                    f(8 * k * k * k, 3),
                    "Tìm giao điểm bằng cách cho hai hàm bằng nhau, rồi tích phân (trên trừ dưới).",
                    "Hình đối xứng qua trục Oy: tính nửa bên phải rồi nhân đôi.",
                )
            },
        ),
    )

    // --- Đại số tuyến tính ------------------------------------------------------

    private fun mat(m: Array<IntArray>): String = m.joinToString("\\\\") { row -> row.joinToString("&") { num(it) } }

    private fun det3(m: Array<IntArray>): Int =
        m[0][0] * (m[1][1] * m[2][2] - m[1][2] * m[2][1]) -
            m[0][1] * (m[1][0] * m[2][2] - m[1][2] * m[2][0]) +
            m[0][2] * (m[1][0] * m[2][1] - m[1][1] * m[2][0])

    private fun Random.matrix(rows: Int, cols: Int, from: Int, to: Int) =
        Array(rows) { IntArray(cols) { int(from, to) } }

    private val ALGEBRA: List<List<(Random) -> Problem>> = listOf(
        listOf(
            { r ->
                val m = r.matrix(2, 2, -6, 7)
                Problem(
                    "Tính định thức ⟦\\det{${mat(m)}}⟧",
                    f(m[0][0] * m[1][1] - m[0][1] * m[1][0]),
                    "Định thức cấp 2: tích đường chéo chính trừ tích đường chéo phụ.",
                    "Viết đủ hai tích trong ngoặc trước khi trừ, để không nhầm dấu của số âm.",
                )
            },
            { r ->
                val a = r.matrix(2, 2, -4, 5); val b = r.matrix(2, 2, -4, 5); val i = r.int(0, 1); val j = r.int(0, 1)
                Problem(
                    "Cho ⟦A = \\mat{${mat(a)}}⟧, ⟦B = \\mat{${mat(b)}}⟧ và C = AB. Tìm phần tử ở hàng ${i + 1}, cột ${j + 1} của C.",
                    f(a[i][0] * b[0][j] + a[i][1] * b[1][j]),
                    "Phần tử hàng i cột j của AB = hàng i của A nhân cột j của B.",
                    "Nhân từng cặp theo thứ tự rồi cộng lại. Chỉ cần đúng 1 hàng của A và 1 cột của B.",
                )
            },
            { r ->
                val a = r.matrix(2, 2, -5, 6); val b = r.matrix(2, 2, -5, 6); val k = r.nz(-3, 4); val i = r.int(0, 1); val j = r.int(0, 1)
                Problem(
                    "Cho ⟦A = \\mat{${mat(a)}}⟧, ⟦B = \\mat{${mat(b)}}⟧. Tìm phần tử ở hàng ${i + 1}, cột ${j + 1} của ma trận ${if (k < 0) "A − ${-k}B" else "A + ${k}B"}.",
                    f(a[i][j] + k * b[i][j]),
                    "Cộng ma trận và nhân với số đều làm theo từng vị trí.",
                    "Chỉ cần lấy phần tử ở đúng vị trí đó của A và B rồi tính.",
                )
            },
        ),
        listOf(
            { r ->
                val m = r.matrix(3, 3, -3, 4)
                Problem(
                    "Tính định thức ⟦\\det{${mat(m)}}⟧",
                    f(det3(m)),
                    "Khai triển theo hàng hoặc cột có nhiều số 0 nhất, hoặc dùng quy tắc Sarrus.",
                    "Khai triển theo hàng 1: dấu xen kẽ + − +, mỗi số nhân với định thức cấp 2 còn lại khi bỏ hàng và cột chứa nó.",
                )
            },
            { r ->
                val x = r.nz(-5, 6); val y = r.nz(-5, 6)
                var a = r.nz(-4, 5); var b = r.nz(-4, 5); var c = r.nz(-4, 5); var d = r.nz(-4, 5)
                while (a * d - b * c == 0) { a = r.nz(-4, 5); b = r.nz(-4, 5); c = r.nz(-4, 5); d = r.nz(-4, 5) }
                Problem(
                    "Giải hệ ⟦\\sys{${sum(a to "x", b to "y")} = ${num(a * x + b * y)}\\\\${sum(c to "x", d to "y")} = ${num(c * x + d * y)}}⟧ rồi tính x − y.",
                    f(x - y),
                    "Dùng quy tắc Cramer hoặc khử một ẩn.",
                    "Tính ba định thức cấp 2: D, Dx, Dy. Khi đó x = Dx/D và y = Dy/D, đều là số nguyên.",
                )
            },
            { r ->
                val a = r.matrix(2, 3, -3, 4); val b = r.matrix(3, 2, -3, 4); val i = r.int(0, 1); val j = r.int(0, 1)
                Problem(
                    "Cho ⟦A = \\mat{${mat(a)}}⟧, ⟦B = \\mat{${mat(b)}}⟧. Tìm phần tử ở hàng ${i + 1}, cột ${j + 1} của AB.",
                    f((0..2).sumOf { a[i][it] * b[it][j] }),
                    "Ma trận 2×3 nhân 3×2 ra ma trận 2×2. Mỗi phần tử là tổng của 3 tích.",
                    "Lấy hàng ${i + 1} của A và cột ${j + 1} của B, nhân từng cặp rồi cộng.",
                )
            },
        ),
        listOf(
            { r ->
                val v = IntArray(3) { r.nz(-3, 4) }
                var m = r.matrix(3, 3, -2, 3)
                while (det3(m) == 0) m = r.matrix(3, 3, -2, 3)
                val names = listOf("x", "y", "z")
                val lines = m.joinToString("\\\\") { row ->
                    sum(*names.mapIndexed { i, n -> row[i] to n }.toTypedArray()) + " = " + num((0..2).sumOf { row[it] * v[it] })
                }
                Problem(
                    "Giải hệ ⟦\\sys{$lines}⟧ rồi tính x + y + z.",
                    f(v.sum()),
                    "Khử Gauss: đưa ma trận mở rộng về dạng bậc thang.",
                    "Đưa hàng có hệ số đầu ±1 lên trên cùng, khử ẩn thứ nhất ở hai hàng dưới, rồi khử tiếp ẩn thứ hai và thế ngược lên.",
                )
            },
            { r ->
                var m = r.matrix(3, 3, -3, 4)
                fun k() = m[0][0] * m[2][2] - m[0][2] * m[2][0]
                while (k() == 0) m = r.matrix(3, 3, -3, 4)
                m[1][1] = 0
                val rest = det3(m)
                val text = m.mapIndexed { i, row -> row.mapIndexed { j, v -> if (i == 1 && j == 1) "m" else num(v) }.joinToString("&") }.joinToString("\\\\")
                Problem(
                    "Tìm m để định thức ⟦\\det{$text}⟧ bằng 0.",
                    f(-rest, k()),
                    "Định thức là biểu thức bậc nhất theo m. Cho nó bằng 0 rồi giải.",
                    "Khai triển theo hàng 2: hệ số của m là định thức cấp 2 của bốn góc. Phần còn lại không chứa m.",
                )
            },
            { r ->
                val r1 = IntArray(4) { r.nz(-3, 3) }
                var r2 = IntArray(4) { r.nz(-3, 3) }
                while ((1..3).all { r1[0] * r2[it] == r1[it] * r2[0] }) r2 = IntArray(4) { r.nz(-3, 3) }
                val p = r.nz(-2, 2); val q = r.nz(-2, 2)
                val r3 = IntArray(4) { p * r1[it] + q * r2[it] }
                val full = r.nextBoolean()
                if (full) r3[r.int(0, 3)] += r.nz(1, 3)
                val m = arrayOf(r1, r2, r3)
                Problem(
                    "Tìm hạng của ma trận ⟦\\mat{${mat(m)}}⟧",
                    f(rankOf(m)),
                    "Biến đổi hàng về dạng bậc thang rồi đếm số hàng khác 0.",
                    "Khử cột 1 ở hai hàng dưới. Sau đó so sánh hai hàng vừa được: có tỉ lệ với nhau không?",
                )
            },
        ),
        listOf(
            { r ->
                var m = r.matrix(2, 2, -4, 5)
                fun d() = m[0][0] * m[1][1] - m[0][1] * m[1][0]
                while (d() == 0) m = r.matrix(2, 2, -4, 5)
                val i = r.int(0, 1); val j = r.int(0, 1)
                val adj = arrayOf(intArrayOf(m[1][1], -m[0][1]), intArrayOf(-m[1][0], m[0][0]))
                Problem(
                    "Cho ⟦A = \\mat{${mat(m)}}⟧. Tìm phần tử ở hàng ${i + 1}, cột ${j + 1} của ⟦A^{−1}⟧.",
                    f(adj[i][j], d()),
                    "Với ma trận cấp 2: đổi chỗ đường chéo chính, đổi dấu đường chéo phụ, chia cho định thức.",
                    "Tính định thức trước. Chú ý phần tử ngoài đường chéo giữ nguyên vị trí, chỉ đổi dấu.",
                )
            },
            { r ->
                val p = r.nz(-5, 6); val q = r.nz(-5, 6); val k = listOf(2, 3, -2).random(r)
                Problem(
                    "A, B là ma trận vuông cấp 3, det A = ${num(p)}, det B = ${num(q)}. Tính ⟦det(${if (k < 0) "−${-k}" else "$k"}A^{T}B^{−1})⟧.",
                    f(k * k * k * p, q),
                    "Các tính chất: det(XY) = det X · det Y, ⟦det X^{T} = det X⟧, ⟦det X^{−1} = \\frac{1}{det X}⟧.",
                    "Hệ số đưa ra ngoài định thức cấp 3 phải lũy thừa bậc 3.",
                )
            },
            { r ->
                val l1 = r.nz(-4, 6)
                var l2 = r.nz(-4, 6)
                while (l2 == l1) l2 = r.nz(-4, 6)
                val k = r.int(1, 3)
                // A = P·diag(l1, l2)·P⁻¹ với P = [1 1; k k+1], det P = 1.
                val m = arrayOf(
                    intArrayOf(l1 * (k + 1) - l2 * k, l2 - l1),
                    intArrayOf(k * (k + 1) * (l1 - l2), l2 * (k + 1) - l1 * k),
                )
                Problem(
                    "Tìm giá trị riêng lớn nhất của ma trận ⟦\\mat{${mat(m)}}⟧",
                    f(maxOf(l1, l2)),
                    "Giá trị riêng là nghiệm của det(A − λI) = 0.",
                    "Với ma trận cấp 2: ⟦λ^{2} − (tổng đường chéo)λ + det A = 0⟧. Hai nghiệm đều nguyên.",
                )
            },
            { r ->
                val a = r.nz(-4, 5); val k = r.nz(2, 4); val b = r.nz(-5, 6); val c = r.nz(1, 5)
                Problem(
                    "Tìm m để hệ ⟦\\sys{${sum(1 to "x", a to "y")} = ${num(b)}\\\\${sum(k to "x")} + my = ${num(k * b + c)}}⟧ vô nghiệm.",
                    f(k * a),
                    "Hệ vô nghiệm khi định thức hệ số bằng 0 mà hai phương trình không tương đương.",
                    "Lấy hàng 2 trừ $k lần hàng 1: vế phải khác 0, nên hệ số của y phải bằng 0.",
                )
            },
        ),
    )

    private fun rankOf(m: Array<IntArray>): Int {
        val rows = m.map { row -> row.map { Fraction.of(it) }.toMutableList() }.toMutableList()
        var rank = 0
        for (col in 0 until m[0].size) {
            val pivot = (rank until rows.size).firstOrNull { rows[it][col].num != 0L } ?: continue
            rows[rank] = rows[pivot].also { rows[pivot] = rows[rank] }
            for (i in rank + 1 until rows.size) {
                val k = rows[i][col] / rows[rank][col]
                for (j in col until m[0].size) rows[i][j] = rows[i][j] - k * rows[rank][j]
            }
            if (++rank == rows.size) break
        }
        return rank
    }
}
