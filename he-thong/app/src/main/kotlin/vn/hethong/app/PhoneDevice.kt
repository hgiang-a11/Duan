package vn.hethong.app

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.HapticFeedbackConstants
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import java.io.File
import java.util.concurrent.Executors
import vn.hethong.app.platform.PoseCamera
import vn.hethong.app.ui.AVATAR
import vn.hethong.app.ui.AppModel
import vn.hethong.app.ui.Beep
import vn.hethong.app.ui.Buzz
import vn.hethong.app.ui.CamShot
import vn.hethong.app.ui.Device
import vn.hethong.app.ui.MEAL_PHOTO
import vn.hethong.core.Reply
import vn.hethong.core.StateCodec
import vn.hethong.core.Tone

/** Nối app với máy ảnh, thư viện ảnh, bộ nhớ, rung, chia sẻ. Màn hình xoay thì gắn lại vào màn mới. */
class PhoneDevice(private val app: HeThongApp) : Device {
    private val model: AppModel get() = app.model
    private val main = Handler(Looper.getMainLooper())
    private var host: ComponentActivity? = null

    /** Ảnh đang chờ máy ảnh trả về thuộc mục nào. Được lưu lại vì máy ít bộ nhớ có thể tắt app trong lúc chụp. */
    private var slot: String? = null
    private var shotName: String? = null
    private var fileText: String? = null

    private lateinit var takePicture: ActivityResultLauncher<Uri>
    private lateinit var pickPicture: ActivityResultLauncher<PickVisualMediaRequest>
    private lateinit var createFile: ActivityResultLauncher<String>
    private lateinit var openDocument: ActivityResultLauncher<Array<String>>
    private lateinit var askPermission: ActivityResultLauncher<String>
    private lateinit var askCameraRight: ActivityResultLauncher<String>

    /** Việc chờ sau khi hỏi quyền camera, và lúc bắt đầu hỏi. */
    private var afterCamera: ((Boolean) -> Unit)? = null
    private var askedAt = 0L

    fun attach(activity: ComponentActivity, saved: Bundle?) {
        host = activity
        if (saved != null && slot == null) {
            slot = saved.getString("slot")
            shotName = saved.getString("shot")
        }
        takePicture = activity.registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
            val shot = shotName?.let { File(shots(), it) }
            if (ok && shot != null && shot.length() > 0) take(address(shot), fresh = true) { shot.delete() } else shot?.delete()
        }
        pickPicture = activity.registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) take(uri, fresh = false) {} }
        createFile = activity.registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri -> if (uri != null) write(uri) }
        openDocument = activity.registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) readText(uri) }
        askPermission = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { Bell.tick(app, app.vault.latest) }
        askCameraRight = activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { cameraAnswered(it) }
    }

    fun detach(activity: ComponentActivity) {
        if (host === activity) host = null
    }

    fun keep(out: Bundle) {
        out.putString("slot", slot)
        out.putString("shot", shotName)
    }

    // --- thông tin máy ---------------------------------------------------------

    override val version: String by lazy { app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "" }

    override val calm: Boolean get() = Settings.Global.getFloat(app.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

    private val memory by lazy { app.getSharedPreferences("may", Context.MODE_PRIVATE) }

    override val stopsApps: Boolean = Build.MANUFACTURER.lowercase() in setOf("xiaomi", "redmi", "poco", "oppo", "realme", "vivo", "huawei", "honor", "oneplus", "tecno", "infinix")

    override fun buzz(kind: Buzz) {
        val modern = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
        host?.window?.decorView?.performHapticFeedback(
            when (kind) {
                Buzz.TICK -> HapticFeedbackConstants.VIRTUAL_KEY
                Buzz.STAMP -> if (modern) HapticFeedbackConstants.CONFIRM else HapticFeedbackConstants.LONG_PRESS
                Buzz.WARN -> if (modern) HapticFeedbackConstants.REJECT else HapticFeedbackConstants.LONG_PRESS
            },
        )
    }

    override fun keepAwake(on: Boolean) {
        val window = host?.window ?: return
        if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    // --- ảnh -------------------------------------------------------------------

    private fun shots() = File(app.cacheDir, "anh").apply { mkdirs() }

    private fun address(file: File): Uri = FileProvider.getUriForFile(app, "${app.packageName}.anh", file)

    override fun camera(slot: String) = askCamera { ok ->
        if (ok) snap(slot) else model.tell(Reply(Tone.WARN, "Chưa có quyền camera", "Bấm lại để cấp quyền, hoặc dùng nút Chọn ảnh."))
    }

    private fun snap(slot: String) {
        shots().listFiles()?.forEach { it.delete() }
        val shot = File(shots(), "chup-${System.currentTimeMillis()}.jpg")
        this.slot = slot
        shotName = shot.name
        start("Không mở được máy ảnh", "Dùng nút Chọn ảnh để lấy ảnh có sẵn.") { takePicture.launch(address(shot)) }
    }

    override fun gallery(slot: String) {
        this.slot = slot
        start("Không mở được thư viện ảnh") { pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
    }

    private fun take(uri: Uri, fresh: Boolean, done: () -> Unit) {
        val target = slot ?: return done()
        app.background.execute {
            val photo = runCatching { PhotoReader.read(app, uri, fresh, keepSmall = target.startsWith(MEAL_PHOTO) || target == AVATAR) }.getOrNull()
            done()
            main.post {
                if (photo != null) model.photoArrived(target, photo) else model.tell(Reply(Tone.WARN, "Không đọc được ảnh này", "Chụp lại hoặc chọn ảnh khác."))
            }
        }
    }

    // --- camera đếm số cái -------------------------------------------------------

    // Thư viện đo dáng người của Google đóng cho Android 9 trở lên, máy cũ hơn không nạp được.
    override val canCount = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    override fun cameraAllowed(): Boolean = app.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    override fun askCamera(done: (Boolean) -> Unit) {
        if (cameraAllowed()) return done(true)
        if (host == null) return done(false)
        afterCamera = done
        askedAt = SystemClock.elapsedRealtime()
        askCameraRight.launch(Manifest.permission.CAMERA)
    }

    private fun cameraAnswered(ok: Boolean) {
        val done = afterCamera
        afterCamera = null
        val activity = host
        // Từ chối hẳn thì Android không hiện bảng hỏi nữa mà trả lời ngay: mở trang cài đặt để cấp quyền ở đó.
        val shut = !ok && activity != null && !activity.shouldShowRequestPermissionRationale(Manifest.permission.CAMERA)
        val unasked = SystemClock.elapsedRealtime() - askedAt < NO_DIALOG_MS || memory.getBoolean(CAMERA_SHUT, false)
        memory.edit().putBoolean(CAMERA_SHUT, shut).apply()
        done?.invoke(ok)
        if (shut && unasked && activity != null) {
            start("Không mở được cài đặt của app", "Vào Cài đặt của máy, mục Ứng dụng, chọn Hệ Thống rồi cho phép Máy ảnh.") {
                activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", app.packageName, null)))
            }
        }
    }

    /** Luồng riêng để đo dáng người. Dùng chung cho mọi lần mở nên hai lần mở liền nhau không bao giờ chạy chồng. */
    private val eyes by lazy { Executors.newSingleThreadExecutor() }

    override fun watch(back: Boolean, onShot: (CamShot) -> Unit, onFail: (String) -> Unit): () -> Unit {
        val activity = host ?: return {}
        return PoseCamera(activity, back, eyes, onShot, onFail)::close
    }

    /** Vài máy không cho mở tiếng khi đang bận: khi đó thì thôi, không có tiếng. */
    private val tones by lazy { runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 90) }.getOrNull() }

    override fun beep(kind: Beep) {
        when (kind) {
            Beep.REP -> tones?.startTone(ToneGenerator.TONE_PROP_BEEP, 90)
            Beep.SET -> tones?.startTone(ToneGenerator.TONE_PROP_BEEP2, 420)
            Beep.GO -> tones?.startTone(ToneGenerator.TONE_PROP_PROMPT, 420)
        }
    }

    override fun turnFreely(on: Boolean) {
        host?.requestedOrientation = if (on) ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR else ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    // --- chữ và file -------------------------------------------------------------

    override fun share(title: String, text: String) {
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_SUBJECT, title).putExtra(Intent.EXTRA_TEXT, text)
        start("Không có app nào nhận được") { host?.startActivity(Intent.createChooser(send, title)) }
    }

    private val clipboard get() = app.getSystemService(ClipboardManager::class.java)

    override fun copy(text: String) {
        clipboard.setPrimaryClip(ClipData.newPlainText("Hệ Thống", text))
        // Android 13 trở lên tự hiện bảng "đã sao chép".
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) model.tell(Reply(Tone.INFO, "Đã chép"))
    }

    override fun paste(): String? = clipboard.primaryClip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(app)?.toString()

    override fun saveFile(name: String, text: String) {
        fileText = text
        start("Không mở được trình chọn nơi lưu") { createFile.launch(name) }
    }

    private fun write(uri: Uri) {
        val text = fileText ?: app.vault.latest?.let(StateCodec::encode) ?: return
        fileText = null
        app.background.execute {
            val ok = runCatching { app.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(text.toByteArray()) } }.isSuccess
            main.post { model.tell(if (ok) Reply(Tone.OK, "Đã lưu file") else Reply(Tone.BAD, "Không lưu được file", "Chọn nơi khác rồi thử lại.")) }
        }
    }

    override fun openFile() = start("Không mở được trình chọn file") { openDocument.launch(arrayOf("*/*")) }

    private fun readText(uri: Uri) {
        app.background.execute {
            val text = runCatching {
                app.contentResolver.openInputStream(uri)!!.use { input ->
                    val bytes = input.readNBytesCompat(16 * 1024 * 1024)
                    if (bytes.any { it == 0.toByte() }) null else bytes.toString(Charsets.UTF_8)
                }
            }.getOrNull()
            main.post { if (text.isNullOrBlank()) model.tell(Reply(Tone.WARN, "File này không đọc được", "Chọn file he-thong-….json hoặc file chữ chép từ chat.")) else model.fileArrived(text) }
        }
    }

    private fun java.io.InputStream.readNBytesCompat(limit: Int): ByteArray {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(32 * 1024)
        while (out.size() < limit) {
            val n = read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
        }
        return out.toByteArray()
    }

    // --- thông báo ---------------------------------------------------------------

    override fun notificationsAllowed(): Boolean = Bell.allowed(app)

    override fun askNotifications() {
        val activity = host ?: return
        if (notificationsAllowed()) return
        val asked = memory.getBoolean("da-hoi-thong-bao", false)
        val mustAsk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        // Đã từ chối hẳn thì Android không hỏi nữa: mở thẳng trang cài đặt thông báo của app.
        if (mustAsk && (!asked || activity.shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            memory.edit().putBoolean("da-hoi-thong-bao", true).apply()
            askPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            start("Không mở được cài đặt thông báo") {
                activity.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, app.packageName))
            }
        }
    }

    private fun start(failed: String, advice: String? = null, block: () -> Unit) {
        try {
            block()
        } catch (_: ActivityNotFoundException) {
            model.tell(Reply(Tone.WARN, failed, listOfNotNull(advice)))
        }
    }

    private companion object {
        /** Bị từ chối nhanh hơn mức này thì chắc chắn chưa có bảng hỏi nào hiện ra. */
        const val NO_DIALOG_MS = 400L
        const val CAMERA_SHUT = "tu-choi-camera"
    }
}
