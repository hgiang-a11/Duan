package vn.hethong.core

import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Một điểm trên người trong hình. [x], [y] từ 0 đến 1 theo bề rộng và bề cao, [seen] là độ chắc chắn đang nhìn thấy. */
class Joint(val x: Float, val y: Float, val seen: Float) {
    val inside: Boolean get() = x in 0f..1f && y in 0f..1f
}

/**
 * Các điểm trên người trong một hình, đánh số theo MediaPipe (33 điểm). Không thấy ai thì [joints] rỗng.
 * [ratio] là bề rộng chia bề cao của hình, cần có để góc đo không bị méo.
 */
class BodyFrame(val ms: Long, val joints: List<Joint>, val ratio: Float)

/** Khớp dùng để đếm và số thứ tự của nó ở bên trái, bên phải. */
enum class Part(val label: String, val left: Int, val right: Int) {
    VAI("vai", 11, 12),
    KHUYU("khuỷu tay", 13, 14),
    CO_TAY("cổ tay", 15, 16),
    HONG("hông", 23, 24),
    GOI("gối", 25, 26),
    MAT_CA("mắt cá", 27, 28),
}

enum class CamPhase {
    /** Chưa thấy đủ khớp. */
    LOST,
    /** Thấy đủ khớp nhưng chưa đúng tư thế bắt đầu. */
    SETTING,
    /** Đang ở tư thế bắt đầu. */
    READY,
    /** Đang làm dở một cái. */
    MOVING,
}

/**
 * Đếm số cái từ các điểm trên người. Không dính gì tới camera hay Android nên kiểm thử được bằng số.
 *
 * Giữ tư thế bắt đầu một nhịp thì sẵn sàng. Góc chính rời khỏi mức duỗi thẳng là bắt đầu một cái, xuống đủ sâu rồi duỗi
 * thẳng lại mới tính là xong. Thiếu khớp thì không đếm, mất dấu quá lâu thì bỏ cái đang làm.
 */
class RepCounter(val drill: CamDrill) {
    var phase = CamPhase.LOST
        private set

    /** Lời nhắc ngắn cho người tập, null là không có gì phải nhắc. */
    var hint: String? = null
        private set
    var count = 0
        private set

    // Số đo để xem lại khi thấy đếm sai.
    /** Góc chính lúc này: khuỷu tay hoặc gối. */
    var angle: Int? = null
        private set
    /** Góc vai–hông–mắt cá lúc này, chỉ có ở bài phải giữ lưng thẳng. */
    var back: Int? = null
        private set
    /** Góc chính nhỏ nhất của lần vừa làm. */
    var lowest: Int? = null
        private set
    /** Vì sao lần vừa làm không được tính, null là có tính. */
    var why: String? = null
        private set
    /** Đang đo theo bên trái hay bên phải của người tập. */
    var left = false
        private set

    private val pushUp = drill == CamDrill.HIT_DAT
    private val needs = if (pushUp) listOf(Part.VAI, Part.KHUYU, Part.CO_TAY, Part.HONG, Part.MAT_CA) else listOf(Part.HONG, Part.GOI, Part.MAT_CA)
    private val stretch = if (pushUp) ARMS else STAND

    /** Tên góc chính. */
    val angleLabel: String = if (pushUp) "Khuỷu tay" else "Gối"

    private val angles = Median()
    private val backs = Median()
    private var lastMs = -1L
    private var seenMs = 0L
    /** Tư thế bắt đầu đúng (lúc đang vào tư thế) hoặc sai (lúc đã sẵn sàng) liên tục từ lúc nào. */
    private var since = -1L

    // Tư thế bắt đầu gần nhất: độ cao của vai hoặc hông, và chiều dài từ đó tới mắt cá.
    private var topY = 0f
    private var span = 1f

    // Cái đang làm dở.
    private var began = 0L
    private var low = 180f
    private var high = 0f
    private var deep = false
    private var bentMs = 0L
    private var upFrom = -1L

    private var waiting: String? = null
    private var waitingFrom = 0L
    private var sayUntil = 0L

    /** Bỏ cái đang làm dở và chờ vào lại tư thế. Số đã đếm vẫn giữ. */
    fun restart() {
        phase = CamPhase.LOST
        lastMs = -1
        since = -1
        hint = null
        waiting = null
        sayUntil = 0
        forget()
    }

    /** Xem một hình. Trả về true đúng ở hình mà một cái được tính. */
    fun see(f: BodyFrame): Boolean {
        if (lastMs >= 0 && f.ms - lastMs > LOST_MS) restart()
        val step = if (lastMs < 0) 0 else f.ms - lastMs
        lastMs = f.ms
        if (f.joints.size <= Part.MAT_CA.right) return lose(f.ms, COME)
        if (phase != CamPhase.MOVING) pickSide(f)
        val hidden = needs.map { it to f.joint(it) }.filter { (_, j) -> j.seen < SEEN || !j.inside }
        if (hidden.isNotEmpty()) return lose(f.ms, hiddenHint(f, hidden))
        seenMs = f.ms

        val p = Points(f)
        val raw = if (pushUp) degrees(p.shoulder, p.elbow, p.wrist) else degrees(p.hip, p.knee, p.ankle)
        val a = angles.add(raw)
        val b = backs.add(degrees(p.shoulder, p.hip, p.ankle))
        val bent = drill.straight != null && b < drill.straight
        angle = a.roundToInt()
        back = if (drill.straight != null) b.roundToInt() else null

        // Số giữa của 3 lần đo tới chậm hơn người một nhịp, nên mốc cao nhất chỉ ghi khi chính hình này còn duỗi thẳng.
        val top = raw > drill.open
        if (phase == CamPhase.MOVING) return move(f.ms, step, p, a, bent).also { if (phase == CamPhase.READY && top) mark(p) }
        val place = placeError(f, p)
        if (phase == CamPhase.READY) {
            val wrong = place ?: if (bent) STRAIGHT else null
            since = if (wrong == null) -1 else if (since < 0) f.ms else since
            if (wrong == null && top) mark(p)
            when {
                a < drill.open - LEAVE -> begin(f.ms, a)
                wrong != null && f.ms - since >= HOLD_MS -> {
                    phase = CamPhase.SETTING
                    since = -1
                }
            }
            suggest(wrong, f.ms)
            return false
        }
        phase = CamPhase.SETTING
        val wrong = place ?: when {
            a <= drill.open -> stretch
            bent -> if (p.kneeSeen && degrees(p.hip, p.knee, p.ankle) < KNEE_STRAIGHT) LEGS else STRAIGHT
            else -> null
        }
        suggest(wrong, f.ms)
        if (wrong != null) {
            since = -1
        } else {
            if (since < 0) since = f.ms
            if (f.ms - since >= HOLD_MS) {
                phase = CamPhase.READY
                since = -1
                mark(p)
            }
        }
        return false
    }

    /** Ghi lại tư thế bắt đầu, để biết vai hoặc hông đã hạ xuống bao nhiêu. */
    private fun mark(p: Points) {
        topY = p.mover.y
        span = hypot(p.mover.x - p.ankle.x, p.mover.y - p.ankle.y)
    }

    private fun begin(ms: Long, a: Float) {
        phase = CamPhase.MOVING
        since = -1
        began = ms
        low = a
        high = a
        deep = false
        bentMs = 0
        upFrom = -1
    }

    private fun move(ms: Long, step: Long, p: Points, a: Float, bent: Boolean): Boolean {
        if (ms >= sayUntil) hint = null
        // Đang hít đất mà ngồi hoặc đứng dậy: bỏ cái đang làm.
        upFrom = if (!pushUp || p.lying) -1 else if (upFrom < 0) ms else upFrom
        if (upFrom >= 0 && ms - upFrom >= HOLD_MS) {
            phase = CamPhase.SETTING
            since = -1
            return false
        }
        if (a < low) {
            low = a
            high = a
        }
        high = maxOf(high, a)
        if (bent) bentMs += step
        if (a < drill.deep && p.mover.y - topY >= span * (if (pushUp) DROP_SHOULDER else DROP_HIP)) {
            deep = true
            if (hint == DEEPER) hint = null
        }
        // Mới nhúc nhích ở tư thế bắt đầu, chưa phải là xuống.
        val tried = low < drill.open - WOBBLE
        when {
            bent && bentMs > HOLD_MS -> say(STRAIGHT, ms)
            !deep && tried && a > low + TURN -> say(DEEPER, ms)
            // Đã xuống đủ nhưng chưa duỗi hết mà lại xuống tiếp.
            deep && high <= drill.open && a < high - TURN -> say(stretch, ms)
        }
        if (a <= drill.open || !p.posed) return false

        phase = CamPhase.READY
        if (!tried) return false
        val took = ms - began
        lowest = low.roundToInt()
        why = when {
            !deep && low < drill.deep -> "${if (pushUp) "vai" else "hông"} chưa hạ xuống"
            !deep -> "góc nhỏ nhất $lowest°, cần dưới ${drill.deep}°"
            took < MIN_REP_MS -> "làm quá nhanh, $took phần nghìn giây"
            bentMs > took * BENT_SHARE -> "lưng cong quá lâu, cần từ ${drill.straight}°"
            else -> null
        }
        when {
            why == null -> {
                count++
                hint = null
                sayUntil = 0
            }
            !deep -> say(DEEPER, ms)
            took < MIN_REP_MS -> say(SLOWER, ms)
            else -> say(STRAIGHT, ms)
        }
        return why == null
    }

    private fun lose(ms: Long, text: String): Boolean {
        suggest(text, ms)
        // Khớp bị che một nhịp giữa chừng thì chờ, chưa bỏ cái đang làm.
        if (phase == CamPhase.MOVING && ms - seenMs < LOST_MS) return false
        phase = CamPhase.LOST
        since = -1
        forget()
        return false
    }

    private fun forget() {
        angle = null
        back = null
        angles.clear()
        backs.clear()
    }

    /** Chọn bên nhìn rõ hơn. Hai bên gần bằng nhau thì giữ bên cũ. */
    private fun pickSide(f: BodyFrame) {
        val l = needs.minOf { f.joints[it.left].seen }
        val r = needs.minOf { f.joints[it.right].seen }
        val next = if (l > r + 0.1f) true else if (r > l + 0.1f) false else left
        if (next != left) {
            left = next
            angles.clear()
            backs.clear()
        }
    }

    private fun BodyFrame.joint(part: Part) = joints[if (left) part.left else part.right]

    /** Khớp nằm ngoài hình: nếu phía trên đầu còn trống nhiều thì do máy ngửa lên, không thì do đứng gần quá. */
    private fun hiddenHint(f: BodyFrame, hidden: List<Pair<Part, Joint>>): String {
        val out = hidden.filterNot { it.second.inside }
        return when {
            out.isEmpty() -> "Chưa thấy rõ ${hidden.first().first.label}"
            out.all { it.second.y > 1f && it.second.x in 0f..1f } && f.joint(Part.VAI).y > EMPTY_ABOVE -> TILT
            else -> BACK_OFF
        }
    }

    /** Hướng người hoặc tư thế chưa đúng, chưa xét tới góc. */
    private fun placeError(f: BodyFrame, p: Points): String? = when {
        f.shoulderWidth() > SIDE_ON -> TURN_SIDE
        !p.posed -> if (pushUp) LIE else STAND
        else -> null
    }

    /** Lời nhắc theo tư thế: phải kéo dài một nhịp mới hiện, để chữ không nhấp nháy. */
    private fun suggest(text: String?, ms: Long) {
        if (text != waiting) {
            waiting = text
            waitingFrom = ms
        }
        if (text == null) {
            if (ms >= sayUntil) hint = null
        } else if (ms - waitingFrom >= SUGGEST_MS) {
            hint = text
        }
    }

    /** Lời nhắc về cái đang làm hoặc vừa làm: hiện ngay và ở lại một lúc. */
    private fun say(text: String, ms: Long) {
        hint = text
        sayUntil = ms + SAY_MS
    }

    private class Point(val x: Float, val y: Float)

    private inner class Points(private val f: BodyFrame) {
        private fun at(part: Part) = f.joint(part).let { Point(it.x * f.ratio, it.y) }
        val shoulder = at(Part.VAI)
        val elbow = at(Part.KHUYU)
        val wrist = at(Part.CO_TAY)
        val hip = at(Part.HONG)
        val knee = at(Part.GOI)
        val ankle = at(Part.MAT_CA)
        val kneeSeen: Boolean get() = f.joint(Part.GOI).seen >= SEEN

        /** Điểm phải hạ xuống trong mỗi cái. */
        val mover: Point get() = if (pushUp) shoulder else hip

        /** Người nằm ngang: đường vai–mắt cá nghiêng không quá 40° so với mặt sàn. */
        val lying: Boolean get() = abs(shoulder.y - ankle.y) <= abs(shoulder.x - ankle.x) * 0.84f

        /** Đang chống tay (hít đất) hoặc đang đứng (squat), chưa xét tới góc. */
        val posed: Boolean
            get() = if (pushUp) lying && wrist.y - shoulder.y > hypot(shoulder.x - ankle.x, shoulder.y - ankle.y) * HAND_BELOW
            else hip.y < knee.y && knee.y < ankle.y
    }

    private fun degrees(a: Point, b: Point, c: Point): Float {
        val ux = a.x - b.x
        val uy = a.y - b.y
        val vx = c.x - b.x
        val vy = c.y - b.y
        return abs(Math.toDegrees(atan2((ux * vy - uy * vx).toDouble(), (ux * vx + uy * vy).toDouble()))).toFloat()
    }

    /** Bề rộng hai vai so với chiều dài thân: đứng ngang thì gần 0, quay mặt vào máy thì gần 1. */
    private fun BodyFrame.shoulderWidth(): Float {
        val (l, r) = joints[Part.VAI.left] to joints[Part.VAI.right]
        val (hl, hr) = joints[Part.HONG.left] to joints[Part.HONG.right]
        if (listOf(l, r, hl, hr).any { it.seen < SEEN }) return 0f
        val torso = hypot((l.x + r.x - hl.x - hr.x) / 2 * ratio, (l.y + r.y - hl.y - hr.y) / 2)
        return hypot((l.x - r.x) * ratio, l.y - r.y) / torso.coerceAtLeast(0.001f)
    }

    /** Lấy số giữa của 3 lần đo gần nhất, để một hình đo lệch không làm đếm sai. */
    private class Median {
        private val last = ArrayDeque<Float>()
        fun add(v: Float): Float {
            last += v
            if (last.size > 3) last.removeFirst()
            return if (last.size < 3) v else last.sorted()[1]
        }
        fun clear() = last.clear()
    }

    companion object {
        const val COME = "Vào khung hình"
        const val BACK_OFF = "Lùi ra xa"
        const val TILT = "Ngả máy xuống một chút"
        const val TURN_SIDE = "Xoay ngang người"
        const val LIE = "Vào tư thế hít đất"
        const val STAND = "Đứng thẳng lên"
        const val ARMS = "Duỗi thẳng tay"
        const val LEGS = "Duỗi thẳng chân"
        const val STRAIGHT = "Giữ lưng thẳng"
        const val DEEPER = "Xuống sâu hơn"
        const val SLOWER = "Chậm lại"

        /** Khớp được coi là nhìn thấy từ mức này. */
        private const val SEEN = 0.5f
        /** Giữ tư thế bắt đầu chừng này thì sẵn sàng, sai tư thế chừng này mới tính là sai. */
        private const val HOLD_MS = 300L
        /** Mất dấu lâu hơn thì bỏ cái đang làm. */
        private const val LOST_MS = 1000L
        /** Một cái nhanh hơn mức này là do đo nhầm. */
        private const val MIN_REP_MS = 500L
        private const val SUGGEST_MS = 400L
        private const val SAY_MS = 2500L
        /** Nhỏ hơn mức duỗi thẳng từng này độ mới tính là bắt đầu xuống, để góc rung quanh mức đó không đổi màu liên tục. */
        private const val LEAVE = 10
        /** Chưa xuống quá từng này độ thì chỉ là nhúc nhích, không nhắc gì. */
        private const val WOBBLE = 35
        /** Đổi chiều từng này độ mới coi là đang đi lên hoặc đi xuống. */
        private const val TURN = 12
        /** Hai vai rộng quá mức này so với thân là chưa đứng ngang. */
        private const val SIDE_ON = 0.5f
        /** Hông phải hạ ít nhất chừng này chiều dài chân, vai phải hạ ít nhất chừng này chiều dài người. */
        private const val DROP_HIP = 0.15f
        private const val DROP_SHOULDER = 0.05f
        /** Bàn tay phải thấp hơn vai chừng này chiều dài người thì mới là đang chống tay. */
        private const val HAND_BELOW = 0.15f
        /** Lưng cong quá phần này của thời gian làm thì cái đó không tính. */
        private const val BENT_SHARE = 0.35f
        private const val KNEE_STRAIGHT = 150
        /** Vai nằm thấp hơn mức này trong hình là phía trên còn trống nhiều. */
        private const val EMPTY_ABOVE = 0.3f
    }
}
