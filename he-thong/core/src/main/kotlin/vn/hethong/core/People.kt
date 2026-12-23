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
) {
    val level: Int get() = levelForXp(xp)
    val rank: Rank get() = Rank.ofLevel(level)
}

/** Một người tìm thấy. [card] có khi tìm bằng tin nhắn của họ, là thứ cần để kết bạn. */
data class Found(val person: Person, val card: Friend? = null)

const val MAX_JOB = 60
val AGES = 1..120

private fun Rival.person(xp: Int, friend: Boolean) =
    Person(code, name, Face.entries[id - 1], about.substringBefore(" tuổi").toInt(), about.substringAfter(", ").replaceFirstChar(Char::uppercase), xp, friend = friend)

fun Friend.person(friend: Boolean) = Person(id, name, face ?: Face.of(id), age, job, xp, friend = friend, sent = sent)

/** Hồ sơ của chính người chơi. */
val GameState.self: Person get() = Person(playerId, playerName, playerFace, playerAge, playerJob, xp, me = true)

/** Mọi người có trên máy này, trừ chính mình: 8 người chơi ảo và bạn bè đã thêm. */
val GameState.people: List<Person>
    get() = race.racers.map { rival(it.id).person(it.xp, it.id in mates) } + friends.map { it.person(true) }

/** Người đã kết bạn, điểm cao trước. */
val GameState.mateList: List<Person> get() = people.filter { it.friend }.sortedByDescending { it.xp }

fun GameState.person(id: String): Person? = if (id == playerId) self else people.firstOrNull { it.id == id }

/**
 * Tìm người bằng tên (không cần dấu), bằng ID, hoặc bằng cả tin nhắn bạn mình gửi.
 * Chưa có máy chủ nên chỉ thấy người có sẵn trên máy và người nằm trong tin nhắn đó.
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
    return (listOf(self) + people).filter { it.id.startsWith(id) || words in it.plain() }
        .sortedWith(compareByDescending<Person> { it.plain().startsWith(words) || it.id == id }.thenBy { it.me }.thenBy { it.name })
        .map { Found(it) }
}

/** Kết bạn với một người chơi ảo. Họ có sẵn trong bảng xếp hạng nên chỉ vào danh sách bạn. */
fun Game.befriend(id: String): Reply {
    val rival = RIVALS.firstOrNull { it.code == id } ?: return Reply(Tone.WARN, "Không thấy người này")
    if (rival.id in s.mates) return Reply(Tone.INFO, "${rival.name} đã là bạn")
    s = s.copy(mates = s.mates + rival.id)
    log("kết bạn | ${rival.name}")
    return Reply(Tone.OK, "Đã kết bạn với ${rival.name}")
}

/** Xóa bạn. Người chơi ảo vẫn ở lại bảng xếp hạng, bạn thêm bằng tin nhắn thì rời bảng. */
fun Game.unfriend(id: String): Reply {
    val who = s.person(id)?.takeIf { it.friend } ?: return Reply(Tone.INFO, "Không còn người này")
    val mate = RIVALS.firstOrNull { it.code == id }
    s = if (mate != null) s.copy(mates = s.mates - mate.id) else s.copy(friends = s.friends.filter { it.id != id })
    log("xóa bạn | ${who.name}")
    return if (mate != null) Reply(Tone.OK, "Đã xóa ${who.name} khỏi bạn bè") else Reply(Tone.OK, "Đã xóa ${who.name}", "Đã bỏ khỏi bảng xếp hạng.")
}
