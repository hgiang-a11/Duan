package vn.hethong.app.platform

import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.util.Size
import androidx.activity.ComponentActivity
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import com.google.mediapipe.framework.image.BitmapImageBuilder
import com.google.mediapipe.tasks.core.BaseOptions
import com.google.mediapipe.tasks.core.Delegate
import com.google.mediapipe.tasks.vision.core.RunningMode
import com.google.mediapipe.tasks.vision.poselandmarker.PoseLandmarker
import java.util.concurrent.Executor
import java.util.concurrent.atomic.AtomicReference
import vn.hethong.app.ui.CamShot
import vn.hethong.core.BodyFrame
import vn.hethong.core.Joint

/**
 * Camera đang mở để đếm số cái. CameraX đưa từng hình, MediaPipe đo các điểm trên người ngay trong máy trên [worker].
 * Hình chỉ nằm trong bộ nhớ tạm, hiện lên màn xong là bỏ: không ghi ra file, không gửi đi đâu.
 *
 * Mọi hàm gọi từ luồng giao diện, [onShot] và [onFail] cũng trả về trên luồng đó.
 */
class PoseCamera(
    private val host: ComponentActivity, private val back: Boolean, private val worker: Executor,
    private val onShot: (CamShot) -> Unit, private val onFail: (String) -> Unit,
) {
    private val main = Handler(Looper.getMainLooper())
    private val displays = host.getSystemService(DisplayManager::class.java)
    private var provider: ProcessCameraProvider? = null
    private var analysis: ImageAnalysis? = null

    @Volatile private var closed = false

    // Chỉ dùng trên [worker].
    private var reader: PoseLandmarker? = null
    private var lastMs = 0L
    private var broken = 0
    private var dead = false

    /** Hình mới nhất đang chờ luồng giao diện lấy. Giao diện chậm thì bỏ hình cũ, không xếp hàng. */
    private val fresh = AtomicReference<CamShot?>()

    /** Lật máy 180° thì Android không báo đổi cấu hình, nên phải nghe thẳng từ màn hình. */
    private val turned = object : DisplayManager.DisplayListener {
        override fun onDisplayChanged(id: Int) {
            analysis?.targetRotation = rotation()
        }
        override fun onDisplayAdded(id: Int) = Unit
        override fun onDisplayRemoved(id: Int) = Unit
    }

    init {
        displays.registerDisplayListener(turned, main)
        val ready = ProcessCameraProvider.getInstance(host.applicationContext)
        ready.addListener({
            if (!closed) {
                try {
                    start(ready.get())
                } catch (_: Exception) {
                    onFail("Không mở được camera. Đóng app khác đang dùng camera rồi thử lại.")
                }
            }
        }, ContextCompat.getMainExecutor(host))
    }

    private fun rotation(): Int = ContextCompat.getDisplayOrDefault(host).rotation

    private fun start(cameras: ProcessCameraProvider) {
        val order = listOf(CameraSelector.DEFAULT_FRONT_CAMERA, CameraSelector.DEFAULT_BACK_CAMERA).let { if (back) it.reversed() else it }
        val lens = order.firstOrNull(cameras::hasCamera) ?: return onFail("Máy này không có camera.")
        val size = ResolutionSelector.Builder()
            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_4_3_FALLBACK_AUTO_STRATEGY)
            .setResolutionStrategy(ResolutionStrategy(Size(640, 480), ResolutionStrategy.FALLBACK_RULE_CLOSEST_HIGHER_THEN_LOWER))
            .build()
        val next = ImageAnalysis.Builder()
            .setResolutionSelector(size)
            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_RGBA_8888)
            .setOutputImageRotationEnabled(true)
            .setTargetRotation(rotation())
            .build()
        val mirror = lens == CameraSelector.DEFAULT_FRONT_CAMERA
        next.setAnalyzer(worker) { image -> image.use { read(it, mirror) } }
        cameras.bindToLifecycle(host, lens, next)
        provider = cameras
        analysis = next
    }

    private fun read(image: ImageProxy, mirror: Boolean) {
        if (closed || dead) return
        val ms = SystemClock.uptimeMillis().coerceAtLeast(lastMs + 1)
        lastMs = ms
        val shot = try {
            val eyes = reader ?: open().also { reader = it }
            val bitmap = image.toBitmap()
            val people = eyes.detectForVideo(BitmapImageBuilder(bitmap).build(), ms).landmarks()
            val joints = people.firstOrNull().orEmpty().map { Joint(it.x(), it.y(), it.visibility().orElse(0f)) }
            CamShot(bitmap.asImageBitmap(), BodyFrame(ms, joints, bitmap.width.toFloat() / bitmap.height), mirror)
        } catch (e: Throwable) {
            // Thiếu mã máy cho loại chip này thì là Error chứ không phải Exception, nên bắt hết.
            return failed(e)
        }
        broken = 0
        if (fresh.getAndSet(shot) == null) main.post { fresh.getAndSet(null)?.let { if (!closed) onShot(it) } }
    }

    /** Hỏng một hình thì bỏ qua. Không tạo được bộ đo, hoặc hỏng liên tục, thì báo rồi thôi hẳn. */
    private fun failed(e: Throwable) {
        Log.w("HeThong", "Không đo được dáng người", e)
        if (reader != null && ++broken < TOO_MANY) return
        dead = true
        // Người dùng gửi lại ảnh màn hình thì thấy ngay hỏng ở đâu.
        val why = generateSequence(e) { it.cause }.last().let { "${it.javaClass.simpleName} ${it.message.orEmpty()}".trim().take(90) }
        main.post { if (!closed) onFail("Máy này không chạy được phần nhận dáng người. Lỗi: $why") }
    }

    private fun open(): PoseLandmarker = PoseLandmarker.createFromOptions(
        host.applicationContext,
        PoseLandmarker.PoseLandmarkerOptions.builder()
            .setBaseOptions(BaseOptions.builder().setModelAssetPath(MODEL).setDelegate(Delegate.CPU).build())
            .setRunningMode(RunningMode.VIDEO)
            .setNumPoses(1)
            .setMinPoseDetectionConfidence(0.5f)
            .setMinPosePresenceConfidence(0.5f)
            .setMinTrackingConfidence(0.5f)
            .build(),
    )

    fun close() {
        closed = true
        displays.unregisterDisplayListener(turned)
        analysis?.let {
            it.clearAnalyzer()
            provider?.unbind(it)
        }
        worker.execute {
            reader?.close()
            reader = null
        }
    }

    private companion object {
        const val MODEL = "pose_landmarker_lite.task"
        const val TOO_MANY = 20
    }
}
