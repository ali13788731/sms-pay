package ir.smsforward

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import java.security.MessageDigest

/**
 * ضد دستکاری: اگر امضای APK با امضای انتشار شما (CERT_SHA256 در build.gradle.kts / keystore.properties)
 * فرق کند، یعنی برنامه بازبسته‌بندی یا «کرک» شده است و امکانات اشتراک غیرفعال می‌ماند.
 * اگر CERT_SHA256 خالی باشد (نسخه‌ی توسعه) بررسی انجام نمی‌شود.
 */
object Integrity {
    @Volatile private var cached: Boolean? = null

    fun ok(c: Context): Boolean {
        cached?.let { return it }
        val r = try {
            compute(c)
        } catch (e: Exception) {
            true // خطای خواندن امضا نباید کاربر درست‌کار را قفل کند
        }
        cached = r
        return r
    }

    private fun compute(c: Context): Boolean {
        val expected = BuildConfig.CERT_SHA256.trim().lowercase().replace(":", "")
        if (expected.isEmpty()) return true
        return certHashes(c).any { it == expected }
    }

    /** SHA-256 گواهی‌های امضای برنامه، به هگز کوچک */
    @Suppress("DEPRECATION")
    fun certHashes(c: Context): Set<String> {
        val pm = c.packageManager
        val sigs = if (Build.VERSION.SDK_INT >= 28) {
            val info = pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNING_CERTIFICATES).signingInfo
                ?: return emptySet()
            if (info.hasMultipleSigners()) info.apkContentsSigners else info.signingCertificateHistory
        } else {
            pm.getPackageInfo(c.packageName, PackageManager.GET_SIGNATURES).signatures
        }
        val md = MessageDigest.getInstance("SHA-256")
        return (sigs ?: emptyArray()).map { s ->
            md.reset()
            md.digest(s.toByteArray()).joinToString("") { "%02x".format(it) }
        }.toSet()
    }
}
