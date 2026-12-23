package vn.hethong.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import vn.hethong.app.ui.craft.*
import vn.hethong.core.*

/** "19 tuổi · Sinh viên y năm 1", hoặc phần nào có thì ghi phần đó. */
val Person.about: String get() = listOfNotNull(age?.let { "$it tuổi" }, job.ifBlank { null }).joinToString(" · ")

/** Hồ sơ của một người, một kiểu cho người chơi ảo, bạn bè và chính mình: ảnh, tên, tuổi, nghề, cấp và thanh kinh nghiệm. */
@Composable
fun ProfilePage(model: AppModel, page: Page.Profile) {
    val s = model.game
    // Vừa xóa bạn thì người đó không còn trên máy: giữ hình cũ trong lúc khung đang đóng.
    val last = remember { arrayOfNulls<Person>(1) }
    val who = (if (page.id == null) s.self else s.person(page.id) ?: page.card?.person(false))?.also { last[0] = it } ?: last[0] ?: return
    PageFrame("Hồ sơ", { model.back() }, trailing = if (who.me) ({ IconKey(Icon.GEAR, "Cài đặt", { model.open(Page.Settings) }, size = 44.dp) }) else null) {
        Plate {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Portrait(who.face, 144.dp, metal = Metal.of(s.placeOf(who.xp)))
                Spacer(Modifier.height(10.dp))
                Heading(who.name, Type.Large, maxLines = 2, align = TextAlign.Center)
                Txt(who.about.ifEmpty { "Chưa ghi tuổi và nghề nghiệp" }, Type.Lead, Ink.Soft, align = TextAlign.Center)
            }
            Spacer(Modifier.height(16.dp))
            LevelLine(who.xp)
            who.sent?.takeIf { it != model.today.toString() }?.let {
                Spacer(Modifier.height(6.dp))
                Txt("Điểm gửi ngày ${LocalDate.parse(it).dayMonth()}", Type.Small, Ink.Soft)
            }
            Spacer(Modifier.height(12.dp))
            InkLine()
            Row(Modifier.padding(top = 9.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                Txt("ID", Type.Lead, Ink.Soft)
                CapFont(1.3f) { Txt(who.id, Type.Number, Ink.Bright, Modifier.weight(1f), maxLines = 1) }
                IconKey(Icon.COPY, "Chép ID", { model.device.copy(who.id) }, size = 42.dp)
            }
        }
        if (who.me) KeyRow {
            Key("Sửa hồ sơ", { model.open(Page.EditProfile) }, icon = Icon.PEN, compact = true)
            Key("Gửi ID", { model.sendId() }, finish = Finish.GOLD, icon = Icon.SHARE, compact = true)
        } else if (who.friend) {
            val real = s.friends.any { it.id == who.id }
            ConfirmKey(
                "Xóa bạn", if (real) "Bỏ ${who.name} khỏi bạn bè và bảng xếp hạng?" else "Bỏ ${who.name} khỏi danh sách bạn bè?",
                { model.act { unfriend(who.id) }; if (real) model.back() }, Modifier.fillMaxWidth(), Finish.RED, Icon.TRASH,
            )
        } else {
            Key("Kết bạn", { model.befriend(Found(who, page.card)) }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.PLUS)
        }
    }
}

/** Gửi tin nhắn có ID và điểm lúc này. Người nhận dán cả tin vào ô tìm để kết bạn. */
fun AppModel.sendId() = device.share(
    "ID HỆ THỐNG",
    "Kết bạn với ${game.playerName} trong app HỆ THỐNG. ID: ${game.playerId}\nChép cả tin nhắn này, dán vào ô tìm ở mục Kết bạn:\n${FriendCode.of(game.card(today))}",
)

/** Kết bạn với người vừa tìm thấy, hoặc cập nhật điểm nếu đã là bạn. */
fun AppModel.befriend(who: Found): Reply = act { who.card?.let { addFriend(it) } ?: befriend(who.person.id) }

/** Sửa hồ sơ của mình. Ghi tới đâu lưu tới đó. */
@Composable
fun EditProfilePage(model: AppModel) {
    val s = model.game
    val first = remember { s.playerName }
    var name by remember { mutableStateOf(first) }
    var age by remember { mutableStateOf(s.playerAge?.toString().orEmpty()) }
    var job by remember { mutableStateOf(s.playerJob) }
    PageFrame("Sửa hồ sơ", { model.back() }, bottom = { Key("Xong", { model.back() }, Modifier.fillMaxWidth(), Finish.GOLD, Icon.CHECK) }) {
        Plate(title = "Ảnh đại diện") {
            BoxWithConstraints(Modifier.fillMaxWidth()) {
                val across = (maxWidth / 74.dp).toInt().coerceIn(3, 6)
                val size = (maxWidth - 8.dp * (across - 1)) / across
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Face.CHOICES.chunked(across).forEach { line ->
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            line.forEach { face ->
                                val on = face == s.playerFace
                                Box(
                                    Modifier.clickable(remember { MutableInteractionSource() }, null, role = Role.RadioButton) { model.buzz(Buzz.TICK); model.edit { it.copy(playerFace = face) } }
                                        .semantics { contentDescription = face.label; selected = on },
                                    contentAlignment = Alignment.BottomEnd,
                                ) {
                                    Portrait(face, size, metal = if (on) Metal.GOLD else Metal.OAK)
                                    if (on) SealMark(Dye.GREEN, Icon.CHECK, 26.dp)
                                }
                            }
                        }
                    }
                }
            }
        }
        Plate {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Label("Tên")
                Field(name, { next ->
                    name = next.oneLine(FriendCode.MAX_NAME)
                    // Xóa trắng thì trả lại tên lúc mở trang, không để sót mấy chữ đang xóa dở.
                    model.edit { it.copy(playerName = name.trim().ifEmpty { first }) }
                }, Modifier.fillMaxWidth(), "Tên của bạn", describe = "Tên")
                Spacer(Modifier.height(5.dp))
                Label("Tuổi")
                Field(age, { next ->
                    val digits = next.filter(Char::isDigit).trimStart('0').take(3)
                    if (digits.isEmpty() || digits.toInt() in AGES) {
                        age = digits
                        model.edit { it.copy(playerAge = digits.toIntOrNull()) }
                    }
                }, Modifier.width(120.dp), "Bỏ trống", number = true, describe = "Tuổi")
                Spacer(Modifier.height(5.dp))
                Label("Nghề nghiệp")
                Field(job, { next ->
                    job = next.oneLine(MAX_JOB)
                    model.edit { it.copy(playerJob = job.trim()) }
                }, Modifier.fillMaxWidth(), "Ví dụ: Thợ rèn", describe = "Nghề nghiệp")
            }
        }
    }
}

/** Dán đoạn nhiều dòng vào ô một dòng thì nối lại bằng dấu cách. */
fun String.oneLine(max: Int): String = replace(Regex("\\s*[\\r\\n]+\\s*"), " ").take(max)
