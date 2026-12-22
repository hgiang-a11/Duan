package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Hình của từng thẻ thưởng. */
val Item.thing: Thing
    get() = when (this) {
        Item.HOAN -> Thing.DEFER
        Item.MIEN_PHAT -> Thing.PARDON
        Item.THU_THACH -> Thing.CHALLENGE
        Item.GOI_Y -> Thing.HINT
        Item.CHO_DOI -> Thing.WAIT
    }

/** Hình của từng loại thẻ phạt. */
val PenaltyCard.thing: Thing
    get() = when (this) {
        PenaltyCard.HIT_DAT, PenaltyCard.SQUAT, PenaltyCard.PLANK -> Thing.BALL
        PenaltyCard.GIAI_BAI, PenaltyCard.HOC_BU -> Thing.BOOK
        PenaltyCard.TOM_TAT, PenaltyCard.BA_DONG -> Thing.QUILL
        PenaltyCard.MANG_XA_HOI, PenaltyCard.GIAI_TRI -> Thing.PADLOCK
        PenaltyCard.DON_BAN -> Thing.BROOM
    }

val Gear.thing: Thing
    get() = when (this) {
        Gear.AO_VAI -> Thing.CLOTH
        Gear.AO_DA -> Thing.HIDE
        Gear.GIAP_XICH -> Thing.CHAIN
        Gear.GIAP_SAT -> Thing.PLATE
        Gear.GIAP_VANG -> Thing.GILDED
        Gear.GIAP_RONG -> Thing.DRAGON
    }

/** Một món nằm trong ô túi. [bad] = thẻ phạt, ô viền đỏ. */
private class Held(val thing: Thing, val name: String, val count: Int, val sheet: Sheet, val bad: Boolean = false)

private fun GameState.held(): List<Held> = buildList {
    if (rewardsWaiting > 0) add(Held(Thing.CHEST, "Rương thưởng lên cấp", rewardsWaiting, Sheet.Reward))
    Item.entries.forEach { if (item(it) > 0) add(Held(it.thing, it.label, item(it), Sheet.UseItem(it))) }
    waitingPenalties.sortedWith(compareBy({ it.due }, { it.card })).forEach { add(Held(it.kind.thing, "Thẻ phạt ${it.kind.short.lowercase()}", it.times, Sheet.UsePenalty(it.id), true)) }
    gears.filter { it != worn }.forEach { add(Held(it.thing, it.label, 1, Sheet.WearGear(it))) }
}

/** Túi: ô trang bị, chỉ số, thanh kinh nghiệm và các ô chứa đồ. */
@Composable
fun BagScreen(model: AppModel) {
    val s = model.game
    TabFrame("Túi") {
        Hide(padding = 22.dp) {
            Row(verticalAlignment = Alignment.Top) {
                val worn = s.worn
                ItemCell(worn?.thing ?: Thing.CLOTH, if (worn != null) "Ô trang bị, đang mặc ${worn.label}" else "Ô trang bị, đang trống", Modifier.size(if (LocalWide.current < 350f) 72.dp else 92.dp), empty = worn == null) {
                    (worn ?: s.gears.lastOrNull())?.let { model.sheet = Sheet.WearGear(it) }
                }
                Spacer(Modifier.width(14.dp))
                CapFont(1.1f) { Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    StatLine(Icon.BARBELL, "Thể lực", s.shownStats.strength, s.worn?.bonus?.strength)
                    StatLine(Icon.BOOK, "Trí tuệ", s.shownStats.wisdom, s.worn?.bonus?.wisdom)
                    StatLine(Icon.SHIELD, "Kỷ luật", s.shownStats.discipline, s.worn?.bonus?.discipline)
                } }
                Spacer(Modifier.width(10.dp))
                IconKey(Icon.GEAR, "Cài đặt", { model.open(Page.Settings) }, size = 44.dp)
            }
            Spacer(Modifier.height(16.dp))
            LevelLine(s)
            Spacer(Modifier.height(18.dp))
            Cells(s.held()) { model.sheet = it }
        }
    }
}

@Composable
private fun StatLine(icon: Icon, name: String, value: Int, bonus: Int?) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.semantics(mergeDescendants = true) {}) {
        // Máy quá hẹp thì bỏ biểu tượng để giữ đủ chữ.
        if (LocalWide.current >= 350f) { Glyph(icon, Ink.Gold, 19.dp); Spacer(Modifier.width(8.dp)) }
        Txt(name, if (LocalWide.current >= 350f) Type.Body else Type.Small, Ink.Soft, Modifier.weight(1f), maxLines = 1)
        Digits("$value", Type.Number, Ink.Bright)
        if (bonus != null && bonus > 0) Digits(" +$bonus", Type.Tiny, Ink.Ok)
    }
}

/** Lưới ô vuông. Luôn có ít nhất 4 hàng, đầy thì thêm hàng. */
@Composable
private fun Cells(held: List<Held>, onPick: (Sheet) -> Unit) = BoxWithConstraints(Modifier.fillMaxWidth()) {
    val across = (maxWidth / 60.dp).toInt().coerceIn(4, 9)
    val rows = maxOf(4, (held.size + across - 1) / across)
    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
        repeat(rows) { r ->
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                repeat(across) { c ->
                    val one = held.getOrNull(r * across + c)
                    val cell = Modifier.weight(1f).aspectRatio(1f)
                    if (one == null) Box(cell.cellFace(false, false))
                    else ItemCell(one.thing, one.name + if (one.count > 1) ", ${one.count} cái" else "", cell, one.count, one.bad) { onPick(one.sheet) }
                }
            }
        }
    }
}

/** Mặt ô vuông lõm: hai cạnh trên trái tối, hai cạnh dưới phải sáng. */
private fun Modifier.cellFace(bad: Boolean, down: Boolean): Modifier = drawBehind {
    val w = 2.4.dp.toPx()
    drawRect(Color(0xFF7D5734).copy(alpha = if (down) 0.95f else 0.62f))
    drawRect(Color(0xFF1C0E05).copy(alpha = 0.85f), Offset.Zero, Size(size.width, w))
    drawRect(Color(0xFF1C0E05).copy(alpha = 0.85f), Offset.Zero, Size(w, size.height))
    drawRect(Color(0xFFD5A875).copy(alpha = 0.62f), Offset(0f, size.height - w), Size(size.width, w))
    drawRect(Color(0xFFD5A875).copy(alpha = 0.62f), Offset(size.width - w, 0f), Size(w, size.height))
    if (bad) drawRect(Color(0xFFB3281E).copy(alpha = 0.42f), Offset(w, w), Size(size.width - 2 * w, size.height - 2 * w))
}

/** Một ô túi có vật phẩm, số lượng ở góc dưới. [empty] = chỉ hiện hình mờ gợi ý loại đồ. */
@Composable
private fun ItemCell(thing: Thing, describe: String, modifier: Modifier, count: Int = 1, bad: Boolean = false, empty: Boolean = false, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val tap = LocalTap.current
    BoxWithConstraints(
        modifier.cellFace(bad, down).clickable(source, null, role = Role.Button) { tap(); onClick() }.semantics { contentDescription = describe },
        contentAlignment = Alignment.Center,
    ) {
        ThingView(thing, maxWidth * 0.8f, alpha = if (empty) 0.22f else 1f)
        if (count > 1) Digits("$count", Type.Number, Color.White, Modifier.align(Alignment.BottomEnd).padding(end = 5.dp, bottom = 1.dp))
    }
}

/** Khung chung khi bấm vào một món: hình to, công dụng, rồi nút dùng. */
@Composable
private fun ThingSheet(model: AppModel, title: String, note: String?, thing: Thing, about: String, bad: Boolean = false, content: @Composable ColumnScope.() -> Unit) = SheetFrame(model, title, note) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(92.dp).cellFace(bad, false), contentAlignment = Alignment.Center) { ThingView(thing, 74.dp) }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Label("Công dụng", Type.Label, Ink.Gold)
            Txt(about, Type.Body, Ink.Text)
        }
    }
    content()
}

@Composable
fun UseItemSheet(model: AppModel, item: Item) {
    val s = model.game
    val n = s.item(item)
    ThingSheet(model, item.label, if (n > 0) "Đang có $n" else "Đã dùng hết", item.thing, item.use) {
        if (n == 0) {
            Txt(if (item == Item.MIEN_PHAT) "Chỉ có khi quay thẻ ngày hoàn hảo, tỉ lệ 6 trên 100." else "Có thêm khi lên cấp hoặc quay thẻ ngày hoàn hảo.", Type.Body, Ink.Gold)
            return@ThingSheet
        }
        when (item) {
            Item.HOAN -> UseKey { model.sheet = Sheet.Defer() }
            Item.THU_THACH -> UseKey { model.open(Page.ChallengePlay) }
            Item.MIEN_PHAT -> {
                val list = s.waitingPenalties
                Targets("Xóa thẻ phạt nào?", "Không có thẻ phạt nào để xóa.", list, { "${it.kind.short}${if (it.times > 1) " ×${it.times}" else ""}" }) { p ->
                    if (model.act { pardon(p.id) }.accepted) model.sheet = null
                }
            }
            Item.CHO_DOI -> Targets("Thêm 5 phút cho việc nào?", "Lúc này không có hạn nào để cộng giờ.", s.waitTargets(model.now), { it.second }) { t ->
                if (model.act { useWait(t.first) }.accepted) model.sheet = null
            }
            Item.GOI_Y -> {
                val session = s.studySession()?.takeIf { it.exercises.any { e -> e.hint1.isNotEmpty() } }
                val lesson = s.lastLesson?.takeIf { l -> l.date == model.today.toString() && l.exercises.any { !it.isRight() && it.hint1.isNotEmpty() } }
                if (session == null && lesson == null) Empty("Dùng trong buổi Toán hoặc lập trình, hoặc sau khi chấm, ở bài làm sai.")
                UseKey(session != null || lesson != null) { model.open(if (session != null) Page.Study else Page.LessonResult) }
            }
        }
    }
}

@Composable
private fun UseKey(enabled: Boolean = true, onClick: () -> Unit) = Key("Dùng", onClick, Modifier.fillMaxWidth(), Finish.GOLD, enabled = enabled)

/** Chọn nơi dùng thẻ rồi bấm Dùng. Chỉ có một chỗ thì chọn sẵn. */
@Composable
private fun <T> Targets(ask: String, none: String, list: List<T>, label: (T) -> String, onUse: (T) -> Unit) {
    var picked by remember(list.size) { mutableStateOf(if (list.size == 1) 0 else -1) }
    if (list.isEmpty()) Empty(none)
    else {
        Txt(ask, Type.Strong, Ink.Bright)
        Choices(list.indices.toList(), picked, { label(list[it]) }, { picked = it })
    }
    UseKey(picked in list.indices) { onUse(list[picked]) }
}

/** Một thẻ phạt trong túi. */
@Composable
fun UsePenaltySheet(model: AppModel, id: Int) {
    val s = model.game
    val p = s.penalty(id)
    if (p == null || !p.waiting) {
        LaunchedEffect(Unit) { model.sheet = null }
        return
    }
    val running = s.sessions.any { it.penaltyId == id }
    ThingSheet(
        model, "Thẻ phạt: ${p.kind.short}${if (p.times > 1) " ×${p.times}" else ""}", "Hạn ${p.dueText(model.today)}${if (p.debt) " · nợ, đã nhân đôi" else ""}", p.kind.thing,
        "${p.kind.text(p.times).replaceFirstChar(Char::uppercase)}. Làm xong thì thẻ biến mất, để quá hạn thì nhân đôi.", bad = true,
    ) {
        s.penaltyBlock(p, model.now)?.let { Txt(it, Type.Body, Ink.Gold) }
        Key(if (running) "Làm tiếp" else "Dùng", { model.open(Page.PenaltyWork(id)) }, Modifier.fillMaxWidth(), Finish.GOLD)
        if (s.item(Item.MIEN_PHAT) > 0) {
            ConfirmKey(
                "Xóa bằng Thẻ miễn phạt (còn ${s.item(Item.MIEN_PHAT)})", "Dùng 1 Thẻ miễn phạt để xóa thẻ này?",
                { model.act { pardon(id) }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.GREEN, Icon.SHIELD, compact = true,
            )
        }
    }
}

/** Một món trang bị: chỉ cộng chỉ số, không đổi luật. */
@Composable
fun GearSheet(model: AppModel, gear: Gear) {
    val on = model.game.worn == gear
    ThingSheet(model, gear.label, "Hạng ${gear.rank.letter}${if (on) " · đang mặc" else ""}", gear.thing, "${gear.about} ${gear.bonus.gainText}.") {
        Key(if (on) "Cởi ra" else "Mặc", { model.act { wear(if (on) null else gear) }; model.sheet = null }, Modifier.fillMaxWidth(), if (on) Finish.OAK else Finish.GOLD)
        Rank.entries.firstOrNull { it > model.game.rank && Gear.entries.any { g -> g.rank == it } }?.let { next ->
            Txt("Lên hạng ${next.letter}, từ cấp ${next.fromLevel}, sẽ mở ${Gear.entries.first { it.rank == next }.label}.", Type.Small, Ink.Soft)
        }
    }
}

@Composable
fun RewardSheet(model: AppModel) {
    val s = model.game
    SheetFrame(model, "Rương thưởng", if (s.rewardsWaiting > 0) "Còn ${s.rewardsWaiting} lượt chọn" else "Đã chọn hết") {
        Item.REWARDS.forEachIndexed { i, item ->
            if (i > 0) InkLine()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(62.dp).cellFace(false, false), contentAlignment = Alignment.Center) { ThingView(item.thing, 50.dp) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Txt("${item.label} (đang có ${s.item(item)})", Type.Strong, Ink.Bright)
                    Txt(item.use, Type.Small, Ink.Soft)
                }
                Spacer(Modifier.width(10.dp))
                Key("Nhận", {
                    model.act { chooseReward(item) }
                    if (model.game.rewardsWaiting == 0) model.sheet = null
                }, finish = Finish.GOLD, compact = true, enabled = s.rewardsWaiting > 0)
            }
        }
    }
}

/** Màn lên cấp: con dấu mang số cấp phóng ra từ nền tối, chạm để đóng. */
@Composable
fun LevelUpShow(model: AppModel, level: Int) {
    val grow = remember(level) { Animatable(if (model.device.calm) 1f else 0f) }
    val turn = remember(level) { Animatable(if (model.device.calm) 0f else -200f) }
    LaunchedEffect(level) {
        model.buzz(Buzz.STAMP)
        if (model.device.calm) return@LaunchedEffect
        coroutineScope {
            launch { grow.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 120f)) }
            launch { turn.animateTo(0f, tween(1300, easing = FastOutSlowInEasing)) }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind { drawRect(Color(0xFF120903).copy(alpha = 0.94f * grow.value.coerceIn(0f, 1f))) }
            .clickable(remember { MutableInteractionSource() }, null) { model.levelUp = null },
        contentAlignment = Alignment.Center,
    ) {
        val lying = maxWidth > maxHeight
        val size = minOf(230.dp, maxWidth * 0.66f, maxHeight * (if (lying) 0.62f else 0.38f))
        val medal: @Composable () -> Unit = {
            Box(Modifier.graphicsLayer { val k = grow.value.coerceAtLeast(0f); scaleX = k; scaleY = k; rotationY = turn.value; cameraDistance = 16f * density }) {
                LetterSeal("$level", Rank.ofLevel(level).dye, size)
            }
        }
        // Xoay ngang thì con dấu nằm bên trái, chữ và phím bên phải.
        if (lying) {
            Row(Modifier.padding(24.dp), Arrangement.spacedBy(48.dp), Alignment.CenterVertically) {
                medal()
                Column(horizontalAlignment = Alignment.CenterHorizontally) { LevelWords(model, level) }
            }
        } else {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                medal()
                Spacer(Modifier.height(26.dp))
                LevelWords(model, level)
            }
        }
    }
}

@Composable
private fun LevelWords(model: AppModel, level: Int) {
    val rank = Rank.ofLevel(level)
    val fresh = rank.fromLevel == level && level > 1
    Heading("Lên cấp $level", Type.Huge)
    Txt(if (fresh) "Cấp bậc mới: ${rank.letter}" else "Cấp bậc ${rank.letter}", Type.Lead, rank.dye.ink)
    if (fresh) Gear.entries.firstOrNull { it.rank == rank }?.let { Txt("Mở trang bị ${it.label}", Type.Body, Ink.Text) }
    Spacer(Modifier.height(22.dp))
    if (model.game.rewardsWaiting > 0) {
        Key("Mở rương thưởng", { model.levelUp = null; model.sheet = Sheet.Reward }, finish = Finish.GOLD, icon = Icon.GIFT)
        Spacer(Modifier.height(14.dp))
    }
    Txt("Chạm để tiếp tục", Type.Small, Ink.Soft)
}

@Composable
fun InfoLine(name: String, value: String, color: Color = Ink.Text) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(name, Type.Body, Ink.Soft, Modifier.weight(1f))
        Txt(value, Type.Strong, color, align = TextAlign.End)
    }
}
