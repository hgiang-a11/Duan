package com.dgnl.taskflow

import android.app.Application
import com.dgnl.taskflow.data.TaskRepository
import com.dgnl.taskflow.notify.Notifications
import com.dgnl.taskflow.notify.ReminderScheduler
import com.dgnl.taskflow.widget.WidgetUpdater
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

    @OptIn(FlowPreview::class)
    override fun onCreate() {
        super.onCreate()
        repository = TaskRepository(this, appScope)
        reminders = ReminderScheduler(this)
        runCatching { Notifications.ensureChannels(this) }

        // Moi khi du lieu doi (them/sua/xoa viec, doi gio, danh dau xong...) thi dat lai bao thuc
        // va ve lai cac tien ich tren man hinh chinh.
        appScope.launch {
            repository.awaitLoaded()
            repository.state
                .map { it.boards }
                .distinctUntilChanged()
                .debounce(300)
                .collect { boards ->
                    runCatching { reminders.sync(boards) }
                    runCatching { WidgetUpdater.refreshAll(this@TaskFlowApp) }
                }
        }
    }
}
