package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import vn.hethong.app.platform.safeArea
import vn.hethong.app.ui.metal.Alloy
import vn.hethong.app.ui.metal.Choices
import vn.hethong.app.ui.metal.Cut
import vn.hethong.app.ui.metal.CutText
import vn.hethong.app.ui.metal.Field
import vn.hethong.app.ui.metal.Finish
import vn.hethong.app.ui.metal.Glyph
import vn.hethong.app.ui.metal.Groove
import vn.hethong.app.ui.metal.Icon
import vn.hethong.app.ui.metal.IconKey
import vn.hethong.app.ui.metal.Ink
import vn.hethong.app.ui.metal.MetalText
import vn.hethong.app.ui.metal.Pocket
import vn.hethong.app.ui.metal.Stud
import vn.hethong.app.ui.metal.TapRow
import vn.hethong.app.ui.metal.Txt
import vn.hethong.app.ui.metal.Type
import vn.hethong.app.ui.metal.steel
import vn.hethong.core.COMMAND_HELP
import vn.hethong.core.Mark
import vn.hethong.core.Tone
import vn.hethong.core.grouped

/** Lệnh hay dùng, chạm là gửi. */
private val QUICK = listOf("nhiệm vụ", "trạng thái", "bxh", "vật phẩm", "chỉ số")

/** Ô Lệnh: gõ câu ngắn như lúc nhắn tin, Hệ thống trả lời. */
@Composable
fun CommandSheet(model: AppModel) {
    val safe = safeArea()
    var typed by remember { mutableStateOf("") }
    var help by remember { mutableStateOf(false) }
    val scroll = rememberScrollState()
    LaunchedEffect(model.talk.size, scroll.maxValue) { scroll.animateScrollTo(scroll.maxValue) }
    fun send(text: String) {
        help = false
        typed = ""
        model.say(text)
    }
    Column(Modifier.fillMaxWidth().padding(start = 18.dp, end = 18.dp, bottom = safe.calculateBottomPadding() + 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MetalText("Lệnh", Type.Title, Modifier.weight(1f))
            IconKey(if (help) Icon.PROMPT else Icon.HELP, if (help) "Đóng danh sách lệnh" else "Xem mọi lệnh", { help = !help }, size = 42.dp)
            Spacer(Modifier.width(10.dp))
            IconKey(Icon.CLOSE, "Đóng", { model.sheet = null }, size = 42.dp)
        }
        val list = if (help) rememberScrollState() else scroll
        Column(Modifier.fillMaxWidth().weight(1f, fill = false).heightIn(min = 180.dp).edgeShade(list).verticalScroll(list), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            if (help) CommandList { typed = it; help = false }
            else if (model.talk.isEmpty()) {
                Txt("Gõ lệnh như nhắn tin, ví dụ:", Type.Body, Ink.Soft)
                listOf("check ăn trưa – 2 chén cơm, 1 trứng chiên", "bắt đầu học Toán – đạo hàm", "check vận động – phụ khiêng đồ 20 phút", "vì sao Ethan bị trừ điểm").forEach { sample ->
                    TapRow({ typed = sample }) { Txt(sample, Type.Lead, Ink.Bright, Modifier.padding(vertical = 6.dp)) }
                    Groove()
                }
            } else model.talk.forEach { SaidPlate(model, it) }
        }
        if (!help) Choices(QUICK, null, { it }, ::send)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(typed, { typed = it }, Modifier.weight(1f), "Gõ lệnh", onDone = { if (typed.isNotBlank()) send(typed) })
            IconKey(Icon.NEXT, "Gửi lệnh", { send(typed) }, size = 50.dp, finish = Finish.BRASS, enabled = typed.isNotBlank())
        }
    }
}

@Composable
private fun CommandList(onPick: (String) -> Unit) {
    COMMAND_HELP.groupBy { it.group }.forEach { (group, list) ->
        CutText(group, Type.Head, Ink.Brass)
        list.forEach { c ->
            TapRow({ onPick(c.sample) }) {
                Column(Modifier.padding(vertical = 4.dp)) {
                    Txt(c.typed, Type.Strong, Ink.Bright)
                    if (c.sample != c.typed) Txt("Ví dụ: ${c.sample}", Type.Small, Ink.Soft)
                }
            }
        }
        Groove()
    }
}

@Composable
private fun SaidPlate(model: AppModel, said: Said) {
    if (said.mine) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Column(Modifier.widthIn(max = 300.dp).steel(Cut.Key.copy(alloy = Alloy.KEY, radius = 12.dp, depth = 3.dp)).padding(horizontal = 14.dp, vertical = 9.dp)) { Txt(said.text, Type.Strong, Ink.Bright) }
        }
    } else {
        Pocket(Modifier.fillMaxWidth()) {
            SystemText(said.text)
            if (said.board) {
                Spacer(Modifier.height(8.dp))
                model.raceRows().forEach { r ->
                    val me = r.rival == null
                    Row(Modifier.padding(vertical = 3.dp)) {
                        Txt("${r.place}", Type.Body, Ink.Soft, Modifier.width(22.dp))
                        Txt(r.name, if (me) Type.Strong else Type.Body, if (me) Ink.Brass else Ink.Text, Modifier.weight(1f), maxLines = 1)
                        Txt(r.xp.grouped(), Type.Strong, if (me) Ink.Brass else Ink.Bright)
                    }
                }
            }
        }
    }
}

private val MARKS = Mark.entries.associateBy { it.symbol }

/** Chữ trả lời của Hệ thống, ký hiệu ô việc được vẽ bằng đinh tán thay vì ký tự. */
@Composable
fun SystemText(text: String) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        text.trim().lines().forEach { raw ->
            var line = raw.trim().removePrefix("[HỆ THỐNG]").trim()
            val first = raw.startsWith("[HỆ THỐNG]")
            val tone = when {
                line.startsWith("✅") -> Tone.OK
                line.startsWith("⚠") -> Tone.WARN
                else -> null
            }
            line = line.removePrefix("✅").removePrefix("⚠").trim()
            val mark = MARKS[line.take(1)]
            when {
                line.isEmpty() -> Spacer(Modifier.height(4.dp))
                mark != null -> Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Stud(mark, Modifier.padding(top = 2.dp), 18.dp)
                    Txt(line.drop(1).trim(), Type.Body, if (mark == Mark.DONE) Ink.Ok else Ink.Text)
                }
                tone != null -> Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                    Glyph(if (tone == Tone.OK) Icon.CHECK else Icon.WARN, Ink.of(tone), 20.dp, Modifier.padding(top = 1.dp))
                    Txt(line, Type.Strong, if (tone == Tone.OK) Ink.Bright else Ink.Brass)
                }
                first -> Txt(line, Type.Strong, Ink.Bright)
                line.startsWith("+ ") -> Txt("· ${line.drop(2)}", Type.Body)
                else -> Txt(line, Type.Body)
            }
        }
    }
}
