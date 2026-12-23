package vn.hethong.core

import kotlin.random.Random
import kotlinx.serialization.Serializable

/** Bảy loại thử thách (mục 12.9). */
@Serializable
enum class ChallengeType(val label: String, val minutes: Int, val gates: Int = 4, val about: String) {
    TOAN("Toán tổng hợp", 30, about = "Bài một bước → nhiều bước → trộn chương → biến đổi khéo"),
    LAP_TRINH("Lập trình", 40, about = "Vòng lặp → mảng, chuỗi → hàm, đệ quy → thuật toán nhỏ"),
    THE_LUC("Thể lực tổng hợp", 15, gates = 3, about = "3 bài nhẹ × 1 hiệp → thêm bài, thêm số lần"),
    TIENG_ANH("Tiếng Anh", 20, about = "Từ vựng → ngữ pháp → dịch câu → viết đoạn 5 câu"),
    TRIET("Triết", 20, about = "Khái niệm → so sánh, giải thích → vận dụng → tổng hợp"),
    VE("Vẽ nhanh", 30, about = "Phối cảnh 1 điểm → 2 điểm → bố cục sáng tối → chất liệu"),
    GO_PHIM("Gõ phím", 10, about = "Đạt tốc độ nền → +3 → +6 → +9 từ/phút, đúng từ 95%"),
    ;

    /** Qua trọn một ải: +1 Thể lực với loại Thể lực, +1 Trí tuệ với các loại khác. */
    val stat: Stats get() = if (this == THE_LUC) Stats(strength = 1) else Stats(wisdom = 1)

    companion object {
        /** Bảng quay ngẫu nhiên: 9 = người chơi tự chọn. */
        fun ofDigit(digit: Int): ChallengeType? = when (digit) {
            0, 1 -> TOAN
            2, 3 -> LAP_TRINH
            4 -> THE_LUC
            5 -> TIENG_ANH
            6 -> TRIET
            7 -> VE
            8 -> GO_PHIM
            else -> null
        }
    }
}

@Serializable
data class GateScore(val right: Int, val total: Int, val xp: Int) {
    val full: Boolean get() = right == total
}

@Serializable
data class Challenge(
    val type: ChallengeType,
    val date: String,
    val startMs: Long,
    val startElapsed: Long = -1,
    val startMinute: Int,
    /** Phút cộng thêm bằng Thẻ chờ đợi. */
    val extraMinutes: Int = 0,
    val gate: Int = 1,
    val tasks: List<Exercise>,
    val solved: Set<Int> = emptySet(),
    val passed: List<GateScore> = emptyList(),
    val xp: Int = 0,
    val stats: Stats = Stats(),
    val finished: Boolean = false,
    /** Hạt giống sinh đề, để mở lại app vẫn ra đúng đề cũ. */
    val seed: Long = 0,
) {
    val budgetMinutes: Int get() = type.minutes + extraMinutes

    fun leftMs(now: Moment): Long {
        val wall = now.epochMs - startMs
        val real = if (startElapsed >= 0 && now.elapsedMs >= startElapsed) now.elapsedMs - startElapsed else wall
        return budgetMinutes * 60_000L - real.coerceAtLeast(0)
    }

    fun over(now: Moment): Boolean = finished || leftMs(now) <= 0

    /** "ải 1: 3/3 (+15) · ải 2: 2/4 (+20)" */
    val summary: String
        get() {
            val all = passed + if (finished && passed.size == gate) emptyList() else listOf(GateScore(solved.size, tasks.size, solved.size * pointsAt(gate)))
            return all.withIndex().filter { (i, g) -> i == 0 || g.right > 0 }
                .joinToString(" · ") { (i, g) -> "ải ${i + 1}: ${g.right}/${g.total} (+${g.xp})" }
        }

    companion object {
        /** Ải 1 có 3 thử thách, mỗi ải sau thêm 1. */
        fun tasksAt(gate: Int): Int = gate + 2

        /** 5 XP mỗi thử thách, nhân đôi qua mỗi ải. */
        fun pointsAt(gate: Int): Int = 5 shl (gate - 1)
    }
}

/** Sinh đề cho buổi học, câu hỏi nhanh, hình phạt 4 và thử thách. */
object Lessons {
    fun math(chapter: MathChapter, count: Int, rnd: Random) = MathBank.lesson(chapter, count, rnd)

    fun code(chapter: CodeChapter, count: Int, language: CodeLanguage, rnd: Random) = CodeBank.lesson(chapter, count, language, rnd)

    /** Hình phạt 4: giải thêm bài Toán hoặc lập trình, mức vừa sức. */
    fun penalty(count: Int, subject: Subject, language: CodeLanguage, rnd: Random): List<Exercise> =
        if (subject == Subject.LAP_TRINH) {
            MathBank.distinct(List(count) { { CodeBank.lesson(CodeChapter.entries[rnd.nextInt(3)], 2, language, rnd).first() } })
        } else {
            MathBank.distinct(List(count) { i -> { MathBank.exercise(MathChapter.entries[rnd.nextInt(4)], 1 + i % 2, rnd) } })
        }

    /** Câu hỏi nhanh sau buổi học môn không cố định đáp án. null nếu môn không có bộ câu hỏi. */
    fun quick(subject: Subject, rnd: Random): Exercise? {
        val pool = when (subject) {
            Subject.TRIET -> PhilosophyBank.CONCEPTS + PhilosophyBank.COMPARE + PhilosophyBank.APPLY
            Subject.VE -> ArtBank.DRAWING
            Subject.DO_HOA -> ArtBank.GRAPHICS
            else -> return null
        }
        return choice(pool.random(rnd), subject, "Câu hỏi nhanh", 1, rnd)
    }

    internal fun choice(c: Choice, subject: Subject, chapter: String, level: Int, rnd: Random) = Exercise(
        subject = subject, chapter = chapter, level = level, prompt = c.ask, format = AnswerFormat.CHOICE,
        answers = listOf(c.right), choices = (listOf(c.right) + c.wrong).shuffled(rnd),
    )

    /** Đề cho một ải. */
    fun gate(type: ChallengeType, gate: Int, language: CodeLanguage, typingBase: Int, rnd: Random): List<Exercise> {
        val count = Challenge.tasksAt(gate)
        return when (type) {
            ChallengeType.TOAN -> MathBank.gate(gate, count, rnd)
            ChallengeType.LAP_TRINH -> CodeBank.gate(gate, count, language, rnd)
            ChallengeType.TRIET -> PhilosophyBank.ofGate(gate).shuffled(rnd).take(count)
                .map { choice(it, Subject.TRIET, "Triết", gate, rnd) }
            ChallengeType.TIENG_ANH -> english(gate, count, rnd)
            ChallengeType.VE -> ArtBank.TASKS[gate - 1].shuffled(rnd).take(count).map {
                Exercise(
                    subject = Subject.VE, chapter = "Vẽ nhanh", level = gate, prompt = it, format = AnswerFormat.PHOTO,
                    criteria = ArtBank.CRITERIA[gate - 1],
                )
            }
            ChallengeType.THE_LUC -> physical(gate, count, rnd)
            ChallengeType.GO_PHIM -> EnglishBank.TYPING.shuffled(rnd).take(count).map {
                Exercise(
                    subject = Subject.KHAC, chapter = "Gõ phím", level = gate, prompt = it, format = AnswerFormat.TYPING,
                    target = typingBase + 3 * (gate - 1),
                )
            }
        }
    }

    private fun english(gate: Int, count: Int, rnd: Random): List<Exercise> = when (gate) {
        1 -> EnglishBank.WORDS.shuffled(rnd).take(count).map { (vi, en) ->
            Exercise(Subject.TIENG_ANH, "Từ vựng", gate, "Dịch sang tiếng Anh: $vi", AnswerFormat.TEXT, answers = en)
        }
        2 -> EnglishBank.GRAMMAR.shuffled(rnd).take(count).map { choice(it, Subject.TIENG_ANH, "Ngữ pháp", gate, rnd) }
        3 -> EnglishBank.SENTENCES.shuffled(rnd).take(count).map { (vi, en) ->
            val words = en.first().trimEnd('.', '?', '!').split(' ').map { it.trim(',') }
            var mixed = words.shuffled(rnd)
            while (mixed == words) mixed = words.shuffled(rnd)
            Exercise(Subject.TIENG_ANH, "Dịch câu", gate, vi, AnswerFormat.WORDS, answers = en, words = mixed)
        }
        else -> {
            // Đoạn 5 câu, mỗi câu là một thử thách, thêm 1 câu chọn từ nối.
            val (topic, words) = EnglishBank.TOPICS.random(rnd)
            words.mapIndexed { i, word ->
                Exercise(
                    Subject.TIENG_ANH, "Viết đoạn", gate,
                    "Viết câu ${i + 1} của đoạn văn về $topic, có dùng \"$word\".",
                    AnswerFormat.ESSAY, criteria = listOf(word),
                )
            } + choice(EnglishBank.LINKERS.random(rnd), Subject.TIENG_ANH, "Từ nối", gate, rnd)
        }
    }

    private val PHYSICAL = listOf(
        Triple("Squat", 10, "lần"), Triple("Hít đất (kiểu đang tập)", 6, "lần"), Triple("Plank", 20, "giây"),
        Triple("Nâng hông nằm ngửa", 10, "lần"), Triple("Siêu nhân", 8, "lần"), Triple("Chùng chân tại chỗ", 6, "lần mỗi chân"),
        Triple("Nhón gót", 15, "lần"), Triple("Bọ chết", 6, "lần mỗi bên"),
    )

    private fun physical(gate: Int, count: Int, rnd: Random): List<Exercise> =
        PHYSICAL.shuffled(rnd).take(count).map { (name, base, unit) ->
            val goal = base + (gate - 1) * if (unit == "giây") 5 else 3
            Exercise(
                Subject.KHAC, "Thể lực", gate, "$name: 1 hiệp × $goal $unit", AnswerFormat.REPS, target = goal,
                criteria = listOf("Đúng tư thế, còn sức làm thêm 2–3 lần"),
            )
        }
}
