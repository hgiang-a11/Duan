package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Đầu tên các ô ảnh bữa ăn: những ảnh này giữ thêm bản nhỏ để gửi Claude. Mỗi bữa một ô riêng. */
const val MEAL_PHOTO = "bua-"

/**
 * Một món trong bữa đang ghi. [fixed] là lượng đo sẵn như "200 g": chỉ bỏ được chứ không thêm bớt từng cái.
 * [measured] = Claude vừa đo, ghi xong thì thành món quen.
 */
data class Bite(
    val name: String, val unit: String, val each: Int, val protein: Boolean, val count: Double = 1.0, val fixed: String? = null, val measured: Boolean = false,
) {
    val kcal: Int get() = (each * count).roundToInt()
    val amount: String get() = fixed ?: Foods.countText(count, unit)
    val text: String get() = if (amount.isEmpty()) name else "$name $amount"
}

/** Món phải chụp cho Claude đo: mỗi nơi nấu một khác, hoặc không có trong bảng. [guess] là số tạm tính của bảng nếu có. */
data class Unsure(val name: String, val guess: Bite?)

private fun Food.bite(count: Double = 1.0) = Bite(name, unit, kcal, protein, count)
private fun SavedDish.bite(count: Double = 1.0) = Bite(name, unit, kcal, protein, count)

/** Món Claude đo được. "2 quả" thì tách thành 2 lần 1 quả để còn thêm bớt được, "150 g" thì để nguyên. */
fun ReadDish.bite(): Bite {
    val size = amount.substringBefore('(').trim()
    val (n, unit) = Regex("(\\d+(?:[.,]\\d+)?)\\s+(\\p{L}.*)").matchEntire(size)?.destructured ?: return Bite(name, "", kcal, protein, fixed = size.ifEmpty { null }, measured = true)
    val count = n.replace(',', '.').toDouble()
    return if (count in 0.1..30.0 && !Regex("(g|gr|gam|gram|kg|ml|l|lít)( .*)?").matches(unit)) Bite(name, unit, (kcal / count).roundToInt(), protein, count, measured = true)
    else Bite(name, "", kcal, protein, fixed = size, measured = true)
}

/** Bữa đang ghi dở. Nằm trong [AppModel] nên mở Menu, sang Cài đặt nhập khóa rồi quay lại vẫn còn nguyên. */
@Stable
class MealDraft {
    val bites = mutableStateListOf<Bite>()
    val unsure = mutableStateListOf<Unsure>()
    /** Số phần đang chọn trong Menu, chưa bấm thêm. */
    val picks = mutableStateMapOf<String, Int>()
    var typed by mutableStateOf("")
    /** Giờ ăn người chơi tự chọn. null = lúc bấm Ghi nhận. */
    var at: Int? by mutableStateOf(null)
    /** Đang mở chỗ chụp ảnh cho Claude. */
    var reading by mutableStateOf(false)
    /** Claude vừa không đo được: cho tạm tính để không lỡ bữa. */
    var stuck by mutableStateOf(false)

    val kcal: Int get() = bites.sumOf { it.kcal }
    /** Bấm Ghi nhận được chưa. Gõ xong mà quên bấm cộng thì vẫn được, lúc bấm sẽ đọc nốt. */
    val ready: Boolean get() = unsure.isEmpty() && (kcal > 0 || typed.isNotBlank())

    fun put(bite: Bite) {
        val i = bites.indexOfFirst { it.fixed == null && bite.fixed == null && it.name == bite.name && it.unit == bite.unit && it.each == bite.each }
        if (i >= 0) bites[i] = bites[i].copy(count = bites[i].count + bite.count) else bites += bite
    }

    /** Đọc câu đang gõ: món đếm được, món quen và món có cân nặng thì vào bữa, còn lại chờ Claude đo. */
    fun take(saved: List<SavedDish>) {
        val parsed = Foods.parse(typed, saved)
        parsed.portions.forEach { p ->
            val food = Foods.ALL.firstOrNull { it.name == p.name }
            val dish = saved.firstOrNull { it.name == p.name }?.takeIf { p.mine || food?.one == null }
            when {
                dish != null -> put(dish.bite(p.count))
                // Lượng khác với cách đếm của bảng nghĩa là đã ghi rõ mấy gam.
                food != null && p.amount != Foods.countText(p.count, food.unit) -> put(Bite(p.name, "", p.kcal, p.protein, fixed = p.amount))
                food?.one != null -> put(food.bite(p.count))
                else -> unsure += Unsure(p.name, food?.bite(p.count))
            }
        }
        unsure += parsed.unknown.map { Unsure(it, null) }
        typed = ""
    }

    fun clear() {
        bites.clear()
        unsure.clear()
        picks.clear()
        typed = ""
        at = null
        reading = false
        stuck = false
    }
}

/** Ô ảnh riêng của khung đang ghi. */
private val Sheet.photos: String get() = MEAL_PHOTO + ((this as? Sheet.Eat)?.meal ?: "BU")

private fun Int.calo() = "${grouped()} calo"

/** Chọn món cho một bữa: gõ tên, mở Menu, hoặc chụp cho Claude đo. [from] là khung đang mở, đóng Menu thì quay về đó. */
@Composable
private fun FoodPicker(model: AppModel, draft: MealDraft, from: Sheet) {
    val saved = model.game.dishes
    val hasKey = model.helper.keyTail != null
    val reading = hasKey && (draft.reading || draft.unsure.isNotEmpty())
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(draft.typed, { draft.typed = it }, Modifier.weight(1f), "2 chén cơm, 1 trứng chiên", onDone = { draft.take(saved) }, describe = "Gõ món đã ăn")
            IconKey(Icon.PLUS, "Thêm món vừa gõ", { draft.take(saved) }, size = 50.dp, enabled = draft.typed.isNotBlank())
        }
        KeyRow {
            Key("Menu", { model.sheet = Sheet.FoodMenu(from) }, finish = Finish.GOLD, icon = Icon.MEAL, compact = true)
            Key("Chụp món", {
                if (hasKey) draft.reading = !reading
                else {
                    model.open(Page.Settings)
                    model.tell(Reply(Tone.INFO, "Cần khóa Claude để đo món", "Nhập khóa ở khung Khóa AI trong Cài đặt. Món đang ghi vẫn còn nguyên."))
                }
            }, finish = Finish.DARK, icon = Icon.CAMERA, compact = true)
        }
        if (reading) ClaudeReader(model, draft, from.photos)
        else Txt("Phở, bún, xôi, cơm phần… mỗi nơi nấu một khác: bấm Chụp món để Claude đo.", Type.Small, Ink.Soft)
        Pocket(Modifier.fillMaxWidth()) {
            Label("Món đã chọn", Type.Label, Ink.Gold)
            draft.bites.forEachIndexed { i, b ->
                if (i > 0) InkLine()
                Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(b.name, Type.Strong, Ink.Bright)
                        Txt(listOfNotNull(b.amount.ifEmpty { null }, b.kcal.calo()).joinToString(" · "), Type.Small, Ink.Soft)
                    }
                    if (b.fixed == null) {
                        IconKey(Icon.MINUS, "Bớt ${b.name}", {
                            val next = b.count - if (b.count <= 1.0) 0.5 else 1.0
                            if (next <= 0.0) draft.bites.removeAt(i) else draft.bites[i] = b.copy(count = next)
                        }, size = 38.dp)
                        Spacer(Modifier.width(8.dp))
                        IconKey(Icon.PLUS, "Thêm ${b.name}", { draft.bites[i] = b.copy(count = b.count + if (b.count < 1.0) 0.5 else 1.0) }, size = 38.dp)
                    } else {
                        IconKey(Icon.CLOSE, "Bỏ ${b.name}", { draft.bites.removeAt(i) }, size = 38.dp)
                    }
                }
            }
            draft.unsure.forEachIndexed { i, u ->
                if (i > 0 || draft.bites.isNotEmpty()) InkLine()
                Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Txt(u.name.replaceFirstChar(Char::uppercase), Type.Strong, Ink.Bright)
                        Txt("Chụp món này cho Claude đo", Type.Small, Ink.Gold)
                    }
                    IconKey(Icon.CLOSE, "Bỏ ${u.name}", { draft.unsure.removeAt(i) }, size = 38.dp)
                }
                // Chưa có khóa hoặc mất mạng: không để lỡ cả bữa chỉ vì chưa đo được.
                if (u.guess != null && (!hasKey || draft.stuck)) {
                    Key("Chưa đo được, tạm tính ${u.guess.kcal.calo()}", { draft.put(u.guess); draft.unsure.removeAt(i) }, Modifier.fillMaxWidth(), compact = true)
                    Spacer(Modifier.height(7.dp))
                }
            }
            if (draft.bites.isEmpty() && draft.unsure.isEmpty()) Empty("Chưa có món nào.")
        }
    }
}

/** Nhờ Claude đo món từ ảnh, kèm tên món đã gõ. Kết quả vào danh sách món, còn chỉnh được trước khi ghi. */
@Composable
private fun ClaudeReader(model: AppModel, draft: MealDraft, slot: String) {
    val helper = model.helper
    val story = (draft.unsure.map { it.name } + draft.typed.trim()).filter { it.isNotEmpty() }.joinToString(", ")
    Pocket(Modifier.fillMaxWidth()) {
        PhotoRow(model, slot, "Chụp rõ cả phần ăn. Ảnh được gửi tới máy chủ của Anthropic để đo.")
        if (story.isNotEmpty()) Txt("Kèm lời kể: $story", Type.Small, Ink.Soft, Modifier.padding(top = 8.dp))
        Spacer(Modifier.height(10.dp))
        Key(if (helper.busy) "Claude đang đo…" else "Nhờ Claude đo", {
            // Món đã đếm sẵn mà cũng nằm trong ảnh thì không tính hai lần.
            val had = draft.bites.joinToString(", ") { it.text }
            helper.readMeal(if (had.isEmpty()) story else "$story. Đã ghi riêng rồi: $had.", model.photosOf(slot).takeLast(3)) { got ->
                when (got) {
                    is Served.No -> {
                        draft.stuck = true
                        model.tell(Reply(Tone.WARN, "Claude chưa đo được", got.why))
                    }
                    is Served.Yes -> {
                        got.value.forEach { draft.put(it.bite()) }
                        draft.unsure.clear()
                        draft.typed = ""
                        draft.reading = false
                        draft.stuck = false
                        model.clearPhotos(slot)
                        model.tell(Reply(Tone.OK, "Claude đo được ${got.value.size} món", "Số calo là ước lượng, xem lại rồi bấm Ghi nhận."))
                    }
                }
            }
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = (model.photosOf(slot).isNotEmpty() || story.isNotEmpty()) && !helper.busy, compact = true)
    }
}

/** Một dòng trong Menu. */
private class MenuLine(val key: String, val label: String, val bite: Bite)

/** Mọi món đếm được, chọn nhiều món cùng lúc với số lượng rồi thêm một lần vào bữa đang ghi. */
@Composable
fun FoodMenuSheet(model: AppModel, ask: Sheet.FoodMenu) {
    val s = model.game
    val draft = remember(ask) { model.draft(ask.from) }
    val picks = draft.picks
    var words by remember { mutableStateOf("") }
    val main = (ask.from as? Sheet.Eat)?.meal?.main == true
    val all = remember(s.dishes, main) {
        // Bữa phụ thì đồ ăn vặt và đồ uống đứng trước.
        val order = if (main) FoodGroup.entries else listOf(FoodGroup.PHU, FoodGroup.UONG) + FoodGroup.entries.filter { it != FoodGroup.PHU && it != FoodGroup.UONG }
        listOf("Món quen" to s.dishes.map { MenuLine("quen ${it.name}", it.one, it.bite()) }) +
            order.map { g -> g.label to Foods.MENU.filter { it.group == g }.map { MenuLine(it.name, it.one!!, it.bite()) } }
    }
    val shown = remember(all, words) {
        val find = words.trim().unaccent().lowercase()
        val table = Foods.search(words).map { it.name }.toSet()
        // Món quen nhiều dần theo ngày: lúc chưa tìm thì chỉ hiện những món hay ăn nhất.
        all.map { (group, lines) -> group to if (find.isEmpty()) lines.take(if (group == "Món quen") 12 else lines.size) else lines.filter { it.key in table || find in it.label.unaccent().lowercase() } }
            .filter { it.second.isNotEmpty() }
    }
    val chosen = all.flatMap { it.second }.filter { (picks[it.key] ?: 0) > 0 }
    val kcal = chosen.sumOf { it.bite.each * picks.getValue(it.key) }

    PageFrame("Menu", null, note = "Bấm cộng để chọn món và số lượng", bottom = {
        Key(if (chosen.isEmpty()) "Chưa chọn món nào" else "Xác nhận ${chosen.size} món · ${kcal.calo()}", {
            chosen.forEach { draft.put(it.bite.copy(count = picks.getValue(it.key).toDouble())) }
            picks.clear()
            model.closeSheet()
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = chosen.isNotEmpty())
    }) {
        Field(
            words, { words = it.take(40) }, Modifier.fillMaxWidth(), "Tìm món", icon = Icon.SEARCH,
            tail = if (words.isEmpty()) null else ({ IconKey(Icon.CLOSE, "Xóa chữ đang tìm", { words = "" }, size = 36.dp) }),
        )
        shown.forEach { (group, lines) ->
            Plate(title = group, padding = 14.dp) {
                lines.forEachIndexed { i, line ->
                    if (i > 0) InkLine()
                    val n = picks[line.key] ?: 0
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Txt(line.label, Type.Strong, if (n > 0) Ink.Ok else Ink.Bright)
                            Txt(line.bite.each.calo(), Type.Small, Ink.Soft)
                        }
                        if (n > 0) {
                            IconKey(Icon.MINUS, "Bớt ${line.label}", { if (n > 1) picks[line.key] = n - 1 else picks.remove(line.key) }, size = 40.dp)
                            Label("$n", Type.Head, Ink.Bright, Modifier.widthIn(min = 38.dp), align = TextAlign.Center)
                        }
                        IconKey(Icon.PLUS, "Thêm ${line.label}", { if (n < 30) picks[line.key] = n + 1 }, size = 40.dp, finish = if (n > 0) Finish.GOLD else Finish.OAK)
                    }
                }
            }
        }
        if (shown.isEmpty()) Empty("Không có món này trong menu. Đóng lại rồi bấm Chụp món để Claude đo.")
    }
}

@Composable
fun EatSheet(model: AppModel, ask: Sheet.Eat) {
    val s = model.game
    val meal = ask.meal
    val rec = s.recordOrPreview(model.today)
    val hide = s.options.hideKcal
    val draft = remember(ask) { model.draft(ask) }
    var share by remember { mutableStateOf<Int?>(null) }
    val target = rec.mealTarget(meal)
    val slot = s.plan.slot(meal)
    val kcal = if (hide) target * (share ?: 0) / 100 else draft.kcal

    SheetFrame(meal.label, if (hide) "Khung ${slot.text}" else "Khung ${slot.text} · mục tiêu ${target.calo()}") {
        rec.meals[meal]?.let { log ->
            Pocket(Modifier.fillMaxWidth()) {
                Txt("Đã ghi lúc ${clockText(log.at)}", Type.Small, Ink.Ok)
                Txt(log.text + if (hide) "" else " · ~${log.kcal.calo()}", Type.Body)
                Spacer(Modifier.height(8.dp))
                Key("Xóa lần ghi này", { model.act { undoMeal(meal) } }, compact = true, icon = Icon.TRASH)
                Spacer(Modifier.height(6.dp))
                Txt("Ghi lại bên dưới thì số mới thay số cũ, không cộng hai lần.", Type.Small, Ink.Soft)
            }
        }
        if (hide) Choices(listOf(100, 70, 40), share, { if (it == 100) "Ăn đủ suất" else if (it == 70) "Gần đủ" else "Ăn được ít" }, { share = it })
        else FoodPicker(model, draft, ask)
        EatTime(model, meal, draft)
        if (!hide && kcal > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Label("${kcal.grouped()} / ${target.calo()}", Type.Head, Ink.Bright, Modifier.weight(1f))
                if (meal.main) {
                    val v = mealVerdict(kcal, target)
                    val goal = (target * 8 / 10).grouped()
                    Tag(if (v == MealVerdict.DAT) "đạt" else if (v == MealVerdict.GAN_DAT) "gần đạt, mốc đạt $goal" else "còn ít, mốc đạt $goal", if (v == MealVerdict.DAT) Ink.Ok else Ink.Gold)
                }
            }
        }
        Key("Ghi nhận", {
            if (draft.typed.isNotBlank()) draft.take(s.dishes)
            if (hide || (draft.unsure.isEmpty() && draft.kcal > 0)) {
                val total = if (hide) kcal else draft.kcal
                val text = if (hide) (if (share == 100) "ăn đủ suất" else if (share == 70) "ăn gần đủ suất" else "ăn được ít") else draft.bites.joinToString(" + ") { it.text }
                model.act { checkMeal(meal, total, text, hide || draft.bites.any { it.protein }, draft.at) }
                if (model.game.record(model.today)?.meals?.get(meal)?.let { it.text == text && it.kcal == total } == true) {
                    model.learn(draft, ask)
                    model.sheet = null
                }
            }
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MEAL, enabled = if (hide) kcal > 0 else draft.ready && !model.helper.busy)
        if (draft.unsure.isNotEmpty() && !hide) Txt("Còn món chưa đo. Chụp cho Claude đo hoặc bỏ món đó.", Type.Small, Ink.Gold)
    }
}

/** Ghi xong một bữa: món Claude vừa đo thành món quen, món quen được đếm thêm một lần dùng. Bữa đang ghi dở trống lại. */
private fun AppModel.learn(draft: MealDraft, from: Sheet) {
    change {
        draft.bites.filter { b -> b.measured && Foods.MENU.none { it.name.equals(b.name, ignoreCase = true) } }
            .forEach { b -> saveDish(b.name, b.each, b.protein, b.unit.ifEmpty { b.fixed?.let { "phần $it" }.orEmpty() }) }
        draft.bites.filter { b -> s.dishes.any { it.name == b.name } }.forEach { countDish(it.name) }
    }
    clearPhotos(from.photos)
    draft.clear()
}

/** Giờ ăn: không bật thì lấy đúng lúc bấm Ghi nhận, bật thì tự chọn. */
@Composable
private fun EatTime(model: AppModel, meal: Meal, draft: MealDraft) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val at = draft.at
        SwitchLine("Giờ ăn", at != null, note = if (at == null) "Không bật thì lấy đúng lúc bấm Ghi nhận" else null) { on ->
            val slot = model.game.plan.slot(meal)
            draft.at = if (on) minOf(slot.start + 20, model.now.minute).let { it - it % 5 } else null
        }
        if (at != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Ăn lúc", Type.Body, Ink.Soft, Modifier.weight(1f))
                Stepper(at, { draft.at = it }, 0..model.now.minute, step = 5, text = { clockText(it) }, describe = "5 phút")
            }
        }
    }
}

/** Bữa bù trước khi ngủ, sau khi đã tổng kết. */
@Composable
fun ExtraSheet(model: AppModel) {
    val draft = remember { model.draft(Sheet.Extra) }
    SheetFrame("Bữa bù trước khi ngủ", "Không phải phạt, không đổi kết quả tổng kết.") {
        Txt("Gợi ý: ${Foods.SNACK_IDEAS.joinToString(", ")}.", Type.Body, Ink.Soft)
        FoodPicker(model, draft, Sheet.Extra)
        Key("Ghi nhận", {
            if (draft.typed.isNotBlank()) draft.take(model.game.dishes)
            if (draft.unsure.isEmpty() && draft.kcal > 0) {
                model.act { checkExtra(draft.kcal, draft.bites.joinToString(" + ") { it.text }) }
                model.learn(draft, Sheet.Extra)
                model.sheet = null
            }
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MEAL, enabled = draft.ready && !model.helper.busy)
    }
}

@Composable
fun WeighSheet(model: AppModel) {
    val s = model.game
    val last = s.weights.lastOrNull()
    var tenths by remember { mutableIntStateOf(((last?.kg ?: 50.0) * 10).roundToInt()) }
    var typed by remember { mutableStateOf("") }
    val sunday = model.today.dayOfWeek.value == 7
    SheetFrame("Cân nặng", "Cân sau khi đi vệ sinh, trước khi ăn, cùng một chiếc cân.") {
        if (last != null) Txt("Lần trước ${java.time.LocalDate.parse(last.date).dayMonth()}: ${last.kg.kgText()} kg", Type.Body, Ink.Soft)
        if (last != null) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                Stepper(tenths, { tenths = it; typed = "" }, 200..2500, text = { "${(it / 10.0).kgText()} kg" }, describe = "0,1 kg")
            }
        }
        Field(typed, { typed = it.filter { c -> c.isDigit() || c == ',' || c == '.' }.take(5) }, Modifier.fillMaxWidth(), if (last == null) "Nhập số kg, ví dụ 45,5" else "Hoặc gõ số kg", Type.Head, decimal = true, unit = "kg")
        val kg = typed.replace(',', '.').toDoubleOrNull() ?: if (typed.isEmpty() && last != null) tenths / 10.0 else null
        Txt(
            if (sunday) "Mức ăn tuần tới chỉnh theo lần cân hôm nay. Tăng 0,2–0,7 kg một tuần là đúng nhịp, +${Rules.XP_WEIGHT} XP."
            else "Mức ăn chỉ chỉnh theo lần cân Chủ nhật. Cân ngày khác để xem đường tiến bộ.",
            Type.Small, Ink.Soft,
        )
        Key("Ghi ${kg?.let { "${it.kgText()} kg" } ?: "cân nặng"}", {
            val reply = model.act { weigh(kg!!) }
            if (reply.accepted) model.sheet = null
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.SCALE, enabled = kg != null && kg in 20.0..250.0)
    }
}
