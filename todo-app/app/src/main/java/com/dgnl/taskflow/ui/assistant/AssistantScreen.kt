package com.dgnl.taskflow.ui.assistant

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dgnl.taskflow.assistant.AssistantController
import com.dgnl.taskflow.assistant.AssistantModel
import com.dgnl.taskflow.assistant.ChatEntry
import com.dgnl.taskflow.ui.common.AppIcons
import com.dgnl.taskflow.ui.common.appTextFieldColors
import com.dgnl.taskflow.ui.theme.Danger
import com.dgnl.taskflow.ui.theme.Good
import com.dgnl.taskflow.ui.theme.Ink
import com.dgnl.taskflow.ui.theme.Line
import com.dgnl.taskflow.ui.theme.Surface1
import com.dgnl.taskflow.ui.theme.Surface2
import com.dgnl.taskflow.ui.theme.Surface3
import com.dgnl.taskflow.ui.theme.TextHi
import com.dgnl.taskflow.ui.theme.TextLow
import com.dgnl.taskflow.ui.theme.TextMid
import com.dgnl.taskflow.ui.theme.Warn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Mau cam dat dung cho tro ly (de phan biet voi mau cac danh sach). */
private val ClaudeTint = Color(0xFFE8A27C)

private val SUGGESTIONS = listOf(
    "Hôm nay mình có những việc gì?",
    "Tạo danh sách \"Buổi sáng\" lặp lại mỗi ngày: dậy lúc 6:00, tập thể dục 6:15–6:45 (nhắc trước 5 phút), ăn sáng 7:00",
    "Dời các việc quá hạn sang ngày mai",
    "Tuần này mình rảnh vào những buổi nào?"
)

@Composable
fun AssistantScreen(
    controller: AssistantController,
    onBack: () -> Unit,
    onOpenTask: (boardId: String, taskId: String) -> Unit
) {
    val entries by controller.entries.collectAsStateWithLifecycle()
    val busy by controller.busy.collectAsStateWithLifecycle()
    val hasKey by controller.hasKey.collectAsStateWithLifecycle()
    val model by controller.model.collectAsStateWithLifecycle()
    val undo by controller.undo.collectAsStateWithLifecycle()

    var input by rememberSaveable { mutableStateOf("") }
    val images = remember { mutableStateListOf<Uri>() }
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && images.size < 5) images.add(uri)
    }
    fun pickImage() {
        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    fun send(text: String) {
        if (!hasKey) {
            showSettings = true
            return
        }
        controller.send(text, images.toList())
        input = ""
        images.clear()
    }

    LaunchedEffect(entries.size, busy) {
        val count = entries.size + (if (busy) 1 else 0)
        if (count > 0) listState.animateScrollToItem(count - 1)
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // ---- Thanh tren ----
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = TextMid)
            }
            Box(
                Modifier
                    .size(32.dp)
                    .background(ClaudeTint.copy(alpha = 0.15f), RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(AppIcons.Sparkle, null, tint = ClaudeTint, modifier = Modifier.size(18.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Trợ lý Claude", style = MaterialTheme.typography.titleMedium, color = TextHi)
                Text(model.label, style = MaterialTheme.typography.labelSmall, color = TextLow)
            }
            if (entries.isNotEmpty()) {
                IconButton(onClick = { controller.reset() }) {
                    Icon(Icons.Filled.Refresh, "Cuộc trò chuyện mới", tint = TextMid)
                }
            }
            IconButton(onClick = { showSettings = true }) {
                Icon(Icons.Filled.Settings, "Cài đặt trợ lý", tint = if (hasKey) TextMid else ClaudeTint)
            }
        }
        HorizontalDivider(color = Line)

        // ---- Noi dung ----
        Box(Modifier.weight(1f).fillMaxWidth()) {
            if (!hasKey) {
                KeySetupCard(
                    onSave = { key -> controller.saveApiKey(key) },
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                )
            } else if (entries.isEmpty()) {
                EmptyChat(
                    onSuggestion = { send(it) },
                    onPickTimetable = {
                        if (input.isBlank()) {
                            input = "Thêm lịch học trong ảnh này vào lịch giúp mình"
                        }
                        pickImage()
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(entries, key = { it.id }) { entry ->
                        ChatRow(entry, onOpenTask)
                    }
                    if (busy) {
                        item(key = "busy") { ThinkingRow(onStop = { controller.cancel() }) }
                    }
                }
            }
        }

        // ---- Hoan tac ----
        val undoPoint = undo
        if (undoPoint != null && !busy) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .background(Good.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                    .border(1.dp, Good.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                    .padding(start = 12.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Check, null, tint = Good, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    "Claude đã thay đổi ${undoPoint.changes} lần.",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextMid,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = { controller.undoLastTurn() }) {
                    Text("Hoàn tác", color = Good, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        // ---- O nhap ----
        if (images.isNotEmpty()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                images.forEach { uri ->
                    Box {
                        Thumbnail(uri, size = 64)
                        Box(
                            Modifier
                                .align(Alignment.TopEnd)
                                .padding(2.dp)
                                .size(20.dp)
                                .background(Color.Black.copy(alpha = 0.6f), CircleShape)
                                .clickable { images.remove(uri) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Close, "Bỏ ảnh", tint = Color.White, modifier = Modifier.size(13.dp))
                        }
                    }
                }
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            IconButton(onClick = { pickImage() }, enabled = !busy && images.size < 5) {
                Icon(Icons.Filled.Add, "Gửi kèm ảnh", tint = if (busy) TextLow else TextMid)
            }
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.length <= 4000) input = it },
                placeholder = { Text("Nhắn cho Claude...", color = TextLow) },
                maxLines = 5,
                shape = RoundedCornerShape(20.dp),
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.weight(1f)
            )
            Spacer(Modifier.width(6.dp))
            val canSend = !busy && (input.isNotBlank() || images.isNotEmpty())
            Box(
                Modifier
                    .padding(bottom = 4.dp)
                    .size(46.dp)
                    .background(if (canSend) ClaudeTint else Surface3, CircleShape)
                    .clickable(enabled = canSend) { send(input) },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    "Gửi",
                    tint = if (canSend) Color(0xFF1A0F08) else TextLow,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showSettings) {
        AssistantSettingsDialog(
            hasKey = hasKey,
            model = model,
            onSaveKey = { controller.saveApiKey(it) },
            onClearKey = { controller.clearApiKey() },
            onModel = { controller.setModel(it) },
            onDismiss = { showSettings = false }
        )
    }
}

@Composable
private fun ChatRow(entry: ChatEntry, onOpenTask: (String, String) -> Unit) {
    when (entry) {
        is ChatEntry.User -> Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            if (entry.images.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    entry.images.forEach { Thumbnail(it, size = 96) }
                }
                Spacer(Modifier.height(4.dp))
            }
            if (entry.text.isNotBlank()) {
                Box(
                    Modifier
                        .widthIn(max = 300.dp)
                        .background(ClaudeTint.copy(alpha = 0.16f), RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp))
                        .padding(horizontal = 14.dp, vertical = 10.dp)
                ) {
                    Text(entry.text, style = MaterialTheme.typography.bodyMedium, color = TextHi)
                }
            }
        }

        is ChatEntry.Assistant -> Row(Modifier.fillMaxWidth()) {
            Box(
                Modifier
                    .widthIn(max = 320.dp)
                    .background(Surface2, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                    .border(1.dp, Line, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Text(simpleMarkdown(entry.text), style = MaterialTheme.typography.bodyMedium, color = TextHi)
            }
        }

        is ChatEntry.Action -> {
            val note = entry.note
            val clickable = note.boardId != null && note.taskId != null
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(Good.copy(alpha = 0.07f))
                    .then(
                        if (clickable) {
                            Modifier.clickable { onOpenTask(note.boardId!!, note.taskId!!) }
                        } else {
                            Modifier
                        }
                    )
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.Check, null, tint = Good, modifier = Modifier.size(15.dp))
                Spacer(Modifier.width(8.dp))
                Text(note.text, style = MaterialTheme.typography.labelMedium, color = TextMid)
            }
        }

        is ChatEntry.Notice -> Text(
            entry.text,
            style = MaterialTheme.typography.labelSmall,
            color = TextLow,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp)
        )

        is ChatEntry.Error -> Row(
            Modifier
                .fillMaxWidth()
                .background(Danger.copy(alpha = 0.10f), RoundedCornerShape(12.dp))
                .border(1.dp, Danger.copy(alpha = 0.3f), RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(Icons.Filled.Warning, null, tint = Danger, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text(entry.text, style = MaterialTheme.typography.labelMedium, color = TextHi)
        }
    }
}

@Composable
private fun ThinkingRow(onStop: () -> Unit) {
    var seconds by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000)
            seconds++
        }
    }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface1, RoundedCornerShape(14.dp))
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CircularProgressIndicator(color = ClaudeTint, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            "Claude đang làm..." + if (seconds >= 3) " ${seconds}s" else "",
            style = MaterialTheme.typography.labelMedium,
            color = TextMid,
            modifier = Modifier.weight(1f)
        )
        TextButton(onClick = onStop) { Text("Dừng", color = TextMid) }
    }
}

@Composable
private fun EmptyChat(
    onSuggestion: (String) -> Unit,
    onPickTimetable: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.height(18.dp))
        Box(
            Modifier
                .size(56.dp)
                .background(ClaudeTint.copy(alpha = 0.14f), RoundedCornerShape(18.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(AppIcons.Sparkle, null, tint = ClaudeTint, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(14.dp))
        Text("Claude có thể giúp gì?", style = MaterialTheme.typography.titleLarge, color = TextHi)
        Spacer(Modifier.height(6.dp))
        Text(
            "Nhắn bằng lời bình thường: thêm việc, đặt giờ, nhắc nhở, sửa hoặc xoá việc. " +
                "Bạn cũng có thể gửi ảnh thời khoá biểu để Claude tự đưa vào lịch.",
            style = MaterialTheme.typography.bodySmall,
            color = TextLow
        )
        Spacer(Modifier.height(18.dp))
        SuggestionRow("Gửi ảnh thời khoá biểu để thêm vào lịch", highlight = true, onClick = onPickTimetable)
        SUGGESTIONS.forEach { text ->
            Spacer(Modifier.height(8.dp))
            SuggestionRow(text, onClick = { onSuggestion(text) })
        }
    }
}

@Composable
private fun SuggestionRow(text: String, highlight: Boolean = false, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (highlight) ClaudeTint.copy(alpha = 0.10f) else Surface1)
            .border(1.dp, if (highlight) ClaudeTint.copy(alpha = 0.4f) else Line, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text,
            style = MaterialTheme.typography.bodySmall,
            color = if (highlight) ClaudeTint else TextMid,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun KeySetupCard(onSave: (String) -> Unit, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var key by rememberSaveable { mutableStateOf("") }
    Column(modifier) {
        Text("Kết nối với Claude", style = MaterialTheme.typography.titleLarge, color = TextHi)
        Spacer(Modifier.height(8.dp))
        Text(
            "Để Claude đọc và sửa được công việc, app cần một khoá API (API key: mã bí mật để dùng Claude qua mạng) của Anthropic.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextMid
        )
        Spacer(Modifier.height(14.dp))
        Step("1", "Mở trang console.anthropic.com và đăng nhập (tài khoản này khác với tài khoản claude.ai).")
        Step("2", "Vào mục API Keys, bấm Create Key rồi sao chép khoá (bắt đầu bằng sk-ant-).")
        Step("3", "Dán khoá vào ô bên dưới và bấm Lưu.")
        Spacer(Modifier.height(6.dp))
        TextButton(
            onClick = {
                runCatching {
                    context.startActivity(
                        Intent(Intent.ACTION_VIEW, Uri.parse("https://console.anthropic.com/settings/keys"))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            }
        ) {
            Text("Mở trang lấy khoá", color = ClaudeTint, fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(6.dp))
        OutlinedTextField(
            value = key,
            onValueChange = { key = it.trim() },
            label = { Text("Khoá API") },
            placeholder = { Text("sk-ant-...") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            shape = RoundedCornerShape(14.dp),
            colors = appTextFieldColors(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = { onSave(key) },
            enabled = key.length >= 20,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = ClaudeTint, contentColor = Color(0xFF1A0F08)),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text("Lưu khoá", fontWeight = FontWeight.SemiBold)
        }
        Spacer(Modifier.height(16.dp))
        InfoNote(
            "Khoá chỉ lưu trên máy này và đã được mã hoá. Mỗi lần hỏi sẽ tốn một ít tiền theo lượng chữ và ảnh, " +
                "tính vào tài khoản Anthropic của bạn. Khi hỏi, tin nhắn, ảnh và các việc liên quan được gửi tới Anthropic để Claude xử lý."
        )
    }
}

@Composable
private fun Step(number: String, text: String) {
    Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        Box(
            Modifier
                .size(22.dp)
                .background(ClaudeTint.copy(alpha = 0.16f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(number, style = MaterialTheme.typography.labelSmall, color = ClaudeTint)
        }
        Spacer(Modifier.width(10.dp))
        Text(text, style = MaterialTheme.typography.bodySmall, color = TextMid, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun InfoNote(text: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface1, RoundedCornerShape(12.dp))
            .border(1.dp, Line, RoundedCornerShape(12.dp))
            .padding(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(Icons.Filled.Info, null, tint = TextLow, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(8.dp))
        Text(text, style = MaterialTheme.typography.labelSmall, color = TextLow)
    }
}

@Composable
private fun AssistantSettingsDialog(
    hasKey: Boolean,
    model: AssistantModel,
    onSaveKey: (String) -> Unit,
    onClearKey: () -> Unit,
    onModel: (AssistantModel) -> Unit,
    onDismiss: () -> Unit
) {
    var newKey by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        shape = RoundedCornerShape(24.dp),
        title = { Text("Cài đặt trợ lý", style = MaterialTheme.typography.titleMedium, color = TextHi) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Mẫu Claude", style = MaterialTheme.typography.labelMedium, color = TextLow)
                AssistantModel.entries.forEach { option ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onModel(option) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = option == model,
                            onClick = { onModel(option) },
                            colors = RadioButtonDefaults.colors(selectedColor = ClaudeTint)
                        )
                        Column {
                            Text(option.label, style = MaterialTheme.typography.bodyMedium, color = TextHi)
                            Text(option.hint, style = MaterialTheme.typography.labelSmall, color = TextLow)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Line)
                Spacer(Modifier.height(12.dp))
                Text(
                    if (hasKey) "Khoá API: đã lưu trên máy" else "Khoá API: chưa có",
                    style = MaterialTheme.typography.labelMedium,
                    color = if (hasKey) Good else Warn
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = newKey,
                    onValueChange = { newKey = it.trim() },
                    label = { Text(if (hasKey) "Thay khoá mới" else "Dán khoá API") },
                    placeholder = { Text("sk-ant-...") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    shape = RoundedCornerShape(14.dp),
                    colors = appTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row {
                    TextButton(
                        onClick = {
                            onSaveKey(newKey)
                            newKey = ""
                        },
                        enabled = newKey.length >= 20
                    ) {
                        Text("Lưu khoá", color = if (newKey.length >= 20) ClaudeTint else TextLow)
                    }
                    if (hasKey) {
                        TextButton(onClick = onClearKey) { Text("Xoá khoá", color = Danger) }
                    }
                }
                Spacer(Modifier.height(4.dp))
                InfoNote(
                    "Nếu Claude Opus hoặc Sonnet từ chối vì bộ lọc an toàn, máy chủ sẽ tự chuyển sang một mẫu dự phòng phù hợp."
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Xong", color = ClaudeTint, fontWeight = FontWeight.SemiBold) }
        }
    )
}

/** Anh nho xem truoc (doc tu thu vien anh cua may, thu nho cho nhe). */
@Composable
private fun Thumbnail(uri: Uri, size: Int) {
    val context = LocalContext.current
    val bitmap by produceState<ImageBitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val resolver = context.contentResolver
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
                var sample = 1
                while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 256) sample *= 2
                resolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                }?.asImageBitmap()
            }.getOrNull()
        }
    }
    Box(
        Modifier
            .size(size.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Surface3),
        contentAlignment = Alignment.Center
    ) {
        val image = bitmap
        if (image != null) {
            Image(image, contentDescription = "Ảnh đính kèm", contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
        } else {
            CircularProgressIndicator(color = TextLow, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
        }
    }
}

/** Hien **dam** va dong bat dau bang "- " thanh "•" (Claude thinh thoang dung). */
private fun simpleMarkdown(text: String): AnnotatedString = buildAnnotatedString {
    text.lines().forEachIndexed { index, rawLine ->
        if (index > 0) append("\n")
        var line = rawLine
        val trimmed = line.trimStart()
        if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
            line = "• " + trimmed.substring(2)
        } else if (trimmed.startsWith("#")) {
            line = trimmed.trimStart('#').trimStart()
        }
        var rest = line
        while (true) {
            val start = rest.indexOf("**")
            val end = if (start >= 0) rest.indexOf("**", start + 2) else -1
            if (start < 0 || end < 0) {
                append(rest)
                break
            }
            append(rest.substring(0, start))
            withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(rest.substring(start + 2, end)) }
            rest = rest.substring(end + 2)
        }
    }
}

