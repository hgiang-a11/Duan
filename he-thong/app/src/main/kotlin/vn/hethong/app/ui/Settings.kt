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
import vn.hethong.app.ui.metal.Choices
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Field
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.IconKey
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.KeyRow
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Stepper
import vn.hethong.app.ui.metal.SwitchLine
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.core.ChatImport
import vn.hethong.core.ClassSlot
import vn.hethong.core.CodeLanguage
import vn.hethong.core.DayPlan
import vn.hethong.core.GameState
import vn.hethong.core.Meal
import vn.hethong.core.PlanConfig
import vn.hethong.core.PlanNote
import vn.hethong.core.Rules
import vn.hethong.core.Slot
import vn.hethong.core.StateCodec
import vn.hethong.core.Subject
import vn.hethong.core.WorkoutPlan
import vn.hethong.core.dayMonth
import vn.hethong.core.fullReset
import vn.hethong.core.grouped
import vn.hethong.core.hourText
import vn.hethong.core.logText
import vn.hethong.core.removeDish
import vn.hethong.core.shortVietnamese
import vn.hethong.core.vietnamese
import vn.hethong.core.weekdayText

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
        Plate(title = "Người chơi") {
            var name by remember { mutableStateOf(if (s.playerName == "Bạn") "" else s.playerName) }
            Field(name, { name = it.take(20); model.edit { g -> g.copy(playerName = name.trim().ifEmpty { "Bạn" }) } }, Modifier.fillMaxWidth(), "Tên trên bảng xếp hạng")
        }
        Plate(title = "Nhắc giờ") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchLine("Bật nhắc giờ", o.notifications) { on -> model.options { it.copy(notifications = on) } }
                if (o.notifications) {
                    // Hỏi lại mỗi phút, để quay về từ cài đặt máy là thấy đổi ngay.
                    val allowed = remember(model.now) { model.device.notificationsAllowed() }
                    if (!allowed) {
                        Txt("Điện thoại đang chặn thông báo của app nên chưa nhắc được.", Type.Small, Ink.Brass)
                        Key("Cho phép thông báo", { model.device.askNotifications() }, Modifier.fillMaxWidth(), Finish.BRASS, compact = true)
                    }
                    Groove()
                    SwitchLine("Bữa ăn và giờ dậy", o.remindMeals) { on -> model.options { it.copy(remindMeals = on) } }
                    SwitchLine("Giờ học", o.remindStudy) { on -> model.options { it.copy(remindStudy = on) } }
                    SwitchLine("Vận động", o.remindMove) { on -> model.options { it.copy(remindMove = on) } }
                    SwitchLine("Tổng kết và thẻ phạt", o.remindNight) { on -> model.options { it.copy(remindNight = on) } }
                    if (model.device.stopsApps) Txt("Hãng máy này hay chặn app nhắc giờ. Vào cài đặt máy, cho HỆ THỐNG tự khởi chạy và tắt tiết kiệm pin cho app.", Type.Small, Ink.Soft)
                }
            }
        }
        Plate(title = "Ánh sáng và rung") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (model.device.hasTilt) {
                    SwitchLine("Ánh sáng theo độ nghiêng", o.tiltLight, note = "Nghiêng điện thoại thì vệt sáng trên thép chạy theo.") { on -> model.options { it.copy(tiltLight = on) } }
                }
                SwitchLine("Rung khi bấm phím", o.haptics) { on -> model.options { it.copy(haptics = on) } }
                if (model.device.fullMetal) {
                    SwitchLine("Mặt thép chi tiết", model.device.fineSteel, note = "Tắt thì ít vân thép hơn, máy đỡ nóng và đỡ tốn pin.") { on -> model.device.fineSteel = on }
                } else {
                    Txt("Điện thoại này dưới Android 13 nên mặt thép vẽ theo kiểu gọn, ít vân hơn.", Type.Small, Ink.Soft)
                }
            }
        }
        Plate(title = "Chỉnh luật") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchLine("Phải có ảnh khi báo xong học", o.requirePhoto, note = "App chỉ nhớ dấu vân của ảnh để phát hiện ảnh trùng, không lưu ảnh.") { on -> model.options { it.copy(requirePhoto = on) } }
                SwitchLine("Không đếm calo", o.hideKcal, note = "Chỉ hỏi đã ăn đủ bữa chưa, không hiện con số.") { on -> model.options { it.copy(hideKcal = on) } }
                SwitchLine("Media 30 phút sáng Thứ 7", o.mediaSaturday, note = "Giai đoạn 2, không bắt buộc.") { on -> model.options { it.copy(mediaSaturday = on) } }
                Groove()
                Txt("Ngôn ngữ lập trình của bài tập", Type.Body)
                Choices(CodeLanguage.entries, o.codeLanguage, { it.label }, { pick -> model.options { it.copy(codeLanguage = pick) } })
            }
        }
        Plate {
            LinkRow(Icon.CALENDAR, "Lịch theo thứ", "Giờ dậy, giờ ăn, giờ học, lớp ở trường") { model.open(Page.WeekPlan) }
            Groove()
            LinkRow(Icon.BOOK, "Luật chơi", "Điểm, thẻ phạt, vật phẩm, reset") { model.open(Page.RulesBook) }
            Groove()
            LinkRow(Icon.PEN, "Nhật ký", "${s.log.size} dòng") { model.open(Page.Journal) }
            Groove()
            LinkRow(Icon.SHIELD, "Dữ liệu", "Sao lưu, khôi phục, chơi lại từ đầu") { model.open(Page.DataPage) }
        }
        DishPlate(model)
        Plate(title = "Về app") {
            Txt("HỆ THỐNG ${model.device.version}", Type.Strong, Ink.Bright)
            Txt("Dữ liệu chỉ nằm trên điện thoại này. App không dùng mạng, không gửi gì đi đâu.", Type.Body)
            Spacer(Modifier.height(8.dp))
            Txt("Phông chữ Saira Condensed, Be Vietnam Pro và JetBrains Mono dùng theo giấy phép phông mở SIL OFL 1.1.", Type.Small, Ink.Soft)
        }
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
            if (i > 0) Groove()
            Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Txt(d.name, Type.Strong, Ink.Bright)
                    Txt("${d.kcal.grouped()} kcal" + if (d.protein) " · có đạm" else "", Type.Small, Ink.Soft)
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
private fun SlotLines(slot: Slot, onChange: (Slot) -> Unit) {
    val length = slot.end - slot.start
    TimeLine("Từ", slot.start, 0..(1435 - length)) { onChange(Slot(it, it + length)) }
    TimeLine("Đến", slot.end, (slot.start + STEP)..1435) { onChange(slot.copy(end = it)) }
}

@Composable
fun WeekPlanPage(model: AppModel) {
    val plan = model.game.plan
    var dow by remember { mutableStateOf(model.today.dayOfWeek) }
    val day = plan.day(dow)
    fun plan(change: (PlanConfig) -> PlanConfig) = model.edit { it.copy(plan = change(it.plan)) }
    fun day(change: (DayPlan) -> DayPlan) = plan { p -> p.copy(days = p.days + (dow.value to change(p.day(dow)))) }

    PageFrame("Lịch theo thứ", { model.back() }, note = "Đổi thời khóa biểu thì sửa ở đây") {
        Choices(DayOfWeek.entries, dow, { it.shortVietnamese() }, { dow = it }, even = true)
        Plate(title = dow.vietnamese()) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                TimeLine("Dậy", day.wake, 180..720) { v -> day { it.copy(wake = v) } }
                TimeLine("Check cuối ngày", day.nightCheck, 1080..1435) { v -> day { it.copy(nightCheck = v, sleep = maxOf(it.sleep, v)) } }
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
                Choices(listOf(null) + WorkoutPlan.entries, day.workout, { it?.title ?: "Vận động nhẹ" }, { v -> day { it.copy(workout = v, moveHint = v?.title ?: "đi bộ nhẹ 10–15 phút") } })
                Field(day.moveHint, { v -> day { it.copy(moveHint = v.take(60)) } }, Modifier.fillMaxWidth(), "Gợi ý vận động")
                SlotLines(day.move) { v -> day { it.copy(move = v) } }
            }
        }
        Plate(title = "Môn phụ", note = "Lập trình hoặc Đồ họa, từ Ngày ${Rules.SIDE_FROM_DAY} của lượt") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SwitchLine("${dow.vietnamese()} có môn phụ", day.side != null) { on -> day { it.copy(side = if (on) Slot(it.study.end + 15, it.study.end + 45) else null) } }
                day.side?.let { side -> SlotLines(side) { v -> day { it.copy(side = v) } } }
            }
        }
        ClassPlate(day, ::day)
        Plate(title = "Giờ ăn mọi ngày", note = "Sớm hoặc trễ hơn khung ${Rules.MEAL_GRACE} phút vẫn đúng giờ") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Meal.entries.forEach { meal ->
                    CutText(meal.label, Type.Label, Ink.Brass)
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
        ConfirmKey("Đặt lại lịch ban đầu", "Mọi chỉnh sửa trong lịch sẽ mất. Điểm và nhật ký giữ nguyên.", { plan { PlanConfig() } }, Modifier.fillMaxWidth(), Finish.STEEL)
    }
}

@Composable
private fun ClassPlate(day: DayPlan, edit: ((DayPlan) -> DayPlan) -> Unit) {
    var open by remember(day.wake, day.subject) { mutableIntStateOf(-1) }
    Plate(title = "Lớp ở trường") {
        day.classes.forEachIndexed { i, c ->
            if (i > 0) Groove()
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
            Groove()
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
                    if (i > 0) Groove()
                    Row(Modifier.padding(vertical = 7.dp)) {
                        Txt(entry.line.substringAfter(' ').substringBefore(" |"), Type.Small, Ink.Soft, Modifier.width(48.dp))
                        Txt(entry.text.replace(" | ", " · "), Type.Body, Ink.Text, Modifier.weight(1f))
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
val GameState.summary: String get() = "Lượt ${cycle.number}, cấp $level, ${xp.grouped()} XP, ${days.values.count { it.report != null }} ngày đã tổng kết"

@Composable
fun DataPage(model: AppModel) {
    val s = model.game
    var chat by remember { mutableStateOf(false) }
    var asked by remember { mutableStateOf<String?>(null) }
    var again by remember { mutableStateOf(false) }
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
                    Key("Khôi phục", { model.opened = null; model.restore(state) }, Modifier.weight(1f), Finish.BRASS, compact = true)
                }
            }
        }
        Plate(title = "Lưu ra file") {
            Txt("Cất file vào Drive hoặc máy tính. Đổi điện thoại hay cài lại app thì mở file này là chơi tiếp.", Type.Body)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Key("Lưu file", { model.device.saveFile("he-thong-${model.today}.json", StateCodec.encode(s)) }, Modifier.weight(1f), Finish.BRASS, compact = true)
                Key("Mở file", { model.device.openFile() }, Modifier.weight(1f), compact = true)
            }
        }
        Plate(title = "Bản sao tự động", note = "App tự lưu mỗi ngày và trước mỗi lần tổng kết, reset") {
            if (backups.isEmpty()) Empty("Chưa có bản nào.")
            backups.forEachIndexed { i, b ->
                if (i > 0) Groove()
                Column(Modifier.padding(vertical = 8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Txt(b.savedAt, Type.Strong, Ink.Bright)
                            Txt(b.label, Type.Small, Ink.Soft)
                        }
                        if (asked != b.name) Key("Lấy lại", { asked = b.name }, compact = true)
                    }
                    if (asked == b.name) {
                        Txt("Quay về bản này? Dữ liệu hiện tại được lưu lại trước.", Type.Body, Ink.Brass, Modifier.padding(vertical = 8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Key("Khoan đã", { asked = null }, Modifier.weight(1f), compact = true)
                            Key("Đồng ý", { asked = null; model.restore(b.name) }, Modifier.weight(1f), Finish.BRASS, compact = true)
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
                model.begin(import.toState(model.today, start, old.playerName).copy(plan = old.plan, options = old.options, dishes = old.dishes))
            }
        }
        Plate(title = "Chơi lại từ đầu", trailing = { Key(if (again) "Thu gọn" else "Mở", { again = !again }, compact = true) }) {
            Txt("Xóa XP, cấp, chỉ số, vật phẩm và mở mùa giải mới cho cả 8 người chơi ảo. Giữ mức ăn, mức tập, cân nặng, món quen, lịch.", Type.Body, Ink.Soft)
            if (again) {
                var start by remember { mutableStateOf(model.today.plusDays(1)) }
                Spacer(Modifier.height(12.dp))
                StartDays(model.today, start) { start = it }
                Spacer(Modifier.height(12.dp))
                ConfirmKey("Reset toàn bộ", "Xóa toàn bộ tiến trình và bắt đầu Ngày 1 vào ${start.weekdayText()} ${start.dayMonth()}?", {
                    model.backup("trước khi reset toàn bộ")
                    model.act { fullReset(start) }
                    model.show(Tab.TODAY)
                }, Modifier.fillMaxWidth(), Finish.RUST)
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

/** Dán nhật ký từ dự án chat, soát lại rồi chọn nối tiếp hay mở lượt mới. */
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
            Key("Dán trả lời", { model.device.paste()?.let { text = it } }, finish = Finish.BRASS, compact = true)
        }
        Field(text, { text = it }, Modifier.fillMaxWidth(), "Dán câu trả lời vào đây", Type.Body, singleLine = false, minHeight = 120.dp)
        if (text.isNotBlank() && !found.any) Txt("Chưa nhận ra dòng TỔNG KẾT, dòng cân hay dòng Diễn biến nào trong đoạn này.", Type.Body, Ink.Brass)
        if (found.any) {
            CutText("Đã nhận ra", Type.Head, Ink.Ok)
            found.found.forEach { Txt("· $it", Type.Body) }
            if (found.canContinue) {
                Choices(listOf(false, true), fresh, { if (it) "Mở lượt mới" else "Chơi tiếp Ngày ${found.dayNumber + 1}" }, { fresh = it })
            } else if (found.cycleDone) {
                Txt("Lượt này đã đủ ${Rules.CYCLE_DAYS} ngày. Lượt mới giữ XP, chỉ số và vật phẩm.", Type.Body)
            }
            val open = fresh || !found.canContinue
            if (open) {
                Txt("Ngày 1 của lượt mới", Type.Body, Ink.Soft)
                StartDays(model.today, start) { start = it }
            }
            Key(if (open) "Mở lượt mới" else "Chơi tiếp", { onDone(found, if (open) start else null) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.BOLT)
        }
    }
}
