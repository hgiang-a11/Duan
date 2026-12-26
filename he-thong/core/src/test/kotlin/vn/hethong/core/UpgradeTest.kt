package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** File dữ liệu do bản 3.0.0 và 4.4.0 ghi ra phải mở được nguyên vẹn bằng bản này rồi chơi tiếp bình thường. */
class UpgradeTest {
    init {
        // Ảnh giả trong file cũ cũng đánh số từ 0: đếm từ số lớn để không bị coi là ảnh trùng.
        photoCount += 100_000
    }

    private fun old(name: String) = StateCodec.decode(javaClass.getResource("/ban-3-$name.json")!!.readText())

    private fun Play.goOn(from: String, days: Int) = repeat(days) { perfectDay(LocalDate.parse(from).plusDays(it.toLong()).toString()) }

    @Test
    fun `dang choi do thi con nguyen diem, do, the phat va buoi hoc`() {
        val s = old("dang-hoc")
        val today = LocalDate.parse("2026-12-11")
        assertEquals(1985, s.xp)
        // Chưa có gì đếm bằng camera, tiếng tít mặc định bật.
        assertTrue(s.days.values.all { it.cam.isEmpty() })
        assertEquals(true to false, s.options.camSound to s.options.camBack)
        assertEquals(5, s.rewardsWaiting)
        assertEquals(mapOf(Item.HOAN to 2, Item.CHO_DOI to 1), s.items)
        assertEquals(3, s.waitingPenalties.size)
        assertEquals(14, s.cycle.dayOf(today))
        val p = Play(s)
        assertEquals(Subject.VE, p.at("2026-12-11", "09:20") { this.s.studySession()!! }.subject)
        p.at("2026-12-11", "09:20") { finishStudy(newPhoto()) }
        assertEquals(null, p.state.studySession())
        assertTrue(p.state.xp > 1985)
        // Mã kết bạn của người chơi cũ cũng phải dùng được.
        assertEquals(p.state.playerName, FriendCode.read(FriendCode.of(p.at("2026-12-11", "09:21") { settle(); this.s.card(today) }))?.name)
        p.state = p.state.copy(penalties = p.state.penalties.map { it.copy(status = PenaltyStatus.DONE) })
        p.at("2026-12-11", "22:06") { closeDay(today, NightAnswers()) }
        // Chơi tiếp qua ngày 21, ngày 40 vẫn đếm.
        p.goOn("2026-12-12", 30)
        assertEquals(44, p.state.lastReport!!.dayNumber)
        assertTrue(p.state.lastReport!!.perfect)
    }

    @Test
    fun `ban be cua ban 4 chua co anh, tuoi, nghe thi van con`() {
        val file = javaClass.getResource("/ban-3-dang-hoc.json")!!.readText().trimEnd().removeSuffix("}")
        val s = StateCodec.decode("""$file,"friends":[{"id":"AB23CD45","name":"Minh","xp":5400,"today":120,"streak":4,"sent":"2026-12-10"}]}""")
        val minh = s.mates.single()
        assertEquals(listOf("Minh", 5400, null, ""), listOf(minh.name, minh.xp, minh.age, minh.job))
        assertTrue(minh.face in Face.CHOICES)
        // Hồ sơ của chính mình cũng bắt đầu từ chỗ chưa ghi gì.
        assertEquals(listOf(Face.LU_KHACH, null, ""), listOf(s.self.face, s.self.age, s.self.job))
        assertEquals(s, StateCodec.decode(StateCodec.encode(s)))
    }

    @Test
    fun `nguoi choi ao da ket ban o ban truoc thi khong con trong danh sach ban`() {
        val file = javaClass.getResource("/ban-3-dang-hoc.json")!!.readText().trimEnd().removeSuffix("}")
        val s = StateCodec.decode("""$file,"mates":[1,4],"playerFace":"MEO"}""")
        assertEquals(emptyList<Person>(), s.mates)
        assertEquals(Face.MEO to null, s.self.face to s.self.photo)
        assertEquals(s, StateCodec.decode(StateCodec.encode(s)))
    }

    @Test
    fun `da xong luot 21 ngay thi choi tiep khong het han`() {
        val s = old("xong-luot")
        assertEquals(3390, s.xp)
        val p = Play(s)
        p.goOn("2026-12-19", 25)
        assertEquals(25, p.state.lastReport!!.dayNumber)
        assertTrue(p.state.xp > 3390)
        // Lịch bắt đầu từ Ngày 1 đang đếm.
        assertEquals(DayFace.BEFORE, p.state.face(LocalDate.parse("2026-12-18"), LocalDate.parse("2027-01-12")))
        assertEquals(DayFace.PERFECT, p.state.face(LocalDate.parse("2026-12-19"), LocalDate.parse("2027-01-12")))
    }

    @Test
    fun `dang tap do o ban 4_4 thi giu so cai da dem, hom nay co buoi theo lich moi`() {
        val s = StateCodec.decode(javaClass.getResource("/ban-44-dang-tap.json")!!.readText())
        val d = "2026-12-23"
        val day = LocalDate.parse(d)
        val p = Play(s)
        p.at(d, "10:05") { settle() }
        assertEquals(listOf(s.xp, s.items, s.days.keys, s.penalties, s.weights), listOf(p.state.xp, p.state.items, p.state.days.keys, p.state.penalties, p.state.weights))
        // Lịch sửa tay giữ nguyên giờ dậy. Chữ "Tập B – Kéo" của lịch cũ không hiện nữa, giờ tập lấy theo bảng.
        assertEquals(listOf(hm(6, 30), LIGHT_MOVE, Slot(hm(10), hm(10, 40))), listOf(p.state.plan.day(day).wake, p.state.plan.day(day).hint, p.state.moveSlot(day)))
        // Thứ 4 là buổi Chân: 1 hiệp và 4 cái squat đã đếm vẫn còn, tập tiếp phần thiếu là đủ buổi.
        assertEquals("buổi Chân", p.state.trainOf(day)!!.text)
        assertEquals(listOf(10, 4), p.state.camTally(CamJob.Train(CamDrill.SQUAT), day).reps)
        assertEquals("Vận động: ĐẠT", p.train(d, "10:10").reply!!.title)
        // Hình phạt squat đang ở cái thứ 7: thêm 8 cái là xong.
        assertEquals(CamStep.Rep, p.count(CamJob.Fine(90, CamDrill.SQUAT), d, "10:40", 7))
        assertTrue(p.count(CamJob.Fine(90, CamDrill.SQUAT), d, "10:45", 1) is CamStep.DrillDone)
        assertEquals(PenaltyStatus.DONE, p.state.penalty(90)!!.status)
        // Số liệu của lịch tập cũ không dùng nữa nhưng vẫn nằm trong file.
        val again = StateCodec.decode(StateCodec.encode(p.state))
        assertEquals(mapOf("hit_dat" to listOf(10, 9), "plank" to listOf(30, 25)), again.training.last)
        assertEquals(p.state, again)
    }

    @Test
    fun `nang cap khi da qua tuan 5 thi tap tu muc tuan 1-4, du 3 tuan moi xet`() {
        // Ngày 1 là Thứ 7, 28/11. Cài bản này Thứ 7, 26/12: tuần 5 vừa bắt đầu, chưa có buổi nào do camera đếm.
        val p = Play(cycleTwo())
        p.goOn("2026-11-28", 28)
        p.state = p.state.copy(version = 1, stageMark = StageMark(), days = p.state.days.mapValues { it.value.copy(train = null) })
        p.notices.clear()
        p.at("2026-12-26", "07:00") { openDay() }
        assertEquals(StageMark(Stage.DAU, 8), p.state.stageMark)
        p.goOn("2026-12-26", 21)
        // Suốt 3 tuần không báo "tập thêm" khi chưa có gì để xét.
        assertEquals(emptyList<String>(), p.notices.map { it.title }.filter { "giai đoạn" in it || "Tập thêm" in it })
        p.at("2027-01-16", "07:00") { openDay() }
        assertEquals(StageMark(Stage.GIUA, 12), p.state.stageMark)
        assertEquals("4 tuần qua đủ 9/9 buổi.", p.notices.first { it.title == "Lên giai đoạn tập tuần 5–8" }.lines.first())
    }

    @Test
    fun `vua bi reset thi bat dau lai tu ngay 1`() {
        val s = old("bi-reset")
        val p = Play(s)
        p.goOn("2026-11-30", 3)
        assertEquals(3, p.state.lastReport!!.dayNumber)
        // Ghi ra rồi đọc lại bằng bản này cũng không đổi.
        assertEquals(p.state, StateCodec.decode(StateCodec.encode(p.state)))
    }
}
