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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
    TabFrame("Xếp hạng", "Mùa ${model.game.race.season}, từ ${LocalDate.parse(model.game.race.seasonStart).dayMonth()}") {
        Plate {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LetterSeal("${me.place}", placeDye(me.place), 78.dp)
                Spacer(Modifier.width(16.dp))
                Column(Modifier.weight(1f)) {
                    Heading("Hạng ${me.place}/${rows.size}", Type.Title)
                    Txt(
                        if (above == null) "Đang dẫn đầu." else "Còn ${(above.xp - me.xp).grouped()} XP nữa là đuổi kịp ${above.name}.",
                        Type.Body, Ink.Soft,
                    )
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            rows.forEach { row ->
                RaceLine(row, model.today) {
                    row.rival?.let { model.sheet = Sheet.RivalInfo(it.id) }
                    row.friend?.let { model.sheet = Sheet.FriendInfo(it.id) }
                }
            }
        }
        Key("Kết bạn", { model.sheet = Sheet.AddFriend }, Modifier.fillMaxWidth(), Finish.OAK, Icon.PLUS)
        Txt("Chạm vào một người để xem chi tiết.", Type.Small, Ink.Soft)
    }
}

private fun placeDye(place: Int): Dye = when (place) {
    1 -> Dye.COIN
    2 -> Dye.SILVER
    3 -> Dye.BRONZE
    else -> Dye.HIDE
}

@Composable
private fun RaceLine(row: RaceRow, today: LocalDate, onClick: () -> Unit) = CompositionLocalProvider(LocalInk provides PaperInks) {
    val face = if (row.me) Modifier.keyFace(Picture.KEY_GOLD, { 0f }) else Modifier.parchment()
    val soft = if (row.me) Color(0xFF4A2F0C) else Ink.Soft
    TapRow({ if (!row.me) onClick() }, face, describe = "Hạng ${row.place}, ${row.name}, ${row.xp} XP, cấp ${row.level}, hôm nay ${row.today}") {
        Row(Modifier.padding(start = 13.dp, end = 15.dp, top = 10.dp, bottom = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            LetterSeal("${row.place}", placeDye(row.place), 42.dp)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Txt(row.name, Type.Strong, Ink.Bright, maxLines = 1)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Txt("Cấp ${row.level} · ${row.rank.letter}", Type.Small, soft)
                    if (row.working != null) Glyph(if (row.working == true) Icon.BOOKOPEN else Icon.SLEEP, if (row.working == true) Ink.Ok else Ink.Faint, 16.dp)
                    row.friend?.let { Txt(it.freshness(today), Type.Small, Ink.Blue, maxLines = 1) }
                }
            }
            Spacer(Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Digits(row.xp.grouped(), Type.Number, Ink.Bright)
                Digits(row.today.signed(), Type.Tiny, if (row.today > 0) (if (row.me) Color(0xFF173F0E) else Ink.Ok) else if (row.today < 0) (if (row.me) Color(0xFF7A1208) else Ink.Red) else soft)
            }
        }
    }
}

/** "bạn · điểm hôm nay" hoặc "bạn · điểm ngày 20/12". */
fun Friend.freshness(today: LocalDate): String = LocalDate.parse(sent).let { if (it == today) "bạn, điểm hôm nay" else "bạn, điểm ngày ${it.dayMonth()}" }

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
            Tag("Cấp ${levelForXp(racer.xp)} · ${Rank.ofXp(racer.xp).letter}", Rank.ofXp(racer.xp).dye.ink)
            Tag(if (works) "đang cày" else "đang nghỉ", if (works) Ink.Ok else Ink.Soft)
        }
        Txt(rival.about, Type.Lead, Ink.Bright)
        Txt(rival.life, Type.Body)
        Pocket(Modifier.fillMaxWidth()) {
            Label(rival.traitName, Type.Label, Ink.Gold)
            Spacer(Modifier.height(3.dp))
            Txt(rival.traitText, Type.Body)
        }
        Label("Các ca gần đây", Type.Head, Ink.Bright)
        if (shifts.isEmpty()) Empty("Mùa giải mới bắt đầu, chưa có ca nào.")
        shifts.take(12).forEachIndexed { i, s ->
            if (i > 0) InkLine()
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.width(78.dp)) {
                    Label(s.result.points.signed(), Type.Head, if (s.result.points > 0) Ink.Ok else if (s.result.points < 0) Ink.Red else Ink.Soft)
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
