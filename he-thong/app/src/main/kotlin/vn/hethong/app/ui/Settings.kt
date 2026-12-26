package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Dòng dẫn sang một màn khác. */
@Composable
private fun LinkRow(icon: Icon, title: String, note: String, onClick: () -> Unit) {
    TapRow(onClick) {
        Row(Modifier.padding(vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Glyph(icon, Ink.Soft, 24.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Txt(title, Type.Strong, Ink.Bright)
                Txt(note, Type.Small, Ink.Soft)
            }
            Glyph(Icon.NEXT, Ink.Faint, 20.dp)
        }
    }
}

@Composable
fun SettingsPage(model: AppModel) {
    val s = model.game
    val o = s.options
    PageFrame("Cài đặt", { model.back() }) {
        Plate(title = "Nhắc giờ và rung") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchLine("Bật nhắc giờ", o.notifications) { on -> model.options { it.copy(notifications = on) } }
                if (o.notifications) {
                    // Hỏi lại mỗi phút, để quay về từ cài đặt máy là thấy đổi ngay.
                    val allowed = remember(model.now) { model.device.notificationsAllowed() }
                    if (!allowed) {
                        Txt("Điện thoại đang chặn thông báo của app nên chưa nhắc được.", Type.Small, Ink.Gold)
                        Key("Cho phép thông báo", { model.device.askNotifications() }, Modifier.fillMaxWidth(), Finish.GOLD, compact = true)
                    }
                    InkLine()
                    SwitchLine("Bữa ăn và giờ dậy", o.remindMeals) { on -> model.options { it.copy(remindMeals = on) } }
                    SwitchLine("Giờ học", o.remindStudy) { on -> model.options { it.copy(remindStudy = on) } }
                    SwitchLine("Vận động", o.remindMove) { on -> model.options { it.copy(remindMove = on) } }
                    SwitchLine("Tổng kết và hình phạt", o.remindNight) { on -> model.options { it.copy(remindNight = on) } }
                    if (model.device.stopsApps) Txt("Hãng máy này hay chặn app nhắc giờ. Vào cài đặt máy, cho HỆ THỐNG tự khởi chạy và tắt tiết kiệm pin cho app.", Type.Small, Ink.Soft)
                }
                InkLine()
                SwitchLine("Rung khi bấm phím", o.haptics) { on -> model.options { it.copy(haptics = on) } }
            }
        }
        Plate(title = "Chỉnh luật") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchLine("Phải có ảnh khi báo xong học", o.requirePhoto, note = "App chỉ nhớ dấu vân của ảnh để phát hiện ảnh trùng, không lưu ảnh.") { on -> model.options { it.copy(requirePhoto = on) } }
                SwitchLine("Không đếm calo", o.hideKcal, note = "Chỉ hỏi đã ăn đủ bữa chưa, không hiện con số.") { on -> model.options { it.copy(hideKcal = on) } }
                SwitchLine("Media 30 phút sáng Thứ 7", o.mediaSaturday, note = "Không bắt buộc, bỏ qua không tính lỗi.") { on -> model.options { it.copy(mediaSaturday = on) } }
                InkLine()
                Txt("Ngôn ngữ lập trình của bài tập", Type.Body)
                Choices(CodeLanguage.entries, o.codeLanguage, { it.label }, { pick -> model.options { it.copy(codeLanguage = pick) } })
            }
        }
        Plate {
            LinkRow(Icon.CALENDAR, "Lịch", "Lịch tháng, cân nặng, báo cáo tuần") { model.open(Page.Calendar) }
            InkLine()
            LinkRow(Icon.SICK, "Sức khỏe", "Báo ốm, không khỏe, hoặc đã khỏe lại") { model.sheet = Sheet.Sick }
            InkLine()
            LinkRow(Icon.CLOCK, "Lịch theo thứ", "Giờ dậy, giờ ăn, giờ học, lớp ở trường") { model.open(Page.WeekPlan) }
            InkLine()
            LinkRow(Icon.BOOK, "Luật chơi", "Điểm, hình phạt, vật phẩm, trang bị") { model.open(Page.RulesBook) }
            InkLine()
            LinkRow(Icon.PEN, "Nhật ký", "${s.log.size} dòng") { model.open(Page.Journal) }
            InkLine()
            LinkRow(Icon.SHIELD, "Dữ liệu", "Sao lưu, khôi phục, lấy từ chat") { model.open(Page.DataPage) }
        }
        HelperPlate(model)
        DishPlate(model)
        ResetPlate(model)
        Plate(title = "Về app") {
            Txt("HỆ THỐNG ${model.device.version}", Type.Strong, Ink.Bright)
            Txt("Dữ liệu chỉ nằm trên điện thoại này. App chỉ dùng mạng khi bạn nhờ Claude đo món ăn hoặc kiểm tra khóa.", Type.Body)
            Spacer(Modifier.height(8.dp))
            Txt("Phông chữ Grenze Gotisch, Alegreya và JetBrains Mono dùng theo giấy phép phông mở SIL OFL 1.1.", Type.Small, Ink.Soft)
        }
    }
}

/** Khóa Claude: người chơi tự nhập, app cất trong kho khóa của máy, không đưa vào file sao lưu. */
@Composable
private fun HelperPlate(model: AppModel) {
    val helper = model.helper
    var key by remember { mutableStateOf("") }
    fun check() = helper.check { got ->
        model.tell(
            when (got) {
                is Served.Yes -> Reply(Tone.OK, "Khóa dùng được", "Claude sẽ đo món ăn bằng ${got.value}.")
                is Served.No -> Reply(Tone.WARN, "Chưa dùng được khóa", got.why)
            },
        )
    }
    Plate(title = "Khóa AI (trí tuệ nhân tạo) Claude", trailing = { Glyph(Icon.KEY, Ink.Gold, 26.dp) }) {
        Txt("Có khóa thì lúc ghi bữa, bấm Chụp món là Claude đo từng món trong ảnh. Ảnh và tên món được gửi tới máy chủ của Anthropic, tiền dùng tính vào tài khoản của khóa.", Type.Body)
        Spacer(Modifier.height(12.dp))
        val tail = helper.keyTail
        if (tail == null) {
            Field(key, { key = it.trim().take(300) }, Modifier.fillMaxWidth(), "sk-ant-…", secret = true, describe = "Khóa Claude")
            Spacer(Modifier.height(10.dp))
            KeyRow {
                Key("Dán khóa", { model.device.paste()?.let { key = it.trim().take(300) } }, compact = true)
                Key("Lưu khóa", { helper.keep(key); key = ""; check() }, finish = Finish.GOLD, icon = Icon.KEY, enabled = key.length >= 20, compact = true)
            }
            Spacer(Modifier.height(8.dp))
            Txt("Tạo khóa ở trang platform.claude.com, mục API keys (khóa để app gọi Claude). Khóa chỉ cất trong máy này, không nằm trong file sao lưu.", Type.Small, Ink.Soft)
        } else {
            Txt("Đang giữ khóa có đuôi …$tail", Type.Strong, Ink.Ok)
            Spacer(Modifier.height(10.dp))
            Key(if (helper.busy) "Đang kiểm tra…" else "Kiểm tra khóa", ::check, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = !helper.busy, compact = true)
            Spacer(Modifier.height(10.dp))
            ConfirmKey("Xóa khóa", "Xóa khóa khỏi máy này?", { helper.forget() }, Modifier.fillMaxWidth(), Finish.OAK, Icon.TRASH, compact = true)
        }
    }
}

/** Nút reset: về Ngày 1. App không bao giờ tự reset. */
@Composable
private fun ResetPlate(model: AppModel) {
    var start by remember { mutableStateOf(model.today) }
    Plate(title = "Reset") {
        Txt("Về Ngày 1. Xóa XP, cấp, chỉ số, vật phẩm, hình phạt và mở mùa xếp hạng mới. Lịch tập về tuần 1. Giữ hồ sơ, mức ăn, cân nặng, món quen, lịch, bạn bè. App lưu một bản sao trước khi xóa.", Type.Body)
        Spacer(Modifier.height(12.dp))
        Txt("Ngày 1 mới", Type.Small, Ink.Soft)
        Spacer(Modifier.height(6.dp))
        StartDays(model.today, start) { start = it }
        Spacer(Modifier.height(12.dp))
        ConfirmKey("Reset", "Xóa tiến trình và bắt đầu lại từ Ngày 1 vào ${start.weekdayText()} ${start.dayMonth()}?", {
            model.backup("trước khi reset")
            model.act { fullReset(start) }
            model.show(Tab.HOME)
        }, Modifier.fillMaxWidth(), Finish.RED, Icon.WARN)
    }
}

@Composable
private fun DishPlate(model: AppModel) {
    val dishes = model.game.dishes
    if (dishes.isEmpty()) return
    var open by remember { mutableStateOf(false) }
    Plate(title = "Món quen", note = "${dishes.size} món, giữ lại khi reset", trailing = { Key(if (open) "Thu gọn" else "Mở", { open = !open }, compact = true) }) {
        if (!open) Txt(dishes.take(4).joinToString(", ") { it.name }, Type.Body, Ink.Soft)
        else dishes.forEachIndexed { i, d ->
            if (i > 0) InkLine()
            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(d.one, Type.Strong, Ink.Bright)
                    Txt("${d.kcal.grouped()} calo" + if (d.protein) " · có đạm" else "", Type.Small, Ink.Soft)
                }
                IconKey(Icon.TRASH, "Xóa món ${d.name}", { model.change { removeDish(d.name) } }, size = 42.dp)
            }
        }
    }
}

// ---------------------------------------------------------------------------
// Lịch theo thứ
// ---------------------------------------------------------------------------

private const val STEP = 5

@Composable
private fun TimeLine(label: String, at: Int, range: IntRange = 0..1435, onChange: (Int) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Txt(label, Type.Body, Ink.Text, Modifier.weight(1f))
        Stepper(at, onChange, range, step = STEP, text = { hourText(it) }, describe = "$STEP phút, $label")
    }
}

/** Sửa một khung giờ: dời giờ bắt đầu thì giờ kết thúc dời theo. */
@Composable
private fun SlotLines(slot: Slot, latest: Int = 1435, onChange: (Slot) -> Unit) {
    val length = slot.end - slot.start
    TimeLine("Từ", slot.start, 0..(latest - length)) { onChange(Slot(it, it + length)) }
    TimeLine("Đến", slot.end, (slot.start + STEP)..latest) { onChange(slot.copy(end = it)) }
}

@Composable
fun WeekPlanPage(model: AppModel) {
    val plan = model.game.plan
    var dow by remember { mutableStateOf(model.today.dayOfWeek) }
    val day = plan.day(dow)
    fun plan(change: (PlanConfig) -> PlanConfig) = model.edit { it.copy(plan = change(it.plan)) }
    fun day(change: (DayPlan) -> DayPlan) = plan { p -> p.copy(days = p.days + (dow.value to change(p.day(dow)))) }

    PageFrame("Lịch theo thứ", { model.back() }, note = "Đổi thời khóa biểu thì sửa ở đây") {
        CapFont(1.1f) { Choices(DayOfWeek.entries, dow, { it.shortVietnamese() }, { dow = it }, even = true) }
        Plate(title = dow.vietnamese()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeLine("Dậy", day.wake, 180..720) { v -> day { it.copy(wake = v) } }
                TimeLine("Tổng kết cuối ngày", day.nightCheck, 1080..1435) { v -> day { it.copy(nightCheck = v, sleep = maxOf(it.sleep, v)) } }
                TimeLine("Ngủ", day.sleep, day.nightCheck..1435) { v -> day { it.copy(sleep = v) } }
            }
        }
        Plate(title = "Học chính") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Choices(Subject.entries.filter { it != Subject.TIENG_ANH }, day.subject, { it.label }, { v -> day { it.copy(subject = v) } })
                SlotLines(day.study) { v -> day { it.copy(study = v) } }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Txt("Số phút môn chính", Type.Body, Ink.Text, Modifier.weight(1f))
                    Stepper(day.studyMinutes, { v -> day { it.copy(studyMinutes = v) } }, 30..120, step = 15, text = { "$it'" }, describe = "15 phút")
                }
                SwitchLine("Tiếng Anh 15 phút", day.english) { on -> day { it.copy(english = on) } }
            }
        }
        Plate(title = "Vận động") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!model.options.handTrain) {
                    val routines = Stage.entries.joinToString(". ") { stage -> "${stage.label.replaceFirstChar(Char::uppercase)}: ${CamPlan.WEEK.getValue(stage)[dow]?.let { "buổi ${it.label}" } ?: "ngày trống"}" }
                    Txt("$routines.", Type.Body)
                    Label("Giờ tập, hôm có buổi", Type.Label, Ink.Gold)
                    SlotLines(plan.trainSlot(dow), latest = Rules.PHYSICAL_LATEST) { v -> day { it.copy(train = v) } }
                    InkLine()
                    Label("Vận động nhẹ, hôm trống", Type.Label, Ink.Gold)
                }
                // Lịch lưu từ bản cũ còn ghi buổi A, B, C: đã gõ gợi ý mới thì bỏ chữ cũ đó đi.
                Field(day.hint, { v -> day { it.copy(moveHint = v.take(60), workout = null) } }, Modifier.fillMaxWidth(), "Gợi ý vận động")
                SlotLines(day.move) { v -> day { it.copy(move = v) } }
            }
        }
        Plate(title = "Môn phụ", note = "Lập trình hoặc Đồ họa, từ Ngày ${Rules.SIDE_FROM_DAY}") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchLine("${dow.vietnamese()} có môn phụ", day.side != null) { on -> day { it.copy(side = if (on) Slot(it.study.end + 15, it.study.end + 45) else null) } }
                day.side?.let { side -> SlotLines(side) { v -> day { it.copy(side = v) } } }
            }
        }
        ClassPlate(day, ::day)
        Plate(title = "Giờ ăn mọi ngày", note = "Sớm hoặc trễ hơn khung ${Rules.MEAL_GRACE} phút vẫn đúng giờ") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Meal.entries.forEach { meal ->
                    Label(meal.label, Type.Label, Ink.Gold)
                    SlotLines(plan.slot(meal)) { v ->
                        plan { p ->
                            // Giờ gợi ý riêng của từng thứ mà rơi ra ngoài khung mới thì bỏ, lấy theo khung.
                            val days = p.days.mapValues { (_, d) -> d.copy(mealAt = d.mealAt.filter { (m, at) -> m != meal || at in (v.start - Rules.MEAL_GRACE)..(v.end + Rules.MEAL_GRACE) }) }
                            p.copy(mealSlots = p.mealSlots + (meal to v), days = days)
                        }
                    }
                }
            }
        }
        ConfirmKey("Đặt lại lịch ban đầu", "Mọi chỉnh sửa trong lịch sẽ mất. Điểm và nhật ký giữ nguyên.", { plan { PlanConfig() } }, Modifier.fillMaxWidth(), Finish.OAK)
    }
}

@Composable
private fun ClassPlate(day: DayPlan, edit: ((DayPlan) -> DayPlan) -> Unit) {
    var open by remember(day.wake, day.subject) { mutableIntStateOf(-1) }
    Plate(title = "Lớp ở trường") {
        day.classes.forEachIndexed { i, c ->
            if (i > 0) InkLine()
            fun put(next: ClassSlot) = edit { it.copy(classes = it.classes.toMutableList().also { l -> l[i] = next }) }
            TapRow({ open = if (open == i) -1 else i }) {
                Column(Modifier.padding(vertical = 9.dp)) {
                    Txt(c.name, Type.Strong, Ink.Bright)
                    Txt(c.slot.text + if (c.note.isEmpty()) "" else " · ${c.note}", Type.Small, Ink.Soft)
                }
            }
            if (open == i) {
                Column(Modifier.padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Field(c.name, { put(c.copy(name = it.take(60))) }, Modifier.fillMaxWidth(), "Tên lớp")
                    SlotLines(c.slot) { put(c.copy(slot = it)) }
                    SwitchLine("Lớp Tiếng Anh, thay được phần Tiếng Anh trên app", day.englishClass == c.slot) { on -> edit { it.copy(englishClass = if (on) c.slot else null) } }
                    Key("Xóa lớp này", { edit { it.copy(classes = it.classes - c, englishClass = if (it.englishClass == c.slot) null else it.englishClass) }; open = -1 }, Modifier.fillMaxWidth(), compact = true, icon = Icon.TRASH)
                }
            }
        }
        if (day.classes.isEmpty()) Empty("Không có lớp.")
        day.notes.forEach { n: PlanNote ->
            InkLine()
            Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Txt("${hourText(n.at)} ${n.text}", Type.Body, Ink.Soft, Modifier.weight(1f))
                IconKey(Icon.CLOSE, "Xóa ghi chú", { edit { it.copy(notes = it.notes - n) } }, size = 38.dp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Key("Thêm lớp", { edit { it.copy(classes = it.classes + ClassSlot("Lớp mới", Slot(780, 995))) }; open = day.classes.size }, Modifier.fillMaxWidth(), compact = true, icon = Icon.PLUS)
    }
}

// ---------------------------------------------------------------------------
// Nhật ký
// ---------------------------------------------------------------------------

@Composable
fun JournalPage(model: AppModel) {
    val s = model.game
    var shown by remember { mutableIntStateOf(60) }
    PageFrame(
        "Nhật ký", { model.back() }, note = "${s.log.size} dòng, mới nhất trước",
        bottom = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Key("Sao chép", { model.device.copy(s.logText()) }, Modifier.weight(1f), compact = true)
                Key("Chia sẻ", { model.device.share("Nhật ký Hệ thống", s.logText()) }, Modifier.weight(1f), compact = true, icon = Icon.SHARE)
            }
        },
    ) {
        if (s.log.isEmpty()) Empty("Chưa có dòng nào.")
        s.log.asReversed().take(shown).groupBy { it.date }.forEach { (iso, lines) ->
            val date = LocalDate.parse(iso)
            Plate(title = "${date.weekdayText()} ${date.dayMonth()}") {
                lines.forEachIndexed { i, entry ->
                    if (i > 0) InkLine()
                    Row(Modifier.padding(vertical = 7.dp)) {
                        Txt(entry.line.substringAfter(' ').substringBefore(" |"), Type.Small, Ink.Soft, Modifier.width(48.dp))
                        Txt(entry.shown, Type.Body, Ink.Text, Modifier.weight(1f))
                    }
                }
            }
        }
        if (s.log.size > shown) Key("Xem thêm", { shown += 120 }, Modifier.fillMaxWidth(), compact = true)
    }
}

// ---------------------------------------------------------------------------
// Dữ liệu
// ---------------------------------------------------------------------------

/** Tóm tắt một bản dữ liệu để người chơi nhận ra đúng bản cần lấy. */
val GameState.summary: String get() = "$playerName, cấp $level, ${xp.grouped()} XP, ${days.values.count { it.report != null } + old.values.count { !it.paused }} ngày đã tổng kết"

@Composable
fun DataPage(model: AppModel) {
    val s = model.game
    var chat by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<String?>(null) }
    val backups = remember(s) { model.backups() }
    LaunchedEffect(model.openedText) { if (model.openedText != null) chat = true }
    PageFrame("Dữ liệu", { model.back() }, note = "Chỉ nằm trên điện thoại này") {
        model.opened?.let { state ->
            Plate(title = "File sao lưu vừa mở") {
                Txt(state.summary, Type.Strong, Ink.Bright)
                Txt("Khôi phục sẽ thay toàn bộ dữ liệu đang có. Bản đang có được lưu lại trong danh sách bên dưới.", Type.Body)
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Key("Bỏ qua", { model.opened = null }, Modifier.weight(1f), compact = true)
                    Key("Khôi phục", { model.opened = null; model.restore(state) }, Modifier.weight(1f), Finish.GOLD, compact = true)
                }
            }
        }
        Plate(title = "Lưu ra file") {
            Txt("Cất file vào Drive hoặc máy tính. Đổi điện thoại hay cài lại app thì mở file này là chơi tiếp.", Type.Body)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Key("Lưu file", { model.device.saveFile("he-thong-${model.today}.json", StateCodec.encode(s)) }, Modifier.weight(1f), Finish.GOLD, compact = true)
                Key("Mở file", { model.device.openFile() }, Modifier.weight(1f), compact = true)
            }
        }
        Plate(title = "Bản sao tự động", note = "App tự lưu mỗi ngày và trước mỗi lần tổng kết, reset") {
            if (backups.isEmpty()) Empty("Chưa có bản nào.")
            backups.forEachIndexed { i, b ->
                if (i > 0) InkLine()
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Txt(b.savedAt, Type.Strong, Ink.Bright)
                            Txt(b.label, Type.Small, Ink.Soft)
                        }
                        if (asked != b.name) Key("Lấy lại", { asked = b.name }, compact = true)
                    }
                    if (asked == b.name) {
                        Txt("Quay về bản này? Dữ liệu hiện tại được lưu lại trước.", Type.Body, Ink.Gold, Modifier.padding(vertical = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Key("Khoan đã", { asked = null }, Modifier.weight(1f), compact = true)
                            Key("Đồng ý", { asked = null; model.restore(b.name) }, Modifier.weight(1f), Finish.GOLD, compact = true)
                        }
                    }
                }
            }
        }
        Plate(title = "Lấy tiến trình từ dự án chat", trailing = { Key(if (chat) "Thu gọn" else "Mở", { chat = !chat }, compact = true) }) {
            if (!chat) Txt("Dán dòng tổng kết của Hệ thống trong chat để chơi tiếp ở đây.", Type.Body, Ink.Soft)
            else ChatPaste(model) { import, start ->
                model.backup("trước khi lấy từ chat")
                val old = model.game
                model.begin(import.toState(model.today, start, old.playerName).copy(
                    plan = old.plan, options = old.options, dishes = old.dishes, playerId = old.playerId, playerFace = old.playerFace, playerAge = old.playerAge,
                    playerJob = old.playerJob, playerPhoto = old.playerPhoto, friends = old.friends,
                ))
            }
        }
    }
}

/** Chọn ngày bắt đầu trong 7 ngày tới. */
@Composable
fun StartDays(today: LocalDate, picked: LocalDate, onPick: (LocalDate) -> Unit) = Choices(
    List(7) { today.plusDays(it.toLong()) }, picked,
    { if (it == today) "Hôm nay" else if (it == today.plusDays(1)) "Ngày mai" else "${it.dayOfWeek.shortVietnamese()} ${it.dayMonth()}" }, onPick,
)

private const val ASK_CHAT = "Cho tôi nguyên văn dòng TỔNG KẾT mới nhất, tất cả dòng cân, và dòng Diễn biến mới nhất của bảng xếp hạng."

/** Dán nhật ký từ dự án chat, soát lại rồi chọn chơi tiếp hay đếm lại từ Ngày 1. */
@Composable
fun ChatPaste(model: AppModel, onDone: (ChatImport, LocalDate?) -> Unit) {
    var text by remember { mutableStateOf(model.openedText.orEmpty()) }
    LaunchedEffect(model.openedText) {
        model.openedText?.let { text = it }
        model.openedText = null
    }
    val found = remember(text, model.today) { ChatImport.parse(text, model.today) }
    var fresh by remember { mutableStateOf(false) }
    var start by remember { mutableStateOf(model.today) }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Txt("Trong dự án chat, gửi câu này rồi chép câu trả lời:", Type.Body)
        Pocket(Modifier.fillMaxWidth()) { Txt(ASK_CHAT, Type.Body, Ink.Bright) }
        KeyRow {
            Key("Chép câu hỏi", { model.device.copy(ASK_CHAT) }, compact = true)
            Key("Dán trả lời", { model.device.paste()?.let { text = it } }, finish = Finish.GOLD, compact = true)
        }
        Field(text, { text = it }, Modifier.fillMaxWidth(), "Dán câu trả lời vào đây", Type.Body, singleLine = false, minHeight = 120.dp)
        if (text.isNotBlank() && !found.any) Txt("Chưa nhận ra dòng TỔNG KẾT, dòng cân hay dòng Diễn biến nào trong đoạn này.", Type.Body, Ink.Gold)
        if (found.any) {
            Label("Đã nhận ra", Type.Head, Ink.Ok)
            found.found.forEach { Txt("· $it", Type.Body) }
            if (found.canContinue) {
                Choices(listOf(false, true), fresh, { if (it) "Đếm lại từ Ngày 1" else "Chơi tiếp Ngày ${found.dayNumber + 1}" }, { fresh = it })
            }
            val open = fresh || !found.canContinue
            if (open) {
                Txt("Ngày 1 là", Type.Body, Ink.Soft)
                StartDays(model.today, start) { start = it }
            }
            Key(if (open) "Bắt đầu" else "Chơi tiếp", { onDone(found, if (open) start else null) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT)
        }
    }
}
