package ir.smsforward

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import java.util.concurrent.atomic.AtomicInteger

/** منطق مشترک: اعتبارسنجی شماره، تشخیص سیم‌کارت و ارسال پیامک. */
object Forwarder {
    private val requestCodes = AtomicInteger((System.currentTimeMillis() and 0x3FFFFFFF).toInt())

    // ------------------------------------------------------------ شماره‌ها

    /** حذف فاصله و علامت‌ها و تبدیل ارقام فارسی/عربی به لاتین؛ فقط + ابتدای شماره حفظ می‌شود. */
    fun normalizeTarget(raw: String): String {
        val sb = StringBuilder()
        for (ch in raw.trim()) {
            when {
                ch == '+' && sb.isEmpty() -> sb.append('+')
                ch in '0'..'9' -> sb.append(ch)
                ch in '۰'..'۹' -> sb.append('0' + (ch - '۰'))
                ch in '٠'..'٩' -> sb.append('0' + (ch - '٠'))
            }
        }
        return sb.toString()
    }

    fun isValidTarget(normalized: String): Boolean =
        Regex("^\\+?[0-9]{3,15}$").matches(normalized)

    private fun digits(s: String): String = normalizeTarget(s).filter { it in '0'..'9' }

    /** رشته فقط شامل رقم و علامت‌های رایج شماره باشد (نه نام فرستنده‌ی متنی مثل DigiKala) */
    fun isNumericLike(s: String): Boolean {
        val t = s.trim()
        if (t.isEmpty() || digits(t).isEmpty()) return false
        return t.all {
            it in '0'..'9' || it in '۰'..'۹' || it in '٠'..'٩' || it in "+-()./ \u00A0\u200C\u200E\u200F"
        }
    }

    /** کلید مقایسه: شماره‌ها با ۱۰ رقم آخر (0098 / +98 / 0 اول یکسان‌اند)، نام‌ها بدون حساسیت به حروف */
    fun key(s: String): String =
        if (isNumericLike(s)) "n:" + digits(s).takeLast(10) else "t:" + s.trim().lowercase()

    /** مقایسه‌ی شماره‌ها یا نام فرستنده‌های متنی */
    fun same(a: String, b: String): Boolean = key(a) == key(b)

    /** شکستن لیست فرستنده‌ها (جداکننده: , ، ; و خط جدید) */
    fun parseList(raw: String): List<String> =
        raw.split(",", "،", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }

    // ------------------------------------------------------------ سیم‌کارت

    fun slotOf(c: Context, subId: Int): Int = try {
        if (subId < 0) -1 else
            c.getSystemService(SubscriptionManager::class.java)
                .getActiveSubscriptionInfo(subId)?.simSlotIndex ?: -1
    } catch (e: Exception) {
        -1
    }

    private fun subOfSlot(c: Context, slot: Int): Int = try {
        c.getSystemService(SubscriptionManager::class.java)
            .getActiveSubscriptionInfoForSimSlotIndex(slot)?.subscriptionId ?: -1
    } catch (e: Exception) {
        -1
    }

    @Suppress("DEPRECATION")
    private fun smsManager(c: Context, subId: Int): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) {
            val base = c.getSystemService(SmsManager::class.java)
            if (subId >= 0) base.createForSubscriptionId(subId) else base
        } else {
            if (subId >= 0) SmsManager.getSmsManagerForSubscriptionId(subId) else SmsManager.getDefault()
        }

    // ------------------------------------------------------------ ارسال

    /**
     * پیام را طبق قالبِ قانون ساخته و به همه‌ی مقصدهای آن قانون می‌فرستد.
     * نتیجه‌ی واقعی ارسال هر مقصد بعداً توسط [SentReceiver] در گزارش ثبت می‌شود.
     * [dedupe]: اگر چند قانون یک پیام یکسان را به یک شماره بفرستند، فقط یک بار ارسال می‌شود.
     * خروجی: تعداد مقصدهایی که ارسال برایشان آغاز شد.
     */
    fun forward(
        c: Context, rule: Rule, ruleName: String, sender: String, body: String,
        subId: Int, slot: Int, test: Boolean = false, dedupe: MutableSet<String>? = null,
        extras: Map<String, String> = emptyMap(), msgId: Long = 0
    ): Int {
        val p = Prefs(c)
        val label = if (test) c.getString(R.string.log_test) else sender
        var started = 0
        val text = try {
            renderText(c, rule, sender, body, slot, extras)
        } catch (e: Exception) {
            p.addLog(label, false, c.getString(R.string.err_render, e.message ?: e.javaClass.simpleName), body = body)
            return 0
        }
        val sendSub = sendSubOf(c, rule, subId)
        // ارسال آزمایشی هم در «وضعیت ارسال» ثبت می‌شود
        val record = if (test && msgId == 0L) Delivery.message(c, label, System.currentTimeMillis(), body, slot) else msgId
        for (target in rule.targets) {
            if (dedupe != null && !dedupe.add(key(target) + "|" + sendSub + "|" + text.hashCode())) continue
            val leg = Delivery.leg(c, record, true, target, ruleName)
            if (sendText(c, target, text, sendSub, label, ruleName, 0, leg)) started++
        }
        return started
    }

    fun sendSubOf(c: Context, rule: Rule, subId: Int): Int = when (rule.sendSim) {
        1 -> subOfSlot(c, 0)
        2 -> subOfSlot(c, 1)
        else -> subId
    }

    /** متن نهایی پیام طبق قالب قانون (برای پیامک و کانال‌ها یکی است). */
    fun renderText(c: Context, rule: Rule, sender: String, body: String, slot: Int, extras: Map<String, String>): String {
        val multi = SimInfo.multi(c)
        // شماره‌ی سیم همیشه نوشته می‌شود (گوشی تک‌سیم: سیم ۱)
        val simLabel = when {
            slot >= 0 -> (slot + 1).toString()
            !multi -> "1"
            else -> c.getString(R.string.sim_unknown)
        }
        // قالب پیش‌فرض بسته به تک‌سیم/دو‌سیم خودش را تطبیق می‌دهد؛ قالب سفارشی (اشتراک) دست‌نخورده می‌ماند
        val tpl = if (Template.isDefault(rule.template)) Template.defaultFor(multi) else rule.template
        return Template.render(tpl, sender, body, simLabel, System.currentTimeMillis(), extras)
    }

    /** متن آماده را به یک شماره می‌فرستد. [attempt]: چندمین تلاش (برای تلاش مجدد خودکار در [SentReceiver]). */
    fun sendText(c: Context, target: String, text: String, sendSub: Int, label: String, ruleName: String, attempt: Int, leg: Long = 0): Boolean {
        val p = Prefs(c)
        return try {
            Delivery.set(c, leg, Delivery.SENDING)
            val sm = smsManager(c, sendSub)
            val parts = sm.divideMessage(text)
            val slot = slotOf(c, sendSub)
            val sim = if (slot >= 0) Fa.num(slot + 1) else lx("پیش‌فرض")
            Delivery.info(c, leg, lx("پیامک به {0} · سیم {1} · {2} بخش", target, sim, Fa.num(parts.size)), text)
            val sentIntents = ArrayList<PendingIntent>(parts.size)
            for (i in parts.indices) sentIntents.add(sentIntent(c, label, target, ruleName, i, parts.size, text, sendSub, attempt, leg))
            sm.sendMultipartTextMessage(target, null, parts, sentIntents, null)
            true
        } catch (e: Exception) {
            Delivery.set(c, leg, Delivery.FAILED, e.message ?: e.javaClass.simpleName)
            p.addLog(
                label, false,
                c.getString(R.string.log_fail_to, e.message ?: e.javaClass.simpleName, target, ruleName), leg, text
            )
            false
        }
    }

    private fun sentIntent(
        c: Context, label: String, target: String, rule: String, part: Int, total: Int,
        text: String, sub: Int, attempt: Int, leg: Long
    ): PendingIntent {
        val i = Intent(c, SentReceiver::class.java)
            .putExtra(SentReceiver.EXTRA_LABEL, label)
            .putExtra(SentReceiver.EXTRA_TARGET, target)
            .putExtra(SentReceiver.EXTRA_RULE, rule)
            .putExtra(SentReceiver.EXTRA_PART, part)
            .putExtra(SentReceiver.EXTRA_TOTAL, total)
            .putExtra(SentReceiver.EXTRA_TEXT, text)
            .putExtra(SentReceiver.EXTRA_SUB, sub)
            .putExtra(SentReceiver.EXTRA_ATTEMPT, attempt)
            .putExtra(SentReceiver.EXTRA_LEG, leg)
        return PendingIntent.getBroadcast(
            c, requestCodes.incrementAndGet(), i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT
        )
    }
}
