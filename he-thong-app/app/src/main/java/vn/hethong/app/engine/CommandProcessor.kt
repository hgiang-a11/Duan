package vn.hethong.app.engine

import vn.hethong.app.data.ItemType
import vn.hethong.app.data.MealType
import vn.hethong.app.data.ScheduleCatalog
import vn.hethong.app.data.SystemState
import vn.hethong.app.data.TaskState
import java.text.Normalizer

/**
 * Parses Vietnamese commands from luatvalich.txt section 14 (including accent-free and common typos from 14.7)
 * strictly enforcing "Gọi gì hiện nấy" (show only what's requested).
 */
object CommandProcessor {

    private fun stripAccents(s: String): String {
        val norm = Normalizer.normalize(s, Normalizer.Form.NFD)
        return norm.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace('đ', 'd').replace('Đ', 'D')
            .lowercase()
            .trim()
    }

    fun execute(
        state: SystemState,
        rawInput: String,
        nowSnap: TimeUtils.ClockSnapshot = TimeUtils.nowVn()
    ): String {
        val lines = rawInput.split('\n').map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.isEmpty()) return "[HỆ THỐNG] Chưa nhập lệnh."
        return lines.joinToString("\n\n") { handleSingleLine(state, it, nowSnap) }
    }

    private fun handleSingleLine(
        state: SystemState,
        raw: String,
        nowSnap: TimeUtils.ClockSnapshot
    ): String {
        val clean = raw.replace("–", "-").replace("—", "-").trim()
        val norm = stripAccents(clean)

        // 1. Open day: dd/mm or "bắt đầu ngày"
        val dateRegex = Regex("^(\\d{1,2})/(\\d{1,2})(?:/\\d{4})?$")
        if (dateRegex.matches(norm) || norm == "bat dau ngay" || norm == "mo he thong") {
            val (rec, skipped) = SystemEngine.openDay(state, nowSnap)
            LeaderboardEngine.computeUpToNow(state.leaderboard, state.xp, nowSnap = nowSnap)
            return formatFullDayBoard(state, nowSnap, skipped)
        }

        // 2. "bảng xếp hạng" / "bxh" / "check bxh"
        if (norm in listOf("bxh", "bang xep hang", "check bxh", "check bang xep hang")) {
            LeaderboardEngine.computeUpToNow(state.leaderboard, state.xp, nowSnap = nowSnap)
            val rec = SystemEngine.getOrCreateDailyRecord(state, nowSnap.date)
            return formatLeaderboardOnly(state, nowSnap, rec.xpEarnedToday)
        }

        // 3. "vì sao [tên]..."
        if (norm.startsWith("vi sao ") || norm.startsWith("tai sao ")) {
            return LeaderboardEngine.explainBot(state.leaderboard, clean, nowSnap)
        }

        // 4. "nhiệm vụ" / "check nhiệm vụ"
        if (norm == "nhiem vu" || norm == "check nhiem vu") {
            val rec = SystemEngine.getOrCreateDailyRecord(state, nowSnap.date)
            val tasks = SystemEngine.buildDailyTasks(state, nowSnap.date)
            val sb = StringBuilder()
            sb.append("[HỆ THỐNG] Nhiệm vụ — ${TimeUtils.formatTime(nowSnap.time)} ${TimeUtils.vnDayOfWeekName(nowSnap.date)} ${TimeUtils.formatShort(nowSnap.date)}\n")
            tasks.forEach { t ->
                val icon = when (t.state) {
                    TaskState.PENDING -> "☐"
                    TaskState.DONE -> "☑"
                    TaskState.MISSED -> "☒"
                    TaskState.DEFERRED -> "⏸"
                    TaskState.SKIPPED -> "⏭"
                }
                sb.append("$icon ${t.title} — ${t.subtitle}\n")
            }
            val warns = SystemEngine.getResetWarnings(state)
            if (warns.isNotEmpty()) sb.append("⚠ Cảnh báo reset: ${warns.joinToString(" · ")}")
            return sb.toString().trim()
        }

        // 5. "vật phẩm" / "check vật phẩm"
        if (norm == "vat pham" || norm == "check vat pham") {
            val sb = StringBuilder("[HỆ THỐNG] Vật phẩm\n")
            ItemType.values().forEach { t ->
                val c = state.getItemCount(t)
                if (c > 0) sb.append("+ ${t.title} ×$c\n")
            }
            if (state.pendingLevelRewards > 0) {
                sb.append("+ Chờ chọn thưởng lên cấp (×${state.pendingLevelRewards}): Thẻ hoãn / Thẻ gợi ý bài / Thẻ chờ đợi / Thẻ thử thách")
            }
            return sb.toString().trim()
        }

        // 6. "chỉ số"
        if (norm == "chi so" || norm == "check chi so") {
            return "[HỆ THỐNG] Chỉ số\n+ Thể lực: ${state.strength}\n+ Trí tuệ: ${state.intelligence} (chuỗi đúng: ${state.correctStreak})\n+ Kỷ luật: ${state.discipline}"
        }

        // 7. "trạng thái"
        if (norm == "trang thai" || norm == "check trang thai") {
            val lvl = SystemEngine.levelFromXp(state.xp)
            val rank = SystemEngine.rankLetterFromLevel(lvl)
            val pendingPen = state.penalties.count { !it.completed && !it.waived }
            val debtCount = state.penalties.count { !it.completed && !it.waived && it.isDebt }
            val warns = SystemEngine.getResetWarnings(state)
            return buildString {
                append("[HỆ THỐNG] Trạng thái\n")
                append("XP: ${TimeUtils.formatDotNumber(state.xp)}\n")
                append("Cấp độ: $lvl · Cấp bậc: $rank\n")
                append("Chuỗi đúng: ${state.correctStreak} · Hoàn hảo: ${state.perfectStreak} · Lỗi liên tiếp: ${state.errorStreak}\n")
                append("Phạt đang chờ: $pendingPen (Nợ: $debtCount)")
                if (state.penaltyZoneActive) append("\n⚠ VÙNG TRỪNG PHẠT đang mở: ${state.penaltyZoneReason}")
                if (warns.isNotEmpty()) append("\n⚠ Cảnh báo reset: ${warns.joinToString(" · ")}")
            }
        }

        // 8. "check ăn ..."
        if (norm.startsWith("check an") || norm.startsWith("an ")) {
            val parts = clean.split("-", limit = 2)
            val headNorm = stripAccents(parts[0])
            val desc = if (parts.size > 1) parts[1].trim() else ""

            val mealType = when {
                headNorm.contains("sang") -> MealType.SANG
                headNorm.contains("trua") -> MealType.TRUA
                headNorm.contains("phu 1") || headNorm.contains("phu1") -> MealType.PHU_1
                headNorm.contains("phu 2") || headNorm.contains("phu2") -> MealType.PHU_2
                headNorm.contains("toi") -> MealType.TOI
                else -> nearestMealToNow(nowSnap.hour * 60 + nowSnap.minute) // section 14.7
            }
            // Extract optional custom time ("ăn lúc 7:00")
            val timeMatch = Regex("luc\\s*(\\d{1,2}[:h]\\d{1,2})").find(stripAccents(desc))
            val customMin = timeMatch?.let { TimeUtils.parseHourMinute(it.groupValues[1]) }

            // Estimate kcal from explicit number or familiar food match
            val explicitKcal = Regex("(\\d{2,4})\\s*kcal").find(desc.lowercase())?.groupValues?.get(1)?.toIntOrNull()
            val estKcal = explicitKcal ?: estimateCaloriesFromText(state, desc, mealType, nowSnap)
            val hasProtein = detectProtein(desc)
            return SystemEngine.logMeal(state, mealType, estKcal, desc.ifEmpty { mealType.label }, hasProtein, customMin, "", nowSnap)
        }

        // 9. Study: "bắt đầu học", "bắt đầu phụ", "xong học", "xong phụ", "check tiếng anh", "deadline"
        if (norm.startsWith("deadline")) {
            val subj = clean.substringAfter(" ").trim()
            return SystemEngine.setDeadlineOverride(state, subj, nowSnap)
        }
        if (norm.startsWith("bat dau hoc")) {
            val after = clean.replace(Regex("(?i)^bắt đầu học\\s*|^bat dau hoc\\s*"), "")
            val parts = after.split("-", limit = 2)
            return SystemEngine.startStudy(state, false, parts[0].trim(), parts.getOrNull(1)?.trim() ?: "", nowSnap)
        }
        if (norm.startsWith("bat dau phu")) {
            val after = clean.replace(Regex("(?i)^bắt đầu phụ\\s*|^bat dau phu\\s*"), "")
            val parts = after.split("-", limit = 2)
            return SystemEngine.startStudy(state, true, parts[0].trim(), parts.getOrNull(1)?.trim() ?: "", nowSnap)
        }
        if (norm == "xong hoc" || norm.startsWith("xong hoc ") || norm.startsWith("xong hoc-")) {
            val score = Regex("(\\d+)/(\\d+)").find(clean)
            val c = score?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val t = score?.groupValues?.get(2)?.toIntOrNull() ?: 0
            return SystemEngine.finishStudy(state, false, c, t, "", false, nowSnap).second
        }
        if (norm == "xong phu" || norm.startsWith("xong phu ") || norm.startsWith("xong phu-")) {
            val score = Regex("(\\d+)/(\\d+)").find(clean)
            val c = score?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val t = score?.groupValues?.get(2)?.toIntOrNull() ?: 0
            return SystemEngine.finishStudy(state, true, c, t, "", false, nowSnap).second
        }
        if (norm.startsWith("check tieng anh") || norm == "tieng anh" || norm == "xong tieng anh") {
            val note = clean.substringAfter("-", "").trim()
            return SystemEngine.checkEnglish(state, note, "", nowSnap)
        }

        // 10. Workout: "check vận động", "check tập", "bắt đầu tập", "xong tập"
        if (norm == "bat dau tap") {
            val tpl = ScheduleCatalog.dayTemplateFor(nowSnap.date.dayOfWeek)
            val code = tpl.workoutRoutineCode
            return if (code.isNotEmpty()) {
                val (title, exs) = ScheduleCatalog.WORKOUT_ROUTINES[code]!!
                val sets = state.persistedWorkoutSets
                "[HỆ THỐNG] Gợi ý buổi tập $title ($sets hiệp/bài · nghỉ 60–90s):\n" +
                    exs.joinToString("\n") { "• ${it.name}: $sets×${it.minReps}–${it.maxReps} ${it.unit} (${it.tip})" }
            } else {
                "[HỆ THỐNG] Hôm nay gợi ý: ${tpl.workoutSuggestion}. Làm xong gửi \"check vận động – [việc đã làm, bao lâu]\"."
            }
        }
        if (norm.startsWith("check van dong") || norm.startsWith("check tap") || norm.startsWith("check the duc") || norm.startsWith("xong tap")) {
            val desc = clean.substringAfter("-", "").trim().ifEmpty { "Vận động 15 phút" }
            val mins = Regex("(\\d{1,3})\\s*(?:phut|p|'|min)").find(stripAccents(desc))?.groupValues?.get(1)?.toIntOrNull() ?: 15
            val kind = when {
                norm.startsWith("xong tap") || stripAccents(desc).contains("hit dat") || stripAccents(desc).contains("squat") -> "SESSION"
                stripAccents(desc).contains("khuan") || stripAccents(desc).contains("the duc") || stripAccents(desc).contains("da bong") || stripAccents(desc).contains("chay") -> "HEAVY"
                else -> "LIGHT"
            }
            val exCount = if (kind == "SESSION") (desc.split(",").size).coerceIn(1, 4) else 0
            return SystemEngine.logWorkout(state, desc, mins, kind, exCount, "", false, nowSnap)
        }

        // 11. Flexible / Penalties / Weight / End of Day
        if (norm.startsWith("hoan ") || norm.startsWith("dung the hoan ")) {
            val body = clean.replace(Regex("(?i)^(dùng thẻ hoãn|dung the hoan|hoãn|hoan)\\s*"), "")
            val parts = body.split("-", limit = 2)
            val key = parseTaskKey(stripAccents(parts[0]))
            val reason = parts.getOrNull(1)?.trim() ?: ""
            return SystemEngine.deferTask(state, key, reason, nowSnap)
        }
        if (norm.startsWith("om")) {
            val desc = clean.substringAfter("-", "").trim()
            return SystemEngine.activateSickMode(state, desc, nowSnap)
        }
        if (norm.startsWith("xong phat") || norm.startsWith("check phat") || norm.startsWith("lam phat xong")) {
            val num = Regex("(\\d{1,2})").find(norm)?.groupValues?.get(1)?.toIntOrNull()
                ?: return "[HỆ THỐNG] Cần ghi rõ số thẻ phạt, ví dụ: \"xong phạt 7\"."
            return SystemEngine.completePenalty(state, num, clean.substringAfter("-", "").trim(), nowSnap)
        }
        if (norm == "xong vung phat") {
            return SystemEngine.closePenaltyZone(state, nowSnap)
        }
        if (norm.startsWith("can ")) {
            val numStr = clean.substringAfter(" ").replace(",", ".").replace("kg", "", true).trim()
            val kg = numStr.toDoubleOrNull() ?: return "[HỆ THỐNG] Chưa đọc được số kg. Ví dụ: \"cân 37,4\"."
            return SystemEngine.logWeight(state, kg, nowSnap)
        }
        if (norm in listOf("check cuoi ngay", "tong ket", "check cuoi")) {
            return SystemEngine.runEndOfDay(state, nowSnap).summaryText
        }

        // 12. Items
        if (norm.startsWith("dung the thu thach")) {
            val typeStr = clean.replace(Regex("(?i)^dùng thẻ thử thách\\s*|^dung the thu thach\\s*"), "").trim()
            return SystemEngine.startChallenge(state, typeStr.ifEmpty { "ngẫu nhiên" }, nowSnap).second
        }
        if (norm.startsWith("dung the goi y")) {
            return SystemEngine.useHintCard(state, clean.substringAfter("y").trim(), 1, nowSnap)
        }
        if (norm == "goi y tiep") {
            return SystemEngine.useHintCard(state, "Bài đang làm", 2, nowSnap)
        }
        if (norm.startsWith("dung the cho doi")) {
            val num = Regex("(\\d{1,2})").find(norm)?.groupValues?.get(1)?.toIntOrNull()
            return if (num != null) SystemEngine.useWaitCardOnPenalty(state, num, nowSnap)
            else SystemEngine.useWaitCardOnChallenge(state, nowSnap)
        }
        if (norm.startsWith("dung the mien phat")) {
            val num = Regex("(\\d{1,2})").find(norm)?.groupValues?.get(1)?.toIntOrNull()
                ?: return "[HỆ THỐNG] Cần ghi số thẻ phạt cần miễn, ví dụ: \"dùng thẻ miễn phạt 9\"."
            return SystemEngine.waivePenaltyWithItem(state, num, nowSnap)
        }
        if (norm.startsWith("chon thuong")) {
            val pick = when {
                norm.contains("hoan") -> ItemType.HOAN
                norm.contains("goi y") -> ItemType.GOI_Y
                norm.contains("cho doi") -> ItemType.CHO_DOI
                norm.contains("thu thach") -> ItemType.THU_THACH
                norm.contains("mien phat") -> ItemType.MIEN_PHAT
                else -> return "[HỆ THỐNG] Chọn 1 trong: Thẻ hoãn, Thẻ gợi ý bài, Thẻ chờ đợi, Thẻ thử thách."
            }
            return SystemEngine.claimLevelReward(state, pick, nowSnap)
        }

        // 13. Common ambiguous shortcuts from section 14.7
        if (norm == "check") {
            return "[HỆ THỐNG] Chưa rõ lệnh. Ý bạn là \"check ăn trưa\", \"check vận động – ...\" hay \"check nhiệm vụ\"?"
        }
        if (norm == "xong") {
            val rec = SystemEngine.getOrCreateDailyRecord(state, nowSnap.date)
            val openMain = rec.mainStudySession != null && !rec.mainStudySession!!.completed
            val openSide = rec.sideStudySession != null && !rec.sideStudySession!!.completed
            return when {
                openMain && !openSide -> SystemEngine.finishStudy(state, false, 0, 0, "", false, nowSnap).second
                openSide && !openMain -> SystemEngine.finishStudy(state, true, 0, 0, "", false, nowSnap).second
                else -> "[HỆ THỐNG] Chưa rõ xong việc gì. Ý bạn là \"xong học\", \"xong phụ\" hay \"xong phạt [số]\"?"
            }
        }
        if (norm == "check hoc" || norm == "check toan") {
            val rec = SystemEngine.getOrCreateDailyRecord(state, nowSnap.date)
            return if (rec.mainStudySession != null && !rec.mainStudySession!!.completed) {
                SystemEngine.finishStudy(state, false, 0, 0, "", false, nowSnap).second
            } else {
                "[HỆ THỐNG] Chưa có tin bắt đầu học. Ý bạn là \"bắt đầu học Toán – ...\" rồi \"xong học\"?"
            }
        }

        return "[HỆ THỐNG] Chưa rõ lệnh. Ý bạn là \"nhiệm vụ\", \"trạng thái\", \"bxh\" hay \"check cuối ngày\"?"
    }

    private fun parseTaskKey(norm: String): String = when {
        norm.contains("tieng anh") || norm.contains("anh") -> "tieng_anh"
        norm.contains("van dong") || norm.contains("tap") || norm.contains("the duc") -> "van_dong"
        norm.contains("phu") || norm.contains("lap trinh") || norm.contains("do hoa") -> "mon_phu"
        else -> "hoc_chinh"
    }

    private fun nearestMealToNow(minOfDay: Int): MealType {
        return MealType.values().minByOrNull { m ->
            val mid = (m.windowStartMin + m.windowEndMin) / 2
            kotlin.math.abs(minOfDay - mid)
        } ?: MealType.TRUA
    }

    private fun detectProtein(desc: String): Boolean {
        val n = stripAccents(desc)
        val keys = listOf("trung", "thit", "ca", "ga", "bo", "heo", "suon", "dau", "sua", "tom", "bo dau phong")
        return keys.any { n.contains(it) }
    }

    private fun estimateCaloriesFromText(state: SystemState, desc: String, mealType: MealType, nowSnap: TimeUtils.ClockSnapshot): Int {
        val n = stripAccents(desc)
        if (n.isEmpty()) return SystemEngine.mealTargetsForDate(state, nowSnap.date)[mealType] ?: 300
        var total = 0
        state.familiarFoods.forEach { f ->
            val fn = stripAccents(f.name.substringBefore("(")).trim()
            val token = fn.split(" ").take(2).joinToString(" ")
            if (token.length >= 3 && n.contains(token)) {
                total += f.kcal
            }
        }
        return if (total > 0) total else (SystemEngine.mealTargetsForDate(state, nowSnap.date)[mealType] ?: 300)
    }

    private fun formatFullDayBoard(state: SystemState, nowSnap: TimeUtils.ClockSnapshot, skipped: List<String>): String {
        val rec = SystemEngine.getOrCreateDailyRecord(state, nowSnap.date)
        val lvl = SystemEngine.levelFromXp(state.xp)
        val rank = SystemEngine.rankLetterFromLevel(lvl)
        val sb = StringBuilder()
        sb.append("[HỆ THỐNG]\n")
        sb.append("Ngày ${rec.dayOfCycle} - ${TimeUtils.formatTime(nowSnap.time)} - ${TimeUtils.vnDayOfWeekName(nowSnap.date)} - ${TimeUtils.formatShort(nowSnap.date)}\n\n")
        sb.append("XP: ${TimeUtils.formatDotNumber(state.xp)}\nCấp độ: $lvl\nCấp bậc: $rank\n\n")
        sb.append("Chỉ số:\n+ Thể lực: ${state.strength}\n+ Trí tuệ: ${state.intelligence} (chuỗi đúng: ${state.correctStreak})\n+ Kỷ luật: ${state.discipline}\n\n")
        sb.append("Vật phẩm:\n")
        ItemType.values().forEach { t ->
            val c = state.getItemCount(t)
            if (c > 0) sb.append("+ ${t.title} ×$c\n")
        }
        sb.append("\nNhiệm vụ (không hoàn thành sẽ bị phạt):\n")
        SystemEngine.buildDailyTasks(state, nowSnap.date).forEach { t ->
            val icon = when (t.state) {
                TaskState.PENDING -> "☐"; TaskState.DONE -> "☑"; TaskState.MISSED -> "☒"
                TaskState.DEFERRED -> "⏸"; TaskState.SKIPPED -> "⏭"
            }
            sb.append("$icon ${t.title} — ${t.subtitle}\n")
        }
        val warns = SystemEngine.getResetWarnings(state)
        if (warns.isNotEmpty()) sb.append("⚠ Cảnh báo reset: ${warns.joinToString(" · ")}\n")
        sb.append("\n").append(formatLeaderboardOnly(state, nowSnap, rec.xpEarnedToday))
        return sb.toString().trim()
    }

    private fun formatLeaderboardOnly(state: SystemState, nowSnap: TimeUtils.ClockSnapshot, yourTodayXp: Int): String {
        val rows = LeaderboardEngine.buildRankedRows(state.leaderboard, state.xp, nowSnap, yourTodayXp)
        val sb = StringBuilder("Bảng xếp hạng:\n\n")
        sb.append("# | Người chơi | XP | Cấp | Hôm nay\n")
        rows.forEach { r ->
            val today = TimeUtils.formatSigned(r.todayPoints) + (if (r.isStudyingNow == null) "" else if (r.isStudyingNow) " 📖" else " 💤")
            sb.append("${r.rank} | ${r.name} | ${TimeUtils.formatDotNumber(r.xp)} | ${r.level} · ${r.rankLetter} | $today\n")
        }
        sb.append("\n").append(state.leaderboard.lastShiftSummaryLine)
        return sb.toString().trim()
    }
}
