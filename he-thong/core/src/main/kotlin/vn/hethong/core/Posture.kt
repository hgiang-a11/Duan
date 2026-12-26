package vn.hethong.core

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Một điểm trên hình vẽ, tính bằng cm: [x] sang phải, [y] lên trên, mặt sàn là 0. */
data class Spot(val x: Float, val y: Float)

/**
 * Dáng người nhìn từ phía đặt máy. Nhìn ngang thì [near] là bên gần máy, [far] là bên kia; nhìn thẳng thì [near] là bên
 * phải của hình, [far] là bên trái. [feet] là gót và mũi của bàn chân ứng với hai bên đó.
 */
class Posture(val near: Map<Part, Spot>, val far: Map<Part, Spot>, val head: Spot, val feet: Pair<Pair<Spot, Spot>, Pair<Spot, Spot>>) {
    operator fun get(part: Part): Spot = near.getValue(part)
}

/**
 * Dáng người ở bài [drill]: [depth] 0 là tư thế bắt đầu, 1 là cuối đường đi (thấp nhất hoặc cao nhất). Hình hướng dẫn và
 * bài kiểm thử lớp đếm dùng chung hàm này, nên hình vẽ luôn đúng với cách đếm.
 */
fun posture(drill: CamDrill, depth: Float): Posture = when (drill) {
    CamDrill.BAY_VAI -> sideRaise(depth)
    CamDrill.HIT_DAT -> pushUp(depth, grip = 1.6f)
    CamDrill.HIT_RONG -> pushUp(depth, grip = 2.1f)
    CamDrill.HIT_HEP -> pushUp(depth, grip = 0.7f)
    CamDrill.HIT_MONG -> pike(depth)
    CamDrill.SQUAT -> squat(depth)
    CamDrill.LUNGE -> lunge(depth)
    CamDrill.GAP_BUNG -> sitUp(depth)
    CamDrill.NANG_CHAN -> legRaise(depth)
    CamDrill.PLANK -> plank(depth)
}

private const val TORSO = 50f
/** Đùi và cẳng chân, mỗi khúc một nửa. */
private const val LEG = 88f
private const val UPPER = 31f
private const val FORE = 27f
/** Nửa bề rộng hai vai và hai hông khi nhìn thẳng. */
private const val SHOULDER = 19f
private const val HIPS = 11f

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t
private fun mix(a: Spot, b: Spot, t: Float) = Spot(mix(a.x, b.x, t), mix(a.y, b.y, t))
private fun Spot.go(degrees: Float, long: Float) = Math.toRadians(degrees.toDouble()).let { Spot(x + long * cos(it).toFloat(), y + long * sin(it).toFloat()) }
private fun Spot.flip() = Spot(-x, y)

/** Khớp nằm giữa hai khúc dài [a] (tính từ [from]) và [b] (tới [to]), gập về bên trái của đường đi nếu [turn] là 1, bên phải nếu là -1. */
private fun joint(from: Spot, to: Spot, a: Float, b: Float, turn: Int): Spot {
    val far = hypot(to.x - from.x, to.y - from.y).coerceIn(kotlin.math.abs(a - b) + 0.01f, a + b - 0.01f)
    val bend = acos((a * a + far * far - b * b) / (2 * a * far))
    val way = atan2(to.y - from.y, to.x - from.x) + bend * turn
    return Spot(from.x + a * cos(way), from.y + a * sin(way))
}

private fun parts(shoulder: Spot, elbow: Spot, wrist: Spot, hip: Spot, knee: Spot, ankle: Spot) =
    mapOf(Part.VAI to shoulder, Part.KHUYU to elbow, Part.CO_TAY to wrist, Part.HONG to hip, Part.GOI to knee, Part.MAT_CA to ankle)

/** Người nhìn ngang mà hai bên trùng nhau. */
private fun sideways(side: Map<Part, Spot>, head: Spot, heel: Spot, toe: Spot) = (heel to toe).let { Posture(side, side, head, it to it) }

/** Người nhìn thẳng, hai bên đối xứng. [side] là bên phải của hình. */
private fun facing(side: Map<Part, Spot>, head: Spot, heel: Spot, toe: Spot) =
    Posture(side, side.mapValues { it.value.flip() }, head, (heel to toe) to (heel.flip() to toe.flip()))

// --- nhìn thẳng -----------------------------------------------------------------

/** Hít đất nhìn từ phía đầu, máy sát sàn. [grip] là khoảng cách hai cổ tay so với bề rộng vai. */
private fun pushUp(depth: Float, grip: Float): Posture {
    val wrist = Spot(SHOULDER * grip, 6f)
    fun shoulder(d: Float): Spot {
        // Vai và cổ tay cách nhau trọn cánh tay khi duỗi thẳng, còn hai phần ba khi khuỷu tay gập tới 80 độ.
        val reach = (UPPER + FORE) * mix(1f, 0.63f, d)
        val side = SHOULDER - wrist.x
        return Spot(SHOULDER, wrist.y + sqrt(reach * reach - side * side))
    }
    val at = shoulder(depth)
    // Khuỷu tay đưa vừa sang bên vừa ra sau, nên nhìn thẳng chỉ thấy một phần chỗ gập. Tay càng rộng thì càng xòe ngang.
    val straight = mix(at, wrist, UPPER / (UPPER + FORE))
    val bent = joint(at, wrist, UPPER, FORE, 1)
    val elbow = mix(straight, bent, if (grip > 2f) 0.9f else 0.62f)
    // Hông và chân ở xa máy hơn nên nhỏ lại, nằm giữa hai vai.
    val hip = Spot(8f, at.y - mix(22f, 15f, depth))
    val knee = Spot(6.5f, hip.y - mix(8f, 3f, depth))
    val ankle = Spot(6f, mix(20f, 13f, depth))
    return facing(parts(at, elbow, wrist, hip, knee, ankle), Spot(0f, at.y + mix(17f, 13f, depth)), Spot(5f, ankle.y + 2), Spot(6f, ankle.y - 8))
}

private fun sideRaise(depth: Float): Posture {
    val shoulder = Spot(SHOULDER, 146f)
    val arm = mix(-82f, 0f, depth)
    val elbow = shoulder.go(arm, 28f)
    return facing(
        parts(shoulder, elbow, elbow.go(arm + 4, 25f), Spot(HIPS, 96f), Spot(HIPS + 0.5f, 52f), Spot(HIPS, 8f)),
        head = Spot(0f, 171f), heel = Spot(HIPS, 3f), toe = Spot(HIPS + 3f, 3f),
    )
}

// --- nhìn ngang -----------------------------------------------------------------

/** Chổng mông: hai chân thẳng, mông cao, vai hạ xuống giữa hai tay. */
private fun pike(depth: Float): Posture {
    val ankle = Spot(0f, 12f)
    val wrist = Spot(124.7f, 5f)
    val shoulder = mix(Spot(85f, 47f), Spot(90.5f, 25f), depth)
    val hip = joint(ankle, shoulder, LEG, TORSO, 1)
    val back = Math.toDegrees(atan2(shoulder.y - hip.y, shoulder.x - hip.x).toDouble()).toFloat()
    return sideways(
        parts(shoulder, joint(shoulder, wrist, UPPER, FORE, 1), wrist, hip, mix(hip, ankle, 0.5f), ankle),
        head = shoulder.go(back - mix(8f, 4f, depth), 22f), heel = Spot(-5f, 14f), toe = Spot(8f, 1f),
    )
}

private fun squat(depth: Float): Posture {
    val ankle = Spot(0f, 8f)
    val knee = ankle.go(90 - mix(2f, 30f, depth), LEG / 2)
    val hip = knee.go(90 + mix(2f, 70f, depth), LEG / 2)
    val lean = mix(2f, 38f, depth)
    val shoulder = hip.go(90 - lean, TORSO)
    val arm = mix(-4f, 6f, depth)
    val elbow = shoulder.go(arm, UPPER - 2)
    return sideways(
        parts(shoulder, elbow, elbow.go(arm, FORE - 1), hip, knee, ankle),
        head = shoulder.go(90 - lean * 0.6f, 25f), heel = Spot(-6f, 2f), toe = Spot(17f, 2f),
    )
}

/** Bước chân gần máy lên trước, chân kia ở sau, hai gối cùng gập. */
private fun lunge(depth: Float): Posture {
    val hip = Spot(mix(0f, -5f, depth), mix(95.7f, 51f, depth))
    val front = Spot(mix(1f, 37f, depth), 8f)
    val back = Spot(mix(-3f, -58f, depth), mix(8f, 20f, depth))
    val shoulder = hip.go(mix(90f, 87f, depth), TORSO)
    // Hai tay chống hông.
    val elbow = Spot(shoulder.x - 17, shoulder.y - 25)
    val wrist = Spot(hip.x - 1, hip.y + 7)
    return Posture(
        parts(shoulder, elbow, wrist, hip, joint(hip, front, LEG / 2, LEG / 2, 1), front),
        parts(shoulder, elbow, wrist, hip, joint(hip, back, LEG / 2, LEG / 2, 1), back),
        head = shoulder.go(88f, 25f),
        feet = (Spot(front.x - 6, 2f) to Spot(front.x + 17, 2f)) to (Spot(back.x - mix(6f, 7f, depth), mix(2f, 15f, depth)) to Spot(back.x + mix(17f, 4f, depth), 2f)),
    )
}

/** Nằm ngửa co gối, đầu bên trái, ngồi dậy cho ngực lên gần đùi. */
private fun sitUp(depth: Float): Posture {
    val hip = Spot(0f, 10f)
    val knee = hip.go(50f, LEG / 2)
    val ankle = Spot(knee.x + 25f, 8f)
    val back = mix(178f, 112f, depth)
    val shoulder = hip.go(back, TORSO)
    // Tay bắt chéo trước ngực.
    val elbow = shoulder.go(back - mix(150f, 128f, depth), 26f)
    return sideways(
        parts(shoulder, elbow, shoulder.go(back - 175, 12f).let { Spot(it.x + mix(-2f, 5f, depth), it.y + mix(9f, 4f, depth)) }, hip, knee, ankle),
        head = shoulder.go(back - mix(8f, 14f, depth), 24f), heel = Spot(ankle.x - 5, 2f), toe = Spot(ankle.x + 18, 2f),
    )
}

/** Nằm ngửa, đầu bên trái, hai chân thẳng nâng lên. */
private fun legRaise(depth: Float): Posture {
    val hip = Spot(0f, 10f)
    val shoulder = Spot(-TORSO, 10f)
    val leg = mix(1f, 84f, depth)
    val knee = hip.go(leg, LEG / 2)
    val ankle = knee.go(leg, LEG / 2)
    return sideways(
        parts(shoulder, Spot(shoulder.x + 29, 5f), Spot(shoulder.x + 55, 4f), hip, knee, ankle),
        head = Spot(shoulder.x - 24, 13f), heel = ankle.go(leg - 70, 5f), toe = ankle.go(leg + 65, 17f),
    )
}

/** Chống hai khuỷu tay, giữ người thẳng. [depth] là mức võng lưng: 0 là thẳng. */
private fun plank(depth: Float): Posture {
    val ankle = Spot(0f, 12f)
    val shoulder = Spot(TORSO + LEG - 2f, 35f)
    val hip = mix(ankle, shoulder, LEG / (TORSO + LEG)).let { Spot(it.x, it.y - 16 * depth) }
    val elbow = Spot(shoulder.x + 1, 4f)
    return sideways(
        parts(shoulder, elbow, Spot(elbow.x + FORE, 4f), hip, mix(hip, ankle, 0.5f), ankle),
        head = Spot(shoulder.x + 23, 43f), heel = Spot(-5f, 14f), toe = Spot(8f, 1f),
    )
}
