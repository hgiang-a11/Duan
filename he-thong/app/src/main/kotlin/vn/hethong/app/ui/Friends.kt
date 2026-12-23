package vn.hethong.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** Kết bạn: ô tìm ở trên cùng, bên dưới là những người đã kết bạn. */
@Composable
fun FriendsScreen(model: AppModel) {
    val s = model.game
    var words by rememberSaveable { mutableStateOf("") }
    val mates = s.mateList
    TabFrame("Kết bạn") {
        Field(
            words, { words = it.oneLine(2000) }, Modifier.fillMaxWidth(), "Tìm tên hoặc ID", minHeight = 56.dp, icon = Icon.SEARCH,
            tail = if (words.isEmpty()) null else ({ IconKey(Icon.CLOSE, "Xóa chữ đang tìm", { words = "" }, size = 36.dp) }),
        )
        if (words.isNotBlank()) {
            val found = remember(words, s) { s.search(words) }
            Plate(title = "Kết quả", trailing = { if (found.isNotEmpty()) Tag("${found.size}") }) {
                found.forEachIndexed { i, one ->
                    if (i > 0) InkLine()
                    PersonRow(model, one) {
                        val who = one.person
                        when {
                            who.me -> Tag("bạn")
                            one.card != null && who.friend -> Key("Cập nhật", { if (model.befriend(one).accepted) words = "" }, Modifier.semantics { contentDescription = "Cập nhật ${who.name}" }, Finish.GOLD, compact = true)
                            who.friend -> Tag("bạn bè", Ink.Ok)
                            // Chữ dán từ tin nhắn rất dài nên thêm xong thì xóa, còn tên đang gõ thì giữ để thêm tiếp người khác.
                            else -> Key("Kết bạn", { if (model.befriend(one).accepted && one.card != null) words = "" }, Modifier.semantics { contentDescription = "Kết bạn với ${who.name}" }, Finish.GOLD, compact = true)
                        }
                    }
                }
                if (found.isEmpty()) NoOne(words)
            }
        }
        Plate(title = "Bạn bè", trailing = { if (mates.isNotEmpty()) Tag("${mates.size}") }) {
            mates.forEachIndexed { i, who ->
                if (i > 0) InkLine()
                PersonRow(model, Found(who)) { Glyph(Icon.NEXT, Ink.Faint, 20.dp) }
            }
            if (mates.isEmpty()) Empty("Chưa có ai. Tìm tên hoặc ID ở ô trên rồi bấm Kết bạn.")
        }
    }
}

/** Một người trong danh sách: ảnh, tên, cấp. Chạm vào thì mở hồ sơ. */
@Composable
private fun PersonRow(model: AppModel, one: Found, tail: @Composable () -> Unit) {
    val who = one.person
    TapRow({ model.open(Page.Profile(if (who.me) null else who.id, one.card)) }, describe = "${who.name}, cấp ${who.level}, ${who.xp} XP") {
        Row(Modifier.padding(vertical = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            Portrait(who.face, 54.dp)
            Column(Modifier.weight(1f)) {
                Txt(who.name, Type.Strong, Ink.Bright, maxLines = 1)
                Txt("Cấp ${who.level} · ${who.rank.letter} · ${who.xp.grouped()} XP", Type.Small, Ink.Soft, maxLines = 2)
            }
            tail()
        }
    }
}

/** Nói thật vì sao không thấy, và cách kết bạn với người ở máy khác. */
@Composable
private fun NoOne(words: String) {
    if (Regex("HT[12]-").containsMatchIn(words)) {
        Txt("Tin nhắn bị thiếu chữ.", Type.Strong, Ink.Red)
        Txt("Chép lại nguyên cả tin nhắn bạn mình gửi rồi dán lại.", Type.Body)
        return
    }
    Txt("Không thấy ai có tên hoặc ID này.", Type.Strong, Ink.Bright)
    Spacer(Modifier.height(6.dp))
    Txt("App chưa có máy chủ (nơi nối các điện thoại với nhau) nên chưa tìm được người ở máy khác.", Type.Body)
    Spacer(Modifier.height(6.dp))
    Txt("Muốn kết bạn với họ: nhờ họ mở Hồ sơ, bấm Gửi ID, rồi dán cả tin nhắn đó vào ô tìm.", Type.Body)
}
