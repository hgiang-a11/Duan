package vn.hethong.app

import android.app.Activity
import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.Surface
import kotlin.math.abs
import kotlin.math.sqrt
import vn.hethong.app.ui.metal.Light

/**
 * Cảm biến nghiêng: đèn treo cố định trên đầu, nghiêng điện thoại thì vệt sáng chạy trên mặt thép.
 * Đặt máy nằm yên thì không vẽ lại, đỡ tốn pin.
 */
class Tilt(private val activity: Activity, private val light: Light) : SensorEventListener {
    private val manager = activity.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor = sensorOf(manager)
    private var x = Float.NaN
    private var y = Float.NaN
    private var shownX = Float.NaN
    private var shownY = Float.NaN

    @Suppress("DEPRECATION")
    private val turned: Int get() = activity.windowManager.defaultDisplay.rotation

    /** Người chơi bật "Ánh sáng theo độ nghiêng". */
    var follow = false
        set(value) {
            if (field == value) return
            field = value
            update()
        }

    /** App đang hiện trên màn hình. */
    var awake = false
        set(value) {
            if (field == value) return
            field = value
            update()
        }

    private fun update() {
        manager.unregisterListener(this)
        x = Float.NaN
        if (follow && awake && sensor != null) manager.registerListener(this, sensor, 40_000)
        if (!follow) light.rest()
    }

    override fun onSensorChanged(event: SensorEvent) {
        val (gx, gy, gz) = event.values
        val g = sqrt(gx * gx + gy * gy + gz * gz)
        if (g < 1f) return
        // Quy về hướng màn hình đang hiện, khi người chơi xoay ngang máy.
        val (ux, uy) = when (turned) {
            Surface.ROTATION_90 -> -gy / g to gx / g
            Surface.ROTATION_180 -> -gx / g to -gy / g
            Surface.ROTATION_270 -> gy / g to -gx / g
            else -> gx / g to gy / g
        }
        val toX = Light.REST_X + ux * 1.7f
        val toY = -0.42f - 0.73f * uy.coerceIn(0f, 1f)
        if (x.isNaN()) {
            x = toX
            y = toY
        } else {
            x += (toX - x) * 0.22f
            y += (toY - y) * 0.22f
        }
        // Tay run nhẹ thì bỏ qua.
        if (shownX.isNaN() || abs(x - shownX) + abs(y - shownY) > 0.012f) {
            shownX = x
            shownY = y
            light.tilt(x, y)
        }
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    companion object {
        fun sensorOf(manager: SensorManager): Sensor? =
            manager.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
    }
}
