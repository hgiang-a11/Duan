package vn.hethong.core

import java.time.LocalDate
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Ba chỉ số (mục 12.6). */
@Serializable
data class Stats(val strength: Int = 0, val wisdom: Int = 0, val discipline: Int = 0) {
    operator fun plus(o: Stats) = Stats(strength + o.strength, wisdom + o.wisdom, discipline + o.discipline)
    operator fun minus(o: Stats) = Stats(strength - o.strength, wisdom - o.wisdom, discipline - o.discipline)

    /** "Thể lực +2 · Trí tuệ +1" */
    val gainText: String
        get() = listOfNotNull(
            if (strength != 0) "Thể lực ${strength.signed()}" else null,
            if (wisdom != 0) "Trí tuệ ${wisdom.signed()}" else null,
            if (discipline != 0) "Kỷ luật ${discipline.signed()}" else null,
        ).joinToString(" · ")
}

/** Mốc bắt đầu chơi. Ngày đếm liên tục từ [start] và chạy mãi, chỉ về Ngày 1 khi người chơi tự reset. */
@Serializable
data class Cycle(
    /** Lần chơi thứ mấy, tăng thêm 1 sau mỗi lần reset. */
    val number: Int = 1,
    val start: String,
    /** Số ngày đã tạm dừng. Vẫn đếm vào "Ngày n" nhưng không tính vào tuần tăng mức ăn, mức tập. */
    val rest: Int = 0,
) {
    val startDate: LocalDate get() = LocalDate.parse(start)
    fun dayOf(date: LocalDate): Int = daysBetween(startDate, date) + 1

    /** Số ngày chơi thật, không kể ngày tạm dừng. */
    fun playedOf(date: LocalDate): Int = (dayOf(date) - rest).coerceAtLeast(1)
    fun weekOf(date: LocalDate): Int = (playedOf(date) - 1) / 7 + 1
}

// ---------------------------------------------------------------------------
// Ghi nhận từng việc trong ngày
// ---------------------------------------------------------------------------

@Serializable
data class MealLog(
    val kcal: Int,
    val text: String,
    /** Giờ ăn (phút trong ngày). */
    val at: Int,
    /** Giờ do người chơi tự ghi, không phải giờ thật lúc bấm. */
    val selfTimed: Boolean = false,
    val onTime: Boolean = false,
    /** null với bữa phụ. */
    val verdict: MealVerdict? = null,
    val protein: Boolean = true,
    val xp: Int = 0,
    val strength: Int = 0,
    /** Có ăn nhưng quên ghi, khai lại lúc tổng kết: chỉ cộng calo. */
    val recalled: Boolean = false,
)

@Serializable
data class StudyLog(
    val subject: Subject,
    val topic: String = "",
    val minutes: Int = 0,
    val at: Int = 0,
    val right: Int? = null,
    val total: Int? = null,
    val onTime: Boolean = false,
    val xp: Int = 0,
    val wisdom: Int = 0,
    val deadline: Boolean = false,
    /** Câu hỏi nhanh Hệ thống đưa ra sau buổi học (không bắt buộc) và kết quả trả lời. */
    val quickAsk: Exercise? = null,
    val quick: Boolean? = null,
)

@Serializable
data class MoveLog(
    val kind: MoveKind,
    val text: String,
    val minutes: Int,
    val at: Int,
    val exercises: Int = 0,
)

/** Việc đã hoãn sang ngày [due] bằng Thẻ hoãn. Không được hoãn tiếp. */
@Serializable
data class Carried(
    val mission: MissionId,
    val from: String,
    val due: String,
    val subject: Subject? = null,
    val reason: String = "",
    val doneText: String? = null,
) {
    val done: Boolean get() = doneText != null
}

@Serializable
data class DayRecord(
    val date: String,
    /** Giờ mở hệ thống. */
    val openedAt: Int? = null,
    val skipped: Set<MissionId> = emptySet(),
    val deferred: Map<MissionId, String> = emptyMap(),
    val kcal: KcalLevel = KcalLevel.WEEK1,
    val meals: Map<Meal, MealLog> = emptyMap(),
    /** Bữa bù trước khi ngủ, ăn sau khi đã tổng kết. */
    val extraKcal: Int = 0,
    val study: StudyLog? = null,
    val english: StudyLog? = null,
    val side: StudyLog? = null,
    val media: StudyLog? = null,
    val moves: List<MoveLog> = emptyList(),
    /** XP và Thể lực đã nhận từ Vận động hôm nay (chỉ tính mức cao nhất, không cộng dồn). */
    val moveXp: Int = 0,
    val moveStrength: Int = 0,
    val moveOnTime: Boolean = false,
    /** Buổi tập của ngày, chốt lúc mở ngày. null là ngày trống. */
    val train: TrainDay? = null,
    val weight: Double? = null,
    val weightXp: Int = 0,
    val sick: String? = null,
    /** Chóng mặt, đau khớp: cấm hình phạt thể lực. */
    val unwell: Boolean = false,
    /** Số cái camera đã đếm hôm nay cho từng bài. */
    val cam: Map<String, CamTally> = emptyMap(),
    val deadline: Subject? = null,
    val fakeChecks: Int = 0,
    /** Phút được cộng thêm vào khung đúng giờ hoặc hạn, do Thẻ chờ đợi. */
    val grace: Map<MissionId, Int> = emptyMap(),
    val challengeUsed: Boolean = false,
    val xpGained: Int = 0,
    val xpLost: Int = 0,
    val gained: Stats = Stats(),
    /** XP bị trừ về 0 trong ngày: mở Vùng trừng phạt khi tổng kết. */
    val wiped: Boolean = false,
    /** Ngày tạm dừng (nhiều ngày liền không chơi): không tính lỗi. */
    val paused: Boolean = false,
    val report: NightReport? = null,
) {
    val day: LocalDate get() = LocalDate.parse(date)
    val closed: Boolean get() = report != null || paused
    val eaten: Int get() = meals.values.sumOf { it.kcal } + extraKcal
    val moveMinutes: Int get() = moves.sumOf { it.minutes }

    /** Mục tiêu calo: bỏ các bữa đã qua giờ; ngày ốm giảm còn 80% (mục 11). */
    val kcalTarget: Int
        get() {
            val sum = Meal.entries.filter { it.mission !in skipped }.sumOf { kcal[it] }
            return if (sick != null) sum * 8 / 10 else sum
        }

    /** Đủ calo khi ăn từ 80% mục tiêu. */
    val kcalEnough: Int get() = kcalTarget * 8 / 10
    val fed: Boolean get() = eaten >= kcalEnough

    fun mealTarget(meal: Meal): Int = if (sick != null) kcal[meal] * 8 / 10 else kcal[meal]
}

// ---------------------------------------------------------------------------
// Phạt
// ---------------------------------------------------------------------------

@Serializable
enum class PenaltyStatus { WAITING, DONE, WAIVED }

@Serializable
data class Penalty(
    val id: Int,
    val card: Int,
    /** Nhân đôi mỗi lần quá hạn. */
    val times: Int = 1,
    val drawn: String,
    val due: String,
    val extraMinutes: Int = 0,
    val debt: Boolean = false,
    val status: PenaltyStatus = PenaltyStatus.WAITING,
    val doneAt: String? = null,
    /** Bài Hệ thống giao cho hình phạt 4. */
    val exercises: List<Exercise> = emptyList(),
) {
    val kind: PenaltyCard get() = PenaltyCard.of(card)
    val waiting: Boolean get() = status == PenaltyStatus.WAITING
    val load: PenaltyLoad get() = kind.load * times
    val dueDate: LocalDate get() = LocalDate.parse(due)
    val text: String get() = "Hình phạt $card: ${kind.text(times)}"
}

/** Vùng trừng phạt (mục 12.4). */
@Serializable
data class Zone(val opened: String, val reasons: List<String>, val makeupDone: Boolean = false)

// ---------------------------------------------------------------------------
// Buổi đang làm dở
// ---------------------------------------------------------------------------

@Serializable
enum class SessionKind {
    HOC,
    MON_PHU,
    MEDIA,
    /** Việc hoãn từ hôm trước. */
    HOAN,
    /** 30 phút học bù của Vùng trừng phạt. */
    VUNG_PHAT,
    /** Hình phạt 6 (học bù) hoặc 9 (dọn bàn). */
    THE_PHAT,
    /** Hình phạt 7, 8: khung giờ cắt màn hình. */
    MAN_HINH,
}

@Serializable
data class Session(
    val kind: SessionKind,
    /** Ngày mà buổi này thuộc về. */
    val date: String,
    val subject: Subject,
    val topic: String = "",
    val startMs: Long,
    val startElapsed: Long = -1,
    val startMinute: Int,
    val minMinutes: Int = Rules.MIN_STUDY_MINUTES,
    val exercises: List<Exercise> = emptyList(),
    /** Bài của lớp hoặc sách, người chơi tự chấm từng bài. */
    val ownProblems: Boolean = false,
    val earlyTries: Int = 0,
    val photoTries: Int = 0,
    val penaltyId: Int? = null,
    val mission: MissionId? = null,
    val deadline: Boolean = false,
) {
    /** Số phút đã làm thật. Dùng đồng hồ đếm của máy nếu có, để chỉnh giờ điện thoại cũng không ăn gian được. */
    fun minutesAt(now: Moment): Int = (elapsedMs(now) / 60_000L).toInt()

    fun elapsedMs(now: Moment): Long {
        val wall = now.epochMs - startMs
        val real = if (startElapsed >= 0 && now.elapsedMs >= startElapsed) now.elapsedMs - startElapsed else wall
        return real.coerceAtLeast(0)
    }

    fun readyAt(now: Moment): Moment = Moment(now.epochMs + (minMinutes * 60_000L - elapsedMs(now)).coerceAtLeast(0))
}

// ---------------------------------------------------------------------------
// Tổng kết cuối ngày
// ---------------------------------------------------------------------------

/** Kết quả rút gọn của một ngày đã cũ. */
@Serializable
data class OldDay(val number: Int = 0, val faults: Int = 0, val perfect: Boolean = false, val xp: Int = 0, val paused: Boolean = false)

/** Buổi đã chấm: đề và câu trả lời, không có lời giải. */
@Serializable
data class Lesson(val date: String, val subject: Subject, val exercises: List<Exercise>)

@Serializable
data class Fault(val mission: MissionId? = null, val text: String)

@Serializable
data class DrawnCard(
    val index: Int,
    val number: Int,
    /** Số tính ra trước khi né số bị trùng hoặc bị cấm. */
    val raw: Int,
    /** true nếu vượt trần ngày: đổi thành −20 XP, không phải làm. */
    val overCap: Boolean = false,
)

/** Một dòng nhiệm vụ trong bảng tổng kết. */
@Serializable
data class ReportLine(
    val id: MissionId,
    val mark: Mark,
    val title: String,
    val detail: String = "",
    val required: Boolean = true,
    val carried: Boolean = false,
)

@Serializable
data class NightReport(
    val date: String,
    val dayNumber: Int,
    val cycle: Int,
    val closedAt: Int,
    val late: Boolean = false,
    val done: Int,
    val total: Int,
    val faults: List<Fault> = emptyList(),
    val eaten: Int,
    val kcalTarget: Int,
    val xpBefore: Int,
    val xpAfter: Int,
    val gained: Stats = Stats(),
    val statsAfter: Stats = Stats(),
    val drawMinute: Int? = null,
    val cards: List<DrawnCard> = emptyList(),
    val overCapCount: Int = 0,
    val roll: Int? = null,
    val rollItem: Item? = null,
    val pardoned: Int? = null,
    val zoneOpened: List<String> = emptyList(),
    val perfectStreak: Int = 0,
    val faultStreak: Int = 0,
    val place: Int = 9,
    /** Số người trong bảng xếp hạng lúc tổng kết: 9, cộng thêm bạn bè. */
    val players: Int = 9,
    val week: WeekReport? = null,
    val underfed: Boolean = false,
    val lines: List<ReportLine> = emptyList(),
    /** Đủ điều kiện ngày hoàn hảo. */
    val perfect: Boolean = false,
    /** Lời nhắc sức khỏe nếu có. */
    val health: String? = null,
    val rightStreak: Int = 0,
    val items: Map<Item, Int> = emptyMap(),
    val rewardsWaiting: Int = 0,
    /** Ngày phải làm các thẻ vừa rút. */
    val cardsDue: String? = null,
)

@Serializable
data class WeekReport(
    val from: String,
    val to: String,
    val weight: Double? = null,
    val weightChange: Double? = null,
    val nextKcal: Int,
    val kcalAdjust: KcalAdjust = KcalAdjust.THEO_BANG,
    val perfectDays: Int,
    val faults: Int,
    val xp: Int,
    val best: String,
    val fix: String,
    val placeStart: Int,
    val placeEnd: Int,
)

// ---------------------------------------------------------------------------
// Sức khỏe, món quen: giữ lại khi reset
// ---------------------------------------------------------------------------

@Serializable
data class Weight(val date: String, val kg: Double)

@Serializable
data class KcalPlan(
    /** Mức đang ăn. null khi chưa mở ngày nào. */
    val current: KcalLevel? = null,
    val cycle: Int = 0,
    val week: Int = 0,
    /** Kết quả cân Chủ nhật, áp dụng từ đầu tuần kế tiếp. */
    val pending: KcalAdjust? = null,
)

@Serializable
data class SavedDish(
    val name: String, val kcal: Int, val protein: Boolean = false, val used: Int = 0,
    /** Số calo tính cho 1 "tô", "đĩa", "phần 150 g"… Rỗng ở những món lưu từ bản cũ. */
    val unit: String = "",
) {
    /** Cách gọi 1 phần, giống bảng chung: "1 tô phở bò". */
    val one: String get() = if (unit.isEmpty()) name else "1 $unit ${name.replaceFirstChar(Char::lowercase)}"
}

/** Số liệu của lịch tập A, B, C trong các bản trước 4.5. Không dùng nữa nhưng vẫn giữ trong file dữ liệu. */
@Serializable
data class Training(
    /** Số hiệp cao nhất đang tập, không giảm khi reset. */
    val sets: Int = 2,
    /** Số lần làm được ở từng hiệp của buổi gần nhất, theo mã bài. */
    val last: Map<String, List<Int>> = emptyMap(),
    /** Số lần được cộng thêm vào khoảng gợi ý. */
    val bonus: Map<String, Int> = emptyMap(),
    /** Kiểu bài đang tập (0 = dễ nhất). */
    val variant: Map<String, Int> = emptyMap(),
)

@Serializable
data class LogEntry(val date: String, val minute: Int, val text: String) {
    /** Dòng theo đúng mẫu của file luật, dùng khi sao chép hoặc chia sẻ. */
    val line: String get() = "${LocalDate.parse(date).dayMonth()} ${clockText(minute)} | $text"

    /** Dòng để đọc trên màn hình. */
    val shown: String
        get() = text.replace("check giả", "khai gian").replace("xóa check", "xóa ghi nhận").replace("check ", "").replace("kcal", "calo").replace(" | ", " · ")
}

@Serializable
data class Options(
    val notifications: Boolean = true,
    val remindMeals: Boolean = true,
    val remindStudy: Boolean = true,
    val remindMove: Boolean = true,
    val remindNight: Boolean = true,
    val haptics: Boolean = true,
    /** Chỉ hỏi "đã ăn đủ bữa", không hiện con số (mục 12.5). */
    val hideKcal: Boolean = false,
    /** Phải có ảnh mới nhận "xong học". */
    val requirePhoto: Boolean = true,
    val codeLanguage: CodeLanguage = CodeLanguage.C,
    /** Giai đoạn 2: thêm Media 30 phút sáng Thứ 7 (mục 12.6), chỉ bật khi người chơi đồng ý. */
    val mediaSaturday: Boolean = false,
    /** Tiếng "tít" mỗi khi camera đếm được 1 cái. */
    val camSound: Boolean = true,
    /** Dùng camera sau khi tập. Mặc định là camera trước để nhìn được màn hình. */
    val camBack: Boolean = false,
    /** Máy này không đếm được bằng camera (Android cũ hơn 9): không giao buổi tập, ghi vận động bằng tay như trước. */
    val handTrain: Boolean = false,
)

@Serializable
enum class CodeLanguage(val label: String) { C("C / C++"), PYTHON("Python") }

// ---------------------------------------------------------------------------
// Toàn bộ trạng thái
// ---------------------------------------------------------------------------

@Serializable
data class GameState(
    val version: Int = 1,
    val playerName: String = "Bạn",
    val cycle: Cycle,
    val xp: Int = 0,
    /** Cấp cao nhất đã đạt, để không nhận thưởng lên cấp 2 lần cho cùng một cấp. */
    val topLevel: Int = 1,
    val stats: Stats = Stats(),
    val rightStreak: Int = 0,
    val perfectStreak: Int = 0,
    val faultStreak: Int = 0,
    val items: Map<Item, Int> = START_ITEMS,
    val rewardsWaiting: Int = 0,
    /** Món đang mặc ở ô trang bị. */
    val worn: Gear? = null,
    val penalties: List<Penalty> = emptyList(),
    val nextPenaltyId: Int = 1,
    val zone: Zone? = null,
    val days: Map<String, DayRecord> = emptyMap(),
    val carried: List<Carried> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val challenge: Challenge? = null,
    val typingBase: Int? = null,
    val weights: List<Weight> = emptyList(),
    val kcalPlan: KcalPlan = KcalPlan(),
    val training: Training = Training(),
    val stageMark: StageMark = StageMark(),
    val dishes: List<SavedDish> = emptyList(),
    val race: RaceState,
    val log: List<LogEntry> = emptyList(),
    val plan: PlanConfig = PlanConfig(),
    val options: Options = Options(),
    val resets: Int = 0,
    /** Dấu vân của các ảnh đã gửi (không lưu ảnh), để phát hiện ảnh trùng. */
    val photoPrints: List<String> = emptyList(),
    /** Buổi vừa chấm gần nhất, để dùng Thẻ gợi ý bài sau khi chấm. */
    val lastLesson: Lesson? = null,
    val lastReport: NightReport? = null,
    /** Người chơi đã trả lời "có chơi nhưng quên ghi" cho khoảng trống đến hết ngày này. */
    val gapAnswered: String? = null,
    /** Lần gần nhất Hệ thống xem giờ, để phát hiện điện thoại bị lùi giờ. */
    val lastSeenMs: Long = 0,
    /** ID của người chơi: 8 chữ và số, sinh một lần rồi giữ mãi. */
    val playerId: String = "",
    val playerFace: Face = Face.LU_KHACH,
    val playerAge: Int? = null,
    val playerJob: String = "",
    /** Ảnh người chơi tải lên làm ảnh đại diện: ảnh JPEG vuông ghi bằng Base64, nằm luôn trong file sao lưu. null là dùng [playerFace]. */
    val playerPhoto: String? = null,
    val friends: List<Friend> = emptyList(),
    /** Kết quả các ngày đã cũ, để lịch còn hiện được mãi mà file không phình ra. */
    val old: Map<String, OldDay> = emptyMap(),
    /** Mọi ngày đến hết ngày này đã chuyển sang [old]. */
    val oldUntil: String? = null,
) {
    val level: Int get() = levelForXp(xp)
    val rank: Rank get() = Rank.ofLevel(level)

    /** Giai đoạn của lịch tập. */
    val stage: Stage get() = stageMark.stage

    fun item(item: Item): Int = items[item] ?: 0
    fun record(date: LocalDate): DayRecord? = days[date.toString()]
    fun session(vararg kinds: SessionKind): Session? = sessions.firstOrNull { it.kind in kinds }

    val waitingPenalties: List<Penalty> get() = penalties.filter { it.waiting }

    /** Tổng nợ (hình phạt đã quá hạn và nhân đôi) theo từng loại. */
    val debtLoad: PenaltyLoad
        get() = penalties.filter { it.waiting && it.debt }.fold(PenaltyLoad()) { sum, p -> sum + p.load }

    companion object {
        val START_ITEMS: Map<Item, Int> = mapOf(Item.HOAN to 2)

        /** Dữ liệu ghi theo luật của bản nào: 1 là trước 4.5, 2 là đã có lịch tập đếm bằng camera. */
        const val VERSION = 2

        /** Bắt đầu từ con số 0: Ngày 1 và mùa giải mới cùng ngày. */
        fun fresh(start: LocalDate, weight: Double? = null, weighedOn: LocalDate = start): GameState = GameState(
            version = VERSION,
            cycle = Cycle(1, start.toString()),
            race = RaceState.newSeason(1, start),
            weights = weight?.let { listOf(Weight(weighedOn.toString(), it)) } ?: emptyList(),
        )
    }
}

/** Lưu và đọc trạng thái dạng chữ (JSON). Bỏ qua trường lạ để bản cũ đọc được dữ liệu của bản mới. */
object StateCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = false
        coerceInputValues = true
        allowStructuredMapKeys = true
    }

    fun encode(state: GameState): String = json.encodeToString(GameState.serializer(), state)
    fun decode(text: String): GameState = json.decodeFromString(GameState.serializer(), text)
}
