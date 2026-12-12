package com.dgnl.taskflow

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.dgnl.taskflow.ui.OpenRequest
import com.dgnl.taskflow.ui.TaskFlowRoot
import com.dgnl.taskflow.ui.theme.TaskFlowTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val app by lazy { application as TaskFlowApp }

    /** Yeu cau mo mot man hinh cu the (vi du bam vao thong bao nhac viec). */
    private val openRequest = MutableStateFlow<OpenRequest?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) handleIntent(intent)
        setContent {
            TaskFlowTheme {
                val request by openRequest.collectAsState()
                TaskFlowRoot(
                    repository = app.repository,
                    assistant = { app.assistant },
                    openRequest = request,
                    onOpenRequestHandled = { openRequest.value = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        // Neu bao thuc 0h bi lo (vi du app bi buoc dung) thi dat lai ngay khi mo app.
        app.repository.runDailyResets()
    }

    override fun onStop() {
        super.onStop()
        // Ghi ngay du lieu xuong may khi app chuyen sang chay nen.
        app.repository.flush()
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) return
        when (intent.action) {
            ACTION_OPEN_TASK -> {
                val taskId = intent.getStringExtra(EXTRA_TASK_ID) ?: return
                openRequest.value = OpenRequest.Task(intent.getStringExtra(EXTRA_BOARD_ID), taskId)
            }
        }
    }

    companion object {
        const val ACTION_OPEN_TASK = "com.dgnl.taskflow.action.OPEN_TASK"
        const val EXTRA_BOARD_ID = "board_id"
        const val EXTRA_TASK_ID = "task_id"
    }
}
