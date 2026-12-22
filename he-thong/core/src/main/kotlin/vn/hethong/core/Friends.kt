package vn.hethong.core

import java.time.LocalDate
import java.util.Base64
import java.util.zip.CRC32
import kotlinx.serialization.Serializable

/** Một người bạn trong bảng xếp hạng, hoặc tấm danh thiếp của chính mình. Điểm là điểm lúc gửi mã. */
@Serializable
data class Friend(
    val id: String,
    val name: String,
    val xp: Int,
    /** XP của riêng ngày gửi mã. */
    val today: Int = 0,
    /** Số ngày hoàn hảo liên tiếp. */
    val streak: Int = 0,
    /** Ngày gửi mã. */
    val sent: String,
)

/**
 * Mã kết bạn: một đoạn chữ ngắn chứa tên và điểm, gửi qua tin nhắn được. Có số kiểm tra ở cuối nên chép thiếu
 * hay sai một chữ là biết ngay.
 */
object FriendCode {
    private const val HEAD = "HT1-"
    private const val LETTERS = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ"

    fun newId(): String = String(CharArray(8) { LETTERS.random() })

    fun of(card: Friend): String {
        val day = LocalDate.parse(card.sent).toEpochDay()
        val body = "${card.id}|${card.xp}|${card.today}|${card.streak}|$day|${card.name}".toByteArray()
        return HEAD + Base64.getUrlEncoder().withoutPadding().encodeToString(body + check(body))
    }

    /** Tìm và đọc mã trong một đoạn chữ bất kỳ. null nếu không có mã hoặc mã hỏng. */
    fun read(text: String): Friend? = runCatching {
        val code = Regex("$HEAD([A-Za-z0-9_-]+)").find(text)!!.groupValues[1]
        val all = Base64.getUrlDecoder().decode(code)
        val body = all.copyOf(all.size - 3)
        require(check(body).contentEquals(all.copyOfRange(all.size - 3, all.size)))
        val part = String(body).split("|", limit = 6)
        Friend(
            id = part[0].also { require(it.length == 8) }, name = part[5].trim().take(MAX_NAME).also { require(it.isNotEmpty()) },
            xp = part[1].toInt().also { require(it in 0..99_999_999) }, today = part[2].toInt(), streak = part[3].toInt().coerceAtLeast(0),
            sent = LocalDate.ofEpochDay(part[4].toLong()).toString(),
        )
    }.getOrNull()

    private fun check(body: ByteArray): ByteArray = CRC32().apply { update(body) }.value.let { v -> byteArrayOf((v shr 16).toByte(), (v shr 8).toByte(), v.toByte()) }

    const val MAX_NAME = 24
}

/** Danh thiếp của người chơi lúc này. */
fun GameState.card(today: LocalDate): Friend =
    Friend(playerId, playerName, xp, record(today)?.let { it.xpGained - it.xpLost } ?: 0, perfectStreak, today.toString())

const val MAX_FRIENDS = 60

/** Kết bạn bằng mã. Người đã là bạn thì cập nhật điểm. */
fun Game.addFriend(text: String): Reply {
    val card = FriendCode.read(text) ?: return Reply(Tone.WARN, "Mã kết bạn không đúng", "Mã bắt đầu bằng HT1-. Chép lại nguyên đoạn bạn mình gửi.")
    if (card.id == s.playerId) return Reply(Tone.INFO, "Đây là mã của chính bạn", "Gửi mã này cho bạn bè, rồi dán mã của họ vào đây.")
    val old = s.friends.firstOrNull { it.id == card.id }
    if (old != null && old.sent > card.sent) return Reply(Tone.INFO, "Mã này cũ hơn điểm đang có", "${old.name}: ${old.xp.grouped()} XP, ngày ${LocalDate.parse(old.sent).dayMonth()}.")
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

fun Game.removeFriend(id: String): Reply {
    val friend = s.friends.firstOrNull { it.id == id } ?: return Reply(Tone.INFO, "Không còn người này")
    s = s.copy(friends = s.friends - friend)
    log("xóa bạn | ${friend.name}")
    return Reply(Tone.OK, "Đã xóa ${friend.name}", "Đã bỏ khỏi bảng xếp hạng.")
}
