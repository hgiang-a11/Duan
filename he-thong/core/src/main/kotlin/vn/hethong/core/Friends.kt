package vn.hethong.core

import java.time.LocalDate
import java.util.Base64
import java.util.zip.CRC32
import kotlinx.serialization.Serializable

/** Một người bạn trong bảng xếp hạng, hoặc tấm danh thiếp của chính mình. Điểm là điểm lúc gửi tin nhắn. */
@Serializable
data class Friend(
    val id: String,
    val name: String,
    val xp: Int,
    /** XP của riêng ngày gửi. */
    val today: Int = 0,
    /** Số ngày hoàn hảo liên tiếp. */
    val streak: Int = 0,
    /** Ngày gửi. */
    val sent: String,
    val face: Face? = null,
    val age: Int? = null,
    val job: String = "",
)

/**
 * Dòng mã trong tin nhắn gửi ID: chứa hồ sơ và điểm lúc đó, để kết bạn được khi chưa có máy chủ. Có số kiểm tra
 * ở cuối nên chép thiếu hay sai một chữ là biết ngay. HT1 là kiểu cũ của bản 4.0.0, chưa có ảnh, tuổi và nghề.
 */
object FriendCode {
    private const val HEAD = "HT2-"
    private const val LETTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    fun newId(): String = String(CharArray(8) { LETTERS.random() })

    fun of(card: Friend): String {
        val day = LocalDate.parse(card.sent).toEpochDay()
        val body = "${card.id}|${card.xp}|${card.today}|${card.streak}|$day|${card.face ?: ""}|${card.age ?: ""}|${card.name}\n${card.job}".toByteArray()
        return HEAD + Base64.getUrlEncoder().withoutPadding().encodeToString(body + check(body))
    }

    /** Tìm và đọc mã trong một đoạn chữ bất kỳ. null nếu không có mã hoặc mã hỏng. */
    fun read(text: String): Friend? = runCatching {
        val (kind, code) = Regex("HT([12])-([A-Za-z0-9_-]+)").find(text)!!.destructured
        val all = Base64.getUrlDecoder().decode(code)
        val body = all.copyOf(all.size - 3)
        require(check(body).contentEquals(all.copyOfRange(all.size - 3, all.size)))
        val part = String(body).split("|", limit = if (kind == "1") 6 else 8)
        Friend(
            id = part[0].also { require(it.length == 8) }, name = part.last().substringBefore('\n').trim().take(MAX_NAME).also { require(it.isNotEmpty()) },
            xp = part[1].toInt().also { require(it in 0..99_999_999) }, today = part[2].toInt(), streak = part[3].toInt().coerceAtLeast(0),
            sent = LocalDate.ofEpochDay(part[4].toLong()).toString(),
            face = if (kind == "1") null else Face.entries.firstOrNull { it.name == part[5] }, age = if (kind == "1") null else part[6].toIntOrNull()?.takeIf { it in AGES },
            job = part.last().substringAfter('\n', "").trim().take(MAX_JOB),
        )
    }.getOrNull()

    private fun check(body: ByteArray): ByteArray = CRC32().apply { update(body) }.value.let { v -> byteArrayOf((v shr 16).toByte(), (v shr 8).toByte(), v.toByte()) }

    const val MAX_NAME = 24
}

/** Danh thiếp của người chơi lúc này. */
fun GameState.card(today: LocalDate): Friend =
    Friend(playerId, playerName, xp, record(today)?.let { it.xpGained - it.xpLost } ?: 0, perfectStreak, today.toString(), playerFace, playerAge, playerJob)

const val MAX_FRIENDS = 60

/** Kết bạn với người trong tin nhắn họ gửi. Người đã là bạn thì cập nhật điểm và hồ sơ. */
fun Game.addFriend(card: Friend): Reply {
    if (card.id == s.playerId) return Reply(Tone.INFO, "Đây là ID của chính bạn")
    if (RIVALS.any { it.code == card.id }) return Reply(Tone.WARN, "ID này không dùng được")
    val old = s.friends.firstOrNull { it.id == card.id }
    if (old != null && old.sent > card.sent) return Reply(Tone.INFO, "Tin nhắn này cũ hơn điểm đang có", "${old.name}: ${old.xp.grouped()} XP, ngày ${LocalDate.parse(old.sent).dayMonth()}.")
    if (old == null && s.friends.size >= MAX_FRIENDS) return Reply(Tone.WARN, "Đã đủ $MAX_FRIENDS người bạn", "Xóa bớt một người rồi thêm lại.")
    s = s.withFriends(listOf(card))
    log("${if (old == null) "kết bạn" else "cập nhật bạn"} | ${card.name} | ${card.xp.grouped()} XP")
    val row = "${card.xp.grouped()} XP, cấp ${levelForXp(card.xp)}"
    return if (old == null) Reply(Tone.OK, "Đã kết bạn với ${card.name}", "$row. Đã vào bảng xếp hạng.") else Reply(Tone.OK, "Đã cập nhật ${card.name}", "$row.")
}

/** Ghi điểm mới của bạn bè: thêm người chưa có, thay người đã có. */
fun GameState.withFriends(cards: List<Friend>): GameState {
    val fresh = cards.filter { it.id != playerId }.associateBy { it.id }
    val kept = friends.map { f -> fresh[f.id]?.takeIf { it.sent >= f.sent } ?: f }
    return copy(friends = (kept + fresh.values.filter { c -> friends.none { it.id == c.id } }).take(MAX_FRIENDS))
}
