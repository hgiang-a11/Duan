package vn.hethong.core

import kotlinx.serialization.Serializable

/**
 * Trang bị cho ô trang bị trong túi: mỗi cấp bậc mở 1 món. Chỉ cộng vào chỉ số hiện trên túi,
 * không đổi XP, thẻ phạt hay bất kỳ luật nào.
 */
@Serializable
enum class Gear(val label: String, val rank: Rank, val bonus: Stats, val about: String) {
    AO_VAI("Áo vải thô", Rank.E, Stats(1, 1, 1), "Áo của người mới lên đường."),
    AO_DA("Áo da thuộc", Rank.D, Stats(3, 2, 2), "Bền hơn vải, đủ che gió bụi."),
    GIAP_XICH("Giáp xích", Rank.C, Stats(6, 5, 5), "Hàng nghìn vòng sắt móc vào nhau."),
    GIAP_SAT("Giáp sắt", Rank.B, Stats(10, 8, 8), "Rèn nguyên tấm, nặng nhưng chắc."),
    GIAP_VANG("Giáp vàng", Rank.A, Stats(15, 13, 13), "Chỉ người dẫn đầu mới được mặc."),
    GIAP_RONG("Giáp vảy rồng", Rank.S, Stats(25, 20, 20), "Món cuối cùng, không gì xuyên nổi."),
}

/** Các món đã mở, tính theo cấp cao nhất từng đạt. */
val GameState.gears: List<Gear> get() = Rank.ofLevel(topLevel).let { best -> Gear.entries.filter { it.rank <= best } }

/** Chỉ số hiện trên túi: chỉ số thật cộng phần của món đang mặc. */
val GameState.shownStats: Stats get() = stats + (worn?.bonus ?: Stats())

/** Mặc một món, hoặc cởi ra khi [gear] là null. */
fun Game.wear(gear: Gear?): Reply {
    if (gear != null && gear !in s.gears) return Reply(Tone.WARN, "Chưa mở ${gear.label}", "Cần lên hạng ${gear.rank.letter}, từ cấp ${gear.rank.fromLevel}.")
    val before = s.worn
    s = s.copy(worn = gear)
    return if (gear != null) Reply(Tone.OK, "Đã mặc ${gear.label}", gear.bonus.gainText)
    else Reply(Tone.INFO, if (before == null) "Chưa mặc món nào" else "Đã cởi ${before.label}")
}
