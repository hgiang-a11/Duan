package vn.hethong.core

import java.text.Normalizer
import java.time.LocalDate

/** Màn cần mở khi lệnh còn thiếu ảnh hoặc cần chọn thêm. */
sealed interface Go {
    data class Eat(val meal: Meal, val text: String = "", val at: Int? = null) : Go
    /** Buổi học đang mở, hoặc chọn môn để bắt đầu. */
    data object Study : Go
    data object Side : Go
    /** Việc hoãn từ hôm trước. */
    data class Carried(val mission: MissionId) : Go
    data object Weigh : Go
    data object English : Go
    data class Move(val text: String = "") : Go
    data object Workout : Go
    data class PenaltyInfo(val id: Int) : Go
    data object Night : Go
    data object ChallengePlay : Go
    data class RivalInfo(val id: Int) : Go
    data object Bag : Go
    data object RulesBook : Go
    data object Settings : Go
}

/** Trả lời một dòng lệnh. [board] = hiện kèm bảng xếp hạng. */
data class Answer(val text: String, val tone: Tone = Tone.INFO, val go: Go? = null, val board: Boolean = false)

private fun Reply.answer(go: Go? = null) = Answer(text, tone, go)

/** Một mẫu lệnh trong bảng ở mục 14. */
class CommandHelp(val typed: String, val sample: String, val group: String)

val COMMAND_HELP: List<CommandHelp> = listOf(
    CommandHelp("[ngày/tháng] hoặc bắt đầu ngày", "bắt đầu ngày", "Mở ngày và xem thông tin"),
    CommandHelp("nhiệm vụ", "nhiệm vụ", "Mở ngày và xem thông tin"),
    CommandHelp("vật phẩm", "vật phẩm", "Mở ngày và xem thông tin"),
    CommandHelp("chỉ số", "chỉ số", "Mở ngày và xem thông tin"),
    CommandHelp("trạng thái", "trạng thái", "Mở ngày và xem thông tin"),
    CommandHelp("bảng xếp hạng hoặc bxh", "bxh", "Mở ngày và xem thông tin"),
    CommandHelp("vì sao [tên người chơi ảo]", "vì sao Ethan bị trừ điểm", "Mở ngày và xem thông tin"),
    CommandHelp("check ăn [bữa] – [món]", "check ăn phụ 1 – 1 hộp sữa + 1 chuối", "Ăn uống"),
    CommandHelp("check ăn [bữa] – ăn lúc [giờ], [món]", "check ăn sáng – ăn lúc 7:00, 1 bánh mì trứng", "Ăn uống"),
    CommandHelp("bắt đầu học [môn] – [chủ đề]", "bắt đầu học Toán – đạo hàm", "Học"),
    CommandHelp("xong học", "xong học", "Học"),
    CommandHelp("check tiếng anh", "check tiếng anh", "Học"),
    CommandHelp("bắt đầu phụ [lập trình / đồ họa] – [chủ đề]", "bắt đầu phụ lập trình – vòng lặp", "Học"),
    CommandHelp("xong phụ", "xong phụ", "Học"),
    CommandHelp("deadline [môn]", "deadline Vẽ", "Học"),
    CommandHelp("check vận động – [làm gì, khoảng bao lâu]", "check vận động – phụ khiêng đồ 20 phút", "Vận động"),
    CommandHelp("bắt đầu tập", "bắt đầu tập", "Vận động"),
    CommandHelp("xong tập – [bài đã làm]", "xong tập – hít đất 2×10, squat 2×15", "Vận động"),
    CommandHelp("hoãn [việc] – [lý do]", "hoãn Tiếng Anh – ôn thi giữa kỳ", "Linh hoạt, phạt, cuối ngày"),
    CommandHelp("ốm – [mô tả]", "ốm – sốt, mệt", "Linh hoạt, phạt, cuối ngày"),
    CommandHelp("xong phạt [số thẻ]", "xong phạt 6", "Linh hoạt, phạt, cuối ngày"),
    CommandHelp("xong vùng phạt", "xong vùng phạt", "Linh hoạt, phạt, cuối ngày"),
    CommandHelp("cân [số kg]", "cân 45,5", "Linh hoạt, phạt, cuối ngày"),
    CommandHelp("check cuối ngày", "check cuối ngày", "Linh hoạt, phạt, cuối ngày"),
    CommandHelp("dùng thẻ thử thách [loại / ngẫu nhiên]", "dùng thẻ thử thách Toán", "Vật phẩm"),
    CommandHelp("dùng thẻ gợi ý [số bài], rồi gợi ý tiếp", "dùng thẻ gợi ý 3", "Vật phẩm"),
    CommandHelp("dùng thẻ chờ đợi [việc]", "dùng thẻ chờ đợi phạt 6", "Vật phẩm"),
    CommandHelp("dùng thẻ miễn phạt [số thẻ phạt]", "dùng thẻ miễn phạt 9", "Vật phẩm"),
    CommandHelp("chọn thưởng [tên thẻ]", "chọn thưởng thẻ hoãn", "Vật phẩm"),
)

/**
 * Tên lệnh không dấu → việc phải làm. [Line.arg] là phần sau tên lệnh, [Line.note] là phần sau dấu gạch.
 * [fits] dành cho các tên lệnh trùng với chữ thường gặp ("ăn", "học", "cần", "ôm"): sai thì coi như không phải lệnh.
 */
private class Command(val heads: List<String>, val sample: String, val fits: Game.(Line) -> Boolean = { true }, val run: Game.(Line) -> Answer)

private class Line(val head: String, val arg: String, val note: String) {
    /** Tên lệnh đúng như người chơi gõ, còn dấu. */
    val typed: String get() = head.lowercase()
    val plainArg: String get() = arg.unaccent().lowercase()
    /** Người chơi quên dấu gạch thì phần mô tả nằm hết ở [arg]. */
    val text: String get() = note.ifEmpty { arg }
    val number: Int? get() = Regex("\\d+").find(arg)?.value?.toIntOrNull()
}

private fun say(text: String, tone: Tone = Tone.INFO, go: Go? = null) = Answer("[HỆ THỐNG] $text", tone, go)

private val COMMANDS: List<Command> = listOf(
    Command(listOf("bat dau ngay", "mo he thong"), "bắt đầu ngày") { open() },
    Command(listOf("nhiem vu", "check nhiem vu"), "nhiệm vụ") { Answer(s.missionsText(now)) },
    Command(listOf("vat pham", "check vat pham"), "vật phẩm") { Answer(itemsAnswer(it.plainArg)) },
    Command(listOf("chi so", "check chi so"), "chỉ số") { Answer("[HỆ THỐNG] ${s.statsBlock()}") },
    Command(listOf("trang thai", "check trang thai"), "trạng thái") { Answer(s.statusText(today)) },
    Command(listOf("bang xep hang", "bxh", "check bang xep hang", "check bxh"), "bxh") {
        refreshRace()
        Answer("[HỆ THỐNG] Bảng xếp hạng", board = true)
    },
    Command(listOf("vi sao", "tai sao"), "vì sao Ethan bị trừ điểm") { why(it.arg) },

    Command(listOf("check an"), "check ăn trưa") { eat(it) },
    Command(listOf("an"), "check ăn trưa", fits = { it.arg.isEmpty() || startsWithMeal(it.plainArg) || knowsFood(it.arg) }) { eat(if (startsWithMeal(it.plainArg)) it else Line(it.head, "", it.text)) },

    Command(listOf("bat dau hoc"), "bắt đầu học Toán – đạo hàm") { begin(it, side = false) },
    Command(listOf("hoc"), "bắt đầu học Toán – đạo hàm", fits = { it.arg.isEmpty() || subjectOf(it.plainArg) != null }) { begin(it, side = false) },
    Command(listOf("bat dau phu", "bat dau mon phu"), "bắt đầu phụ lập trình – vòng lặp") { begin(it, side = true) },
    Command(listOf("xong hoc", "xong phu", "xong mon phu", "check hoc", "check toan", "check phu"), "xong học") { finish() },
    Command(listOf("check tieng anh", "xong tieng anh"), "check tiếng anh") {
        val reply = checkEnglish(emptyList())
        reply.answer(if (reply.needsPhoto) Go.English else null)
    },
    Command(listOf("deadline"), "deadline Vẽ") {
        val subject = subjectOf(it.plainArg)
        if (subject == null) say("Môn nào sắp đến hạn? Ví dụ: deadline Vẽ") else setDeadline(subject).answer()
    },

    Command(listOf("check van dong", "check tap", "check the duc", "van dong"), "check vận động – phụ khiêng đồ 20 phút") { move(it.text) },
    Command(listOf("bat dau tap"), "bắt đầu tập") { say("Mở buổi tập gợi ý hôm nay.", go = Go.Workout) },
    Command(listOf("xong tap"), "xong tập – hít đất 2×10, squat 2×15") { trained(it.text) },

    // "hoàn thành…", "hoàn tất…" bỏ dấu cũng ra "hoan": không phải lệnh hoãn.
    Command(listOf("hoan", "dung the hoan"), "hoãn Tiếng Anh – ôn thi giữa kỳ", fits = { it.typed != "hoàn" && !it.plainArg.startsWith("thanh") }) {
        val mission = missionOf(it.plainArg)
        when {
            mission == null -> say("Hoãn việc nào? Ví dụ: hoãn Tiếng Anh – ôn thi giữa kỳ")
            it.note.isEmpty() -> say("Lý do hoãn ${mission.label} là gì? Gõ: hoãn ${mission.label} – [lý do]")
            else -> defer(mission, it.note).answer()
        }
    },
    Command(listOf("om", "bao om"), "ốm – sốt, mệt", fits = { it.typed != "ôm" }) { reportSick(it.text).answer() },
    Command(listOf("het om", "khoe lai"), "hết ốm") { recover().answer() },
    Command(listOf("chong mat", "dau khop", "khong khoe"), "chóng mặt") { reportUnwell().answer() },
    Command(listOf("xong phat", "check phat", "lam phat xong", "phat xong"), "xong phạt 6") { punished(it) },
    Command(listOf("xong vung phat", "xong vung trung phat"), "xong vùng phạt") {
        val reply = closeZone()
        reply.answer(if (reply.accepted) null else Go.Bag)
    },
    Command(listOf("can"), "cân 45,5", fits = { it.text.isEmpty() && it.typed != "cần" || it.text.firstOrNull()?.isDigit() == true || it.plainArg.startsWith("nang") }) {
        val kg = Regex("\\d+(?:[.,]\\d+)?").find(it.text)?.value?.replace(',', '.')?.toDoubleOrNull()
        if (kg == null) say("Bao nhiêu kg? Ví dụ: cân 45,5") else weigh(kg).answer()
    },
    Command(listOf("check cuoi ngay", "check cuoi", "tong ket", "tong ket bu"), "check cuối ngày") {
        val date = (phase as? Phase.CatchUp)?.date ?: today
        val block = s.nightBlock(date, now)
        if (block != null) say(block) else say("Mở tổng kết ngày ${date.dayMonth()}.", go = Go.Night)
    },

    Command(listOf("dung the thu thach", "the thu thach"), "dùng thẻ thử thách Toán") { challenge(it.plainArg) },
    Command(listOf("dung the goi y bai", "dung the goi y", "the goi y"), "dùng thẻ gợi ý 3") {
        val index = it.number
        if (index == null) say("Gợi ý bài số mấy? Ví dụ: dùng thẻ gợi ý 3") else hint(index - 1, graded = s.studySession()?.exercises.isNullOrEmpty()).answer()
    },
    Command(listOf("goi y tiep"), "gợi ý tiếp") {
        val open = s.studySession()?.exercises.orEmpty()
        val graded = open.isEmpty()
        val index = (if (graded) s.lastLesson?.exercises.orEmpty() else open).indexOfFirst { e -> e.hintsOpen == 1 }
        if (index < 0) say("Chưa mở gợi ý bài nào. Ví dụ: dùng thẻ gợi ý 3") else hint(index, graded).answer()
    },
    Command(listOf("dung the cho doi", "the cho doi"), "dùng thẻ chờ đợi phạt 6") { wait(it) },
    Command(listOf("dung the mien phat", "dung the xoa hinh phat", "the mien phat"), "dùng thẻ miễn phạt 9") {
        val penalty = it.number?.let { n -> waitingCard(n) }
        if (penalty == null) say("Xóa thẻ phạt số mấy?${waitingNumbers()}") else pardon(penalty.id).answer()
    },
    Command(listOf("chon thuong"), "chọn thưởng thẻ hoãn") {
        val item = itemOf(it.plainArg)
        if (item == null) say("Chọn thẻ nào? ${Item.REWARDS.joinToString(" / ") { r -> r.label }}") else chooseReward(item).answer()
    },
    Command(listOf("luat", "xem luat"), "luật") { say("Mở sách luật.", go = Go.RulesBook) },
    Command(listOf("reset toan bo", "reset"), "reset toàn bộ") {
        say("Reset toàn bộ xóa sạch tiến trình và mở mùa giải mới. Vào Cài đặt để xác nhận.", Tone.WARN, Go.Settings)
    },
    Command(listOf("check"), "check ăn trưa") { say("Check gì? Ví dụ: check ăn trưa, check vận động – chạy bộ 20 phút, check cuối ngày") },
    Command(listOf("xong"), "xong học") {
        // "xong ăn trưa" khi đang học không được hiểu là nộp bài học.
        val lesson = it.plainArg in setOf("", "roi", "bai", "bai tap", "buoi hoc") || subjectOf(it.plainArg) == s.studySession()?.subject
        if (lesson && s.studySession() != null) finish() else say("Xong việc gì? Ví dụ: xong học, xong phụ, xong phạt 6")
    },
)

/** Lệnh gõ (mục 14). Mỗi dòng một lệnh, trả lời lần lượt từng lệnh. */
fun Game.command(input: String): List<Answer> =
    Normalizer.normalize(input, Normalizer.Form.NFC).lines().map { it.trim() }.filter { it.isNotEmpty() }.map { runLine(it) }

private fun Game.runLine(raw: String): Answer {
    dateOf(raw)?.let { return open(it) }
    // Dấu gạch ngăn lệnh với mô tả: "–", "—" hoặc "-" có khoảng trắng bên cạnh.
    val dash = Regex("\\s*[–—]\\s*|\\s+-\\s*|\\s*-\\s+").find(raw)
    val head = (if (dash == null) raw else raw.substring(0, dash.range.first)).trim().replace(Regex("\\s+"), " ")
    val note = if (dash == null) "" else raw.substring(dash.range.last + 1).trim()
    val plain = head.unaccent().lowercase().trimEnd('.', '!', '?', ':')

    COMMANDS.flatMap { c -> c.heads.map { it to c } }
        .filter { (h, _) -> plain == h || plain.startsWith("$h ") }.sortedByDescending { it.first.length }
        .forEach { (h, command) ->
            val line = Line(head.take(h.length), head.drop(h.length).trim(), note)
            if (command.fits(this, line)) return command.run(this, line)
        }
    // Sai chính tả nhẹ: so từng tên lệnh với đúng bấy nhiêu chữ đầu dòng.
    val words = plain.split(' ')
    val near = COMMANDS.flatMap { c -> c.heads.map { it to c } }.filter { it.first.length >= 5 }.map { (h, c) ->
        val n = h.count { it == ' ' } + 1
        Triple(editDistance(words.take(n).joinToString(" "), h), n, c)
    }.sortedWith(compareBy({ it.first }, { -it.second }))
    val best = near.first()
    val head2 = words.take(best.second).joinToString(" ")
    if (best.first <= if (head2.length >= 9) 2 else 1) {
        val skip = head.split(' ').take(best.second).joinToString(" ").length
        return best.third.run(this, Line(head.take(skip), head.drop(skip).trim(), note))
    }
    return if (best.first <= head2.length / 2) say("Chưa rõ lệnh. Ý bạn là \"${best.third.sample}\"?") else say("Chưa rõ lệnh. Xem mẫu lệnh ở nút dấu hỏi.")
}

/** "28/11", "28-11-2026", "ngày 13". */
private fun dateOf(raw: String): String? {
    val plain = raw.unaccent().lowercase().trim()
    return if (Regex("(ngay\\s+)?\\d{1,2}([/.-]\\d{1,2}([/.-]\\d{2,4})?)?").matches(plain) && (plain.startsWith("ngay") || plain.any { it in "/.-" })) plain else null
}

/** Mở ngày: bảng đầy đủ, báo nếu ngày gõ lệch ngày thật. */
private fun Game.open(typed: String? = null): Answer {
    val wrong = typed?.let { t ->
        val numbers = Regex("\\d+").findAll(t).map { it.value.toInt() }.toList()
        val matches = if (numbers.size >= 2) numbers[0] == today.dayOfMonth && numbers[1] == today.monthValue
        else numbers[0] == today.dayOfMonth || numbers[0] == s.cycle.dayOf(today)
        if (matches) null else "Bạn gõ \"$t\" nhưng hôm nay là ${today.weekdayText()} ${today.dayMonth()}.\n\n"
    }.orEmpty()
    if (phase is Phase.Unopened) openDay() else blockedReply(phase)?.let { if (phase !is Phase.Closed) return Answer(wrong + it.text, it.tone, if (phase is Phase.CatchUp) Go.Night else null) }
    refreshRace()
    return Answer(wrong + s.openingText(now).substringBefore("\n\nBảng xếp hạng:"), Tone.INFO, board = true)
}

/** "trưa", "trưa nay", "phụ 1": chữ đầu là tên bữa. */
private fun startsWithMeal(plainArg: String): Boolean =
    plainArg.substringBefore(' ') in setOf("sang", "trua", "toi", "phu", "bua") && mealOf(plainArg) != null

private fun Game.knowsFood(text: String): Boolean = Foods.parse(text, s.dishes).let { it.portions.isNotEmpty() && it.unknown.isEmpty() }

private fun Game.itemsAnswer(arg: String): String {
    val item = itemOf(arg) ?: return "[HỆ THỐNG] ${s.itemsBlock()}"
    return "[HỆ THỐNG] ${item.label} ×${s.item(item)}\n${item.use}"
}

private fun Game.why(arg: String): Answer {
    val plain = arg.unaccent().lowercase()
    val rival = RIVALS.firstOrNull { r -> r.name.lowercase().split(' ').any { it in plain.split(' ') } }
        ?: return say("Hỏi về ai? ${RIVALS.joinToString(", ") { it.firstName }}")
    return Answer(s.race.whyText(rival.id, arg, now), go = Go.RivalInfo(rival.id))
}

private fun Game.eat(line: Line): Answer {
    val plain = line.plainArg
    val named = mealOf(plain)
    val meal = named ?: s.nearestMeal(now)
    // "ăn lúc 7:00", "ăn lúc 7h30"
    val clock = Regex("(?:lúc|luc)\\s*(\\d{1,2})\\s*(?:[:hg]\\s*(\\d{1,2})?)?").find(line.note.lowercase())
    val at = clock?.let { m -> m.groupValues[1].toInt() * 60 + (m.groupValues[2].toIntOrNull() ?: 0) }?.takeIf { it < 1440 }
    val text = clock?.let { m -> line.note.lowercase().replace(Regex("(ăn|an)?\\s*${Regex.escape(m.value)}"), "") }?.trim(' ', ',', '.', '–', '-') ?: line.note
    if (text.isEmpty()) return say("Chọn món cho ${meal.spoken}.", go = Go.Eat(meal, at = at))
    val food = Foods.parse(text, s.dishes)
    if (food.portions.isEmpty() || food.unknown.isNotEmpty()) {
        val what = if (food.unknown.isEmpty()) "món này" else food.unknown.joinToString(", ") { "\"$it\"" }
        return say("Chưa biết calo của $what. Mở ${meal.spoken} để chọn món hoặc nhập số calo.", go = Go.Eat(meal, text, at))
    }
    return checkMeal(meal, food.kcal, food.portions.joinToString(", ") { it.text }, food.portions.any { it.protein }, at).answer()
}

private fun Game.begin(line: Line, side: Boolean): Answer {
    val subject = subjectOf(line.plainArg)
        ?: if (side) return say("Môn phụ nào? Ví dụ: bắt đầu phụ lập trình – vòng lặp", go = Go.Side) else s.mainSubject(today)
    val topic = line.note.unaccent().lowercase()
    return startStudy(
        StudyRequest(
            kind = if (side) SessionKind.MON_PHU else SessionKind.HOC, subject = subject, topic = line.note,
            math = MathChapter.entries.firstOrNull { it.label.unaccent().lowercase() in topic } ?: when {
                "ma tran" in topic || "dinh thuc" in topic || "he phuong trinh" in topic -> MathChapter.DAI_SO
                "nguyen ham" in topic -> MathChapter.TICH_PHAN
                else -> null
            },
            code = when {
                "mang" in topic || "chuoi" in topic -> CodeChapter.MANG_CHUOI
                "ham" in topic || "de quy" in topic -> CodeChapter.HAM
                "thuat toan" in topic || "sap xep" in topic || "tim kiem" in topic -> CodeChapter.THUAT_TOAN
                else -> null
            },
            count = if (side) 3 else 4,
            deadline = !side && rec.deadline == subject,
        ),
    ).let { it.answer(if (it.accepted || s.studySession() != null) Go.Study else null) }
}

private fun Game.finish(): Answer {
    val had = s.studySession() != null
    val reply = finishStudy()
    return reply.answer(if (had && s.studySession() != null) Go.Study else null)
}

/** Đoán loại vận động từ chữ. Trả về loại và số bài (với buổi tập). */
fun guessMove(text: String): Pair<MoveKind, Int> {
    val t = " ${text.unaccent().lowercase()} "
    fun has(vararg keys: String) = keys.any { " $it" in t }
    val drills = Workouts.DRILLS.count { it.name.unaccent().lowercase() in t }
    return when {
        has("the duc o truong", "gio the duc", "giao duc the chat", "gdtc") -> MoveKind.O_TRUONG to 0
        drills > 0 -> MoveKind.BUOI_TAP to drills
        has("khuan", "khieng", "vac", "be do", "chay", "nhay", "bong", "da cau", "cau long", "boi", "leo", "dap xe", "xe dap", "vo ", "the thao", "chuyen do") -> MoveKind.DOI_THUONG to 0
        has("tap a", "tap b", "tap c", "tap ta", "gym", "buoi tap", "khang luc", "keo xa") -> MoveKind.BUOI_TAP to 1
        else -> MoveKind.NHE to 0
    }
}

/** "20 phút", "20'", "1 giờ 15", "nửa tiếng" → số phút. null nếu không thấy. */
fun minutesIn(text: String): Int? {
    val t = text.unaccent().lowercase()
    val hours = Regex("(\\d+)\\s*(?:gio|tieng|h)(?![a-z])\\s*(ruoi|(\\d+)(?!\\s*[x×*\\d]))?").find(t)
    val minutes = Regex("(\\d+)\\s*(?:phut|p|')(?![a-z])").findAll(t).sumOf { it.groupValues[1].toInt() }
    val fromHours = hours?.let { h ->
        h.groupValues[1].toInt() * 60 + when {
            h.groupValues[2] == "ruoi" -> 30
            minutes == 0 -> h.groupValues[3].toIntOrNull() ?: 0
            else -> 0
        }
    } ?: if ("nua tieng" in t || "nua gio" in t) 30 else 0
    return (fromHours + minutes).takeIf { it > 0 }
}

private fun Game.move(text: String): Answer {
    if (text.isEmpty()) return say("Vận động gì, khoảng bao lâu? Ví dụ: check vận động – phụ khiêng đồ 20 phút", go = Go.Move())
    val (kind, drills) = guessMove(text)
    val minutes = minutesIn(text) ?: if (kind == MoveKind.BUOI_TAP) 20 else return say("Khoảng bao nhiêu phút? Ví dụ: check vận động – $text 20 phút", go = Go.Move(text))
    val clean = text.replace(Regex("(,|khoảng|khoang|trong)?\\s*\\d+\\s*(phút|phut|p|')(?![\\p{L}])", RegexOption.IGNORE_CASE), "").trim(' ', ',')
    return checkMove(kind, clean.ifEmpty { text }, minutes, drills).answer()
}

/** "hít đất 2×10, squat 2×15" → số lần từng hiệp theo mã bài. */
fun parseDrills(text: String): Map<String, List<Int>> {
    val out = linkedMapOf<String, List<Int>>()
    text.unaccent().lowercase().split(Regex("[,;+\\n]")).forEach { part ->
        val m = Regex("(\\d+)\\s*[x×*]\\s*(\\d+)").find(part) ?: return@forEach
        val drill = Workouts.DRILLS.filter { it.name.unaccent().lowercase() in part }.maxByOrNull { it.name.length } ?: return@forEach
        out[drill.id] = List(m.groupValues[1].toInt().coerceIn(1, 10)) { m.groupValues[2].toInt() }
    }
    return out
}

private fun Game.trained(text: String): Answer {
    if (text.isEmpty()) return say("Đã làm bài nào? Ví dụ: xong tập – hít đất 2×10, squat 2×15", go = Go.Workout)
    val done = parseDrills(text)
    val parts = text.split(Regex("[,;+]")).count { it.isNotBlank() }
    val minutes = minutesIn(text) ?: 20
    return if (done.size == parts) finishWorkout(done, minutes).answer() else checkMove(MoveKind.BUOI_TAP, text, minutes, parts).answer()
}

private fun Game.waitingCard(number: Int): Penalty? = s.waitingPenalties.filter { it.card == number }.minByOrNull { it.due }

private fun Game.waitingNumbers(): String =
    s.waitingPenalties.takeIf { it.isNotEmpty() }?.joinToString(", ", prefix = " Đang chờ: thẻ ") { it.card.toString() } ?: " Không có thẻ nào đang chờ."

private fun Game.punished(line: Line): Answer {
    val number = line.number ?: return say("Xong thẻ phạt số mấy?${waitingNumbers()}", go = Go.Bag)
    val penalty = waitingCard(number) ?: return say("Không có thẻ phạt $number đang chờ.${waitingNumbers()}")
    val reply = finishPenalty(penalty.id, text = line.note.replace(Regex("\\s*[/;]\\s*"), "\n"))
    return reply.answer(if (reply.accepted) null else Go.PenaltyInfo(penalty.id))
}

private fun Game.challenge(arg: String): Answer {
    if ("ngau nhien" in arg) {
        if (s.item(Item.THU_THACH) <= 0 || rec.challengeUsed) return startChallenge(ChallengeType.TOAN).answer()
        val roll = s.rollChallenge(now)
        val type = roll.type ?: return say("Quay ${roll.digits.joinToString(" → ")}: tự chọn loại thử thách.", go = Go.ChallengePlay)
        return startChallenge(type, roll).answer(Go.ChallengePlay)
    }
    val type = challengeOf(arg) ?: return say("Loại nào? ${ChallengeType.entries.joinToString(" · ") { it.label }} · ngẫu nhiên", go = Go.ChallengePlay)
    val reply = startChallenge(type)
    return reply.answer(if (reply.accepted) Go.ChallengePlay else null)
}

private fun Game.wait(line: Line): Answer {
    val targets = s.waitTargets(now)
    val arg = (line.arg + " " + line.note).unaccent().lowercase()
    val number = line.number
    val target = when {
        "phat" in arg && number != null -> targets.firstOrNull { (t, _) -> t is WaitTarget.PenaltyDue && s.penalty(t.id)?.card == number }
        "thu thach" in arg -> targets.firstOrNull { it.first is WaitTarget.ChallengeTime }
        "cuoi ngay" in arg || "tong ket" in arg -> targets.firstOrNull { it.first is WaitTarget.NightCheck }
        else -> (missionOf(arg) ?: mealOf(arg)?.mission)?.let { m -> targets.firstOrNull { (it.first as? WaitTarget.Frame)?.mission == m } }
    } ?: return say("Cộng 5 phút cho việc nào? ${targets.joinToString(" · ") { it.second }.ifEmpty { "Lúc này không có hạn nào." }}")
    return useWait(target.first).answer()
}

// ---------------------------------------------------------------------------
// Nhận tên gọi
// ---------------------------------------------------------------------------

private fun mealOf(plain: String): Meal? = when {
    Regex("phu\\s*1").containsMatchIn(plain) -> Meal.PHU1
    Regex("phu\\s*2").containsMatchIn(plain) -> Meal.PHU2
    "sang" in plain -> Meal.SANG
    "trua" in plain -> Meal.TRUA
    Regex("\\btoi\\b").containsMatchIn(plain) -> Meal.TOI
    else -> null
}

private fun subjectOf(plain: String): Subject? = when {
    "triet" in plain -> Subject.TRIET
    "toan" in plain -> Subject.TOAN
    "do hoa" in plain -> Subject.DO_HOA
    "lap trinh" in plain || "code" in plain -> Subject.LAP_TRINH
    "anh" in plain.split(' ') -> Subject.TIENG_ANH
    "ve" in plain.split(' ') -> Subject.VE
    "media" in plain -> Subject.MEDIA
    else -> null
}

private fun missionOf(plain: String): MissionId? = when {
    "tieng anh" in plain || plain == "anh" -> MissionId.TIENG_ANH
    "van dong" in plain || "tap" in plain.split(' ') || "the duc" in plain -> MissionId.VAN_DONG
    "phu" in plain.split(' ') && mealOf(plain) == null -> MissionId.MON_PHU
    "hoc" in plain.split(' ') || subjectOf(plain) in setOf(Subject.TRIET, Subject.TOAN, Subject.VE) -> MissionId.HOC
    subjectOf(plain) in setOf(Subject.LAP_TRINH, Subject.DO_HOA) -> MissionId.MON_PHU
    else -> null
}

private fun itemOf(plain: String): Item? = when {
    "hoan" in plain -> Item.HOAN
    "goi y" in plain -> Item.GOI_Y
    "cho doi" in plain -> Item.CHO_DOI
    "thu thach" in plain -> Item.THU_THACH
    "mien phat" in plain || "xoa" in plain -> Item.MIEN_PHAT
    else -> null
}

private fun challengeOf(plain: String): ChallengeType? = when {
    "go phim" in plain -> ChallengeType.GO_PHIM
    "the luc" in plain -> ChallengeType.THE_LUC
    else -> when (subjectOf(plain)) {
        Subject.TOAN -> ChallengeType.TOAN
        Subject.LAP_TRINH -> ChallengeType.LAP_TRINH
        Subject.TIENG_ANH -> ChallengeType.TIENG_ANH
        Subject.TRIET -> ChallengeType.TRIET
        Subject.VE -> ChallengeType.VE
        else -> null
    }
}

/** Số lần thêm, bớt, đổi hoặc đảo 2 chữ cạnh nhau để biến a thành b. */
internal fun editDistance(a: String, b: String): Int {
    val d = Array(a.length + 1) { IntArray(b.length + 1) }
    for (i in 0..a.length) d[i][0] = i
    for (j in 0..b.length) d[0][j] = j
    for (i in 1..a.length) for (j in 1..b.length) {
        val cost = if (a[i - 1] == b[j - 1]) 0 else 1
        d[i][j] = minOf(d[i - 1][j] + 1, d[i][j - 1] + 1, d[i - 1][j - 1] + cost)
        if (i > 1 && j > 1 && a[i - 1] == b[j - 2] && a[i - 2] == b[j - 1]) d[i][j] = minOf(d[i][j], d[i - 2][j - 2] + 1)
    }
    return d[a.length][b.length]
}
