package vn.hethong.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Người tập giả đứng trước một camera tưởng tượng: dựng các điểm trên người từ dáng người rồi đưa cho lớp đếm xem. */
private class Athlete(
    val drill: CamDrill,
    val fps: Int = 15,
    /** Độ rung của mỗi điểm, tính theo bề cao hình. */
    val shake: Float = 0f,
    /** Quay người khỏi hướng đúng bao nhiêu độ. */
    val yaw: Int = 0,
    val mirror: Boolean = false,
    seed: Int = 1,
) {
    val counter = RepCounter(drill)
    private val ratio = if (drill.aim.lying) 4 / 3f else 3 / 4f
    private val middle = listOf(0f, 1f).flatMap { d -> posture(drill, d).run { near.values + far.values } }.map { it.x }.let { (it.min() + it.max()) / 2 }
    private val random = Random(seed)
    var ms = 1000L

    /** Bề cao (cm) mà hình thấy được, và phần thấp nhất nhìn thấy dưới mặt sàn. */
    var tall = when (drill.aim) { Aim.NGUC -> 230f; Aim.SAN_TRUOC -> 150f; Aim.HONG -> 250f; Aim.SAN_BEN -> 190f }
    var floor = 20f
    /** Bên gần máy (nhìn thẳng thì là bên phải của hình): true là bên trái của người tập. */
    var nearLeft = true
    var pose: (Float) -> Posture = { posture(drill, it) }
    var hide: (Part) -> Float = { 0.95f }
    val hints = LinkedHashSet<String>()
    val phases = LinkedHashSet<CamPhase>()

    fun frame(depth: Float): BodyFrame {
        val now = pose(depth)
        val joints = Array(33) { Joint(0.5f, 0.5f, 0.1f) }
        val turn = yaw * PI.toFloat() / 180
        for (near in listOf(true, false)) {
            val left = near == nearLeft
            // Nhìn ngang thì hai bên người cách máy khác nhau, nhìn thẳng thì cách nhau theo bề ngang của hình.
            fun put(i: Int, at: Spot, half: Float, seen: Float) {
                val toward = if (drill.aim.front) 0f else if (near) half else -half
                var x = ((at.x - middle) * cos(turn) + toward * sin(turn)) / (tall * ratio) + 0.5f + noise() / ratio
                if (mirror) x = 1 - x
                joints[i] = Joint(x, 1 - (at.y + floor) / tall + noise(), seen * if (near || drill.aim.front) 1f else 0.6f)
            }
            (if (near) now.near else now.far).forEach { (part, at) ->
                put(if (left) part.left else part.right, at, when (part) { Part.VAI -> 19f; Part.KHUYU, Part.CO_TAY -> 24f; else -> 11f }, hide(part))
            }
            val (heel, toe) = if (near) now.feet.first else now.feet.second
            put(if (left) 29 else 30, heel, 11f, 0.9f)
            put(if (left) 31 else 32, toe, 11f, 0.9f)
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

    /** Làm [times] cái, mỗi cái [seconds] giây, đi tới [deep], nghỉ [pause] mili giây ở tư thế bắt đầu. */
    fun reps(times: Int, seconds: Float = 2f, deep: Float = 1f, pause: Int = 200, top: Float = 0f) = repeat(times) {
        val frames = (seconds * fps).toInt()
        for (i in 1..frames) show(frame(top + (deep - top) * (0.5f - 0.5f * cos(2 * PI.toFloat() * i / frames))))
        hold(top, pause)
    }
}

class RepCounterTest {
    private val moving = CamDrill.entries.filterNot { it.timed }

    private fun angle(p: Posture, a: Part, b: Part, c: Part): Double {
        val u = p[a].x - p[b].x to p[a].y - p[b].y
        val v = p[c].x - p[b].x to p[c].y - p[b].y
        return abs(Math.toDegrees(atan2((u.first * v.second - u.second * v.first).toDouble(), (u.first * v.first + u.second * v.second).toDouble())))
    }

    /** Góc chính của dáng vẽ, tính theo đúng cách người chơi đặt ra cho từng bài. */
    private fun main(drill: CamDrill, depth: Float): Double {
        val p = posture(drill, depth)
        fun arm(q: Posture) = hypot(q[Part.VAI].x - q[Part.CO_TAY].x, q[Part.VAI].y - q[Part.CO_TAY].y)
        return when (drill) {
            CamDrill.BAY_VAI -> Math.toDegrees(atan2((p[Part.KHUYU].x - p[Part.VAI].x).toDouble(), (p[Part.VAI].y - p[Part.KHUYU].y).toDouble()))
            // Nhìn thẳng thì khuỷu tay đưa ra sau, nên góc thật lấy từ khoảng cách vai tới cổ tay.
            CamDrill.HIT_DAT, CamDrill.HIT_RONG, CamDrill.HIT_HEP -> Math.toDegrees(2.0 * asin((arm(p) / arm(posture(drill, 0f))).coerceAtMost(1f)))
            CamDrill.HIT_MONG -> angle(p, Part.VAI, Part.KHUYU, Part.CO_TAY)
            CamDrill.SQUAT, CamDrill.LUNGE -> angle(p, Part.HONG, Part.GOI, Part.MAT_CA)
            CamDrill.GAP_BUNG -> angle(p, Part.VAI, Part.HONG, Part.GOI)
            CamDrill.NANG_CHAN, CamDrill.PLANK -> angle(p, Part.VAI, Part.HONG, Part.MAT_CA)
        }
    }

    /** Đi tới đâu thì góc chính bằng [degrees]. */
    private fun depthAt(drill: CamDrill, degrees: Double) = (0..1000).map { it / 1000f }.minBy { abs(main(drill, it) - degrees) }

    @Test
    fun `hinh huong dan dung voi cach dem`() {
        CamDrill.entries.forEach { drill ->
            val path = (0..20).map { main(drill, it / 20f) }
            if (drill == CamDrill.BAY_VAI) {
                assertTrue("$path", path.first() < drill.open - 5 && path.last() in 80.0..100.0)
                assertEquals(path.sorted(), path)
            } else {
                assertTrue("$drill $path", path.first() > drill.open + 3 && path.last() < drill.deep - 5)
                // Càng làm thì góc càng nhỏ, không có đoạn nào giật lại.
                assertEquals("$drill", path.sortedDescending(), path)
            }
        }
        // Lunge: cả hai gối khoảng 80–100. Chổng mông: góc ở hông luôn trong 60–110.
        val low = posture(CamDrill.LUNGE, 1f)
        listOf(low.near, low.far).forEach { side -> assertTrue(angle(Posture(side, side, low.head, low.feet), Part.HONG, Part.GOI, Part.MAT_CA) in 80.0..100.0) }
        (0..10).forEach { assertTrue(angle(posture(CamDrill.HIT_MONG, it / 10f), Part.VAI, Part.HONG, Part.MAT_CA) in 60.0..110.0) }
        fun grip(drill: CamDrill) = posture(drill, 0f).run { (near.getValue(Part.CO_TAY).x - far.getValue(Part.CO_TAY).x) / (near.getValue(Part.VAI).x - far.getValue(Part.VAI).x) }
        assertTrue(grip(CamDrill.HIT_RONG) in CamDrill.HIT_RONG.grip!! && grip(CamDrill.HIT_HEP) in CamDrill.HIT_HEP.grip!!)
    }

    @Test
    fun `lam du bien do thi dem dung, may nhanh hay cham deu duoc`() {
        for (drill in moving) for (fps in listOf(8, 12, 20, 30)) for (seconds in listOf(1.4f, 2f, 3.5f)) for (seed in 1..5) {
            val a = Athlete(drill, fps, shake = 0.006f, yaw = seed * 5 - 5, mirror = seed % 2 == 0, seed = seed)
            a.nearLeft = seed % 2 == 0
            a.hold(0f, 800)
            val name = "$drill $fps hình/giây, $seconds giây/cái, lần $seed"
            assertEquals("$name: ${a.counter.hint}", CamPhase.READY, a.counter.phase)
            a.reps(10, seconds)
            assertEquals("$name: ${a.counter.why} ${a.hints}", 10, a.counter.count)
            assertEquals(name, null, a.counter.why)
            if (!drill.aim.front) assertEquals(name, a.nearLeft, a.counter.left)
            assertEquals(name, if (drill == CamDrill.LUNGE) (if (a.nearLeft) Leg.TRAI else Leg.PHAI) else null, a.counter.leg)
        }
    }

    @Test
    fun `lam nua chung thi khong tinh va nhac lam them`() {
        val more = mapOf(CamDrill.BAY_VAI to "Nâng cao hơn", CamDrill.GAP_BUNG to "Gập lên cao hơn", CamDrill.NANG_CHAN to "Nâng chân cao hơn")
        for (drill in moving) {
            val rising = drill == CamDrill.BAY_VAI
            // Thiếu 8 độ nữa mới tới mức đã nới.
            val short = if (rising) drill.deep - CamPlan.GIVE - 8 else drill.deep + CamPlan.GIVE + 8
            val a = Athlete(drill, fps = 20)
            a.hold(0f, 800)
            a.reps(4, deep = depthAt(drill, short.toDouble()))
            assertEquals("$drill", 0, a.counter.count)
            assertEquals("$drill", setOf(more[drill] ?: RepCounter.DEEPER), a.hints)
            assertTrue("$drill ${a.counter.why}", a.counter.why!!.startsWith("góc ${if (rising) "lớn" else "nhỏ"} nhất ${a.counter.peak}°"))
            // Lunge lấy cả góc của gối bên kia nên lệch hơn các bài khác.
            assertTrue("$drill ${a.counter.peak} $short", abs(a.counter.peak!! - short) <= if (drill == CamDrill.LUNGE) 7 else 3)
            // Làm đủ thì tính ngay, lời nhắc tắt.
            a.reps(1)
            assertEquals("$drill", 1 to null, a.counter.count to a.counter.hint)
        }
    }

    @Test
    fun `muc goc duoc noi dung bang so trong bang`() {
        fun count(knee: Int) = Athlete(CamDrill.SQUAT, fps = 30).run {
            hold(0f, 800)
            val d = depthAt(drill, knee.toDouble())
            repeat(2) { for (i in 0..20) show(frame(d * i / 20)); hold(d, 300); for (i in 20 downTo 0) show(frame(d * i / 20)); hold(0f, 300) }
            counter.count
        }
        val limit = CamDrill.SQUAT.deep + CamPlan.GIVE
        assertEquals(0 to 2, count(limit + 2) to count(limit - 2))
    }

    @Test
    fun `hit dat sau nhu trong anh mau thi duoc tinh`() {
        // Ảnh mẫu: lúc xuống, khoảng cách thẳng từ vai tới cổ tay còn 0,689 lần lúc lên.
        fun count(part: Double) = Athlete(CamDrill.HIT_DAT, shake = 0.003f).run {
            hold(0f, 800)
            reps(3, deep = depthAt(drill, Math.toDegrees(2 * asin(part))))
            counter.count
        }
        assertEquals(3 to 0, count(0.689) to count(0.79))
    }

    @Test
    fun `khong duoi het tay hoac chan thi chua xong mot cai`() {
        for ((drill, hint) in listOf(CamDrill.SQUAT to RepCounter.STAND, CamDrill.HIT_RONG to RepCounter.ARMS, CamDrill.HIT_MONG to RepCounter.ARMS, CamDrill.GAP_BUNG to "Nằm hẳn xuống", CamDrill.BAY_VAI to "Hạ tay sát người")) {
            val a = Athlete(drill)
            a.hold(0f, 800)
            // Mới về được nửa đường đã làm tiếp.
            a.reps(4, top = 0.42f)
            assertEquals("$drill", 0, a.counter.count)
            assertTrue("$drill ${a.hints}", hint in a.hints)
            a.hold(0f, 400)
            assertEquals("$drill", 1, a.counter.count)
        }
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
        CamDrill.entries.forEach { drill ->
            assertEquals("$drill", null, hint(drill))
            assertEquals("$drill", if (drill.aim.front) RepCounter.TURN_FRONT else RepCounter.TURN_SIDE, hint(drill, yaw = if (drill.aim.front) 75 else 60))
        }
        // Đứng gần quá: chân hoặc tay ra ngoài hình.
        assertEquals(RepCounter.BACK_OFF, hint(CamDrill.SQUAT) { tall = 130f; floor = -20f })
        assertEquals(RepCounter.BACK_OFF, hint(CamDrill.HIT_RONG) { tall = 90f })
        // Máy ngửa lên: phía trên trống nhiều mà chân bị khuất.
        assertEquals(RepCounter.TILT, hint(CamDrill.SQUAT) { floor = -20f })
    }

    @Test
    fun `hit dat rong va hep phai dat tay dung khoang`() {
        fun run(drill: CamDrill, hands: CamDrill) = Athlete(drill, shake = 0.003f).run {
            pose = { posture(hands, it) }
            hold(0f, 900)
            reps(3)
            counter.count to hints.toList()
        }
        assertEquals(0 to listOf(RepCounter.NARROWER), run(CamDrill.HIT_HEP, CamDrill.HIT_DAT))
        assertEquals(0 to listOf(RepCounter.WIDER), run(CamDrill.HIT_RONG, CamDrill.HIT_HEP))
        // Hai tay cách nhau 1,6 lần vai: tính là rộng, và hít đất thường thì tay rộng hay hẹp đều được.
        for ((drill, hands) in listOf(CamDrill.HIT_RONG to CamDrill.HIT_DAT, CamDrill.HIT_DAT to CamDrill.HIT_HEP, CamDrill.HIT_DAT to CamDrill.HIT_RONG)) {
            assertEquals("$drill, tay kiểu $hands", 3 to emptyList<String>(), run(drill, hands))
        }
    }

    @Test
    fun `dung co tay khong phai hit dat, hat got khong phai squat`() {
        // Đứng quay mặt vào máy, đưa hai tay ra trước rồi co lại.
        val a = Athlete(CamDrill.HIT_DAT)
        a.tall = 230f
        a.pose = { d -> posture(CamDrill.BAY_VAI, 0f).run { Posture(near + (Part.CO_TAY to Spot(22f, 92f + 40 * d)), far + (Part.CO_TAY to Spot(-22f, 92f + 40 * d)), head, feet) } }
        a.hold(0f, 1000)
        a.reps(3)
        assertEquals(0 to "Vào tư thế hít đất", a.counter.count to a.counter.hint)
        // Hất gót ra sau: gối đủ góc nhưng hông không hạ.
        val b = Athlete(CamDrill.SQUAT)
        b.pose = { d ->
            val bend = Math.toRadians(85.0 * d)
            posture(CamDrill.SQUAT, 0f).run { (near + (Part.MAT_CA to Spot(near.getValue(Part.GOI).x - 43 * sin(bend).toFloat(), near.getValue(Part.GOI).y - 43 * cos(bend).toFloat()))).let { Posture(it, it, head, feet) } }
        }
        b.hold(0f, 800)
        b.reps(3)
        assertEquals(0 to "hông chưa hạ xuống", b.counter.count to b.counter.why)
    }

    @Test
    fun `dang hit dat ma dung day thi bo cai dang lam`() {
        val a = Athlete(CamDrill.HIT_DAT)
        a.tall = 200f
        a.hold(0f, 800)
        a.reps(2)
        for (i in 0..8) a.show(a.frame(i / 10f))
        a.pose = { posture(CamDrill.BAY_VAI, 0f) }
        a.hold(0f, 1000)
        assertEquals(2, a.counter.count)
        assertEquals(CamPhase.SETTING to "Vào tư thế hít đất", a.counter.phase to a.counter.hint)
    }

    @Test
    fun `chong mong phai giu mong cao`() {
        val a = Athlete(CamDrill.HIT_MONG)
        a.pose = { d -> posture(CamDrill.HIT_MONG, d).run { (near + (Part.HONG to near.getValue(Part.HONG).let { Spot(it.x, it.y - 32) })).let { Posture(it, it, head, feet) } } }
        a.hold(0f, 1000)
        a.reps(2)
        assertEquals(0, a.counter.count)
        assertTrue("${a.hints}", RepCounter.HIPS_UP in a.hints)
    }

    @Test
    fun `bay vai phai nang ca hai tay va khong qua cao`() {
        fun arm(side: Int, degrees: Double) = Math.toRadians(degrees - 90).let { t ->
            mapOf(Part.KHUYU to Spot(side * (19 + 28 * cos(t).toFloat()), 146 + 28 * sin(t).toFloat()), Part.CO_TAY to Spot(side * (19 + 53 * cos(t).toFloat()), 146 + 53 * sin(t).toFloat()))
        }
        fun run(right: (Float) -> Double, left: (Float) -> Double) = Athlete(CamDrill.BAY_VAI).run {
            pose = { d -> posture(CamDrill.BAY_VAI, 0f).run { Posture(near + arm(1, right(d)), far + arm(-1, left(d)), head, feet) } }
            hold(0f, 800)
            reps(3)
            this
        }
        assertEquals(3, run({ 10 + 80.0 * it }, { 10 + 80.0 * it }).counter.count)
        val high = run({ 10 + 120.0 * it }, { 10 + 120.0 * it })
        assertEquals(0, high.counter.count)
        assertTrue("${high.hints}", RepCounter.TOO_HIGH in high.hints)
        assertEquals(0, run({ 10 + 80.0 * it }, { 10.0 }).counter.count)
    }

    @Test
    fun `lunge dem rieng tung chan, squat khong duoc tinh la lunge`() {
        for (mirror in listOf(false, true)) for (nearLeft in listOf(true, false)) {
            val a = Athlete(CamDrill.LUNGE, shake = 0.004f, mirror = mirror)
            a.nearLeft = nearLeft
            a.hold(0f, 800)
            val legs = (0 until 4).map { i ->
                // Hai cái bước chân gần máy lên trước, hai cái bước chân kia.
                a.pose = { d -> posture(CamDrill.LUNGE, d).run { if (i < 2) this else Posture(far, near, head, feet.second to feet.first) } }
                a.reps(1)
                a.counter.leg
            }
            val (near, far) = if (nearLeft) Leg.TRAI to Leg.PHAI else Leg.PHAI to Leg.TRAI
            assertEquals(4, a.counter.count)
            assertEquals(listOf(near, near, far, far), legs)
        }
        val b = Athlete(CamDrill.LUNGE)
        b.pose = { posture(CamDrill.SQUAT, it) }
        b.hold(0f, 800)
        b.reps(3)
        assertEquals(0, b.counter.count)
        assertTrue("${b.hints}", RepCounter.STEP in b.hints)
    }

    @Test
    fun `gap bung phai co goi, nang chan phai thang goi`() {
        val a = Athlete(CamDrill.GAP_BUNG)
        a.pose = { d -> posture(CamDrill.GAP_BUNG, d).run { (near + (Part.GOI to Spot(44f, 12f)) + (Part.MAT_CA to Spot(88f, 8f))).let { Posture(it, it, head, feet) } } }
        a.hold(0f, 1000)
        a.reps(2)
        assertEquals(0 to "Nằm ngửa, co gối", a.counter.count to a.hints.single())
        val b = Athlete(CamDrill.NANG_CHAN)
        b.hold(0f, 800)
        // Nâng đùi lên mà cẳng chân thõng xuống.
        b.pose = { d -> posture(CamDrill.NANG_CHAN, d).run { near.getValue(Part.GOI).let { knee -> (near + (Part.MAT_CA to Spot(knee.x + 44 * cos(d), knee.y + 20 * d))).let { Posture(it, it, head, feet) } } } }
        b.reps(3)
        assertEquals(0, b.counter.count)
        assertTrue("${b.hints}", RepCounter.LEGS in b.hints)
    }

    @Test
    fun `plank thang nguoi thi dong ho moi chay`() {
        fun lift(cm: Float): (Float) -> Posture = { posture(CamDrill.PLANK, 0f).run { (near + (Part.HONG to near.getValue(Part.HONG).let { Spot(it.x, it.y + cm) })).let { Posture(it, it, head, feet) } } }
        for (fps in listOf(8, 15, 30)) {
            val a = Athlete(CamDrill.PLANK, fps, shake = 0.003f)
            a.hold(0f, 10_800)
            assertEquals("$fps hình/giây", 10, a.counter.count)
            assertEquals(CamPhase.MOVING, a.counter.phase)
            // Võng lưng: đồng hồ dừng trong một nhịp, có lời nhắc.
            a.hold(1f, 4000)
            assertTrue("${a.counter.count}", a.counter.count in 10..11)
            assertEquals(CamPhase.SETTING to RepCounter.HIPS_LIFT, a.counter.phase to a.counter.hint)
            a.pose = lift(24f)
            a.hold(0f, 2000)
            assertEquals(RepCounter.HIPS_DOWN, a.counter.hint)
            // Thẳng lại thì chạy tiếp từ chỗ cũ.
            val before = a.counter.count
            a.pose = lift(0f)
            a.hold(0f, 5400)
            assertTrue("$before ${a.counter.count}", a.counter.count - before in 5..6)
            assertEquals(null, a.counter.hint)
        }
        // Đứng thẳng cũng là "thẳng người" nhưng không phải plank.
        val b = Athlete(CamDrill.PLANK)
        b.tall = 250f
        b.pose = { posture(CamDrill.SQUAT, 0f) }
        b.hold(0f, 3000)
        assertEquals(0 to "Chống khuỷu tay, duỗi người", b.counter.count to b.counter.hint)
    }
}
