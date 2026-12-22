package vn.hethong.core

import kotlin.random.Random

/** Chương lập trình, từ dễ đến khó. */
enum class CodeChapter(val label: String) {
    CO_BAN("In, rẽ nhánh, vòng lặp"),
    MANG_CHUOI("Mảng, chuỗi"),
    HAM("Hàm, đệ quy"),
    THUAT_TOAN("Thuật toán nhỏ"),
}

/**
 * Bài lập trình chấm được ngay trên điện thoại, có 2 kiểu:
 * đọc mã rồi đoán chương trình in ra gì, và tự viết chương trình trên máy rồi nhập kết quả nó in ra.
 */
object CodeBank {
    class Problem(
        val prompt: String,
        val answer: String,
        val hint1: String,
        val hint2: String,
        /** Mã để đọc (C, Python). null với bài tự viết. */
        val c: String? = null,
        val python: String? = null,
        val text: Boolean = false,
    )

    private const val READ = "Chương trình dưới đây in ra gì?"
    private const val WRITE = "Viết chương trình trên máy, chạy rồi nhập kết quả nó in ra."

    fun lesson(chapter: CodeChapter, count: Int, language: CodeLanguage, rnd: Random): List<Exercise> {
        val read = readers(chapter)
        val write = writers(chapter)
        // Bài cuối là bài tự viết, các bài trước là đọc mã.
        return MathBank.distinct(List(count) { i -> { build(chapter, language, if (i == count - 1) write else read, rnd) } })
    }

    /** Ải thử thách: ải 1 → 4 tương ứng 4 chương, xen kẽ đọc mã và tự viết. */
    fun gate(gate: Int, count: Int, language: CodeLanguage, rnd: Random): List<Exercise> {
        val chapter = CodeChapter.entries[(gate - 1).coerceIn(0, 3)]
        return MathBank.distinct(
            List(count) { i -> { build(chapter, language, if (i % 2 == 1) writers(chapter) else readers(chapter), rnd) } },
        )
    }

    private fun build(chapter: CodeChapter, language: CodeLanguage, makers: List<(Random) -> Problem>, rnd: Random): Exercise {
        val p = makers[rnd.nextInt(makers.size)](rnd)
        return Exercise(
            subject = Subject.LAP_TRINH, chapter = chapter.label, level = chapter.ordinal + 1,
            prompt = p.prompt, code = if (language == CodeLanguage.C) p.c else p.python,
            format = if (p.text) AnswerFormat.TEXT else AnswerFormat.NUMBER,
            answers = listOf(p.answer), hint1 = p.hint1, hint2 = p.hint2,
        )
    }

    internal fun readers(chapter: CodeChapter) = when (chapter) {
        CodeChapter.CO_BAN -> READ_BASIC
        CodeChapter.MANG_CHUOI -> READ_ARRAY
        CodeChapter.HAM -> READ_FUNCTION
        CodeChapter.THUAT_TOAN -> READ_ALGORITHM
    }

    internal fun writers(chapter: CodeChapter) = when (chapter) {
        CodeChapter.CO_BAN -> WRITE_BASIC
        CodeChapter.MANG_CHUOI -> WRITE_ARRAY
        CodeChapter.HAM -> WRITE_FUNCTION
        CodeChapter.THUAT_TOAN -> WRITE_ALGORITHM
    }

    // -----------------------------------------------------------------------

    private fun Random.int(from: Int, to: Int) = nextInt(from, to + 1)
    private fun Random.array(size: Int, from: Int, to: Int) = List(size) { int(from, to) }
    private fun Random.distinctArray(size: Int, from: Int, to: Int) = (from..to).shuffled(this).take(size)

    private fun cMain(body: String, before: String = "", include: String = "") = buildString {
        append("#include <stdio.h>\n")
        if (include.isNotEmpty()) append("#include <$include>\n")
        append('\n')
        if (before.isNotEmpty()) append(before.trimIndent()).append("\n\n")
        append("int main() {\n")
        append(body.trimIndent().prependIndent("    "))
        append("\n    return 0;\n}")
    }

    private fun digitSum(n: Int): Int = if (n < 10) n else n % 10 + digitSum(n / 10)
    private fun isPrime(n: Int) = n >= 2 && (2..n).takeWhile { it * it <= n }.none { n % it == 0 }

    // --- 1. In, rẽ nhánh, vòng lặp -------------------------------------------

    private val READ_BASIC: List<(Random) -> Problem> = listOf(
        { r ->
            val a = r.int(1, 5); val step = r.int(2, 4); val b = a + step * r.int(3, 6) + r.int(0, step - 1)
            Problem(
                READ, "${(a..b step step).sum()}",
                "Viết ra từng giá trị của i mà vòng lặp đi qua.",
                "i bắt đầu từ $a, mỗi lần tăng $step, dừng khi vượt $b. s là tổng của các giá trị đó.",
                c = cMain("int s = 0;\nfor (int i = $a; i <= $b; i += $step)\n    s += i;\nprintf(\"%d\", s);"),
                python = "s = 0\nfor i in range($a, ${b + 1}, $step):\n    s += i\nprint(s)",
            )
        },
        { r ->
            val x = r.int(3, 20); val y = r.int(3, 20)
            val (p, q) = when {
                x > y -> (x - y) to y
                x == y -> 2 * x to y
                else -> x to (y - x)
            }
            Problem(
                READ, "${p * q}",
                "Chỉ đúng một trong ba nhánh được chạy. So sánh x với y trước.",
                "Tìm nhánh đúng, cập nhật biến trong nhánh đó, biến còn lại giữ nguyên, rồi nhân hai số.",
                c = cMain("int x = $x, y = $y;\nif (x > y)\n    x = x - y;\nelse if (x == y)\n    x = 2 * x;\nelse\n    y = y - x;\nprintf(\"%d\", x * y);"),
                python = "x, y = $x, $y\nif x > y:\n    x = x - y\nelif x == y:\n    x = 2 * x\nelse:\n    y = y - x\nprint(x * y)",
            )
        },
        { r ->
            val n = r.int(20, 200)
            var m = n; var d = 0
            while (m > 0) { d += m % 2; m /= 2 }
            Problem(
                READ, "$d",
                "Mỗi vòng lặp cộng phần dư khi chia 2 rồi chia đôi n (chia lấy phần nguyên).",
                "Lập bảng 2 cột n và d, ghi lại sau mỗi vòng cho đến khi n = 0.",
                c = cMain("int n = $n, d = 0;\nwhile (n > 0) {\n    d += n % 2;\n    n = n / 2;\n}\nprintf(\"%d\", d);"),
                python = "n, d = $n, 0\nwhile n > 0:\n    d += n % 2\n    n = n // 2\nprint(d)",
            )
        },
        { r ->
            val a = r.int(3, 6); val b = a + r.int(1, 4)
            Problem(
                READ, "${(1..a).sumOf { b - it + 1 }}",
                "Với mỗi i, đếm xem vòng lặp trong chạy bao nhiêu lần.",
                "Vòng trong chạy từ i đến $b nên số lần giảm dần khi i tăng. Cộng các số lần đó lại.",
                c = cMain("int c = 0;\nfor (int i = 1; i <= $a; i++)\n    for (int j = i; j <= $b; j++)\n        c++;\nprintf(\"%d\", c);"),
                python = "c = 0\nfor i in range(1, ${a + 1}):\n    for j in range(i, ${b + 1}):\n        c += 1\nprint(c)",
            )
        },
        { r ->
            val n = r.int(8, 15); val k = r.int(3, 4)
            var s = 0
            for (i in 1..n) { if (i % k == 0) continue; if (i > n - 2) break; s += i }
            Problem(
                READ, "$s",
                "continue bỏ qua phần còn lại của vòng hiện tại, break thoát hẳn vòng lặp.",
                "Liệt kê i từ 1, gạch các số chia hết cho $k, dừng ngay khi i lớn hơn ${n - 2}, rồi cộng các số còn lại.",
                c = cMain("int s = 0;\nfor (int i = 1; i <= $n; i++) {\n    if (i % $k == 0) continue;\n    if (i > ${n - 2}) break;\n    s += i;\n}\nprintf(\"%d\", s);"),
                python = "s = 0\nfor i in range(1, ${n + 1}):\n    if i % $k == 0:\n        continue\n    if i > ${n - 2}:\n        break\n    s += i\nprint(s)",
            )
        },
    )

    private val WRITE_BASIC: List<(Random) -> Problem> = listOf(
        { r ->
            val n = r.int(20, 60) * 10; val a = r.int(3, 7); val b = a + r.int(1, 4)
            Problem(
                "Tính tổng các số từ 1 đến $n chia hết cho $a nhưng không chia hết cho $b. $WRITE",
                "${(1..n).filter { it % a == 0 && it % b != 0 }.sum()}",
                "Một vòng lặp từ 1 đến $n, một câu điều kiện có 2 vế nối bằng \"và\".",
                "Dùng phép chia lấy dư %: vế đầu bằng 0, vế sau khác 0. Đúng cả hai thì cộng vào tổng.",
            )
        },
        { r ->
            val a = r.int(10, 40) * 10; val b = a + r.int(30, 60) * 10; val d = r.int(3, 9)
            Problem(
                "Đếm các số từ $a đến $b có chữ số tận cùng là $d và chia hết cho 3. $WRITE",
                "${(a..b).count { it % 10 == d && it % 3 == 0 }}",
                "Chữ số tận cùng của n là phần dư khi chia n cho 10.",
                "Duyệt từng số, kiểm tra 2 điều kiện bằng phép chia lấy dư, đúng cả hai thì tăng biến đếm.",
            )
        },
        { r ->
            val s = r.int(30, 90) * 100
            var n = 0; var sum = 0
            while (sum < s) { n++; sum += n * n }
            Problem(
                "Tìm số nguyên dương n nhỏ nhất để ⟦1^{2} + 2^{2} + … + n^{2} ≥ $s⟧. $WRITE",
                "$n",
                "Dùng vòng lặp while: chưa đủ thì còn cộng tiếp.",
                "Giữ 2 biến: n và tổng hiện tại. Mỗi vòng tăng n rồi cộng n × n. Dừng khi tổng đủ lớn, in n.",
            )
        },
        { r ->
            val n = r.int(12, 24)
            val f = (3..n).fold(1L to 1L) { (x, y), _ -> y to x + y }.second
            Problem(
                "Dãy số 1, 1, 2, 3, 5, 8, … (mỗi số bằng tổng hai số đứng trước). Số thứ $n của dãy là bao nhiêu? $WRITE",
                "$f",
                "Chỉ cần giữ hai số gần nhất, không cần lưu cả dãy.",
                "Lặp ${n - 2} lần: tính tổng hai số, rồi dời số sau thành số trước.",
            )
        },
    )

    // --- 2. Mảng, chuỗi --------------------------------------------------------

    private val WORDS = listOf("HETHONG", "KYLUAT", "THUTHACH", "LAPTRINH", "DAPHUONGTIEN", "VONGLAP", "THANGCAP", "NHATKY", "CHUOIDUNG")

    private val READ_ARRAY: List<(Random) -> Problem> = listOf(
        { r ->
            val a = r.array(r.int(5, 7), 1, 12)
            Problem(
                READ, "${a.withIndex().sumOf { (i, v) -> if (i % 2 == 0) v else -v }}",
                "Chỉ số mảng bắt đầu từ 0. Xét xem ô nào được cộng, ô nào bị trừ.",
                "Ô có chỉ số chẵn được cộng, chỉ số lẻ bị trừ. Viết thành một phép tính dài rồi tính.",
                c = cMain("int a[] = {${a.joinToString(", ")}};\nint s = 0;\nfor (int i = 0; i < ${a.size}; i++)\n    if (i % 2 == 0) s += a[i];\n    else s -= a[i];\nprintf(\"%d\", s);"),
                python = "a = [${a.joinToString(", ")}]\ns = 0\nfor i in range(len(a)):\n    if i % 2 == 0:\n        s += a[i]\n    else:\n        s -= a[i]\nprint(s)",
            )
        },
        { r ->
            val a = r.distinctArray(6, 2, 30)
            val p = a.indexOf(a.max())
            Problem(
                READ, "${a.max() + p}",
                "Vòng lặp đang tìm một phần tử đặc biệt và ghi lại vị trí của nó.",
                "m là số lớn nhất, p là chỉ số của nó (đếm từ 0). Kết quả là m + p.",
                c = cMain("int a[] = {${a.joinToString(", ")}};\nint m = a[0], p = 0;\nfor (int i = 1; i < ${a.size}; i++)\n    if (a[i] > m) {\n        m = a[i];\n        p = i;\n    }\nprintf(\"%d\", m + p);"),
                python = "a = [${a.joinToString(", ")}]\nm, p = a[0], 0\nfor i in range(1, len(a)):\n    if a[i] > m:\n        m = a[i]\n        p = i\nprint(m + p)",
            )
        },
        { r ->
            val a = r.array(5, 1, 9).toMutableList()
            val shown = a.joinToString(", ")
            for (i in 1 until a.size) a[i] = a[i] + a[i - 1]
            Problem(
                READ, "${a[3]}",
                "Mỗi ô được cộng thêm giá trị MỚI của ô đứng ngay trước nó.",
                "Cập nhật lần lượt từ trái sang phải: a[1], a[2], a[3]… Sau cùng đọc a[3], tức ô thứ 4.",
                c = cMain("int a[] = {$shown};\nfor (int i = 1; i < 5; i++)\n    a[i] = a[i] + a[i - 1];\nprintf(\"%d\", a[3]);"),
                python = "a = [$shown]\nfor i in range(1, 5):\n    a[i] = a[i] + a[i - 1]\nprint(a[3])",
            )
        },
        { r ->
            val w = WORDS.random(r); val step = r.int(2, 3)
            val out = (w.length - 1 downTo 0 step step).map { w[it] }.joinToString("")
            Problem(
                READ, out,
                "Vòng lặp đi ngược từ ký tự cuối về ký tự đầu.",
                "Đánh số các ký tự từ 0. Bắt đầu ở vị trí ${w.length - 1}, mỗi lần lùi $step vị trí, ghi lại ký tự gặp được.",
                c = cMain("char s[] = \"$w\";\nfor (int i = strlen(s) - 1; i >= 0; i -= $step)\n    printf(\"%c\", s[i]);", include = "string.h"),
                python = "s = \"$w\"\nfor i in range(len(s) - 1, -1, -$step):\n    print(s[i], end=\"\")",
                text = true,
            )
        },
        { r ->
            val m = List(3) { r.array(3, 1, 9) }
            val s = (0..2).sumOf { m[it][it] } - (0..2).sumOf { m[it][2 - it] }
            Problem(
                READ, "$s",
                "Hai chỉ số cho biết ô nào của bảng 3×3 được dùng. Thử i = 0, 1, 2.",
                "a[i][i] là đường chéo chính, a[i][2 − i] là đường chéo phụ. Kết quả là hiệu của hai tổng.",
                c = cMain("int a[3][3] = {{${m[0].joinToString(", ")}}, {${m[1].joinToString(", ")}}, {${m[2].joinToString(", ")}}};\nint s = 0;\nfor (int i = 0; i < 3; i++)\n    s += a[i][i] - a[i][2 - i];\nprintf(\"%d\", s);"),
                python = "a = [[${m[0].joinToString(", ")}], [${m[1].joinToString(", ")}], [${m[2].joinToString(", ")}]]\ns = 0\nfor i in range(3):\n    s += a[i][i] - a[i][2 - i]\nprint(s)",
            )
        },
    )

    private val WRITE_ARRAY: List<(Random) -> Problem> = listOf(
        { r ->
            val a = r.array(12, 5, 99)
            Problem(
                "Cho dãy: ${a.joinToString(", ")}. Đếm số phần tử lớn hơn trung bình cộng của dãy. $WRITE",
                "${a.count { it * a.size > a.sum() }}",
                "Cần 2 lượt duyệt: lượt đầu tính trung bình, lượt sau đếm.",
                "Tính trung bình bằng số thực (hoặc so sánh phần tử × 12 với tổng) để không mất phần lẻ.",
            )
        },
        { r ->
            val a = r.array(12, 5, 60)
            var best = 0
            for (i in 1 until a.size) best = maxOf(best, kotlin.math.abs(a[i] - a[i - 1]))
            Problem(
                "Cho dãy: ${a.joinToString(", ")}. Tìm độ chênh lệch lớn nhất giữa hai phần tử đứng cạnh nhau. $WRITE",
                "$best",
                "Duyệt từ phần tử thứ hai, so với phần tử đứng ngay trước.",
                "Lấy trị tuyệt đối của hiệu, giữ lại giá trị lớn nhất đã gặp.",
            )
        },
        { r ->
            val sentence = listOf(
                "hoc tap moi ngay mot chut se tao nen khac biet lon",
                "ky luat la cau noi giua muc tieu va thanh qua",
                "lap trinh giup ta suy nghi ro rang va tung buoc",
                "an du bua ngu du giac roi moi hoc duoc lau dai",
                "moi lan sai la mot lan hieu bai sau hon truoc",
            ).random(r)
            Problem(
                "Cho chuỗi \"$sentence\". Đếm số nguyên âm (a, e, i, o, u, y) trong chuỗi. $WRITE",
                "${sentence.count { it in "aeiouy" }}",
                "Duyệt từng ký tự của chuỗi, kiểm tra ký tự có nằm trong nhóm nguyên âm không.",
                "Có thể đặt 6 nguyên âm vào một chuỗi khác rồi kiểm tra ký tự có thuộc chuỗi đó. Đúng thì tăng biến đếm.",
            )
        },
        { r ->
            val a = r.array(14, 1, 9)
            Problem(
                "Cho dãy: ${a.joinToString(", ")}. Dãy có bao nhiêu giá trị khác nhau? $WRITE",
                "${a.toSet().size}",
                "Cần nhớ những giá trị đã gặp.",
                "Dùng mảng đánh dấu 10 ô (giá trị từ 1 đến 9), gặp giá trị nào thì đánh dấu ô đó. Cuối cùng đếm số ô đã đánh dấu.",
            )
        },
    )

    // --- 3. Hàm, đệ quy ----------------------------------------------------------

    private val READ_FUNCTION: List<(Random) -> Problem> = listOf(
        { r ->
            val a = r.int(1, 9); val b = r.int(2, 9)
            Problem(
                READ, "${2 * (2 * b + a) + a}",
                "Hàm được gọi 2 lần lồng nhau: tính lần gọi bên trong trước.",
                "Lấy kết quả của lần gọi trong làm đầu vào cho lần gọi ngoài.",
                c = cMain("printf(\"%d\", f(f($b)));", before = "int f(int x) {\n    return 2 * x + $a;\n}"),
                python = "def f(x):\n    return 2 * x + $a\n\nprint(f(f($b)))",
            )
        },
        { r ->
            val n = r.int(7, 14); val step = r.int(2, 3)
            fun f(x: Int): Int = if (x <= 0) 1 else x + f(x - step)
            Problem(
                READ, "${f(n)}",
                "Hàm tự gọi lại chính nó. Tìm điều kiện dừng trước.",
                "Viết chuỗi các lần gọi: f($n) = $n + f(${n - step}), rồi tiếp tục đến khi x ≤ 0 thì trả về 1.",
                c = cMain("printf(\"%d\", f($n));", before = "int f(int x) {\n    if (x <= 0) return 1;\n    return x + f(x - $step);\n}"),
                python = "def f(x):\n    if x <= 0:\n        return 1\n    return x + f(x - $step)\n\nprint(f($n))",
            )
        },
        { r ->
            val g = r.int(3, 12); val a = g * r.int(5, 9); val b = g * r.int(2, 4)
            tailrec fun gcd(x: Int, y: Int): Int = if (y == 0) x else gcd(y, x % y)
            Problem(
                READ, "${gcd(a, b)}",
                "Đây là một thuật toán rất nổi tiếng với hai số nguyên dương.",
                "Mỗi lần gọi thay (a, b) bằng (b, a chia lấy dư b). Dừng khi b = 0 và trả về a.",
                c = cMain("printf(\"%d\", g($a, $b));", before = "int g(int a, int b) {\n    if (b == 0) return a;\n    return g(b, a % b);\n}"),
                python = "def g(a, b):\n    if b == 0:\n        return a\n    return g(b, a % b)\n\nprint(g($a, $b))",
            )
        },
        { r ->
            val a = r.int(1, 3); val n = r.int(4, 6)
            fun f(x: Int): Int = if (x < 2) a else f(x - 1) + 2 * f(x - 2)
            Problem(
                READ, "${f(n)}",
                "Tính từ dưới lên: biết f(0) và f(1) thì tính được f(2), rồi f(3)…",
                "Lập bảng x = 0, 1, 2, …, $n. Mỗi ô bằng ô trước cộng 2 lần ô trước nữa.",
                c = cMain("printf(\"%d\", f($n));", before = "int f(int x) {\n    if (x < 2) return $a;\n    return f(x - 1) + 2 * f(x - 2);\n}"),
                python = "def f(x):\n    if x < 2:\n        return $a\n    return f(x - 1) + 2 * f(x - 2)\n\nprint(f($n))",
            )
        },
        { r ->
            val a = r.int(2, 9); val b = r.int(2, 9)
            Problem(
                READ, "${a + (a + b)}",
                "Biến x bên trong hàm là bản sao, đổi nó không làm đổi biến a bên ngoài.",
                "Tính giá trị hàm trả về, rồi cộng với giá trị của a lúc in ra (chú ý a có đổi không).",
                c = cMain("int a = $a;\nint k = f(a);\nprintf(\"%d\", a + k);", before = "int f(int x) {\n    x = x + $b;\n    return x;\n}"),
                python = "def f(x):\n    x = x + $b\n    return x\n\na = $a\nk = f(a)\nprint(a + k)",
            )
        },
    )

    private val WRITE_FUNCTION: List<(Random) -> Problem> = listOf(
        { r ->
            val a = r.int(5, 30) * 10; val b = a + r.int(20, 50) * 10
            Problem(
                "Viết hàm kiểm tra số nguyên tố, rồi đếm các số nguyên tố từ $a đến $b. $WRITE",
                "${(a..b).count { isPrime(it) }}",
                "Hàm trả về đúng hoặc sai cho một số; chương trình chính duyệt từ $a đến $b và đếm.",
                "Trong hàm: số nhỏ hơn 2 là sai; thử chia cho các số i từ 2 khi i × i ≤ n, chia hết thì trả về sai ngay.",
            )
        },
        { r ->
            val n = r.int(10, 80) * 10; val s = r.int(12, 18)
            Problem(
                "Viết hàm tính tổng các chữ số của một số, rồi tìm số nhỏ nhất lớn hơn $n có tổng chữ số bằng $s. $WRITE",
                "${generateSequence(n + 1) { it + 1 }.first { digitSum(it) == s }}",
                "Hàm tách từng chữ số bằng % 10 và / 10. Chương trình chính thử lần lượt các số sau $n.",
                "Dùng while: bắt đầu từ ${n + 1}, chưa đúng tổng $s thì tăng thêm 1.",
            )
        },
        { r ->
            val n = r.int(8, 14); val k = r.int(3, 5)
            fun c(a: Int, b: Int): Int = if (b == 0 || b == a) 1 else c(a - 1, b - 1) + c(a - 1, b)
            Problem(
                "Viết hàm đệ quy tính số cách chọn $k phần tử từ $n phần tử. $WRITE",
                "${c(n, k)}",
                "Dùng công thức Pascal: chọn k từ n = chọn k − 1 từ n − 1, cộng chọn k từ n − 1.",
                "Điều kiện dừng: k = 0 hoặc k = n thì trả về 1. Còn lại trả về tổng của hai lần gọi.",
            )
        },
        { r ->
            val a = r.int(10, 40) * 10; val b = a + r.int(20, 50) * 10
            Problem(
                "Viết hàm tìm số viết ngược của một số (ví dụ 123 → 321), rồi đếm các số từ $a đến $b mà viết ngược lại vẫn bằng chính nó. $WRITE",
                "${(a..b).count { "$it" == "$it".reversed() }}",
                "Số viết ngược: lấy dần chữ số cuối, nhân kết quả cũ với 10 rồi cộng vào.",
                "Giữ lại số ban đầu để so sánh, vì vòng lặp tách chữ số làm số bị thay đổi.",
            )
        },
    )

    // --- 4. Thuật toán nhỏ ---------------------------------------------------------

    private val READ_ALGORITHM: List<(Random) -> Problem> = listOf(
        { r ->
            val a = r.distinctArray(5, 1, 20)
            var swaps = 0
            for (i in a.indices) for (j in i + 1 until a.size) if (a[i] > a[j]) swaps++
            Problem(
                READ, "$swaps",
                "Đây là sắp xếp nổi bọt. Biến d đếm số lần đổi chỗ.",
                "Số lần đổi chỗ bằng số cặp đang đứng ngược thứ tự (số lớn đứng trước số nhỏ). Đếm các cặp đó.",
                c = cMain("int a[] = {${a.joinToString(", ")}}, d = 0;\nfor (int i = 0; i < 5; i++)\n    for (int j = 0; j < 4 - i; j++)\n        if (a[j] > a[j + 1]) {\n            int t = a[j];\n            a[j] = a[j + 1];\n            a[j + 1] = t;\n            d++;\n        }\nprintf(\"%d\", d);"),
                python = "a = [${a.joinToString(", ")}]\nd = 0\nfor i in range(5):\n    for j in range(4 - i):\n        if a[j] > a[j + 1]:\n            a[j], a[j + 1] = a[j + 1], a[j]\n            d += 1\nprint(d)",
            )
        },
        { r ->
            val a = r.distinctArray(11, 1, 60).sorted(); val x = a.random(r)
            var lo = 0; var hi = a.size - 1; var d = 0
            while (lo <= hi) {
                val mid = (lo + hi) / 2
                d++
                if (a[mid] == x) break
                if (a[mid] < x) lo = mid + 1 else hi = mid - 1
            }
            Problem(
                READ, "$d",
                "Đây là tìm kiếm nhị phân. Biến d đếm số lần nhìn vào giữa.",
                "Lập bảng l, h, m cho từng vòng. So a[m] với x để biết bỏ nửa nào, dừng khi bằng nhau.",
                c = cMain("int a[] = {${a.joinToString(", ")}};\nint x = $x, l = 0, h = ${a.size - 1}, d = 0;\nwhile (l <= h) {\n    int m = (l + h) / 2;\n    d++;\n    if (a[m] == x) break;\n    if (a[m] < x) l = m + 1;\n    else h = m - 1;\n}\nprintf(\"%d\", d);"),
                python = "a = [${a.joinToString(", ")}]\nx, l, h, d = $x, 0, ${a.size - 1}, 0\nwhile l <= h:\n    m = (l + h) // 2\n    d += 1\n    if a[m] == x:\n        break\n    if a[m] < x:\n        l = m + 1\n    else:\n        h = m - 1\nprint(d)",
            )
        },
        { r ->
            val a = r.array(7, -9, 9).let { if (it.all { v -> v <= 0 }) it.map { v -> -v + 1 } else it }
            var cur = 0; var best = 0
            a.forEach { cur = maxOf(0, cur + it); best = maxOf(best, cur) }
            Problem(
                READ, "$best",
                "cur về 0 mỗi khi bị âm, best giữ giá trị lớn nhất của cur.",
                "Đi từ trái sang phải, ghi cur sau mỗi phần tử. Đáp án là số lớn nhất trong các số vừa ghi.",
                c = cMain("int a[] = {${a.joinToString(", ")}};\nint cur = 0, best = 0;\nfor (int i = 0; i < 7; i++) {\n    cur += a[i];\n    if (cur < 0) cur = 0;\n    if (cur > best) best = cur;\n}\nprintf(\"%d\", best);"),
                python = "a = [${a.joinToString(", ")}]\ncur = best = 0\nfor v in a:\n    cur += v\n    if cur < 0:\n        cur = 0\n    if cur > best:\n        best = cur\nprint(best)",
            )
        },
        { r ->
            val a = r.int(2, 5); val n = r.int(5, 12); val m = r.int(7, 13)
            var x = 1 % m
            repeat(n) { x = x * a % m }
            Problem(
                READ, "$x",
                "Mỗi vòng nhân với $a rồi lấy dư cho $m, nên kết quả luôn nhỏ hơn $m.",
                "Ghi lại giá trị của x sau từng vòng, đủ $n vòng. Nếu thấy x lặp lại giá trị cũ thì dùng chu kỳ để đi nhanh.",
                c = cMain("int x = 1;\nfor (int i = 0; i < $n; i++)\n    x = x * $a % $m;\nprintf(\"%d\", x);"),
                python = "x = 1\nfor i in range($n):\n    x = x * $a % $m\nprint(x)",
            )
        },
    )

    private val WRITE_ALGORITHM: List<(Random) -> Problem> = listOf(
        { r ->
            val n = r.int(10, 25)
            val ways = LongArray(n + 1)
            ways[0] = 1
            for (i in 1..n) ways[i] = ways[i - 1] + (if (i >= 2) ways[i - 2] else 0) + (if (i >= 3) ways[i - 3] else 0)
            Problem(
                "Một cầu thang có $n bậc, mỗi bước được leo 1, 2 hoặc 3 bậc. Có bao nhiêu cách leo khác nhau? $WRITE",
                "${ways[n]}",
                "Bước cuối cùng chỉ có thể là 1, 2 hoặc 3 bậc.",
                "Gọi f(i) là số cách leo tới bậc i. f(i) bằng tổng của f(i − 1), f(i − 2), f(i − 3). Bắt đầu với f(0) = 1.",
            )
        },
        { r ->
            val n = r.int(20, 60)
            val ways = IntArray(n + 1)
            ways[0] = 1
            for (coin in listOf(1, 2, 5, 10)) for (i in coin..n) ways[i] += ways[i - coin]
            Problem(
                "Có bao nhiêu cách đổi $n nghìn đồng bằng các tờ 1, 2, 5, 10 nghìn (không tính thứ tự)? $WRITE",
                "${ways[n]}",
                "Xét lần lượt từng loại tờ tiền để không đếm trùng thứ tự.",
                "Mảng cách[0..$n], cách[0] = 1. Với mỗi loại tờ t: duyệt i từ t đến $n, cộng cách[i − t] vào cách[i].",
            )
        },
        { r ->
            val a = r.array(12, 1, 40)
            val len = IntArray(a.size)
            for (i in a.indices) len[i] = 1 + ((0 until i).filter { a[it] < a[i] }.maxOfOrNull { len[it] } ?: 0)
            Problem(
                "Cho dãy: ${a.joinToString(", ")}. Tìm độ dài dãy con tăng dài nhất (giữ nguyên thứ tự, không cần liền nhau, mỗi số lớn hơn hẳn số trước). $WRITE",
                "${len.max()}",
                "Với mỗi vị trí i, tính độ dài dãy tăng dài nhất kết thúc đúng tại i.",
                "Muốn kết thúc tại i, nối vào sau một vị trí j < i có giá trị nhỏ hơn. Chọn j có độ dài lớn nhất rồi cộng 1.",
            )
        },
        { r ->
            val a = r.array(14, 1, 20); val k = r.int(15, 25)
            var pairs = 0
            for (i in a.indices) for (j in i + 1 until a.size) if (a[i] + a[j] == k) pairs++
            Problem(
                "Cho dãy: ${a.joinToString(", ")}. Có bao nhiêu cặp vị trí i < j mà tổng hai số bằng $k? $WRITE",
                "$pairs",
                "Hai vòng lặp lồng nhau, vòng trong bắt đầu từ i + 1.",
                "Bắt đầu vòng trong từ i + 1 để mỗi cặp chỉ đếm một lần. Tổng bằng $k thì tăng biến đếm.",
            )
        },
        { r ->
            val rows = r.int(4, 8); val cols = r.int(4, 8)
            val g = Array(rows) { IntArray(cols) { 1 } }
            for (i in 1 until rows) for (j in 1 until cols) g[i][j] = g[i - 1][j] + g[i][j - 1]
            Problem(
                "Bảng ô vuông $rows hàng, $cols cột. Đi từ ô góc trên bên trái đến ô góc dưới bên phải, mỗi bước chỉ sang phải hoặc xuống dưới. Có bao nhiêu đường đi? $WRITE",
                "${g[rows - 1][cols - 1]}",
                "Muốn tới một ô thì bước trước đó phải ở ô bên trái hoặc ô bên trên.",
                "Lập bảng số đường đi: hàng đầu và cột đầu bằng 1, các ô còn lại bằng tổng ô trên và ô trái.",
            )
        },
    )
}
