package com.dgnl.taskflow

import android.app.Application
import com.dgnl.taskflow.assistant.AssistantController
import com.dgnl.taskflow.data.TaskRepository
import com.dgnl.taskflow.notify.Notifications
import com.dgnl.taskflow.notify.ReminderScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class TaskFlowApp : Application() {

    /** Pham vi chay nen cua ca app (song cung tien trinh). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    lateinit var repository: TaskRepository
        private set

    lateinit var reminders: ReminderScheduler
        private set

    /** Tro ly Claude: chi tao khi mo man hinh tro ly lan dau. */
    val assistant: AssistantController by lazy { AssistantController(this, repository, appScope) }

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        repository = TaskRepository(this, appScope)
        reminders = ReminderScheduler(this)
        runCatching { Notifications.ensureChannels(this) }

        // Moi khi du lieu doi (them/sua/xoa viec, doi gio, danh dau xong...) thi dat lai bao thuc.
        appScope.launch {
            repository.awaitLoaded()
            repository.state
                .map { it.boards }
                .distinctUntilChanged()
                .debounce(300)
                .collect { boards -> runCatching { reminders.sync(boards) } }
        }
    }
}
