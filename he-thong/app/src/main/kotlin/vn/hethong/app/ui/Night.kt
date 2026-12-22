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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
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
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.BigSeal
import vn.hethong.app.ui.metal.Choices
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Digits
import vn.hethong.app.ui.metal.Drums
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.FlipCard
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.Key
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Middle
import vn.hethong.app.ui.metal.Plate
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.ProgressRail
import vn.hethong.app.ui.metal.Stud
import vn.hethong.app.ui.metal.Tag
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.alloy
import vn.hethong.app.ui.metal.steel
import vn.hethong.core.DrawnCard
import vn.hethong.core.GameState
import vn.hethong.core.Mark
import vn.hethong.core.Meal
import vn.hethong.core.MealAnswer
import vn.hethong.core.MissionId
import vn.hethong.core.Moment
import vn.hethong.core.NightAnswers
import vn.hethong.core.NightReport
import vn.hethong.core.PenaltyCard
import vn.hethong.core.Phase
import vn.hethong.core.Rank
import vn.hethong.core.Rules
import vn.hethong.core.WeekReport
import vn.hethong.core.clockText
import vn.hethong.core.closeDay
import vn.hethong.core.cycleSummary
import vn.hethong.core.dayMonth
import vn.hethong.core.dayNumber
import vn.hethong.core.grouped
import vn.hethong.core.kgSigned
import vn.hethong.core.kgText
import vn.hethong.core.levelForXp
import vn.hethong.core.missions
import vn.hethong.core.nightBlock
import vn.hethong.core.nightQuestions
import vn.hethong.core.nightText
import vn.hethong.core.previewNight
import vn.hethong.core.rarityText
import vn.hethong.core.recordOrPreview
import vn.hethong.core.signed
import vn.hethong.core.weekdayText
import vn.hethong.core.xpForLevel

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
            val reset = preview?.resetReason
            ConfirmKey(
                if (!answered) "Trả lời câu hỏi ở trên" else if (reset != null) "Chốt ngày và chấp nhận reset" else "Chốt Ngày $number",
                if (reset != null) "Chốt lúc này là mất toàn bộ XP, cấp độ, chỉ số, vật phẩm và chơi lại từ Ngày 1." else null,
                {
                    if (reset != null) model.backup("trước khi reset ngày ${date.dayMonth()}")
                    model.act(quiet = true) { closeDay(date, answers) }
                    val report = model.game.lastReport
                    if (report != null && report.date == date.toString()) {
                        model.close(Page.Night)
                        model.open(Page.Report(report, fresh = true))
                    }
                },
                Modifier.fillMaxWidth(), if (reset != null) Finish.RUST else Finish.BRASS, Icon.MOON, enabled = answered,
            )
        },
    ) {
        val todo = if (late) emptyList() else s.missions(date).filter { it.required && it.mark == Mark.TODO && it.id != MissionId.CUOI_NGAY && it.id != MissionId.DU_CALO }
        if (todo.isNotEmpty()) {
            Plate(title = "Còn làm kịp trước 23:59", note = "Làm xong rồi chốt thì không tính lỗi.") {
                todo.forEach { m ->
                    Groove()
                    Row(Modifier.padding(vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Stud(m.mark)
                        Spacer(Modifier.width(12.dp))
                        Txt(m.title, Type.Strong, Ink.Bright, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(6.dp))
                Key("Quay lại làm tiếp", { model.show(Tab.TODAY) }, Modifier.fillMaxWidth(), compact = true)
            }
        }
        ask.meals.forEach { m ->
            Plate(title = "${m.label} chưa check", note = "Có ăn thì vẫn 1 lỗi quên check, nhưng không bị reset.") {
                Choices(listOf(100, 50, 0), ate[m], { if (it == 100) "Có, đủ suất" else if (it == 50) "Có, ăn ít" else "Không ăn" }, { ate[m] = it })
            }
        }
        if (ask.study) {
            Plate(title = "Học chính chưa check", note = "Có học thì vẫn 1 lỗi, nhưng không bị reset.") {
                Choices(listOf(true, false), studied, { if (it) "Có học" else "Không học" }, { studied = it })
            }
        }
        if (preview != null) PreviewPlate(preview, hide)
    }
}

@Composable
private fun PreviewPlate(r: NightReport, hide: Boolean) {
    if (r.resetReason != null) {
        Plate(title = "Chốt lúc này là RESET", trailing = { Glyph(Icon.WARN, Ink.Rust, 26.dp) }) {
            Txt("Lý do: ${r.resetReason}.", Type.Lead, Ink.Rust)
            Txt("Mất XP, cấp độ, chỉ số, vật phẩm, danh hiệu. Giữ mức ăn, mức tập, cân nặng, món quen. App tự lưu một bản sao trước khi chốt.")
        }
    }
    Plate(title = "Kết quả nếu chốt lúc này", trailing = { Tag("${r.done}/${r.total} việc", if (r.faults.isEmpty()) Ink.Ok else Ink.Text) }) {
        if (!hide && r.kcalTarget > 0) Txt("Calo ${r.eaten.grouped()}/${r.kcalTarget.grouped()}, đủ khi từ ${(r.kcalTarget * 8 / 10).grouped()}", Type.Body)
        if (r.faults.isEmpty()) {
            Txt(if (r.perfect) "0 lỗi. Ngày hoàn hảo: +${Rules.XP_PERFECT} XP, Kỷ luật +1, quay 1 thẻ." else "0 lỗi", Type.Strong, Ink.Ok)
        } else {
            Txt("${r.faults.size} lỗi", Type.Strong, Ink.Rust)
            r.faults.forEach { Txt("· ${it.text}", Type.Body) }
            val cards = r.cards.size
            if (r.resetReason == null && cards > 0) Txt("Rút $cards thẻ phạt cho ngày mai.", Type.Body, Ink.Brass)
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
    val reset = r.resetReason != null
    PageFrame(
        "Ngày ${r.dayNumber}/${Rules.CYCLE_DAYS}", { model.show(if (fresh) Tab.TODAY else model.tab) }, note = "${date.weekdayText()} ${date.dayMonth()} · chốt ${clockText(r.closedAt)}",
        bottom = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Key("Chia sẻ", { model.device.share("Tổng kết Ngày ${r.dayNumber}", model.game.nightText(r)) }, Modifier.weight(1f), icon = Icon.SHARE, compact = true)
                Key("Xong", { model.show(if (fresh) Tab.TODAY else model.tab) }, Modifier.weight(1f), Finish.BRASS, compact = true)
            }
        },
    ) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            when {
                reset -> BigSeal(Alloy.RUST, Icon.WARN, Color(0xFFFFE5DC), run) { model.buzz(Buzz.WARN) }
                r.perfect -> BigSeal(Alloy.GOLD, Icon.STAR, Color(0xFF2B1D04), run) { model.buzz(Buzz.STAMP) }
                r.faults.isEmpty() -> BigSeal(Alloy.SILVER, Icon.CHECK, Color(0xFF15181C), run) { model.buzz(Buzz.STAMP) }
                else -> BigSeal(Alloy.IRON, Icon.CROSS, Color(0xFFF0B8A6), run) { model.buzz(Buzz.WARN) }
            }
            Spacer(Modifier.height(12.dp))
            MetalText(if (reset) "RESET" else if (r.perfect) "NGÀY HOÀN HẢO" else if (r.faults.isEmpty()) "KHÔNG LỖI" else "${r.faults.size} LỖI", Type.Large)
            val sub = when {
                reset -> "${r.resetReason}"
                r.faults.isNotEmpty() -> r.faults.joinToString(", ") { it.text }
                r.perfectStreak > 1 -> "${r.perfectStreak} ngày hoàn hảo liên tiếp"
                else -> "${r.done}/${r.total} việc"
            }
            Txt(sub, Type.Body, if (r.faults.isNotEmpty() || reset) Ink.Rust else Ink.Soft, align = TextAlign.Center)
        }
        if (r.cycleDone) CycleDonePlate(model.game, r)
        XpPlate(r, run)
        if (reset) {
            Plate(title = "Lượt mới từ ${model.game.cycle.startDate.dayMonth()}") {
                Txt("XP 0, cấp 1, cấp bậc E, Thẻ hoãn ×2. Giữ lại mức ăn, mức tập, cân nặng, món quen. Bảng xếp hạng không chờ.")
            }
        }
        if (r.roll != null) RollPlate(model, r, run)
        if (r.cards.isNotEmpty() && !reset) CardsPlate(model, r, run)
        r.pardoned?.let { Notice(Icon.SHIELD, "Giảm án", "Xóa thẻ nợ $it nhờ ngày hoàn hảo.", Ink.Ok) }
        if (r.zoneOpened.isNotEmpty() && !reset) Notice(Icon.LOCK, "Mở Vùng trừng phạt", "Vì ${r.zoneOpened.joinToString(", ")}. Làm xong mọi thẻ phạt và 30 phút học bù mới được giải trí.", Ink.Rust)
        r.health?.let { Notice(Icon.SICK, "Sức khỏe", it, Ink.Rust) }
        if (r.underfed && !reset) Notice(Icon.MEAL, "Hôm nay thiếu năng lượng", "Ăn thêm 1 bữa nhẹ trước khi ngủ. Không phải phạt.")
        r.week?.let { WeekPlate(it) }
        Plate(title = "Các việc", trailing = { Tag("${r.done}/${r.total}", Ink.Text) }) {
            r.lines.forEachIndexed { i, line ->
                if (i > 0) Groove()
                Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Stud(line.mark)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Txt(line.title, Type.Strong, Ink.Text)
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
            Digits(xp.grouped(), Type.Huge, alloy = Alloy.LETTER)
            Spacer(Modifier.width(10.dp))
            CutText("XP", Type.Head, Ink.Soft, Modifier.padding(bottom = 7.dp).weight(1f))
            CutText((r.xpAfter - r.xpBefore).signed(), Type.Title, if (r.xpAfter >= r.xpBefore) Ink.Ok else Ink.Rust, Modifier.padding(bottom = 5.dp))
        }
        Spacer(Modifier.height(8.dp))
        ProgressRail((xp - from).toFloat() / (to - from), alloy = Rank.ofLevel(level).alloy)
        Spacer(Modifier.height(6.dp))
        Row {
            Txt("Cấp $level, còn ${(to - xp).grouped()} XP lên cấp ${level + 1}", Type.Small, Ink.Soft, Modifier.weight(1f))
            Txt("hạng ${r.place}/9", Type.Small, Ink.Soft)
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
    Column(modifier.steel(Cut.Pocket).padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        CutText(name, Type.Tiny, Ink.Soft)
        CutText("$total", Type.Title, Ink.Bright)
        CutText(if (gain == 0) "–" else gain.signed(), Type.Tiny, if (gain > 0) Ink.Ok else Ink.Faint)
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
                    MetalText(r.rollItem?.label ?: "Ô trống", Type.Title, alloy = if (r.rollItem != null) Alloy.GOLD else Alloy.LETTER)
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
    Plate(title = "Rút ${r.cards.size} thẻ phạt", note = "Theo phút ${r.drawMinute?.toString()?.padStart(2, '0')} lúc chốt" + if (due != null) ", hạn 23:59 ngày $due" else "") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            r.cards.forEachIndexed { i, card ->
                FlipCard(i < open, Modifier.fillMaxWidth(), back = { CardBack() }) { CardFront(card) }
            }
        }
        if (r.overCapCount > 0) {
            Spacer(Modifier.height(10.dp))
            Txt("Trần mỗi ngày đã đủ: ${r.overCapCount} thẻ đổi thành −${r.overCapCount * -Rules.XP_OVER_CAP} XP.", Type.Small, Ink.Soft)
        }
    }
}

@Composable
private fun CardBack() {
    Box(Modifier.fillMaxWidth().height(84.dp).steel(Cut.Key.copy(alloy = Alloy.GUN, radius = 12.dp)), contentAlignment = Alignment.Center) {
        Glyph(Icon.CARD, Ink.Faint, 30.dp)
    }
}

@Composable
private fun CardFront(card: DrawnCard) {
    val kind = PenaltyCard.of(card.number)
    Row(
        Modifier.fillMaxWidth().heightIn(min = 84.dp).steel(Cut.Key.copy(alloy = if (card.overCap) Alloy.GUN else Alloy.RUST_KEY, radius = 12.dp)).padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(Modifier.widthIn(min = 40.dp), contentAlignment = Alignment.Center) { MetalText("${card.number}", Type.Huge) }
        Column(Modifier.weight(1f)) {
            CutText(kind.short, Type.Head, Ink.Bright)
            Txt(if (card.overCap) "Vượt trần, đổi thành −20 XP" else kind.text(1).replaceFirstChar(Char::uppercase), Type.Small, Ink.Text)
        }
    }
}

@Composable
fun WeekPlate(w: WeekReport) {
    Plate(title = "Báo cáo tuần", note = "${LocalDate.parse(w.from).dayMonth()}–${LocalDate.parse(w.to).dayMonth()}") {
        listOfNotNull(
            "Cân nặng" to (w.weight?.let { "${it.kgText()} kg" + (w.weightChange?.let { c -> " (${c.kgSigned()})" } ?: "") } ?: "chưa cân"),
            "Mức ăn tuần sau" to "${w.nextKcal.grouped()} kcal, ${w.kcalAdjust.text}",
            "Ngày hoàn hảo" to "${w.perfectDays}",
            "Lỗi" to "${w.faults}",
            "XP cả tuần" to w.xp.signed(),
            "Làm tốt nhất" to w.best,
            "Cần sửa" to w.fix,
            "Hạng" to "${w.placeStart} → ${w.placeEnd}",
        ).forEachIndexed { i, (name, value) ->
            if (i > 0) Groove()
            Row(Modifier.padding(vertical = 7.dp)) {
                Txt(name, Type.Body, Ink.Soft, Modifier.width(128.dp))
                Txt(value, Type.Strong, Ink.Text, Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun CycleDonePlate(s: GameState, r: NightReport) {
    val sum = s.cycleSummary(r.cycle)
    Plate(title = "Xong lượt ${r.cycle}: Người thức tỉnh", trailing = { Glyph(Icon.STAR, Ink.Brass, 26.dp) }) {
        Txt("Đủ ${Rules.CYCLE_DAYS} ngày. XP, cấp độ, chỉ số giữ nguyên sang lượt ${r.cycle + 1}.")
        if (sum != null) {
            Spacer(Modifier.height(10.dp))
            Pocket(Modifier.fillMaxWidth()) {
                Txt("${sum.perfectDays} ngày hoàn hảo · ${sum.faults} lỗi · ${sum.xp.signed()} XP", Type.Strong, Ink.Bright)
                Txt("Học ${sum.studyMinutes / 60} giờ ${sum.studyMinutes % 60} phút" + if (sum.problems > 0) ", đúng ${sum.problemsRight}/${sum.problems} bài" else "", Type.Body)
                Txt("Vận động ${sum.moveDays}/${sum.days} ngày" + (sum.weightChange?.let { " · cân ${it.kgSigned()} kg" } ?: ""), Type.Body)
                Txt("Thể lực ${sum.stats.strength.signed()} · Trí tuệ ${sum.stats.wisdom.signed()} · Kỷ luật ${sum.stats.discipline.signed()}", Type.Body)
            }
        }
    }
}
