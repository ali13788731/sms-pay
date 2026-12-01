package ir.smsforward

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat

/** تنظیمات امکانات پیشرفته (همه ویژه‌ی اشتراک‌اند؛ بدون اشتراک اثری ندارند). */
class Adv(c: Context) {
    private val sp = c.applicationContext.getSharedPreferences("adv", Context.MODE_PRIVATE)

    // ---- فیلتر هوشمند
    var skipPromo: Boolean
        get() = sp.getBoolean("skip_promo", false)
        set(v) = sp.edit().putBoolean("skip_promo", v).apply()
    var flagSuspicious: Boolean
        get() = sp.getBoolean("flag_susp", true)
        set(v) = sp.edit().putBoolean("flag_susp", v).apply()
    /** سقف تعداد پیام در دقیقه (۰ = بدون سقف) */
    var rateLimit: Int
        get() = sp.getInt("rate", 30).coerceIn(0, 500)
        set(v) = sp.edit().putInt("rate", v).apply()

    // ---- مدیریت مالی
    var financeOn: Boolean
        get() = sp.getBoolean("finance", false)
        set(v) = sp.edit().putBoolean("finance", v).apply()

    // ---- کنترل از راه دور با پیامک
    var remoteOn: Boolean
        get() = sp.getBoolean("remote", false)
        set(v) = sp.edit().putBoolean("remote", v).apply()
    var remoteSalt: String
        get() = sp.getString("remote_salt", "") ?: ""
        set(v) = sp.edit().putString("remote_salt", v).apply()
    var remotePinHash: String
        get() = sp.getString("remote_pin", "") ?: ""
        set(v) = sp.edit().putString("remote_pin", v).apply()
    /** شماره‌هایی که اجازه‌ی فرمان دارند (جدا شده با ویرگول) */
    var remoteNumbers: String
        get() = sp.getString("remote_nums", "") ?: ""
        set(v) = sp.edit().putString("remote_nums", v).apply()

    // ---- اعلان برنامه‌ها
    var notifOn: Boolean
        get() = sp.getBoolean("notif", false)
        set(v) = sp.edit().putBoolean("notif", v).apply()
    var notifApps: Set<String>
        get() = sp.getStringSet("notif_apps", emptySet()) ?: emptySet()
        set(v) = sp.edit().putStringSet("notif_apps", HashSet(v)).apply()

    // ---- امنیت
    var appLock: Boolean
        get() = sp.getBoolean("lock", false)
        set(v) = sp.edit().putBoolean("lock", v).apply()

    // ---- سلامت و پایداری
    var healthOn: Boolean
        get() = sp.getBoolean("health", true)
        set(v) = sp.edit().putBoolean("health", v).apply()
    /** اگر این‌قدر ساعت هیچ پیامکی نرسید هشدار بده (۰ = خاموش) */
    var silenceHours: Int
        get() = sp.getInt("silence", 0).coerceIn(0, 240)
        set(v) = sp.edit().putInt("silence", v).apply()
    var simAlert: Boolean
        get() = sp.getBoolean("sim_alert", true)
        set(v) = sp.edit().putBoolean("sim_alert", v).apply()
    var simBaseline: String
        get() = sp.getString("sim_base", "") ?: ""
        set(v) = sp.edit().putString("sim_base", v).apply()
    var lastSmsAt: Long
        get() = sp.getLong("last_sms", 0L)
        set(v) = sp.edit().putLong("last_sms", v).apply()
    var lastAlertAt: Long
        get() = sp.getLong("last_alert", 0L)
        set(v) = sp.edit().putLong("last_alert", v).apply()

    // ---- نسخه‌ی رایگان
    var freeDay: String
        get() = sp.getString("free_day", "") ?: ""
        set(v) = sp.edit().putString("free_day", v).apply()
    var freeCount: Int
        get() = sp.getInt("free_count", 0)
        set(v) = sp.edit().putInt("free_count", v).apply()
    var freeNotifiedDay: String
        get() = sp.getString("free_notified", "") ?: ""
        set(v) = sp.edit().putString("free_notified", v).apply()

    // ---- صفحه‌ی بررسی اشتراک
    /** آخرین باری که صفحه‌ی بررسی/پیشنهاد اشتراک نشان داده شد (ساعت دیواری) */
    var gateShownAt: Long
        get() = sp.getLong("gate_shown", 0L)
        set(v) = sp.edit().putLong("gate_shown", v).apply()
}

/**
 * محدودیت سخت نسخه‌ی رایگان.
 * - [HARD_LOCK] = true: بدون اشتراک هیچ پیامکی منتقل نمی‌شود (برنامه فقط تا خرید اشتراک «ویترین» است).
 * - false: نسخه‌ی رایگان با سقف روزانه‌ی [DAILY_LIMIT] پیام کار می‌کند.
 */
object FreeTier {
    const val HARD_LOCK = false
    const val DAILY_LIMIT = 5

    private fun today(): String = Template.date(System.currentTimeMillis())

    @Synchronized
    fun used(c: Context): Int {
        val a = Adv(c)
        return if (a.freeDay == today()) a.freeCount else 0
    }

    fun remaining(c: Context): Int = (DAILY_LIMIT - used(c)).coerceAtLeast(0)

    /** یک پیام را از سهمیه‌ی امروز کم می‌کند؛ false یعنی سهمیه تمام شده است. */
    @Synchronized
    fun tryConsume(c: Context): Boolean {
        val a = Adv(c)
        val day = today()
        if (a.freeDay != day) {
            a.freeDay = day
            a.freeCount = 0
        }
        if (a.freeCount >= DAILY_LIMIT) return false
        a.freeCount = a.freeCount + 1
        return true
    }

    /** یک بار در روز اعلان «سهمیه تمام شد» */
    fun notifyExhaustedOnce(c: Context) {
        val a = Adv(c)
        val day = today()
        if (a.freeNotifiedDay == day) return
        a.freeNotifiedDay = day
        AdvNotifier.notify(
            c, 9101, lx("سهمیه‌ی امروز تمام شد"),
            lx("نسخه‌ی رایگان روزی {0} پیام را منتقل می‌کند. پیامک‌های بعدی منتقل نمی‌شوند. با اشتراک همه‌چیز نامحدود است.", Fa.num(DAILY_LIMIT))
        )
    }
}

/** اعلان‌های هشدار برنامه (سلامت، سهمیه، سیم‌کارت…). */
object AdvNotifier {
    private const val CH = "adv_alerts"

    fun ensureChannel(c: Context) {
        if (Build.VERSION.SDK_INT < 26) return
        val nm = c.getSystemService(NotificationManager::class.java) ?: return
        if (nm.getNotificationChannel(CH) == null) {
            nm.createNotificationChannel(NotificationChannel(CH, lx("هشدارهای برنامه"), NotificationManager.IMPORTANCE_DEFAULT))
        }
    }

    fun notify(c: Context, id: Int, title: String, text: String) {
        try {
            if (Build.VERSION.SDK_INT >= 33 &&
                c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) return
            ensureChannel(c)
            val launch = c.packageManager.getLaunchIntentForPackage(c.packageName)
            val pi = launch?.let {
                PendingIntent.getActivity(c, id, it, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            }
            val n = NotificationCompat.Builder(c, CH)
                .setSmallIcon(R.drawable.ic_stat_notify)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                .setAutoCancel(true)
                .setContentIntent(pi)
                .build()
            c.getSystemService(NotificationManager::class.java)?.notify(id, n)
        } catch (e: Exception) {
            // اعلان هشدار نباید برنامه را خراب کند
        }
    }
}
