package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Các dòng bảng xếp hạng theo điểm hiện tại: người chơi ảo, bạn bè và mình. */
fun AppModel.raceRows(): List<RaceRow> {
    val rec = game.recordOrPreview(today)
    return game.race.rows(now, game.xp, rec.xpGained - rec.xpLost, game.playerName, game.friends)
}

@Composable
fun BoardScreen(model: AppModel) {
    // Mở bảng là một trong ba lúc Hệ thống tính điểm cho người chơi ảo.
    LaunchedEffect(Unit) { model.change { refreshRace() } }
    val rows = model.raceRows()
    val me = rows.first { it.me }
    val above = rows.lastOrNull { it.xp > me.xp }
    val race = model.game.race
    TabFrame("Bảng xếp hạng") {
        HangingBoard("Mùa ${race.season} · từ ${LocalDate.parse(race.seasonStart).dayMonth()}") {
            rows.forEachIndexed { i, row ->
                NamePlate(row, i, model.device.calm, model.today) {
                    model.open(Page.Profile(row.rival?.code ?: row.friend?.id))
                }
            }
            CompositionLocalProvider(LocalInk provides PaperInks) {
                Txt(
                    "Bạn đang hạng ${me.place}/${rows.size}. " + if (above == null) "Đang dẫn đầu." else "Còn ${(above.xp - me.xp).grouped()} XP nữa là đuổi kịp ${above.name}.",
                    Type.Body, Ink.Text, Modifier.padding(top = 5.dp).fillMaxWidth().parchment().padding(horizontal = 16.dp, vertical = 13.dp),
                )
            }
        }
    }
}

/**
 * Biển tên của một người: hạng càng cao thì biển càng cao và càng quý. Mở bảng ra thì tên được khắc dần lên biển,
 * rồi một vệt sáng lướt qua biển vàng, bạc, đồng.
 */
@Composable
private fun NamePlate(row: RaceRow, order: Int, calm: Boolean, today: LocalDate, onClick: () -> Unit) = CompositionLocalProvider(LocalInk provides Metal.of(row.place).inks) {
    val metal = Metal.of(row.place)
    // Màn hẹp hoặc chữ phóng to: tên nhỏ lại một chút, điểm xuống hàng dưới nhường chỗ cho tên.
    val tight = LocalTight.current
    val (tall, letters) = when (row.place) {
        1 -> 92.dp to if (tight) 25 else 32
        2 -> 80.dp to if (tight) 24 else 28
        3 -> 70.dp to if (tight) 23 else 26
        else -> 58.dp to if (tight) 20 else 22
    }
    val name = Type.Title.copy(fontSize = letters.sp, lineHeight = (letters + 4).sp)
    val run = remember { Animatable(if (calm) 1f else 0f) }
    LaunchedEffect(Unit) { run.animateTo(1f, tween(1100, 100 + order * 70, LinearEasing)) }
    val carve = { run.value / 0.62f }
    val source = remember { MutableInteractionSource() }
    val down by source.collectIsPressedAsState()
    val press = animateFloatAsState(if (down) 1f else 0f, tween(if (down) 40 else 170))
    val tap = LocalTap.current
    val points = @Composable {
        Digits(row.xp.grouped(), Type.Number.copy(fontSize = if (row.place <= 3) 22.sp else 19.sp), Ink.Bright)
        Digits(row.today.signed(), Type.Tiny, if (row.today > 0) Ink.Ok else if (row.today < 0) Ink.Red else Ink.Soft)
    }
    Row(
        // Mỗi biển một lớp vẽ riêng: lúc khắc tên chỉ vẽ lại biển đó, máy yếu cũng không giật.
        Modifier.fillMaxWidth().heightIn(min = tall).graphicsLayer {}.then(if (row.me) Modifier.halo() else Modifier).nameplate(metal, { press.value }) { (run.value - 0.6f) / 0.4f }
            .clickable(source, null, role = Role.Button) { tap(); onClick() }
            .semantics { contentDescription = "Hạng ${row.place}, ${row.name}, ${row.xp} XP, cấp ${row.level}, hôm nay ${row.today}" }
            .padding(start = 17.dp, end = 18.dp, top = 7.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.width(if (row.place > 9) 34.dp else 29.dp)) { CapFont(1.2f) { Carved("${row.place}", name.copy(fontSize = name.fontSize * 1.2f, lineHeight = name.lineHeight * 1.2f), metal, done = carve) } }
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (row.me) SealMark(Dye.RED, Icon.USER, 24.dp)
                CapFont(1.35f) { Carved(row.name, name, metal, done = carve) }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Txt("Cấp ${row.level} · ${row.rank.letter}" + row.friend?.oldness(today).orEmpty(), Type.SmallStrong, Ink.Soft, Modifier.weight(1f), maxLines = if (tight) 2 else 1)
                if (tight) CapFont(1.2f) { points() }
            }
        }
        if (!tight) CapFont(1.35f) { Column(Modifier.padding(start = 8.dp), horizontalAlignment = Alignment.End) { points() } }
    }
}

/** " · điểm ngày 20/12" khi điểm của bạn không phải điểm hôm nay. */
private fun Friend.oldness(today: LocalDate): String = LocalDate.parse(sent).let { if (it == today) "" else " · điểm ngày ${it.dayMonth()}" }
