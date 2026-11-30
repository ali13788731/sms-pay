package ir.smsforward

import android.app.Notification
import android.content.Context
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * خواندن اعلان برنامه‌هایی که کاربر انتخاب کرده (مثلاً برنامه‌ی بانک) و فرستادن آن‌ها مثل پیامک
 * از مسیر [Pipeline] (ویژه‌ی اشتراک). فقط برنامه‌های انتخاب‌شده خوانده می‌شوند؛ بقیه‌ی اعلان‌ها نادیده گرفته می‌شوند.
 */
class AppNotificationService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            val c = applicationContext
            val a = Adv(c)
            if (!a.notifOn || sbn.packageName == c.packageName || sbn.packageName !in a.notifApps) return
            if (!Premium.isActive(c)) return
            val n = sbn.notification ?: return
            if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
            if (n.flags and Notification.FLAG_ONGOING_EVENT != 0) return
            val ex = n.extras ?: return
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
            val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT) ?: ex.getCharSequence(Notification.EXTRA_TEXT))
                ?.toString().orEmpty()
            if (title.isBlank() && text.isBlank()) return
            val body = when {
                title.isBlank() -> text
                text.isBlank() -> title
                else -> "${title}\n${text}"
            }
            val label = appLabel(c, sbn.packageName)
            Thread {
                try {
                    Pipeline.handle(c, Incoming(1, label, body, -1, -1, System.currentTimeMillis()))
                } catch (e: Exception) {
                }
            }.start()
        } catch (e: Exception) {
            // خواندن اعلان نباید سرویس را بیندازد
        }
    }

    companion object {
        fun appLabel(c: Context, pkg: String): String = try {
            val pm = c.packageManager
            pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
        } catch (e: Exception) {
            pkg
        }

        /** آیا کاربر دسترسی «خواندن اعلان‌ها» را داده است؟ */
        fun isEnabled(c: Context): Boolean =
            androidx.core.app.NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)
    }
}
