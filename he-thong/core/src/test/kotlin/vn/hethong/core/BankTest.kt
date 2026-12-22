package vn.hethong.core

import java.io.File
import kotlin.random.Random
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ngân hàng đề: đề nào giao ra cũng phải đọc được, chấm được và không lộ đáp số. */
class BankTest {
    private fun checkCommon(e: Exercise) {
        MathMarkup.split(e.prompt).forEach { (math, text) -> if (math) MathMarkup.parse(text) }
        assertTrue(e.prompt, MathMarkup.plain(e.prompt).isNotBlank())
        when (e.format) {
            AnswerFormat.NUMBER -> {
                assertTrue("${e.prompt} → ${e.answers}", Fraction.parse(e.answers.single()) != null)
                assertTrue(e.isRight(e.answers.single()))
                assertFalse(e.isRight(""))
                assertFalse(e.isRight("987654321"))
            }
            AnswerFormat.CHOICE -> {
                assertTrue(e.prompt, e.answers.single() in e.choices)
                assertEquals("Trùng lựa chọn: ${e.prompt} ${e.choices}", e.choices.size, e.choices.toSet().size)
                assertTrue(e.prompt, e.choices.size in 3..4)
            }
            AnswerFormat.TEXT, AnswerFormat.WORDS -> e.answers.forEach { assertTrue(it, e.isRight(it)) }
            else -> Unit
        }
    }

    @Test
    fun `buoi hoc Toan va lap trinh sinh de hop le`() {
        val rnd = Random(20261128)
        repeat(300) {
            MathChapter.entries.forEach { chapter ->
                val lesson = Lessons.math(chapter, 3 + it % 3, rnd)
                assertEquals(3 + it % 3, lesson.size)
                assertEquals("Trùng đề", lesson.size, lesson.map { e -> e.prompt + e.code }.toSet().size)
                lesson.forEach(::checkCommon)
                lesson.forEach { e -> assertTrue(e.hint1.isNotBlank() && e.hint2.isNotBlank()) }
            }
            CodeChapter.entries.forEach { chapter ->
                CodeLanguage.entries.forEach { language ->
                    val lesson = Lessons.code(chapter, 2 + it % 2, language, rnd)
                    assertEquals(2 + it % 2, lesson.size)
                    lesson.forEach(::checkCommon)
                }
            }
        }
    }

    @Test
    fun `moi ai cua moi loai thu thach du so thu thach`() {
        val rnd = Random(7)
        ChallengeType.entries.forEach { type ->
            for (gate in 1..type.gates) repeat(60) {
                val tasks = Lessons.gate(type, gate, CodeLanguage.entries[it % 2], 40, rnd)
                assertEquals("${type.label} ải $gate", Challenge.tasksAt(gate), tasks.size)
                assertEquals("${type.label} ải $gate trùng đề", tasks.size, tasks.map { e -> e.prompt + e.code }.toSet().size)
                tasks.forEach(::checkCommon)
            }
        }
    }

    @Test
    fun `cau xep chu luon xep duoc`() {
        EnglishBank.SENTENCES.forEach { (vi, en) ->
            val e = Exercise(Subject.TIENG_ANH, "Dịch câu", 3, vi, AnswerFormat.WORDS, answers = en, words = en.first().trimEnd('.', '?', '!').split(' ').map { it.trim(',') })
            assertTrue("$vi: ${e.words}", e.isRight(e.words.joinToString(" ")))
        }
        EnglishBank.GRAMMAR.forEach { assertEquals("${it.ask}", 1 + it.wrong.size, (it.wrong.toList() + it.right).toSet().size) }
    }

    @Test
    fun `cham dap so nhan nhieu cach viet`() {
        fun e(answer: String) = Exercise(Subject.TOAN, "", 1, "", AnswerFormat.NUMBER, answers = listOf(answer))
        assertTrue(e("3/2").isRight("1,5"))
        assertTrue(e("3/2").isRight(" 6/4 "))
        assertTrue(e("-2").isRight("−2"))
        assertTrue(e("12345").isRight("12.345"))
        assertTrue(e("1/8").isRight("0.125"))
        assertFalse(e("1/3").isRight("0,33"))
        assertFalse(e("5").isRight("5/0"))
        assertFalse(e("5").isRight("năm"))
    }

    @Test
    fun `cau tieng Anh tu viet duoc kiem tra`() {
        assertEquals(emptyList<String>(), sentenceProblems("I usually study in the library after class.", listOf("library")))
        assertEquals(3, sentenceProblems("i study", listOf("library")).size - 1)
        assertTrue(sentenceProblems("I I I I I I I library.", listOf("library")).any { "lặp" in it })
    }

    @Test
    fun `mon an - doc cau ghi mon`() {
        fun kcal(text: String) = Foods.parse(text).also { assertEquals("$text → ${it.unknown}", 0, it.unknown.size) }.kcal
        assertEquals(230, kcal("1 hộp sữa + 1 chuối"))
        assertEquals(230, kcal("1 hop sua + 1 chuoi"))
        assertEquals(260, kcal("200 g cơm"))
        assertEquals(300, kcal("1,5 chén cơm"))
        assertEquals(400, kcal("cơm 2 chén"))
        assertEquals(450, kcal("ổ bánh mì trứng"))
        assertEquals(kcal("bánh mì trứng") + kcal("1 hộp sữa"), kcal("bánh mì trứng và 1 hộp sữa"))
        assertEquals(listOf("món lạ"), Foods.parse("món lạ, 2 trứng").unknown)
        assertEquals("Cơm mẹ nấu", Foods.parse("cơm mẹ nấu", listOf(SavedDish("Cơm mẹ nấu", 720, true))).portions.single().name)
        assertEquals("550–750", Foods.rangeText(650))
        // Mục 7.2: số của tài liệu gốc.
        val by = Foods.ALL.associateBy { it.name }
        assertEquals(200, by.getValue("Cơm trắng").kcal)
        assertTrue(Foods.ALL.all { it.kcal in 5..1200 })
        assertEquals(Foods.ALL.size, by.size)
    }

    /** Xuất đề ra file để soát bằng công cụ độc lập (chỉ chạy khi đặt biến môi trường DUMP). */
    @Test
    fun `xuat de de soat ngoai`() {
        val out = System.getenv("DUMP") ?: return
        val rnd = Random(99)
        val json = Json { encodeDefaults = true }
        val math = buildList {
            MathChapter.entries.forEach { c -> for (level in 1..4) repeat(120) { add(MathBank.exercise(c, level, rnd)) } }
            for (gate in 1..4) repeat(40) { addAll(MathBank.gate(gate, gate + 2, rnd)) }
        }
        val code = buildList {
            CodeLanguage.entries.forEach { l ->
                CodeChapter.entries.forEach { c -> repeat(120) { addAll(CodeBank.lesson(c, 3, l, rnd)) } }
                for (gate in 1..4) repeat(40) { addAll(CodeBank.gate(gate, gate + 2, l, rnd)) }
            }
        }
        File(out, "math.json").writeText(json.encodeToString(ListSerializer(Exercise.serializer()), math.distinctBy { it.prompt }))
        File(out, "code.json").writeText(json.encodeToString(ListSerializer(Exercise.serializer()), code.distinctBy { it.prompt + it.code }))
    }
}
