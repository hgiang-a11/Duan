package vn.hethong.app

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import vn.hethong.app.ui.SystemApp
import vn.hethong.app.ui.openSlot

class MainActivity : ComponentActivity() {
    private val app get() = application as HeThongApp
    private lateinit var tilt: Tilt

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(SystemBarStyle.dark(Color.TRANSPARENT), SystemBarStyle.dark(Color.TRANSPARENT))
        super.onCreate(savedInstanceState)
        app.device.attach(this, savedInstanceState)
        val model = app.model
        tilt = Tilt(this, app.light)
        setContent {
            val follow = model.state?.options?.tiltLight != false && !model.device.calm
            LaunchedEffect(follow) { tilt.follow = follow }
            SystemApp(model, app.shop, app.light)
        }
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                // Chép bản đầu ngày trước khi Hệ thống tính bù những ngày đã qua.
                model.state?.let { s -> app.background.execute { app.vault.daily(s, HeThongApp.moment().date) } }
                model.wake()
                app.background.execute { Bell.tick(app, app.vault.latest) }
                while (true) {
                    delay(1000 - System.currentTimeMillis() % 1000)
                    model.pulse()
                }
            }
        }
        if (savedInstanceState == null) follow(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        follow(intent)
    }

    /** Chạm vào lời nhắc thì mở đúng việc đó. */
    private fun follow(intent: Intent?) {
        val slot = intent?.getStringExtra(SLOT) ?: return
        intent.removeExtra(SLOT)
        app.model.openSlot(slot)
    }

    override fun onResume() {
        super.onResume()
        tilt.awake = true
    }

    override fun onPause() {
        tilt.awake = false
        super.onPause()
    }

    override fun onStop() {
        app.vault.flush()
        super.onStop()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        app.device.keep(outState)
    }

    override fun onDestroy() {
        app.device.detach(this)
        super.onDestroy()
    }

    companion object {
        const val SLOT = "viec"
    }
}
