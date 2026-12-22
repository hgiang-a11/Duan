package vn.hethong.app

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonPrimitive
import vn.hethong.core.Account
import vn.hethong.core.AccountStore

/**
 * Hộp cất một bí mật (khóa Claude, vé đăng nhập). Chữ được mã hóa bằng khóa nằm trong kho khóa của Android,
 * file để ở vùng không bao giờ được sao lưu, nên chép file sang máy khác cũng không mở được.
 */
class Safe(context: Context, private val name: String) {
    private val file = File(context.noBackupFilesDir, name)

    private fun lock(): SecretKey {
        val store = KeyStore.getInstance(STORE).apply { load(null) }
        (store.getKey(name, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, STORE).apply {
            init(
                KeyGenParameterSpec.Builder(name, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).setKeySize(256).build(),
            )
        }.generateKey()
    }

    /** Không có hoặc không giải mã được thì trả null. */
    fun read(): String? = runCatching {
        val all = file.takeIf { it.exists() }?.readBytes() ?: return null
        val cipher = Cipher.getInstance(WAY).apply { init(Cipher.DECRYPT_MODE, lock(), GCMParameterSpec(128, all, 1, all[0].toInt())) }
        cipher.doFinal(all, 1 + all[0], all.size - 1 - all[0]).toString(Charsets.UTF_8)
    }.getOrNull()

    /** Trả về false nếu kho khóa của máy bị hỏng, không cất được. */
    fun write(text: String): Boolean = runCatching {
        val cipher = Cipher.getInstance(WAY).apply { init(Cipher.ENCRYPT_MODE, lock()) }
        file.writeBytes(byteArrayOf(cipher.iv.size.toByte()) + cipher.iv + cipher.doFinal(text.toByteArray()))
    }.isSuccess

    fun clear() {
        file.delete()
    }

    private companion object {
        const val STORE = "AndroidKeyStore"
        const val WAY = "AES/GCM/NoPadding"
    }
}

/** Tài khoản đang đăng nhập, cất trong hộp khóa. */
class SafeAccounts(private val safe: Safe) : AccountStore {
    override fun load(): Account? = runCatching {
        val (login, name, ticket) = Json.parseToJsonElement(safe.read() ?: return null).jsonArray.map { it.jsonPrimitive.content }
        Account(login, name, ticket)
    }.getOrNull()

    override fun save(account: Account?) {
        if (account == null) safe.clear() else safe.write(buildJsonArray { add(account.login); add(account.name); add(account.ticket) }.toString())
    }
}
