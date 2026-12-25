package vn.hethong.core

import java.time.LocalDate
import kotlin.math.roundToInt

/** Bữa gần giờ nhất trong lịch hôm nay mà chưa ghi. */
fun GameState.nearestMeal(now: Moment): Meal {
    val rec = recordOrPreview(now.date)
    fun gap(m: Meal): Int {
        val slot = plan.slot(m)
        return when {
            now.minute < slot.start -> slot.start - now.minute
            now.minute > slot.end -> now.minute - slot.end
            else -> 0
        }
    }
    val open = Meal.entries.filter { it !in rec.meals }.ifEmpty { Meal.entries }
    return open.minBy { gap(it) }
}

fun mealVerdict(kcal: Int, target: Int): MealVerdict = when {
    kcal * 100 >= target * 80 -> MealVerdict.DAT
    kcal * 100 >= target * 60 -> MealVerdict.GAN_DAT
    else -> MealVerdict.CHUA_DAT
}

/**
 * Ghi một bữa (mục 7.3). [at] là giờ ăn do người chơi chọn, null là ăn đúng lúc này. Ghi lại cùng một bữa thì thay số cũ,
 * XP và chỉ số được tính lại chứ không cộng thêm lần nữa.
 */
fun Game.checkMeal(meal: Meal, kcal: Int, text: String, protein: Boolean, at: Int? = null): Reply {
    refuse()?.let { return it }
    if (kcal <= 0) return Reply(Tone.WARN, "Chưa có món nào", "Chọn món trong Menu, gõ tên món, hoặc chụp cho Claude đo.")
    if (at != null && at > now.minute) return Reply(Tone.WARN, "Giờ ăn ${clockText(at)} chưa tới", "Ăn xong rồi hãy ghi.")
    val before = rec
    val old = before.meals[meal]
    val target = before.mealTarget(meal)
    val time = at ?: now.minute
    val slot = s.plan.slot(meal)
    val grace = before.grace[meal.mission] ?: 0
    val onTime = meal.mission !in before.skipped &&
        time in (slot.start - Rules.MEAL_GRACE)..(slot.end + Rules.MEAL_GRACE + grace)
    val verdict = if (meal.main) mealVerdict(kcal, target) else null
    val base = when (verdict) {
        null -> Rules.XP_SNACK
        MealVerdict.DAT -> Rules.XP_MEAL_OK
        MealVerdict.GAN_DAT -> Rules.XP_MEAL_NEAR
        MealVerdict.CHUA_DAT -> 0
    }
    val xp = if (base > 0 && onTime) base + Rules.XP_ON_TIME else base
    val strength = when (verdict) {
        MealVerdict.DAT -> 2
        MealVerdict.GAN_DAT, null -> 1
        MealVerdict.CHUA_DAT -> 0
    }
    edit(today) {
        it.copy(
            meals = it.meals + (
                meal to MealLog(
                    kcal = kcal, text = text, at = time, selfTimed = at != null, onTime = onTime,
                    verdict = verdict, protein = protein, xp = xp, strength = strength,
                )
                ),
        )
    }
    gain(xp - (old?.xp ?: 0), Stats(strength = strength - (old?.strength ?: 0)))
    val result = when (verdict) {
        null -> "ghi nhận"
        else -> verdict.label.lowercase()
    }
    val when_ = if (at != null) " (tự ghi: ăn lúc ${clockText(at)})" else ""
    log("${if (old != null) "sửa " else ""}${meal.label.lowercase()} | $text ~$kcal/$target kcal$when_ | $result | ${gainLine(xp, Stats(strength = strength)).ifEmpty { "+0 XP" }}")

    val after = rec
    val hide = s.options.hideKcal
    val left = Meal.entries.filter { it !in after.meals && it.mission !in after.skipped }
    val missing = target - kcal
    val head = when {
        hide -> "${meal.spoken.replaceFirstChar { it.uppercase() }}: ${verdict?.label ?: "ĐÃ GHI"}"
        else -> "${meal.spoken.replaceFirstChar { it.uppercase() }}: ${verdict?.label ?: "ĐÃ GHI"} — ~${kcal.grouped()} calo (${Foods.rangeText(kcal)}) / $target"
    }
    return Reply(
        if (verdict == MealVerdict.CHUA_DAT) Tone.WARN else Tone.OK, head,
        text,
        gainLine(xp, Stats(strength = strength)),
        if (verdict == MealVerdict.DAT || verdict == null || hide) null
        else "Còn thiếu khoảng ${missing.grouped()} calo, bù ở ${left.firstOrNull()?.spoken ?: "bữa sau"}.",
        if (meal.main && !protein) "Bữa này chưa có món đạm. Bữa sau thêm trứng, thịt, cá, đậu phụ hoặc sữa." else null,
        (if (hide) "" else "Hôm nay: ${after.eaten.grouped()}/${after.kcalTarget.grouped()} calo · ") +
            if (left.isEmpty()) "Đã đủ các bữa" else "Còn: ${left.joinToString(", ") { it.shortLabel }}",
    )
}

/** Xóa một bữa ghi nhầm. */
fun Game.undoMeal(meal: Meal): Reply {
    refuse()?.let { return it }
    val old = rec.meals[meal] ?: return Reply(Tone.INFO, "Bữa này chưa ghi")
    edit(today) { it.copy(meals = it.meals - meal) }
    gain(-old.xp, Stats(strength = -old.strength))
    log("xóa check ${meal.label.lowercase()} | ghi nhầm")
    return Reply(Tone.INFO, "Đã xóa lần ghi ${meal.spoken}")
}

/** Bữa bù trước khi ngủ cho ngày thiếu năng lượng (mục 12.5): không phải hình phạt, không đổi kết quả tổng kết. */
fun Game.checkExtra(kcal: Int, text: String): Reply {
    val record = s.record(today)
    if (record?.report == null || !record.report.underfed) return Reply(Tone.INFO, "Hôm nay không có nhiệm vụ bù")
    edit(today) { it.copy(extraKcal = it.extraKcal + kcal) }
    log("bữa bù trước khi ngủ | $text ~$kcal kcal")
    return Reply(Tone.OK, "Đã ghi bữa bù ~${kcal.grouped()} calo", "Ngủ đúng giờ. Mai ăn sáng trong khung ${s.plan.slot(Meal.SANG).text}.")
}

/** Lưu món quen, hoặc cập nhật số calo của món đã có. [unit] = số calo này tính cho 1 gì: "tô", "đĩa". */
fun Game.saveDish(name: String, kcal: Int, protein: Boolean, unit: String = ""): Reply {
    val clean = name.trim()
    if (clean.isEmpty() || kcal <= 0) return Reply(Tone.WARN, "Cần tên món và số calo")
    val others = s.dishes.filter { it.name.lowercase() != clean.lowercase() }
    val used = s.dishes.firstOrNull { it.name.lowercase() == clean.lowercase() }?.used ?: 0
    s = s.copy(dishes = (others + SavedDish(clean, kcal, protein, used, unit.trim())).sortedByDescending { it.used })
    return Reply(Tone.OK, "Đã lưu món quen: $clean", "$kcal calo")
}

fun Game.removeDish(name: String) {
    s = s.copy(dishes = s.dishes.filter { it.name != name })
}

fun Game.countDish(name: String) {
    s = s.copy(dishes = s.dishes.map { if (it.name == name) it.copy(used = it.used + 1) else it }.sortedByDescending { it.used })
}

// ---------------------------------------------------------------------------
// Cân nặng (mục 7.1)
// ---------------------------------------------------------------------------

/** Lần cân trước đủ xa để so (ít nhất 4 ngày), quy về mức thay đổi trong 7 ngày, tính bằng gam. */
internal fun GameState.weeklyChange(date: LocalDate, kg: Double): Int? {
    val previous = weights.lastOrNull { daysBetween(LocalDate.parse(it.date), date) >= 4 } ?: return null
    val days = daysBetween(LocalDate.parse(previous.date), date)
    val grams = ((kg - previous.kg) * 1000).roundToInt()
    return if (days in 6..8) grams else grams * 7 / days
}

fun Game.weigh(kg: Double): Reply {
    if (kg !in 20.0..250.0) return Reply(Tone.WARN, "Số cân chưa hợp lý", "Nhập theo kg, ví dụ 45,5.")
    refuse()?.let { return it }
    val clean = (kg * 10).roundToInt() / 10.0
    val before = rec
    val previous = s.weights.lastOrNull { it.date < today.toString() }
    val change = s.weeklyChange(today, clean)
    val sunday = today.dayOfWeek.value == 7
    s = s.copy(weights = s.weights.filter { it.date != today.toString() } + Weight(today.toString(), clean))

    var xp = 0
    var advice: String? = null
    if (sunday && change != null) {
        val adjust = when {
            change < 200 -> KcalAdjust.CONG_200
            change <= 700 -> KcalAdjust.THEO_BANG
            else -> KcalAdjust.GIU_NGUYEN
        }
        if (change in 200..700) xp = Rules.XP_WEIGHT
        s = s.copy(kcalPlan = s.kcalPlan.copy(pending = adjust))
        advice = when (adjust) {
            KcalAdjust.THEO_BANG -> "Tăng đúng nhịp. Tuần kế tiếp ăn theo bảng."
            KcalAdjust.CONG_200 -> "Tăng chưa đủ 0,2 kg. Tuần kế tiếp cộng 200 calo/ngày vào 2 bữa phụ."
            KcalAdjust.GIU_NGUYEN -> "Tăng nhanh hơn 0,7 kg. Tuần kế tiếp giữ mức ăn hiện tại."
        }
    }
    edit(today) { it.copy(weight = clean, weightXp = xp) }
    gain(xp - before.weightXp)
    val delta = previous?.let { clean - it.kg }
    log("cân | ${clean.kgText()} kg" + (delta?.let { " (${it.kgSigned()})" } ?: ""))
    return Reply(
        Tone.OK, "Cân: ${clean.kgText()} kg" + (delta?.let { " (${it.kgSigned()} so với lần trước)" } ?: ""),
        if (xp > 0) "+$xp XP" else null,
        advice ?: if (sunday) "Chưa có lần cân đủ xa để so. Chủ nhật tới cân lại." else "Đã ghi. Mức ăn chỉ chỉnh theo lần cân Chủ nhật.",
        s.healthNote(),
    )
}

/** Hai lần cân Chủ nhật liên tiếp không tăng hoặc giảm: nhắc đi khám (mục 7.1, 12.5). */
fun GameState.healthNote(): String? {
    val sundays = weights.filter { LocalDate.parse(it.date).dayOfWeek.value == 7 }.takeLast(3)
    if (sundays.size < 3) return null
    val steps = sundays.zipWithNext { a, b -> ((b.kg - a.kg) * 1000).roundToInt() }
    val from = LocalDate.parse(sundays.first().date)
    val fedDays = days.values.count { !it.paused && it.report != null && it.day > from && !it.report.underfed }
    return when {
        steps.all { it < 0 } -> "Cân giảm 2 tuần liền. Tạm ngừng tập nặng và đi khám."
        steps.all { it < 200 } && fedDays >= 8 -> "2 tuần liền không tăng dù ăn đủ. Nên đi khám: xét nghiệm máu, kiểm tra tiêu hóa."
        else -> null
    }
}
