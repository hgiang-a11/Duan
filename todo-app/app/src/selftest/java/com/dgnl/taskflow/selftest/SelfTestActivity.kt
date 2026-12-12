package com.dgnl.taskflow.selftest

import android.app.Activity
import android.appwidget.AppWidgetHost
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import com.dgnl.taskflow.TaskFlowApp
import com.dgnl.taskflow.widget.AgendaWidgetProvider
import com.dgnl.taskflow.widget.WeekWidgetProvider
import com.dgnl.taskflow.widget.WidgetUpdater
import kotlinx.coroutines.launch

/**
 * Man hinh tu kiem tra, CHI co trong ban "selftest" (khong co trong APK phat hanh).
 * GitHub Actions mo man hinh nay tren may ao:
 *  - mode=seed   : nap du lieu mau de chup man hinh va thu thong bao nhac viec.
 *  - mode=widgets: dat thu hai tien ich man hinh chinh (2x2 va 4x2) ngay tren man hinh nay
 *                  de chup lai (can lenh "adb shell appwidget grantbind" truoc).
 * Ket qua ghi vao logcat voi the "TaskFlowSelfTest".
 */
class SelfTestActivity : Activity() {

    private var host: AppWidgetHost? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_SEED
        if (mode == MODE_WIDGETS) {
            showWidgets()
            return
        }

        val status = TextView(this).apply {
            textSize = 15f
            setPadding(48, 120, 48, 48)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(7, 8, 11))
            text = "TaskFlow self-test…"
        }
        setContentView(status)

        val app = application as TaskFlowApp
        app.appScope.launch {
            val line = try {
                val summary = when (mode) {
                    MODE_SEED -> DemoData.seed(app)
                    else -> throw IllegalArgumentException("mode không hợp lệ: $mode")
                }
                "SELFTEST OK $mode: $summary"
            } catch (e: Throwable) {
                "SELFTEST FAIL $mode: " + Log.getStackTraceString(e)
            }
            line.lines().forEach { Log.i(TAG, it) }
            runOnUiThread { status.text = line }
        }
    }

    /** Dat hai tien ich len man hinh nay giong nhu tren man hinh chinh cua dien thoai. */
    private fun showWidgets() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.rgb(38, 56, 82)) // gia lam hinh nen
            setPadding(dp(14), dp(36), dp(14), dp(14))
        }
        root.addView(TextView(this).apply {
            text = "Tiện ích TaskFlow: Lịch sắp tới (2x2) và Lịch tuần (4x2)"
            setTextColor(Color.WHITE)
            textSize = 13f
        })
        setContentView(root)

        val line = try {
            val manager = AppWidgetManager.getInstance(this)
            val widgetHost = AppWidgetHost(this, HOST_ID).also { host = it }
            widgetHost.startListening()
            val specs: List<Triple<Class<out AppWidgetProvider>, Int, Int>> = listOf(
                Triple(AgendaWidgetProvider::class.java, dp(184), dp(200)),
                Triple(WeekWidgetProvider::class.java, ViewGroup.LayoutParams.MATCH_PARENT, dp(200))
            )
            val problems = ArrayList<String>()
            specs.forEach { (provider, width, height) ->
                val id = widgetHost.allocateAppWidgetId()
                if (!manager.bindAppWidgetIdIfAllowed(id, ComponentName(this, provider))) {
                    widgetHost.deleteAppWidgetId(id)
                    problems += "không gắn được ${provider.simpleName}"
                    return@forEach
                }
                val info = manager.getAppWidgetInfo(id)
                if (info == null) {
                    problems += "không đọc được thông tin ${provider.simpleName}"
                    return@forEach
                }
                val view = widgetHost.createView(this, id, info)
                root.addView(view, LinearLayout.LayoutParams(width, height).apply { topMargin = dp(14) })
            }
            WidgetUpdater.refreshAll(this)
            if (problems.isEmpty()) "SELFTEST OK widgets: 2 widgets" else "SELFTEST FAIL widgets: " + problems.joinToString("; ")
        } catch (e: Throwable) {
            "SELFTEST FAIL widgets: " + Log.getStackTraceString(e)
        }
        line.lines().forEach { Log.i(TAG, it) }
    }

    override fun onDestroy() {
        runCatching { host?.stopListening() }
        super.onDestroy()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    companion object {
        const val TAG = "TaskFlowSelfTest"
        const val EXTRA_MODE = "mode"
        const val MODE_SEED = "seed"
        const val MODE_WIDGETS = "widgets"
        private const val HOST_ID = 4711
    }
}
