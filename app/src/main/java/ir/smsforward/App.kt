package ir.smsforward

import android.app.Activity
import android.app.Application
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        val p = Prefs(this)
        // زبان: انتخاب کاربر، یا زبان گوشی (فارسی ← راست‌چین؛ هر زبان دیگر ← انگلیسی)
        Loc.apply(this)
        applyTheme(p.themeMode)

        if (p.firstRun == 0L) p.firstRun = System.currentTimeMillis()
        UpdateGate.touch(this)
        // بعد از نصب نسخه‌ی جدید، الزام بروزرسانی ذخیره‌شده پاک می‌شود
        if (p.reqCode != 0 && p.reqCode <= UpdateChecker.installedCode(this)) p.clearRequiredUpdate()
        UpdateNotifier.ensureChannels(this)
        UpdateJobService.schedule(this)
        LicenseNotifier.ensureChannel(this)
        LicenseJobService.schedule(this)
        NewsJobService.schedule(this)
        HealthJobService.schedule(this)
        if (Outbox.pendingCount(this) > 0) Outbox.schedule(this)
        // توکن/رمزهای قدیمیِ بدون رمز (اگر بود) به ذخیره‌ی رمزشده منتقل می‌شوند
        try {
            ChannelStore.migrateLegacy(this)
        } catch (e: Exception) {
        }
        // وضعیت قانون‌ها با وضعیت اشتراک هماهنگ می‌شود (پایان اشتراک ← غیرفعال‌شدن قانون‌های ویژه)
        try {
            Premium.reconcile(this)
        } catch (e: Exception) {
        }

        // تا بروزرسانی اجباری نصب نشده، هیچ صفحه‌ای (جز صفحه‌ی بروزرسانی) باز نمی‌ماند.
        // اشتراک دیگر قفل برنامه نیست: برنامه رایگان است و فقط امکانات ویژه قفل دارند.
        registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: Bundle?) = gate(a)
            private var started = 0
            override fun onActivityStarted(a: Activity) {
                gate(a)
                if (started++ == 0 && a !is LockActivity && a !is SplashActivity && AppLock.onForeground(a)) {
                    a.startActivity(Intent(a, LockActivity::class.java))
                }
            }
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {
                if (--started <= 0) { started = 0; AppLock.onBackground() }
            }
            override fun onActivitySaveInstanceState(a: Activity, s: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    private fun gate(a: Activity) {
        if (a is UpdateActivity || a is SplashActivity || a.isFinishing) return
        UpdateGate.touch(a)
        if (UpdateGate.state(a) != UpdateGate.State.OK) {
            a.startActivity(Intent(a, UpdateActivity::class.java))
            a.finish()
        }
    }

    companion object {
        /** 0=خودکار (مثل گوشی)، 1=روشن، 2=تاریک */
        fun applyTheme(mode: Int) = AppCompatDelegate.setDefaultNightMode(
            when (mode) {
                1 -> AppCompatDelegate.MODE_NIGHT_NO
                2 -> AppCompatDelegate.MODE_NIGHT_YES
                else -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM
            }
        )

        /** آیا طبق انتخاب کاربر الان باید تاریک باشد؟ (برای تشخیص صفحه‌ی کهنه) */
        fun wantsNight(mode: Int): Boolean = when (mode) {
            1 -> false
            2 -> true
            else -> (Resources.getSystem().configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        }
    }
}
