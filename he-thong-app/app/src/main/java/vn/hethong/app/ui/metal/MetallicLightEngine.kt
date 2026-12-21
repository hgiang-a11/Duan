package vn.hethong.app.ui.metal

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.Looper
import kotlin.math.cos
import kotlin.math.sin

/**
 * Real-time directional light source for 3D metallic surfaces.
 * Combines phone tilt (gravity/accelerometer), gentle idle studio drift,
 * and transient touch impulse so specular reflections shift smoothly like real metal.
 */
class MetallicLightEngine(context: Context) : SensorEventListener {

    interface Listener {
        fun onLightChanged(lx: Float, ly: Float, specularPhase: Float)
    }

    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val gravitySensor = sensorManager?.getDefaultSensor(Sensor.TYPE_GRAVITY)
        ?: sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)

    private val listeners = mutableSetOf<Listener>()
    private val handler = Handler(Looper.getMainLooper())
    private var running = false

    // Normalized light vector in [-1, 1]
    @Volatile var lightX: Float = -0.35f
        private set
    @Volatile var lightY: Float = -0.55f
        private set
    @Volatile var specularPhase: Float = 0f
        private set

    private var sensorTargetX = -0.35f
    private var sensorTargetY = -0.55f
    private var hasSensorSample = false

    private var touchBoostX = 0f
    private var touchBoostY = 0f
    private var touchStrength = 0f
    private var startTimeMs = System.currentTimeMillis()

    private val frameRunnable = object : Runnable {
        override fun run() {
            if (!running) return
            val elapsedSec = (System.currentTimeMillis() - startTimeMs) / 1000.0
            // Subtle breathing softbox motion even on a flat desk
            val driftX = (sin(elapsedSec * 0.55) * 0.28).toFloat()
            val driftY = (cos(elapsedSec * 0.42) * 0.22 - 0.35).toFloat()

            val baseX = if (hasSensorSample) sensorTargetX * 0.72f + driftX * 0.28f else driftX * 1.15f
            val baseY = if (hasSensorSample) sensorTargetY * 0.72f + driftY * 0.28f else driftY * 1.1f

            val targetX = (baseX * (1f - touchStrength) + touchBoostX * touchStrength).coerceIn(-1f, 1f)
            val targetY = (baseY * (1f - touchStrength) + touchBoostY * touchStrength).coerceIn(-1f, 1f)

            // Smooth low-pass interpolation for weighty metallic reflection
            lightX += (targetX - lightX) * 0.14f
            lightY += (targetY - lightY) * 0.14f
            touchStrength *= 0.90f
            if (touchStrength < 0.01f) touchStrength = 0f

            specularPhase = ((elapsedSec * 0.22) % 1.0).toFloat()

            val snap = listeners.toList()
            for (l in snap) l.onLightChanged(lightX, lightY, specularPhase)

            handler.postDelayed(this, 33L) // ~30 fps smooth light updates, super battery-friendly
        }
    }

    fun start() {
        if (running) return
        running = true
        gravitySensor?.let {
            sensorManager?.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME)
        }
        handler.post(frameRunnable)
    }

    fun stop() {
        running = false
        handler.removeCallbacks(frameRunnable)
        sensorManager?.unregisterListener(this)
    }

    fun addListener(l: Listener) {
        listeners.add(l)
        l.onLightChanged(lightX, lightY, specularPhase)
    }

    fun removeListener(l: Listener) {
        listeners.remove(l)
    }

    fun pulseTouch(normX: Float, normY: Float) {
        touchBoostX = ((normX - 0.5f) * 2f).coerceIn(-1f, 1f)
        touchBoostY = ((normY - 0.5f) * 2f).coerceIn(-1f, 1f)
        touchStrength = 0.85f
    }

    override fun onSensorChanged(event: SensorEvent?) {
        if (event == null) return
        val gx = event.values[0]
        val gy = event.values[1]
        // Invert X so light feels physically overhead when tilting phone
        sensorTargetX = (-gx / 7.5f).coerceIn(-1f, 1f)
        sensorTargetY = ((gy - 5.2f) / 7.5f).coerceIn(-1f, 1f)
        hasSensorSample = true
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
}
