package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trang bị, hồ sơ, tìm người, kết bạn, bảng xếp hạng có bạn bè và quầy đăng nhập đang khóa. */
class FriendsTest {
    private val day = LocalDate.parse("2026-12-22")
    private fun play() = Play(GameState.fresh(day)).apply { at("2026-12-22", "06:00") { settle() } }
    private fun lan(xp: Int = 640, sent: String = "2026-12-22") = Friend("K3M9P2QX", "Lan Anh | Nguyễn", xp, 45, 3, sent, Face.CUNG_THU, 19, "Sinh viên | kiến trúc")
    private fun find(p: Play, text: String) = p.state.search(text).map { it.person.name }

    @Test
    fun `ma ket ban doc lai dung, chep thieu hay sai thi tu choi`() {
        val code = FriendCode.of(lan())
        assertEquals(lan(), FriendCode.read("Kết bạn với mình nhé: $code (app Hệ thống)"))
        assertTrue(code, code.length < 160)
        // Người chưa ghi gì trong hồ sơ, và mã kiểu cũ của bản 4.0.0.
        val bare = Friend("K3M9P2QX", "Lan", 0, sent = "2026-12-22")
        assertEquals(bare, FriendCode.read(FriendCode.of(bare)))
        assertEquals(Friend("K3M9P2QX", "Lan Anh", 640, 45, 3, "2026-12-22"), FriendCode.read("HT1-SzNNOVAyUVh8NjQwfDQ1fDN8MjA4MDl8TGFuIEFuaOe2Tw"))
        assertNull(FriendCode.read(code.dropLast(1)))
        assertNull(FriendCode.read(code.replaceRange(10, 11, if (code[10] == 'A') "B" else "A")))
        assertNull(FriendCode.read("HT1-"))
        assertNull(FriendCode.read("xin chào"))
        repeat(200) { assertTrue(FriendCode.newId().matches(Regex("[2-9A-HJ-NP-Z]{8}"))) }
    }

    @Test
    fun `ket ban thi vao bang xep hang, gui ma moi thi cap nhat`() {
        val p = play()
        assertTrue(p.at("2026-12-22", "08:00") { addFriend(lan()) }.accepted)
        fun rows() = p.state.race.rows(Moment.at("2026-12-22", "08:00"), p.state.xp, 0, p.state.playerName, p.state.friends)
        assertEquals(10, rows().size)
        assertEquals(10, p.state.players)
        // 640 XP cao hơn mọi người chơi ảo lúc đầu mùa.
        assertEquals(1, rows().first { it.friend != null }.place)
        assertEquals(p.state.place, rows().first { it.me }.place)
        assertEquals(45, rows().first().today)

        p.at("2026-12-23", "08:00") { addFriend(lan(xp = 700, sent = "2026-12-23")) }
        assertEquals(listOf(700), p.state.friends.map { it.xp })
        // Tin nhắn cũ gửi lại không kéo điểm xuống.
        assertFalse(p.at("2026-12-23", "08:01") { addFriend(lan()) }.accepted)
        assertEquals(700, p.state.friends.single().xp)
        // Không kết bạn với chính mình.
        assertFalse(p.at("2026-12-23", "08:02") { addFriend(s.card(today)) }.accepted)
        assertTrue(p.at("2026-12-23", "08:03") { unfriend("K3M9P2QX") }.accepted)
        assertEquals(9, p.state.players)
        assertEquals(p.state, StateCodec.decode(StateCodec.encode(p.state)))
    }

    @Test
    fun `tim nguoi bang ten, ID hoac ca tin nhan`() {
        val p = play()
        p.state = p.state.copy(playerName = "Hà")
        assertEquals(listOf("Hà"), find(p, p.state.playerId))
        assertEquals(listOf("Hà"), find(p, "id của mình là ${p.state.playerId.lowercase()} nhé"))
        assertEquals(listOf("Hà"), find(p, " ha "))
        // Người chơi ảo không có ID, không tìm được.
        RIVALS.forEach { assertEquals(emptyList<String>(), find(p, it.name) + find(p, it.key)) }
        assertEquals(emptyList<String>(), find(p, "  "))
        assertEquals(emptyList<String>(), find(p, "không có ai"))
        // Người ở máy khác chỉ thấy khi dán cả tin nhắn họ gửi.
        assertEquals(emptyList<String>(), find(p, "K3M9P2QX"))
        val found = p.state.search("Kết bạn nhé. ID: K3M9P2QX\n${FriendCode.of(lan())}").single()
        assertEquals(lan(), found.card)
        assertFalse(found.person.friend)
        assertEquals(19 to "Sinh viên | kiến trúc", found.person.age to found.person.job)
        p.at("2026-12-22", "08:00") { addFriend(found.card!!) }
        assertEquals(listOf("Lan Anh | Nguyễn"), find(p, "lan anh"))
        assertEquals(listOf("Lan Anh | Nguyễn"), find(p, "K3M9P2QX"))
        // Tên bắt đầu bằng chữ đang gõ thì đứng trước, không phân biệt dấu.
        p.at("2026-12-22", "08:01") { addFriend(Friend("AB23CD45", "Hằng", 9000, sent = "2026-12-22")) }
        p.at("2026-12-22", "08:01") { addFriend(Friend("AB23CD46", "Thu Hà", 9500, sent = "2026-12-22")) }
        assertEquals(listOf("Hằng", "Hà", "Thu Hà"), find(p, "ha"))
        // Dán lại đúng tin đó thì không còn gì để thêm, tin mới hơn thì cập nhật được.
        assertNull(p.state.search(FriendCode.of(lan())).single().card)
        assertEquals(900, p.state.search(FriendCode.of(lan(xp = 900, sent = "2026-12-24"))).single().card!!.xp)
        assertEquals("Hà", p.state.search(FriendCode.of(p.state.card(day))).single().person.name)
    }

    @Test
    fun `nguoi choi ao co ho so nhung khong co ID va khong ket ban duoc`() {
        val p = play()
        val people = RIVALS.map { p.state.person(it.key)!! }
        assertEquals(8, people.map { it.id }.toSet().size)
        people.forEach { assertTrue(it.name, it.npc && !it.friend && !it.me && it.photo == null && it.age in 18..23 && it.job.length > 5) }
        assertEquals(20 to "Sinh viên kỹ thuật cơ khí năm 2", people.first().age to people.first().job)
        assertEquals(Face.DANIEL, people.last().face)
        assertFalse(p.at("2026-12-22", "08:00") { unfriend(RIVALS[0].key) }.accepted)
        assertEquals(emptyList<Person>(), p.state.mates)
        // Hạng của từng người khớp với bảng xếp hạng.
        val s = p.state
        s.race.rows(Moment.at("2026-12-22", "08:00"), s.xp, 0).forEach { assertEquals(it.place, s.placeOf(it.xp)) }
    }

    @Test
    fun `reset van giu ho so, anh dai dien va ban be`() {
        val p = play()
        p.at("2026-12-22", "08:02") { addFriend(lan()) }
        assertEquals(listOf("Lan Anh | Nguyễn"), p.state.mates.map { it.name })
        p.state = p.state.copy(playerFace = Face.MEO, playerAge = 17, playerJob = "Học sinh", playerPhoto = "QUJD")
        p.at("2026-12-23", "08:00") { fullReset(today) }
        assertEquals(1, p.state.mates.size)
        assertEquals(Person(p.state.playerId, "Bạn", Face.MEO, 17, "Học sinh", 0, me = true, photo = "QUJD"), p.state.person(p.state.playerId))
        assertEquals(p.state, StateCodec.decode(StateCodec.encode(p.state)))
        // Tin nhắn Gửi ID không chở ảnh, chỉ chở hình vẽ.
        assertEquals(Face.MEO, FriendCode.read(FriendCode.of(p.state.card(day)))!!.face)
    }

    @Test
    fun `trang bi mo theo hang va chi doi chi so hien ra`() {
        val p = play()
        assertEquals(listOf(Gear.AO_VAI), p.state.gears)
        assertFalse(p.at("2026-12-22", "08:00") { wear(Gear.GIAP_SAT) }.accepted)
        assertTrue(p.at("2026-12-22", "08:00") { wear(Gear.AO_VAI) }.accepted)
        assertEquals(Stats(1, 1, 1), p.state.shownStats)
        assertEquals(Stats(), p.state.stats)
        p.state = p.state.copy(topLevel = 15)
        assertEquals(Gear.GIAP_SAT, p.state.gears.last())
        assertEquals(Gear.AO_VAI.effects, p.state.effects)
        p.at("2026-12-22", "08:01") { wear(null) }
        assertNull(p.state.worn)
        assertEquals(emptyList<Effect>(), p.state.effects)
    }

    @Test
    fun `mon trang bi nao cung co hieu ung tot va xau, cong lai van bang chi so cu`() {
        assertEquals(
            listOf(Stats(1, 1, 1), Stats(3, 2, 2), Stats(6, 5, 5), Stats(10, 8, 8), Stats(15, 13, 13), Stats(25, 20, 20)),
            Gear.entries.map { it.bonus },
        )
        for (gear in Gear.entries) {
            assertTrue(gear.label, gear.effects.any { it.good } && gear.effects.any { !it.good })
            for (e in gear.effects) {
                val points = listOf(e.stats.strength, e.stats.wisdom, e.stats.discipline).filter { it != 0 }
                // Một hiệu ứng chỉ cộng hoặc chỉ trừ, không lẫn cả hai.
                assertTrue(e.name, points.isNotEmpty() && points.all { it > 0 == e.good })
                assertTrue(e.name, e.about.endsWith(".") && !e.stats.gainText.contains("+-"))
            }
        }
        assertEquals("Thể lực −1", Gear.AO_VAI.effects.last().stats.gainText)
    }

    private class Memory : AccountStore {
        var kept: Account? = null
        override fun load() = kept
        override fun save(account: Account?) { kept = account }
    }

    private class FakeServer(private val friend: Friend) : AccountServer {
        var calls = 0
        override fun signUp(login: String, password: String, name: String): Served<Account> { calls++; return Served.Yes(Account(login, name, "ve-1")) }
        override fun signIn(login: String, password: String): Served<Account> { calls++; return if (password == "dung-mat-khau") Served.Yes(Account(login, "Hà", "ve-2")) else Served.No("Sai mật khẩu.") }
        override fun signOut(account: Account): Served<Unit> { calls++; return Served.No("Mất mạng.") }
        override fun sync(account: Account, mine: Friend): Served<List<Friend>> { calls++; return Served.Yes(listOf(friend)) }
    }

    @Test
    fun `dang nhap dang khoa thi khong goi may chu`() {
        val server = FakeServer(lan())
        val desk = AccountDesk(Memory(), server)
        assertFalse(desk.open)
        assertEquals(AccountDesk.LOCKED, desk.signIn("ban@example.com", "dung-mat-khau"))
        assertEquals(AccountDesk.LOCKED, desk.signUp("ban@example.com", "dung-mat-khau", "Hà"))
        assertNull(desk.account)
        assertEquals(0, server.calls)
    }

    @Test
    fun `mo khoa thi dang nhap, dong bo ban be, dang xuat deu chay`() {
        val store = Memory()
        val desk = AccountDesk(store, FakeServer(lan()), open = true)
        assertEquals(Served.No("Email chưa đúng."), desk.signIn("ban", "dung-mat-khau"))
        assertEquals(Served.No("Mật khẩu cần từ 8 ký tự."), desk.signIn("ban@example.com", "ngan"))
        assertEquals(Served.No("Sai mật khẩu."), desk.signIn("ban@example.com", "sai-mat-khau"))
        assertTrue(desk.signIn(" ban@example.com ", "dung-mat-khau") is Served.Yes)
        assertEquals("ban@example.com", store.kept!!.login)
        // Mở lại app vẫn còn đăng nhập.
        assertEquals("Hà", AccountDesk(store, FakeServer(lan()), open = true).account!!.name)
        val p = play()
        val synced = desk.sync(p.state, p.state.card(day)) as Served.Yes
        assertEquals(listOf(lan()), synced.value.friends)
        desk.signOut()
        assertNull(desk.account)
        assertNull(store.kept)
        assertEquals(Served.No("Chưa đăng nhập."), desk.sync(p.state, p.state.card(day)))
    }
}
