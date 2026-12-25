package vn.hethong.core

import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Một điểm trên hình vẽ, tính bằng cm: [x] sang phải, [y] lên trên, mặt sàn là 0. */
data class Spot(val x: Float, val y: Float)

/** Dáng người nhìn từ bên hông, mặt hướng sang phải. */
class Posture(val spots: Map<Part, Spot>, val head: Spot, val heel: Spot, val toe: Spot) {
    operator fun get(part: Part): Spot = spots.getValue(part)
}

/**
 * Dáng người ở bài [drill]: [depth] 0 là tư thế bắt đầu, 1 là điểm thấp nhất. Hình hướng dẫn và bài kiểm thử lớp đếm
 * dùng chung hàm này, nên hình vẽ luôn đúng với cách đếm.
 */
fun posture(drill: CamDrill, depth: Float): Posture = if (drill == CamDrill.HIT_DAT) pushUp(depth) else squat(depth)

private const val TORSO = 50f
private const val LEG = 88f

private fun pushUp(depth: Float): Posture {
    val ankle = Spot(0f, 12f)
    val body = TORSO + LEG
    fun shoulder(d: Float): Spot = (TOP + (BOTTOM - TOP) * d).let { h -> Spot(sqrt(body * body - (h - ankle.y) * (h - ankle.y)), h) }
    val shoulder = shoulder(depth)
    val wrist = Spot(shoulder(0f).x, 5f)
    val hip = between(shoulder, ankle, TORSO / body)
    // Khuỷu tay đưa ra sau và sang bên, nên nhìn ngang thì bắp tay ngắn dần khi xuống.
    val upper = 31f * (1 - 0.25f * depth)
    val fore = 27f
    val far = hypot(shoulder.x - wrist.x, shoulder.y - wrist.y).coerceAtMost(upper + fore - 0.01f)
    val lean = atan2(shoulder.y - wrist.y, shoulder.x - wrist.x)
    val bend = acos((fore * fore + far * far - upper * upper) / (2 * fore * far))
    val elbow = Spot(wrist.x + fore * cos(lean + bend), wrist.y + fore * sin(lean + bend))
    val along = atan2(shoulder.y - ankle.y, shoulder.x - ankle.x) + 0.12f
    return Posture(
        mapOf(
            Part.VAI to shoulder, Part.KHUYU to elbow, Part.CO_TAY to wrist,
            Part.HONG to hip, Part.GOI to between(hip, ankle, 0.5f), Part.MAT_CA to ankle,
        ),
        head = Spot(shoulder.x + 25 * cos(along), shoulder.y + 25 * sin(along)),
        heel = Spot(-4f, 15f), toe = Spot(9f, 1f),
    )
}

/** Độ cao của vai lúc chống thẳng tay và lúc xuống thấp nhất. */
private const val TOP = 62.9f
private const val BOTTOM = 31f

private fun squat(depth: Float): Posture {
    fun slope(from: Float, to: Float) = Math.toRadians((from + (to - from) * depth).toDouble()).toFloat()
    val shin = slope(2f, 30f)
    val thigh = slope(2f, 70f)
    val torso = slope(2f, 38f)
    val ankle = Spot(0f, 8f)
    val knee = Spot(LEG / 2 * sin(shin), ankle.y + LEG / 2 * cos(shin))
    val hip = Spot(knee.x - LEG / 2 * sin(thigh), knee.y + LEG / 2 * cos(thigh))
    val shoulder = Spot(hip.x + TORSO * sin(torso), hip.y + TORSO * cos(torso))
    val arm = slope(-4f, 6f)
    val elbow = Spot(shoulder.x + 29 * cos(arm), shoulder.y + 29 * sin(arm))
    val wrist = Spot(elbow.x + 26 * cos(arm), elbow.y + 26 * sin(arm))
    val neck = torso * 0.6f
    return Posture(
        mapOf(
            Part.VAI to shoulder, Part.KHUYU to elbow, Part.CO_TAY to wrist,
            Part.HONG to hip, Part.GOI to knee, Part.MAT_CA to ankle,
        ),
        head = Spot(shoulder.x + 25 * sin(neck), shoulder.y + 25 * cos(neck)),
        heel = Spot(-6f, 2f), toe = Spot(17f, 2f),
    )
}

private fun between(a: Spot, b: Spot, part: Float) = Spot(a.x + (b.x - a.x) * part, a.y + (b.y - a.y) * part)
