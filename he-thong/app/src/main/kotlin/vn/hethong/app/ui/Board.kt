package vn.hethong.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.LocalLight
import vn.hethong.app.ui.metal.LocalWorkshop
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.disc
import vn.hethong.app.ui.metal.emboss
import vn.hethong.app.ui.metal.engrave
import vn.hethong.app.ui.metal.ink
import vn.hethong.app.ui.metal.rememberPlace
import vn.hethong.app.ui.metal.roundShadow
import vn.hethong.app.ui.metal.steel
import vn.hethong.app.ui.metal.track
import vn.hethong.core.RaceRow
import vn.hethong.core.dayMonth
import vn.hethong.core.grouped
import vn.hethong.core.latestShiftText
import vn.hethong.core.levelForXp
import vn.hethong.core.localClock
import vn.hethong.core.Rank
import vn.hethong.core.recordOrPreview
import vn.hethong.core.refreshRace
import vn.hethong.core.rival
import vn.hethong.core.rows
import vn.hethong.core.shiftRange
import vn.hethong.core.shiftsOf
import vn.hethong.core.signed

/** Các dòng bảng xếp hạng theo điểm hiện tại. */
fun AppModel.raceRows(): List<RaceRow> {
    val rec = game.recordOrPreview(today)
    return game.race.rows(now, game.xp, rec.xpGained - rec.xpLost, game.playerName)
}

@Composable
fun BoardScreen(model: AppModel) {
    // Mở bảng là một trong ba lúc Hệ thống tính điểm cho người chơi ảo.
    LaunchedEffect(Unit) { model.change { refreshRace() } }
    val rows = model.raceRows()
    val me = rows.first { it.rival == null }
    val above = rows.lastOrNull { it.xp > me.xp }
    TabFrame {
        Column {
            MetalText("XẾP HẠNG", Type.Huge, height = 1.5.dp)
            Txt("Mùa ${model.game.race.season}, từ ${LocalDate.parse(model.game.race.seasonStart).dayMonth()}. Tính theo ca 3 giờ, giờ Việt Nam.", Type.Small, Ink.Soft)
        }
        Plate {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Medal(me.place, 74.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    CutText("Hạng ${me.place}/9", Type.Title, Ink.Bright)
                    Txt(
                        if (above == null) "Đang dẫn đầu." else "Còn ${(above.xp - me.xp).grouped()} XP nữa là đuổi kịp ${above.name}.",
                        Type.Body, Ink.Soft,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { rows.forEach { row -> RaceLine(row) { row.rival?.let { model.sheet = Sheet.RivalInfo(it.id) } } } }
        model.game.race.latestShiftText()?.let { text ->
            Plate(title = "Ca gần nhất", note = text.substringBefore(')').substringAfter('(')) {
                Txt(text.substringAfter(": ").replaceFirstChar(Char::uppercase), Type.Body)
            }
        }
        Txt("Chạm vào một người để xem lý lịch và vì sao họ tăng hay giảm điểm.", Type.Small, Ink.Soft)
    }
}

private fun placeAlloy(place: Int): Alloy = when (place) {
    1 -> Alloy.GOLD
    2 -> Alloy.SILVER
    3 -> Alloy.BRONZE
    else -> Alloy.IRON
}

/** Huy hiệu hạng bằng kim loại. */
@OptIn(ExperimentalTextApi::class)
@Composable
fun Medal(place: Int, size: Dp = 44.dp) {
    val shop = LocalWorkshop.current
    val light = LocalLight.current
    val spot = rememberPlace()
    val measurer = rememberTextMeasurer()
    Canvas(Modifier.size(size).track(spot)) {
        val r = this.size.minDimension / 2 - 2.dp.toPx()
        val alloy = placeAlloy(place)
        roundShadow(light, center, r, 3.5.dp.toPx())
        disc(shop, light, alloy, spot.root, spot.screen, center, r, r * 0.84f, bevel = 1.dp.toPx(), teeth = if (place <= 3) 40 else 0)
        disc(shop, light, alloy, spot.root, spot.screen, center, r * 0.84f, bevel = 1.8.dp.toPx(), gloss = 0.9f, ambient = 0.14f)
        val px = r * 1.02f / density / fontScale
        val t = measurer.measure(AnnotatedString("$place"), Type.Title.copy(fontSize = px.sp, lineHeight = px.sp))
        val at = Offset(center.x - t.size.width / 2f, center.y + r * 0.36f - t.firstBaseline)
        if (place <= 3) engrave(light, t, at, Color(0xFF14120C), 0.8.dp) else emboss(shop, light, t, at, spot.root, spot.screen, height = 0.9.dp, ambient = 0.5f)
    }
}

@Composable
private fun RaceLine(row: RaceRow, onClick: () -> Unit) {
    val me = row.rival == null
    val cut = if (me) Cut.Plate.copy(alloy = Alloy.BRASS_KEY, radius = 14.dp, bevel = 2.4.dp) else Cut.Plate.copy(radius = 14.dp, bevel = 1.6.dp, depth = 3.dp, shadow = 0.7f)
    TapRow({ if (!me) onClick() }, Modifier.steel(cut), describe = "Hạng ${row.place}, ${row.name}, ${row.xp} XP, cấp ${row.level}, hôm nay ${row.today}") {
        Row(Modifier.padding(horizontal = 11.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
            Medal(row.place, 40.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(row.name, Type.Strong, if (me) Color(0xFFFFF1D2) else Ink.Bright, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt("Cấp ${row.level} · ${row.rank.letter}", Type.Small, if (me) Color(0xFFE8D5A8) else Ink.Soft)
                    if (row.working != null) Glyph(if (row.working == true) Icon.BOOKOPEN else Icon.SLEEP, if (row.working == true) Ink.Ok else Ink.Faint, 15.dp)
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                CutText(row.xp.grouped(), Type.Head, if (me) Color(0xFFFFF1D2) else Ink.Bright)
                CutText(row.today.signed(), Type.Tiny, if (row.today > 0) Ink.Ok else if (row.today < 0) Ink.Rust else if (me) Color(0xFFE8D5A8) else Ink.Faint)
            }
        }
    }
}

@Composable
fun RivalSheet(model: AppModel, id: Int) {
    val race = model.game.race
    val rival = rival(id)
    val racer = race.racer(id)
    val shifts = race.shiftsOf(id)
    val works = rival.works(model.today, model.now.finishedShifts + 1)
    SheetFrame(model, rival.name, "${rival.city}, ${rival.country} · bên đó ${rival.localClock(model.now)}") {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Tag("${racer.xp.grouped()} XP", Ink.Bright)
            Tag("Cấp ${levelForXp(racer.xp)} · ${Rank.ofXp(racer.xp).letter}", Rank.ofXp(racer.xp).ink)
            Tag(if (works) "đang cày" else "đang nghỉ", if (works) Ink.Ok else Ink.Soft)
        }
        Txt(rival.about, Type.Lead, Ink.Bright)
        Txt(rival.life, Type.Body)
        Pocket(Modifier.fillMaxWidth()) {
            CutText(rival.traitName, Type.Label, Ink.Brass)
            Spacer(Modifier.height(3.dp))
            Txt(rival.traitText, Type.Body)
        }
        CutText("Các ca gần đây", Type.Head, Ink.Bright)
        if (shifts.isEmpty()) Empty("Mùa giải mới bắt đầu, chưa có ca nào.")
        shifts.take(12).forEachIndexed { i, s ->
            if (i > 0) Groove()
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.width(78.dp)) {
                    CutText(s.result.points.signed(), Type.Head, if (s.result.points > 0) Ink.Ok else if (s.result.points < 0) Ink.Rust else Ink.Soft)
                    Txt(shiftRange(s.shift), Type.Small, Ink.Soft)
                    if (s.date != model.today) Txt(s.date.dayMonth(), Type.Small, Ink.Soft)
                }
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Txt("${s.result.move.label} · ${s.localHours} giờ ${rival.city}", Type.Small, Ink.Soft)
                    Txt(s.story, Type.Body)
                }
            }
        }
    }
}
