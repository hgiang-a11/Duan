package vn.hethong.core

/** Một kiểu của bài tập, từ dễ đến khó. */
class Style(val name: String, val from: Int, val to: Int, val cue: String)

/** Bài tập gợi ý (mục 9). [unit] là "lần", "giây" hoặc "lần mỗi bên". */
class Drill(
    val id: String,
    val name: String,
    val plan: WorkoutPlan,
    val unit: String,
    val styles: List<Style>,
)

/** Bài đã giao cho buổi hôm nay. */
data class DrillTask(val drill: Drill, val style: Style, val sets: Int, val from: Int, val to: Int, val last: List<Int>?) {
    val goal: String get() = "$sets hiệp × $from–$to ${drill.unit}"
}

object Workouts {
    private fun one(name: String, from: Int, to: Int, cue: String) = listOf(Style(name, from, to, cue))

    val DRILLS: List<Drill> = listOf(
        Drill(
            "hit_dat", "Hít đất", WorkoutPlan.A, "lần",
            listOf(
                Style("chống tay lên bàn hoặc giường", 8, 12, "Người thẳng từ đầu đến gót, hạ ngực gần mép bàn."),
                Style("chống gối", 8, 12, "Giữ hông không nhô lên, khuỷu tay chếch 45° so với thân."),
                Style("hít đất thường", 8, 12, "Siết bụng, hạ ngực gần sàn rồi đẩy thẳng tay."),
            ),
        ),
        Drill("hit_dat_v", "Hít đất chữ V", WorkoutPlan.A, "lần", one("mông nâng cao, đẩy bằng vai", 6, 10, "Đầu hạ về phía sàn, đẩy bằng vai chứ không bằng lưng.")),
        Drill("nhun_tay_sau", "Nhún tay sau với ghế", WorkoutPlan.A, "lần", one("co chân cho dễ", 8, 12, "Ghế phải chắc, lưng sát ghế, không hạ quá sâu nếu vai khó chịu.")),
        Drill("day_balo", "Đẩy balo qua đầu", WorkoutPlan.A, "lần", one("balo 3–5 kg", 10, 12, "Siết bụng, không ngả lưng ra sau.")),
        Drill("plank", "Plank", WorkoutPlan.A, "giây", one("chống khuỷu tay", 20, 40, "Lưng thẳng, không võng hông, thở đều.")),

        Drill("keo_balo", "Kéo balo cúi người", WorkoutPlan.B, "lần", one("lưng thẳng", 10, 12, "Kéo khuỷu tay ra sau, ép hai bả vai lại gần nhau.")),
        Drill(
            "keo_ban", "Kéo người dưới gầm bàn", WorkoutPlan.B, "lần",
            listOf(
                Style("kéo balo từng tay (khi không có bàn thật chắc)", 10, 12, "Chống một tay lên ghế, kéo balo về phía hông. Đếm riêng mỗi bên."),
                Style("kéo người dưới gầm bàn", 6, 10, "Chỉ làm khi bàn thật chắc. Kéo ngực về phía mép bàn, người thẳng."),
            ),
        ),
        Drill("sieu_nhan", "Siêu nhân", WorkoutPlan.B, "lần", one("nằm sấp, nâng tay và chân", 10, 12, "Giữ 2 giây ở trên, cổ thẳng theo lưng.")),
        Drill("cuon_tay", "Cuốn tay", WorkoutPlan.B, "lần", one("balo hoặc chai nước", 10, 12, "Khuỷu tay sát thân, không đung đưa người.")),
        Drill("bo_chet", "Bọ chết", WorkoutPlan.B, "lần mỗi bên", one("duỗi tay và chân đối bên", 8, 10, "Lưng dưới ép sát sàn suốt bài.")),

        Drill(
            "squat", "Squat", WorkoutPlan.C, "lần",
            listOf(
                Style("tay không", 12, 15, "Gối cùng hướng mũi chân, ngực mở, dồn lực vào gót."),
                Style("đeo balo", 12, 15, "Như squat tay không, balo sát lưng."),
            ),
        ),
        Drill("chung_chan", "Chùng chân tại chỗ", WorkoutPlan.C, "lần mỗi chân", one("một chân trước một chân sau", 8, 10, "Hạ thẳng xuống, gối trước không vượt quá mũi chân nhiều.")),
        Drill("nang_hong", "Nâng hông nằm ngửa", WorkoutPlan.C, "lần", one("hai chân", 12, 15, "Siết mông ở trên 1 giây, không ưỡn lưng.")),
        Drill("buoc_ghe", "Bước lên ghế", WorkoutPlan.C, "lần mỗi chân", one("ghế chắc chắn", 8, 10, "Đặt cả bàn chân lên ghế, đứng thẳng hẳn rồi mới xuống.")),
        Drill("nhon_got", "Nhón gót", WorkoutPlan.C, "lần", one("đứng gần tường", 15, 20, "Lên hết cỡ, giữ 1 giây, xuống chậm.")),
        Drill("nang_chan", "Nâng chân nằm ngửa", WorkoutPlan.C, "lần", one("lưng sát sàn", 8, 12, "Hạ chân chậm, dừng trước khi lưng rời sàn.")),
    )

    val WARM_UP = listOf("Xoay cổ, vai, hông, gối", "Đi hoặc chạy nhẹ tại chỗ 1 phút", "10 squat nhẹ (ngồi xuống đứng lên)", "10 vòng tay")
    val COOL_DOWN = "Giãn cơ 5 phút, thở chậm"
    const val EFFORT = "Dừng mỗi hiệp khi còn sức làm thêm 2–3 lần. Nghỉ 60–90 giây giữa các hiệp."

    fun drill(id: String): Drill = DRILLS.first { it.id == id }

    /** Tuần 1: 2 hiệp; từ tuần 2: 3 hiệp. Không giảm mức đang tập khi bị reset. */
    fun setsFor(week: Int, training: Training): Int = maxOf(if (week <= 1) 2 else 3, training.sets).coerceAtMost(3)

    fun session(plan: WorkoutPlan, week: Int, training: Training): List<DrillTask> =
        DRILLS.filter { it.plan == plan }.map { task(it, week, training) }

    fun task(drill: Drill, week: Int, training: Training): DrillTask {
        // Squat: tuần 2–3 đeo balo.
        val suggested = if (drill.id == "squat" && week >= 2) 1 else 0
        val index = maxOf(training.variant[drill.id] ?: 0, suggested).coerceAtMost(drill.styles.lastIndex)
        val style = drill.styles[index]
        val bonus = training.bonus[drill.id] ?: 0
        return DrillTask(drill, style, setsFor(week, training), style.from + bonus, style.to + bonus, training.last[drill.id])
    }

    /**
     * Ghi buổi tập và tính mức lần sau: làm đủ số lần cao nhất ở mọi hiệp thì lên kiểu khó hơn,
     * hết kiểu thì cộng 2 lần (plank cộng 5 giây).
     */
    fun record(training: Training, week: Int, done: Map<String, List<Int>>): Training {
        var next = training.copy(sets = setsFor(week, training))
        done.filterValues { sets -> sets.any { it > 0 } }.forEach { (id, reps) ->
            val task = task(drill(id), week, training)
            next = next.copy(last = next.last + (id to reps))
            val full = reps.size >= task.sets && reps.all { it >= task.to }
            if (!full) return@forEach
            val index = task.drill.styles.indexOf(task.style)
            // Lên kiểu khó hơn chỉ sau khi đã làm được đủ 3 hiệp.
            next = if (index < task.drill.styles.lastIndex && reps.size >= 3) {
                next.copy(variant = next.variant + (id to index + 1), bonus = next.bonus - id)
            } else {
                val step = if (task.drill.unit == "giây") 5 else 2
                val cap = if (task.drill.unit == "giây") 80 else 18
                next.copy(bonus = next.bonus + (id to ((next.bonus[id] ?: 0) + step).coerceAtMost(cap)))
            }
        }
        return next
    }

    /** "hít đất 2×12, plank 2×40 giây" */
    fun describe(done: Map<String, List<Int>>): String =
        done.filterValues { sets -> sets.any { it > 0 } }.entries.joinToString(", ") { (id, reps) ->
            val real = reps.filter { it > 0 }
            val drill = drill(id)
            val count = if (real.toSet().size == 1) "${real.size}×${real[0]}" else real.joinToString("/")
            "${drill.name.lowercase()} $count${if (drill.unit == "giây") " giây" else ""}"
        }
}
