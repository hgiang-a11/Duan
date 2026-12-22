package vn.hethong.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import vn.hethong.core.Game
import vn.hethong.core.GameState
import vn.hethong.core.Go
import vn.hethong.core.Item
import vn.hethong.core.Meal
import vn.hethong.core.MissionId
import vn.hethong.core.Moment
import vn.hethong.core.NightReport
import vn.hethong.core.Options
import vn.hethong.core.Phase
import vn.hethong.core.Reply
import vn.hethong.core.SessionKind
import vn.hethong.core.StateCodec
import vn.hethong.core.Tone
import vn.hethong.core.command
import vn.hethong.core.dayMonth
import vn.hethong.core.phase
import vn.hethong.core.settle
import vn.hethong.core.studySession

enum class Tab { TODAY, CALENDAR, BOARD, BAG }

/** Màn hình mở đè lên các thẻ chính. */
sealed interface Page {
    data object Study : Page
    data object LessonResult : Page
    data object Workout : Page
    data class PenaltyWork(val id: Int) : Page
    data object Night : Page
    /** [fresh] = vừa chốt xong: chạy đủ hiệu ứng dập dấu, quay số, lật thẻ. */
    data class Report(val report: NightReport, val fresh: Boolean = false) : Page
    data object ChallengePlay : Page
    data object Settings : Page
    data object WeekPlan : Page
    data object RulesBook : Page
    data object Journal : Page
    data object DataPage : Page
}

/** Tờ thép trượt lên từ dưới. */
sealed interface Sheet {
    data class Eat(val meal: Meal, val text: String = "", val at: Int? = null) : Sheet
    /** Ăn bù trước khi ngủ, sau khi đã tổng kết. */
    data object Extra : Sheet
    data class StartStudy(val kind: SessionKind, val mission: MissionId? = null) : Sheet
    data object English : Sheet
    data class Move(val text: String = "") : Sheet
    data object Weigh : Sheet
    data class Defer(val mission: MissionId? = null) : Sheet
    data object Sick : Sheet
    data object Command : Sheet
    data class RivalInfo(val id: Int) : Sheet
    data class UseItem(val item: Item) : Sheet
    data object Reward : Sheet
    data class DayInfo(val date: LocalDate) : Sheet
}

class News(val reply: Reply, val id: Int)

/** Một dòng trong ô Lệnh. */
class Said(val mine: Boolean, val text: String, val tone: Tone = Tone.INFO, val board: Boolean = false)

/**
 * Bộ điều khiển của app: giữ trạng thái chơi, giờ hiện tại và màn đang mở. Không dính gì tới Android
 * nên chạy thử được trên máy tính. [state] là null khi chưa thiết lập lần đầu.
 */
@Stable
class AppModel(start: GameState?, private val vault: Vault, val device: Device, private val clock: () -> Moment) {
    var state: GameState? by mutableStateOf(start)
        private set
    val game: GameState get() = state!!

    /** Giờ dùng cho mọi màn hình, đổi mỗi phút và sau mỗi thao tác. */
    var now: Moment by mutableStateOf(clock())
        private set

    /** Giờ đổi mỗi giây, chỉ đồng hồ đếm mới đọc. */
    var tick: Moment by mutableStateOf(now)
        private set

    var tab by mutableStateOf(Tab.TODAY)
    val pages = mutableStateListOf<Page>()
    var sheet: Sheet? by mutableStateOf(null)
    val news = mutableStateListOf<News>()
    private var nextNews = 0
    val photos = mutableStateMapOf<String, List<Photo>>()
    val talk = mutableStateListOf<Said>()
    val workout = WorkoutRun()

    /** Cấp vừa đạt, để hiện màn lên cấp. */
    var levelUp: Int? by mutableStateOf(null)

    /** File sao lưu vừa mở, chờ người chơi xác nhận. */
    var opened: GameState? by mutableStateOf(null)
    var openedText: String? by mutableStateOf(null)

    val today: LocalDate get() = now.date
    val options: Options get() = game.options

    // --- thời gian -----------------------------------------------------------

    /** Gọi mỗi giây khi app đang hiện. */
    fun pulse() {
        val t = clock()
        tick = t
        if (t.minute != now.minute || t.date != now.date) {
            now = t
            if (state != null) settleQuietly()
        } else if (state?.challenge?.let { !it.finished && it.over(t) } == true) {
            settleQuietly()
        }
    }

    /** Gọi khi app được mở lại. */
    fun wake() {
        now = clock()
        tick = now
        if (state == null) return
        settleQuietly()
    }

    private fun settleQuietly() {
        val g = Game(game, now)
        g.settle()
        if (g.s != game || g.notices.isNotEmpty()) commit(g)
    }

    // --- thao tác ------------------------------------------------------------

    private fun commit(g: Game) {
        val before = state
        if (g.s != before) {
            state = g.s
            vault.save(g.s)
        }
        val rose = before != null && g.s.topLevel > before.topLevel
        if (rose) levelUp = g.s.level
        g.notices.filterNot { rose && it.title.startsWith("Lên cấp") }.forEach(::tell)
    }

    /** Chạy một thao tác của luật chơi rồi lưu lại. [quiet] = không hiện bảng tin cho câu trả lời chính. */
    fun act(quiet: Boolean = false, block: Game.() -> Reply): Reply {
        now = clock()
        tick = now
        val g = Game(game, now)
        g.settle()
        val reply = g.block()
        if (!quiet) tell(reply)
        commit(g)
        return reply
    }

    /** Gõ một dòng lệnh: trả lời hiện trong ô Lệnh, thiếu gì thì mở đúng màn để làm tiếp. */
    fun say(input: String) {
        val line = input.trim()
        if (line.isEmpty()) return
        now = clock()
        tick = now
        val g = Game(game, now)
        g.settle()
        val answers = g.command(line)
        talk += Said(true, line)
        answers.forEach { talk += Said(false, it.text, it.tone, it.board) }
        while (talk.size > 60) talk.removeAt(0)
        commit(g)
        // Nhiều dòng lệnh thì mở màn của câu trả lời cuối cùng còn cần làm thêm.
        val last = answers.lastOrNull { it.go != null } ?: return
        if (last.tone != Tone.INFO) {
            val lines = last.text.lines().map { it.removePrefix("[HỆ THỐNG] ").removePrefix("✅ ").removePrefix("⚠ ") }.filter { it.isNotBlank() }
            tell(Reply(last.tone, lines.first(), lines.drop(1).take(3)))
        }
        go(last.go!!)
    }

    /** Thao tác không có câu trả lời, ví dụ ghi đáp án đang làm dở. */
    fun change(block: Game.() -> Unit) {
        val g = Game(game, clock())
        g.block()
        commit(g)
    }

    /** Sửa cài đặt, lịch, tên. */
    fun edit(change: (GameState) -> GameState) {
        val next = change(game)
        if (next != game) {
            state = next
            vault.save(next)
        }
    }

    fun options(change: (Options) -> Options) = edit { it.copy(options = change(it.options)) }

    fun begin(first: GameState) {
        state = first
        vault.save(first)
        tab = Tab.TODAY
        pages.clear()
        sheet = null
        wake()
    }

    fun backup(label: String) = vault.backup(game, label)
    fun backups(): List<Backup> = vault.backups()

    fun restore(old: GameState) {
        vault.backup(game, "trước khi khôi phục")
        begin(old)
        tell(Reply(Tone.OK, "Đã khôi phục dữ liệu"))
    }

    fun restore(name: String) {
        val old = vault.read(name)
        if (old == null) tell(Reply(Tone.WARN, "Không đọc được bản sao lưu này")) else restore(old)
    }

    // --- bảng tin ------------------------------------------------------------

    fun tell(reply: Reply) {
        news += News(reply, nextNews++)
        when (reply.tone) {
            Tone.OK, Tone.REWARD -> buzz(Buzz.STAMP)
            Tone.WARN, Tone.BAD -> buzz(Buzz.WARN)
            Tone.INFO -> Unit
        }
    }

    fun buzz(kind: Buzz) {
        if (state?.options?.haptics != false) device.buzz(kind)
    }

    // --- điều hướng ----------------------------------------------------------

    fun open(page: Page) {
        sheet = null
        if (pages.lastOrNull() != page) pages += page
    }

    fun back() {
        if (levelUp != null) levelUp = null
        else if (sheet != null) sheet = null
        else if (pages.isNotEmpty()) pages.removeAt(pages.lastIndex)
        else tab = Tab.TODAY
    }

    val canGoBack: Boolean get() = levelUp != null || sheet != null || pages.isNotEmpty() || tab != Tab.TODAY

    fun close(page: Page) {
        pages.remove(page)
    }

    /** Mở đúng màn cho một việc. */
    fun go(to: Go) {
        when (to) {
            is Go.Eat -> sheet = Sheet.Eat(to.meal, to.text, to.at)
            Go.Study -> if (game.studySession() != null) open(Page.Study) else sheet = Sheet.StartStudy(SessionKind.HOC)
            Go.Side -> if (game.studySession() != null) open(Page.Study) else sheet = Sheet.StartStudy(SessionKind.MON_PHU)
            is Go.Carried -> if (game.studySession() != null) open(Page.Study) else sheet = Sheet.StartStudy(SessionKind.HOAN, to.mission)
            Go.English -> sheet = Sheet.English
            is Go.Move -> sheet = Sheet.Move(to.text)
            Go.Workout -> open(Page.Workout)
            Go.Weigh -> sheet = Sheet.Weigh
            is Go.PenaltyInfo -> open(Page.PenaltyWork(to.id))
            Go.Night -> open(Page.Night)
            Go.ChallengePlay -> open(Page.ChallengePlay)
            is Go.RivalInfo -> { show(Tab.BOARD); sheet = Sheet.RivalInfo(to.id) }
            Go.Bag -> show(Tab.BAG)
            Go.RulesBook -> open(Page.RulesBook)
            Go.Settings -> open(Page.Settings)
        }
    }

    fun show(next: Tab) {
        sheet = null
        pages.clear()
        tab = next
    }

    // --- ảnh, file -----------------------------------------------------------

    fun photosOf(slot: String): List<Photo> = photos[slot].orEmpty()
    fun prints(slot: String): List<String> = photosOf(slot).map { it.print }
    fun clearPhotos(slot: String) { photos.remove(slot) }

    fun photoArrived(slot: String, photo: Photo) {
        val day = photo.takenOn
        if (day != null && day != today) {
            tell(Reply(Tone.WARN, "Ảnh này chụp ngày ${day.dayMonth()}", "Chọn ảnh chụp hôm nay. Lần này không tính lỗi."))
            return
        }
        if (photosOf(slot).any { it.print == photo.print }) return
        photos[slot] = photosOf(slot) + photo
    }

    fun fileArrived(text: String) {
        val state = runCatching { StateCodec.decode(text) }.getOrNull()
        if (state != null) opened = state else openedText = text
    }

    val phase: Phase get() = game.phase(now)
}
