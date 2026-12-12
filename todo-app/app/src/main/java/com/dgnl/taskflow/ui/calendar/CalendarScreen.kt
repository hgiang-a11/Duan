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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.geometry.Size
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
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.data.formatMinuteOfDay
import com.dgnl.taskflow.data.timeRangeText
import com.dgnl.taskflow.ui.common.TextPromptDialog
import com.dgnl.taskflow.ui.theme.Danger
import com.dgnl.taskflow.ui.theme.Ink
import com.dgnl.taskflow.ui.theme.Line
import com.dgnl.taskflow.ui.theme.LineSoft
import com.dgnl.taskflow.ui.theme.Surface1
import com.dgnl.taskflow.ui.theme.Surface2
import com.dgnl.taskflow.ui.theme.TextHi
import com.dgnl.taskflow.ui.theme.TextLow
import com.dgnl.taskflow.ui.theme.TextMid
import com.dgnl.taskflow.ui.theme.accentAt
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime

/*
 * Man hinh lich tuan, dung theo kieu "Thoi khoa bieu dang tuan" cua cong thong tin sinh vien:
 *  - lich nam gon trong mot khung co tieu de "LỊCH DẠNG TUẦN";
 *  - phia tren la o chon tuan "Tuần 50 [từ ngày 07/12/2026 đến ngày 13/12/2026]";
 *  - cot xanh hai ben ghi gio; hang "Thứ 2 (07/12)" o tren va lap lai o hang cuoi;
 *  - o goc co mui ten "←" / "→" de lui/tien mot tuan;
 *  - chu nho de thay ca 7 ngay tren mot man hinh (co the doi sang 5 ngay, chu to hon).
 */

private val HeaderBlue = Color(0xFF1C56B0)
private val HeaderBlueDark = Color(0xFF173F80)
private val FrameBorder = Color(0xFF2B4F8C)
private val TodayGreen = Color(0xFF1F9D57)
private val ConflictYellow = Color(0xFFF2C94C)
private val SundayRed = Color(0xFFFF8E8E)
private val GridBackground = Color(0xFF0C0F15)
private val TimeBlue = Color(0xFFB9D3FF)

private val SideWidth = 30.dp
private val HeaderHeight = 34.dp
private val DeadlineHeight = 24.dp
private val HourHeight = 44.dp

/** So ngay hien vua man hinh: 7 (chu nho, ca tuan) hoac 5 (chu to hon, keo ngang de xem T7, CN). */
enum class CalendarZoom(val visibleDays: Int, val label: String) {
    WEEK(7, "7 ngày"),
    FIVE(5, "5 ngày")
}

@Composable
fun CalendarScreen(
    boards: List<Board>,
    /** Tao danh sach moi (khi chua co danh sach nao), tra ve id cua no. */
    onCreateBoard: (name: String, accent: Int) -> String,
    weekStart: Long,
    onWeekChange: (Long) -> Unit,
    onBack: () -> Unit,
    onOpenTask: (Board, Task) -> Unit,
    onCreateTask: (boardId: String, day: Long, startMinute: Int) -> Unit,
    initialZoom: CalendarZoom = CalendarZoom.WEEK
) {
    val now = rememberMinuteTicker()
    val today = remember(now) { LocalDate.now().toEpochDay() }
    val nowMinute = remember(now) { LocalTime.now().let { it.hour * 60 + it.minute } }
    val days = remember(weekStart) { (0 until 7).map { weekStart + it } }
    val todayIndex = days.indexOf(today)

    var zoom by rememberSaveable { mutableStateOf(initialZoom) }
    var monthPicker by rememberSaveable { mutableStateOf(false) }
    var weekMenu by remember { mutableStateOf(false) }
    var pendingSlot by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var askNewBoard by rememberSaveable { mutableStateOf(false) }

    val itemsByDay = remember(boards, weekStart) { days.map { day -> itemsForDay(boards, day) } }
    val placedByDay = remember(itemsByDay) { itemsByDay.map { layoutDay(it) } }
    val deadlinesByDay = remember(boards, weekStart) { days.map { day -> deadlinesForDay(boards, day) } }
    val window = remember(itemsByDay) { visibleHourWindow(itemsByDay) }
    val weekCount = itemsByDay.sumOf { it.size }

    val pageScroll = rememberScrollState()
    val hScroll = rememberScrollState()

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
        // ---- Thanh tren cung ----
        Row(
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Quay lại", tint = TextMid)
            }
            Text(
                "Lịch",
                style = MaterialTheme.typography.titleLarge,
                color = TextHi,
                modifier = Modifier.weight(1f)
            )
            SmallChip(
                text = "Hôm nay",
                highlighted = todayIndex < 0,
                onClick = { onWeekChange(weekStartOf(today)) }
            )
        }

        // ---- Trang cuon doc, lich nam trong mot khung ----
        Column(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(pageScroll)
                .padding(start = 10.dp, end = 10.dp, top = 2.dp, bottom = 16.dp)
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Surface1)
                    .border(1.dp, FrameBorder, RoundedCornerShape(14.dp))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                // Tieu de khung
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.DateRange, null, tint = accentAt(0), modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "LỊCH DẠNG TUẦN",
                        color = TextHi,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.3.sp,
                        maxLines = 1,
                        modifier = Modifier.weight(1f)
                    )
                    ZoomToggle(zoom = zoom, onChange = { zoom = it })
                }
                Box(
                    Modifier
                        .padding(top = 9.dp, bottom = 10.dp)
                        .fillMaxWidth()
                        .height(1.dp)
                        .background(FrameBorder.copy(alpha = 0.7f))
                )

                // O chon tuan (chi lay phan tuan, khong co phan hoc ky)
                WeekSelector(
                    weekStart = weekStart,
                    today = today,
                    expanded = weekMenu,
                    onExpandedChange = { weekMenu = it },
                    onPick = onWeekChange,
                    onOpenMonthPicker = { monthPicker = true }
                )
                Spacer(Modifier.height(10.dp))

                TimetableGrid(
                    days = days,
                    today = today,
                    todayIndex = todayIndex,
                    nowMinute = nowMinute,
                    placedByDay = placedByDay,
                    deadlinesByDay = deadlinesByDay,
                    window = window,
                    zoom = zoom,
                    hScroll = hScroll,
                    onPrevWeek = { onWeekChange(weekStart - 7) },
                    onNextWeek = { onWeekChange(weekStart + 7) },
                    onTapSlot = { dayIndex, minute -> requestCreate(days[dayIndex], minute) },
                    onOpenTask = onOpenTask
                )

                Text(
                    text = (if (weekCount > 0) "$weekCount việc có giờ trong tuần · " else "Tuần này chưa có việc có giờ · ") +
                        "Chạm vào ô trống để thêm việc vào đúng giờ đó.",
                    color = TextLow,
                    fontSize = 11.sp,
                    lineHeight = 14.sp,
                    modifier = Modifier.padding(start = 4.dp, end = 4.dp, top = 8.dp)
                )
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
                val id = onCreateBoard(name, accent)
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

/** Nhan cua mot ngay: ("Thứ 2", "(07/12)") hoac ban gon ("T2", "07/12") khi cot hep. */
private fun dayLabel(day: Long, short: Boolean): Pair<String, String> {
    val index = weekdayIndex(day)
    return if (short) {
        VN_WEEKDAYS_SHORT[index] to dayMonthText(day)
    } else {
        VN_WEEKDAYS[index] to "(${dayMonthText(day)})"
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

/** Hai nut "7 ngày" | "5 ngày" dinh lien nhau, nut dang chon to mau. */
@Composable
private fun ZoomToggle(zoom: CalendarZoom, onChange: (CalendarZoom) -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, Line, RoundedCornerShape(8.dp))
    ) {
        CalendarZoom.entries.forEach { option ->
            val selected = option == zoom
            Box(
                Modifier
                    .background(if (selected) HeaderBlue else Surface2)
                    .clickable { onChange(option) }
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            ) {
                Text(
                    text = option.label,
                    fontSize = 11.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (selected) Color.White else TextMid
                )
            }
        }
    }
}

/**
 * O chon tuan giong thoi khoa bieu: "Tuần 50 [từ ngày 07/12/2026 đến ngày 13/12/2026]" ▾.
 * Bam vao de chon nhanh cac tuan lan can, hoac mo lich thang.
 */
@Composable
private fun WeekSelector(
    weekStart: Long,
    today: Long,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onPick: (Long) -> Unit,
    onOpenMonthPicker: () -> Unit
) {
    val thisWeek = weekStartOf(today)
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(Surface2)
                .border(1.dp, Line, RoundedCornerShape(8.dp))
                .clickable { onExpandedChange(true) }
                .padding(start = 10.dp, end = 4.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = weekSelectorLabel(weekStart),
                color = TextHi,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(Icons.Filled.ArrowDropDown, "Chọn tuần", tint = TextLow)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { onExpandedChange(false) },
            modifier = Modifier
                .background(Surface2)
                .heightIn(max = 420.dp)
        ) {
            DropdownMenuItem(
                text = { Text("Chọn trên lịch tháng…", fontSize = 13.sp, color = accentAt(0)) },
                leadingIcon = { Icon(Icons.Filled.DateRange, null, tint = accentAt(0), modifier = Modifier.size(18.dp)) },
                onClick = {
                    onExpandedChange(false)
                    onOpenMonthPicker()
                }
            )
            // Tuan dang xem nam gan dau danh sach de khong phai cuon moi thay.
            for (offset in -3..12) {
                val start = weekStart + offset * 7L
                val selected = offset == 0
                DropdownMenuItem(
                    text = {
                        Text(
                            text = weekSelectorLabel(start) + if (start == thisWeek) "  · tuần này" else "",
                            fontSize = 12.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (selected) TextHi else TextMid
                        )
                    },
                    trailingIcon = if (selected) {
                        { Icon(Icons.Filled.Check, null, tint = accentAt(0), modifier = Modifier.size(16.dp)) }
                    } else {
                        null
                    },
                    onClick = {
                        onExpandedChange(false)
                        onPick(start)
                    }
                )
            }
        }
    }
}

/** Bang lich: cot gio hai ben, hang ngay o tren va duoi, cac viec ve theo gio. */
@Composable
private fun TimetableGrid(
    days: List<Long>,
    today: Long,
    todayIndex: Int,
    nowMinute: Int,
    placedByDay: List<List<PlacedItem>>,
    deadlinesByDay: List<List<Pair<Board, Task>>>,
    window: HourWindow,
    zoom: CalendarZoom,
    hScroll: ScrollState,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit,
    onTapSlot: (dayIndex: Int, minute: Int) -> Unit,
    onOpenTask: (Board, Task) -> Unit
) {
    val density = LocalDensity.current
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .border(1.dp, HeaderBlueDark, RoundedCornerShape(8.dp))
    ) {
        val gridWidth = maxWidth - SideWidth * 2
        val dayWidth: Dp = gridWidth / zoom.visibleDays
        val short = dayWidth < 56.dp
        val hasDeadlines = deadlinesByDay.any { it.isNotEmpty() }

        // Che do 5 ngay: tu keo toi hom nay neu hom nay nam ngoai 5 cot dau.
        LaunchedEffect(days.first(), zoom) {
            val dayPx = with(density) { dayWidth.toPx() }
            val firstVisible = if (todayIndex >= zoom.visibleDays) todayIndex - zoom.visibleDays + 1 else 0
            hScroll.scrollTo((firstVisible * dayPx).toInt())
        }

        Column(
            Modifier
                .fillMaxWidth()
                .background(GridBackground)
        ) {
            DayHeaderRow(days, today, dayWidth, short, hScroll, onPrevWeek, onNextWeek)

            if (hasDeadlines) {
                Row(Modifier.fillMaxWidth().height(DeadlineHeight)) {
                    SideLabel("Hạn", DeadlineHeight)
                    Row(
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .horizontalScroll(hScroll)
                    ) {
                        deadlinesByDay.forEach { list -> DeadlineCell(list, dayWidth, onOpenTask) }
                    }
                    SideLabel("", DeadlineHeight)
                }
            }

            Row(Modifier.fillMaxWidth().height(HourHeight * window.hours)) {
                HourColumn(window)
                Box(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .horizontalScroll(hScroll)
                ) {
                    GridBody(
                        days = days,
                        todayIndex = todayIndex,
                        nowMinute = nowMinute,
                        placedByDay = placedByDay,
                        today = today,
                        dayWidth = dayWidth,
                        window = window,
                        narrow = short,
                        onTapSlot = onTapSlot,
                        onOpenTask = onOpenTask
                    )
                }
                HourColumn(window)
            }

            // Hang cuoi lap lai tieu de giong thoi khoa bieu.
            DayHeaderRow(days, today, dayWidth, short, hScroll, onPrevWeek, onNextWeek)
        }
    }
}

@Composable
private fun DayHeaderRow(
    days: List<Long>,
    today: Long,
    dayWidth: Dp,
    short: Boolean,
    scroll: ScrollState,
    onPrevWeek: () -> Unit,
    onNextWeek: () -> Unit
) {
    Row(Modifier.fillMaxWidth().height(HeaderHeight)) {
        CornerArrow(left = true, onClick = onPrevWeek)
        Row(
            Modifier
                .weight(1f)
                .fillMaxHeight()
                .horizontalScroll(scroll)
        ) {
            days.forEach { day -> DayHeaderCell(day, today, dayWidth, short) }
        }
        CornerArrow(left = false, onClick = onNextWeek)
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
            modifier = Modifier.size(20.dp)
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
        Text(text, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
private fun DayHeaderCell(day: Long, today: Long, dayWidth: Dp, short: Boolean) {
    val (name, date) = dayLabel(day, short)
    val isToday = day == today
    val isSunday = weekdayIndex(day) == 6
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
            fontSize = 10.sp,
            lineHeight = 12.sp,
            fontWeight = FontWeight.Bold,
            maxLines = 1
        )
        Text(
            text = date,
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 9.sp,
            lineHeight = 11.sp,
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
            .padding(horizontal = 2.dp, vertical = 3.dp),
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
                    .clip(RoundedCornerShape(4.dp))
                    .background(Danger.copy(alpha = if (done) 0.08f else 0.18f))
                    .clickable { onOpenTask(board, task) }
                    .padding(horizontal = 3.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Text(
                    text = task.title,
                    color = if (done) TextLow else TextHi,
                    fontSize = 9.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null
                )
            }
            if (list.size > 1) {
                Text(
                    "+${list.size - 1}",
                    color = TextMid,
                    fontSize = 9.sp,
                    modifier = Modifier.padding(start = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun HourColumn(window: HourWindow) {
    Column(Modifier.width(SideWidth)) {
        for (hour in window.first until window.last) {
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
                    fontSize = 9.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center,
                    maxLines = 1
                )
            }
        }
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
    window: HourWindow,
    narrow: Boolean,
    onTapSlot: (dayIndex: Int, minute: Int) -> Unit,
    onOpenTask: (Board, Task) -> Unit
) {
    val dash = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f)) }
    Box(
        Modifier
            .width(dayWidth * days.size)
            .height(HourHeight * window.hours)
            .drawBehind {
                val dayPx = dayWidth.toPx()
                val hourPx = HourHeight.toPx()
                if (todayIndex >= 0) {
                    drawRect(
                        color = TodayGreen.copy(alpha = 0.07f),
                        topLeft = Offset(todayIndex * dayPx, 0f),
                        size = Size(dayPx, size.height)
                    )
                }
                for (h in 0..window.hours) {
                    val y = h * hourPx
                    drawLine(Line, Offset(0f, y), Offset(size.width, y), 1.dp.toPx())
                    if (h < window.hours) {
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
            .pointerInput(days, dayWidth, window) {
                detectTapGestures { offset ->
                    val dayPx = dayWidth.toPx()
                    val halfHourPx = HourHeight.toPx() / 2f
                    val dayIndex = (offset.x / dayPx).toInt().coerceIn(0, days.lastIndex)
                    val minute = (window.startMinute + (offset.y / halfHourPx).toInt() * 30)
                        .coerceIn(window.startMinute, window.endMinute - 30)
                    onTapSlot(dayIndex, minute)
                }
            }
    ) {
        placedByDay.forEachIndexed { dayIndex, placed ->
            placed.forEach { p ->
                val columnWidth = dayWidth / p.columns
                val top = HourHeight * ((p.item.start - window.startMinute) / 60f)
                val visualMinutes = maxOf(p.item.end - p.item.start, 30)
                val height = HourHeight * (visualMinutes / 60f)
                EventBlock(
                    placed = p,
                    isToday = days[dayIndex] == today,
                    narrow = narrow || p.columns > 1,
                    modifier = Modifier
                        .offset(x = dayWidth * dayIndex + columnWidth * p.column, y = top)
                        .width(columnWidth)
                        .height(height)
                        .padding(1.dp),
                    onClick = { onOpenTask(p.item.board, p.item.task) }
                )
            }
        }

        // Vach do "bay gio".
        if (todayIndex >= 0 && nowMinute >= window.startMinute && nowMinute < window.endMinute) {
            val y = HourHeight * ((nowMinute - window.startMinute) / 60f)
            Box(
                Modifier
                    .offset(x = dayWidth * todayIndex, y = y - 1.dp)
                    .width(dayWidth)
                    .height(2.dp)
                    .background(Danger)
            )
            Box(
                Modifier
                    .offset(x = dayWidth * todayIndex - 3.dp, y = y - 4.dp)
                    .size(8.dp)
                    .background(Danger, CircleShape)
            )
        }
    }
}

@Composable
private fun EventBlock(
    placed: PlacedItem,
    isToday: Boolean,
    narrow: Boolean,
    modifier: Modifier,
    onClick: () -> Unit
) {
    val item = placed.item
    val task = item.task
    val accent = accentAt(item.board.accent)
    // Viec lap lai moi ngay: chi ngay hom nay moi biet da xong hay chua.
    val done = task.status == TaskStatus.DONE && (!item.repeating || isToday)
    val borderColor = if (placed.conflict) ConflictYellow else accent
    val small = TextStyle(fontSize = 9.sp, lineHeight = 11.sp)

    Box(
        modifier
            .alpha(if (done) 0.55f else 1f)
            .clip(RoundedCornerShape(4.dp))
            .background(accent.copy(alpha = 0.20f))
            .border(1.dp, borderColor.copy(alpha = 0.9f), RoundedCornerShape(4.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = if (narrow) 2.dp else 4.dp, vertical = 2.dp)
    ) {
        Column {
            Row(verticalAlignment = Alignment.Top) {
                if (done) {
                    Icon(
                        Icons.Filled.Check,
                        null,
                        tint = accent,
                        modifier = Modifier.size(10.dp).padding(top = 1.dp)
                    )
                    Spacer(Modifier.width(1.dp))
                }
                Text(
                    text = task.title.ifBlank { "(Chưa đặt tên)" },
                    style = small.copy(fontWeight = FontWeight.Bold),
                    color = TextHi,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = if (narrow) {
                        compactTimeRange(item.start, task.endMinute)
                    } else {
                        "Giờ: " + task.timeRangeText().orEmpty()
                    },
                    style = small,
                    color = TimeBlue,
                    maxLines = 2
                )
                if (!narrow && task.remindBefore != null) {
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.Filled.Notifications, null, tint = TimeBlue, modifier = Modifier.size(9.dp))
                }
                if (!narrow && item.repeating) {
                    Spacer(Modifier.width(2.dp))
                    Icon(Icons.Filled.Refresh, null, tint = TimeBlue, modifier = Modifier.size(9.dp))
                }
            }
            if (task.note.isNotBlank()) {
                Text(
                    text = task.note.trim(),
                    style = small,
                    color = TextMid,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (placed.conflict) {
                Text(
                    if (narrow) "Trùng" else "Trùng giờ",
                    style = small.copy(fontWeight = FontWeight.SemiBold),
                    color = ConflictYellow
                )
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
