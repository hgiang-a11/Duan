package vn.hethong.core

import java.time.LocalDate

enum class Tone { OK, INFO, WARN, BAD, REWARD }

/** Một câu trả lời của Hệ thống. */
data class Reply(
    val tone: Tone,
    val title: String,
    val lines: List<String> = emptyList(),
    /** Việc này còn thiếu ảnh: giao diện mở phần chụp ảnh. */
    val needsPhoto: Boolean = false,
) {
    constructor(tone: Tone, title: String, vararg lines: String?) : this(tone, title, lines.filterNotNull().filter { it.isNotEmpty() })

    /** Đúng kiểu tin nhắn ở mục 15. */
    val text: String
        get() {
            val icon = when (tone) {
                Tone.OK -> "✅ "
                Tone.BAD, Tone.WARN -> "⚠ "
                else -> ""
            }
            return (listOf("[HỆ THỐNG] $icon$title") + lines).joinToString("\n")
        }

    /** Hệ thống có nhận việc này không. */
    val accepted: Boolean get() = tone == Tone.OK || tone == Tone.REWARD
}

/**
 * Một thao tác lên trạng thái. Tạo mới cho mỗi lần bấm, dùng chung đúng một lần xem giờ [now].
 * Các nhóm luật nằm ở file riêng dưới dạng hàm mở rộng: Day, Eat, Study, Movement, Punish, Items, Night, ChallengePlay.
 */
class Game(state: GameState, val now: Moment) {
    var s: GameState = state
        internal set

    /** Thông báo phụ phát sinh trong lúc xử lý, ví dụ tự mở ngày. */
    val notices = mutableListOf<Reply>()

    val today: LocalDate get() = now.date
    val phase: Phase get() = s.phase(now)

    /** Bản ghi hôm nay (đã mở hoặc xem trước). */
    val rec: DayRecord get() = s.recordOrPreview(today)

    // --- ghi chép ------------------------------------------------------------

    internal fun edit(date: LocalDate, change: (DayRecord) -> DayRecord) {
        s = s.copy(days = s.days + (date.toString() to change(s.recordOrPreview(date))))
    }

    internal fun log(text: String, date: LocalDate = today, minute: Int = now.minute) {
        s = s.copy(log = (s.log + LogEntry(date.toString(), minute, text)).takeLast(MAX_LOG))
    }

    /** Cộng XP và chỉ số vào ngày [date]. Số âm ở đây là sửa lại lần ghi trước, không phải bị trừ phạt. */
    internal fun gain(xp: Int, stats: Stats = Stats(), date: LocalDate = today) {
        s = s.copy(xp = (s.xp + xp).coerceAtLeast(0), stats = s.stats + stats)
        edit(date) { it.copy(xpGained = it.xpGained + xp, gained = it.gained + stats) }
        val level = s.level
        if (level > s.topLevel) {
            s = s.copy(topLevel = level, rewardsWaiting = s.rewardsWaiting + (level - s.topLevel))
            notices += Reply(
                Tone.REWARD, "Lên cấp $level",
                "Cấp bậc ${Rank.ofLevel(level).letter} · chọn 1 thẻ thưởng trong Kho",
            )
        }
    }

    /** Trừ XP vì vi phạm. Bị trừ về 0 là điều kiện reset 1. */
    internal fun lose(xp: Int, date: LocalDate = today) {
        val after = (s.xp - xp).coerceAtLeast(0)
        val lost = s.xp - after
        s = s.copy(xp = after)
        edit(date) { it.copy(xpLost = it.xpLost + lost, wiped = it.wiped || after == 0) }
    }

    internal fun addItem(item: Item, count: Int = 1) {
        val next = (s.item(item) + count).coerceAtLeast(0)
        s = s.copy(items = if (next == 0) s.items - item else s.items + (item to next))
    }

    companion object {
        internal const val MAX_LOG = 3000
    }
}

/** "+15 XP · Thể lực +2" */
internal fun gainLine(xp: Int, stats: Stats = Stats()): String =
    listOf(if (xp != 0) "${xp.signed()} XP" else "", stats.gainText).filter { it.isNotEmpty() }.joinToString(" · ")

/** "Thẻ hoãn ×2 · Thẻ chờ đợi ×1" */
fun GameState.itemsText(): String =
    Item.entries.filter { item(it) > 0 }.joinToString(" · ") { "${it.label} ×${item(it)}" }.ifEmpty { "không có" }

internal fun GameState.itemsLogText(): String =
    Item.entries.filter { item(it) > 0 }.joinToString(", ") { "${it.label.lowercase()} ${item(it)}" }.ifEmpty { "không" }
