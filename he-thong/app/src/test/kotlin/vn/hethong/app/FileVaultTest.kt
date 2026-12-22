package vn.hethong.app

import java.io.File
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import vn.hethong.core.GameState
import vn.hethong.core.Moment

class FileVaultTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val day = LocalDate.parse("2026-12-22")
    private var now = Moment.at(day, "08:00").epochMs
    private fun vault() = FileVault(folder.root) { now }
    private fun state(xp: Int) = GameState.fresh(day).copy(xp = xp)
    private fun file(name: String) = File(folder.root, name)

    @Test
    fun `lần đầu mở app thì chưa có gì`() {
        val vault = vault()
        assertNull(vault.load())
        assertFalse(vault.rescued)
    }

    @Test
    fun `lưu rồi mở lại thì y nguyên`() {
        vault().apply { save(state(420)); flush() }
        val again = vault()
        assertEquals(state(420), again.load())
        assertFalse(again.rescued)
    }

    @Test
    fun `lưu dồn dập thì bản cuối cùng thắng, mỗi lần ghi xong đều báo`() {
        val seen = mutableListOf<Int>()
        vault().apply {
            onSaved = { seen += it.xp }
            for (i in 1..300) save(state(i))
            flush()
        }
        assertEquals(300, vault().load()!!.xp)
        assertEquals(300, seen.last())
        assertTrue(file("he-thong.json.tam").exists().not())
    }

    @Test
    fun `file chính hỏng thì lấy bản của lần mở trước và giữ file hỏng lại`() {
        vault().apply { save(state(100)); flush() }
        vault().load() // mở lại lần nữa: chép ra bản dự phòng
        file("he-thong.json").writeText("{\"xp\": 1")
        val vault = vault()
        assertEquals(100, vault.load()!!.xp)
        assertTrue(vault.rescued)
        assertTrue(file("he-thong-hong.json").exists())
        // Đã ghi lại thành bản chính nên lần sau không báo hỏng nữa.
        val next = vault()
        assertEquals(100, next.load()!!.xp)
        assertFalse(next.rescued)
    }

    @Test
    fun `hỏng cả hai file thì lấy bản sao lưu gần nhất`() {
        vault().apply {
            backup(state(50), "đầu ngày")
            now += 60_000
            backup(state(70), "trước khi reset ngày 22/12")
        }
        file("he-thong.json").writeText("hỏng")
        file("he-thong-lan-truoc.json").writeText("")
        val vault = vault()
        assertEquals(70, vault.load()!!.xp)
        assertTrue(vault.rescued)
    }

    @Test
    fun `bản sao lưu xếp mới nhất trước, có giờ và lý do`() {
        val vault = vault()
        vault.backup(state(1), "đầu ngày")
        now = Moment.at(day, "22:05").epochMs
        vault.backup(state(2), "trước khi reset ngày 22/12")
        val list = vault.backups()
        assertEquals(listOf("trước khi reset ngày 22/12", "đầu ngày"), list.map { it.label })
        assertEquals(listOf("22:05 22/12", "08:00 22/12"), list.map { it.savedAt })
        assertEquals(2, vault.read(list.first().name)!!.xp)
        assertNull(vault.read("../he-thong.json"))
    }

    @Test
    fun `mỗi ngày chỉ một bản đầu ngày, giữ tối đa 40 bản`() {
        val vault = vault()
        repeat(3) { vault.daily(state(it), day); now += 60_000 }
        assertEquals(1, vault.backups().size)
        assertEquals(0, vault.read(vault.backups().single().name)!!.xp)
        repeat(50) { now += 1000; vault.backup(state(it), "bản $it") }
        assertEquals(40, vault.backups().size)
        assertEquals("bản 49", vault.backups().first().label)
    }
}
