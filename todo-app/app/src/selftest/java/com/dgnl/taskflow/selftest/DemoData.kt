package com.dgnl.taskflow.selftest

import com.dgnl.taskflow.TaskFlowApp
import com.dgnl.taskflow.data.Board
import com.dgnl.taskflow.data.Priority
import com.dgnl.taskflow.data.Task
import com.dgnl.taskflow.data.TaskStatus
import com.dgnl.taskflow.ui.calendar.weekStartOf
import java.time.LocalDateTime
import java.time.ZoneId

/** Du lieu mau (chi dung trong ban selftest) de chup man hinh va thu nhac viec. */
object DemoData {

    /** Ten viec dung de thu thong bao: nhac sau khoang 1 phut. */
    const val REMINDER_TITLE = "Nhắc thử"

    suspend fun seed(app: TaskFlowApp): String {
        val repository = app.repository
        repository.awaitLoaded()
        val now = LocalDateTime.now(ZoneId.systemDefault())
        val today = now.toLocalDate().toEpochDay()
        val monday = weekStartOf(today)
        val millis = System.currentTimeMillis()

        // Thoi khoa bieu tuan nay va tuan sau (de tien ich "Lịch sắp tới" co cac ngay tiep theo).
        val classes = ArrayList<Task>()
        for (week in 0..1) {
            val start = monday + 7L * week
            classes += Task(
                title = "Mỹ thuật cơ bản",
                note = "Mã: MUL13149 · Nhóm: 02 · Phòng: 2A08",
                startDate = start,
                startMinute = 7 * 60,
                endMinute = 9 * 60 + 30,
                remindBefore = 15
            )
            classes += Task(title = "Lập trình Android", note = "Phòng: 2B12", startDate = start + 1, startMinute = 13 * 60, endMinute = 15 * 60 + 30, remindBefore = 30)
            classes += Task(title = "Toán rời rạc", note = "Phòng: 2A15", startDate = start + 2, startMinute = 9 * 60 + 45, endMinute = 11 * 60 + 15)
            classes += Task(title = "Tiếng Anh 2", note = "Phòng: 2E04", startDate = start + 3, startMinute = 7 * 60, endMinute = 8 * 60 + 30)
            classes += Task(title = "Cơ sở dữ liệu", note = "Phòng: 2B21", startDate = start + 4, startMinute = 13 * 60, endMinute = 16 * 60 + 15)
        }
        classes += Task(title = "Nộp báo cáo thực tập", startDate = monday, dueDate = monday + 4, priority = Priority.HIGH)
        classes += Task(title = "Nộp bài tập lớn", startDate = monday, dueDate = today + 3, priority = Priority.HIGH)
        val school = Board(name = "Lịch học", accent = 0, tasks = classes)
        val morning = Board(
            name = "Buổi sáng",
            accent = 2,
            repeatDaily = true,
            lastResetDay = today,
            tasks = listOf(
                Task(title = "Tập thể dục", startDate = monday - 7, startMinute = 6 * 60 + 15, endMinute = 6 * 60 + 45, remindBefore = 5),
                Task(title = "Ăn sáng", startDate = monday - 7, startMinute = 7 * 60, endMinute = 7 * 60 + 20),
                Task(title = "Dậy sớm", startDate = monday - 7, startMinute = 6 * 60, endMinute = 6 * 60 + 10, status = TaskStatus.DONE, completedAt = millis)
            )
        )
        val soon = now.plusMinutes(2)
        val personal = Board(
            name = "Việc cá nhân",
            accent = 3,
            tasks = listOf(
                Task(title = "Họp nhóm đồ án", note = "Thư viện tầng 2", startDate = monday + 2, startMinute = 10 * 60 + 30, endMinute = 11 * 60 + 30, remindBefore = 10),
                Task(
                    title = REMINDER_TITLE,
                    note = "Kiểm tra thông báo nhắc việc",
                    startDate = soon.toLocalDate().toEpochDay(),
                    startMinute = soon.hour * 60 + soon.minute,
                    remindBefore = 1
                ),
                Task(title = "Mua sách giáo trình", priority = Priority.HIGH),
                Task(title = "Gọi điện về nhà", status = TaskStatus.DOING),
                Task(title = "Dọn phòng", status = TaskStatus.DONE, completedAt = millis)
            )
        )
        repository.transformBoards { listOf(school, morning, personal) }
        repository.flushNow()
        return "3 boards, reminder at ${soon.toLocalTime().withSecond(0).withNano(0)}"
    }
}
