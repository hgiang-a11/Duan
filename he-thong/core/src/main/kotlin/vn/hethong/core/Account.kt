package vn.hethong.core

/** Người đang đăng nhập. [ticket] là vé máy chủ cấp, cất riêng trong kho khóa của máy, không nằm trong file dữ liệu chơi. */
data class Account(val login: String, val name: String, val ticket: String)

/** Trả lời của máy chủ: được việc, hoặc không và lý do. */
sealed interface Served<out T> {
    data class Yes<T>(val value: T) : Served<T>
    data class No(val why: String) : Served<Nothing>
}

/** Những việc máy chủ tài khoản phải làm. Có mạng chậm nên luôn gọi ở luồng nền. */
interface AccountServer {
    fun signUp(login: String, password: String, name: String): Served<Account>
    fun signIn(login: String, password: String): Served<Account>
    fun signOut(account: Account): Served<Unit>

    /** Gửi điểm của mình lên, nhận điểm mới nhất của bạn bè về. */
    fun sync(account: Account, mine: Friend): Served<List<Friend>>
}

/** Nơi cất tài khoản đang đăng nhập. */
interface AccountStore {
    fun load(): Account?
    fun save(account: Account?)
}

/**
 * Quầy đăng nhập. Bản này chưa có máy chủ nên [open] = false: mọi thao tác trả về câu "đang khóa" và không gọi ra mạng.
 * Khi có máy chủ: viết một [AccountServer] thật, truyền vào đây cùng open = true, phần còn lại giữ nguyên.
 */
class AccountDesk(private val store: AccountStore, private val server: AccountServer? = null, val open: Boolean = false) {
    var account: Account? = if (open) store.load() else null
        private set

    fun signUp(login: String, password: String, name: String): Served<Account> =
        enter(login, password) { signUp(login.trim(), password, name.trim().take(FriendCode.MAX_NAME)) }

    fun signIn(login: String, password: String): Served<Account> = enter(login, password) { signIn(login.trim(), password) }

    private fun enter(login: String, password: String, call: AccountServer.() -> Served<Account>): Served<Account> {
        val server = ready() ?: return LOCKED
        problem(login, password)?.let { return Served.No(it) }
        return server.call().also { if (it is Served.Yes) keep(it.value) }
    }

    /** Đăng xuất trên máy này luôn thành công, kể cả khi mất mạng. */
    fun signOut() {
        val old = account ?: return
        ready()?.signOut(old)
        keep(null)
    }

    /** Đồng bộ điểm: trả về trạng thái đã có điểm mới của bạn bè. */
    fun sync(state: GameState, mine: Friend): Served<GameState> {
        val server = ready() ?: return LOCKED
        val who = account ?: return Served.No("Chưa đăng nhập.")
        return when (val got = server.sync(who, mine)) {
            is Served.Yes -> Served.Yes(state.withFriends(got.value))
            is Served.No -> got
        }
    }

    private fun ready(): AccountServer? = server?.takeIf { open }

    private fun keep(next: Account?) {
        account = next
        store.save(next)
    }

    companion object {
        val LOCKED = Served.No("Đăng nhập đang khóa. Sẽ mở khi có máy chủ.")

        /** Lỗi trong ô nhập, null nếu ổn. */
        fun problem(login: String, password: String): String? = when {
            !Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]{2,}").matches(login.trim()) -> "Email chưa đúng."
            password.length < 8 -> "Mật khẩu cần từ 8 ký tự."
            else -> null
        }
    }
}
