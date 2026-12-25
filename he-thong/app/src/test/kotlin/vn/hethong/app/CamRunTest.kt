package vn.hethong.app

import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageBitmapConfig
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.cos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import vn.hethong.app.ui.AppModel
import vn.hethong.app.ui.Backup
import vn.hethong.app.ui.Beep
import vn.hethong.app.ui.Buzz
import vn.hethong.app.ui.CamShot
import vn.hethong.app.ui.Device
import vn.hethong.app.ui.Helper
import vn.hethong.app.ui.Page
import vn.hethong.app.ui.Photo
import vn.hethong.app.ui.ReadDish
import vn.hethong.app.ui.Vault
import vn.hethong.core.Account
import vn.hethong.core.AccountDesk
import vn.hethong.core.AccountStore
import vn.hethong.core.BodyFrame
import vn.hethong.core.CamDrill
import vn.hethong.core.CamJob
import vn.hethong.core.CamPause
import vn.hethong.core.CamPhase
import vn.hethong.core.GameState
import vn.hethong.core.Joint
import vn.hethong.core.Moment
import vn.hethong.core.Part
import vn.hethong.core.Served
import vn.hethong.core.camTally
import vn.hethong.core.posture
import vn.hethong.core.reportSick

/** Màn tập nối bộ đếm với luật chơi: hình vào thì đếm, đang nghỉ thì không, đủ bài thì tự xác nhận. */
class CamRunTest {
    private val pushUps = CamJob.Train(CamDrill.HIT_DAT)
    private val today = LocalDate.parse("2026-11-30")

    private class Phone : Device {
        override val canCount = true
        val beeps = mutableListOf<Beep>()
        override val version = "thử"
        override val calm = true
        override val stopsApps = false
        override fun buzz(kind: Buzz) = Unit
        override fun camera(slot: String) = Unit
        override fun gallery(slot: String) = Unit
        override fun share(title: String, text: String) = Unit
        override fun copy(text: String) = Unit
        override fun paste(): String? = null
        override fun saveFile(name: String, text: String) = Unit
        override fun openFile() = Unit
        override fun notificationsAllowed() = true
        override fun askNotifications() = Unit
        override fun keepAwake(on: Boolean) = Unit
        override fun cameraAllowed() = true
        override fun askCamera(done: (Boolean) -> Unit) = done(true)
        override fun watch(back: Boolean, onShot: (CamShot) -> Unit, onFail: (String) -> Unit): () -> Unit = {}
        override fun beep(kind: Beep) { beeps += kind }
        override fun turnFreely(on: Boolean) = Unit
    }

    private object NoVault : Vault {
        override fun save(state: GameState) = Unit
        override fun backup(state: GameState, label: String) = Unit
        override fun backups() = emptyList<Backup>()
        override fun read(name: String): GameState? = null
    }

    private object NoHelper : Helper {
        override val keyTail: String? = null
        override val busy = false
        override fun keep(key: String) = Unit
        override fun forget() = Unit
        override fun check(done: (Served<String>) -> Unit) = Unit
        override fun readMeal(text: String, photos: List<Photo>, done: (Served<List<ReadDish>>) -> Unit) = Unit
    }

    private object NoAccount : AccountStore {
        override fun load(): Account? = null
        override fun save(account: Account?) = Unit
    }

    /** Hình trống: bài này chỉ xem các điểm trên người. */
    private object Blank : ImageBitmap {
        override val colorSpace = ColorSpaces.Srgb
        override val config = ImageBitmapConfig.Argb8888
        override val hasAlpha = false
        override val height = 480
        override val width = 640
        override fun prepareToDraw() = Unit
        override fun readPixels(buffer: IntArray, startX: Int, startY: Int, width: Int, height: Int, bufferOffset: Int, stride: Int) = Unit
    }

    /** Người chơi đứng trước camera từ 10:41 Thứ 2, Ngày 1. Hình tới mỗi 1/15 giây, đồng hồ của app chạy cùng. */
    private inner class Gym(val job: CamJob, before: AppModel.() -> Unit = {}) {
        var at = Moment.at("2026-11-30", "10:41").epochMs
        val phone = Phone()
        val model = AppModel(GameState.fresh(today), NoVault, phone, NoHelper, AccountDesk(NoAccount)) { Moment(at) }.also {
            it.wake()
            it.before()
            it.open(Page.CamGuide(job))
            it.openCamera(job)
        }
        val run get() = model.camera!!

        private fun show(depth: Float) {
            at += 66
            model.pulse()
            val pose = posture(job.drill, depth)
            val joints = Array(33) { Joint(0.5f, 0.5f, 0.1f) }
            Part.entries.forEach { p ->
                val x = (pose[p].x - 80) / (186 * 4 / 3f) + 0.5f
                val y = 1 - (pose[p].y + 20) / 186
                joints[p.left] = Joint(x, y, 0.95f)
                joints[p.right] = Joint(x, y, 0.6f)
            }
            model.camera?.see(model, CamShot(Blank, BodyFrame(at, joints.toList(), 4 / 3f), true))
        }

        fun hold(shots: Int = 8) = repeat(shots) { show(0f) }
        fun reps(times: Int) = repeat(times) {
            for (i in 1..30) show(0.5f - 0.5f * cos(2 * PI.toFloat() * i / 30))
            hold(4)
        }
        fun wait(seconds: Int) { at += seconds * 1000L; model.pulse() }
        fun kept() = model.game.camTally(job, today).reps
    }

    @Test
    fun `đếm đủ 2 hiệp thì tự xác nhận, đang nghỉ thì không đếm`() {
        val gym = Gym(pushUps)
        gym.hold()
        assertEquals(CamPhase.READY, gym.run.phase)
        gym.reps(5)
        assertEquals(listOf(5), gym.kept())
        assertEquals(CamPause.REST, gym.run.pause(gym.model))
        // Tập tiếp trong lúc nghỉ không được tính, cũng không bị nhắc gì.
        gym.reps(2)
        assertEquals(listOf(5), gym.kept())
        assertNull(gym.run.hint)
        gym.wait(60)
        assertEquals(CamPause.GO, gym.run.pause(gym.model))
        gym.hold()
        gym.reps(5)
        assertEquals("Vận động: ĐẠT", gym.run.done?.title)
        assertTrue(gym.run.over)
        assertEquals(List(4) { Beep.REP } + Beep.SET + List(4) { Beep.REP } + Beep.SET, gym.phone.beeps)
        // Xong bài thì đóng luôn khung hướng dẫn.
        gym.model.closeCamera()
        assertNull(gym.model.camera)
        assertTrue(gym.model.pages.isEmpty())
    }

    @Test
    fun `thoát giữa chừng rồi mở lại thì đếm tiếp, tắt tiếng thì im`() {
        val gym = Gym(pushUps) { options { it.copy(camSound = false) } }
        gym.hold()
        gym.reps(3)
        gym.model.back()
        assertNull(gym.model.camera)
        assertEquals(listOf<Page>(Page.CamGuide(pushUps)), gym.model.pages.toList())
        gym.model.openCamera(pushUps)
        gym.hold()
        gym.reps(1)
        assertEquals(listOf(4), gym.kept())
        assertTrue(gym.phone.beeps.isEmpty())
    }

    @Test
    fun `đang ốm thì không mở camera, đếm thử thì không ghi gì`() {
        val sick = Gym(pushUps) { act { reportSick("sốt") } }
        assertNull(sick.model.camera)
        assertEquals("Chưa tập được lúc này", sick.model.news.last().reply.title)

        val gym = Gym(CamJob.Trial(CamDrill.HIT_DAT))
        val before = gym.model.game
        gym.hold()
        gym.reps(7)
        assertEquals(7, gym.run.count)
        assertFalse(gym.run.over)
        // Chỉ mốc lần cuối mở app là đổi.
        assertEquals(before, gym.model.game.copy(lastSeenMs = before.lastSeenMs))
        gym.run.again()
        assertEquals(0, gym.run.count)
        gym.hold()
        gym.reps(1)
        assertEquals(1, gym.run.count)
    }
}
