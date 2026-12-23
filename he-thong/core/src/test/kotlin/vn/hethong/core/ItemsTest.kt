package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ItemsTest {
    private val day = "2026-11-28"
    private fun play(vararg items: Pair<Item, Int>) = Play(GameState.fresh(LocalDate.parse(day)).copy(items = mapOf(*items)))

    @Test
    fun `thu thach Toan - vi du muc 12_9 duoc 35 XP va 1 tri tue`() {
        val play = play(Item.THU_THACH to 1)
        play.at(day, "14:00") { openDay() }
        assertTrue(play.at(day, "15:02") { startChallenge(ChallengeType.TOAN) }.accepted)
        assertEquals(3, play.state.challenge!!.tasks.size)
        repeat(3) { i -> play.at(day, "15:10") { submitTask(i, s.challenge!!.tasks[i].answers.first()) } }
        assertEquals(2, play.state.challenge!!.gate)
        assertEquals(4, play.state.challenge!!.tasks.size)
        repeat(2) { i -> play.at(day, "15:25") { submitTask(i, s.challenge!!.tasks[i].answers.first()) } }
        assertFalse(play.at(day, "15:26") { submitTask(2, "123456") }.accepted)
        assertEquals(35, play.state.xp)
        assertEquals(Stats(wisdom = 1), play.state.stats)
        // Hết giờ: bài gửi sau 15:32 không tính.
        val late = play.at(day, "15:32") { submitTask(2, s.challenge!!.tasks[2].answers.first()) }
        assertFalse(late.accepted)
        assertEquals(35, play.state.xp)
        assertEquals("thử thách Toán tổng hợp | 15:02–15:32 | ải 1: 3/3 (+15) · ải 2: 2/4 (+20) | +35 XP · Trí tuệ +1", play.state.log.last().text)
        assertFalse(play.at(day, "16:00") { addItem(Item.THU_THACH); startChallenge(ChallengeType.TOAN) }.accepted)
    }

    @Test
    fun `qua tron 4 ai duoc 375 XP`() {
        val play = play(Item.THU_THACH to 1)
        play.at(day, "14:00") { openDay() }
        play.at(day, "15:00") { startChallenge(ChallengeType.TRIET) }
        var guard = 0
        while (play.state.challenge?.finished == false && guard++ < 60) {
            play.at(day, "15:05") { submitTask(s.challenge!!.tasks.indices.first { it !in s.challenge!!.solved }, s.challenge!!.tasks.let { t -> t[t.indices.first { it !in s.challenge!!.solved }] }.answers.first()) }
        }
        // 3×5 + 4×10 + 5×20 + 6×40.
        assertEquals(395, play.state.xp)
        assertEquals(4, play.state.stats.wisdom)
        assertTrue(play.state.challenge!!.finished)
    }

    @Test
    fun `the cho doi dung duoc cho Tieng Anh`() {
        // Thứ 4: học chính 8:00–9:00, Tiếng Anh đúng giờ đến 10:00.
        val date = "2026-12-02"
        val play = play(Item.CHO_DOI to 1)
        play.state = play.state.copy(cycle = Cycle(1, date), race = RaceState.newSeason(1, LocalDate.parse(date)))
        play.at(date, "06:50") { openDay() }
        assertTrue("Tiếng Anh thêm 5 phút" in play.at(date, "10:03") { useWait(WaitTarget.Frame(MissionId.TIENG_ANH)) }.text)
        assertTrue("+15 XP" in play.at(date, "10:04") { checkEnglish(newPhoto()) }.text)
    }

    @Test
    fun `the cho doi cho Tieng Anh lay khung lop truc tuyen khi da qua buoi hoc`() {
        // Thứ 3: học chính tới 14:30 (đúng giờ đến 15:30), lớp trực tuyến 18:00–21:35 (đúng giờ đến 22:35).
        val date = "2026-12-01"
        val play = play(Item.CHO_DOI to 1)
        play.state = play.state.copy(cycle = Cycle(1, date), race = RaceState.newSeason(1, LocalDate.parse(date)))
        play.at(date, "05:20") { openDay() }
        fun offered(time: String) = play.state.waitTargets(Moment.at(date, time)).firstOrNull { it.first == WaitTarget.Frame(MissionId.TIENG_ANH) }?.second
        assertEquals("Khung đúng giờ Tiếng Anh (đến 15:30)", offered("15:33"))
        assertEquals("Khung đúng giờ Tiếng Anh (đến 22:35)", offered("15:40"))
        assertEquals(null, offered("22:41"))
    }

    @Test
    fun `chon dap an sai thi doi cau khac`() {
        val play = play(Item.THU_THACH to 1)
        play.at(day, "14:00") { openDay() }
        play.at(day, "15:00") { startChallenge(ChallengeType.TRIET) }
        val first = play.state.challenge!!.tasks[0]
        play.at(day, "15:01") { submitTask(0, first.choices.first { it != first.answers.first() }) }
        assertFalse(first.prompt == play.state.challenge!!.tasks[0].prompt)
    }

    @Test
    fun `thu thach the luc chi khi da an 1 den 3 gio truoc`() {
        val play = play(Item.THU_THACH to 1)
        play.at(day, "05:30") { openDay() }
        fun block(time: String) = play.state.physicalChallengeBlock(Moment.at(day, time))
        assertNotNull(block("06:00"))
        play.at(day, "11:10") { checkMeal(Meal.TRUA, 600, "cơm", true) }
        assertNotNull(block("12:00"))
        assertEquals(null, block("12:10"))
        assertEquals(null, block("14:10"))
        assertNotNull(block("14:11"))
        // Quay ngẫu nhiên không bao giờ ra Thể lực khi chưa an toàn.
        for (ms in 0..999) {
            val roll = play.state.rollChallenge(Moment.at(day, "12:00:00.${ms.toString().padStart(3, '0')}"))
            assertFalse(roll.type == ChallengeType.THE_LUC)
        }
    }

    @Test
    fun `the goi y mo hai nac cho mot bai, dung duoc sau khi cham`() {
        val play = play(Item.GOI_Y to 1)
        val tuesday = "2026-12-01"
        play.state = play.state.copy(cycle = Cycle(1, tuesday))
        play.at(tuesday, "13:30") { startStudy(StudyRequest(SessionKind.HOC, Subject.TOAN)) }
        assertTrue(play.at(tuesday, "13:40") { hint(2, graded = false) }.accepted)
        assertEquals(0, play.state.item(Item.GOI_Y))
        val second = play.at(tuesday, "13:41") { hint(2, graded = false) }
        assertTrue(second.accepted)
        assertFalse(play.at(tuesday, "13:42") { hint(1, graded = false) }.accepted)
        play.at(tuesday, "14:10") {
            answer(SessionKind.HOC, 0, "1")
            finishStudy()
        }
        play.at(tuesday, "14:11") { addItem(Item.GOI_Y) }
        assertTrue(play.at(tuesday, "14:12") { hint(0, graded = true) }.accepted)
    }

    @Test
    fun `len cap thi chon thuong, khong co the mien phat`() {
        val play = play()
        play.at(day, "05:30") { gain(100) }
        assertEquals(1, play.state.rewardsWaiting)
        assertFalse(play.at(day, "05:31") { chooseReward(Item.MIEN_PHAT) }.accepted)
        assertTrue(play.at(day, "05:31") { chooseReward(Item.THU_THACH) }.accepted)
        assertEquals(0, play.state.rewardsWaiting)
        // Tụt cấp rồi lên lại không được thưởng lần nữa.
        play.at(day, "05:32") { lose(30); gain(30) }
        assertEquals(0, play.state.rewardsWaiting)
        play.at(day, "05:33") { gain(500) }
        assertEquals(2, play.state.rewardsWaiting)
    }

    @Test
    fun `quay the ngay hoan hao dung bang ti le`() {
        val counts = (0..99).groupingBy { perfectRollItem(it) }.eachCount()
        assertEquals(mapOf(null to 30, Item.CHO_DOI to 20, Item.GOI_Y to 18, Item.HOAN to 14, Item.THU_THACH to 12, Item.MIEN_PHAT to 6), counts)
        assertEquals(Item.CHO_DOI, perfectRollItem(47))
    }

    @Test
    fun `cap va hang dung bang`() {
        val totals = listOf(0, 100, 300, 600, 1000, 1500, 2100, 2800, 3600, 4500, 5500, 6600, 7800, 9100, 10500)
        totals.forEachIndexed { i, xp ->
            assertEquals(xp, xpForLevel(i + 1))
            assertEquals(i + 1, levelForXp(xp))
            if (xp > 0) assertEquals(i, levelForXp(xp - 1))
        }
        assertEquals("EEEEDDDDDCCCCCBBBBBAAAAASS", (1..26).joinToString("") { Rank.ofLevel(it).letter })
    }

    @Test
    fun `xong tung loai the phat`() {
        val play = play()
        fun card(n: Int, times: Int = 1) {
            play.state = play.state.copy(penalties = listOf(Penalty(1, n, times, day, "2026-11-29")), days = mapOf(day to DayRecord(day, paused = true)))
        }
        val d = "2026-11-29"
        card(1)
        assertTrue(play.at(d, "10:00") { finishPenalty(1) }.accepted)
        card(1)
        assertFalse(play.at(d, "22:31") { finishPenalty(1) }.accepted)
        card(4)
        assertFalse(play.at(d, "10:00") { finishPenalty(1) }.accepted)
        play.at(d, "10:01") { startPenalty(1) }
        assertEquals(3, play.state.penalty(1)!!.exercises.size)
        repeat(3) { i -> play.at(d, "10:02") { answerPenalty(1, i, "0") } }
        assertTrue(play.at(d, "10:20") { finishPenalty(1) }.accepted)
        card(5)
        assertTrue(play.at(d, "10:00") { finishPenalty(1) }.needsPhoto)
        assertTrue(play.at(d, "10:00") { finishPenalty(1, newPhoto()) }.accepted)
        card(6, times = 2)
        play.at(d, "10:00") { startPenalty(1) }
        assertFalse(play.at(d, "10:39") { finishPenalty(1, newPhoto()) }.accepted)
        assertTrue(play.at(d, "10:40") { finishPenalty(1, newPhoto()) }.accepted)
        card(7)
        play.at(d, "18:00") { startPenalty(1) }
        // Cắt màn hình chạy song song với buổi học được.
        assertTrue(play.at(d, "18:01") { startStudy(StudyRequest(SessionKind.HOC, Subject.VE)) }.accepted)
        assertFalse(play.at(d, "18:59") { finishPenalty(1) }.accepted)
        assertTrue(play.at(d, "19:00") { finishPenalty(1) }.accepted)
        assertEquals("xong phạt | hình phạt 7 (cắt mạng xã hội 18:00–19:00)", play.state.log.last().text)
        play.state = play.state.copy(sessions = emptyList())
        card(9)
        assertTrue(play.at(d, "20:00") { startPenalty(1) }.needsPhoto)
        assertTrue(play.at(d, "20:00") { startPenalty(1, photos = newPhoto()) }.accepted)
        assertTrue(play.at(d, "20:15") { finishPenalty(1, newPhoto()) }.accepted)
        card(10)
        assertFalse(play.at(d, "21:00") { finishPenalty(1, text = "Quên giờ học") }.accepted)
        assertTrue(play.at(d, "21:00") { finishPenalty(1, text = "Quên giờ học vì xem phim\nMai để máy xa bàn\nĐặt chuông trước 10 phút") }.accepted)
    }

    @Test
    fun `tap du so lan thi len muc`() {
        var t = Training()
        t = Workouts.record(t, 1, mapOf("hit_dat" to listOf(12, 12)))
        assertEquals(2, t.bonus["hit_dat"])
        assertEquals("2 hiệp × 10–14 lần", Workouts.task(Workouts.drill("hit_dat"), 1, t).goal)
        t = Workouts.record(t, 2, mapOf("hit_dat" to listOf(14, 14, 14)))
        assertEquals("chống gối", Workouts.task(Workouts.drill("hit_dat"), 2, t).style.name)
        assertEquals("3 hiệp × 8–12 lần", Workouts.task(Workouts.drill("hit_dat"), 2, t).goal)
        // Thiếu một hiệp thì giữ nguyên mức.
        t = Workouts.record(t, 2, mapOf("hit_dat" to listOf(12, 12, 9)))
        assertEquals("chống gối", Workouts.task(Workouts.drill("hit_dat"), 2, t).style.name)
        // Reset về tuần 1 vẫn giữ 3 hiệp.
        assertEquals(3, Workouts.setsFor(1, t))
        assertEquals("đeo balo", Workouts.task(Workouts.drill("squat"), 2, t).style.name)
    }

    @Test
    fun `chinh gio dien thoai khong an gian duoc luat 30 phut`() {
        val start = Moment(1_000_000_000L, 5_000L)
        val session = Session(SessionKind.HOC, day, Subject.VE, startMs = start.epochMs, startElapsed = 5_000L, startMinute = start.minute)
        // Chỉnh giờ điện thoại lên 40 phút nhưng thật ra mới 2 phút.
        assertEquals(2, session.minutesAt(Moment(start.epochMs + 40 * 60_000L, 5_000L + 2 * 60_000L)))
        // Khởi động lại máy: đồng hồ đếm về 0 thì dùng giờ thật.
        assertEquals(40, session.minutesAt(Moment(start.epochMs + 40 * 60_000L, 1_000L)))
    }
}
