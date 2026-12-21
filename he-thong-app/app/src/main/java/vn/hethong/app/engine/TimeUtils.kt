package vn.hethong.app.engine

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

object TimeUtils {
    val VN_ZONE: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val SHORT_DATE_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
    private val TIME_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    private val FULL_FMT: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")

    /**
     * Exact single wall-clock snapshot for VN timezone including microsecond fractional seconds.
     */
    data class ClockSnapshot(
        val dateTime: LocalDateTime,
        val microsecond: Int
    ) {
        val date: LocalDate get() = dateTime.toLocalDate()
        val time: LocalTime get() = dateTime.toLocalTime()
        val hour: Int get() = dateTime.hour
        val minute: Int get() = dateTime.minute
        val second: Int get() = dateTime.second

        fun rollRowCol(): Pair<Int, Int> {
            return if (microsecond > 0) {
                val sixDigits = String.format("%06d", microsecond % 1_000_000)
                val row = sixDigits.substring(0, 2).toInt()
                val col = sixDigits.substring(2, 3).toInt()
                row to col
            } else {
                val row = (minute * 60 + second) % 100
                val col = hour % 10
                row to col
            }
        }
    }

    fun nowVn(): ClockSnapshot {
        val instant = Instant.now()
        val zdt = instant.atZone(VN_ZONE)
        val micros = zdt.nano / 1000
        return ClockSnapshot(zdt.toLocalDateTime(), micros)
    }

    fun formatIso(date: LocalDate): String = date.format(DATE_FMT)
    fun parseIso(str: String): LocalDate = LocalDate.parse(str, DATE_FMT)
    fun formatShort(date: LocalDate): String = date.format(SHORT_DATE_FMT)
    fun formatTime(time: LocalTime): String = time.format(TIME_FMT)
    fun formatFull(dt: LocalDateTime): String = dt.format(FULL_FMT)

    fun formatTimeMinutes(totalMinutes: Int): String {
        val clamped = ((totalMinutes % 1440) + 1440) % 1440
        val h = clamped / 60
        val m = clamped % 60
        return String.format("%02d:%02d", h, m)
    }

    fun parseHourMinute(str: String): Int? {
        val clean = str.trim().replace("h", ":").replace("H", ":")
        val regex = Regex("^(\\d{1,2}):(\\d{1,2})$")
        val m = regex.matchEntire(clean) ?: return null
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: return null
        if (h !in 0..23 || min !in 0..59) return null
        return h * 60 + min
    }

    fun vnDayOfWeekName(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "Thứ 2"
        2 -> "Thứ 3"
        3 -> "Thứ 4"
        4 -> "Thứ 5"
        5 -> "Thứ 6"
        6 -> "Thứ 7"
        7 -> "CN"
        else -> ""
    }

    fun vnDayOfWeekFull(date: LocalDate): String = when (date.dayOfWeek.value) {
        1 -> "Thứ 2"
        2 -> "Thứ 3"
        3 -> "Thứ 4"
        4 -> "Thứ 5"
        5 -> "Thứ 6"
        6 -> "Thứ 7"
        7 -> "Chủ nhật"
        else -> ""
    }

    fun daysBetween(start: LocalDate, end: LocalDate): Int =
        ChronoUnit.DAYS.between(start, end).toInt()

    /** Shift 1 = 00-03h, Shift 2 = 03-06h, ..., Shift 8 = 21-24h */
    fun currentRunningShift(time: LocalTime): Int = (time.hour / 3) + 1

    fun shiftHourRange(shift: Int): String {
        val start = (shift - 1) * 3
        val end = shift * 3
        return String.format("%02d–%02dh", start, end)
    }

    fun localCityTime(vnDateTime: LocalDateTime, offsetHoursFromVn: Int): String {
        val cityDt = vnDateTime.plusHours(offsetHoursFromVn.toLong())
        return String.format("%02d:%02d (%s)", cityDt.hour, cityDt.minute, vnDayOfWeekName(cityDt.toLocalDate()))
    }

    fun formatDotNumber(n: Int): String {
        val abs = kotlin.math.abs(n)
        val s = abs.toString()
        val sb = StringBuilder()
        for (i in s.indices) {
            if (i > 0 && (s.length - i) % 3 == 0) sb.append('.')
            sb.append(s[i])
        }
        return if (n < 0) "−$sb" else sb.toString()
    }

    fun formatSigned(n: Int): String = when {
        n > 0 -> "+${formatDotNumber(n)}"
        n < 0 -> formatDotNumber(n)
        else -> "0"
    }

    fun roundToNearest5AwayFromZero(value: Double): Int {
        val absDiv = kotlin.math.abs(value) / 5.0
        val floored = kotlin.math.floor(absDiv)
        val frac = absDiv - floored
        val roundedSteps = if (frac >= 0.5 - 1e-9) floored + 1.0 else floored
        val magnitude = (roundedSteps * 5.0).toInt()
        return if (value < 0) -magnitude else magnitude
    }

    fun formatWeight(kg: Double): String = String.format("%.1f", kg).replace('.', ',')
}
