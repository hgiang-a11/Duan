package vn.hethong.core

import kotlinx.serialization.Serializable

/** Một hiệu ứng của trang bị: hiệu ứng tốt cộng chỉ số, hiệu ứng xấu trừ chỉ số. */
data class Effect(val name: String, val stats: Stats, val about: String) {
    val good: Boolean get() = stats.strength + stats.wisdom + stats.discipline > 0
}

/**
 * Trang bị cho ô trang bị trong túi: mỗi cấp bậc mở 1 món. Hiệu ứng của món đang mặc chỉ đổi chỉ số hiện trên túi,
 * không đổi XP, hình phạt hay bất kỳ luật nào.
 */
@Serializable
enum class Gear(val label: String, val rank: Rank, val about: String, val effects: List<Effect>) {
    AO_VAI(
        "Áo vải thô", Rank.E, "Áo của người mới lên đường.",
        listOf(
            Effect("Nhẹ người", Stats(2, 1, 1), "Mặc như không, làm gì cũng thoải mái."),
            Effect("Mỏng manh", Stats(strength = -1), "Vải mỏng, gặp gió là lạnh."),
        ),
    ),
    AO_DA(
        "Áo da thuộc", Rank.D, "Bền hơn vải, đủ che gió bụi.",
        listOf(
            Effect("Da dày", Stats(strength = 4), "Đỡ được gió bụi và vết xước."),
            Effect("Gọn gàng", Stats(wisdom = 2, discipline = 2), "Vừa người, không vướng tay lúc làm việc."),
            Effect("Bí hơi", Stats(strength = -1), "Mặc lâu thì nóng."),
        ),
    ),
    GIAP_XICH(
        "Giáp xích", Rank.C, "Hàng nghìn vòng sắt móc vào nhau.",
        listOf(
            Effect("Lưới sắt", Stats(strength = 8), "Nghìn vòng sắt đỡ đòn thay bạn."),
            Effect("Vững dạ", Stats(wisdom = 6, discipline = 5), "Có giáp trên người thì bình tĩnh hơn."),
            Effect("Nặng vai", Stats(strength = -2), "Đi lâu thì mỏi vai."),
            Effect("Loảng xoảng", Stats(wisdom = -1), "Mỗi bước đều kêu, hơi khó tập trung."),
        ),
    ),
    GIAP_SAT(
        "Giáp sắt", Rank.B, "Rèn nguyên tấm, nặng nhưng chắc.",
        listOf(
            Effect("Tấm thép", Stats(strength = 13), "Che kín người, không chỗ hở."),
            Effect("Vững như thành", Stats(wisdom = 10, discipline = 8), "Đứng yên một chỗ, không gì xô ngã."),
            Effect("Nặng nề", Stats(strength = -3), "Mặc vào là chậm hẳn."),
            Effect("Khuất tầm nhìn", Stats(wisdom = -2), "Khe mũ hẹp, chỉ thấy phía trước."),
        ),
    ),
    GIAP_VANG(
        "Giáp vàng", Rank.A, "Chỉ người dẫn đầu mới được mặc.",
        listOf(
            Effect("Hào quang", Stats(strength = 19, wisdom = 13), "Ánh vàng làm ai cũng phải nhìn."),
            Effect("Uy danh", Stats(discipline = 17), "Đứng đầu thì phải làm gương."),
            Effect("Vàng mềm", Stats(strength = -4), "Đẹp nhưng dễ móp."),
            Effect("Tự mãn", Stats(discipline = -4), "Được khen nhiều nên dễ lơ là."),
        ),
    ),
    GIAP_RONG(
        "Giáp vảy rồng", Rank.S, "Món cuối cùng, không gì xuyên nổi.",
        listOf(
            Effect("Vảy rồng", Stats(strength = 31), "Gươm đao chạm vào đều trượt."),
            Effect("Mắt rồng", Stats(wisdom = 20), "Nhìn một lần là nhớ."),
            Effect("Ý chí rồng", Stats(discipline = 26), "Đã quyết là làm tới cùng."),
            Effect("Hơi nóng", Stats(strength = -6), "Vảy còn giữ lửa, mặc lâu thì mệt."),
            Effect("Máu nóng", Stats(discipline = -6), "Dễ nổi giận khi bị chọc."),
        ),
    );

    /** Tổng mọi hiệu ứng, là phần cộng vào chỉ số khi mặc. */
    val bonus: Stats get() = effects.fold(Stats()) { sum, e -> sum + e.stats }
}

/** Các món đã mở, tính theo cấp cao nhất từng đạt. */
val GameState.gears: List<Gear> get() = Rank.ofLevel(topLevel).let { best -> Gear.entries.filter { it.rank <= best } }

/** Hiệu ứng đang có, đều từ món đang mặc. */
val GameState.effects: List<Effect> get() = worn?.effects.orEmpty()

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
