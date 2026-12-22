package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.LevelDial
import vn.hethong.app.ui.metal.LocalLight
import vn.hethong.app.ui.metal.LocalWorkshop
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.alloy
import vn.hethong.app.ui.metal.disc
import vn.hethong.app.ui.metal.glyph
import vn.hethong.app.ui.metal.ink
import vn.hethong.app.ui.metal.metalName
import vn.hethong.app.ui.metal.rememberPlace
import vn.hethong.app.ui.metal.roundShadow
import vn.hethong.app.ui.metal.track
import vn.hethong.core.Item
import vn.hethong.core.Rank
import vn.hethong.core.chooseReward
import vn.hethong.core.grouped
import vn.hethong.core.pardon
import vn.hethong.core.studySession
import vn.hethong.core.useWait
import vn.hethong.core.waitTargets
import vn.hethong.core.xpForLevel

val Item.icon: Icon
    get() = when (this) {
        Item.HOAN -> Icon.PAUSE
        Item.MIEN_PHAT -> Icon.SHIELD
        Item.THU_THACH -> Icon.BOLT
        Item.GOI_Y -> Icon.HINT
        Item.CHO_DOI -> Icon.CLOCK
    }

private val Item.alloy: Alloy
    get() = when (this) {
        Item.HOAN -> Alloy.SILVER
        Item.MIEN_PHAT -> Alloy.GOLD
        Item.THU_THACH -> Alloy.BRONZE
        Item.GOI_Y -> Alloy.STEEL
        Item.CHO_DOI -> Alloy.IRON
    }

/** Đồng tiền kim loại có biểu tượng dập nổi, đại diện cho một loại thẻ. */
@Composable
fun Coin(item: Item, size: Dp = 56.dp, dim: Boolean = false) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val place = rememberPlace()
    Canvas(Modifier.size(size).track(place)) {
        val r = this.size.minDimension / 2 - 2.dp.toPx()
        val alloy = if (dim) Alloy.GUN else item.alloy
        roundShadow(light, center, r, 4.dp.toPx())
        disc(shop, light, alloy, place.root, place.screen, center, r, r - 4.5.dp.toPx(), bevel = 1.dp.toPx(), teeth = 44)
        disc(shop, light, alloy, place.root, place.screen, center, r - 4.5.dp.toPx(), bevel = 1.8.dp.toPx(), gloss = 0.9f, ambient = 0.14f)
        val g = r * 1.02f
        val dark = !dim && (item == Item.MIEN_PHAT || item == Item.HOAN)
        glyph(item.icon, if (dim) Ink.Faint else if (dark) Color(0xFF15181C) else Color.White, Offset(center.x - g / 2, center.y - g / 2), g, sunk = !dark)
    }
}

@Composable
fun BagScreen(model: AppModel) {
    val s = model.game
    TabFrame {
        MetalText("KHO", Type.Huge, height = 1.5.dp)
        if (s.rewardsWaiting > 0) {
            Plate(title = "Thưởng lên cấp", note = "Chọn ${s.rewardsWaiting} thẻ", trailing = { Glyph(Icon.GIFT, Ink.Brass, 26.dp) }) {
                Key("Chọn thưởng", { model.sheet = Sheet.Reward }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.GIFT)
            }
        }
        Plate(title = "Vật phẩm") {
            Item.entries.sortedByDescending { s.item(it) > 0 }.forEachIndexed { i, item ->
                val n = s.item(item)
                if (i > 0) Groove()
                TapRow({ model.sheet = Sheet.UseItem(item) }, describe = "${item.label}, có $n") {
                    Row(Modifier.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        Coin(item, dim = n == 0)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Txt(item.label, Type.Strong, if (n > 0) Ink.Bright else Ink.Soft)
                            Txt(item.use, Type.Small, Ink.Soft)
                        }
                        Spacer(Modifier.width(10.dp))
                        CutText("×$n", Type.Title, if (n > 0) Ink.Bright else Ink.Faint)
                    }
                }
            }
        }
        if (s.zone != null || s.waitingPenalties.isNotEmpty()) PenaltyPlate(model)
        else Plate(title = "Phạt") { Empty("Không có thẻ phạt nào đang chờ.") }
        Plate(title = "Chỉ số và chuỗi ngày") {
            StatRow("Thể lực", s.stats.strength)
            Spacer(Modifier.height(8.dp))
            StatRow("Trí tuệ", s.stats.wisdom)
            Spacer(Modifier.height(8.dp))
            StatRow("Kỷ luật", s.stats.discipline)
            Spacer(Modifier.height(12.dp))
            Groove()
            InfoLine("Ngày hoàn hảo liên tiếp", "${s.perfectStreak}")
            Groove()
            InfoLine("Ngày có lỗi liên tiếp", "${s.faultStreak}", if (s.faultStreak > 0) Ink.Rust else Ink.Text)
            Groove()
            InfoLine("Bài đúng liên tiếp", "${s.rightStreak}")
            Groove()
            InfoLine("Danh hiệu", s.titles.groupingBy { it }.eachCount().entries.joinToString(", ") { (t, n) -> if (n > 1) "$t ×$n" else t }.ifEmpty { "chưa có" })
        }
        Plate(title = "Cấp bậc", note = "Cấp ${s.level}, còn ${(xpForLevel(s.level + 1) - s.xp).grouped()} XP lên cấp ${s.level + 1}") {
            Rank.entries.forEachIndexed { i, rank ->
                if (i > 0) Groove()
                val now = rank == s.rank
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    MetalText(rank.letter, Type.Title, Modifier.width(36.dp), rank.alloy)
                    Txt("${rank.metalName}, từ cấp ${rank.fromLevel}", Type.Body, if (now) Ink.Bright else Ink.Soft, Modifier.weight(1f))
                    if (now) Tag("đang ở", rank.ink)
                }
            }
        }
    }
}

@Composable
fun InfoLine(name: String, value: String, color: Color = Ink.Text) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(name, Type.Body, Ink.Soft, Modifier.weight(1f))
        Txt(value, Type.Strong, color, align = TextAlign.End)
    }
}

@Composable
fun UseItemSheet(model: AppModel, item: Item) {
    val s = model.game
    val n = s.item(item)
    SheetFrame(model, item.label, if (n > 0) "Đang có $n thẻ" else "Chưa có thẻ nào") {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Coin(item, 72.dp, dim = n == 0)
            Spacer(Modifier.width(16.dp))
            Txt(item.use, Type.Body, Ink.Text, Modifier.weight(1f))
        }
        if (n == 0) {
            Txt(if (item == Item.MIEN_PHAT) "Chỉ có khi quay thẻ ngày hoàn hảo, tỉ lệ 6 trên 100." else "Có thêm khi lên cấp hoặc quay thẻ ngày hoàn hảo.", Type.Body, Ink.Brass)
            return@SheetFrame
        }
        when (item) {
            Item.HOAN -> Key("Chọn việc để hoãn", { model.sheet = Sheet.Defer() }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.PAUSE)
            Item.MIEN_PHAT -> {
                val list = s.waitingPenalties
                if (list.isEmpty()) Empty("Không có thẻ phạt nào để xóa.")
                list.forEach { p ->
                    ConfirmKey(
                        "Xóa thẻ ${p.card}: ${p.kind.short}${if (p.times > 1) " ×${p.times}" else ""}", "Dùng 1 Thẻ miễn phạt cho thẻ này?",
                        { model.act { pardon(p.id) }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.STEEL,
                    )
                }
            }
            Item.THU_THACH -> Key("Mở thử thách", { model.open(Page.ChallengePlay) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.BOLT)
            Item.GOI_Y -> {
                val session = s.studySession()?.takeIf { it.exercises.any { e -> e.hint1.isNotEmpty() } }
                val lesson = s.lastLesson?.takeIf { l -> l.date == model.today.toString() && l.exercises.any { !it.isRight() && it.hint1.isNotEmpty() } }
                when {
                    session != null -> Key("Mở buổi học để chọn bài", { model.open(Page.Study) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.HINT)
                    lesson != null -> Key("Mở kết quả buổi học", { model.open(Page.LessonResult) }, Modifier.fillMaxWidth(), Finish.BRASS, Icon.HINT)
                    else -> Empty("Dùng trong buổi Toán hoặc lập trình, hoặc sau khi chấm, ở bài làm sai.")
                }
            }
            Item.CHO_DOI -> {
                val list = s.waitTargets(model.now)
                if (list.isEmpty()) Empty("Lúc này không có hạn nào để cộng giờ.")
                list.forEach { (target, name) ->
                    Key(name, { val r = model.act { useWait(target) }; if (r.accepted) model.sheet = null }, Modifier.fillMaxWidth(), Finish.STEEL, compact = true)
                }
            }
        }
    }
}

@Composable
fun RewardSheet(model: AppModel) {
    val s = model.game
    SheetFrame(model, "Thưởng lên cấp", if (s.rewardsWaiting > 0) "Còn ${s.rewardsWaiting} lượt chọn" else "Đã chọn hết") {
        Item.REWARDS.forEachIndexed { i, item ->
            if (i > 0) Groove()
            Row(verticalAlignment = Alignment.CenterVertically) {
                Coin(item, 60.dp)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Txt("${item.label} (đang có ${s.item(item)})", Type.Strong, Ink.Bright)
                    Txt(item.use, Type.Small, Ink.Soft)
                }
                Spacer(Modifier.width(10.dp))
                Key("Nhận", {
                    model.act { chooseReward(item) }
                    if (model.game.rewardsWaiting == 0) model.sheet = null
                }, finish = Finish.BRASS, compact = true, enabled = s.rewardsWaiting > 0)
            }
        }
    }
}

/** Màn lên cấp: đĩa thép phóng ra từ nền tối, chạm để đóng. */
@Composable
fun LevelUpShow(model: AppModel, level: Int) {
    val s = model.game
    val grow = remember(level) { Animatable(if (model.device.calm) 1f else 0f) }
    val turn = remember(level) { Animatable(if (model.device.calm) 0f else -200f) }
    val light = LocalLight.current
    LaunchedEffect(level) {
        model.buzz(Buzz.STAMP)
        if (model.device.calm) return@LaunchedEffect
        coroutineScope {
            launch { grow.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 120f)) }
            launch { turn.animateTo(0f, tween(1300, easing = FastOutSlowInEasing)) }
            launch { Animatable(1.1f).animateTo(0f, tween(1500, easing = FastOutSlowInEasing)) { light.sweep = value } }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = 0.95f * grow.value.coerceIn(0f, 1f))) }
            .clickable(remember { MutableInteractionSource() }, null) { model.levelUp = null },
        contentAlignment = Alignment.Center,
    ) {
        val lying = maxWidth > maxHeight
        val size = minOf(256.dp, maxWidth * 0.74f, maxHeight * (if (lying) 0.7f else 0.42f))
        val dial: @Composable () -> Unit = {
            Box(Modifier.graphicsLayer { val k = grow.value.coerceAtLeast(0f); scaleX = k; scaleY = k; rotationY = turn.value; cameraDistance = 16f * density }) {
                LevelDial(level, Rank.ofLevel(level), s.xp, size = size)
            }
        }
        // Xoay ngang thì đĩa nằm bên trái, chữ và phím bên phải.
        if (lying) {
            Row(Modifier.padding(24.dp), Arrangement.spacedBy(48.dp), Alignment.CenterVertically) {
                dial()
                Column(horizontalAlignment = Alignment.CenterHorizontally) { LevelWords(model, level) }
            }
        } else {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                dial()
                Spacer(Modifier.height(30.dp))
                LevelWords(model, level)
            }
        }
    }
}

@Composable
private fun LevelWords(model: AppModel, level: Int) {
    val rank = Rank.ofLevel(level)
    MetalText("LÊN CẤP $level", Type.Huge, alloy = Alloy.LETTER, height = 1.6.dp)
    Txt(if (rank.fromLevel == level && level > 1) "Cấp bậc mới: ${rank.letter}, ${rank.metalName}" else "Cấp bậc ${rank.letter}", Type.Lead, rank.ink)
    Spacer(Modifier.height(22.dp))
    if (model.game.rewardsWaiting > 0) {
        Key("Chọn thưởng", { model.levelUp = null; model.sheet = Sheet.Reward }, finish = Finish.BRASS, icon = Icon.GIFT)
        Spacer(Modifier.height(14.dp))
    }
    Txt("Chạm để tiếp tục", Type.Small, Ink.Soft)
}
