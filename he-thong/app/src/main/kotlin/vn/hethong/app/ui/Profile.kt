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

/** Hồ sơ: tên, cấp bậc, mã kết bạn, bạn bè, tài khoản. Cài đặt nằm ở đây. */
@Composable
fun ProfilePage(model: AppModel) {
    val s = model.game
    PageFrame("Hồ sơ", { model.back() }, trailing = { IconKey(Icon.GEAR, "Cài đặt", { model.open(Page.Settings) }) }) {
        Plate {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LetterSeal(s.rank.letter, s.rank.dye, 84.dp)
                Column(Modifier.weight(1f)) {
                    Heading(s.playerName, Type.Title, maxLines = 2)
                    Txt("Cấp ${s.level} · ${s.xp.grouped()} XP", Type.Body, Ink.Text)
                    Txt("Hạng ${s.place}/${s.players} · Ngày ${s.dayNumber(model.today).coerceAtLeast(1)}", Type.Body, Ink.Soft)
                }
            }
            Spacer(Modifier.height(14.dp))
            Txt("Tên hiện trong bảng xếp hạng", Type.Small, Ink.Soft)
            Spacer(Modifier.height(4.dp))
            NameField(model)
        }
        MyCode(model)
        Plate(title = "Bạn bè", trailing = { Tag("${s.friends.size}") }) {
            FriendAdder(model)
            s.friends.sortedByDescending { it.xp }.forEach { f ->
                Spacer(Modifier.height(10.dp))
                InkLine()
                TapRow({ model.sheet = Sheet.FriendInfo(f.id) }) {
                    Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        LetterSeal(Rank.ofXp(f.xp).letter, Rank.ofXp(f.xp).dye, 38.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Txt(f.name, Type.Strong, Ink.Bright, maxLines = 1)
                            Txt("Cấp ${levelForXp(f.xp)} · điểm ngày ${LocalDate.parse(f.sent).dayMonth()}", Type.Small, Ink.Soft)
                        }
                        Digits(f.xp.grouped(), Type.Number, Ink.Bright)
                    }
                }
            }
        }
        AccountPlate(model)
    }
}

@Composable
private fun NameField(model: AppModel) {
    var name by remember { mutableStateOf(model.game.playerName) }
    Field(name, { next ->
        name = next.take(FriendCode.MAX_NAME)
        if (name.isNotBlank()) model.edit { it.copy(playerName = name.trim()) }
    }, Modifier.fillMaxWidth(), "Tên của bạn")
}

/** Mã của mình: chứa tên và điểm lúc này, gửi qua tin nhắn. */
@Composable
private fun MyCode(model: AppModel) {
    val code = FriendCode.of(model.game.card(model.today))
    Plate(title = "Mã kết bạn của bạn") {
        Txt("Gửi mã này cho bạn bè. Mã chứa tên và điểm lúc này, muốn họ thấy điểm mới thì gửi lại mã mới.", Type.Body)
        Spacer(Modifier.height(10.dp))
        Pocket(Modifier.fillMaxWidth()) { Txt(code, Type.Code, Ink.Bright) }
        Spacer(Modifier.height(12.dp))
        KeyRow {
            Key("Sao chép", { model.device.copy(code) }, compact = true)
            Key("Gửi", { model.device.share("Mã kết bạn HỆ THỐNG", "Mã kết bạn HỆ THỐNG của ${model.game.playerName}:\n$code") }, finish = Finish.GOLD, icon = Icon.SHARE, compact = true)
        }
    }
}

/** Ô dán mã của bạn. */
@Composable
private fun FriendAdder(model: AppModel, onDone: () -> Unit = {}) {
    var code by remember { mutableStateOf("") }
    fun add(text: String) {
        if (model.act { addFriend(text) }.tone == Tone.OK) { code = ""; onDone() } else code = text.trim().take(400)
    }
    Txt("Dán mã bạn mình gửi. Kết bạn xong thì họ vào bảng xếp hạng.", Type.Body)
    Spacer(Modifier.height(10.dp))
    Field(code, { code = it.take(400) }, Modifier.fillMaxWidth(), "HT1-…", code = true, onDone = { if (code.isNotBlank()) add(code) }, describe = "Mã kết bạn")
    Spacer(Modifier.height(10.dp))
    KeyRow {
        Key("Dán mã", { model.device.paste()?.takeIf { it.isNotBlank() }?.let(::add) ?: model.tell(Reply(Tone.INFO, "Chưa có gì để dán", "Sao chép tin nhắn có mã trước.")) }, compact = true)
        Key("Kết bạn", { add(code) }, finish = Finish.GOLD, icon = Icon.PLUS, enabled = code.isNotBlank(), compact = true)
    }
}

@Composable
fun AddFriendSheet(model: AppModel) = SheetFrame(model, "Kết bạn") {
    Plate { FriendAdder(model) { model.sheet = null } }
    MyCode(model)
}

@Composable
fun FriendSheet(model: AppModel, id: String) {
    val f = model.game.friends.firstOrNull { it.id == id }
    if (f == null) {
        LaunchedEffect(Unit) { model.sheet = null }
        return
    }
    val rank = Rank.ofXp(f.xp)
    SheetFrame(model, f.name, "Điểm ngày ${LocalDate.parse(f.sent).dayMonth()}") {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            LetterSeal(rank.letter, rank.dye, 76.dp)
            Column(Modifier.weight(1f)) {
                Heading("Cấp ${levelForXp(f.xp)}", Type.Title)
                Txt("${f.xp.grouped()} XP, riêng ngày đó ${f.today.signed()}", Type.Body)
                Txt("${f.streak} ngày hoàn hảo liên tiếp", Type.Body, Ink.Soft)
            }
        }
        Txt("Muốn cập nhật điểm, nhờ ${f.name} gửi lại mã mới rồi dán vào.", Type.Body, Ink.Soft)
        ConfirmKey("Xóa bạn", "Bỏ ${f.name} khỏi bạn bè và bảng xếp hạng?", { model.act { removeFriend(id) }; model.sheet = null }, Modifier.fillMaxWidth(), Finish.RED, Icon.TRASH)
    }
}

/** Khung đăng nhập. Quầy đang khóa thì mọi ô và phím đều tắt, mở khóa là dùng được ngay. */
@Composable
private fun AccountPlate(model: AppModel) {
    val desk = model.desk
    val scope = rememberCoroutineScope()
    var login by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var account by remember { mutableStateOf(desk.account) }
    var waiting by remember { mutableStateOf(false) }

    fun enter(fresh: Boolean) {
        waiting = true
        scope.launch {
            val got = withContext(Dispatchers.IO) { if (fresh) desk.signUp(login, password, model.game.playerName) else desk.signIn(login, password) }
            waiting = false
            when (got) {
                is Served.Yes -> { account = got.value; password = ""; model.tell(Reply(Tone.OK, "Đã đăng nhập", got.value.login)) }
                is Served.No -> model.tell(Reply(Tone.WARN, "Chưa đăng nhập được", got.why))
            }
        }
    }
    Plate(title = "Tài khoản", trailing = { if (!desk.open) Glyph(Icon.LOCK, Ink.Soft, 26.dp) }) {
        val who = account
        if (who != null) {
            Txt("Đang đăng nhập: ${who.login}", Type.Body)
            Spacer(Modifier.height(12.dp))
            KeyRow {
                Key("Đồng bộ điểm", {
                    waiting = true
                    scope.launch {
                        val got = withContext(Dispatchers.IO) { desk.sync(model.game, model.game.card(model.today)) }
                        waiting = false
                        when (got) {
                            is Served.Yes -> { model.edit { got.value }; model.tell(Reply(Tone.OK, "Đã đồng bộ điểm")) }
                            is Served.No -> model.tell(Reply(Tone.WARN, "Chưa đồng bộ được", got.why))
                        }
                    }
                }, enabled = !waiting, compact = true)
                Key("Đăng xuất", { scope.launch { withContext(Dispatchers.IO) { desk.signOut() }; account = null } }, enabled = !waiting, compact = true)
            }
            return@Plate
        }
        if (!desk.open) {
            Txt(AccountDesk.LOCKED.why, Type.Body, Ink.Red)
            Spacer(Modifier.height(10.dp))
        }
        Field(login, { login = it.take(120) }, Modifier.fillMaxWidth(), "Email", enabled = desk.open)
        Spacer(Modifier.height(9.dp))
        Field(password, { password = it.take(120) }, Modifier.fillMaxWidth(), "Mật khẩu", enabled = desk.open, secret = true)
        Spacer(Modifier.height(12.dp))
        KeyRow {
            Key("Đăng nhập", { enter(false) }, finish = Finish.GOLD, icon = if (desk.open) null else Icon.LOCK, enabled = desk.open && !waiting, compact = true)
            Key("Tạo tài khoản", { enter(true) }, icon = if (desk.open) null else Icon.LOCK, enabled = desk.open && !waiting, compact = true)
        }
    }
}
