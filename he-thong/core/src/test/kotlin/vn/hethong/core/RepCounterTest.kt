package vn.hethong.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Người tập giả đứng trước một camera tưởng tượng: dựng các điểm trên người từ dáng người rồi đưa cho lớp đếm xem. */
private class Athlete(
    drill: CamDrill,
    val fps: Int = 15,
    /** Độ rung của mỗi điểm, tính theo bề cao hình. */
    val shake: Float = 0f,
    /** Quay người khỏi hướng ngang bao nhiêu độ. */
    val yaw: Int = 0,
    val mirror: Boolean = false,
    seed: Int = 1,
) {
    val counter = RepCounter(drill)
    private val pushUp = drill == CamDrill.HIT_DAT
    private val ratio = if (pushUp) 4 / 3f else 3 / 4f
    private val random = Random(seed)
    var ms = 1000L

    /** Bề cao (cm) mà hình thấy được, và phần thấp nhất nhìn thấy dưới mặt sàn. */
    var tall = if (pushUp) 186f else 250f
    var floor = 20f
    /** Bên gần máy: true là bên trái. */
    var nearLeft = true
    var bend: (Posture) -> Posture = { it }
    var hide: (Part) -> Float = { 0.95f }
    val hints = LinkedHashSet<String>()
    val phases = LinkedHashSet<CamPhase>()

    fun frame(depth: Float): BodyFrame {
        val pose = bend(posture(counter.drill, depth))
        val joints = Array(33) { Joint(0.5f, 0.5f, 0.1f) }
        val middle = if (pushUp) 80f else 5f
        Part.entries.forEach { part ->
            val half = when (part) { Part.VAI -> 19f; Part.KHUYU, Part.CO_TAY -> 24f; else -> 11f }
            for (near in listOf(true, false)) {
                val turn = yaw * PI.toFloat() / 180
                var x = ((pose[part].x - middle) * cos(turn) + (if (near) half else -half) * sin(turn)) / (tall * ratio) + 0.5f + noise() / ratio
                if (mirror) x = 1 - x
                val y = 1 - (pose[part].y + floor) / tall + noise()
                joints[if (near == nearLeft) part.left else part.right] = Joint(x, y, hide(part) * if (near) 1f else 0.6f)
            }
        }
        return BodyFrame(ms, joints.toList(), ratio)
    }

    private fun noise() = (random.nextFloat() + random.nextFloat() - 1) * shake

    fun show(frame: BodyFrame) {
        counter.see(frame)
        counter.hint?.let { hints += it }
        phases += counter.phase
        ms += 1000L / fps
    }

    fun hold(depth: Float, millis: Int) = repeat(maxOf(1, millis * fps / 1000)) { show(frame(depth)) }

    /** Làm [times] cái, mỗi cái [seconds] giây, xuống tới [deep], nghỉ [pause] mili giây ở trên. */
    fun reps(times: Int, seconds: Float = 2f, deep: Float = 1f, pause: Int = 200, top: Float = 0f) = repeat(times) {
        val frames = (seconds * fps).toInt()
        for (i in 1..frames) show(frame(top + (deep - top) * (0.5f - 0.5f * cos(2 * PI.toFloat() * i / frames))))
        hold(top, pause)
    }
}

class RepCounterTest {
    private fun angle(p: Posture, a: Part, b: Part, c: Part): Double {
        val u = p[a].x - p[b].x to p[a].y - p[b].y
        val v = p[c].x - p[b].x to p[c].y - p[b].y
        return abs(Math.toDegrees(atan2((u.first * v.second - u.second * v.first).toDouble(), (u.first * v.first + u.second * v.second).toDouble())))
    }

    @Test
    fun `hinh huong dan dung voi cach dem`() {
        CamDrill.entries.forEach { drill ->
            val (a, b, c) = if (drill == CamDrill.HIT_DAT) listOf(Part.VAI, Part.KHUYU, Part.CO_TAY) else listOf(Part.HONG, Part.GOI, Part.MAT_CA)
            assertTrue(angle(posture(drill, 0f), a, b, c) > drill.open + 5)
            assertTrue(angle(posture(drill, 1f), a, b, c) < drill.deep - 5)
            drill.straight?.let { min ->
                for (d in 0..10) assertTrue(angle(posture(drill, d / 10f), Part.VAI, Part.HONG, Part.MAT_CA) >= min + 5)
            }
            // Càng xuống thì góc càng nhỏ, không có đoạn nào giật lại.
            assertEquals((0..20).map { angle(posture(drill, it / 20f), a, b, c) }.sortedDescending(), (0..20).map { angle(posture(drill, it / 20f), a, b, c) })
        }
    }

    @Test
    fun `lam du bien do thi dem dung, may nhanh hay cham deu duoc`() {
        for (drill in CamDrill.entries) for (fps in listOf(8, 12, 20, 30)) for (seconds in listOf(1.4f, 2f, 3.5f)) for (seed in 1..5) {
            val a = Athlete(drill, fps, shake = 0.006f, yaw = seed * 5 - 5, mirror = seed % 2 == 0, seed = seed)
            a.nearLeft = seed % 2 == 0
            a.hold(0f, 800)
            assertEquals(CamPhase.READY, a.counter.phase)
            a.reps(10, seconds)
            assertEquals("$drill $fps hình/giây, $seconds giây/cái, lần $seed: ${a.counter.why}", 10, a.counter.count)
            assertEquals(null, a.counter.why)
            assertEquals(a.nearLeft, a.counter.left)
        }
    }

    @Test
    fun `lam nua chung thi khong tinh va nhac xuong sau hon`() {
        // Khuỷu tay chỉ tới khoảng 103 độ, gối chỉ tới khoảng 118 độ.
        for ((drill, deep) in listOf(CamDrill.HIT_DAT to 0.5f, CamDrill.SQUAT to 0.6f)) {
            val a = Athlete(drill, shake = 0.004f)
            a.hold(0f, 800)
            a.reps(4, deep = deep)
            assertEquals(0, a.counter.count)
            assertEquals(setOf(RepCounter.DEEPER), a.hints)
            assertTrue(a.counter.why!!, a.counter.why!!.startsWith("góc nhỏ nhất ${a.counter.lowest}°"))
            // Làm sâu hơn thì tính ngay, lời nhắc tắt.
            a.reps(1)
            assertEquals(1, a.counter.count)
            assertEquals(null, a.counter.hint)
        }
    }

    @Test
    fun `nguong goi dung 100 do`() {
        // Góc gối của dáng vẽ là 176 - 96 × độ sâu.
        fun count(knee: Int) = Athlete(CamDrill.SQUAT, fps = 30).run {
            hold(0f, 800)
            val d = (176 - knee) / 96f
            repeat(2) { for (i in 0..20) show(frame(d * i / 20)); hold(d, 300); for (i in 20 downTo 0) show(frame(d * i / 20)); hold(0f, 300) }
            counter.count
        }
        assertEquals(0, count(102))
        assertEquals(2, count(98))
    }

    @Test
    fun `khong duoi het tay hoac chan thi chua xong mot cai`() {
        val a = Athlete(CamDrill.SQUAT)
        a.hold(0f, 800)
        // Chỉ lên tới gối khoảng 147 độ rồi lại xuống.
        a.reps(4, top = 0.3f)
        assertEquals(0, a.counter.count)
        assertTrue(RepCounter.STAND in a.hints)
        a.hold(0f, 400)
        assertEquals(1, a.counter.count)
    }

    @Test
    fun `lung cong thi khong tinh va nhac giu lung thang`() {
        fun sag(cm: Float): (Posture) -> Posture = { p -> Posture(p.spots + (Part.HONG to Spot(p[Part.HONG].x, p[Part.HONG].y - cm)), p.head, p.heel, p.toe) }
        // Võng lưng từ đầu: không vào được tư thế.
        val a = Athlete(CamDrill.HIT_DAT)
        a.bend = sag(16f)
        a.hold(0f, 1000)
        a.reps(3)
        assertEquals(0, a.counter.count)
        assertTrue(CamPhase.READY !in a.phases)
        assertTrue(RepCounter.STRAIGHT in a.hints)
        // Chỉ võng lúc đang làm.
        val b = Athlete(CamDrill.HIT_DAT)
        b.hold(0f, 800)
        b.bend = { p -> if (p[Part.VAI].y < 55) sag(16f)(p) else p }
        b.reps(3)
        assertEquals(0, b.counter.count)
        assertTrue(b.counter.why!!.startsWith("lưng cong"))
        // Lưng lệch một chút thì vẫn tính.
        val c = Athlete(CamDrill.HIT_DAT, shake = 0.004f)
        c.bend = sag(4f)
        c.hold(0f, 800)
        c.reps(3)
        assertEquals(3, c.counter.count)
    }

    @Test
    fun `chong goi thi nhac duoi thang chan`() {
        val a = Athlete(CamDrill.HIT_DAT)
        a.bend = { p -> Posture(p.spots + (Part.GOI to Spot(45f, 4f)) + (Part.MAT_CA to Spot(20f, 34f)) + (Part.HONG to Spot(83f, 30f)), p.head, p.heel, p.toe) }
        a.hold(0f, 1500)
        assertEquals(RepCounter.LEGS, a.counter.hint)
    }

    @Test
    fun `rung quanh tu the bat dau khong bi dem doi`() {
        val a = Athlete(CamDrill.SQUAT, fps = 20)
        a.hold(0f, 800)
        repeat(3) {
            a.reps(1)
            // Gối rung từ 148 tới 170 độ trước khi vào cái mới.
            repeat(6) { a.show(a.frame(0.29f)); a.show(a.frame(0.29f)); a.show(a.frame(0.06f)); a.show(a.frame(0.06f)) }
        }
        assertEquals(3, a.counter.count)
        assertTrue(a.hints.isEmpty())
    }

    @Test
    fun `mat khop mot nhip thi doi, mat lau thi bo cai dang lam`() {
        for ((millis, expected) in listOf(700 to 1, 1500 to 0)) {
            val a = Athlete(CamDrill.HIT_DAT)
            a.hold(0f, 800)
            for (i in 0..10) a.show(a.frame(i / 10f))
            a.hide = { if (it == Part.CO_TAY) 0.2f else 0.95f }
            a.hold(1f, millis)
            assertEquals("Chưa thấy rõ cổ tay", a.counter.hint)
            a.hide = { 0.95f }
            for (i in 10 downTo 0) a.show(a.frame(i / 10f))
            a.hold(0f, 600)
            assertEquals("mất $millis phần nghìn giây", expected, a.counter.count)
        }
    }

    @Test
    fun `nguoi ra khoi hinh hoac app bi tam dung thi bat dau lai`() {
        val a = Athlete(CamDrill.SQUAT)
        a.hold(0f, 800)
        for (i in 0..10) a.show(a.frame(i / 10f))
        a.ms += 5000
        for (i in 10 downTo 0) a.show(a.frame(i / 10f))
        assertEquals(0, a.counter.count)
        a.hold(0f, 500)
        a.reps(2)
        assertEquals(2, a.counter.count)
        repeat(10) { a.show(BodyFrame(a.ms, emptyList(), 0.75f)) }
        assertEquals(CamPhase.LOST to RepCounter.COME, a.counter.phase to a.counter.hint)
        assertEquals(2, a.counter.count)
    }

    @Test
    fun `nhac cho dung va huong may`() {
        fun hint(drill: CamDrill, yaw: Int = 0, change: Athlete.() -> Unit = {}) = Athlete(drill, yaw = yaw).run { change(); hold(0f, 900); counter.hint }
        assertEquals(null, hint(CamDrill.SQUAT))
        assertEquals(null, hint(CamDrill.HIT_DAT))
        assertEquals(RepCounter.TURN_SIDE, hint(CamDrill.SQUAT, yaw = 60))
        assertEquals(RepCounter.TURN_SIDE, hint(CamDrill.HIT_DAT, yaw = 60))
        // Đứng gần quá: chân ra ngoài hình.
        assertEquals(RepCounter.BACK_OFF, hint(CamDrill.SQUAT) { tall = 130f; floor = -20f })
        assertEquals(RepCounter.BACK_OFF, hint(CamDrill.HIT_DAT) { tall = 90f })
        // Máy ngửa lên: phía trên trống nhiều mà chân bị khuất.
        assertEquals(RepCounter.TILT, hint(CamDrill.SQUAT) { floor = -20f })
    }

    @Test
    fun `dung cuon tay hoac hat got khong bi tinh`() {
        // Đứng thẳng rồi co tay: khuỷu đủ góc nhưng người không nằm ngang.
        val a = Athlete(CamDrill.HIT_DAT)
        a.bend = { val s = posture(CamDrill.SQUAT, 0f); Posture(s.spots + (Part.KHUYU to it[Part.KHUYU]) + (Part.CO_TAY to it[Part.CO_TAY]), s.head, s.heel, s.toe) }
        a.hold(0f, 1000)
        a.reps(3)
        assertEquals(0, a.counter.count)
        // Hất gót ra sau: gối đủ góc nhưng hông không hạ.
        val b = Athlete(CamDrill.SQUAT)
        b.bend = { p ->
            val bend = Math.toRadians((176 - angle(p, Part.HONG, Part.GOI, Part.MAT_CA)).coerceAtLeast(0.0))
            Posture(posture(CamDrill.SQUAT, 0f).spots + (Part.MAT_CA to Spot(2f - 42 * sin(bend).toFloat(), 50f - 42 * cos(bend).toFloat())), p.head, p.heel, p.toe)
        }
        b.hold(0f, 800)
        b.reps(3)
        assertEquals(0, b.counter.count)
        assertEquals("hông chưa hạ xuống", b.counter.why)
    }

    @Test
    fun `dang lam ma ngoi day thi bo`() {
        val a = Athlete(CamDrill.HIT_DAT)
        a.hold(0f, 800)
        a.reps(2)
        for (i in 0..8) a.show(a.frame(i / 10f))
        a.bend = { posture(CamDrill.SQUAT, 0.5f) }
        a.hold(0f, 1000)
        assertEquals(2, a.counter.count)
        assertEquals(CamPhase.SETTING, a.counter.phase)
        assertEquals(RepCounter.LIE, a.counter.hint)
    }
}
