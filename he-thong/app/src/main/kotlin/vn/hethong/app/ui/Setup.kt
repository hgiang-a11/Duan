package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import vn.hethong.app.platform.BackPress
import vn.hethong.app.platform.safeArea
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

private enum class Step { HELLO, NEW, CHAT, HAND }

/** Thiết lập lần đầu: chơi từ con số 0, hoặc mang tiến trình đang có sang. */
@Composable
fun SetupScreen(model: AppModel) {
    var step by rememberSaveable { mutableStateOf(Step.HELLO) }
    BackPress(step != Step.HELLO) { step = Step.HELLO }
    LaunchedEffect(model.openedText) { if (model.openedText != null) step = Step.CHAT }

    fun start(state: GameState) {
        model.begin(state)
        model.device.askNotifications()
    }
    when (step) {
        Step.HELLO -> Hello(model, ::start) { step = it }
        Step.NEW -> NewGame(model, { step = Step.HELLO }, ::start)
        Step.CHAT -> PageFrame("Chơi tiếp từ chat", { step = Step.HELLO }) {
            Plate { ChatPaste(model) { import, day -> start(import.toState(model.today, day, "Bạn")) } }
            Key("Nhập tay từng số", { step = Step.HAND }, Modifier.fillMaxWidth(), compact = true, icon = Icon.PEN)
        }
        Step.HAND -> ByHand(model, { step = Step.CHAT }, ::start)
    }
}

@Composable
private fun Hello(model: AppModel, start: (GameState) -> Unit, go: (Step) -> Unit) {
    val safe = safeArea()
    val scroll = rememberScrollState()
    Box(Modifier.fillMaxSize().edgeShade(scroll, top = safe.calculateTopPadding(), bottom = safe.calculateBottomPadding()), contentAlignment = Alignment.Center) {
        Column(
            Modifier.widthIn(max = 460.dp).fillMaxWidth().verticalScroll(scroll)
                .padding(start = 24.dp, end = 24.dp, top = safe.calculateTopPadding() + 24.dp, bottom = safe.calculateBottomPadding() + 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            BigSeal(Dye.RED, Icon.HOME, !model.device.calm, size = 176.dp)
            Spacer(Modifier.height(18.dp))
            Heading("Hệ thống", Type.Giant, align = TextAlign.Center)
            Txt("Ăn đủ, học đều, vận động, tổng kết mỗi tối. Ngày đếm mãi, không có hạn cuối.", Type.Lead, Ink.Soft, Modifier.fillMaxWidth(), TextAlign.Center)
            Spacer(Modifier.height(30.dp))
            val opened = model.opened
            if (opened != null) {
                Plate(title = "File sao lưu vừa mở") {
                    Txt(opened.summary, Type.Strong, Ink.Bright)
                    Spacer(Modifier.height(12.dp))
                    Key("Chơi tiếp bản này", { model.opened = null; start(opened) }, Modifier.fillMaxWidth(), Finish.GOLD)
                }
                Spacer(Modifier.height(16.dp))
            }
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Key("Bắt đầu chơi", { go(Step.NEW) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT)
                Key("Chơi tiếp từ dự án chat", { go(Step.CHAT) }, Modifier.fillMaxWidth(), icon = Icon.QUEST)
                Key("Mở file sao lưu", { model.device.openFile() }, Modifier.fillMaxWidth(), Finish.DARK, compact = true)
            }
        }
    }
}

@Composable
private fun NewGame(model: AppModel, back: () -> Unit, start: (GameState) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var day by rememberSaveable { mutableStateOf(if (model.now.minute > 12 * 60) model.today.plusDays(1) else model.today) }
    var kg by rememberSaveable { mutableStateOf("") }
    val weight = kg.replace(',', '.').toDoubleOrNull()
    val bad = kg.isNotEmpty() && (weight == null || weight !in 20.0..250.0)
    PageFrame(
        "Bắt đầu chơi", back,
        bottom = {
            Key("Bắt đầu ${day.weekdayText()} ${day.dayMonth()}", {
                start(GameState.fresh(day, weight, model.today).copy(playerName = name.trim().ifEmpty { "Bạn" }))
            }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT, enabled = !bad)
        },
    ) {
        Plate(title = "Tên trên bảng xếp hạng") { Field(name, { name = it.take(FriendCode.MAX_NAME) }, Modifier.fillMaxWidth(), "Bạn") }
        Plate(title = "Ngày 1") {
            StartDays(model.today, day) { day = it }
            Spacer(Modifier.height(10.dp))
            Txt(if (day == model.today) "Việc nào hôm nay đã qua giờ thì tự bỏ qua, không tính lỗi." else "Từ giờ tới đó xem trước lịch và luật.", Type.Small, Ink.Soft)
        }
        Plate(title = "Cân nặng hiện tại", note = "Không bắt buộc. Dùng để chỉnh mức ăn hằng tuần.") {
            Field(kg, { kg = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) }, Modifier.fillMaxWidth(), "Ví dụ 45,5", Type.Head, decimal = true, unit = "kg")
            if (bad) Txt("Nhập số kg từ 20 đến 250.", Type.Small, Ink.Gold)
        }
        Txt("Lịch học và giờ ăn đã có sẵn theo file luật. Sửa được trong Cài đặt.", Type.Small, Ink.Soft)
    }
}

/** Nhập tay các con số đang có, khi không chép được dòng tổng kết. */
@Composable
private fun ByHand(model: AppModel, back: () -> Unit, start: (GameState) -> Unit) {
    val values = remember { mutableStateMapOf<String, String>() }
    val items = remember { mutableStateMapOf(Item.HOAN to 2) }
    fun int(key: String) = values[key]?.toIntOrNull() ?: 0
    val number = int("Đã xong đến ngày").coerceAtMost(9999)

    @Composable
    fun Number(key: String, hint: String) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(key, Type.Body, Ink.Text, Modifier.weight(1f))
            Field(values[key].orEmpty(), { values[key] = it.filter(Char::isDigit).take(6) }, Modifier.widthIn(max = 130.dp), hint, Type.Head, number = true, describe = key)
        }
    }
    PageFrame(
        "Nhập tay", back, note = "Lấy số từ bảng trạng thái gần nhất trong chat",
        bottom = {
            Key("Vào Hệ thống", {
                val kg = values["Cân nặng"]?.replace(',', '.')?.toDoubleOrNull()?.takeIf { it in 20.0..250.0 }
                val yesterday = model.today.minusDays(1)
                val import = ChatImport(
                    closedOn = yesterday, dayNumber = number, xp = int("XP"),
                    stats = Stats(int("Thể lực"), int("Trí tuệ"), int("Kỷ luật")),
                    rightStreak = int("Chuỗi bài đúng"), perfectStreak = int("Chuỗi ngày hoàn hảo"), faultStreak = int("Chuỗi ngày lỗi"),
                    items = items.filterValues { it > 0 }, weights = kg?.let { listOf(Weight(yesterday.toString(), it)) } ?: emptyList(),
                )
                start(import.toState(model.today, if (import.canContinue) null else model.today, values["Tên"]?.trim().orEmpty().ifEmpty { "Bạn" }))
            }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.BOLT)
        },
    ) {
        Plate(title = "Ngày") {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Number("Đã xong đến ngày", "0")
                Txt("Hôm nay là Ngày ${number + 1}.", Type.Small, Ink.Soft)
            }
        }
        Plate(title = "Điểm") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf("XP", "Thể lực", "Trí tuệ", "Kỷ luật", "Chuỗi bài đúng", "Chuỗi ngày hoàn hảo", "Chuỗi ngày lỗi").forEach { Number(it, "0") }
            }
        }
        Plate(title = "Vật phẩm") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Item.entries.forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Txt(item.label, Type.Body, Ink.Text, Modifier.weight(1f))
                        Stepper(items[item] ?: 0, { items[item] = it }, 0..99, describe = item.label)
                    }
                }
            }
        }
        Plate(title = "Không bắt buộc") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(values["Tên"].orEmpty(), { values["Tên"] = it.take(FriendCode.MAX_NAME) }, Modifier.fillMaxWidth(), "Tên trên bảng xếp hạng")
                Field(values["Cân nặng"].orEmpty(), { values["Cân nặng"] = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) }, Modifier.fillMaxWidth(), "Cân nặng gần nhất", decimal = true, unit = "kg")
            }
        }
        Label("Thẻ phạt đang chờ không nhập được bằng tay.", Type.Tiny, Ink.Soft, maxLines = 3)
    }
}
