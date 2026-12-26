package vn.hethong.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Ngày đang chờ tổng kết: ngày cũ bị quên, hoặc hôm nay. */
private fun GameState.nightDate(phase: Phase, now: Moment): LocalDate = (phase as? Phase.CatchUp)?.date ?: now.date

@Composable
fun NightPage(model: AppModel) {
    val s = model.game
    val date = remember { s.nightDate(model.phase, model.now) }
    val block = s.nightBlock(date, model.now)
    val number = s.dayNumber(date)
    if (block != null) {
        PageFrame("Tổng kết", { model.back() }) { Txt(block, Type.Lead, Ink.Text) }
        return
    }
    val ask = s.nightQuestions(date)
    val rec = s.recordOrPreview(date)
    val hide = s.options.hideKcal
    val ate = remember { mutableStateMapOf<Meal, Int>() }
    var studied by remember { mutableStateOf<Boolean?>(null) }
    val answered = ask.meals.all { it in ate } && (!ask.study || studied != null)
    val answers = NightAnswers(
        meals = ask.meals.filter { it in ate }.associateWith { m ->
            val share = ate.getValue(m)
            MealAnswer(share > 0, rec.mealTarget(m) * share / 100, if (share >= 100) "ăn đủ suất" else if (share > 0) "ăn được ít" else "")
        },
        studied = studied,
    )
    val preview = if (answered) remember(answers.meals.toString(), studied, s, model.now) { s.previewNight(date, answers, model.now) } else null
    val late = date != model.today

    PageFrame(
        "Tổng kết Ngày $number", { model.back() }, note = "${date.weekdayText()} ${date.dayMonth()}" + if (late) " · tổng kết bù" else "",
        bottom = {
            val zone = preview?.zoneOpened.orEmpty()
            ConfirmKey(
                if (!answered) "Trả lời câu hỏi ở trên" else "Chốt Ngày $number",
                if (zone.isNotEmpty()) "Chốt lúc này là mở Vùng trừng phạt vì ${zone.joinToString(", ")}." else null,
                {
                    model.act(quiet = true) { closeDay(date, answers) }
                    val report = model.game.lastReport
                    if (report != null && report.date == date.toString()) {
                        model.close(Page.Night)
                        model.open(Page.Report(report, fresh = true))
                    }
                },
                Modifier.fillMaxWidth(), if (zone.isNotEmpty()) Finish.RED else Finish.GOLD, Icon.MOON, enabled = answered,
            )
        },
    ) {
        val todo = if (late) emptyList() else s.missions(date).filter { it.required && it.mark == Mark.TODO && it.id != MissionId.CUOI_NGAY && it.id != MissionId.DU_CALO && s.inTime(it, model.now) }
        if (todo.isNotEmpty()) {
            Plate(title = "Còn làm kịp trước 23:59", note = "Làm xong rồi chốt thì không tính lỗi.") {
                todo.forEach { m ->
                    InkLine()
                    Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tick(m.mark)
                        Spacer(Modifier.width(12.dp))
                        val train = m.id == MissionId.VAN_DONG && s.workouts(date).isNotEmpty()
                        Txt(if (train) "${m.title}, tập trước ${clockText(Rules.PHYSICAL_LATEST)}" else m.title, Type.Strong, Ink.Bright, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Key("Quay lại làm tiếp", { model.show(Tab.QUESTS) }, Modifier.fillMaxWidth(), compact = true)
            }
        }
        ask.meals.forEach { m ->
            Plate(title = "${m.label} chưa ghi", note = "Có ăn thì chỉ tính 1 lỗi quên ghi. Không ăn là lỗi nặng.") {
                Choices(listOf(100, 50, 0), ate[m], { if (it == 100) "Có, đủ suất" else if (it == 50) "Có, ăn ít" else "Không ăn" }, { ate[m] = it })
            }
        }
        if (ask.study) {
            Plate(title = "Học chính chưa ghi", note = "Có học thì chỉ tính 1 lỗi. Cả ngày không học là lỗi nặng.") {
                Choices(listOf(true, false), studied, { if (it) "Có học" else "Không học" }, { studied = it })
            }
        }
        if (preview != null) PreviewPlate(preview, hide)
    }
}

@Composable
private fun PreviewPlate(r: NightReport, hide: Boolean) {
    if (r.zoneOpened.isNotEmpty()) Notice(Icon.LOCK, "Chốt lúc này là mở Vùng trừng phạt", "Vì ${r.zoneOpened.joinToString(", ")}. Làm bù việc còn thiếu trước 23:59 thì tránh được.", Tone.BAD)
    Plate(title = "Kết quả nếu chốt lúc này", trailing = { Tag("${r.done}/${r.total} việc", if (r.faults.isEmpty()) Ink.Ok else Ink.Text) }) {
        if (!hide && r.kcalTarget > 0) Txt("Calo ${r.eaten.grouped()}/${r.kcalTarget.grouped()}, đủ khi từ ${(r.kcalTarget * 8 / 10).grouped()}", Type.Body)
        if (r.faults.isEmpty()) {
            Txt(if (r.perfect) "0 lỗi. Ngày hoàn hảo: +${Rules.XP_PERFECT} XP, Kỷ luật +1, quay 1 thẻ." else "0 lỗi", Type.Strong, Ink.Ok)
        } else {
            Txt("${r.faults.size} lỗi", Type.Strong, Ink.Red)
            r.faults.forEach { Txt("· ${it.text}", Type.Body) }
            val cards = r.cards.size
            if (cards > 0) Txt("Rút $cards hình phạt cho ngày mai.", Type.Body, Ink.Gold)
        }
    }
}

// ---------------------------------------------------------------------------
// Kết quả
// ---------------------------------------------------------------------------

/** Chạy một số từ [from] đến [to], bắt đầu sau [wait] mili giây. */
@Composable
private fun rolling(from: Int, to: Int, run: Boolean, wait: Long): Int {
    val v = remember { Animatable(if (run) from.toFloat() else to.toFloat()) }
    LaunchedEffect(Unit) {
        if (run) {
            delay(wait)
            v.animateTo(to.toFloat(), tween(1100, easing = FastOutSlowInEasing))
        }
    }
    return v.value.roundToInt()
}

@Composable
fun ReportPage(model: AppModel, r: NightReport, fresh: Boolean) {
    val date = LocalDate.parse(r.date)
    val run = fresh && !model.device.calm
    val done = { if (fresh) model.show(Tab.HOME) else model.back() }
    PageFrame(
        "Ngày ${r.dayNumber}", done, note = "${date.weekdayText()} ${date.dayMonth()} · chốt ${clockText(r.closedAt)}",
        bottom = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Key("Chia sẻ", { model.device.share("Tổng kết Ngày ${r.dayNumber}", model.game.nightText(r)) }, Modifier.weight(1f), icon = Icon.SHARE, compact = true)
                Key("Xong", done, Modifier.weight(1f), Finish.GOLD, compact = true)
            }
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                r.perfect -> BigSeal(Dye.COIN, Icon.STAR, run) { model.buzz(Buzz.STAMP) }
                r.faults.isEmpty() -> BigSeal(Dye.GREEN, Icon.CHECK, run) { model.buzz(Buzz.STAMP) }
                else -> BigSeal(Dye.RED, Icon.CROSS, run) { model.buzz(Buzz.WARN) }
            }
            Spacer(Modifier.height(12.dp))
            Heading(if (r.perfect) "Ngày hoàn hảo" else if (r.faults.isEmpty()) "Không lỗi" else "${r.faults.size} lỗi", Type.Large)
            val sub = when {
                r.faults.isNotEmpty() -> r.faults.joinToString(", ") { it.text }
                r.perfectStreak > 1 -> "${r.perfectStreak} ngày hoàn hảo liên tiếp"
                else -> "${r.done}/${r.total} việc"
            }
            Txt(sub, Type.Body, if (r.faults.isNotEmpty()) Ink.Red else Ink.Soft, align = TextAlign.Center)
        }
        XpPlate(r, run)
        if (r.roll != null) RollPlate(model, r, run)
        if (r.cards.isNotEmpty()) CardsPlate(model, r, run)
        r.pardoned?.let { Notice(Icon.SHIELD, "Giảm án", "Xóa hình phạt nợ số $it nhờ ngày hoàn hảo.", Tone.OK) }
        if (r.zoneOpened.isNotEmpty()) Notice(Icon.LOCK, "Mở Vùng trừng phạt", "Vì ${r.zoneOpened.joinToString(", ")}. Làm xong mọi hình phạt và 30 phút học bù mới được giải trí.", Tone.BAD)
        r.health?.let { Notice(Icon.SICK, "Sức khỏe", it, Tone.BAD) }
        if (r.underfed) Notice(Icon.MEAL, "Hôm nay thiếu năng lượng", "Ăn thêm 1 bữa nhẹ trước khi ngủ. Không phải phạt.")
        r.week?.let { WeekPlate(it) }
        Plate(title = "Các việc", trailing = { Tag("${r.done}/${r.total}", Ink.Text) }) {
            r.lines.forEachIndexed { i, line ->
                if (i > 0) InkLine()
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Tick(line.mark)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Txt(if (line.id == MissionId.CUOI_NGAY) line.id.label else line.title, Type.Strong, Ink.Text)
                        if (line.detail.isNotEmpty()) Txt(line.detail, Type.Small, Ink.Soft)
                    }
                }
            }
        }
    }
}

@Composable
private fun XpPlate(r: NightReport, run: Boolean) {
    val xp = rolling(r.xpBefore, r.xpAfter, run, 700)
    val level = levelForXp(xp)
    val from = xpForLevel(level)
    val to = xpForLevel(level + 1)
    Plate {
        Row(verticalAlignment = Alignment.Bottom) {
            Digits(xp.grouped(), Type.Huge)
            Spacer(Modifier.width(10.dp))
            Label("XP", Type.Number, Ink.Soft, Modifier.padding(bottom = 7.dp).weight(1f))
            Label((r.xpAfter - r.xpBefore).signed(), Type.Title, if (r.xpAfter >= r.xpBefore) Ink.Ok else Ink.Red, Modifier.padding(bottom = 5.dp))
        }
        Spacer(Modifier.height(8.dp))
        ProgressRail((xp - from).toFloat() / (to - from), dye = Rank.ofLevel(level).dye)
        Spacer(Modifier.height(6.dp))
        Row {
            Txt("Cấp $level, còn ${(to - xp).grouped()} XP lên cấp ${level + 1}", Type.Small, Ink.Soft, Modifier.weight(1f))
            Txt("hạng ${r.place}/${r.players}", Type.Small, Ink.Soft)
        }
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
            GainSlot("Thể lực", r.gained.strength, r.statsAfter.strength, Modifier.weight(1f))
            GainSlot("Trí tuệ", r.gained.wisdom, r.statsAfter.wisdom, Modifier.weight(1f))
            GainSlot("Kỷ luật", r.gained.discipline, r.statsAfter.discipline, Modifier.weight(1f))
        }
    }
}

@Composable
private fun GainSlot(name: String, gain: Int, total: Int, modifier: Modifier) {
    Column(modifier.slip().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Label(name, Type.Tiny, Ink.Soft)
        Label("$total", Type.Title, Ink.Bright)
        Label(if (gain == 0) "–" else gain.signed(), Type.Tiny, if (gain > 0) Ink.Ok else Ink.Faint)
    }
}

@Composable
private fun RollPlate(model: AppModel, r: NightReport, run: Boolean) {
    var stopped by remember { mutableStateOf(!run) }
    val roll = r.roll ?: return
    Plate(title = "Quay thẻ ngày hoàn hảo") {
        Middle {
            Drums(listOf(roll / 10, roll % 10), run) {
                stopped = true
                model.buzz(Buzz.STAMP)
            }
        }
        Spacer(Modifier.height(14.dp))
        Middle(Modifier.heightIn(min = 52.dp)) {
            if (stopped) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Heading(r.rollItem?.label ?: "Ô trống", Type.Title, dye = if (r.rollItem != null) Dye.GOLD else null)
                    Txt(r.rollItem?.let { "${it.rarityText()} · ${it.use}" } ?: "Lần này không có thẻ. Ngày hoàn hảo sau quay tiếp.", Type.Small, Ink.Soft, align = TextAlign.Center)
                }
            } else {
                Txt("đang quay...", Type.Body, Ink.Faint)
            }
        }
    }
}

@Composable
private fun CardsPlate(model: AppModel, r: NightReport, run: Boolean) {
    var open by remember { mutableIntStateOf(if (run) 0 else r.cards.size) }
    LaunchedEffect(Unit) {
        if (!run) return@LaunchedEffect
        delay(1600)
        while (open < r.cards.size) {
            open++
            model.buzz(Buzz.TICK)
            delay(620)
        }
    }
    val due = r.cardsDue?.let { LocalDate.parse(it).dayMonth() }
    Plate(title = "Rút ${r.cards.size} hình phạt", note = "Theo phút ${r.drawMinute?.toString()?.padStart(2, '0')} lúc chốt" + if (due != null) ", hạn 23:59 ngày $due" else "") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            r.cards.forEachIndexed { i, card ->
                FlipCard(i < open, Modifier.fillMaxWidth(), back = { CardBack() }) { CardFront(card) }
            }
        }
        if (r.overCapCount > 0) {
            Spacer(Modifier.height(10.dp))
            Txt("Trần mỗi ngày đã đủ: ${r.overCapCount} hình phạt đổi thành −${r.overCapCount * -Rules.XP_OVER_CAP} XP.", Type.Small, Ink.Soft)
        }
    }
}

@Composable
private fun CardBack() {
    Box(Modifier.fillMaxWidth().height(88.dp).keyFace(Picture.KEY_DARK, { 0f }), contentAlignment = Alignment.Center) {
        Glyph(Icon.CARD, Color(0xFFB99A6B), 30.dp)
    }
}

@Composable
private fun CardFront(card: DrawnCard) = CompositionLocalProvider(LocalInk provides WoodInks) {
    val kind = PenaltyCard.of(card.number)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 88.dp).keyFace(if (card.overCap) Picture.KEY_DARK else Picture.KEY_RED, { 0f }).padding(horizontal = 16.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        ThingView(kind.thing, 56.dp)
        Column(Modifier.weight(1f)) {
            Label("Số ${card.number}: ${kind.short}", Type.Head, Ink.Bright, maxLines = 2)
            Txt(if (card.overCap) "Vượt trần, đổi thành ${Rules.XP_OVER_CAP.signed()} XP" else kind.text(1).replaceFirstChar(Char::uppercase), Type.Small, Ink.Text)
        }
    }
}

@Composable
fun WeekPlate(w: WeekReport) {
    Plate(title = "Báo cáo tuần", note = "${LocalDate.parse(w.from).dayMonth()}–${LocalDate.parse(w.to).dayMonth()}") {
        listOfNotNull(
            "Cân nặng" to (w.weight?.let { "${it.kgText()} kg" + (w.weightChange?.let { c -> " (${c.kgSigned()})" } ?: "") } ?: "chưa cân"),
            "Mức ăn tuần sau" to "${w.nextKcal.grouped()} calo, ${w.kcalAdjust.text}",
            "Ngày hoàn hảo" to "${w.perfectDays}",
            "Lỗi" to "${w.faults}",
            "XP cả tuần" to w.xp.signed(),
            "Làm tốt nhất" to w.best,
            "Cần sửa" to w.fix,
            "Hạng" to "${w.placeStart} → ${w.placeEnd}",
        ).forEachIndexed { i, (name, value) ->
            if (i > 0) InkLine()
            Row(Modifier.padding(vertical = 7.dp)) {
                Txt(name, Type.Body, Ink.Soft, Modifier.width(128.dp))
                Txt(value, Type.Strong, Ink.Text, Modifier.weight(1f))
            }
        }
    }
}
