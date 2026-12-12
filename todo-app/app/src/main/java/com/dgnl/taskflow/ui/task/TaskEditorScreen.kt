package com.dgnl.taskflow.ui.task

import android.Manifest
import android.app.AlarmManager
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dgnl.taskflow.data.MINUTES_PER_DAY
import com.dgnl.taskflow.data.Priority
import com.dgnl.taskflow.data.REMINDER_OPTIONS
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.data.formatDurationVi
import com.dgnl.taskflow.data.formatMinuteOfDay
import com.dgnl.taskflow.data.reminderLeadLabel
import com.dgnl.taskflow.notify.Notifications
import com.dgnl.taskflow.ui.board.priorityColor
import com.dgnl.taskflow.ui.board.statusColor
import com.dgnl.taskflow.ui.common.ConfirmDialog
import com.dgnl.taskflow.ui.common.appTextFieldColors
import com.dgnl.taskflow.ui.common.epochDayToMillisUtc
import com.dgnl.taskflow.ui.common.formatDateTime
import com.dgnl.taskflow.ui.common.formatDay
import com.dgnl.taskflow.ui.common.millisUtcToEpochDay
import com.dgnl.taskflow.ui.common.todayEpochDay
import com.dgnl.taskflow.ui.theme.Danger
import com.dgnl.taskflow.ui.theme.Ink
import com.dgnl.taskflow.ui.theme.Line
import com.dgnl.taskflow.ui.theme.Surface1
import com.dgnl.taskflow.ui.theme.Surface2
import com.dgnl.taskflow.ui.theme.Surface3
import com.dgnl.taskflow.ui.theme.TextHi
import com.dgnl.taskflow.ui.theme.TextLow
import com.dgnl.taskflow.ui.theme.TextMid
import com.dgnl.taskflow.ui.theme.Warn
import kotlinx.coroutines.delay
import java.time.LocalTime

private const val NO_DATE = Long.MIN_VALUE
private const val NO_TIME = -1

/** Cac nut chon nhanh thoi luong (phut) sau khi da co gio bat dau. */
private val QUICK_DURATIONS = listOf(30, 45, 60, 90, 120, 180)

/**
 * Man hinh nhap/sua mot cong viec.
 *
 * Neu khong chon ngay bat dau thi mac dinh la ngay tao task (hom nay).
 */
@Composable
fun TaskEditorScreen(
    boardName: String,
    accent: Color,
    existing: Task?,
    defaultStatus: TaskStatus,
    repeatDaily: Boolean = false,
    presetDate: Long? = null,
    presetStartMinute: Int? = null,
    presetEndMinute: Int? = null,
    onSave: (Task) -> Unit,
    onDelete: () -> Unit,
    onClose: () -> Unit
) {
    val editing = existing != null

    var title by rememberSaveable(existing?.id) { mutableStateOf(existing?.title ?: "") }
    var note by rememberSaveable(existing?.id) { mutableStateOf(existing?.note ?: "") }
    var status by rememberSaveable(existing?.id) { mutableStateOf(existing?.status ?: defaultStatus) }
    var priority by rememberSaveable(existing?.id) { mutableStateOf(existing?.priority ?: Priority.NORMAL) }
    var startDate by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.startDate ?: presetDate ?: todayEpochDay())
    }
    var dueDate by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.dueDate ?: NO_DATE)
    }
    var startMinute by rememberSaveable(existing?.id) {
        mutableStateOf(if (existing != null) existing.startMinute ?: NO_TIME else presetStartMinute ?: NO_TIME)
    }
    var endMinute by rememberSaveable(existing?.id) {
        mutableStateOf(if (existing != null) existing.endMinute ?: NO_TIME else presetEndMinute ?: NO_TIME)
    }
    var remindBefore by rememberSaveable(existing?.id) {
        mutableStateOf(existing?.remindBefore ?: NO_TIME)
    }

    var pickingStart by rememberSaveable { mutableStateOf(false) }
    var pickingDue by rememberSaveable { mutableStateOf(false) }
    var pickingStartTime by rememberSaveable { mutableStateOf(false) }
    var pickingEndTime by rememberSaveable { mutableStateOf(false) }
    var reminderMenuOpen by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }

    // --- Quyen thong bao (Android 13+ phai xin) va bao thuc dung gio ---
    val context = LocalContext.current
    var permissionTick by remember { mutableIntStateOf(0) }
    var askedPermission by rememberSaveable { mutableStateOf(false) }
    val notifyLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        permissionTick++
    }
    val canNotify = remember(permissionTick) { Notifications.canPost(context) }
    val exactAlarms = remember(permissionTick) {
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() != false
    }
    // Nguoi dung co the vao Cai dat bat thong bao roi quay lai: kiem tra lai dinh ky.
    LaunchedEffect(remindBefore != NO_TIME) {
        while (remindBefore != NO_TIME) {
            delay(1500)
            permissionTick++
        }
    }
    fun requestNotifications() {
        val needsRuntime = Build.VERSION.SDK_INT >= 33 &&
            context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        if (needsRuntime && !askedPermission) {
            askedPermission = true
            notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }
        }
    }

    val scrollState = rememberScrollState()
    val timeValid = startMinute == NO_TIME || endMinute == NO_TIME || endMinute > startMinute
    val canSave = title.isNotBlank() && timeValid

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .imePadding()
    ) {
        // Thanh tieu de
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 10.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.Close, "Đóng", tint = TextMid)
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = if (editing) "Chỉnh sửa việc" else "Việc mới",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextHi
                )
                Text(
                    text = boardName,
                    style = MaterialTheme.typography.labelMedium,
                    color = TextLow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (editing) {
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Filled.Delete, "Xoá việc", tint = Danger)
                }
            }
        }

        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(scrollState)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(6.dp))

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 140) title = it },
                label = { Text("Tên việc") },
                placeholder = { Text("Ví dụ: Ôn tập chương 3") },
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(14.dp))

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 2000) note = it },
                label = { Text("Mô tả") },
                placeholder = { Text("Ghi chú chi tiết, các bước cần làm...") },
                shape = RoundedCornerShape(14.dp),
                colors = appTextFieldColors(),
                minLines = 4,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(22.dp))
            SectionTitle("Trạng thái")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TaskStatus.entries.forEach { option ->
                    val selected = option == status
                    val tint = statusColor(option)
                    Box(
                        Modifier
                            .weight(1f)
                            .background(
                                color = if (selected) tint.copy(alpha = 0.16f) else Surface1,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) tint.copy(alpha = 0.7f) else Line,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { status = option }
                            .padding(vertical = 11.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                Modifier
                                    .size(7.dp)
                                    .background(tint, CircleShape)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) tint else TextMid,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle("Mức ưu tiên")
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Priority.entries.forEach { option ->
                    val selected = option == priority
                    val tint = priorityColor(option)
                    Box(
                        Modifier
                            .weight(1f)
                            .background(
                                color = if (selected) tint.copy(alpha = 0.16f) else Surface1,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .border(
                                width = 1.dp,
                                color = if (selected) tint.copy(alpha = 0.7f) else Line,
                                shape = RoundedCornerShape(12.dp)
                            )
                            .clickable { priority = option }
                            .padding(vertical = 10.dp, horizontal = 2.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = option.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) tint else TextMid,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(22.dp))
            SectionTitle("Thời gian")
            Spacer(Modifier.height(10.dp))

            if (repeatDaily) {
                NoticeLine(
                    icon = Icons.Filled.Refresh,
                    text = "Danh sách này lặp lại mỗi ngày: đúng 0h việc tự quay về \"Chưa làm\". " +
                        "Nếu có giờ, việc hiện trên lịch và nhắc mỗi ngày từ ngày bắt đầu.",
                    color = accent
                )
                Spacer(Modifier.height(10.dp))
            }

            DateRow(
                label = if (repeatDaily) "Lặp từ ngày" else "Ngày bắt đầu",
                value = formatDay(startDate),
                hint = if (existing == null && !repeatDaily) "Mặc định là ngày tạo việc" else null,
                accent = accent,
                onClick = { pickingStart = true }
            )
            Spacer(Modifier.height(10.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TimeBox(
                    label = "Giờ bắt đầu",
                    minute = startMinute,
                    accent = accent,
                    enabled = true,
                    onClick = { pickingStartTime = true },
                    onClear = if (startMinute != NO_TIME) {
                        {
                            startMinute = NO_TIME
                            endMinute = NO_TIME
                            remindBefore = NO_TIME
                        }
                    } else {
                        null
                    },
                    modifier = Modifier.weight(1f)
                )
                TimeBox(
                    label = "Giờ kết thúc",
                    minute = endMinute,
                    accent = accent,
                    enabled = startMinute != NO_TIME,
                    onClick = { pickingEndTime = true },
                    onClear = if (endMinute != NO_TIME) {
                        { endMinute = NO_TIME }
                    } else {
                        null
                    },
                    modifier = Modifier.weight(1f)
                )
            }

            if (startMinute != NO_TIME) {
                Spacer(Modifier.height(8.dp))
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    QUICK_DURATIONS.forEach { minutes ->
                        val target = startMinute + minutes
                        val selected = endMinute == target
                        val possible = target <= MINUTES_PER_DAY - 1
                        Box(
                            Modifier
                                .background(
                                    if (selected) accent.copy(alpha = 0.16f) else Surface1,
                                    RoundedCornerShape(9.dp)
                                )
                                .border(
                                    1.dp,
                                    if (selected) accent.copy(alpha = 0.7f) else Line,
                                    RoundedCornerShape(9.dp)
                                )
                                .clickable(enabled = possible) { endMinute = target }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = formatDurationVi(minutes.toLong()),
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    !possible -> TextLow.copy(alpha = 0.5f)
                                    selected -> accent
                                    else -> TextMid
                                }
                            )
                        }
                    }
                }
            }

            if (!timeValid) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Giờ kết thúc phải sau giờ bắt đầu.",
                    style = MaterialTheme.typography.labelMedium,
                    color = Danger
                )
            }

            Spacer(Modifier.height(10.dp))
            Box {
                FieldRow(
                    icon = Icons.Filled.Notifications,
                    label = "Nhắc nhở",
                    value = if (remindBefore == NO_TIME) "Không nhắc" else reminderLeadLabel(remindBefore),
                    hint = if (startMinute == NO_TIME) "Đặt giờ bắt đầu để bật nhắc nhở" else null,
                    accent = accent,
                    muted = remindBefore == NO_TIME,
                    enabled = startMinute != NO_TIME,
                    onClear = if (remindBefore != NO_TIME) {
                        { remindBefore = NO_TIME }
                    } else {
                        null
                    },
                    clearLabel = "Tắt nhắc nhở",
                    onClick = { reminderMenuOpen = true }
                )
                DropdownMenu(
                    expanded = reminderMenuOpen,
                    onDismissRequest = { reminderMenuOpen = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Không nhắc", color = TextMid) },
                        onClick = {
                            remindBefore = NO_TIME
                            reminderMenuOpen = false
                        }
                    )
                    REMINDER_OPTIONS.forEach { option ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    reminderLeadLabel(option),
                                    color = if (option == remindBefore) accent else TextHi
                                )
                            },
                            onClick = {
                                remindBefore = option
                                reminderMenuOpen = false
                                if (!Notifications.canPost(context)) requestNotifications()
                            }
                        )
                    }
                }
            }

            if (remindBefore != NO_TIME && !canNotify) {
                Spacer(Modifier.height(8.dp))
                NoticeLine(
                    icon = Icons.Filled.Warning,
                    text = "Thông báo của app đang tắt nên chưa nhắc được.",
                    color = Warn,
                    actionLabel = "Bật thông báo",
                    onAction = { requestNotifications() }
                )
            } else if (remindBefore != NO_TIME && !exactAlarms) {
                Spacer(Modifier.height(8.dp))
                NoticeLine(
                    icon = Icons.Filled.Warning,
                    text = "Máy đang tắt quyền báo thức đúng giờ, nhắc nhở có thể trễ vài phút.",
                    color = Warn,
                    actionLabel = "Mở cài đặt",
                    onAction = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            runCatching {
                                context.startActivity(
                                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                                        .setData(Uri.parse("package:" + context.packageName))
                                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                )
                            }
                        }
                    }
                )
            }

            Spacer(Modifier.height(10.dp))
            DateRow(
                label = if (repeatDaily) "Lặp đến ngày" else "Ngày đến hạn",
                value = if (dueDate == NO_DATE) {
                    if (repeatDaily) "Lặp mãi" else "Chưa đặt"
                } else {
                    formatDay(dueDate)
                },
                hint = null,
                accent = accent,
                muted = dueDate == NO_DATE,
                onClear = if (dueDate != NO_DATE) {
                    { dueDate = NO_DATE }
                } else {
                    null
                },
                onClick = { pickingDue = true }
            )

            if (dueDate != NO_DATE && dueDate < startDate) {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (repeatDaily) {
                        "Ngày kết thúc lặp đang sớm hơn ngày bắt đầu."
                    } else {
                        "Ngày đến hạn đang sớm hơn ngày bắt đầu."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = Danger
                )
            }

            if (existing != null) {
                Spacer(Modifier.height(22.dp))
                SectionTitle("Thông tin")
                Spacer(Modifier.height(8.dp))
                InfoLine("Tạo lúc", formatDateTime(existing.createdAt))
                InfoLine("Sửa lần cuối", formatDateTime(existing.updatedAt))
                existing.completedAt?.let { InfoLine("Hoàn thành", formatDateTime(it)) }
            }

            Spacer(Modifier.height(28.dp))
        }

        // Thanh luu
        Box(
            Modifier
                .fillMaxWidth()
                .background(Surface1)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = onClose,
                    colors = ButtonDefaults.textButtonColors(contentColor = TextMid)
                ) {
                    Text("Huỷ")
                }
                Spacer(Modifier.width(10.dp))
                Button(
                    onClick = {
                        val cleanTitle = title.trim()
                        val due = if (dueDate == NO_DATE) null else dueDate
                        val sMin = startMinute.takeIf { it != NO_TIME }
                        val eMin = endMinute.takeIf { sMin != null && it != NO_TIME && it > sMin }
                        val remind = remindBefore.takeIf { sMin != null && it != NO_TIME }
                        val result = existing?.copy(
                            title = cleanTitle,
                            note = note.trim(),
                            status = status,
                            priority = priority,
                            startDate = startDate,
                            dueDate = due,
                            startMinute = sMin,
                            endMinute = eMin,
                            remindBefore = remind
                        ) ?: Task(
                            title = cleanTitle,
                            note = note.trim(),
                            status = status,
                            priority = priority,
                            startDate = startDate,
                            dueDate = due,
                            startMinute = sMin,
                            endMinute = eMin,
                            remindBefore = remind
                        )
                        onSave(result)
                    },
                    enabled = canSave,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = Color(0xFF05070C),
                        disabledContainerColor = Surface3,
                        disabledContentColor = TextLow
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Filled.Check, null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (editing) "Lưu thay đổi" else "Tạo việc",
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }

    if (pickingStart) {
        DayPickerDialog(
            initial = startDate,
            title = "Chọn ngày bắt đầu",
            onPick = {
                startDate = it
                pickingStart = false
            },
            onClear = null,
            onDismiss = { pickingStart = false }
        )
    }

    if (pickingDue) {
        DayPickerDialog(
            initial = if (dueDate == NO_DATE) null else dueDate,
            title = "Chọn ngày đến hạn",
            onPick = {
                dueDate = it
                pickingDue = false
            },
            onClear = {
                dueDate = NO_DATE
                pickingDue = false
            },
            onDismiss = { pickingDue = false }
        )
    }

    if (pickingStartTime) {
        TimePickDialog(
            title = "Giờ bắt đầu",
            initialMinute = if (startMinute != NO_TIME) startMinute else nextRoundHour(),
            accent = accent,
            onPick = { picked ->
                // Giu nguyen thoi luong cu khi doi gio bat dau.
                if (endMinute != NO_TIME && startMinute != NO_TIME) {
                    val duration = endMinute - startMinute
                    val shifted = picked + duration
                    endMinute = if (duration > 0 && shifted <= MINUTES_PER_DAY - 1) shifted else NO_TIME
                } else if (endMinute != NO_TIME && endMinute <= picked) {
                    endMinute = NO_TIME
                }
                startMinute = picked
                pickingStartTime = false
            },
            onDismiss = { pickingStartTime = false }
        )
    }

    if (pickingEndTime) {
        TimePickDialog(
            title = "Giờ kết thúc",
            initialMinute = when {
                endMinute != NO_TIME -> endMinute
                startMinute != NO_TIME -> (startMinute + 60).coerceAtMost(MINUTES_PER_DAY - 1)
                else -> nextRoundHour()
            },
            accent = accent,
            onPick = { picked ->
                endMinute = picked
                pickingEndTime = false
            },
            onDismiss = { pickingEndTime = false }
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Xoá việc này?",
            message = "\"${existing?.title.orEmpty()}\" sẽ bị xoá khỏi danh sách.",
            onConfirm = {
                confirmDelete = false
                onDelete()
            },
            onDismiss = { confirmDelete = false }
        )
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelSmall,
        color = TextLow
    )
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = TextLow,
            modifier = Modifier.width(110.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = TextMid
        )
    }
}

@Composable
private fun DateRow(
    label: String,
    value: String,
    hint: String?,
    accent: Color,
    onClick: () -> Unit,
    muted: Boolean = false,
    onClear: (() -> Unit)? = null
) {
    FieldRow(
        icon = Icons.Filled.DateRange,
        label = label,
        value = value,
        hint = hint,
        accent = accent,
        onClick = onClick,
        muted = muted,
        onClear = onClear,
        clearLabel = "Bỏ ngày"
    )
}

@Composable
private fun FieldRow(
    icon: ImageVector,
    label: String,
    value: String,
    hint: String?,
    accent: Color,
    onClick: () -> Unit,
    muted: Boolean = false,
    enabled: Boolean = true,
    onClear: (() -> Unit)? = null,
    clearLabel: String = "Bỏ"
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(Surface1, RoundedCornerShape(14.dp))
            .border(1.dp, Line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (muted || !enabled) TextLow else accent,
            modifier = Modifier.size(18.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextLow)
            Spacer(Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = if (muted || !enabled) TextLow else TextHi
            )
            if (hint != null) {
                Spacer(Modifier.height(2.dp))
                Text(hint, style = MaterialTheme.typography.labelSmall, color = TextLow)
            }
        }
        if (onClear != null) {
            IconButton(onClick = onClear) {
                Icon(Icons.Filled.Close, clearLabel, tint = TextLow, modifier = Modifier.size(18.dp))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DayPickerDialog(
    initial: Long?,
    title: String,
    onPick: (Long) -> Unit,
    onClear: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val state = rememberDatePickerState(
        initialSelectedDateMillis = initial?.let { epochDayToMillisUtc(it) }
    )
    DatePickerDialog(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(24.dp),
        colors = DatePickerDefaults.colors(containerColor = Surface2),
        confirmButton = {
            TextButton(
                onClick = {
                    val picked = state.selectedDateMillis
                    if (picked != null) onPick(millisUtcToEpochDay(picked)) else onDismiss()
                }
            ) {
                Text("Chọn", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            Row {
                if (onClear != null) {
                    TextButton(
                        onClick = onClear,
                        colors = ButtonDefaults.textButtonColors(contentColor = Danger)
                    ) {
                        Text("Bỏ hạn")
                    }
                }
                TextButton(
                    onClick = onDismiss,
                    colors = ButtonDefaults.textButtonColors(contentColor = TextMid)
                ) {
                    Text("Huỷ")
                }
            }
        }
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = TextMid,
            modifier = Modifier.padding(start = 24.dp, top = 16.dp)
        )
        DatePicker(
            state = state,
            title = null,
            showModeToggle = true,
            colors = DatePickerDefaults.colors(containerColor = Surface2)
        )
    }
}

/** O chon gio (bat dau / ket thuc). */
@Composable
private fun TimeBox(
    label: String,
    minute: Int,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    onClear: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val empty = minute == NO_TIME
    Row(
        modifier
            .background(Surface1, RoundedCornerShape(14.dp))
            .border(1.dp, if (!empty && enabled) accent.copy(alpha = 0.45f) else Line, RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = TextLow, maxLines = 1)
            Spacer(Modifier.height(2.dp))
            Text(
                text = if (empty) "--:--" else formatMinuteOfDay(minute),
                style = MaterialTheme.typography.titleMedium,
                color = when {
                    !enabled -> TextLow.copy(alpha = 0.6f)
                    empty -> TextLow
                    else -> TextHi
                }
            )
        }
        if (onClear != null && enabled) {
            IconButton(onClick = onClear, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Filled.Close, "Bỏ $label", tint = TextLow, modifier = Modifier.size(16.dp))
            }
        }
    }
}

/** Dong thong tin / canh bao nho, co the kem mot nut. */
@Composable
private fun NoticeLine(
    icon: ImageVector,
    text: String,
    color: Color,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(
        Modifier
            .fillMaxWidth()
            .background(color.copy(alpha = 0.08f), RoundedCornerShape(12.dp))
            .border(1.dp, color.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = TextMid,
            modifier = Modifier.weight(1f)
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                colors = ButtonDefaults.textButtonColors(contentColor = color)
            ) {
                Text(actionLabel, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

/** Gio tron ke tiep tinh tu bay gio (vi du 14:20 -> 15:00), dung lam goi y khi chon gio. */
private fun nextRoundHour(): Int {
    val now = LocalTime.now()
    return ((now.hour + 1) * 60).coerceAtMost(MINUTES_PER_DAY - 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimePickDialog(
    title: String,
    initialMinute: Int,
    accent: Color,
    onPick: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val state = rememberTimePickerState(
        initialHour = initialMinute / 60,
        initialMinute = initialMinute % 60,
        is24Hour = true
    )
    var typing by rememberSaveable { mutableStateOf(false) }
    val colors = TimePickerDefaults.colors(
        clockDialColor = Surface3,
        selectorColor = accent,
        containerColor = Surface2,
        timeSelectorSelectedContainerColor = accent.copy(alpha = 0.22f),
        timeSelectorUnselectedContainerColor = Surface3,
        timeSelectorSelectedContentColor = TextHi,
        timeSelectorUnselectedContentColor = TextMid
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = TextHi, modifier = Modifier.weight(1f))
                TextButton(
                    onClick = { typing = !typing },
                    colors = ButtonDefaults.textButtonColors(contentColor = accent)
                ) {
                    Text(if (typing) "Đồng hồ" else "Nhập số")
                }
            }
        },
        text = {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                if (typing) {
                    TimeInput(state = state, colors = colors)
                } else {
                    TimePicker(state = state, colors = colors)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(state.hour * 60 + state.minute) }) {
                Text("Chọn", fontWeight = FontWeight.SemiBold, color = accent)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = TextMid)
            ) {
                Text("Huỷ")
            }
        }
    )
}
