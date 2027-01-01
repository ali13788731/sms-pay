package ir.smsforward

import android.Manifest
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.telephony.SubscriptionManager

/**
 * پایش سلامت (هر ۳ ساعت، ویژه‌ی اشتراک): لغو دسترسی‌ها، تعویض سیم‌کارت، سکوت طولانی (پیامکی نرسیده)
 * و پیام‌های مانده در صف. فقط اعلان محلی می‌دهد و خودش هیچ درخواست اینترنتی نمی‌فرستد.
 */
class HealthJobService : JobService() {

    override fun onStartJob(params: JobParameters): Boolean {
        try {
            check(applicationContext)
        } catch (e: Exception) {
        }
        return false
    }

    override fun onStopJob(params: JobParameters): Boolean = false

    companion object {
        private const val JOB_ID = 4601

        fun schedule(c: Context) {
            try {
                val js = c.getSystemService(JobScheduler::class.java) ?: return
                if (js.getPendingJob(JOB_ID) != null) return
                js.schedule(
                    JobInfo.Builder(JOB_ID, ComponentName(c, HealthJobService::class.java))
                        .setPeriodic(3L * 60 * 60 * 1000)
                        .setPersisted(true)
                        .build()
                )
            } catch (e: Exception) {
            }
        }

        private fun granted(c: Context, perm: String) =
            c.checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

        /** شناسه‌ی سیم‌کارت‌های فعال (برای تشخیص تعویض)؛ خالی اگر دسترسی نیست */
        fun simFingerprint(c: Context): String {
            if (!granted(c, Manifest.permission.READ_PHONE_STATE)) return ""
            return try {
                val list = c.getSystemService(SubscriptionManager::class.java)?.activeSubscriptionInfoList.orEmpty()
                list.sortedBy { it.simSlotIndex }.joinToString("|") { "${it.simSlotIndex}:${it.subscriptionId}:${it.carrierName}" }
            } catch (e: Exception) {
                ""
            }
        }

        fun check(c: Context) {
            val adv = Adv(c)
            val p = Prefs(c)
            if (!adv.healthOn || !Premium.isActive(c) || !p.masterWanted) return
            val now = System.currentTimeMillis()

            if (!granted(c, Manifest.permission.RECEIVE_SMS) || !granted(c, Manifest.permission.SEND_SMS)) {
                AdvNotifier.notify(c, 9201, lx("دسترسی پیامک لغو شده"), lx("انتقال پیامک بدون دسترسی دریافت/ارسال پیامک کار نمی‌کند. برنامه را باز کنید و دسترسی‌ها را دوباره بدهید."))
            }

            val fp = simFingerprint(c)
            if (fp.isNotEmpty()) {
                if (adv.simBaseline.isEmpty()) adv.simBaseline = fp
                else if (adv.simBaseline != fp) {
                    adv.simBaseline = fp
                    if (adv.simAlert) AdvNotifier.notify(c, 9202, lx("سیم‌کارت تغییر کرد"), lx("سیم‌کارت‌های گوشی با دفعه‌ی قبل فرق دارد. اگر خودتان عوض نکرده‌اید بررسی کنید و قانون‌ها را چک کنید."))
                }
            }

            val h = adv.silenceHours
            if (h > 0 && adv.lastSmsAt > 0) {
                val limit = h * 3_600_000L
                if (now - adv.lastSmsAt > limit && now - adv.lastAlertAt > limit) {
                    adv.lastAlertAt = now
                    AdvNotifier.notify(c, 9203, lx("مدتی است پیامکی نرسیده"), lx("بیش از {0} ساعت است هیچ پیامکی دریافت نشده. اگر انتظارش را نداشتید، «بهینه‌سازی باتری» و «شروع خودکار» را برای این برنامه بررسی کنید.", Fa.num(h)))
                }
            }

            val pending = Outbox.pendingCount(c)
            if (pending > 0 && Outbox.oldestAgeMs(c) > 2 * 3_600_000L) {
                AdvNotifier.notify(c, 9204, lx("پیام‌هایی در صف مانده"), lx("{0} پیام هنوز به کانال‌ها نرسیده است. اینترنت یا تنظیمات کانال را بررسی کنید.", Fa.num(pending)))
                Outbox.schedule(c)
            }
        }
    }
}
