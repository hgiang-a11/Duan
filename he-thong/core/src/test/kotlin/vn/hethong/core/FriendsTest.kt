package vn.hethong.core

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Trang bị, mã kết bạn, bảng xếp hạng có bạn bè và quầy đăng nhập đang khóa. */
class FriendsTest {
    private val day = LocalDate.parse("2026-12-22")
    private fun play() = Play(GameState.fresh(day)).apply { at("2026-12-22", "06:00") { settle() } }
    private fun lan(xp: Int = 640, sent: String = "2026-12-22") = Friend("K3M9P2QX", "Lan Anh | Nguyễn", xp, 45, 3, sent)

    @Test
    fun `ma ket ban doc lai dung, chep thieu hay sai thi tu choi`() {
        val code = FriendCode.of(lan())
        assertEquals(lan(), FriendCode.read("Kết bạn với mình nhé: $code (app Hệ thống)"))
        assertTrue(code, code.length < 90)
        assertNull(FriendCode.read(code.dropLast(1)))
        assertNull(FriendCode.read(code.replaceRange(10, 11, if (code[10] == 'A') "B" else "A")))
        assertNull(FriendCode.read("HT1-"))
        assertNull(FriendCode.read("xin chào"))
        repeat(200) { assertTrue(FriendCode.newId().matches(Regex("[2-9A-HJ-NP-Z]{8}"))) }
    }

    @Test
    fun `ket ban thi vao bang xep hang, gui ma moi thi cap nhat`() {
        val p = play()
        assertTrue(p.at("2026-12-22", "08:00") { addFriend(FriendCode.of(lan())) }.accepted)
        fun rows() = p.state.race.rows(Moment.at("2026-12-22", "08:00"), p.state.xp, 0, p.state.playerName, p.state.friends)
        assertEquals(10, rows().size)
        assertEquals(10, p.state.players)
        // 640 XP cao hơn mọi người chơi ảo lúc đầu mùa.
        assertEquals(1, rows().first { it.friend != null }.place)
        assertEquals(p.state.place, rows().first { it.me }.place)
        assertEquals(45, rows().first().today)

        p.at("2026-12-23", "08:00") { addFriend(FriendCode.of(lan(xp = 700, sent = "2026-12-23"))) }
        assertEquals(listOf(700), p.state.friends.map { it.xp })
        // Mã cũ gửi lại không kéo điểm xuống.
        assertFalse(p.at("2026-12-23", "08:01") { addFriend(FriendCode.of(lan())) }.accepted)
        assertEquals(700, p.state.friends.single().xp)
        // Mã của chính mình và mã hỏng.
        assertFalse(p.at("2026-12-23", "08:02") { addFriend(FriendCode.of(s.card(today))) }.accepted)
        assertFalse(p.at("2026-12-23", "08:02") { addFriend("HT1-hong") }.accepted)
        assertTrue(p.at("2026-12-23", "08:03") { removeFriend("K3M9P2QX") }.accepted)
        assertEquals(9, p.state.players)
        assertEquals(p.state, StateCodec.decode(StateCodec.encode(p.state)))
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
        p.at("2026-12-22", "08:01") { wear(null) }
        assertNull(p.state.worn)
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
