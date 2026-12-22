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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Một món trong bữa đang ghi. [unit] rỗng nghĩa là món ghi theo khối lượng hoặc món tự ước lượng. */
data class Bite(val name: String, val unit: String, val each: Int, val protein: Boolean, val count: Double = 1.0, val fixed: String? = null) {
    val kcal: Int get() = (each * count).roundToInt()
    val amount: String get() = fixed ?: Foods.countText(count, unit)
    val text: String get() = if (amount.isEmpty()) name else "$name $amount"
}

/** Đọc câu ghi món thành từng món chỉnh được số lượng. */
fun readBites(text: String, saved: List<SavedDish>): Pair<List<Bite>, List<String>> {
    val parsed = Foods.parse(text, saved)
    return parsed.portions.map { p ->
        val dish = saved.firstOrNull { it.name == p.name }
        val food = Foods.ALL.firstOrNull { it.name == p.name }
        val each = dish?.kcal ?: food?.kcal ?: p.kcal
        val weighed = p.amount.endsWith(" g") || p.amount.endsWith(" ml")
        if (weighed || each <= 0) Bite(p.name, "", p.kcal, p.protein, 1.0, p.amount)
        else Bite(p.name, if (dish != null) "" else food?.unit.orEmpty(), each, p.protein, p.kcal.toDouble() / each)
    } to parsed.unknown
}

/** Chọn món: gõ câu, chạm món gợi ý, chỉnh số lượng. */
@Composable
fun FoodPicker(model: AppModel, bites: SnapshotStateList<Bite>, unknown: SnapshotStateList<String>, snack: Boolean = false) {
    val saved = model.game.dishes
    var typed by remember { mutableStateOf("") }

    fun put(bite: Bite) {
        val i = bites.indexOfFirst { it.name == bite.name && it.fixed == null && bite.fixed == null }
        if (i >= 0) bites[i] = bites[i].copy(count = bites[i].count + bite.count) else bites += bite
    }

    fun take() {
        val (found, left) = readBites(typed, saved)
        found.forEach(::put)
        unknown += left
        typed = ""
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(typed, { typed = it }, Modifier.weight(1f), "2 chén cơm, 1 trứng chiên", onDone = { if (typed.isNotBlank()) take() }, describe = "Gõ món đã ăn")
            IconKey(Icon.PLUS, "Thêm món vừa gõ", { take() }, size = 50.dp, enabled = typed.isNotBlank())
        }
        val word = typed.substringAfterLast(',').substringAfterLast('+').replace(Regex("[\\d.,/]+"), " ").trim()
        val ideas: List<Bite> = remember(word, saved, snack) {
            val mine = saved.filter { word.isEmpty() || it.name.contains(word, ignoreCase = true) }.map { Bite(it.name, "", it.kcal, it.protein) }
            val table = if (word.isEmpty()) (if (snack) SNACKS else STARTERS).mapNotNull { n -> Foods.ALL.firstOrNull { it.name == n } } else Foods.search(word)
            (mine.take(6) + table.filter { f -> mine.none { it.name == f.name } }.map { Bite(it.name, it.unit, it.kcal, it.protein) }).take(8)
        }
        if (ideas.isNotEmpty()) {
            Choices(ideas, null, { if (model.options.hideKcal) it.name else "${it.name} · ${it.each}" }, { b ->
                put(b)
                typed = if (word.isEmpty()) typed else typed.dropLast(typed.substringAfterLast(',').length).trimEnd(',', ' ')
            })
        }
        if (!model.options.hideKcal) ClaudeReader(model, typed) { dishes -> dishes.forEach(::put); typed = "" }
        if (bites.isNotEmpty() || unknown.isNotEmpty()) {
            Pocket(Modifier.fillMaxWidth()) {
                bites.forEachIndexed { i, b ->
                    if (i > 0) InkLine()
                    Row(Modifier.padding(vertical = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Txt(b.name, Type.Strong, Ink.Bright)
                            Txt(listOfNotNull(b.amount.ifEmpty { null }, if (model.options.hideKcal) null else "${b.kcal.grouped()} kcal").joinToString(" · "), Type.Small, Ink.Soft)
                        }
                        if (b.fixed == null) {
                            IconKey(Icon.MINUS, "Bớt ${b.name}", {
                                val next = b.count - if (b.count <= 1.0) 0.5 else 1.0
                                if (next <= 0.0) bites.removeAt(i) else bites[i] = b.copy(count = next)
                            }, size = 38.dp)
                            Spacer(Modifier.width(8.dp))
                            IconKey(Icon.PLUS, "Thêm ${b.name}", { bites[i] = b.copy(count = b.count + if (b.count < 1.0) 0.5 else 1.0) }, size = 38.dp)
                        } else {
                            IconKey(Icon.CLOSE, "Bỏ ${b.name}", { bites.removeAt(i) }, size = 38.dp)
                        }
                    }
                }
                unknown.toList().forEach { name ->
                    key(name) {
                        if (bites.isNotEmpty()) InkLine()
                        UnknownDish(name, onAdd = { kcal, protein, keep ->
                            put(Bite(name, "", kcal, protein))
                            if (keep) model.change { saveDish(name, kcal, protein) }
                            unknown.remove(name)
                        }, onDrop = { unknown.remove(name) })
                    }
                }
            }
        }
    }
}

/** Món gợi ý khi chưa gõ gì. */
private val STARTERS = listOf("Cơm trắng", "Trứng gà", "Phở bò", "Bánh mì thịt", "Xôi", "Sữa tươi", "Chuối")

/** Bữa phụ và bữa bù: món nhỏ, rẻ, nhiều năng lượng của mục 7.2. */
private val SNACKS = listOf("Sữa tươi", "Chuối", "Bánh mì không", "Bơ đậu phộng", "Đậu phộng", "Khoai lang", "Sữa đậu nành", "Xôi")

@Composable
private fun UnknownDish(name: String, onAdd: (Int, Boolean, Boolean) -> Unit, onDrop: () -> Unit) {
    var kcal by remember { mutableStateOf("") }
    var protein by remember { mutableStateOf(false) }
    var keep by remember { mutableStateOf(true) }
    Column(Modifier.padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Txt("\"$name\" chưa có trong bảng. Ước lượng bao nhiêu kcal?", Type.Body, Ink.Gold)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Field(kcal, { kcal = it.filter(Char::isDigit).take(4) }, Modifier.weight(1f), "400", Type.Head, number = true, unit = "kcal")
            Key("Thêm", { onAdd(kcal.toInt(), protein, keep) }, compact = true, enabled = (kcal.toIntOrNull() ?: 0) > 0)
            IconKey(Icon.CLOSE, "Bỏ món này", onDrop, size = 44.dp)
        }
        SwitchLine("Có thịt, cá, trứng hoặc đậu", protein) { protein = it }
        SwitchLine("Nhớ món này cho lần sau", keep) { keep = it }
    }
}

/** Nhờ Claude đọc ảnh hoặc câu kể trong ô gõ món. Kết quả vào danh sách món, vẫn chỉnh được trước khi check. */
@Composable
private fun ClaudeReader(model: AppModel, story: String, onRead: (List<Bite>) -> Unit) {
    val helper = model.helper
    val slot = "bua-an"
    var open by remember { mutableStateOf(false) }
    if (!open) {
        Key("Nhờ Claude đọc ảnh bữa ăn", {
            if (helper.keyTail != null) open = true
            else {
                model.open(Page.Settings)
                model.tell(Reply(Tone.INFO, "Cần khóa Claude", "Nhập khóa ở khung Khóa AI trong Cài đặt."))
            }
        }, Modifier.fillMaxWidth(), Finish.DARK, Icon.CAMERA, compact = true)
        return
    }
    Pocket(Modifier.fillMaxWidth()) {
        PhotoRow(model, slot, "Chụp bữa ăn, hoặc kể món ở ô phía trên. Ảnh được gửi tới máy chủ của Anthropic để đọc.")
        Spacer(Modifier.height(10.dp))
        val ready = (model.photosOf(slot).isNotEmpty() || story.isNotBlank()) && !helper.busy
        Key(if (helper.busy) "Claude đang đọc…" else "Nhờ Claude đọc", {
            helper.readMeal(story, model.photosOf(slot).takeLast(3)) { got ->
                when (got) {
                    is Served.No -> model.tell(Reply(Tone.WARN, "Claude chưa đọc được", got.why))
                    is Served.Yes -> {
                        onRead(got.value.map { Bite(if (it.amount.isBlank()) it.name else "${it.name} (${it.amount})", "", it.kcal, it.protein) })
                        model.clearPhotos(slot)
                        open = false
                        model.tell(Reply(Tone.OK, "Claude đọc được ${got.value.size} món", "Số calo là ước lượng, xem lại rồi hãy check."))
                    }
                }
            }
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK, enabled = ready, compact = true)
    }
}

@Composable
fun EatSheet(model: AppModel, ask: Sheet.Eat) {
    val s = model.game
    val rec = s.recordOrPreview(model.today)
    val hide = s.options.hideKcal
    var meal by remember { mutableStateOf(ask.meal) }
    val bites = remember { mutableStateListOf<Bite>() }
    val unknown = remember { mutableStateListOf<String>() }
    var direct by remember { mutableStateOf("") }
    var directProtein by remember { mutableStateOf(true) }
    var at by remember { mutableStateOf(ask.at) }
    var share by remember { mutableStateOf<Int?>(null) }
    remember {
        val (found, left) = readBites(ask.text, s.dishes)
        bites += found
        unknown += left
        true
    }
    val target = rec.mealTarget(meal)
    val slot = s.plan.slot(meal)
    val kcal = if (hide) target * (share ?: 0) / 100 else bites.sumOf { it.kcal } + (direct.toIntOrNull() ?: 0)

    SheetFrame(model, "Check ${meal.label.lowercase()}", if (hide) "Khung ${slot.text}" else "Khung ${slot.text} · mục tiêu ${target.grouped()} kcal") {
        Choices(Meal.entries, meal, { it.shortLabel }, { meal = it })
        rec.meals[meal]?.let { log ->
            Pocket(Modifier.fillMaxWidth()) {
                Txt("Đã check lúc ${clockText(log.at)}", Type.Small, Ink.Ok)
                Txt(log.text + if (hide) "" else " · ~${log.kcal.grouped()} kcal", Type.Body)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Key("Xóa lần check này", { model.act { undoMeal(meal) } }, compact = true, icon = Icon.TRASH)
                }
                Spacer(Modifier.height(6.dp))
                Txt("Ghi lại bên dưới thì số mới thay số cũ, không cộng hai lần.", Type.Small, Ink.Soft)
            }
        }
        if (hide) {
            Choices(listOf(100, 70, 40), share, { if (it == 100) "Ăn đủ suất" else if (it == 70) "Gần đủ" else "Ăn được ít" }, { share = it })
        } else {
            FoodPicker(model, bites, unknown, snack = !meal.main)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Txt("Hoặc nhập thẳng số kcal", Type.Body, Ink.Soft, Modifier.weight(1f))
                Field(direct, { direct = it.filter(Char::isDigit).take(4) }, Modifier.width(132.dp), "0", Type.Head, number = true, unit = "kcal", describe = "Số kcal nhập thẳng")
            }
            if ((direct.toIntOrNull() ?: 0) > 0 && meal.main) SwitchLine("Bữa này có món đạm", directProtein) { directProtein = it }
        }
        EatTime(model, meal, at) { at = it }
        if (!hide && kcal > 0) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Label("${kcal.grouped()} / ${target.grouped()} kcal", Type.Head, Ink.Bright, Modifier.weight(1f))
                if (meal.main) {
                    val v = mealVerdict(kcal, target)
                    Tag(if (v == MealVerdict.DAT) "đạt" else if (v == MealVerdict.GAN_DAT) "gần đạt, mốc đạt ${(target * 8 / 10).grouped()}" else "còn ít, mốc đạt ${(target * 8 / 10).grouped()}", if (v == MealVerdict.DAT) Ink.Ok else Ink.Gold)
                }
            }
        }
        Key(
            "Check ${meal.label.lowercase()}",
            {
                if (unknown.isNotEmpty()) return@Key
                val text = when {
                    hide -> if (share == 100) "ăn đủ suất" else if (share == 70) "ăn gần đủ suất" else "ăn được ít"
                    else -> (bites.map { it.text } + listOfNotNull(direct.toIntOrNull()?.takeIf { it > 0 }?.let { "tự ước lượng $it kcal" })).joinToString(" + ")
                }
                val protein = hide || bites.any { it.protein } || ((direct.toIntOrNull() ?: 0) > 0 && directProtein)
                val reply = model.act { checkMeal(meal, kcal, text, protein, at) }
                if (reply.lines.isNotEmpty() && s.record(model.today)?.meals?.get(meal) != model.game.record(model.today)?.meals?.get(meal)) {
                    bites.forEach { b -> if (model.game.dishes.any { it.name == b.name }) model.change { countDish(b.name) } }
                    model.sheet = null
                }
            },
            Modifier.fillMaxWidth(), Finish.GOLD, Icon.MEAL, enabled = kcal > 0 && unknown.isEmpty(),
        )
        if (unknown.isNotEmpty()) Txt("Điền kcal cho món chưa có trong bảng, hoặc bỏ món đó.", Type.Small, Ink.Gold)
    }
}

/** Giờ ăn: ngay bây giờ, hoặc ăn trước đó rồi check muộn. */
@Composable
private fun EatTime(model: AppModel, meal: Meal, at: Int?, onChange: (Int?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SwitchLine("Ăn trước đó, giờ mới ghi", at != null) { on ->
            val slot = model.game.plan.slot(meal)
            onChange(if (on) minOf(slot.start + 20, model.now.minute).let { it - it % 5 } else null)
        }
        if (at != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Txt("Ăn lúc", Type.Body, Ink.Soft, Modifier.weight(1f))
                Stepper(at, { onChange(it) }, 0..model.now.minute, step = 5, text = { clockText(it) }, describe = "5 phút")
            }
        }
    }
}

/** Bữa bù trước khi ngủ, sau khi đã tổng kết. */
@Composable
fun ExtraSheet(model: AppModel) {
    val bites = remember { mutableStateListOf<Bite>() }
    val unknown = remember { mutableStateListOf<String>() }
    val kcal = bites.sumOf { it.kcal }
    SheetFrame(model, "Bữa bù trước khi ngủ", "Không phải phạt, không đổi kết quả tổng kết.") {
        Txt("Gợi ý: ${Foods.SNACK_IDEAS.joinToString(", ")}.", Type.Body, Ink.Soft)
        FoodPicker(model, bites, unknown, snack = true)
        Key("Ghi bữa bù", {
            model.act { checkExtra(kcal, bites.joinToString(" + ") { it.text }) }
            model.sheet = null
        }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.MEAL, enabled = kcal > 0 && unknown.isEmpty())
    }
}

@Composable
fun WeighSheet(model: AppModel) {
    val s = model.game
    val last = s.weights.lastOrNull()
    var tenths by remember { mutableIntStateOf(((last?.kg ?: 50.0) * 10).roundToInt()) }
    var typed by remember { mutableStateOf("") }
    val sunday = model.today.dayOfWeek.value == 7
    SheetFrame(model, "Cân nặng", "Cân sau khi đi vệ sinh, trước khi ăn, cùng một chiếc cân.") {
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
