package ir.smsforward

import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/** قفل برنامه: وقتی برنامه بیش از چند ثانیه در پس‌زمینه بوده، با قفل صفحه‌ی گوشی هویت را می‌پرسد. */
object AppLock {
    private const val GRACE_MS = 30_000L
    @Volatile var leftAt = 0L
    @Volatile var unlockedUntilLeave = false

    fun needed(c: Context): Boolean {
        if (unlockedUntilLeave) return false
        val a = Adv(c)
        if (!a.appLock || !Premium.isActive(c)) return false
        val km = c.getSystemService(KeyguardManager::class.java) ?: return false
        return km.isDeviceSecure
    }

    fun onForeground(c: Context): Boolean {
        if (leftAt != 0L && System.currentTimeMillis() - leftAt > GRACE_MS) unlockedUntilLeave = false
        return needed(c)
    }

    fun onBackground() {
        leftAt = System.currentTimeMillis()
    }
}

class LockActivity : AppCompatActivity() {
    private val launcher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        if (r.resultCode == RESULT_OK) {
            AppLock.unlockedUntilLeave = true
            AppLock.leftAt = 0L
            finish()
        } else finishAffinity()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishAffinity()
        })
        setContentView(View(this).apply { setBackgroundColor(androidx.core.content.ContextCompat.getColor(this@LockActivity, R.color.bg)) })
        askCredential()
    }

    private fun askCredential() {
        val km = getSystemService(KeyguardManager::class.java)
        @Suppress("DEPRECATION")
        val i: Intent? = km?.createConfirmDeviceCredentialIntent(lx("انتقال پیامک"), lx("برای ورود قفل گوشی را وارد کنید"))
        if (i == null) { AppLock.unlockedUntilLeave = true; finish(); return }
        try {
            launcher.launch(i)
        } catch (e: Exception) {
            AppLock.unlockedUntilLeave = true
            finish()
        }
    }
}
