package vn.hethong.app.data

import android.content.Context
import org.json.JSONObject
import vn.hethong.app.engine.LeaderboardEngine
import java.io.File

class SystemRepository(private val context: Context) {

    private val stateFile = File(context.filesDir, "he_thong_state_v2.json")

    @Volatile
    var state: SystemState = load()
        private set

    fun load(): SystemState {
        return try {
            if (!stateFile.exists()) {
                createFreshState().also { saveInternal(it) }
            } else {
                val raw = stateFile.readText(Charsets.UTF_8)
                val s = SystemState.fromJson(JSONObject(raw))
                if (s.familiarFoods.isEmpty()) s.familiarFoods.addAll(ScheduleCatalog.DEFAULT_FAMILIAR_FOODS)
                if (s.leaderboard.bots.size != 8) {
                    s.leaderboard = LeaderboardEngine.createSeason2State(s.leaderboard.season, s.leaderboard.seasonStartDateIso)
                }
                s
            }
        } catch (_: Exception) {
            createFreshState().also { saveInternal(it) }
        }
    }

    fun createFreshState(): SystemState {
        val s = SystemState()
        s.familiarFoods.addAll(ScheduleCatalog.DEFAULT_FAMILIAR_FOODS)
        s.leaderboard = LeaderboardEngine.createSeason2State(2, "2026-11-28")
        return s
    }

    @Synchronized
    fun save() {
        saveInternal(state)
    }

    private fun saveInternal(s: SystemState) {
        val tmp = File(context.filesDir, "he_thong_state_v2.tmp")
        tmp.writeText(s.toJson().toString(), Charsets.UTF_8)
        if (!tmp.renameTo(stateFile)) {
            stateFile.writeText(s.toJson().toString(), Charsets.UTF_8)
            tmp.delete()
        }
    }

    fun exportJson(): String = state.toJson().toString(2)

    @Synchronized
    fun importJson(json: String): Boolean {
        return try {
            val parsed = SystemState.fromJson(JSONObject(json))
            if (parsed.leaderboard.bots.size != 8) {
                parsed.leaderboard = LeaderboardEngine.createSeason2State(parsed.leaderboard.season, parsed.leaderboard.seasonStartDateIso)
            }
            if (parsed.familiarFoods.isEmpty()) {
                parsed.familiarFoods.addAll(ScheduleCatalog.DEFAULT_FAMILIAR_FOODS)
            }
            state = parsed
            saveInternal(state)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun buildMemoryMarkdown(): String {
        val sb = StringBuilder()
        sb.append("# Nhật ký Hệ thống (Mục 13)\n\n")
        state.logs.takeLast(100).forEach { sb.append("- [stated] ").append(it).append('\n') }
        sb.append("\n# Diễn biến Bảng xếp hạng (Mục 7)\n\n")
        state.leaderboard.historyLines.forEach { sb.append("- [stated] ").append(it).append('\n') }
        return sb.toString()
    }
}
