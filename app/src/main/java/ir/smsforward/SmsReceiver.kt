package ir.smsforward

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony

class SmsReceiver : BroadcastReceiver() {

    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return
        val msgs = Telephony.Sms.Intents.getMessagesFromIntent(i)
        if (msgs.isNullOrEmpty()) return
        val app = c.applicationContext
        val sender = msgs[0].originatingAddress ?: ""
        val body = msgs.joinToString("") { it.messageBody ?: "" }
        val subId = i.getIntExtra("subscription", -1)
        // تست: ذخیره‌ی نام فرستنده‌ها هنگام دریافت پیامک غیرفعال شد
        // try { SeenSenders.record(app, sender) } catch (e: Exception) { }
        val pending = goAsync()
        Thread {
            try {
                // اگر مدت زیادی نسخه بررسی نشده، قبل از ارسال یک بار بررسی می‌کنیم
                if (UpdateChecker.isStale(app)) {
                    try {
                        UpdateChecker.check(app)
                    } catch (e: Exception) {
                    }
                }
                var slot = Forwarder.slotOf(app, subId) // از صفر؛ -1 یعنی نامشخص
                if (slot < 0 && !SimInfo.multi(app)) slot = 0 // گوشی تک‌سیم‌کارته: همیشه سیم ۱
                Pipeline.handle(app, Incoming(0, sender, body, subId, slot, System.currentTimeMillis()))
            } catch (e: Exception) {
                // خطای پردازش نباید گیرنده را بیندازد
            } finally {
                pending.finish()
            }
        }.start()
    }
}
