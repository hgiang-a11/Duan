package vn.hethong.app.ui

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.time.LocalDate
import vn.hethong.core.AccountDesk
import vn.hethong.core.CamDrill
import vn.hethong.core.CamJob
import vn.hethong.core.CamStep
import vn.hethong.core.Friend
import vn.hethong.core.Game
import vn.hethong.core.GameState
import vn.hethong.core.Gear
import vn.hethong.core.Go
import vn.hethong.core.Item
import vn.hethong.core.Leg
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
import vn.hethong.core.countRep
import vn.hethong.core.dayMonth
import vn.hethong.core.phase
import vn.hethong.core.settle
import vn.hethong.core.startCamera
import vn.hethong.core.studySession

/** Các mục trên thanh dưới, đúng thứ tự từ trái sang phải. Màn chính nằm giữa. */
enum class Tab { BOARD, QUESTS, HOME, FRIENDS, BAG }

/** Trang mở trong khung giữa màn hình, chồng lên nhau được: quay lại thì về trang trước. */
sealed interface Page {
    data object Study : Page
    data object LessonResult : Page
    data class PenaltyWork(val id: Int) : Page
    /** Hướng dẫn tư thế và chỗ đặt máy, xem trước khi mở camera để đếm. */
    data class CamGuide(val job: CamJob) : Page
    /** Các hình phạt đang chờ và Vùng trừng phạt, mở từ góc phải khung nhiệm vụ. */
    data object Punish : Page
    data object Night : Page
    /** [fresh] = vừa chốt xong: chạy đủ hiệu ứng dập dấu, quay số, lật thẻ. */
    data class Report(val report: NightReport, val fresh: Boolean = false) : Page
    data object ChallengePlay : Page
    /**
     * Hồ sơ một người, [id] = null là chính mình. [card] có khi người đó chưa nằm trên máy, mới thấy trong tin nhắn.
     * [menu] = mở từ nút hồ sơ ở góc phải trên, chỉ lúc đó mới có phím Cài đặt.
     */
    data class Profile(val id: String? = null, val card: Friend? = null, val menu: Boolean = false) : Page
    data object EditProfile : Page
    /** Chọn vùng vuông của ảnh vừa tải lên để làm ảnh đại diện. */
    data class Crop(val photo: Photo) : Page
    data object Calendar : Page
    data object Settings : Page
    data object WeekPlan : Page
    data object RulesBook : Page
    data object Journal : Page
    data object DataPage : Page
}

/** Mục con mở trong khung giữa màn hình, nằm trên mọi trang. */
sealed interface Sheet {
    data class Eat(val meal: Meal) : Sheet
    /** Mọi món đếm được, chọn nhiều món một lần. [from] là bữa đang ghi, đóng lại thì về đó. */
    data class FoodMenu(val from: Sheet) : Sheet
    /** Ăn bù trước khi ngủ, sau khi đã tổng kết. */
    data object Extra : Sheet
    data class StartStudy(val kind: SessionKind, val mission: MissionId? = null) : Sheet
    data object English : Sheet
    data class Move(val text: String = "") : Sheet
    data object Weigh : Sheet
    data class Defer(val mission: MissionId? = null) : Sheet
    data object Sick : Sheet
    data class UseItem(val item: Item) : Sheet
    data class WearGear(val gear: Gear) : Sheet
    /** Hiệu ứng tốt và xấu của trang bị đang mặc. */
    data object Effects : Sheet
    data object Reward : Sheet
    data class DayInfo(val date: LocalDate) : Sheet
}

class News(val reply: Reply, val id: Int)

/**
 * Bộ điều khiển của app: giữ trạng thái chơi, giờ hiện tại và màn đang mở. Không dính gì tới Android
 * nên chạy thử được trên máy tính. [state] là null khi chưa thiết lập lần đầu.
 */
@Stable
class AppModel(
    start: GameState?, private val vault: Vault, val device: Device, val helper: Helper, val desk: AccountDesk, private val clock: () -> Moment,
) {
    var state: GameState? by mutableStateOf(start)
        private set
    val game: GameState get() = state!!

    /** Giờ dùng cho mọi màn hình, đổi mỗi phút và sau mỗi thao tác. */
    var now: Moment by mutableStateOf(clock())
        private set

    /** Giờ đổi mỗi giây, chỉ đồng hồ đếm mới đọc. */
    var tick: Moment by mutableStateOf(now)
        private set

    var tab by mutableStateOf(Tab.HOME)
    val pages = mutableStateListOf<Page>()
    var sheet: Sheet? by mutableStateOf(null)

    /** Màn camera đang mở, null là không mở. Màn này chiếm cả màn hình, che kín mọi khung. */
    var camera: CamRun? by mutableStateOf(null)
        private set
    val news = mutableStateListOf<News>()
    private var nextNews = 0
    val photos = mutableStateMapOf<String, List<Photo>>()
    private val drafts = HashMap<String, MealDraft>()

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
        val s = state ?: return
        // Máy không đo được dáng người thì buổi tập phải ghi tay như cũ.
        if (s.options.handTrain == device.canCount) options { it.copy(handTrain = !device.canCount) }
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
        tab = Tab.HOME
        pages.clear()
        sheet = null
        camera = null
        drafts.clear()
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

    // --- tập bằng camera -------------------------------------------------------

    /** Mở màn camera, nếu lúc này được tập. */
    fun openCamera(job: CamJob) {
        val reply = act(quiet = true) { startCamera(job) }
        if (!reply.accepted) return tell(reply)
        sheet = null
        camera = CamRun(job)
    }

    /** Camera vừa đếm được 1 cái, [leg] là chân bước lên trước ở bài đếm theo từng chân. */
    fun countRep(job: CamJob, leg: Leg? = null): CamStep {
        now = clock()
        tick = now
        val g = Game(game, now)
        g.settle()
        val step = g.countRep(job, leg)
        commit(g)
        return step
    }

    fun beep(kind: Beep) {
        if (options.camSound) device.beep(kind)
    }

    /** Đóng màn camera. Đã đủ bài thì đóng luôn khung hướng dẫn, về lại chỗ giao việc. Buổi còn bài nữa thì về danh sách bài. */
    fun closeCamera() {
        val run = camera ?: return
        camera = null
        val done = run.done ?: return
        if (run.job !is CamJob.Train) {
            pages.removeAll { it is Page.CamGuide }
            return
        }
        closePages()
        if (done.next != null) sheet = Sheet.Move()
    }

    /** Sang bài kế tiếp của buổi. Mỗi bài đặt máy một kiểu nên phải qua khung hướng dẫn trước. */
    fun nextDrill(drill: CamDrill) {
        pages.removeAll { it is Page.CamGuide }
        open(Page.CamGuide(CamJob.Train(drill)))
    }

    // --- điều hướng ----------------------------------------------------------

    fun open(page: Page) {
        sheet = null
        camera = null
        // Màn đã mở sẵn bên dưới thì quay về nó, không chồng thêm một lớp nữa.
        val at = pages.indexOf(page)
        if (at < 0) pages += page else while (pages.lastIndex > at) pages.removeAt(pages.lastIndex)
    }

    fun back() {
        val cam = camera
        if (levelUp != null) levelUp = null
        else if (cam != null) if (cam.big) cam.big = false else closeCamera()
        else if (sheet != null) closeSheet()
        else if (pages.isNotEmpty()) pages.removeAt(pages.lastIndex)
        else tab = Tab.HOME
    }

    val canGoBack: Boolean get() = levelUp != null || camera != null || sheet != null || pages.isNotEmpty() || tab != Tab.HOME

    fun close(page: Page) {
        pages.remove(page)
    }

    /** Đóng mục con đang mở. Đang ở Menu thì về bữa đang ghi. */
    fun closeSheet() { sheet = (sheet as? Sheet.FoodMenu)?.from }

    /** Đóng khung đang mở cùng mọi trang nằm dưới nó. */
    fun closePages() {
        sheet = null
        pages.clear()
    }

    /** Đang có khung nào mở không. */
    val framed: Boolean get() = sheet != null || pages.isNotEmpty()

    /** Mở đúng màn cho một việc. */
    fun go(to: Go) {
        camera = null
        when (to) {
            is Go.Eat -> sheet = Sheet.Eat(to.meal)
            Go.Study -> if (game.studySession() != null) open(Page.Study) else sheet = Sheet.StartStudy(SessionKind.HOC)
            Go.Side -> if (game.studySession() != null) open(Page.Study) else sheet = Sheet.StartStudy(SessionKind.MON_PHU)
            is Go.Carried -> if (game.studySession() != null) open(Page.Study) else sheet = Sheet.StartStudy(SessionKind.HOAN, to.mission)
            Go.English -> sheet = Sheet.English
            is Go.Move -> sheet = Sheet.Move(to.text)
            Go.Weigh -> sheet = Sheet.Weigh
            is Go.PenaltyInfo -> open(Page.PenaltyWork(to.id))
            Go.Night -> open(Page.Night)
            Go.ChallengePlay -> open(Page.ChallengePlay)
            Go.Bag -> show(Tab.BAG)
            Go.RulesBook -> open(Page.RulesBook)
            Go.Settings -> open(Page.Settings)
        }
    }

    fun show(next: Tab) {
        sheet = null
        camera = null
        pages.clear()
        tab = next
    }

    /** Bữa đang ghi dở của [from] trong hôm nay: đóng khung rồi mở lại vẫn còn. */
    fun draft(from: Sheet): MealDraft = drafts.getOrPut("$today ${(from as? Sheet.Eat)?.meal ?: "BU"}") { MealDraft() }

    // --- ảnh, file -----------------------------------------------------------

    fun photosOf(slot: String): List<Photo> = photos[slot].orEmpty()
    fun prints(slot: String): List<String> = photosOf(slot).map { it.print }
    fun clearPhotos(slot: String) { photos.remove(slot) }

    fun photoArrived(slot: String, photo: Photo) {
        if (slot == AVATAR) {
            pages.removeAll { it is Page.Crop }
            open(Page.Crop(photo))
            return
        }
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
