package vn.hethong.core

/** Màn cần mở để làm một việc. */
sealed interface Go {
    data class Eat(val meal: Meal) : Go
    /** Buổi học đang mở, hoặc chọn môn để bắt đầu. */
    data object Study : Go
    data object Side : Go
    /** Việc hoãn từ hôm trước. */
    data class Carried(val mission: MissionId) : Go
    data object Weigh : Go
    data object English : Go
    /** [train] là có buổi tập đếm bằng camera, còn lại là ghi tay. */
    data class Move(val text: String = "", val train: Boolean = false) : Go
    data class PenaltyInfo(val id: Int) : Go
    data object Night : Go
    data object ChallengePlay : Go
    data object Bag : Go
    data object RulesBook : Go
    data object Settings : Go
}

/** Một việc nên làm lúc này, dùng cho ô "Bây giờ" ở màn chính và cho lời nhắc. */
data class NextUp(
    val mission: MissionId?,
    val title: String,
    val detail: String,
    val go: Go,
    val state: State,
) {
    enum class State {
        /** Đang trong khung giờ. */
        LIVE,
        /** Đã qua khung giờ nhưng vẫn ghi được. */
        LATE,
        /** Chưa tới giờ. */
        SOON,
    }
}

/** Việc này còn làm được trong hôm nay không. Quá giờ muộn nhất được tập thì buổi tập không làm được nữa. */
fun GameState.inTime(m: Mission, now: Moment): Boolean =
    m.id != MissionId.VAN_DONG || now.minute <= Rules.PHYSICAL_LATEST || (if (m.carried != null) trainIn(m.carried) else trainOf(now.date)) == null

/** "45 phút", "2 giờ", "2 giờ 15 phút". */
fun durationText(minutes: Int): String {
    val h = minutes / 60
    val m = minutes % 60
    return listOfNotNull(if (h > 0) "$h giờ" else null, if (m > 0 || h == 0) "$m phút" else null).joinToString(" ")
}

/**
 * Các việc còn lại của hôm nay, việc nên làm trước đứng đầu:
 * đang trong khung giờ → đã trễ (bữa chính và học đứng trước vì bỏ là lỗi nặng) → hình phạt → tổng kết → sắp tới.
 */
fun GameState.nextUps(now: Moment): List<NextUp> {
    val date = now.date
    val rec = recordOrPreview(date)
    if (rec.closed) return emptyList()
    val day = plan.day(date)
    val minute = now.minute
    val hide = options.hideKcal

    val opens = nightOpensAt(date)

    class Item(val up: NextUp, val order: Int)
    val items = mutableListOf<Item>()

    fun add(id: MissionId, title: String, from: Int, onTimeTo: Int, frame: String, go: Go, extra: String = "", weight: Int = 5, late: String = "vẫn ghi được") {
        val until = onTimeTo + (rec.grace[id] ?: 0)
        val state = if (minute < from) NextUp.State.SOON else if (minute <= until) NextUp.State.LIVE else NextUp.State.LATE
        val tail = if (extra.isEmpty()) "" else " · $extra"
        val detail = when (state) {
            NextUp.State.LIVE -> "Đúng giờ đến ${clockText(until)}$tail"
            NextUp.State.LATE -> "Đã qua khung $frame, $late$tail"
            NextUp.State.SOON -> "$frame, còn ${durationText(from - minute)}$tail"
        }
        val order = when (state) {
            NextUp.State.LIVE -> until
            // Gần giờ tổng kết: việc mà bỏ là lỗi nặng (bữa chính, học chính) được nhắc trước mọi việc khác.
            NextUp.State.LATE -> if (weight <= 2 && minute >= opens) weight else 2000 + weight * 100 + from / 15
            NextUp.State.SOON -> 6000 + from
        }
        items += Item(NextUp(id, title, detail, go, state), order)
    }

    val todo = missions(date).filter { it.mark == Mark.TODO && inTime(it, now) }
    val ids = todo.filter { it.carried == null }.map { it.id }.toSet()
    if (MissionId.CAN in ids && Meal.SANG !in rec.meals && minute < hm(10)) {
        items += Item(NextUp(MissionId.CAN, "Cân nặng", "Sau khi đi vệ sinh, trước khi ăn", Go.Weigh, NextUp.State.LIVE), 0)
    }
    Meal.entries.filter { it.mission in ids }.forEach { meal ->
        val slot = plan.slot(meal)
        add(
            meal.mission, meal.label, slot.start - Rules.MEAL_GRACE, slot.end + Rules.MEAL_GRACE, slot.text, Go.Eat(meal),
            if (hide) "" else "${rec.mealTarget(meal)} calo", if (meal.main) 1 else 8,
        )
    }
    if (MissionId.HOC in ids) {
        add(
            MissionId.HOC, "Học ${mainSubject(date).label}", day.study.start - 15, day.study.start + Rules.ON_TIME_MINUTES,
            "${clockText(day.study.start)}–${clockText(day.study.end)}", Go.Study, "${day.studyMinutes} phút", 2,
        )
    }
    if (MissionId.TIENG_ANH in ids) {
        // Tiếng Anh đi liền sau buổi học chính, hoặc nằm trong giờ lớp trực tuyến.
        val lesson = day.englishClass?.takeIf { minute in it.start..(it.end + Rules.ON_TIME_MINUTES) }
        val frame = lesson ?: Slot(if (rec.study != null) minOf(minute, day.study.end) else day.study.end, day.study.end)
        add(
            MissionId.TIENG_ANH, "Tiếng Anh", frame.start, frame.end + Rules.ON_TIME_MINUTES, "${clockText(frame.start)}–${clockText(frame.end)}", Go.English,
            if (lesson != null) "lớp trực tuyến" else "${day.englishMinutes} phút", 4,
        )
    }
    val train = trainOf(date)
    val move = moveSlot(date)
    if (MissionId.VAN_DONG in ids) {
        val left = train?.let { workouts(date).first().run { drills.size - done.size } }
        add(
            MissionId.VAN_DONG, if (train != null) "Tập ${train.text}" else "Vận động", move.start - 15, moveFrame(date).last,
            "${clockText(move.start)}–${clockText(move.end)}", Go.Move(train = train != null), if (left != null) "còn $left bài" else day.hint, 3,
            if (train != null) "vẫn tập được đến ${clockText(Rules.PHYSICAL_LATEST)}" else "vẫn ghi được",
        )
    }
    if (MissionId.MON_PHU in ids) {
        val side = day.side!!
        add(
            MissionId.MON_PHU, "Môn phụ", side.start - 15, side.start + Rules.ON_TIME_MINUTES, "${clockText(side.start)}–${clockText(side.end)}",
            Go.Side, "30 phút", 6,
        )
    }
    todo.filter { it.carried != null }.forEach { m ->
        val owed = trainIn(m.carried!!)
        val go = when (m.id) {
            MissionId.TIENG_ANH -> Go.English
            MissionId.VAN_DONG -> Go.Move(train = owed != null)
            else -> Go.Carried(m.id)
        }
        val title = if (owed != null) "Tập buổi ${owed.routine.label}" else m.id.label
        items += Item(NextUp(m.id, "$title hoãn từ hôm qua", "Phải làm hôm nay, không hoãn tiếp", go, NextUp.State.LATE), 2350)
    }
    waitingPenalties.filter { it.dueDate <= date }.sortedBy { it.card }.forEach { p ->
        val block = penaltyBlock(p, now)
        if (block == null) {
            items += Item(NextUp(null, "Hình phạt ${p.card}: ${p.kind.short}", "Hạn ${p.dueText(date)}, quá hạn là nhân đôi", Go.PenaltyInfo(p.id), NextUp.State.LATE), 3000 + p.card)
        }
    }
    // Tổng kết: chỉ mời khi không còn việc bắt buộc nào làm được. Buổi tập muộn chưa tới giờ thì chờ tập xong đã.
    val night = nightAt(date)
    val wait = train != null && MissionId.VAN_DONG in ids && minute < move.start - 15
    val clear = items.none { it.up.state != NextUp.State.SOON && it.up.mission != MissionId.AN_PHU1 && it.up.mission != MissionId.AN_PHU2 }
    if (minute >= opens && !wait) {
        items += Item(
            NextUp(MissionId.CUOI_NGAY, "Tổng kết cuối ngày", "Dự kiến ${clockText(night)}, hạn 23:59", Go.Night, NextUp.State.LIVE),
            if (clear) 1500 else 4000,
        )
    } else {
        items += Item(
            NextUp(MissionId.CUOI_NGAY, "Tổng kết cuối ngày", "${clockText(night)}, còn ${durationText(night - minute)}", Go.Night, NextUp.State.SOON),
            6000 + night,
        )
    }
    return items.sortedBy { it.order }.map { it.up }
}
