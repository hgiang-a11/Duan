package vn.hethong.core

import kotlin.math.abs
import kotlin.math.asin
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

enum class Leg(val label: String) { TRAI("chân trái"), PHAI("chân phải") }

enum class CamPhase {
    /** Chưa thấy đủ khớp. */
    LOST,
    /** Thấy đủ khớp nhưng chưa đúng tư thế bắt đầu. */
    SETTING,
    /** Đang ở tư thế bắt đầu. */
    READY,
    /** Đang làm dở một cái, hoặc đồng hồ đang chạy. */
    MOVING,
}

/**
 * Đếm số cái từ các điểm trên người. Không dính gì tới camera hay Android nên kiểm thử được bằng số.
 *
 * Giữ tư thế bắt đầu một nhịp thì sẵn sàng. Góc chính rời khỏi mức bắt đầu là đang làm một cái, đi hết đường rồi về lại
 * mức đó mới tính là xong. Thiếu khớp thì không đếm, mất dấu quá lâu thì bỏ cái đang làm. Bài tính giờ (plank) thì mỗi
 * giây giữ đúng tư thế được tính như một cái.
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
    /** Góc chính lúc này. */
    var angle: Int? = null
        private set
    /** Số đo phụ của bài: khoảng cách hai tay, góc hông, góc gối. */
    var extra: String? = null
        private set
    /** Góc chính ở cuối đường đi của lần vừa làm. */
    var peak: Int? = null
        private set
    /** Vì sao lần vừa làm không được tính, null là có tính. */
    var why: String? = null
        private set
    /** Đang đo theo bên trái hay bên phải của người tập. Bài quay trước mặt thì đo cả hai bên. */
    var left = true
        private set
    /** Chân bước lên trước ở cái vừa tính, chỉ có ở bài đếm theo từng chân. */
    var leg: Leg? = null
        private set

    private val habit = habits.getValue(drill)

    // Trong lớp này góc luôn đi từ lớn xuống nhỏ. Bài có góc đi từ nhỏ lên lớn (bay vai) thì lấy 180 trừ đi.
    private val rising = drill.open < drill.deep
    private val top = turned(drill.open.toFloat()) - CamPlan.GIVE
    private val bottom = turned(drill.deep.toFloat()) + CamPlan.GIVE
    private fun turned(v: Float) = if (rising) 180 - v else v

    private val opens = Median()
    private val deeps = Median()
    private var lastMs = -1L
    private var seenMs = 0L
    /** Tư thế bắt đầu đúng (lúc đang vào tư thế) hoặc sai (lúc đã sẵn sàng) liên tục từ lúc nào. */
    private var since = -1L

    // Tư thế bắt đầu gần nhất: độ cao của điểm phải di chuyển, cỡ người, và chiều dài cánh tay duỗi thẳng trên hình.
    private var startY = 0f
    private var size = 1f
    private var reach = 0f
    private var lastArm = 0f

    // Cái đang làm dở.
    private var began = 0L
    private var low = 180f
    private var high = 0f
    private var deep = false
    private var flawMs = 0L
    private var flaw = ""
    private var awayFrom = -1L
    private var straightFrom = -1L
    private var votes = 0
    private var held = 0L

    private var waiting: String? = null
    private var waitingFrom = 0L
    private var sayUntil = 0L

    /** Bỏ cái đang làm dở và chờ vào lại tư thế. Số đã đếm vẫn giữ. */
    fun restart() {
        phase = CamPhase.LOST
        lastMs = -1
        since = -1
        reach = 0f
        hint = null
        waiting = null
        sayUntil = 0
        forget()
    }

    /** Xem một hình. Trả về true đúng ở hình mà một cái (hoặc một giây) được tính. */
    fun see(f: BodyFrame): Boolean {
        if (lastMs >= 0 && f.ms - lastMs > LOST_MS) restart()
        val step = if (lastMs < 0) 0 else f.ms - lastMs
        lastMs = f.ms
        if (f.joints.size <= Part.MAT_CA.right) return lose(f.ms, COME)
        if (phase != CamPhase.MOVING && !drill.aim.front) pickSide(f)
        hiddenHint(f)?.let { return lose(f.ms, it) }
        seenMs = f.ms

        val look = read(Body(f))
        val a = opens.add(look.open)
        val d = deeps.add(look.deep)
        // Hai tay hoặc hai chân lệch nhau thì hiện bên đang được xét: lúc về là bên chưa về, lúc đi là bên chưa tới.
        angle = turned(if (phase == CamPhase.MOVING && !deep) d else a).roundToInt()
        extra = look.extra
        if (drill.timed) return hold(f.ms, step, look, a)
        if (phase == CamPhase.MOVING) return move(f.ms, step, look, a, d)
        if (phase == CamPhase.READY) {
            val wrong = look.place ?: look.flaw
            since = if (wrong == null) -1 else if (since < 0) f.ms else since
            if (wrong == null && look.open > top) mark(look, step)
            when {
                a < top - LEAVE -> begin(f.ms, d)
                wrong != null && f.ms - since >= HOLD_MS -> {
                    phase = CamPhase.SETTING
                    since = -1
                }
            }
            suggest(wrong, f.ms)
            return false
        }
        phase = CamPhase.SETTING
        reach = 0f
        val wrong = look.place ?: look.flaw ?: if (a <= top) habit.stretch else null
        suggest(wrong, f.ms)
        if (wrong != null) {
            since = -1
        } else {
            if (since < 0) since = f.ms
            if (f.ms - since >= HOLD_MS) {
                phase = CamPhase.READY
                since = -1
                mark(look, step)
            }
        }
        return false
    }

    /** Ghi lại tư thế bắt đầu, để biết người đã di chuyển thật bao nhiêu và tay duỗi thẳng thì dài bao nhiêu. */
    private fun mark(look: Look, step: Long) {
        startY = look.mover
        // Lấy lúc tay dài nhất, nhưng quên dần để người tập nhích ra xa máy vẫn đo đúng. Tay đang ngắn dần là do bắt đầu
        // hạ người xuống thì không quên, để xuống chậm hay nhanh đều ra cùng một góc.
        val fade = if (look.arm < lastArm * FOLDING) 0f else step * FORGET / 1000
        reach = maxOf(look.arm, reach * (1 - fade))
        lastArm = look.arm
        size = if (look.arm > 0) reach else look.size
    }

    private fun begin(ms: Long, d: Float) {
        phase = CamPhase.MOVING
        since = -1
        lastArm = 0f
        began = ms
        low = d
        high = d
        deep = false
        flawMs = 0
        awayFrom = -1
        straightFrom = -1
        votes = 0
    }

    private fun move(ms: Long, step: Long, look: Look, a: Float, d: Float): Boolean {
        if (ms >= sayUntil) hint = null
        // Đang làm mà đứng dậy hoặc bỏ tư thế: bỏ cái đang làm.
        awayFrom = if (!look.away) -1 else if (awayFrom < 0) ms else awayFrom
        if (awayFrom >= 0 && ms - awayFrom >= HOLD_MS) {
            phase = CamPhase.SETTING
            since = -1
            return false
        }
        if (d < low) {
            low = d
            high = d
        }
        high = maxOf(high, d)
        look.flaw?.let {
            flawMs += step
            flaw = it
        }
        votes += look.lead
        if (d < bottom && habit.way * (look.mover - startY) >= size * habit.travel) {
            deep = true
            if (hint == habit.deeper) hint = null
        }
        // Mới nhúc nhích ở tư thế bắt đầu, chưa phải là đang làm.
        val tried = low < top - (top - bottom) * TRIED
        when {
            look.flaw != null && flawMs > HOLD_MS -> say(look.flaw, ms)
            !deep && tried && d > low + TURN -> say(habit.deeper, ms)
            // Đã đi hết đường nhưng chưa về hẳn mà lại làm tiếp.
            deep && a <= top && high > low + TURN * 2 && d < high - TURN -> say(habit.stretch, ms)
        }
        // Tay nhìn đã thẳng mà ngắn hơn lần trước là do người nhích ra xa máy: giữ yên một lúc thì tin.
        straightFrom = if (!look.straight) -1 else if (straightFrom < 0) ms else straightFrom
        val back = a > top || (straightFrom >= 0 && ms - straightFrom >= STEADY_MS)
        if (!back || look.away) return false

        phase = CamPhase.READY
        mark(look, ms - began)
        if (!tried) return false
        val took = ms - began
        peak = turned(low).roundToInt()
        why = when {
            !deep && low < bottom -> habit.still
            !deep -> if (rising) "góc lớn nhất $peak°, cần từ ${drill.deep}°" else "góc nhỏ nhất $peak°, cần dưới ${drill.deep}°"
            took < MIN_REP_MS -> "làm quá nhanh, $took phần nghìn giây"
            flawMs > took * habit.allow -> flaw.replaceFirstChar(Char::lowercase)
            else -> null
        }
        when {
            why == null -> {
                count++
                leg = if (drill == CamDrill.LUNGE) (if (votes >= 0) Leg.TRAI else Leg.PHAI) else null
                hint = null
                sayUntil = 0
            }
            !deep -> say(habit.deeper, ms)
            took < MIN_REP_MS -> say(SLOWER, ms)
            else -> say(flaw, ms)
        }
        return why == null
    }

    /**
     * Bài tính giờ: giữ đúng tư thế thì đồng hồ chạy, sai quá một nhịp thì dừng, đúng lại thì chạy tiếp. Đồng hồ đang
     * chạy thì mức góc nới thêm một chút, để người hơi rung không làm nó chạy rồi dừng liên tục.
     */
    private fun hold(ms: Long, step: Long, look: Look, a: Float): Boolean {
        val wrong = look.place ?: look.flaw ?: if (a < if (phase == CamPhase.MOVING) top - CamPlan.GIVE else top) look.bent else null
        suggest(wrong, ms)
        if (phase == CamPhase.MOVING) {
            since = if (wrong == null) -1 else if (since < 0) ms else since
            if (since >= 0 && ms - since >= HOLD_MS) {
                phase = CamPhase.SETTING
                since = -1
                return false
            }
            held += step
            if (held < 1000) return false
            held -= 1000
            count++
            return true
        }
        if (wrong != null) {
            phase = CamPhase.SETTING
            since = -1
        } else {
            phase = CamPhase.READY
            if (since < 0) since = ms
            if (ms - since >= HOLD_MS) {
                phase = CamPhase.MOVING
                since = -1
            }
        }
        return false
    }

    private fun lose(ms: Long, text: String): Boolean {
        suggest(text, ms)
        // Khớp bị che một nhịp giữa chừng thì chờ, chưa bỏ cái đang làm.
        if (phase == CamPhase.MOVING && ms - seenMs < LOST_MS) return false
        phase = CamPhase.LOST
        since = -1
        reach = 0f
        forget()
        return false
    }

    private fun forget() {
        angle = null
        extra = null
        opens.clear()
        deeps.clear()
    }

    /** Chọn bên nhìn rõ hơn. Hai bên gần bằng nhau thì giữ bên cũ. */
    private fun pickSide(f: BodyFrame) {
        val l = habit.needs.minOf { f.joints[it.left].seen }
        val r = habit.needs.minOf { f.joints[it.right].seen }
        val next = if (l > r + 0.1f) true else if (r > l + 0.1f) false else left
        if (next != left) {
            left = next
            opens.clear()
            deeps.clear()
        }
    }

    /**
     * Thiếu khớp nào thì nhắc, đủ thì null. Khớp nằm ngoài hình: nếu phía trên đầu còn trống nhiều thì do máy ngửa lên,
     * không thì do đứng gần quá.
     */
    private fun hiddenHint(f: BodyFrame): String? {
        fun Part.on(side: Boolean) = f.joints[if (side) this.left else right]
        // Nhìn từ phía đầu thì khuỷu tay và cổ tay hay bị vai, đầu che bớt nên thấy lờ mờ là đủ.
        fun enough(part: Part) = if (drill.aim == Aim.SAN_TRUOC && part != Part.VAI) FAINT else SEEN
        val near = habit.needs.map { it to it.on(left) }.filter { (part, j) -> j.seen < enough(part) || !j.inside }
        val far = when {
            drill.aim.front -> habit.needs.map { it to it.on(!left) }.filter { (part, j) -> j.seen < enough(part) || !j.inside }
            // Chân bên kia bị chân gần máy che bớt nên chỉ cần thấy lờ mờ.
            drill == CamDrill.LUNGE -> listOf(Part.GOI, Part.MAT_CA).map { it to it.on(!left) }.filter { (_, j) -> j.seen < FAINT || !j.inside }
            else -> emptyList()
        }
        val hidden = near + far
        val out = hidden.filterNot { it.second.inside }
        return when {
            hidden.isEmpty() -> null
            out.isEmpty() -> "Chưa thấy rõ ${hidden.first().first.label}"
            out.all { it.second.y > 1f && it.second.x in 0f..1f } && Part.VAI.on(left).y > EMPTY_ABOVE -> TILT
            else -> BACK_OFF
        }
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

    // -----------------------------------------------------------------------
    // Đo từng bài
    // -----------------------------------------------------------------------

    /** Một hình đã đo theo cách của bài. */
    private class Look(
        /** Góc để xét đã về tư thế bắt đầu chưa. */
        val open: Float,
        /** Góc để xét đã đi hết đường chưa. */
        val deep: Float = open,
        /** Độ cao của điểm phải di chuyển, và cỡ người để so. */
        val mover: Float,
        val size: Float,
        /** Chưa đúng hướng hoặc chưa vào đúng kiểu tư thế của bài. */
        val place: String? = null,
        /** Đang sai dáng. */
        val flaw: String? = null,
        /** Nhắc gì khi người chưa thẳng, chỉ dùng ở bài tính giờ. */
        val bent: String? = null,
        /** Đang làm mà bỏ hẳn tư thế: ngồi hoặc đứng dậy. */
        val away: Boolean = false,
        val arm: Float = 0f,
        /** Nhìn trên hình thì tay đã duỗi thẳng, chưa xét tới chiều dài. */
        val straight: Boolean = false,
        /** 1 là chân trái đang ở trước, -1 là chân phải, 0 là không rõ. */
        val lead: Int = 0,
        val extra: String? = null,
    )

    private class Point(val x: Float, val y: Float)

    /** Các điểm đã tính đúng tỉ lệ ngang dọc của hình, [Point.y] hướng lên trên. */
    private inner class Body(private val f: BodyFrame) {
        operator fun get(part: Part) = spot(if (left) part.left else part.right)
        fun far(part: Part) = spot(if (left) part.right else part.left)
        fun mid(part: Part) = middle(get(part), far(part))
        fun seen(part: Part) = f.joints[if (left) part.left else part.right].seen
        fun spot(i: Int) = f.joints[i].let { Point(it.x * f.ratio, -it.y) }

        /** Bề rộng hai vai so với chiều dài thân: đứng ngang thì gần 0, quay mặt vào máy thì gần 1. */
        val width: Float
            get() {
                val all = listOf(Part.VAI, Part.HONG).flatMap { listOf(f.joints[it.left], f.joints[it.right]) }
                if (all.any { it.seen < SEEN }) return 0f
                return far(get(Part.VAI), far(Part.VAI)) / far(mid(Part.VAI), mid(Part.HONG)).coerceAtLeast(0.001f)
            }
    }

    private fun read(b: Body): Look = when (drill) {
        CamDrill.BAY_VAI -> readRaise(b)
        CamDrill.HIT_DAT, CamDrill.HIT_RONG, CamDrill.HIT_HEP -> readPush(b)
        CamDrill.HIT_MONG -> readPike(b)
        CamDrill.SQUAT -> readSquat(b)
        CamDrill.LUNGE -> readLunge(b)
        CamDrill.GAP_BUNG -> readSitUp(b)
        CamDrill.NANG_CHAN -> readLegs(b)
        CamDrill.PLANK -> readPlank(b)
    }

    /** Đo so với đường giữa người, vì hông hẹp hơn vai nên đường vai–hông của từng bên bị xiên. */
    private fun readRaise(b: Body): Look {
        val (chest, waist) = b.mid(Part.VAI) to b.mid(Part.HONG)
        fun arm(shoulder: Point, elbow: Point) = between(elbow.x - shoulder.x, elbow.y - shoulder.y, waist.x - chest.x, waist.y - chest.y)
        val arms = listOf(arm(b[Part.VAI], b[Part.KHUYU]), arm(b.far(Part.VAI), b.far(Part.KHUYU)))
        return Look(
            open = 180 - arms.max(), deep = 180 - arms.min(), mover = b.mid(Part.KHUYU).y, size = far(chest, waist),
            place = when {
                chest.y - waist.y < abs(chest.x - waist.x) * 2 -> habit.pose
                b.width < FACING -> TURN_FRONT
                else -> null
            },
            flaw = if (arms.max() > drill.keep!!.last + OVER) TOO_HIGH else null,
        )
    }

    /**
     * Hít đất nhìn từ phía đầu. Khuỷu tay đưa ra sau nên góc trên hình lớn hơn góc thật. Vai và bàn tay thì luôn nằm
     * trên một mặt phẳng đứng, nên góc thật tính được từ khoảng cách vai–cổ tay so với lúc tay duỗi thẳng.
     */
    private fun readPush(b: Body): Look {
        val (chest, hands, waist) = Triple(b.mid(Part.VAI), b.mid(Part.CO_TAY), b.mid(Part.HONG))
        val shoulders = far(b[Part.VAI], b.far(Part.VAI)).coerceAtLeast(0.001f)
        val seen = (degrees(b[Part.VAI], b[Part.KHUYU], b[Part.CO_TAY]) + degrees(b.far(Part.VAI), b.far(Part.KHUYU), b.far(Part.CO_TAY))) / 2
        val arm = (far(b[Part.VAI], b[Part.CO_TAY]) + far(b.far(Part.VAI), b.far(Part.CO_TAY))) / 2
        val part = if (reach > 0) arm / reach else 1f
        val real = Math.toDegrees(2.0 * asin(part.coerceAtMost(1f))).toFloat()
        val grip = abs(b[Part.CO_TAY].x - b.far(Part.CO_TAY).x) / shoulders
        val feet = b.mid(Part.MAT_CA)
        // Đứng hoặc quỳ thẳng người: hông thấp hơn vai nhiều, hoặc chân thấp hơn bàn tay.
        val up = (chest.y - waist.y) / shoulders > UPRIGHT || (b.seen(Part.MAT_CA) >= SEEN && (hands.y - feet.y) / shoulders > FEET_BELOW)
        return Look(
            // Tay duỗi thẳng vẫn hơi gãy khi nhìn thẳng, và chiều dài đo gần mức tối đa thì không còn phân biệt được góc.
            open = minOf(seen + CARRY, if (part >= FULL) 180f else real),
            deep = minOf(seen, real), mover = chest.y, size = arm, arm = arm, away = up,
            straight = seen + CARRY > top && real > bottom,
            place = when {
                arm / shoulders > SIDEWAYS -> TURN_FRONT
                up -> habit.pose
                chest.y - hands.y < shoulders * HANDS_BELOW -> habit.pose
                drill.grip != null && grip < drill.grip.start * (1 - GRIP_SLIP) -> WIDER
                drill.grip != null && grip > drill.grip.endInclusive * (1 + GRIP_SLIP) -> NARROWER
                else -> null
            },
            extra = "Hai tay: ${"%.1f".format(grip).replace('.', ',')} lần vai",
        )
    }

    private fun readPike(b: Body): Look {
        val torso = far(b[Part.VAI], b[Part.HONG])
        val hip = degrees(b[Part.VAI], b[Part.HONG], b[Part.MAT_CA])
        val low = b[Part.HONG].y - b[Part.VAI].y < torso * 0.2f || b[Part.HONG].y - b[Part.MAT_CA].y < torso * 0.5f
        val range = drill.keep!!
        return Look(
            open = degrees(b[Part.VAI], b[Part.KHUYU], b[Part.CO_TAY]), mover = b[Part.VAI].y, size = torso, away = low,
            place = sideways(b) ?: if (low || b[Part.VAI].y < b[Part.CO_TAY].y) habit.pose else null,
            flaw = if (hip > range.last + CamPlan.GIVE) HIPS_UP else if (hip < range.first - CamPlan.GIVE) FEET_BACK else null,
            extra = "Hông: ${hip.roundToInt()}°",
        )
    }

    private fun standing(b: Body) = b[Part.HONG].y > b[Part.GOI].y && b[Part.GOI].y > b[Part.MAT_CA].y

    private fun readSquat(b: Body) = Look(
        open = degrees(b[Part.HONG], b[Part.GOI], b[Part.MAT_CA]), mover = b[Part.HONG].y, size = far(b[Part.HONG], b[Part.MAT_CA]),
        place = sideways(b) ?: if (standing(b)) null else habit.pose, away = !standing(b),
    )

    /**
     * Hai gối cùng gập: một gối phải gập đủ, gối còn lại gập khoảng đó là được. Chân bên kia bị chân gần máy che bớt nên
     * góc của nó đo kém, được rộng hơn nữa.
     */
    private fun readLunge(b: Body): Look {
        val near = degrees(b[Part.HONG], b[Part.GOI], b[Part.MAT_CA])
        val far = degrees(b.far(Part.HONG), b.far(Part.GOI), b.far(Part.MAT_CA))
        // Mũi bàn chân chỉ hướng mặt đang quay về.
        val face = b.spot(LEFT_TOE).x - b.spot(LEFT_HEEL).x + b.spot(LEFT_TOE + 1).x - b.spot(LEFT_HEEL + 1).x
        val gap = (b.spot(Part.MAT_CA.left).x - b.spot(Part.MAT_CA.right).x) * if (face < 0) -1 else 1
        val long = far(b[Part.HONG], b[Part.MAT_CA])
        return Look(
            open = minOf(near, far + FAR_OPEN), deep = maxOf(minOf(near, far), near - NEAR_DEEP, far - FAR_DEEP), mover = b.mid(Part.HONG).y, size = long,
            place = sideways(b) ?: if (standing(b)) null else habit.pose,
            flaw = if (minOf(near, far) < BENT && abs(gap) < long * SPLIT / 2) STEP else null,
            lead = if (maxOf(near, far) > 150 || abs(gap) < long * SPLIT) 0 else if (gap > 0) 1 else -1,
            extra = "Hai gối: ${near.roundToInt()}° và ${far.roundToInt()}°",
        )
    }

    /** Người nằm ngang: đường vai–hông gần song song với mặt sàn. */
    private fun flat(b: Body) = abs(b[Part.VAI].y - b[Part.HONG].y) < far(b[Part.VAI], b[Part.HONG]) * 0.5f

    private fun readSitUp(b: Body): Look {
        val (shoulder, hip, knee) = Triple(b[Part.VAI], b[Part.HONG], b[Part.GOI])
        val torso = far(shoulder, hip)
        val bend = degrees(hip, knee, b[Part.MAT_CA])
        val raised = knee.y - hip.y > torso * 0.25f
        return Look(
            open = degrees(shoulder, hip, knee), mover = shoulder.y, size = torso,
            // Lúc nằm mới xét lưng nằm ngang, lúc ngồi dậy thì chỉ xét hai gối vẫn co.
            place = sideways(b) ?: if (raised && flat(b)) null else habit.pose, away = !raised,
            extra = if (b.seen(Part.MAT_CA) >= SEEN) "Gối: ${bend.roundToInt()}°" else null,
        )
    }

    private fun readLegs(b: Body): Look {
        val (hip, ankle) = b[Part.HONG] to b[Part.MAT_CA]
        val knee = degrees(hip, b[Part.GOI], ankle)
        return Look(
            open = degrees(b[Part.VAI], hip, ankle), mover = ankle.y, size = far(b[Part.VAI], hip),
            place = sideways(b) ?: if (flat(b)) null else habit.pose, away = !flat(b),
            flaw = if (knee < KNEE_STRAIGHT) LEGS else null, extra = "Gối: ${knee.roundToInt()}°",
        )
    }

    private fun readPlank(b: Body): Look {
        val (shoulder, hip, ankle) = Triple(b[Part.VAI], b[Part.HONG], b[Part.MAT_CA])
        val long = far(shoulder, ankle)
        val lying = abs(shoulder.y - ankle.y) <= abs(shoulder.x - ankle.x) * 0.84f
        val propped = shoulder.y - minOf(b[Part.KHUYU].y, b[Part.CO_TAY].y) > long * 0.1f
        // Hông nằm trên hay dưới đường nối vai và mắt cá.
        val part = if (abs(ankle.x - shoulder.x) < 0.001f) 0.5f else (hip.x - shoulder.x) / (ankle.x - shoulder.x)
        val high = hip.y > shoulder.y + (ankle.y - shoulder.y) * part
        return Look(
            open = degrees(shoulder, hip, ankle), mover = shoulder.y, size = long,
            place = sideways(b) ?: if (lying && propped) null else habit.pose,
            flaw = if (b.seen(Part.GOI) >= SEEN && degrees(hip, b[Part.GOI], ankle) < KNEE_STRAIGHT) LEGS else null,
            bent = if (high) HIPS_DOWN else HIPS_LIFT,
        )
    }

    private fun sideways(b: Body) = if (b.width > SIDE_ON) TURN_SIDE else null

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

    /** Khớp cần thấy, lời nhắc và mức di chuyển của từng bài. */
    private class Habit(
        val needs: List<Part>,
        /** Nhắc khi chưa vào tư thế, khi chưa đi hết đường, khi chưa về lại tư thế bắt đầu. */
        val pose: String,
        val deeper: String,
        val stretch: String,
        /** Điểm phải di chuyển đi lên (1) hay xuống (-1), ít nhất chừng này so với cỡ người. */
        val way: Int = -1,
        val travel: Float = 0f,
        /** Lý do khi góc đã đủ mà người chưa di chuyển thật. */
        val still: String = "",
        /** Sai dáng quá phần này của thời gian làm thì cái đó không tính. */
        val allow: Float = 0.35f,
    )

    companion object {
        const val COME = "Vào khung hình"
        const val BACK_OFF = "Lùi ra xa"
        const val TILT = "Ngả máy xuống một chút"
        const val TURN_SIDE = "Xoay ngang người"
        const val TURN_FRONT = "Quay mặt về phía máy"
        const val WIDER = "Đặt hai tay rộng ra"
        const val NARROWER = "Đặt hai tay hẹp lại"
        const val ARMS = "Duỗi thẳng tay"
        const val LEGS = "Duỗi thẳng chân"
        const val DEEPER = "Xuống sâu hơn"
        const val STAND = "Đứng thẳng lên"
        const val STEP = "Bước một chân lên trước"
        const val HIPS_UP = "Đẩy mông cao lên"
        const val FEET_BACK = "Lùi chân ra xa tay"
        const val HIPS_DOWN = "Hạ mông xuống"
        const val HIPS_LIFT = "Nâng hông lên"
        const val TOO_HIGH = "Nâng ngang vai thôi"
        const val SLOWER = "Chậm lại"

        private val PUSH = Habit(listOf(Part.VAI, Part.KHUYU, Part.CO_TAY), "Vào tư thế hít đất", DEEPER, ARMS, travel = 0.15f, still = "vai chưa hạ xuống")
        private val habits: Map<CamDrill, Habit> = mapOf(
            CamDrill.BAY_VAI to Habit(
                listOf(Part.VAI, Part.KHUYU, Part.HONG), "Đứng thẳng người", "Nâng cao hơn", "Hạ tay sát người",
                way = 1, travel = 0.3f, still = "tay chưa nâng lên", allow = 0.1f,
            ),
            CamDrill.HIT_DAT to PUSH,
            CamDrill.HIT_RONG to PUSH,
            CamDrill.HIT_HEP to PUSH,
            CamDrill.HIT_MONG to Habit(
                listOf(Part.VAI, Part.KHUYU, Part.CO_TAY, Part.HONG, Part.MAT_CA), "Chống tay, đẩy mông cao", DEEPER, ARMS,
                travel = 0.12f, still = "vai chưa hạ xuống",
            ),
            CamDrill.SQUAT to Habit(listOf(Part.HONG, Part.GOI, Part.MAT_CA), STAND, DEEPER, STAND, travel = 0.15f, still = "hông chưa hạ xuống"),
            CamDrill.LUNGE to Habit(listOf(Part.HONG, Part.GOI, Part.MAT_CA), STAND, DEEPER, STAND, travel = 0.25f, still = "hông chưa hạ xuống"),
            CamDrill.GAP_BUNG to Habit(
                listOf(Part.VAI, Part.HONG, Part.GOI), "Nằm ngửa, co gối", "Gập lên cao hơn", "Nằm hẳn xuống", way = 1, travel = 0.25f, still = "vai chưa nâng lên",
            ),
            CamDrill.NANG_CHAN to Habit(
                listOf(Part.VAI, Part.HONG, Part.GOI, Part.MAT_CA), "Nằm ngửa, duỗi chân", "Nâng chân cao hơn", "Hạ chân sát sàn",
                way = 1, travel = 0.5f, still = "chân chưa nâng lên",
            ),
            CamDrill.PLANK to Habit(listOf(Part.VAI, Part.KHUYU, Part.HONG, Part.MAT_CA), "Chống khuỷu tay, duỗi người", "", ""),
        )

        /** Khớp được coi là nhìn thấy từ mức này, và là thấy lờ mờ từ mức kia. */
        private const val SEEN = 0.5f
        private const val FAINT = 0.3f
        /** Giữ tư thế bắt đầu chừng này thì sẵn sàng, sai tư thế chừng này mới tính là sai. */
        private const val HOLD_MS = 300L
        private const val STEADY_MS = 1000L
        /** Mất dấu lâu hơn thì bỏ cái đang làm. */
        private const val LOST_MS = 1000L
        /** Một cái nhanh hơn mức này là do đo nhầm. */
        private const val MIN_REP_MS = 300L
        private const val SUGGEST_MS = 400L
        private const val SAY_MS = 2500L
        /** Rời mức bắt đầu từng này độ mới tính là đang làm, để góc rung quanh mức đó không đổi màu liên tục. */
        private const val LEAVE = 10
        /** Chưa đi được phần này của đường thì chỉ là nhúc nhích, không nhắc gì. */
        private const val TRIED = 0.5f
        /** Đổi chiều từng này độ mới coi là đang đi lên hoặc đi xuống. */
        private const val TURN = 12
        /** Hai vai rộng quá mức này so với thân là chưa đứng ngang, hẹp hơn mức kia là chưa quay mặt vào máy. */
        private const val SIDE_ON = 0.5f
        private const val FACING = 0.45f
        private const val KNEE_STRAIGHT = 145
        /** Tay cao hơn mức cho phép từng này độ mới nhắc. */
        private const val OVER = 15
        /** Vai nằm thấp hơn mức này trong hình là phía trên còn trống nhiều. */
        private const val EMPTY_ABOVE = 0.3f

        // Hít đất nhìn thẳng. Các số này đo từ video người thật tập trước máy.
        /** Tay duỗi thẳng mà nhìn thẳng vẫn thấy gãy chừng này độ. */
        private const val CARRY = 10
        /** Vai cách cổ tay từ phần này của cánh tay trở lên thì coi là duỗi hết. */
        private const val FULL = 0.88f
        /** Mỗi giây quên bớt chừng này chiều dài tay đã ghi. Tay ngắn hơn hình trước tới mức kia là đang gập. */
        private const val FORGET = 0.1f
        private const val FOLDING = 0.997f
        /** So với bề rộng vai: hông thấp hơn vai quá mức này là đang đứng, chân thấp hơn tay quá mức này cũng vậy. */
        private const val UPRIGHT = 1.15f
        private const val FEET_BELOW = 0.3f
        /** Tay phải thấp hơn vai ít nhất chừng này bề rộng vai. */
        private const val HANDS_BELOW = 0.85f
        /** Tay dài hơn bề rộng vai quá mức này là đang quay ngang. */
        private const val SIDEWAYS = 2.4f
        private const val GRIP_SLIP = 0.05f

        // Lunge.
        /** Góc gối đo được của từng chân được cộng, trừ chừng này. */
        private const val FAR_OPEN = 10
        private const val NEAR_DEEP = 15
        private const val FAR_DEEP = 40
        /** Hai mắt cá cách nhau từng này so với chiều dài chân là đã bước. Gối gập mà chưa bước thì là squat, không phải lunge. */
        private const val BENT = 140
        private const val SPLIT = 0.2f
        private const val LEFT_HEEL = 29
        private const val LEFT_TOE = 31

        private fun middle(a: Point, b: Point) = Point((a.x + b.x) / 2, (a.y + b.y) / 2)
        private fun far(a: Point, b: Point) = hypot(a.x - b.x, a.y - b.y)
        private fun between(ux: Float, uy: Float, vx: Float, vy: Float) =
            abs(Math.toDegrees(atan2((ux * vy - uy * vx).toDouble(), (ux * vx + uy * vy).toDouble()))).toFloat()

        private fun degrees(a: Point, b: Point, c: Point) = between(a.x - b.x, a.y - b.y, c.x - b.x, c.y - b.y)
    }
}
