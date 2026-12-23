package vn.hethong.core

import kotlinx.serialization.Serializable

/** Ảnh đại diện, đúng thứ tự ô trong ảnh chân dung. 8 hình đầu của 8 người chơi ảo, còn lại để người chơi chọn. */
@Serializable
enum class Face(val label: String) {
    ETHAN("Ethan"), MIA("Mia"), LUCAS("Lucas"), KEVIN("Kevin"), SOFIA("Sofia"), NOAH("Noah"), HANNAH("Hannah"), DANIEL("Daniel"),
    LU_KHACH("Lữ khách"), HIEP_SI("Hiệp sĩ"), CUNG_THU("Cung thủ"), PHAP_SU("Pháp sư"), VIKING("Người Viking"), CONG_CHUA("Công chúa"),
    HOANG_TU("Hoàng tử"), THO_REN("Thợ rèn"), NU_KIEM_SI("Nữ kiếm sĩ"), HOC_GIA("Học giả"), NINJA("Ninja"), MEO("Mèo");

    companion object {
        /** Các hình người chơi được chọn. */
        val CHOICES: List<Face> = entries.drop(8)

        /** Hình cho người bạn chưa gửi ảnh đại diện: cùng một ID thì luôn ra cùng một hình. */
        fun of(id: String): Face = CHOICES[Math.floorMod(id.hashCode(), CHOICES.size)]
    }
}

/** Những gì hiện trong khung hồ sơ, một kiểu cho người chơi ảo, bạn bè và chính mình. */
data class Person(
    /** ID, hoặc [Rival.key] với người chơi ảo. */
    val id: String,
    val name: String,
    val face: Face,
    val age: Int?,
    val job: String,
    val xp: Int,
    val me: Boolean = false,
    /** Đã kết bạn. */
    val friend: Boolean = false,
    /** Điểm là điểm của ngày này. null = điểm lúc nào cũng mới. */
    val sent: String? = null,
    /** Người chơi ảo: không có ID, không kết bạn được. */
    val npc: Boolean = false,
    /** Ảnh tự tải lên, xem [GameState.playerPhoto]. */
    val photo: String? = null,
) {
    val level: Int get() = levelForXp(xp)
    val rank: Rank get() = Rank.ofLevel(level)
}

/** Một người tìm thấy. [card] có khi tìm bằng tin nhắn của họ, là thứ cần để kết bạn. */
data class Found(val person: Person, val card: Friend? = null)

const val MAX_JOB = 60
val AGES = 1..120

private fun Rival.person(xp: Int) =
    Person(key, name, Face.entries[id - 1], about.substringBefore(" tuổi").toInt(), about.substringAfter(", ").replaceFirstChar(Char::uppercase), xp, npc = true)

fun Friend.person(friend: Boolean) = Person(id, name, face ?: Face.of(id), age, job, xp, friend = friend, sent = sent)

/** Hồ sơ của chính người chơi. */
val GameState.self: Person get() = Person(playerId, playerName, playerFace, playerAge, playerJob, xp, me = true, photo = playerPhoto)

/** Người đã kết bạn, điểm cao trước. */
val GameState.mates: List<Person> get() = friends.map { it.person(true) }.sortedByDescending { it.xp }

/** Hồ sơ của một người trong bảng xếp hạng: chính mình, bạn bè, hoặc người chơi ảo theo [Rival.key]. */
fun GameState.person(id: String): Person? =
    if (id == playerId) self
    else friends.firstOrNull { it.id == id }?.person(true) ?: race.racers.firstOrNull { rival(it.id).key == id }?.let { rival(it.id).person(it.xp) }

/**
 * Tìm người bằng tên (không cần dấu), bằng ID, hoặc bằng cả tin nhắn bạn mình gửi. Người chơi ảo không có ID nên không tìm được.
 * Chưa có máy chủ nên chỉ thấy bạn bè đã thêm và người nằm trong tin nhắn đó.
 */
fun GameState.search(text: String): List<Found> {
    FriendCode.read(text)?.let { card ->
        if (card.id == playerId) return listOf(Found(self))
        val known = friends.firstOrNull { it.id == card.id }
        // Đã là bạn mà tin nhắn không có gì mới hơn thì chỉ hiện người đó.
        if (known != null && (card.sent < known.sent || card == known)) return listOf(Found(known.person(true)))
        return listOf(Found(card.person(known != null), card))
    }
    val words = text.trim().unaccent().lowercase()
    if (words.isEmpty()) return emptyList()
    val id = Regex("[2-9A-HJ-NP-Z]{8}").find(text.uppercase())?.value ?: text.trim().uppercase()
    fun Person.plain() = name.unaccent().lowercase()
    return (listOf(self) + mates).filter { it.id.startsWith(id) || words in it.plain() }
        .sortedWith(compareByDescending<Person> { it.plain().startsWith(words) || it.id == id }.thenBy { it.me }.thenBy { it.name })
        .map { Found(it) }
}

/** Xóa bạn. Họ rời luôn bảng xếp hạng. */
fun Game.unfriend(id: String): Reply {
    val who = s.friends.firstOrNull { it.id == id } ?: return Reply(Tone.INFO, "Không còn người này")
    s = s.copy(friends = s.friends - who)
    log("xóa bạn | ${who.name}")
    return Reply(Tone.OK, "Đã xóa ${who.name}", "Đã bỏ khỏi bảng xếp hạng.")
}
