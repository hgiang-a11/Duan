package vn.hethong.core

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/** Mọi luật tính theo giờ Việt Nam (luatvalich.txt, mục 2), dù điện thoại đang để múi giờ nào. */
val ZONE_VN: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")

/**
 * Một lần "xem giờ thật". Luật yêu cầu mỗi lần tính chỉ xem giờ đúng 1 lần, nên cả một thao tác
 * dùng chung một [Moment].
 *
 * [elapsedMs] là đồng hồ đếm từ lúc bật máy (không đổi được trong cài đặt), dùng để chống chỉnh giờ
 * khi tính 30 phút học. −1 nếu không có.
 */
class Moment(val epochMs: Long, val elapsedMs: Long = -1) {
    private val local: LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(epochMs), ZONE_VN)

    val date: LocalDate = local.toLocalDate()

    /** Phút trong ngày, 0–1439. */
    val minute: Int = local.hour * 60 + local.minute

    /** Phút M của giờ thật, dùng khi rút hình phạt (mục 12.2). */
    val minuteOfHour: Int = local.minute

    private val milli: Int = local.nano / 1_000_000

    /** 2 chữ số đầu sau dấu chấm của giây → dòng bắt đầu đọc bảng số. */
    val seedRow: Int = milli / 10

    /** Chữ số thứ 3 → cột bắt đầu. */
    val seedCol: Int = milli % 10

    /** Số ca 3 giờ đã kết thúc của ngày hôm nay (0–7). */
    val finishedShifts: Int = local.hour / 3

    fun plusMinutes(minutes: Int): Moment =
        Moment(epochMs + minutes * 60_000L, if (elapsedMs < 0) -1 else elapsedMs + minutes * 60_000L)

    companion object {
        /** Tạo mốc giờ từ chữ, ví dụ at("2026-12-11", "06:05:12.428"). */
        fun at(date: String, time: String): Moment = at(LocalDate.parse(date), time)

        fun at(date: LocalDate, time: String): Moment {
            val dateTime = LocalDateTime.of(date, LocalTime.parse(time))
            return Moment(dateTime.atZone(ZONE_VN).toInstant().toEpochMilli())
        }
    }
}

/** "05:20" — giờ thật đã xảy ra. */
fun clockText(minute: Int): String {
    val m = ((minute % 1440) + 1440) % 1440
    return "${(m / 60).toString().padStart(2, '0')}:${(m % 60).toString().padStart(2, '0')}"
}

/** "6:00" — giờ dự kiến trong lịch. */
fun hourText(minute: Int): String {
    val m = ((minute % 1440) + 1440) % 1440
    return "${m / 60}:${(m % 60).toString().padStart(2, '0')}"
}

/** "28/11" */
fun LocalDate.dayMonth(): String =
    "${dayOfMonth.toString().padStart(2, '0')}/${monthValue.toString().padStart(2, '0')}"

/** "28/11/2026" */
fun LocalDate.fullDate(): String = "${dayMonth()}/$year"

/** "Thứ 7", "Chủ nhật" */
fun LocalDate.weekdayText(): String = dayOfWeek.vietnamese()

fun DayOfWeek.vietnamese(): String = if (this == DayOfWeek.SUNDAY) "Chủ nhật" else "Thứ ${value + 1}"

/** "T7", "CN" */
fun DayOfWeek.shortVietnamese(): String = if (this == DayOfWeek.SUNDAY) "CN" else "T${value + 1}"

fun daysBetween(from: LocalDate, to: LocalDate): Int = ChronoUnit.DAYS.between(from, to).toInt()

/** 1075 → "1.075" */
fun Int.grouped(): String {
    val digits = abs(this).toString()
    val body = digits.reversed().chunked(3).joinToString(".").reversed()
    return if (this < 0) "−$body" else body
}

/** 45 → "+45", −20 → "−20", 0 → "+0" */
fun Int.signed(): String = if (this < 0) "−${(-this).grouped()}" else "+${grouped()}"

/** 52.4 → "52,4" */
fun Double.kgText(): String {
    val tenths = (this * 10).roundToInt()
    return "${if (tenths < 0) "−" else ""}${abs(tenths) / 10},${abs(tenths) % 10}"
}

fun Double.kgSigned(): String = if ((this * 10).roundToInt() < 0) kgText() else "+${kgText()}"
