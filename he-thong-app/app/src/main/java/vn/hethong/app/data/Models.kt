package vn.hethong.app.data

import org.json.JSONArray
import org.json.JSONObject

enum class MealType(val id: String, val label: String, val isMain: Boolean, val windowStartMin: Int, val windowEndMin: Int) {
    SANG("sang", "Ăn sáng", true, 6 * 60, 7 * 60),
    TRUA("trua", "Ăn trưa", true, 11 * 60, 12 * 60),
    PHU_1("phu1", "Phụ 1", false, 12 * 60, 14 * 60),
    TOI("toi", "Ăn tối", true, 18 * 60, 19 * 60),
    PHU_2("phu2", "Phụ 2", false, 19 * 60, 21 * 60);

    val onTimeStartMin: Int get() = windowStartMin - 30
    val onTimeEndMin: Int get() = windowEndMin + 30
    val windowLabel: String
        get() = String.format(
            "%d:%02d–%d:%02d",
            windowStartMin / 60, windowStartMin % 60,
            windowEndMin / 60, windowEndMin % 60
        )

    companion object {
        fun fromId(id: String): MealType = values().firstOrNull { it.id == id } ?: SANG
    }
}

enum class ItemType(val id: String, val title: String, val rarity: String, val description: String) {
    HOAN("hoan", "Thẻ hoãn", "Hiếm", "Dời 1 việc (không dùng cho bữa ăn) sang hôm sau. Mỗi việc chỉ được hoãn 1 lần."),
    GOI_Y("goi_y", "Thẻ gợi ý bài", "Thường", "Mở nấc 1 (hướng giải/công thức) và nấc 2 (các bước chính) cho 1 bài Toán hoặc Lập trình. Không dùng trong thử thách."),
    CHO_DOI("cho_doi", "Thẻ chờ đợi", "Thường", "Cộng +5 phút vào hạn làm phạt, quỹ giờ thử thách, khung đúng giờ hoặc hạn check cuối ngày. Không rút ngắn luật 30 phút."),
    THU_THACH("thu_thach", "Thẻ thử thách", "Hiếm", "Mở lượt thử thách tối đa 4 ải, mỗi ải XP nhân đôi (5 → 10 → 20 → 40 XP/bài). Mỗi ngày dùng tối đa 1 thẻ."),
    MIEN_PHAT("mien_phat", "Thẻ miễn phạt", "Huyền thoại", "Xóa 1 thẻ phạt bất kỳ, kể cả thẻ đang nợ. Chỉ nhận được khi quay thẻ ngày hoàn hảo (94–99).");

    companion object {
        fun fromId(id: String): ItemType? = values().firstOrNull { it.id == id }
    }
}

enum class PenaltyCategory { PHYSICAL, STUDY, SCREEN, DISCIPLINE }

enum class TaskState {
    PENDING,      // ☐
    DONE,         // ☑
    MISSED,       // ☒
    DEFERRED,     // ⏸
    SKIPPED       // ⏭
}

data class PenaltyCardDef(
    val number: Int,
    val category: PenaltyCategory,
    val title: String,
    val baseUnit: Int,
    val unitLabel: String
)

data class ActivePenalty(
    val id: String,
    val cardNumber: Int,
    val assignedDateIso: String,
    val dueDateIso: String,
    val dueTimeMin: Int,         // normally 23:59 (1439); physical safety cutoff 22:30 (1350)
    val multiplier: Int = 1,     // doubles when overdue
    val isDebt: Boolean = false,
    val overdueDays: Int = 0,
    val completed: Boolean = false,
    val waived: Boolean = false,
    val waitExtensions: Int = 0,
    val proofNote: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("cardNumber", cardNumber)
        put("assignedDateIso", assignedDateIso)
        put("dueDateIso", dueDateIso)
        put("dueTimeMin", dueTimeMin)
        put("multiplier", multiplier)
        put("isDebt", isDebt)
        put("overdueDays", overdueDays)
        put("completed", completed)
        put("waived", waived)
        put("waitExtensions", waitExtensions)
        put("proofNote", proofNote)
    }

    companion object {
        fun fromJson(o: JSONObject): ActivePenalty = ActivePenalty(
            id = o.optString("id"),
            cardNumber = o.optInt("cardNumber", 1),
            assignedDateIso = o.optString("assignedDateIso"),
            dueDateIso = o.optString("dueDateIso"),
            dueTimeMin = o.optInt("dueTimeMin", 23 * 60 + 59),
            multiplier = o.optInt("multiplier", 1),
            isDebt = o.optBoolean("isDebt", false),
            overdueDays = o.optInt("overdueDays", 0),
            completed = o.optBoolean("completed", false),
            waived = o.optBoolean("waived", false),
            waitExtensions = o.optInt("waitExtensions", 0),
            proofNote = o.optString("proofNote", "")
        )
    }
}

data class MealEntry(
    val mealType: MealType,
    val calories: Int,
    val description: String,
    val checkedAtMin: Int,
    val status: String, // "ĐẠT", "GẦN ĐẠT", "CHƯA ĐẠT"
    val onTime: Boolean,
    val xpEarned: Int,
    val strEarned: Int,
    val hasProtein: Boolean = true,
    val photoRef: String = "",
    val selfReportedTime: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("mealType", mealType.id)
        put("calories", calories)
        put("description", description)
        put("checkedAtMin", checkedAtMin)
        put("status", status)
        put("onTime", onTime)
        put("xpEarned", xpEarned)
        put("strEarned", strEarned)
        put("hasProtein", hasProtein)
        put("photoRef", photoRef)
        put("selfReportedTime", selfReportedTime)
    }

    companion object {
        fun fromJson(o: JSONObject): MealEntry = MealEntry(
            mealType = MealType.fromId(o.optString("mealType")),
            calories = o.optInt("calories"),
            description = o.optString("description"),
            checkedAtMin = o.optInt("checkedAtMin"),
            status = o.optString("status", "ĐẠT"),
            onTime = o.optBoolean("onTime", true),
            xpEarned = o.optInt("xpEarned"),
            strEarned = o.optInt("strEarned"),
            hasProtein = o.optBoolean("hasProtein", true),
            photoRef = o.optString("photoRef", ""),
            selfReportedTime = o.optBoolean("selfReportedTime", false)
        )
    }
}

data class StudySession(
    val isSide: Boolean,
    val subject: String,
    val topic: String,
    val startEpochMs: Long,
    val startMinOfDay: Int,
    val isDeadlineOverride: Boolean = false,
    val earlyFinishWarnings: Int = 0,
    val completed: Boolean = false,
    val durationMinutes: Int = 0,
    val correctCount: Int = 0,
    val totalQuestions: Int = 0,
    val photoHash: String = "",
    val quickAnswerDone: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("isSide", isSide)
        put("subject", subject)
        put("topic", topic)
        put("startEpochMs", startEpochMs)
        put("startMinOfDay", startMinOfDay)
        put("isDeadlineOverride", isDeadlineOverride)
        put("earlyFinishWarnings", earlyFinishWarnings)
        put("completed", completed)
        put("durationMinutes", durationMinutes)
        put("correctCount", correctCount)
        put("totalQuestions", totalQuestions)
        put("photoHash", photoHash)
        put("quickAnswerDone", quickAnswerDone)
    }

    companion object {
        fun fromJson(o: JSONObject): StudySession = StudySession(
            isSide = o.optBoolean("isSide", false),
            subject = o.optString("subject"),
            topic = o.optString("topic"),
            startEpochMs = o.optLong("startEpochMs"),
            startMinOfDay = o.optInt("startMinOfDay"),
            isDeadlineOverride = o.optBoolean("isDeadlineOverride", false),
            earlyFinishWarnings = o.optInt("earlyFinishWarnings", 0),
            completed = o.optBoolean("completed", false),
            durationMinutes = o.optInt("durationMinutes", 0),
            correctCount = o.optInt("correctCount", 0),
            totalQuestions = o.optInt("totalQuestions", 0),
            photoHash = o.optString("photoHash", ""),
            quickAnswerDone = o.optBoolean("quickAnswerDone", false)
        )
    }
}

data class WorkoutEntry(
    val description: String,
    val durationMinutes: Int,
    val kind: String, // "SESSION", "HEAVY", "LIGHT"
    val exercisesCompleted: Int,
    val maxRepsHit: Boolean = false,
    val routineCode: String = "", // "A", "B", "C", ""
    val xpEarned: Int,
    val strEarned: Int,
    val onTime: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("description", description)
        put("durationMinutes", durationMinutes)
        put("kind", kind)
        put("exercisesCompleted", exercisesCompleted)
        put("maxRepsHit", maxRepsHit)
        put("routineCode", routineCode)
        put("xpEarned", xpEarned)
        put("strEarned", strEarned)
        put("onTime", onTime)
    }

    companion object {
        fun fromJson(o: JSONObject): WorkoutEntry = WorkoutEntry(
            description = o.optString("description"),
            durationMinutes = o.optInt("durationMinutes"),
            kind = o.optString("kind", "LIGHT"),
            exercisesCompleted = o.optInt("exercisesCompleted", 0),
            maxRepsHit = o.optBoolean("maxRepsHit", false),
            routineCode = o.optString("routineCode", ""),
            xpEarned = o.optInt("xpEarned"),
            strEarned = o.optInt("strEarned"),
            onTime = o.optBoolean("onTime", false)
        )
    }
}

data class DeferredTask(
    val taskKey: String,        // "hoc_chinh", "tieng_anh", "van_dong", "mon_phu"
    val label: String,
    val reason: String,
    val fromDateIso: String,
    val dueDateIso: String,
    val completed: Boolean = false
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("taskKey", taskKey)
        put("label", label)
        put("reason", reason)
        put("fromDateIso", fromDateIso)
        put("dueDateIso", dueDateIso)
        put("completed", completed)
    }

    companion object {
        fun fromJson(o: JSONObject): DeferredTask = DeferredTask(
            taskKey = o.optString("taskKey"),
            label = o.optString("label"),
            reason = o.optString("reason"),
            fromDateIso = o.optString("fromDateIso"),
            dueDateIso = o.optString("dueDateIso"),
            completed = o.optBoolean("completed", false)
        )
    }
}

data class ChallengeSession(
    val dateIso: String,
    val type: String, // "Toán", "Lập trình", "Thể lực", "Tiếng Anh", "Triết", "Vẽ nhanh", "Gõ phím"
    val startEpochMs: Long,
    val totalAllowedMinutes: Int,
    val waitExtensions: Int = 0,
    val currentStage: Int = 1, // 1..4 (max 3 for Thể lực)
    val stageTasksDone: Int = 0,
    val totalXpEarned: Int = 0,
    val totalStatEarned: Int = 0,
    val finished: Boolean = false
) {
    val maxStages: Int get() = if (type == "Thể lực") 3 else 4
    fun tasksRequiredForStage(stage: Int): Int = stage + 2 // 1->3, 2->4, 3->5, 4->6
    fun xpPerTaskForStage(stage: Int): Int = 5 * (1 shl (stage - 1)) // 5, 10, 20, 40

    fun toJson(): JSONObject = JSONObject().apply {
        put("dateIso", dateIso)
        put("type", type)
        put("startEpochMs", startEpochMs)
        put("totalAllowedMinutes", totalAllowedMinutes)
        put("waitExtensions", waitExtensions)
        put("currentStage", currentStage)
        put("stageTasksDone", stageTasksDone)
        put("totalXpEarned", totalXpEarned)
        put("totalStatEarned", totalStatEarned)
        put("finished", finished)
    }

    companion object {
        fun fromJson(o: JSONObject): ChallengeSession = ChallengeSession(
            dateIso = o.optString("dateIso"),
            type = o.optString("type"),
            startEpochMs = o.optLong("startEpochMs"),
            totalAllowedMinutes = o.optInt("totalAllowedMinutes", 20),
            waitExtensions = o.optInt("waitExtensions", 0),
            currentStage = o.optInt("currentStage", 1),
            stageTasksDone = o.optInt("stageTasksDone", 0),
            totalXpEarned = o.optInt("totalXpEarned", 0),
            totalStatEarned = o.optInt("totalStatEarned", 0),
            finished = o.optBoolean("finished", false)
        )
    }
}

data class DailyRecord(
    val dateIso: String,
    val dayOfCycle: Int,
    var openedAtMin: Int? = null,
    var meals: MutableMap<String, MealEntry> = mutableMapOf(),
    var skippedKeys: MutableSet<String> = mutableSetOf(),       // "sang","trua","phu1","toi","phu2","hoc_chinh","tieng_anh","van_dong","mon_phu"
    var deferredKeys: MutableMap<String, String> = mutableMapOf(), // key -> reason
    var mainStudySession: StudySession? = null,
    var sideStudySession: StudySession? = null,
    var englishDone: Boolean = false,
    var englishNote: String = "",
    var englishOnTime: Boolean = false,
    var englishPhotoHash: String = "",
    var workouts: MutableList<WorkoutEntry> = mutableListOf(),
    var deadlineOverrideSubject: String? = null,
    var sickMode: Boolean = false,
    var sickNote: String = "",
    var weighedIn: Boolean = false,
    var weightKg: Double? = null,
    var fakeCheckCount: Int = 0,
    var fullCalorieBonusGranted: Boolean = false,
    var challengeUsed: Boolean = false,
    var activeChallenge: ChallengeSession? = null,
    var xpEarnedToday: Int = 0,
    var strEarnedToday: Int = 0,
    var intEarnedToday: Int = 0,
    var discEarnedToday: Int = 0,
    var eodCompleted: Boolean = false,
    var eodIsCatchUp: Boolean = false,
    var eodErrorsCount: Int = 0,
    var eodErrorList: MutableList<String> = mutableListOf(),
    var eodDrawInfo: String = "",
    var perfectRollInfo: String = "",
    var eodWaitExtensions: Int = 0,
    var healthDizzyOrPain: Boolean = false,
    var makeupStudyDone: Boolean = false
) {
    val totalCalories: Int get() = meals.values.sumOf { it.calories }
    val mainStudyDone: Boolean get() = mainStudySession?.completed == true
    val sideStudyDone: Boolean get() = sideStudySession?.completed == true
    val workoutDone: Boolean get() = workouts.isNotEmpty()

    fun toJson(): JSONObject = JSONObject().apply {
        put("dateIso", dateIso)
        put("dayOfCycle", dayOfCycle)
        if (openedAtMin != null) put("openedAtMin", openedAtMin)
        val mealsObj = JSONObject()
        meals.forEach { (k, v) -> mealsObj.put(k, v.toJson()) }
        put("meals", mealsObj)
        put("skippedKeys", JSONArray(skippedKeys.toList()))
        val defObj = JSONObject()
        deferredKeys.forEach { (k, v) -> defObj.put(k, v) }
        put("deferredKeys", defObj)
        if (mainStudySession != null) put("mainStudySession", mainStudySession!!.toJson())
        if (sideStudySession != null) put("sideStudySession", sideStudySession!!.toJson())
        put("englishDone", englishDone)
        put("englishNote", englishNote)
        put("englishOnTime", englishOnTime)
        put("englishPhotoHash", englishPhotoHash)
        val wArr = JSONArray()
        workouts.forEach { wArr.put(it.toJson()) }
        put("workouts", wArr)
        if (deadlineOverrideSubject != null) put("deadlineOverrideSubject", deadlineOverrideSubject)
        put("sickMode", sickMode)
        put("sickNote", sickNote)
        put("weighedIn", weighedIn)
        if (weightKg != null) put("weightKg", weightKg)
        put("fakeCheckCount", fakeCheckCount)
        put("fullCalorieBonusGranted", fullCalorieBonusGranted)
        put("challengeUsed", challengeUsed)
        if (activeChallenge != null) put("activeChallenge", activeChallenge!!.toJson())
        put("xpEarnedToday", xpEarnedToday)
        put("strEarnedToday", strEarnedToday)
        put("intEarnedToday", intEarnedToday)
        put("discEarnedToday", discEarnedToday)
        put("eodCompleted", eodCompleted)
        put("eodIsCatchUp", eodIsCatchUp)
        put("eodErrorsCount", eodErrorsCount)
        put("eodErrorList", JSONArray(eodErrorList))
        put("eodDrawInfo", eodDrawInfo)
        put("perfectRollInfo", perfectRollInfo)
        put("eodWaitExtensions", eodWaitExtensions)
        put("healthDizzyOrPain", healthDizzyOrPain)
        put("makeupStudyDone", makeupStudyDone)
    }

    companion object {
        fun fromJson(o: JSONObject): DailyRecord {
            val mealsMap = mutableMapOf<String, MealEntry>()
            o.optJSONObject("meals")?.let { mo ->
                mo.keys().forEach { k -> mealsMap[k] = MealEntry.fromJson(mo.getJSONObject(k)) }
            }
            val skipSet = mutableSetOf<String>()
            o.optJSONArray("skippedKeys")?.let { sa ->
                for (i in 0 until sa.length()) skipSet.add(sa.getString(i))
            }
            val defMap = mutableMapOf<String, String>()
            o.optJSONObject("deferredKeys")?.let { d ->
                d.keys().forEach { k -> defMap[k] = d.getString(k) }
            }
            val wList = mutableListOf<WorkoutEntry>()
            o.optJSONArray("workouts")?.let { wa ->
                for (i in 0 until wa.length()) wList.add(WorkoutEntry.fromJson(wa.getJSONObject(i)))
            }
            val errList = mutableListOf<String>()
            o.optJSONArray("eodErrorList")?.let { ea ->
                for (i in 0 until ea.length()) errList.add(ea.getString(i))
            }
            return DailyRecord(
                dateIso = o.getString("dateIso"),
                dayOfCycle = o.optInt("dayOfCycle", 1),
                openedAtMin = if (o.has("openedAtMin") && !o.isNull("openedAtMin")) o.getInt("openedAtMin") else null,
                meals = mealsMap,
                skippedKeys = skipSet,
                deferredKeys = defMap,
                mainStudySession = o.optJSONObject("mainStudySession")?.let { StudySession.fromJson(it) },
                sideStudySession = o.optJSONObject("sideStudySession")?.let { StudySession.fromJson(it) },
                englishDone = o.optBoolean("englishDone", false),
                englishNote = o.optString("englishNote", ""),
                englishOnTime = o.optBoolean("englishOnTime", false),
                englishPhotoHash = o.optString("englishPhotoHash", ""),
                workouts = wList,
                deadlineOverrideSubject = if (o.has("deadlineOverrideSubject") && !o.isNull("deadlineOverrideSubject")) o.getString("deadlineOverrideSubject") else null,
                sickMode = o.optBoolean("sickMode", false),
                sickNote = o.optString("sickNote", ""),
                weighedIn = o.optBoolean("weighedIn", false),
                weightKg = if (o.has("weightKg") && !o.isNull("weightKg")) o.getDouble("weightKg") else null,
                fakeCheckCount = o.optInt("fakeCheckCount", 0),
                fullCalorieBonusGranted = o.optBoolean("fullCalorieBonusGranted", false),
                challengeUsed = o.optBoolean("challengeUsed", false),
                activeChallenge = o.optJSONObject("activeChallenge")?.let { ChallengeSession.fromJson(it) },
                xpEarnedToday = o.optInt("xpEarnedToday", 0),
                strEarnedToday = o.optInt("strEarnedToday", 0),
                intEarnedToday = o.optInt("intEarnedToday", 0),
                discEarnedToday = o.optInt("discEarnedToday", 0),
                eodCompleted = o.optBoolean("eodCompleted", false),
                eodIsCatchUp = o.optBoolean("eodIsCatchUp", false),
                eodErrorsCount = o.optInt("eodErrorsCount", 0),
                eodErrorList = errList,
                eodDrawInfo = o.optString("eodDrawInfo", ""),
                perfectRollInfo = o.optString("perfectRollInfo", ""),
                eodWaitExtensions = o.optInt("eodWaitExtensions", 0),
                healthDizzyOrPain = o.optBoolean("healthDizzyOrPain", false),
                makeupStudyDone = o.optBoolean("makeupStudyDone", false)
            )
        }
    }
}

data class WeightEntry(
    val dateIso: String,
    val kg: Double,
    val deltaKg: Double
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("dateIso", dateIso)
        put("kg", kg)
        put("deltaKg", deltaKg)
    }

    companion object {
        fun fromJson(o: JSONObject): WeightEntry = WeightEntry(
            dateIso = o.getString("dateIso"),
            kg = o.getDouble("kg"),
            deltaKg = o.optDouble("deltaKg", 0.0)
        )
    }
}

data class FamiliarFood(
    val name: String,
    val kcal: Int,
    val unit: String,
    val hasProtein: Boolean
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("name", name)
        put("kcal", kcal)
        put("unit", unit)
        put("hasProtein", hasProtein)
    }

    companion object {
        fun fromJson(o: JSONObject): FamiliarFood = FamiliarFood(
            name = o.getString("name"),
            kcal = o.getInt("kcal"),
            unit = o.optString("unit", "phần"),
            hasProtein = o.optBoolean("hasProtein", false)
        )
    }
}

data class BotEventState(
    val eventNumber: Int,      // 1, 2, 3
    val eventName: String,
    val startDateIso: String,
    val endDateIso: String,    // inclusive
    val funcName: String,      // override function for day
    val thirdDayFuncName: String? = null // Mia's event 3: day 3 = Nghỉ
) {
    fun funcForDate(dateIso: String): String? {
        if (dateIso < startDateIso || dateIso > endDateIso) return null
        return if (thirdDayFuncName != null && dateIso == endDateIso) thirdDayFuncName else funcName
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("eventNumber", eventNumber)
        put("eventName", eventName)
        put("startDateIso", startDateIso)
        put("endDateIso", endDateIso)
        put("funcName", funcName)
        if (thirdDayFuncName != null) put("thirdDayFuncName", thirdDayFuncName)
    }

    companion object {
        fun fromJson(o: JSONObject): BotEventState = BotEventState(
            eventNumber = o.optInt("eventNumber"),
            eventName = o.optString("eventName"),
            startDateIso = o.optString("startDateIso"),
            endDateIso = o.optString("endDateIso"),
            funcName = o.optString("funcName"),
            thirdDayFuncName = if (o.has("thirdDayFuncName") && !o.isNull("thirdDayFuncName")) o.getString("thirdDayFuncName") else null
        )
    }
}

data class BotState(
    val id: Int,                    // 1..8
    val name: String,
    var xp: Int,
    var lastH: Int = 0,             // điểm thực nhận ở ca cày gần nhất
    var consecutiveNonPos: Int = 0, // n
    var autoFunc: String? = null,   // Ethan: "Ổn định", Lucas: "Uể oải"
    var pendingAutoAfterEvent: String? = null, // Lucas Bùng nổ during event -> next non-event shift Uể oải
    var specialMode: String? = null, // Mia: "Tự ép", Sofia: "Cảm hứng", Hannah: "Kiệt sức"
    var specialRemaining: Int = 0,
    var hannahPhase: String = "Hăm hở", // "Hăm hở", "Kiệt sức", "Cân bằng"
    var hannahFatigue: Int = 0,
    var activeEvent: BotEventState? = null,
    var todayDateIso: String = "",
    var todayPoints: Int = 0,
    var lastShiftFunc: String = "",
    var lastShiftDelta: Int = 0,
    var lastShiftWasEvent: Boolean = false,
    var lastShiftEventName: String = "",
    var lastShiftRange: String = "",
    var lastReasonSaved: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("xp", xp)
        put("lastH", lastH)
        put("consecutiveNonPos", consecutiveNonPos)
        if (autoFunc != null) put("autoFunc", autoFunc)
        if (pendingAutoAfterEvent != null) put("pendingAutoAfterEvent", pendingAutoAfterEvent)
        if (specialMode != null) put("specialMode", specialMode)
        put("specialRemaining", specialRemaining)
        put("hannahPhase", hannahPhase)
        put("hannahFatigue", hannahFatigue)
        if (activeEvent != null) put("activeEvent", activeEvent!!.toJson())
        put("todayDateIso", todayDateIso)
        put("todayPoints", todayPoints)
        put("lastShiftFunc", lastShiftFunc)
        put("lastShiftDelta", lastShiftDelta)
        put("lastShiftWasEvent", lastShiftWasEvent)
        put("lastShiftEventName", lastShiftEventName)
        put("lastShiftRange", lastShiftRange)
        put("lastReasonSaved", lastReasonSaved)
    }

    companion object {
        fun fromJson(o: JSONObject): BotState = BotState(
            id = o.getInt("id"),
            name = o.getString("name"),
            xp = o.getInt("xp"),
            lastH = o.optInt("lastH", 0),
            consecutiveNonPos = o.optInt("consecutiveNonPos", 0),
            autoFunc = if (o.has("autoFunc") && !o.isNull("autoFunc")) o.getString("autoFunc") else null,
            pendingAutoAfterEvent = if (o.has("pendingAutoAfterEvent") && !o.isNull("pendingAutoAfterEvent")) o.getString("pendingAutoAfterEvent") else null,
            specialMode = if (o.has("specialMode") && !o.isNull("specialMode")) o.getString("specialMode") else null,
            specialRemaining = o.optInt("specialRemaining", 0),
            hannahPhase = o.optString("hannahPhase", "Hăm hở"),
            hannahFatigue = o.optInt("hannahFatigue", 0),
            activeEvent = o.optJSONObject("activeEvent")?.let { BotEventState.fromJson(it) },
            todayDateIso = o.optString("todayDateIso", ""),
            todayPoints = o.optInt("todayPoints", 0),
            lastShiftFunc = o.optString("lastShiftFunc", ""),
            lastShiftDelta = o.optInt("lastShiftDelta", 0),
            lastShiftWasEvent = o.optBoolean("lastShiftWasEvent", false),
            lastShiftEventName = o.optString("lastShiftEventName", ""),
            lastShiftRange = o.optString("lastShiftRange", ""),
            lastReasonSaved = o.optString("lastReasonSaved", "")
        )
    }
}

data class LeaderboardState(
    var season: Int = 2,
    var seasonStartDateIso: String = "2026-11-28",
    var lastComputedDateIso: String = "",
    var lastComputedShift: Int = 0, // 0 means no shift computed yet
    var lastShiftSummaryLine: String = "Chưa có ca nào được tính.",
    var lastRollPosition: String = "",
    var lastCursorRow: Int = 0,
    var lastCursorCol: Int = 0,
    var bots: MutableList<BotState> = mutableListOf(),
    var historyLines: MutableList<String> = mutableListOf() // max 10 lines per bangxephang mục 7
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("season", season)
        put("seasonStartDateIso", seasonStartDateIso)
        put("lastComputedDateIso", lastComputedDateIso)
        put("lastComputedShift", lastComputedShift)
        put("lastShiftSummaryLine", lastShiftSummaryLine)
        put("lastRollPosition", lastRollPosition)
        put("lastCursorRow", lastCursorRow)
        put("lastCursorCol", lastCursorCol)
        val bArr = JSONArray()
        bots.forEach { bArr.put(it.toJson()) }
        put("bots", bArr)
        put("historyLines", JSONArray(historyLines))
    }

    companion object {
        fun fromJson(o: JSONObject): LeaderboardState {
            val bots = mutableListOf<BotState>()
            o.optJSONArray("bots")?.let { ba ->
                for (i in 0 until ba.length()) bots.add(BotState.fromJson(ba.getJSONObject(i)))
            }
            val hist = mutableListOf<String>()
            o.optJSONArray("historyLines")?.let { ha ->
                for (i in 0 until ha.length()) hist.add(ha.getString(i))
            }
            return LeaderboardState(
                season = o.optInt("season", 2),
                seasonStartDateIso = o.optString("seasonStartDateIso", "2026-11-28"),
                lastComputedDateIso = o.optString("lastComputedDateIso", ""),
                lastComputedShift = o.optInt("lastComputedShift", 0),
                lastShiftSummaryLine = o.optString("lastShiftSummaryLine", "Chưa có ca nào được tính."),
                lastRollPosition = o.optString("lastRollPosition", ""),
                lastCursorRow = o.optInt("lastCursorRow", 0),
                lastCursorCol = o.optInt("lastCursorCol", 0),
                bots = bots,
                historyLines = hist
            )
        }
    }
}

data class SystemState(
    var cycleNumber: Int = 2,
    var cycleStartDateIso: String = "2026-11-28",
    var xp: Int = 0,
    var strength: Int = 0,
    var intelligence: Int = 0,
    var discipline: Int = 0,
    var correctStreak: Int = 0,
    var perfectStreak: Int = 0,
    var errorStreak: Int = 0,
    var resetCount: Int = 0,
    var pendingLevelRewards: Int = 0,
    var penaltyZoneActive: Boolean = false,
    var penaltyZoneReason: String = "",
    var titleUnlocked: String = "",
    var phase2Accepted: Boolean = false,
    var calorieOffsetPerDay: Int = 0,      // +200 adjustment after Sunday weigh-in if low gain
    var holdWeekLevel: Int? = null,        // hold kcal week if gained > 0.7 kg
    var persistedCalorieFloor: Int = 2000, // never drops on reset
    var persistedWorkoutSets: Int = 2,     // 2 week 1, 3 week 2-3; kept on reset
    var lastRoutineMaxRepsHit: MutableMap<String, Boolean> = mutableMapOf(), // "A" -> true
    var noGainWeeksConsecutive: Int = 0,
    var consecutiveSickDays: Int = 0,
    var noCalorieCountingMode: Boolean = false, // stress safeguard mục 12.5
    var onboardingCompleted: Boolean = false,
    var inventory: MutableMap<String, Int> = mutableMapOf(
        ItemType.HOAN.id to 2,
        ItemType.GOI_Y.id to 0,
        ItemType.CHO_DOI.id to 0,
        ItemType.THU_THACH.id to 0,
        ItemType.MIEN_PHAT.id to 0
    ),
    var penalties: MutableList<ActivePenalty> = mutableListOf(),
    var deferredTasks: MutableList<DeferredTask> = mutableListOf(),
    var weightHistory: MutableList<WeightEntry> = mutableListOf(
        WeightEntry("2026-11-03", 37.0, 0.0)
    ),
    var familiarFoods: MutableList<FamiliarFood> = mutableListOf(),
    var dailyRecords: MutableMap<String, DailyRecord> = mutableMapOf(),
    var logs: MutableList<String> = mutableListOf(),
    var leaderboard: LeaderboardState = LeaderboardState(),
    var weeklyRankSnapshot: MutableMap<String, Int> = mutableMapOf(), // weekStartIso -> your rank
    var usedPhotoHashes: MutableSet<String> = mutableSetOf(),
    var lastPendingResetPromptDate: String? = null
) {
    fun getItemCount(type: ItemType): Int = inventory[type.id] ?: 0
    fun addItem(type: ItemType, delta: Int) {
        val next = ((inventory[type.id] ?: 0) + delta).coerceAtLeast(0)
        inventory[type.id] = next
    }

    val currentWeightKg: Double get() = weightHistory.lastOrNull()?.kg ?: 37.0

    fun toJson(): JSONObject = JSONObject().apply {
        put("cycleNumber", cycleNumber)
        put("cycleStartDateIso", cycleStartDateIso)
        put("xp", xp)
        put("strength", strength)
        put("intelligence", intelligence)
        put("discipline", discipline)
        put("correctStreak", correctStreak)
        put("perfectStreak", perfectStreak)
        put("errorStreak", errorStreak)
        put("resetCount", resetCount)
        put("pendingLevelRewards", pendingLevelRewards)
        put("penaltyZoneActive", penaltyZoneActive)
        put("penaltyZoneReason", penaltyZoneReason)
        put("titleUnlocked", titleUnlocked)
        put("phase2Accepted", phase2Accepted)
        put("calorieOffsetPerDay", calorieOffsetPerDay)
        if (holdWeekLevel != null) put("holdWeekLevel", holdWeekLevel)
        put("persistedCalorieFloor", persistedCalorieFloor)
        put("persistedWorkoutSets", persistedWorkoutSets)
        val lrObj = JSONObject()
        lastRoutineMaxRepsHit.forEach { (k, v) -> lrObj.put(k, v) }
        put("lastRoutineMaxRepsHit", lrObj)
        put("noGainWeeksConsecutive", noGainWeeksConsecutive)
        put("consecutiveSickDays", consecutiveSickDays)
        put("noCalorieCountingMode", noCalorieCountingMode)
        put("onboardingCompleted", onboardingCompleted)
        val invObj = JSONObject()
        inventory.forEach { (k, v) -> invObj.put(k, v) }
        put("inventory", invObj)
        val penArr = JSONArray()
        penalties.forEach { penArr.put(it.toJson()) }
        put("penalties", penArr)
        val defArr = JSONArray()
        deferredTasks.forEach { defArr.put(it.toJson()) }
        put("deferredTasks", defArr)
        val wArr = JSONArray()
        weightHistory.forEach { wArr.put(it.toJson()) }
        put("weightHistory", wArr)
        val fArr = JSONArray()
        familiarFoods.forEach { fArr.put(it.toJson()) }
        put("familiarFoods", fArr)
        val dObj = JSONObject()
        dailyRecords.forEach { (k, v) -> dObj.put(k, v.toJson()) }
        put("dailyRecords", dObj)
        put("logs", JSONArray(logs))
        put("leaderboard", leaderboard.toJson())
        val wrObj = JSONObject()
        weeklyRankSnapshot.forEach { (k, v) -> wrObj.put(k, v) }
        put("weeklyRankSnapshot", wrObj)
        put("usedPhotoHashes", JSONArray(usedPhotoHashes.toList()))
    }

    companion object {
        fun fromJson(o: JSONObject): SystemState {
            val inv = mutableMapOf<String, Int>()
            ItemType.values().forEach { inv[it.id] = 0 }
            o.optJSONObject("inventory")?.let { io ->
                io.keys().forEach { k -> inv[k] = io.getInt(k) }
            }
            val pens = mutableListOf<ActivePenalty>()
            o.optJSONArray("penalties")?.let { pa ->
                for (i in 0 until pa.length()) pens.add(ActivePenalty.fromJson(pa.getJSONObject(i)))
            }
            val defs = mutableListOf<DeferredTask>()
            o.optJSONArray("deferredTasks")?.let { da ->
                for (i in 0 until da.length()) defs.add(DeferredTask.fromJson(da.getJSONObject(i)))
            }
            val weights = mutableListOf<WeightEntry>()
            o.optJSONArray("weightHistory")?.let { wa ->
                for (i in 0 until wa.length()) weights.add(WeightEntry.fromJson(wa.getJSONObject(i)))
            }
            if (weights.isEmpty()) weights.add(WeightEntry("2026-11-03", 37.0, 0.0))
            val foods = mutableListOf<FamiliarFood>()
            o.optJSONArray("familiarFoods")?.let { fa ->
                for (i in 0 until fa.length()) foods.add(FamiliarFood.fromJson(fa.getJSONObject(i)))
            }
            val records = mutableMapOf<String, DailyRecord>()
            o.optJSONObject("dailyRecords")?.let { ro ->
                ro.keys().forEach { k -> records[k] = DailyRecord.fromJson(ro.getJSONObject(k)) }
            }
            val logs = mutableListOf<String>()
            o.optJSONArray("logs")?.let { la ->
                for (i in 0 until la.length()) logs.add(la.getString(i))
            }
            val lrMap = mutableMapOf<String, Boolean>()
            o.optJSONObject("lastRoutineMaxRepsHit")?.let { lro ->
                lro.keys().forEach { k -> lrMap[k] = lro.getBoolean(k) }
            }
            val wrMap = mutableMapOf<String, Int>()
            o.optJSONObject("weeklyRankSnapshot")?.let { wro ->
                wro.keys().forEach { k -> wrMap[k] = wro.getInt(k) }
            }
            val hashes = mutableSetOf<String>()
            o.optJSONArray("usedPhotoHashes")?.let { ha ->
                for (i in 0 until ha.length()) hashes.add(ha.getString(i))
            }
            return SystemState(
                cycleNumber = o.optInt("cycleNumber", 2),
                cycleStartDateIso = o.optString("cycleStartDateIso", "2026-11-28"),
                xp = o.optInt("xp", 0),
                strength = o.optInt("strength", 0),
                intelligence = o.optInt("intelligence", 0),
                discipline = o.optInt("discipline", 0),
                correctStreak = o.optInt("correctStreak", 0),
                perfectStreak = o.optInt("perfectStreak", 0),
                errorStreak = o.optInt("errorStreak", 0),
                resetCount = o.optInt("resetCount", 0),
                pendingLevelRewards = o.optInt("pendingLevelRewards", 0),
                penaltyZoneActive = o.optBoolean("penaltyZoneActive", false),
                penaltyZoneReason = o.optString("penaltyZoneReason", ""),
                titleUnlocked = o.optString("titleUnlocked", ""),
                phase2Accepted = o.optBoolean("phase2Accepted", false),
                calorieOffsetPerDay = o.optInt("calorieOffsetPerDay", 0),
                holdWeekLevel = if (o.has("holdWeekLevel") && !o.isNull("holdWeekLevel")) o.getInt("holdWeekLevel") else null,
                persistedCalorieFloor = o.optInt("persistedCalorieFloor", 2000),
                persistedWorkoutSets = o.optInt("persistedWorkoutSets", 2),
                lastRoutineMaxRepsHit = lrMap,
                noGainWeeksConsecutive = o.optInt("noGainWeeksConsecutive", 0),
                consecutiveSickDays = o.optInt("consecutiveSickDays", 0),
                noCalorieCountingMode = o.optBoolean("noCalorieCountingMode", false),
                onboardingCompleted = o.optBoolean("onboardingCompleted", false),
                inventory = inv,
                penalties = pens,
                deferredTasks = defs,
                weightHistory = weights,
                familiarFoods = foods,
                dailyRecords = records,
                logs = logs,
                leaderboard = o.optJSONObject("leaderboard")?.let { LeaderboardState.fromJson(it) } ?: LeaderboardState(),
                weeklyRankSnapshot = wrMap,
                usedPhotoHashes = hashes
            )
        }
    }
}
