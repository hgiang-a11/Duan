package vn.hethong.core

import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sign
import kotlinx.serialization.Serializable

/** Biến cố đang chạy: loại nào (0–2) và bắt đầu ngày nào. */
@Serializable
data class ActiveEvent(val index: Int, val start: String) {
    fun moveOn(rival: Rival, date: LocalDate): Move? =
        rival.events[index].days.getOrNull(daysBetween(LocalDate.parse(start), date))

    fun lastDay(rival: Rival): LocalDate =
        LocalDate.parse(start).plusDays(rival.events[index].days.size - 1L)
}

/** Trạng thái mang sang của một người chơi ảo (mục 7, phần 5). */
@Serializable
data class Racer(
    val id: Int,
    val xp: Int = 0,
    /** h: điểm thực nhận ở ca cày gần nhất. */
    val h: Int = 0,
    /** n: số ca cày liền ngay trước mà không tăng. */
    val n: Int = 0,
    /** Ca kế tiếp chạy hàm tự động (Ethan: Ổn định, Lucas: Uể oải). */
    val auto: Boolean = false,
    /** Bảng đặc biệt còn mấy ca: Mia Tự ép, Sofia Cảm hứng, Hannah Kiệt sức. */
    val special: Int = 0,
    val phase: HannahPhase = HannahPhase.HAM_HO,
    val fatigue: Int = 0,
    val event: ActiveEvent? = null,
    /** Tổng điểm của ngày đang tính. */
    val today: Int = 0,
)

@Serializable
data class ShiftResult(
    val rival: Int,
    val move: Move,
    val points: Int,
    /** Tên ngắn của biến cố nếu ca này chạy theo biến cố. */
    val event: String? = null,
    val auto: Boolean = false,
    val special: Boolean = false,
) {
    val text: String
        get() {
            val tail = when {
                event != null -> " ★ $event"
                move != Move.ON_DINH -> " ${move.label}"
                else -> ""
            }
            return "${rival(rival).firstName} ${points.signed()}$tail"
        }
}

@Serializable
data class ShiftLog(val date: String, val shift: Int, val results: List<ShiftResult>) {
    val text: String get() = results.joinToString(" · ") { it.text }
}

fun shiftRange(shift: Int): String =
    "${((shift - 1) * 3).toString().padStart(2, '0')}–${(shift * 3).toString().padStart(2, '0')}h"

/** Bảng xếp hạng 8 người chơi ảo (tài liệu bangxephang.txt). */
@Serializable
data class RaceState(
    val season: Int = 1,
    val seasonStart: String,
    /** Ca cuối cùng đã ghi. lastShift = 0 nghĩa là chưa ca nào của ngày [lastDate]. */
    val lastDate: String,
    val lastShift: Int = 0,
    val racers: List<Racer>,
    val recent: List<ShiftLog> = emptyList(),
    /** 10 dòng ghi nhớ gần nhất, đúng mẫu mục 7. */
    val lines: List<String> = emptyList(),
) {
    fun racer(id: Int): Racer = racers[id - 1]

    companion object {
        const val DAILY_CAP = 250
        const val KEEP_LINES = 10
        const val KEEP_SHIFTS = 24

        /** Mùa giải mới: mọi người về điểm xuất phát (mục 8). */
        fun newSeason(season: Int, start: LocalDate): RaceState = RaceState(
            season = season,
            seasonStart = start.toString(),
            lastDate = start.toString(),
            lastShift = 0,
            racers = RIVALS.map { Racer(id = it.id, xp = it.startXp) },
        )
    }
}

class RaceAdvance(
    val state: RaceState,
    /** Tính tiếp bảng số từ đây, ví dụ để quay thẻ ngày hoàn hảo. */
    val reader: TableReader,
    val computed: List<ShiftLog>,
)

/** Làm tròn đến bội của 5 gần nhất, đúng giữa thì ra xa số 0 (52,5 → 55; −17,5 → −20). */
internal fun roundTo5(value: Double): Int {
    val magnitude = floor(kotlin.math.abs(value) / 5.0 + 0.5 + 1e-9).toInt() * 5
    return if (value.sign < 0) -magnitude else magnitude
}

/**
 * Tính bù mọi ca đã kết thúc mà chưa ghi, theo thứ tự thời gian (mục 2, 4, 5).
 * [playerXp] là U: XP hiện tại của Bạn.
 */
fun RaceState.advance(now: Moment, playerXp: Int, reader: TableReader = RandomTable.reader(now)): RaceAdvance {
    val start = LocalDate.parse(seasonStart)
    var date = LocalDate.parse(lastDate)
    var shift = lastShift
    var current = racers
    val computed = mutableListOf<ShiftLog>()

    while (true) {
        if (shift >= 8) {
            date = date.plusDays(1)
            shift = 0
        }
        val finished = when {
            date < now.date -> 8
            date == now.date -> now.finishedShifts
            else -> 0
        }
        if (shift >= finished) break
        shift++

        if (shift == 1) current = startOfDay(current, date, reader)
        val results = mutableListOf<ShiftResult>()
        current = current.map { racer ->
            val rival = rival(racer.id)
            if (!rival.works(date, shift)) {
                racer
            } else {
                val (next, result) = play(rival, racer, date, shift, reader.next(), playerXp, start)
                results += result
                next
            }
        }
        computed += ShiftLog(date.toString(), shift, results)
    }

    if (computed.isEmpty()) return RaceAdvance(this, reader, computed)

    var next = copy(
        lastDate = computed.last().date,
        lastShift = computed.last().shift,
        racers = current,
        recent = (recent + computed).takeLast(RaceState.KEEP_SHIFTS),
    )
    next = next.copy(lines = (lines + next.memoryLine(now, reader, computed, playerXp)).takeLast(RaceState.KEEP_LINES))
    return RaceAdvance(next, reader, computed)
}

/** Ca 1: xóa tổng ngày cũ, bỏ biến cố đã hết hạn, rồi kiểm tra biến cố mới cho người 1 đến 8. */
private fun startOfDay(racers: List<Racer>, date: LocalDate, reader: TableReader): List<Racer> = racers.map { old ->
    val rival = rival(old.id)
    val running = old.event?.takeIf { it.moveOn(rival, date) != null }
    val digit = reader.next()
    val blocked = running != null || (old.id == Rival.HANNAH && old.phase != HannahPhase.CAN_BANG)
    val event = when {
        blocked -> running
        digit != 9 -> null
        else -> ActiveEvent(
            index = when (reader.next()) {
                in 0..3 -> 0
                in 4..6 -> 1
                else -> 2
            },
            start = date.toString(),
        )
    }
    old.copy(today = 0, event = event)
}

/**
 * Một người cày một ca. Thứ tự chọn hàm (mục 5): biến cố → hàm tự động → bảng đặc biệt → bảng thường.
 *
 * Trong những ngày có biến cố, mọi nét riêng tạm dừng rồi chạy tiếp khi hết biến cố. Cách hiểu này khớp
 * với hai câu của mục 5: Lucas ngủ bù "ở ca cày đầu tiên sau biến cố" và Sofia "Bùng nổ (rồi vào Cảm hứng)".
 */
private fun play(
    rival: Rival,
    racer: Racer,
    date: LocalDate,
    shift: Int,
    digit: Int,
    playerXp: Int,
    seasonStart: LocalDate,
): Pair<Racer, ShiftResult> {
    val b = rival.power(seasonStart, date)
    val eventMove = racer.event?.moveOn(rival, date)
    val useAuto = eventMove == null && racer.auto
    val useSpecial = eventMove == null && !useAuto && racer.special > 0

    val move = when {
        eventMove != null -> eventMove
        useAuto -> if (racer.id == Rival.LUCAS) Move.UE_OAI else Move.ON_DINH
        useSpecial && racer.id == Rival.MIA -> MIA_TU_EP[digit]
        useSpecial && racer.id == Rival.SOFIA -> SOFIA_CAM_HUNG[digit]
        else -> rival.table(date, shift, racer.phase)[digit]
    }

    val raw = roundTo5(rawPoints(move, b, racer, playerXp))
    // Trần ngày +250, và XP không xuống dưới 0.
    val capped = if (raw > 0) min(raw, max(0, RaceState.DAILY_CAP - racer.today)) else raw
    val points = max(capped, -racer.xp)
    val noGain = raw <= 0

    var next = racer.copy(
        xp = racer.xp + points,
        h = points,
        n = if (noGain) racer.n + 1 else 0,
        today = racer.today + points,
    )

    val inEvent = eventMove != null
    next = when (racer.id) {
        Rival.ETHAN -> if (inEvent) next else next.copy(auto = noGain)
        Rival.LUCAS -> when {
            move == Move.BUNG_NO -> next.copy(auto = true)
            inEvent -> next
            else -> next.copy(auto = false)
        }
        Rival.MIA -> when {
            inEvent -> next
            useSpecial -> next.copy(special = 0) // ca Tự ép không gây thêm Tự ép
            else -> next.copy(special = if (noGain) 1 else 0)
        }
        Rival.SOFIA -> when {
            useSpecial -> next.copy(special = racer.special - 1)
            move == Move.BUNG_NO && racer.special == 0 -> next.copy(special = 3)
            else -> next
        }
        Rival.HANNAH -> if (inEvent) next else hannah(next, racer, move)
        else -> next
    }

    return next to ShiftResult(
        rival = racer.id,
        move = move,
        points = points,
        event = if (inEvent) rival.events[racer.event!!.index].short else null,
        auto = useAuto,
        special = useSpecial || (racer.id == Rival.HANNAH && racer.phase == HannahPhase.KIET_SUC),
    )
}

/** Độ mỏi của Hannah: chạm 15 → kiệt sức 16 ca → cân bằng đến hết mùa. */
private fun hannah(next: Racer, before: Racer, move: Move): Racer = when (before.phase) {
    HannahPhase.HAM_HO -> {
        val tired = move == Move.HANG_SAY || move == Move.BUNG_NO || move == Move.THEO_DA
        val fatigue = before.fatigue + if (tired) 1 else 0
        if (fatigue >= 15) next.copy(phase = HannahPhase.KIET_SUC, fatigue = 15, special = 16)
        else next.copy(fatigue = fatigue)
    }
    HannahPhase.KIET_SUC -> {
        val left = before.special - 1
        if (left <= 0) next.copy(phase = HannahPhase.CAN_BANG, special = 0) else next.copy(special = left)
    }
    HannahPhase.CAN_BANG -> next
}

private fun rawPoints(move: Move, b: Int, racer: Racer, playerXp: Int): Double = when (move) {
    Move.ON_DINH -> b.toDouble()
    Move.HANG_SAY -> 1.5 * b
    Move.BUNG_NO -> 2.0 * b
    Move.THEO_DA -> if (racer.h > 0) min(racer.h + 5.0, 2.0 * b) else 0.5 * b
    Move.LAI_KEP -> max(racer.xp / 100.0, 0.5 * b)
    Move.UE_OAI -> 0.5 * b
    Move.NGHI -> 0.0
    Move.MAT_DONG_LUC -> -0.5 * b
    Move.SUP_DO -> -b.toDouble()
    Move.CAY_BU -> min(b + 10.0 * racer.n, 3.0 * b)
    Move.DUOI_THEO -> if (playerXp > racer.xp) min(b + (playerXp - racer.xp) / 10.0, 2.5 * b) else b.toDouble()
}

// ---------------------------------------------------------------------------
// Hiển thị (mục 2)
// ---------------------------------------------------------------------------

data class RaceRow(
    val place: Int,
    /** Người chơi ảo. null với người chơi và bạn bè. */
    val rival: Rival?,
    val name: String,
    val xp: Int,
    val level: Int,
    val rank: Rank,
    val today: Int,
    /** Đang cày hoặc đang nghỉ. Chỉ có với người chơi ảo. */
    val working: Boolean?,
    val friend: Friend? = null,
) {
    /** Dòng của chính người chơi. */
    val me: Boolean get() = rival == null && friend == null
}

/** Bảng 9 dòng cộng bạn bè, XP từ cao xuống thấp, bằng điểm thì chung hạng. */
fun RaceState.rows(now: Moment, playerXp: Int, playerToday: Int, playerName: String = "Bạn", friends: List<Friend> = emptyList()): List<RaceRow> {
    val runningShift = now.finishedShifts + 1
    val computedToday = lastDate == now.date.toString()
    val all = racers.map { racer ->
        val rival = rival(racer.id)
        RaceRow(
            place = 0, rival = rival, name = rival.name, xp = racer.xp,
            level = levelForXp(racer.xp), rank = Rank.ofXp(racer.xp),
            today = if (computedToday) racer.today else 0,
            working = rival.works(now.date, runningShift),
        )
    } + RaceRow(
        place = 0, rival = null, name = playerName, xp = playerXp,
        level = levelForXp(playerXp), rank = Rank.ofXp(playerXp), today = playerToday, working = null,
    ) + friends.map { f ->
        RaceRow(
            place = 0, rival = null, name = f.name, xp = f.xp, level = levelForXp(f.xp), rank = Rank.ofXp(f.xp),
            today = if (f.sent == now.date.toString()) f.today else 0, working = null, friend = f,
        )
    }
    return all.sortedWith(compareByDescending<RaceRow> { it.xp }.thenBy { if (it.me) 0 else if (it.friend != null) 1 else 1 + it.rival!!.id })
        .map { row -> row.copy(place = 1 + all.count { it.xp > row.xp }) }
}

/** Hạng của người chơi, tính cả bạn bè. */
val GameState.place: Int get() = 1 + race.racers.count { it.xp > xp } + friends.count { it.xp > xp }

/** Số người trong bảng xếp hạng. */
val GameState.players: Int get() = race.racers.size + 1 + friends.size

/** Dòng ghi nhớ đúng mẫu mục 7. */
private fun RaceState.memoryLine(now: Moment, reader: TableReader, computed: List<ShiftLog>, playerXp: Int): String {
    val byDay = computed.groupBy { it.date }
    val days = byDay.entries.joinToString(", ") { (iso, shifts) ->
        val date = LocalDate.parse(iso)
        val range = if (shifts.size == 1) "ca ${shifts[0].shift}" else "ca ${shifts.first().shift}–${shifts.last().shift}"
        "$range ngày ${date.dayMonth()} (${date.weekdayText()})"
    }
    // Tính bù nhiều ngày thì chỉ ghi chi tiết 8 ca cuối cho gọn.
    val detail = computed.takeLast(8).joinToString(" | ") { log ->
        val prefix = if (byDay.size > 1) "${LocalDate.parse(log.date).dayMonth()} " else ""
        "${prefix}Ca ${log.shift}: ${log.text.ifEmpty { "không ai cày" }}"
    }
    val lastDay = LocalDate.parse(lastDate)
    val xp = racers.joinToString(" · ") { "${rival(it.id).firstName} ${it.xp.grouped()}" }
    val moved = racers.filter { it.today != 0 }
    val today = (moved.map { "${rival(it.id).firstName} ${it.today.signed()}" } +
        if (moved.size < racers.size) listOf("còn lại 0") else emptyList()).joinToString(" · ")
    val state = buildList {
        add("h " + racers.joinToString(" · ") { "${rival(it.id).firstName} ${if (it.h < 0) "−${-it.h}" else it.h}" })
        add("Daniel n ${racer(Rival.DANIEL).n}")
        if (racer(Rival.ETHAN).auto) add("Ethan tự động Ổn định")
        if (racer(Rival.LUCAS).auto) add("Lucas tự động Uể oải")
        if (racer(Rival.MIA).special > 0) add("Mia Tự ép còn 1 ca")
        racer(Rival.SOFIA).special.let { if (it > 0) add("Sofia Cảm hứng còn $it ca") }
        racer(Rival.HANNAH).let {
            add(
                when (it.phase) {
                    HannahPhase.HAM_HO -> "Hannah Hăm hở mỏi ${it.fatigue}"
                    HannahPhase.KIET_SUC -> "Hannah Kiệt sức còn ${it.special} ca"
                    HannahPhase.CAN_BANG -> "Hannah Cân bằng"
                },
            )
        }
    }.joinToString(" · ")
    val events = racers.mapNotNull { racer ->
        val rival = rival(racer.id)
        val event = racer.event ?: return@mapNotNull null
        val move = event.moveOn(rival, lastDay) ?: return@mapNotNull null
        "${rival.firstName} ${rival.events[event.index].short} (${move.label}) đến hết ${event.lastDay(rival).dayMonth()}"
    }.ifEmpty { listOf("không") }.joinToString(" · ")

    return "${now.date.dayMonth()} ${clockText(now.minute)} | tính $days | số phận ${reader.startText} | $detail" +
        " | XP: $xp | hôm nay ${lastDay.dayMonth()}: $today | trạng thái: $state | biến cố: $events" +
        " | Bạn ${playerXp.grouped()}, hạng ${racers.count { it.xp > playerXp } + 1}/9"
}
