package com.dgnl.taskflow.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dgnl.taskflow.assistant.AssistantController
import com.dgnl.taskflow.data.TaskRepository
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.ui.assistant.AssistantScreen
import com.dgnl.taskflow.ui.board.BoardScreen
import com.dgnl.taskflow.ui.calendar.CalendarScreen
import com.dgnl.taskflow.ui.calendar.weekStartOf
import com.dgnl.taskflow.ui.home.HomeScreen
import com.dgnl.taskflow.ui.task.TaskEditorScreen
import com.dgnl.taskflow.ui.theme.Ink
import com.dgnl.taskflow.ui.theme.accentAt
import kotlinx.coroutines.delay
import java.time.LocalDate

/** Cac man hinh cua app. */
sealed interface Screen {
    data object Home : Screen
    data class BoardView(val boardId: String) : Screen
    data class Editor(
        val boardId: String,
        val taskId: String?,
        val defaultStatus: TaskStatus,
        /** Dien san khi tao viec tu o lich: ngay va gio bat dau/ket thuc. */
        val presetDate: Long? = null,
        val presetStart: Int? = null,
        val presetEnd: Int? = null
    ) : Screen
    data object Calendar : Screen
    data object Assistant : Screen
}

/** Yeu cau mo thang mot man hinh tu ben ngoai (vi du bam vao thong bao). */
sealed interface OpenRequest {
    data class Task(val boardId: String?, val taskId: String) : OpenRequest
}

private fun depthOf(screen: Screen): Int = when (screen) {
    Screen.Home -> 0
    is Screen.BoardView, Screen.Calendar, Screen.Assistant -> 1
    is Screen.Editor -> 2
}

private fun boardOf(screen: Screen): String? = when (screen) {
    is Screen.BoardView -> screen.boardId
    is Screen.Editor -> screen.boardId
    else -> null
}

@Composable
fun TaskFlowRoot(
    repository: TaskRepository,
    /** Tro ly Claude, chi tao khi mo man hinh tro ly lan dau. */
    assistant: () -> AssistantController,
    openRequest: OpenRequest? = null,
    onOpenRequestHandled: () -> Unit = {}
) {
    val state by repository.state.collectAsStateWithLifecycle()
    var stack by remember { mutableStateOf<List<Screen>>(listOf(Screen.Home)) }
    val current = stack.last()
    // Giu trang thai (bo loc, vi tri cuon...) cua man hinh khi mo man hinh khac roi quay lai.
    val stateHolder = rememberSaveableStateHolder()
    var calendarWeek by rememberSaveable { mutableLongStateOf(weekStartOf(LocalDate.now().toEpochDay())) }

    fun push(screen: Screen) {
        stack = stack + screen
    }

    fun pop() {
        if (stack.size <= 1) return
        val popped = stack.last()
        stack = stack.dropLast(1)
        // Man hinh sua viec luon mo moi lai tu dau.
        if (popped is Screen.Editor) stateHolder.removeState(popped.toString())
    }

    BackHandler(enabled = stack.size > 1) { pop() }

    // App dang mo qua 0h: dat lai cac danh sach lap lai moi ngay ngay luc doi ngay.
    LaunchedEffect(Unit) {
        var lastDay = LocalDate.now().toEpochDay()
        while (true) {
            val now = System.currentTimeMillis()
            delay(60_000 - now % 60_000 + 50)
            val today = LocalDate.now().toEpochDay()
            if (today != lastDay) {
                lastDay = today
                repository.runDailyResets()
            }
        }
    }

    // Mo thang mot viec (tu thong bao nhac viec).
    LaunchedEffect(openRequest, state.loaded) {
        val request = openRequest ?: return@LaunchedEffect
        if (!state.loaded) return@LaunchedEffect
        when (request) {
            is OpenRequest.Task -> {
                val found = repository.findTask(request.taskId)
                if (found != null) {
                    val (board, task) = found
                    stack.filterIsInstance<Screen.Editor>().forEach { stateHolder.removeState(it.toString()) }
                    stack = listOf(
                        Screen.Home,
                        Screen.BoardView(board.id),
                        Screen.Editor(board.id, task.id, task.status)
                    )
                }
            }
        }
        onOpenRequestHandled()
    }

    // Neu danh sach dang mo bi xoa thi tro ve trang chu.
    LaunchedEffect(state.boards, current) {
        val boardId = boardOf(current)
        if (boardId != null && state.boards.none { it.id == boardId }) {
            stack = listOf(Screen.Home)
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Ink)
    ) {
        if (!state.loaded) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(
                    color = accentAt(0),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(34.dp)
                )
            }
        } else {
            AnimatedContent(
                targetState = current,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    val forward = depthOf(targetState) >= depthOf(initialState)
                    if (forward) {
                        (slideInHorizontally(tween(260)) { full -> full / 3 } + fadeIn(tween(200)))
                            .togetherWith(fadeOut(tween(150)))
                    } else {
                        fadeIn(tween(200)).togetherWith(
                            slideOutHorizontally(tween(260)) { full -> full / 3 } + fadeOut(tween(190))
                        )
                    }
                },
                label = "screen"
            ) { screen ->
                stateHolder.SaveableStateProvider(screen.toString()) {
                    when (screen) {
                        Screen.Home -> HomeScreen(
                            boards = state.boards,
                            repository = repository,
                            onOpenBoard = { boardId -> push(Screen.BoardView(boardId)) },
                            onOpenCalendar = { push(Screen.Calendar) },
                            onOpenAssistant = { push(Screen.Assistant) }
                        )

                        is Screen.BoardView -> {
                            val board = state.boards.firstOrNull { it.id == screen.boardId }
                            if (board != null) {
                                BoardScreen(
                                    board = board,
                                    repository = repository,
                                    onBack = { pop() },
                                    onCreateTask = { status ->
                                        push(Screen.Editor(board.id, null, status))
                                    },
                                    onOpenTask = { task ->
                                        push(Screen.Editor(board.id, task.id, task.status))
                                    },
                                    onBoardDeleted = {
                                        repository.deleteBoard(board.id)
                                        stack = listOf(Screen.Home)
                                    }
                                )
                            }
                        }

                        Screen.Calendar -> CalendarScreen(
                            boards = state.boards,
                            repository = repository,
                            weekStart = calendarWeek,
                            onWeekChange = { calendarWeek = it },
                            onBack = { pop() },
                            onOpenTask = { board, task ->
                                push(Screen.Editor(board.id, task.id, task.status))
                            },
                            onCreateTask = { boardId, day, minute ->
                                push(
                                    Screen.Editor(
                                        boardId = boardId,
                                        taskId = null,
                                        defaultStatus = TaskStatus.TODO,
                                        presetDate = day,
                                        presetStart = minute,
                                        presetEnd = (minute + 60).coerceAtMost(23 * 60 + 59)
                                    )
                                )
                            }
                        )

                        Screen.Assistant -> AssistantScreen(
                            controller = remember { assistant() },
                            onBack = { pop() },
                            onOpenTask = { boardId, taskId ->
                                val board = state.boards.firstOrNull { it.id == boardId }
                                val task = board?.tasks?.firstOrNull { it.id == taskId }
                                if (board != null && task != null) {
                                    push(Screen.Editor(board.id, task.id, task.status))
                                }
                            }
                        )

                        is Screen.Editor -> {
                            val board = state.boards.firstOrNull { it.id == screen.boardId }
                            if (board != null) {
                                val existing = screen.taskId?.let { id ->
                                    board.tasks.firstOrNull { it.id == id }
                                }
                                TaskEditorScreen(
                                    boardName = board.name,
                                    accent = accentAt(board.accent),
                                    existing = existing,
                                    defaultStatus = screen.defaultStatus,
                                    repeatDaily = board.repeatDaily,
                                    presetDate = screen.presetDate,
                                    presetStartMinute = screen.presetStart,
                                    presetEndMinute = screen.presetEnd,
                                    onSave = { task ->
                                        if (existing == null) {
                                            repository.addTask(board.id, task)
                                        } else {
                                            repository.updateTask(board.id, task)
                                        }
                                        pop()
                                    },
                                    onDelete = {
                                        if (existing != null) {
                                            repository.deleteTask(board.id, existing.id)
                                        }
                                        pop()
                                    },
                                    onClose = { pop() }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
