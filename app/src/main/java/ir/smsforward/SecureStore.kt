package ir.smsforward

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * رمزنگاری داده‌های حساس (توکن ربات‌ها، رمز ایمیل، متن پیام‌های داخل صف) با کلید غیرقابل‌استخراج
 * Android Keystore (AES-256-GCM).
 *
 * اگر Keystore در دسترس نباشد، [encryptOrNull] مقدار null برمی‌گرداند و داده ذخیره **نمی‌شود**.
 * (پیش‌تر در این حالت متن با Base64 ذخیره می‌شد؛ Base64 رمزنگاری نیست و فقط ظاهر متن را عوض می‌کند،
 * پس به‌عنوان جایگزین امنیتی حذف شد.)
 */
object SecureStore {
    private const val ALIAS = "sms_secure_v1"
    @Volatile private var cachedKey: SecretKey? = null

    private fun key(): SecretKey? {
        cachedKey?.let { return it }
        return try {
            val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            val existing = ks.getKey(ALIAS, null) as? SecretKey
            val k = existing ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
                init(
                    KeyGenParameterSpec.Builder(
                        ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
                    )
                        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                        .setKeySize(256)
                        .build()
                )
                generateKey()
            }
            cachedKey = k
            k
        } catch (e: Exception) {
            null
        }
    }

    /** رشته‌ی خالی ← خالی. null یعنی رمزنگاری امن ممکن نشد و نباید چیزی ذخیره شود. */
    fun encryptOrNull(plain: String): String? {
        if (plain.isEmpty()) return ""
        val k = key() ?: return null
        return try {
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.ENCRYPT_MODE, k)
            val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
            "v1:" + B64.encode(c.iv + ct)
        } catch (e: Exception) {
            null
        }
    }

    /** مقدارهای قدیمیِ بدون رمز (پیشوند «p:») ذخیره‌شده در نسخه‌های قبل. */
    fun isLegacyPlain(stored: String): Boolean = stored.startsWith("p:")

    /**
     * null اگر رمزگشایی نشد (مثلاً پاک‌شدن کلید با «پاک‌کردن داده‌ها»).
     * مقدارهای قدیمیِ «p:» فقط برای خواندن و انتقال به ذخیره‌ی رمزشده پذیرفته می‌شوند؛ دیگر چیزی با آن قالب نوشته نمی‌شود.
     */
    fun decrypt(stored: String): String? {
        if (stored.isEmpty()) return ""
        return try {
            when {
                stored.startsWith("p:") -> String(B64.decode(stored.substring(2)) ?: return null, Charsets.UTF_8)
                stored.startsWith("v1:") -> {
                    val raw = B64.decode(stored.substring(3)) ?: return null
                    if (raw.size < 13) return null
                    val c = Cipher.getInstance("AES/GCM/NoPadding")
                    c.init(Cipher.DECRYPT_MODE, key() ?: return null, GCMParameterSpec(128, raw.copyOfRange(0, 12)))
                    String(c.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8)
                }
                else -> null
            }
        } catch (e: Exception) {
            null
        }
    }
}
