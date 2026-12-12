package com.dgnl.taskflow.selftest

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import com.dgnl.taskflow.TaskFlowApp
import kotlinx.coroutines.launch
import java.io.File

/**
 * Man hinh tu kiem tra, CHI co trong ban "selftest" (khong co trong APK phat hanh).
 * GitHub Actions mo man hinh nay tren may ao:
 *  - mode=sdk : chay [AssistantScenarios] voi may chu gia tren 127.0.0.1.
 *  - mode=seed: nap du lieu mau de chup man hinh va thu thong bao nhac viec.
 * Ket qua ghi vao logcat voi the "TaskFlowSelfTest".
 */
class SelfTestActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val status = TextView(this).apply {
            textSize = 15f
            setPadding(48, 120, 48, 48)
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(7, 8, 11))
            text = "TaskFlow self-test…"
        }
        setContentView(status)

        val app = application as TaskFlowApp
        val mode = intent.getStringExtra(EXTRA_MODE) ?: MODE_SDK
        app.appScope.launch {
            val line = try {
                val summary = when (mode) {
                    MODE_SDK -> AssistantScenarios(
                        context = app,
                        scope = app.appScope,
                        log = { Log.i(TAG, it) },
                        imageUri = writeTestImage()
                    ).runAll()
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

    /** Anh gia lap thoi khoa bieu de thu duong gui anh (thu nho, xoay, nen JPEG, base64). */
    private fun writeTestImage(): Uri {
        val bitmap = Bitmap.createBitmap(1800, 1200, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        val paint = Paint().apply {
            isAntiAlias = true
            color = Color.rgb(28, 86, 176)
        }
        canvas.drawRect(0f, 0f, 1800f, 160f, paint)
        paint.color = Color.rgb(213, 232, 252)
        canvas.drawRect(300f, 300f, 700f, 700f, paint)
        paint.color = Color.BLACK
        paint.textSize = 54f
        canvas.drawText("Thu 2 - Tiet 1-3: Toan (Phong 2A08)", 320f, 400f, paint)
        val file = File(cacheDir, "selftest-timetable.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        return Uri.fromFile(file)
    }

    companion object {
        const val TAG = "TaskFlowSelfTest"
        const val EXTRA_MODE = "mode"
        const val MODE_SDK = "sdk"
        const val MODE_SEED = "seed"
    }
}
