package com.dgnl.taskflow.ui.calendar

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.MINUTES_PER_DAY
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskRepository
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.data.formatMinuteOfDay
import com.dgnl.taskflow.data.timeRangeText
import com.dgnl.taskflow.ui.common.TextPromptDialog
import com.dgnl.taskflow.ui.theme.Danger
import com.dgnl.taskflow.ui.theme.Ink
import com.dgnl.taskflow.ui.theme.Line
import com.dgnl.taskflow.ui.theme.LineSoft
import com.dgnl.taskflow.ui.theme.Surface2
import com.dgnl.taskflow.ui.theme.TextHi
import com.dgnl.taskflow.ui.theme.TextLow
import com.dgnl.taskflow.ui.theme.TextMid
import com.dgnl.taskflow.ui.theme.accentAt
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/*
 * Man hinh lich tuan, dung theo kieu "thoi khoa bieu dang tuan":
 *  - cot xanh hai ben ghi gio, hang tieu de "Thu 2 (22/02)"...;
 *  - o goc trai/phai co mui ten "←" / "→" de lui/tien mot tuan (o ca hang dau va hang cuoi);
 *  - moi viec co gio la mot o xanh nhat vien xanh, ghi ten, gio va ghi chu;
 *  - viec trung gio vien vang ("Trùng giờ").
 */

private val HeaderBlue = Color(0xFF1C56B0)
private val HeaderBlueDark = Color(0xFF173F80)
private val TodayGreen = Color(0xFF1F9D57)
private val ConflictYellow = Color(0xFFF2C94C)
private val SundayRed = Color(0xFFFF8E8E)
private val GridBackground = Color(0xFF0C0F15)

private val SideWidth = 46.dp
private val HeaderHeight = 44.dp
private val DeadlineHeight = 30.dp
private val HourHeight = 58.dp

private val VN_WEEKDAYS = listOf("Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ Nhật")
private val VN_WEEKDAYS_SHORT = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

@Composable
fun CalendarScreen(
    boards: List<Board>,
    repository: TaskRepository,
    weekStart: Long,
    onWeekChange: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenTask: (Board, Task) -> Unit,
    onCreateTask: (boardId: String, day: Long, startMinute: Int) -> Unit
) {
    val now = rememberMinuteTicker()
    val today = remember(now) { LocalDate.now().toEpochDay() }
    val nowMinute = remember(now) { LocalTime.now().let { it.hour * 60 + it.minute } }
    val days = remember(weekStart) { (0 until 7).map { weekStart + it } }
    val todayIndex = days.indexOf(today)

    var compact by rememberSaveable { mutableStateOf(false) }
    var monthPicker by rememberSaveable { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var askNewBoard by rememberSaveable { mutableStateOf(false) }

    val placedByDay = remember(boards, weekStart) {
        days.map { day -> layoutDay(itemsForDay(boards, day)) }
    }
    val deadlinesByDay = remember(boards, weekStart) { days.map { day -> deadlinesForDay(boards, day) } }
    val hasDeadlines = deadlinesByDay.any { it.isNotEmpty() }
    val weekCount = placedByDay.sumOf { it.size }

    val hScroll = rememberScrollState()
    val vScroll = rememberScrollState()
    val density = LocalDensity.current

    fun requestCreate(day: Long, minute: Int) {
        when (boards.size) {
            0 -> {
                pendingSlot = day to minute
                askNewBoard = true
            }
            1 -> onCreateTask(boards.first().id, day, minute)
            else -> pendingSlot = day to minute
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Ink)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // ---- Thanh tren cung (toi gian) ----
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = TextMid)
            }
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { monthPicker = true }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Lịch", style = MaterialTheme.typography.titleLarge, color = TextHi)
                    Icon(Icons.Filled.ArrowDropDown, "Chọn tuần", tint = TextLow)
                }
                Text(
                    text = weekRangeText(weekStart) + if (weekCount > 0) " · $weekCount việc có giờ" else "",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextLow,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            SmallChip(
                text = if (compact) "Cả tuần" else "3 ngày",
                onClick = { compact = !compact }
            )
            Spacer(Modifier.width(6.dp))
            SmallChip(
                text = "Hôm nay",
                highlighted = todayIndex < 0,
                onClick = { onWeekChange(weekStartOf(today)) }
            )
        }

        // ---- O lich ----
        BoxWithConstraints(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(start = 6.dp, end = 6.dp, bottom = 6.dp)
                .clip(RoundedCornerShape(10.dp))
                .border(1.dp, HeaderBlueDark, RoundedCornerShape(10.dp))
        ) {
            val gridWidth = maxWidth - SideWidth * 2
            val dayWidth: Dp = if (compact) {
                gridWidth / 7
            } else {
                maxOf(gridWidth / 3, 96.dp).coerceAtMost(gridWidth)
            }
            val shortLabels = dayWidth < 78.dp

            // Tu cuon toi hom nay / gio dau tien co viec moi khi doi tuan hoac doi kieu xem.
            LaunchedEffect(weekStart, compact) {
                val dayPx = with(density) { dayWidth.toPx() }
                val hourPx = with(density) { HourHeight.toPx() }
                hScroll.scrollTo(if (todayIndex > 0 && !compact) (todayIndex * dayPx).toInt() else 0)
                val firstStart = placedByDay.flatten().minOfOrNull { it.item.start }
                val targetMinute = when {
                    todayIndex >= 0 -> (nowMinute - 60).coerceAtLeast(0)
                    firstStart != null -> (firstStart - 30).coerceAtLeast(0)
                    else -> 7 * 60
                }
                vScroll.scrollTo((targetMinute / 60f * hourPx).toInt())
            }

            Column(Modifier.fillMaxSize().background(GridBackground)) {
                // Hang tieu de: ← | Thu 2 (22/02) ... | →
                Row(Modifier.fillMaxWidth().height(HeaderHeight)) {
                    CornerArrow(left = true, onClick = { onWeekChange(weekStart - 7) })
                    DayHeaderRow(
                        days = days,
                        today = today,
                        dayWidth = dayWidth,
                        short = shortLabels,
                        scroll = hScroll,
                        modifier = Modifier.weight(1f)
                    )
                    CornerArrow(left = false, onClick = { onWeekChange(weekStart + 7) })
                }

                if (hasDeadlines) {
                    Row(Modifier.fillMaxWidth().height(DeadlineHeight)) {
                        SideLabel("Hạn", DeadlineHeight)
                        Row(
                            Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .horizontalScroll(hScroll)
                        ) {
                            deadlinesByDay.forEach { list ->
                                DeadlineCell(list, dayWidth, onOpenTask)
                            }
                        }
                        SideLabel("", DeadlineHeight)
                    }
                }

                Row(Modifier.weight(1f).fillMaxWidth()) {
                    HourColumn(
                        scroll = vScroll,
                        left = true,
                        onFooterClick = { onWeekChange(weekStart - 7) }
                    )
                    Box(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(vScroll)
                            .horizontalScroll(hScroll)
                    ) {
                        Column {
                            GridBody(
                                days = days,
                                todayIndex = todayIndex,
                                nowMinute = nowMinute,
                                placedByDay = placedByDay,
                                today = today,
                                dayWidth = dayWidth,
                                compact = compact,
                                onTapSlot = { dayIndex, minute -> requestCreate(days[dayIndex], minute) },
                                onOpenTask = onOpenTask
                            )
                            // Hang cuoi lap lai tieu de giong thoi khoa bieu.
                            Row(Modifier.height(HeaderHeight)) {
                                days.forEach { day ->
                                    DayHeaderCell(day, today, dayWidth, shortLabels)
                                }
                            }
                        }
                    }
                    HourColumn(
                        scroll = vScroll,
                        left = false,
                        onFooterClick = { onWeekChange(weekStart + 7) }
                    )
                }
            }
        }
    }

    if (monthPicker) {
        MonthPickerDialog(
            boards = boards,
            selectedWeekStart = weekStart,
            today = today,
            onPick = { day ->
                onWeekChange(weekStartOf(day))
                monthPicker = false
            },
            onDismiss = { monthPicker = false }
        )
    }

    val slot = pendingSlot
    if (slot != null && !askNewBoard && boards.size > 1) {
        BoardChooserDialog(
            boards = boards,
            day = slot.first,
            minute = slot.second,
            onPick = { board ->
                pendingSlot = null
                onCreateTask(board.id, slot.first, slot.second)
            },
            onNewBoard = { askNewBoard = true },
            onDismiss = { pendingSlot = null }
        )
    }

    if (askNewBoard) {
        TextPromptDialog(
            title = "Danh sách mới",
            label = "Tên danh sách (ví dụ: Lịch học)",
            initialValue = if (boards.isEmpty()) "Lịch học" else "",
            confirmLabel = "Tạo",
            accent = boards.size % 7,
            onConfirm = { name, accent ->
                askNewBoard = false
                val id = repository.createBoard(name, accent)
                val target = pendingSlot
                pendingSlot = null
                if (target != null) onCreateTask(id, target.first, target.second)
            },
            onDismiss = {
                askNewBoard = false
                if (boards.isEmpty()) pendingSlot = null
            }
        )
    }
}

/** Gio hien tai, cap nhat moi phut (de ve vach "bay gio" va doi ngay luc 0h). */
@Composable
private fun rememberMinuteTicker(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            val current = System.currentTimeMillis()
            delay(60_000 - current % 60_000 + 50)
            now = System.currentTimeMillis()
        }
    }
    return now
}

private fun weekRangeText(weekStart: Long): String {
    val a = LocalDate.ofEpochDay(weekStart)
    val b = LocalDate.ofEpochDay(weekStart + 6)
    fun two(n: Int) = if (n < 10) "0$n" else "$n"
    return "Tuần ${two(a.dayOfMonth)}/${two(a.monthValue)} – ${two(b.dayOfMonth)}/${two(b.monthValue)}/${b.year}"
}

private fun dayLabel(day: Long, short: Boolean): Pair<String, String> {
    val date = LocalDate.ofEpochDay(day)
    val index = date.dayOfWeek.value - 1
    fun two(n: Int) = if (n < 10) "0$n" else "$n"
    return if (short) {
        VN_WEEKDAYS_SHORT[index] to "${two(date.dayOfMonth)}/${two(date.monthValue)}"
    } else {
        VN_WEEKDAYS[index] to "(${two(date.dayOfMonth)}/${two(date.monthValue)})"
    }
}

@Composable
private fun SmallChip(text: String, onClick: () -> Unit, highlighted: Boolean = false) {
    Box(
        Modifier
            .clip(RoundedCornerShape(9.dp))
            .background(if (highlighted) HeaderBlue else Surface2)
            .border(1.dp, if (highlighted) HeaderBlue else Line, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 6.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlighted) Color.White else TextMid
        )
    }
}

@Composable
private fun CornerArrow(left: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .width(SideWidth)
            .fillMaxHeight()
            .background(HeaderBlueDark)
            .clickable(onClickLabel = if (left) "Tuần trước" else "Tuần sau", onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (left) {
                Icons.AutoMirrored.Filled.KeyboardArrowLeft
            } else {
                Icons.AutoMirrored.Filled.KeyboardArrowRight
            },
            contentDescription = if (left) "Tuần trước" else "Tuần sau",
            tint = Color.White,
            modifier = Modifier.size(26.dp)
        )
    }
}

@Composable
private fun SideLabel(text: String, height: Dp) {
    Box(
        Modifier
            .width(SideWidth)
            .height(height)
            .background(HeaderBlue),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DayHeaderRow(
    days: List<Long>,
    today: Long,
    dayWidth: Dp,
    short: Boolean,
    scroll: ScrollState,
    modifier: Modifier = Modifier
) {
    Row(
        modifier
            .fillMaxHeight()
            .horizontalScroll(scroll)
    ) {
        days.forEach { day -> DayHeaderCell(day, today, dayWidth, short) }
    }
}

@Composable
private fun DayHeaderCell(day: Long, today: Long, dayWidth: Dp, short: Boolean) {
    val (name, date) = dayLabel(day, short)
    val isToday = day == today
    val isSunday = LocalDate.ofEpochDay(day).dayOfWeek.value == 7
    Column(
        Modifier
            .width(dayWidth)
            .fillMaxHeight()
            .background(if (isToday) TodayGreen else HeaderBlue)
            .drawBehind {
                drawLine(
                    color = HeaderBlueDark,
                    start = Offset(size.width, 0f),
                    end = Offset(size.width, size.height),
                    strokeWidth = 1.dp.toPx()
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = name,
            color = if (isSunday && !isToday) SundayRed else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = date,
            color = Color.White.copy(alpha = 0.85f),
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun DeadlineCell(list: List<Pair<Board, Task>>, dayWidth: Dp, onOpenTask: (Board, Task) -> Unit) {
    Row(
        Modifier
            .width(dayWidth)
            .fillMaxHeight()
            .drawBehind {
                drawLine(Line, Offset(size.width, 0f), Offset(size.width, size.height), 1.dp.toPx())
                drawLine(Line, Offset(0f, size.height), Offset(size.width, size.height), 1.dp.toPx())
            }
            .padding(horizontal = 3.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val first = list.firstOrNull()
        if (first != null) {
            val (board, task) = first
            val done = task.status == TaskStatus.DONE
            Box(
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(RoundedCornerShape(5.dp))
                    .background(Danger.copy(alpha = if (done) 0.08f else 0.18f))
                    .clickable { onOpenTask(board, task) }
                    .padding(horizontal = 4.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = task.title,
                    color = if (done) TextLow else TextHi,
                    fontSize = 10.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null
                )
            }
            if (list.size > 1) {
                Text(
                    "+${list.size - 1}",
                    color = TextMid,
                    fontSize = 10.sp,
                    modifier = Modifier.padding(start = 3.dp)
                )
            }
        }
    }
}

@Composable
private fun HourColumn(scroll: ScrollState, left: Boolean, onFooterClick: () -> Unit) {
    Column(
        Modifier
            .width(SideWidth)
            .fillMaxHeight()
            .verticalScroll(scroll)
    ) {
        for (hour in 0 until 24) {
            Box(
                Modifier
                    .width(SideWidth)
                    .height(HourHeight)
                    .background(HeaderBlue)
                    .drawBehind {
                        drawLine(
                            color = HeaderBlueDark,
                            start = Offset(0f, size.height),
                            end = Offset(size.width, size.height),
                            strokeWidth = 1.dp.toPx()
                        )
                    },
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = formatMinuteOfDay(hour * 60),
                    color = Color.White,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
            }
        }
        CornerArrow(left = left, onClick = onFooterClick)
    }
}

@Composable
private fun GridBody(
    days: List<Long>,
    todayIndex: Int,
    nowMinute: Int,
    placedByDay: List<List<PlacedItem>>,
    today: Long,
    dayWidth: Dp,
    compact: Boolean,
    onTapSlot: (dayIndex: Int, minute: Int) -> Unit,
    onOpenTask: (Board, Task) -> Unit
) {
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
    Box(
        Modifier
            .width(dayWidth * days.size)
            .height(HourHeight * 24)
            .drawBehind {
                val dayPx = dayWidth.toPx()
                val hourPx = HourHeight.toPx()
                if (todayIndex >= 0) {
                    drawRect(
                        color = TodayGreen.copy(alpha = 0.07f),
                        topLeft = Offset(todayIndex * dayPx, 0f),
                        size = androidx.compose.ui.geometry.Size(dayPx, size.height)
                    )
                }
                for (h in 0..24) {
                    val y = h * hourPx
                    drawLine(Line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    if (h < 24) {
                        drawLine(
                            LineSoft,
                            Offset(0f, y + hourPx / 2f),
                            Offset(size.width, y + hourPx / 2f),
                            1.dp.toPx(),
                            pathEffect = dash
                        )
                    }
                }
                for (d in 0..days.size) {
                    val x = d * dayPx
                    drawLine(Line, Offset(x, 0f), Offset(x, size.height), 1.dp.toPx())
                }
            }
            .pointerInput(days, dayWidth) {
                detectTapGestures { offset ->
                    val dayPx = dayWidth.toPx()
                    val halfHourPx = HourHeight.toPx() / 2f
                    val dayIndex = (offset.x / dayPx).toInt().coerceIn(0, days.lastIndex)
                    val minute = ((offset.y / halfHourPx).toInt() * 30).coerceIn(0, MINUTES_PER_DAY - 30)
                    onTapSlot(dayIndex, minute)
                }
            }
    ) {
        placedByDay.forEachIndexed { dayIndex, placed ->
            placed.forEach { p ->
                val columnWidth = dayWidth / p.columns
                val top = HourHeight * (p.item.start / 60f)
                val visualMinutes = maxOf(p.item.end - p.item.start, 30)
                val height = HourHeight * (visualMinutes / 60f)
                EventBlock(
                    placed = p,
                    isToday = days[dayIndex] == today,
                    compact = compact,
                    modifier = Modifier
                        .offset(x = dayWidth * dayIndex + columnWidth * p.column, y = top)
                        .width(columnWidth)
                        .height(height)
                        .padding(1.5.dp),
                    onClick = { onOpenTask(p.item.board, p.item.task) }
                )
            }
        }

        // Vach do "bay gio".
        if (todayIndex >= 0) {
            val y = HourHeight * (nowMinute / 60f)
            Box(
                Modifier
                    .offset(x = dayWidth * todayIndex, y = y - 1.dp)
                    .width(dayWidth)
                    .height(2.dp)
                    .background(Danger)
            )
            Box(
                Modifier
                    .offset(x = dayWidth * todayIndex - 4.dp, y = y - 5.dp)
                    .size(10.dp)
                    .background(Danger, CircleShape)
            )
        }
    }
}

@Composable
private fun EventBlock(
    placed: PlacedItem,
    isToday: Boolean,
    compact: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val item = placed.item
    val task = item.task
    val accent = accentAt(item.board.accent)
    // Viec lap lai moi ngay: chi ngay hom nay moi biet da xong hay chua.
    val done = task.status == TaskStatus.DONE && (!item.repeating || isToday)
    val borderColor = if (placed.conflict) ConflictYellow else accent
    val small = TextStyle(fontSize = if (compact) 9.sp else 10.sp, lineHeight = if (compact) 11.sp else 12.sp)

    Box(
        modifier
            .alpha(if (done) 0.55f else 1f)
            .clip(RoundedCornerShape(5.dp))
            .background(accent.copy(alpha = 0.20f))
            .border(1.dp, borderColor.copy(alpha = 0.9f), RoundedCornerShape(5.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (compact) 3.dp else 5.dp, vertical = 3.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                if (done) {
                    Icon(
                        Icons.Filled.Check,
                        null,
                        tint = accent,
                        modifier = Modifier.size(11.dp).padding(top = 1.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                }
                Text(
                    text = task.title.ifBlank { "(Chưa đặt tên)" },
                    style = small.copy(fontWeight = FontWeight.Bold),
                    color = TextHi,
                    maxLines = if (compact) 4 else 2,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            if (!compact) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "Giờ: " + task.timeRangeText().orEmpty(),
                        style = small,
                        color = Color(0xFFB9D3FF),
                        maxLines = 1,
                        overflow = TextOverflow.Clip
                    )
                    if (task.remindBefore != null) {
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Filled.Notifications, null, tint = Color(0xFFB9D3FF), modifier = Modifier.size(9.dp))
                    }
                    if (item.repeating) {
                        Spacer(Modifier.width(2.dp))
                        Icon(Icons.Filled.Refresh, null, tint = Color(0xFFB9D3FF), modifier = Modifier.size(9.dp))
                    }
                }
                if (task.note.isNotBlank()) {
                    Text(
                        text = task.note.trim(),
                        style = small,
                        color = TextMid,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (placed.conflict) {
                    Text("Trùng giờ", style = small.copy(fontWeight = FontWeight.SemiBold), color = ConflictYellow)
                }
            }
        }
    }
}

@Composable
private fun BoardChooserDialog(
    boards: List<Board>,
    day: Long,
    minute: Int,
    onPick: (Board) -> Unit,
    onNewBoard: () -> Unit,
    onDismiss: () -> Unit
) {
    val (name, date) = dayLabel(day, short = false)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        shape = RoundedCornerShape(24.dp),
        title = {
            Column {
                Text("Thêm việc vào danh sách nào?", style = MaterialTheme.typography.titleMedium, color = TextHi)
                Text(
                    "$name $date lúc ${formatMinuteOfDay(minute)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextLow
                )
            }
        },
        text = {
            LazyColumn(Modifier.height((boards.size.coerceAtMost(6) * 52).dp)) {
                items(boards, key = { it.id }) { board ->
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onPick(board) }
                            .padding(horizontal = 8.dp, vertical = 13.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(10.dp).background(accentAt(board.accent), CircleShape))
                        Spacer(Modifier.width(12.dp))
                        Text(
                            board.name,
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextHi,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        if (board.repeatDaily) {
                            Icon(Icons.Filled.Refresh, "Lặp mỗi ngày", tint = TextLow, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onNewBoard) {
                Icon(Icons.Filled.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Danh sách mới")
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

/**
 * Lich thang de chon tuan, theo kieu "Tiến trình học tập": T2..CN (CN mau do),
 * hom nay la vong tron xanh la, ngay ngoai thang mo di, tuan dang xem duoc to nen.
 */
@Composable
private fun MonthPickerDialog(
    boards: List<Board>,
    selectedWeekStart: Long,
    today: Long,
    onPick: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    var anchor by rememberSaveable { mutableLongStateOf(selectedWeekStart + 3) }
    val anchorDate = LocalDate.ofEpochDay(anchor)
    val cells = remember(anchor) { monthGrid(anchor) }
    val busyDays = remember(boards, anchor) {
        cells.filter { day -> itemsForDay(boards, day).isNotEmpty() }.toHashSet()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Surface2,
        shape = RoundedCornerShape(24.dp),
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = anchorDate.minusMonths(1).toEpochDay() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Tháng trước", tint = TextMid)
                }
                Text(
                    text = "Tháng ${anchorDate.monthValue}/${anchorDate.year}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextHi,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { anchor = anchorDate.plusMonths(1).toEpochDay() }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Tháng sau", tint = TextMid)
                }
            }
        },
        text = {
            Column(Modifier.fillMaxWidth()) {
                Row(Modifier.fillMaxWidth()) {
                    VN_WEEKDAYS_SHORT.forEachIndexed { i, label ->
                        Text(
                            text = label,
                            color = if (i == 6) Danger else TextMid,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f).padding(vertical = 6.dp)
                        )
                    }
                }
                cells.chunked(7).forEach { week ->
                    val selected = week.first() == selectedWeekStart
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) HeaderBlue.copy(alpha = 0.28f) else Color.Transparent)
                    ) {
                        week.forEachIndexed { i, day ->
                            val date = LocalDate.ofEpochDay(day)
                            val inMonth = date.monthValue == anchorDate.monthValue
                            val isToday = day == today
                            Box(
                                Modifier
                                    .weight(1f)
                                    .height(40.dp)
                                    .clickable { onPick(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    Modifier
                                        .size(30.dp)
                                        .background(if (isToday) TodayGreen else Color.Transparent, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = date.dayOfMonth.toString(),
                                        fontSize = 13.sp,
                                        fontWeight = if (isToday) FontWeight.Bold else FontWeight.Normal,
                                        color = when {
                                            isToday -> Color.White
                                            !inMonth -> TextLow.copy(alpha = 0.55f)
                                            i == 6 -> Danger
                                            else -> TextHi
                                        }
                                    )
                                }
                                if (day in busyDays && !isToday) {
                                    Box(
                                        Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 3.dp)
                                            .size(4.dp)
                                            .background(accentAt(0), CircleShape)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPick(today) }) {
                Text("Hôm nay", fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                colors = ButtonDefaults.textButtonColors(contentColor = TextMid)
            ) {
                Text("Đóng")
            }
        }
    )
}
