package ir.smsforward

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Handler
import android.os.Looper
import android.provider.Telephony
import androidx.core.content.ContextCompat
import java.util.concurrent.Executors

/**
 * خواندن فهرست پیامک‌های صندوق ورودی برای صفحه‌ی «انتخاب پیامک».
 * فقط در لحظه‌ی نمایش و فقط در حافظه خوانده می‌شود؛ متن پیامک‌ها هیچ‌جا ذخیره یا ارسال نمی‌شود.
 */
object SmsInbox {
    class Msg(val sender: String, val body: String, val date: Long)

    private const val MAX = 400
    private val io = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())

    fun hasPermission(c: Context): Boolean =
        ContextCompat.checkSelfPermission(c, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** بارگذاری در پس‌زمینه؛ [done] روی نخ اصلی صدا زده می‌شود. جدیدترین پیامک‌ها اول‌اند. */
    fun load(c: Context, done: (List<Msg>) -> Unit) {
        val app = c.applicationContext
        if (!hasPermission(app)) { done(emptyList()); return }
        io.execute {
            val out = ArrayList<Msg>()
            try {
                app.contentResolver.query(
                    Telephony.Sms.Inbox.CONTENT_URI,
                    arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
                    null, null, "${Telephony.Sms.DATE} DESC"
                )?.use { cur ->
                    while (cur.moveToNext() && out.size < MAX) {
                        val a = cur.getString(0)?.trim().orEmpty()
                        if (a.isEmpty()) continue
                        out.add(Msg(a, cur.getString(1).orEmpty(), cur.getLong(2)))
                    }
                }
            } catch (e: Exception) {
                // دسترسی یا صندوق در دسترس نیست: فهرست خالی
            }
            main.post { done(out) }
        }
    }
}
