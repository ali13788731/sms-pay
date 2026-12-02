package ir.smsforward

import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * رمزنگاری متن با رمز عبور (AES-256-GCM، کلید از PBKDF2). بدون وابستگی به اندروید.
 *
 * قالب خروجی: `smsfwd1:` + Base64( salt(16) ‖ iv(12) ‖ cipher+tag )
 * کلید = PBKDF2-HMAC-SHA256(رمز، salt، ۱۰۰٬۰۰۰ دور، ۲۵۶ بیت).
 * در اندروید ۷ (API 24/25) که SHA-256 برای PBKDF2 ندارد پیشوند `smsfwd0:` و SHA-1 استفاده می‌شود.
 */
object PassCrypto {
    private const val ITER = 100_000
    private const val P1 = "smsfwd1:"
    private const val P0 = "smsfwd0:"

    private fun derive(pass: String, salt: ByteArray, sha256: Boolean): ByteArray {
        val alg = if (sha256) "PBKDF2WithHmacSHA256" else "PBKDF2WithHmacSHA1"
        return SecretKeyFactory.getInstance(alg)
            .generateSecret(PBEKeySpec(pass.toCharArray(), salt, ITER, 256)).encoded
    }

    fun encrypt(plain: String, pass: String): String {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        var sha256 = true
        val key = try {
            derive(pass, salt, true)
        } catch (e: java.security.GeneralSecurityException) {
            sha256 = false
            derive(pass, salt, false)
        }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"), GCMParameterSpec(128, iv))
        val ct = c.doFinal(plain.toByteArray(Charsets.UTF_8))
        return (if (sha256) P1 else P0) + B64.encode(salt + iv + ct)
    }

    /** null اگر رمز اشتباه باشد یا متن خراب شده باشد */
    fun decrypt(text: String, pass: String): String? {
        val sha256 = when {
            text.startsWith(P1) -> true
            text.startsWith(P0) -> false
            else -> return null
        }
        val raw = B64.decode(text.substring(P1.length)) ?: return null
        if (raw.size < 16 + 12 + 16) return null
        return try {
            val salt = raw.copyOfRange(0, 16)
            val iv = raw.copyOfRange(16, 28)
            val ct = raw.copyOfRange(28, raw.size)
            val c = Cipher.getInstance("AES/GCM/NoPadding")
            c.init(Cipher.DECRYPT_MODE, SecretKeySpec(derive(pass, salt, sha256), "AES"), GCMParameterSpec(128, iv))
            String(c.doFinal(ct), Charsets.UTF_8)
        } catch (e: Exception) {
            null
        }
    }

    fun isEncrypted(text: String): Boolean = text.startsWith(P1) || text.startsWith(P0)

    /** امضای HMAC-SHA256 به‌صورت هگز (برای وب‌هوک) */
    fun hmacHex(key: String, data: ByteArray): String {
        val mac = javax.crypto.Mac.getInstance("HmacSHA256")
        mac.init(SecretKeySpec(key.toByteArray(Charsets.UTF_8), "HmacSHA256"))
        return mac.doFinal(data).joinToString("") { "%02x".format(it) }
    }

    /** هش رمز کنترل از راه دور (SHA-256 با salt) */
    fun hashPin(pin: String, salt: String): String {
        val md = java.security.MessageDigest.getInstance("SHA-256")
        return md.digest("${salt}|${pin}".toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }
    }
}
