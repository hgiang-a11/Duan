package com.dgnl.taskflow.data

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/*
 * Cac phep tinh ve gio giac dung chung cho lich, nhac nho va viec dat lai luc 0h.
 * File nay khong dung den Android nen co the kiem thu tren may tinh thuong.
 */

const val MINUTES_PER_DAY = 24 * 60

/** Cac lua chon "nhac truoc" (phut) hien trong man hinh sua viec. */
val REMINDER_OPTIONS: List<Int> = listOf(0, 5, 10, 15, 30, 60, 120, 1440)

/** Thoi luong mac dinh (phut) khi viec chi co gio bat dau ma khong co gio ket thuc. */
const val DEFAULT_DURATION_MINUTES = 60

/** Neu bao thuc bi he dieu hanh danh thuc tre, van nhac neu chua qua thoi gian nay. */
const val REMINDER_GRACE_MILLIS = 2L * 60 * 60 * 1000

/** 450 -> "07:30". */
fun formatMinuteOfDay(minute: Int): String {
    val m = minute.coerceIn(0, MINUTES_PER_DAY - 1)
    val h = m / 60
    val mm = m % 60
    return (if (h < 10) "0$h" else "$h") + ":" + (if (mm < 10) "0$mm" else "$mm")
}

/** "07:30" hoac "7:30" -> 450. Tra ve null neu sai dinh dang. */
fun parseMinuteOfDay(text: String): Int? {
    val parts = text.trim().split(":", "h", "H").filter { it.isNotBlank() }
    if (parts.isEmpty() || parts.size > 2) return null
    val h = parts[0].trim().toIntOrNull() ?: return null
    val m = if (parts.size == 2) parts[1].trim().toIntOrNull() ?: return null else 0
    if (h !in 0..23 || m !in 0..59) return null
    return h * 60 + m
}

/** Khoang gio cua viec, vi du "07:00 – 09:30" hoac "07:00"; null neu viec khong co gio. */
fun Task.timeRangeText(): String? {
    val start = startMinute ?: return null
    val end = endMinute
    return if (end != null && end > start) {
        "${formatMinuteOfDay(start)} – ${formatMinuteOfDay(end)}"
    } else {
        formatMinuteOfDay(start)
    }
}

/** Gio ket thuc dung de ve len lich (neu khong dat thi mac dinh 60 phut, khong vuot qua 24h). */
fun Task.displayEndMinute(): Int? {
    val start = startMinute ?: return null
    val end = endMinute
    return if (end != null && end > start) end else (start + DEFAULT_DURATION_MINUTES).coerceAtMost(MINUTES_PER_DAY)
}

/**
 * Viec co gio co hien tren lich vao ngay [day] khong.
 * Viec thuong: dung ngay bat dau. Viec trong danh sach lap lai: moi ngay tu ngay bat dau
 * den ngay den han (neu co).
 */
fun Task.occursOn(day: Long, repeatDaily: Boolean): Boolean {
    if (startMinute == null) return false
    return if (repeatDaily) {
        day >= startDate && (dueDate == null || day <= dueDate)
    } else {
        day == startDate
    }
}

/** "Đúng giờ", "Trước 15 phút", "Trước 1 giờ", "Trước 1 ngày". */
fun reminderLeadLabel(minutes: Int): String = when {
    minutes <= 0 -> "Đúng giờ"
    minutes % 1440 == 0 -> "Trước ${minutes / 1440} ngày"
    minutes % 60 == 0 -> "Trước ${minutes / 60} giờ"
    else -> "Trước $minutes phút"
}

/** Thoi diem (millis) cua gio [minute] vao ngay [day], lui lai [before] phut. */
fun triggerMillis(day: Long, minute: Int, before: Int, zone: ZoneId): Long =
    LocalDate.ofEpochDay(day)
        .atTime(LocalTime.ofSecondOfDay(minute.coerceIn(0, MINUTES_PER_DAY - 1) * 60L))
        .minusMinutes(before.toLong())
        .atZone(zone)
        .toInstant()
        .toEpochMilli()

fun epochDayAt(millis: Long, zone: ZoneId): Long =
    Instant.ofEpochMilli(millis).atZone(zone).toLocalDate().toEpochDay()

/** Mot lan nhac da tinh xong: [triggerAt] la luc can nhac, [occurrenceDay] la ngay dien ra viec. */
data class ReminderPlan(val triggerAt: Long, val occurrenceDay: Long)

/**
 * Tinh lan nhac ke tiep cua mot viec.
 *
 * - Tra ve lan nhac sau [nowMillis], hoac mot lan nhac vua bi lo (tre khong qua [graceMillis])
 *   ma chua tung nhac ([lastFiredTrigger] khac) - de bao thuc bi danh thuc tre van khong bi mat.
 * - Viec da xong thi khong nhac (voi danh sach lap lai: chi bo qua lan cua hom nay).
 */
fun planReminder(
    task: Task,
    repeatDaily: Boolean,
    nowMillis: Long,
    zone: ZoneId,
    lastFiredTrigger: Long? = null,
    graceMillis: Long = REMINDER_GRACE_MILLIS
): ReminderPlan? {
    val start = task.startMinute ?: return null
    val before = task.remindBefore ?: return null

    fun usable(trigger: Long): Boolean =
        trigger > nowMillis || (nowMillis - trigger <= graceMillis && trigger != lastFiredTrigger)

    if (!repeatDaily) {
        if (task.status == TaskStatus.DONE) return null
        val trigger = triggerMillis(task.startDate, start, before, zone)
        return if (usable(trigger)) ReminderPlan(trigger, task.startDate) else null
    }

    val today = epochDayAt(nowMillis, zone)
    var day = maxOf(today, task.startDate)
    // Nhac truoc toi da 1 ngay nen chi can xet 3 ngay lien tiep.
    repeat(3) {
        if (task.dueDate != null && day > task.dueDate) return null
        val doneToday = day == today && task.status == TaskStatus.DONE
        if (!doneToday) {
            val trigger = triggerMillis(day, start, before, zone)
            if (usable(trigger)) return ReminderPlan(trigger, day)
        }
        day++
    }
    return null
}

/** Thoi diem 0h cua ngay hom sau (theo gio may). */
fun nextMidnightMillis(nowMillis: Long, zone: ZoneId): Long =
    LocalDate.ofEpochDay(epochDayAt(nowMillis, zone) + 1)
        .atStartOfDay(zone)
        .toInstant()
        .toEpochMilli()

/** Dua moi viec cua danh sach ve "Chua lam" cho ngay moi. */
fun Board.resetForNewDay(today: Long, nowMillis: Long): Board = copy(
    lastResetDay = today,
    tasks = tasks.map { task ->
        if (task.status == TaskStatus.TODO && task.completedAt == null) {
            task
        } else {
            task.copy(status = TaskStatus.TODO, completedAt = null, updatedAt = nowMillis)
        }
    }
)

/**
 * Dat lai cac danh sach lap lai moi ngay neu da sang ngay moi.
 * Neu dong ho bi chinh lui (ngay ghi nho lon hon hom nay) thi chi cap nhat ngay, khong xoa tien do.
 * Tra ve chinh [boards] (cung doi tuong) neu khong co gi thay doi.
 */
fun resetDailyBoards(boards: List<Board>, today: Long, nowMillis: Long): List<Board> {
    if (boards.none { it.repeatDaily && it.lastResetDay != today }) return boards
    return boards.map { board ->
        when {
            !board.repeatDaily || board.lastResetDay == today -> board
            board.lastResetDay < today -> board.resetForNewDay(today, nowMillis)
            else -> board.copy(lastResetDay = today)
        }
    }
}

/** Chuan hoa cac truong gio cua viec: bo gia tri sai, bo nhac neu khong co gio bat dau. */
fun Task.normalizedTimes(): Task {
    val start = startMinute?.takeIf { it in 0 until MINUTES_PER_DAY }
    val end = endMinute?.takeIf { start != null && it in (start + 1)..(MINUTES_PER_DAY - 1) }
    val remind = remindBefore?.takeIf { start != null && it in 0..(7 * 1440) }
    return if (start == startMinute && end == endMinute && remind == remindBefore) {
        this
    } else {
        copy(startMinute = start, endMinute = end, remindBefore = remind)
    }
}

/** 15 -> "15 phút", 90 -> "1 giờ 30 phút", 1440 -> "1 ngày". */
fun formatDurationVi(minutes: Long): String {
    val m = minutes.coerceAtLeast(0)
    return when {
        m >= 1440 && m % 1440 == 0L -> "${m / 1440} ngày"
        m >= 60 && m % 60 == 0L -> "${m / 60} giờ"
        m >= 60 -> "${m / 60} giờ ${m % 60} phút"
        else -> "$m phút"
    }
}
