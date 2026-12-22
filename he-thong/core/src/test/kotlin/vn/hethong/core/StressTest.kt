package vn.hethong.core

import java.time.LocalDate
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Bấm lung tung như người chơi thật hay làm: sai giờ, sai thứ tự, bỏ dở, nghỉ vài ngày, gõ lệnh linh tinh.
 * Không quan tâm kết quả đúng luật hay không (đã có bài kiểm tra riêng), chỉ cần app không bao giờ hỏng.
 */
class StressTest {
    private val typed = listOf(
        "check", "check ăn", "check ăn trưa – 2 chén cơm, 1 trứng", "check ăn phụ 1 – 1 hộp sữa + 1 chuối", "an 200 g com, 2 trung", "check ăn sáng – ăn lúc 7:00, bánh mì",
        "bắt đầu học Toán – đạo hàm", "bắt đầu học Vẽ", "bắt đầu phụ lập trình – vòng lặp", "xong", "xong học", "xong phụ", "check tiếng anh", "deadline Vẽ", "deadline",
        "check vận động – đá bóng 30 phút", "vận động", "bắt đầu tập", "xong tập – hít đất 2×10, squat 2×15", "hoãn Tiếng Anh – ôn thi", "hoãn vận động", "ốm – sốt", "hết ốm", "chóng mặt",
        "xong phạt 6", "xong phạt", "xong vùng phạt", "cân 50,5", "cân", "check cuối ngày", "tổng kết", "dùng thẻ thử thách Toán", "dùng thẻ thử thách ngẫu nhiên", "dùng thẻ gợi ý 1", "gợi ý tiếp",
        "dùng thẻ chờ đợi phạt 6", "dùng thẻ miễn phạt 9", "chọn thưởng thẻ hoãn", "chọn thưởng thẻ miễn phạt", "bxh", "vì sao Ethan bị trừ điểm", "vật phẩm", "chỉ số", "trạng thái", "nhiệm vụ",
        "22/12", "31/2", "abc xyz", "–", "", "   ", "check ăn – – –", "xong phạt 99", "cân 9999", "dùng thẻ", "hôm nay trời đẹp quá", "💤📖", "check ăn trưa\nxong học\nbxh", "luật",
    )

    private fun act(g: Game, r: Random): String {
        val s = g.s
        fun photos() = if (r.nextInt(5) == 0) emptyList() else listOf(if (r.nextInt(6) == 0) "anh-cu" else "anh${r.nextInt()}")
        fun <T> any(list: List<T>): T = list[r.nextInt(list.size)]
        return when (r.nextInt(34)) {
            0, 1 -> { g.openDay(); "mở ngày" }
            in 2..5 -> { val m = any(Meal.entries); g.checkMeal(m, r.nextInt(0, 1400), "món", r.nextBoolean(), if (r.nextInt(3) == 0) r.nextInt(0, 1440) else null); "ăn $m" }
            6 -> { val m = any(Meal.entries); g.undoMeal(m); "xóa bữa $m" }
            7 -> { g.checkExtra(r.nextInt(0, 600), "bữa bù"); "bữa bù" }
            in 8..10 -> {
                val kind = any(SessionKind.entries)
                g.startStudy(StudyRequest(kind = kind, subject = any(Subject.entries), topic = "", count = r.nextInt(0, 9), ownCount = if (r.nextInt(3) == 0) r.nextInt(0, 12) else 0, deadline = r.nextInt(5) == 0))
                "bắt đầu $kind"
            }
            11, 12 -> {
                s.sessions.forEach { live -> live.exercises.forEachIndexed { i, e -> if (r.nextInt(4) > 0) g.answer(live.kind, i, if (r.nextBoolean()) e.answers.first() else any(listOf("", "7", "abc", "1/2", "-0,5", "x^2"))) } }
                g.finishStudy(photos()); "xong buổi"
            }
            13 -> { s.sessions.firstOrNull()?.let { g.cancelSession(it) }; "bỏ buổi" }
            14 -> { g.checkEnglish(photos(), r.nextBoolean()); "tiếng anh" }
            15 -> { g.answerQuick(any(MissionId.entries), any(listOf("A", "đúng", "", "0"))); "câu hỏi nhanh" }
            16 -> { g.setDeadline(if (r.nextBoolean()) any(Subject.entries) else null); "deadline" }
            17, 18 -> { g.checkMove(any(MoveKind.entries), "vận động", r.nextInt(0, 200), r.nextInt(0, 9)); "vận động" }
            19 -> { val plan = any(WorkoutPlan.entries); g.finishWorkout(Workouts.DRILLS.filter { it.plan == plan }.associate { d -> d.id to List(r.nextInt(0, 5)) { r.nextInt(0, 40) } }, r.nextInt(0, 90)); "buổi tập $plan" }
            20 -> { val m = any(MissionId.entries); g.defer(m, any(listOf("", "ôn thi"))); "hoãn $m" }
            21 -> { if (r.nextInt(3) == 0) g.reportSick("sốt") else if (r.nextBoolean()) g.recover() else g.reportUnwell(); "ốm" }
            22, 23 -> {
                s.penalties.lastOrNull { it.waiting }?.let { p ->
                    g.startPenalty(p.id, any(listOf(Subject.TOAN, Subject.LAP_TRINH)), photos())
                    g.s.penalty(p.id)?.exercises?.indices?.forEach { i -> g.answerPenalty(p.id, i, "7") }
                    g.finishPenalty(p.id, photos(), any(listOf("", "một hai ba", "Vì lười.\nDậy sớm hơn.\nĐặt giờ.")))
                }
                "thẻ phạt"
            }
            24 -> { g.closeZone(); "đóng vùng phạt" }
            25 -> { g.chooseReward(any(Item.entries)); "chọn thưởng" }
            26 -> { s.penalties.firstOrNull { it.waiting }?.let { g.pardon(it.id) }; g.hint(r.nextInt(-1, 6), r.nextBoolean()); "vật phẩm" }
            27 -> { s.waitTargets(g.now).forEach { (target, _) -> g.useWait(target) }; "thẻ chờ đợi" }
            28 -> { g.startChallenge(any(ChallengeType.entries), if (r.nextBoolean()) s.rollChallenge(g.now) else null); "thử thách" }
            29 -> {
                g.s.challenge?.let { c -> repeat(3) { g.submitTask(r.nextInt(-1, 7), any(listOf("7", "", "abc", c.type.label)), photos()) } }
                if (r.nextInt(4) == 0) g.stopChallenge()
                if (r.nextInt(4) == 0) g.dismissChallenge()
                "làm thử thách"
            }
            30 -> { g.weigh(r.nextInt(300, 900) / 10.0); "cân" }
            31 -> {
                val day = if (r.nextInt(3) == 0) g.today.minusDays(r.nextLong(0, 3)) else g.today
                val q = g.s.nightQuestions(day)
                g.s.previewNight(day, NightAnswers(), g.now)
                g.closeDay(day, if (r.nextInt(3) == 0) NightAnswers() else NightAnswers(q.meals.associateWith { MealAnswer(r.nextInt(8) > 0, r.nextInt(0, 900), "món quên check", r.nextBoolean()) }, r.nextBoolean(), "ôn bài"))
                "tổng kết $day"
            }
            32 -> { g.answerGap(r.nextBoolean()); if (g.s.askPhaseTwo) g.answerPhaseTwo(r.nextBoolean()); "trả lời" }
            else -> { val line = any(typed); g.command(line); "gõ \"$line\"" }
        }
    }

    /** Một ngày chơi nghiêm túc, để lên cấp, có vật phẩm và chuỗi ngày hoàn hảo. Việc nào đang bị chặn thì thôi. */
    private fun goodDay(from: GameState, day: LocalDate, r: Random): GameState {
        var state = from
        fun at(minute: Int, block: Game.() -> Unit) {
            val g = Game(state, Moment.at(day.toString(), clockText(minute.coerceIn(0, 1439))))
            g.block()
            state = g.s
            look(state, g.now)
        }
        fun closing(g: Game, date: LocalDate) = g.closeDay(date, NightAnswers(g.s.nightQuestions(date).meals.associateWith { MealAnswer(true, 600, "cơm") }, true, "ôn bài"))
        fun learn(kind: SessionKind, subject: Subject, start: Int) {
            at(start) { startStudy(StudyRequest(kind = kind, subject = subject)) }
            at(start + 46) {
                s.studySession()?.let { live -> live.exercises.forEachIndexed { i, e -> answer(live.kind, i, e.answers.first()) } }
                finishStudy(listOf("anh${r.nextInt()}"))
            }
        }
        val plan = state.plan.day(day)
        at(plan.wake) {
            answerGap(false)
            closing(this, day.minusDays(1))
            s.sessions.forEach { cancelSession(it) }
            openDay()
        }
        Meal.entries.forEach { meal -> at(state.plan.slot(meal).start + 5) { checkMeal(meal, rec.mealTarget(meal), "đủ bữa", true) } }
        state.waitingPenalties.forEach { p ->
            at(15 * 60 + 5) { startPenalty(p.id, photos = listOf("truoc${r.nextInt()}")) }
            at(19 * 60 + 45) {
                s.penalty(p.id)?.exercises?.forEachIndexed { i, e -> answerPenalty(p.id, i, e.answers.first()) }
                finishPenalty(p.id, listOf("sau${r.nextInt()}"), "Vì ngủ quên.\nTối ngủ sớm.\nĐặt hai báo thức.")
            }
        }
        learn(SessionKind.HOC, state.mainSubject(day), plan.study.start)
        if (plan.english) at(plan.study.end + 30) { checkEnglish(listOf("anh${r.nextInt()}")) }
        if (state.hasSide(day)) learn(SessionKind.MON_PHU, Subject.LAP_TRINH, plan.side!!.start + 60)
        at(plan.move.start + 90) { checkMove(MoveKind.DOI_THUONG, "đá bóng", 30) }
        at(plan.nightCheck + 6) { closing(this, today) }
        while (state.rewardsWaiting > 0) at(plan.nightCheck + 8) { chooseReward(listOf(Item.HOAN, Item.THU_THACH, Item.CHO_DOI, Item.GOI_Y)[r.nextInt(4)]) }
        return state
    }

    /** Mọi thứ màn hình cần đọc, gọi hết một lượt. */
    private fun look(s: GameState, now: Moment) {
        val today = now.date
        s.phase(now); s.nextUps(now); s.missions(today); s.missions(today, closing = true)
        s.timeline(today); s.timeline(today.plusDays(1)); s.timeline(today.minusDays(1))
        s.reminders(now.epochMs, now.epochMs + 4 * 86_400_000L)
        s.openingText(now); s.missionsText(now); s.statusText(today); s.itemsText(); s.statsBlock(); s.boardBlock(now); s.logText()
        s.cycleDays(); s.nightQuestions(today); s.nightBlock(today, now); s.waitTargets(now); s.resetWarnings(); s.healthNote()
        s.eatingAdvice(now); s.physicalChallengeBlock(now); s.rollChallenge(now)
        s.waitingPenalties.forEach { s.penaltyBlock(it, now) }
        s.lastReport?.let { r -> s.nightText(r); if (r.resetReason != null) s.resetText(r) }
    }

    private fun sound(s: GameState) {
        assertTrue("XP âm", s.xp >= 0)
        assertTrue("cấp cao nhất thấp hơn cấp đang có", s.topLevel >= s.level)
        assertTrue("số thẻ âm: ${s.items}", s.items.values.all { it >= 0 })
        assertTrue("chỉ số âm: ${s.stats}", s.stats.strength >= 0 && s.stats.wisdom >= 0 && s.stats.discipline >= 0)
        assertTrue("chuỗi âm", s.rightStreak >= 0 && s.perfectStreak >= 0 && s.faultStreak >= 0)
        assertTrue("thẻ phạt sai số", s.penalties.all { it.card in 1..10 && it.times >= 1 })
        assertTrue("quá nhiều buổi cùng lúc", s.sessions.size <= 2)
        assertTrue("người chơi ảo âm điểm", s.race.racers.size == 8 && s.race.racers.all { it.xp >= 0 })
    }

    private fun play(seed: Int, steps: Int): GameState {
        val r = Random(seed)
        val start = LocalDate.of(2026, 12, 22).plusDays(r.nextLong(0, 7))
        var state = GameState.fresh(start, if (r.nextBoolean()) 50.0 else null).let { if (r.nextInt(4) == 0) it.copy(options = it.options.copy(requirePhoto = false, hideKcal = true, mediaSaturday = true)) else it }
        var ms = Moment.at(start.toString(), "06:20").epochMs
        val trail = ArrayDeque<String>()
        repeat(steps) { step ->
            ms += when (r.nextInt(200)) {
                in 0..149 -> r.nextLong(0, 50) * 60_000
                in 150..194 -> r.nextLong(1, 9) * 3_600_000
                in 195..198 -> r.nextLong(1, 3) * 86_400_000
                else -> r.nextLong(3, 15) * 86_400_000
            }
            if (r.nextInt(12) == 0) {
                repeat(r.nextInt(1, 6)) {
                    val day = Moment(ms).date.plusDays(1)
                    try {
                        state = goodDay(state, day, r)
                        sound(state)
                    } catch (e: Throwable) {
                        throw AssertionError("lượt $seed, bước $step, ngày nghiêm túc $day: $e\n${trail.joinToString("\n")}", e)
                    }
                    ms = Moment.at(day.toString(), "22:30").epochMs
                    trail += "$day: ngày nghiêm túc"
                }
            }
            // Thỉnh thoảng điện thoại bị chỉnh lùi giờ.
            val now = Moment(if (r.nextInt(150) == 0) ms - 3 * 3_600_000 else ms)
            try {
                val g = Game(state, now)
                g.settle()
                if (r.nextInt(6) == 0) g.refreshRace()
                trail += "$now: ${act(g, r)}"
                if (trail.size > 8) trail.removeFirst()
                state = g.s
                look(state, now)
                sound(state)
                if (step % 25 == 0) assertEquals("đọc lại file khác lúc ghi", state, StateCodec.decode(StateCodec.encode(state)))
            } catch (e: Throwable) {
                throw AssertionError("lượt $seed, bước $step: $e\n${trail.joinToString("\n")}", e)
            }
        }
        return state
    }

    @Test
    fun `bam lung tung hang tram luot khong hong`() {
        val ends = List(ROUNDS) { play(seed = it, steps = 250) }
        // Phải thật sự chơi được chứ không phải lệnh nào cũng bị từ chối.
        assertTrue("không lượt nào reset", ends.any { it.resets > 0 })
        assertTrue("không ai lên cấp", ends.any { it.topLevel >= 4 })
        assertTrue("không thẻ phạt nào làm xong", ends.any { s -> s.penalties.any { it.status == PenaltyStatus.DONE } })
        assertTrue("không ngày nào được tổng kết", ends.any { s -> s.days.values.any { it.closed } })
        println("cấp cao nhất ${ends.maxOf { it.topLevel }}, reset ${ends.sumOf { it.resets }} lần, tổng kết ${ends.sumOf { s -> s.days.values.count { it.closed } }} ngày, " +
            "phạt xong ${ends.sumOf { s -> s.penalties.count { it.status == PenaltyStatus.DONE } }}, thử thách ${ends.count { it.challenge != null }}, danh hiệu ${ends.count { it.titles.isNotEmpty() }}")
    }

    @Test
    fun `choi ca nam file du lieu van nho`() {
        val size = StateCodec.encode(play(seed = 2026, steps = 2000)).length
        assertTrue("file dữ liệu ${size / 1024} KB", size < 3_000_000)
        println("file dữ liệu sau 2000 lần bấm: ${size / 1024} KB")
    }

    private companion object {
        /** Muốn thử nhiều hơn thì đặt biến môi trường ROUNDS. */
        val ROUNDS = System.getenv("ROUNDS")?.toInt() ?: 40
    }
}
