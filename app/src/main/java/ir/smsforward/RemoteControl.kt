package ir.smsforward

import android.content.Context
import java.util.UUID

/**
 * کنترل از راه دور با پیامک (ویژه‌ی اشتراک). قالب: `#رمز فرمان` مثلاً `#1234 STATUS`.
 *
 * امنیت: فقط از شماره‌هایی که خودتان مجاز کرده‌اید؛ رمز ۴ تا ۸ رقمی به‌صورت هش ذخیره می‌شود؛
 * ۵ رمز اشتباه از یک شماره در ساعت ← ۱ ساعت نادیده‌گرفتن. فرمان «ارسال پیامک به شماره‌ی دلخواه» عمداً وجود ندارد
 * تا گوشی تبدیل به ابزار اسپم نشود. پیام فرمان هیچ‌وقت منتقل نمی‌شود (چون رمز دارد).
 */
object RemoteControl {
    private val FORMAT = Regex("^\\s*#\\s*(\\d{4,8})\\s+(\\S+)(?:\\s+(.*))?$", RegexOption.DOT_MATCHES_ALL)
    private val fails = HashMap<String, MutableList<Long>>()
    private const val HOUR = 3_600_000L

    fun pinOk(pin: String): Boolean = Regex("^\\d{4,8}$").matches(pin)

    fun setPin(c: Context, pin: String): Boolean {
        if (!pinOk(pin)) return false
        val a = Adv(c)
        val salt = UUID.randomUUID().toString()
        a.remoteSalt = salt
        a.remotePinHash = PassCrypto.hashPin(pin, salt)
        return true
    }

    fun hasPin(c: Context): Boolean = Adv(c).remotePinHash.isNotEmpty()

    @Synchronized
    private fun locked(sender: String, now: Long): Boolean {
        val l = fails[Forwarder.key(sender)] ?: return false
        l.removeAll { now - it > HOUR }
        return l.size >= 5
    }

    @Synchronized
    private fun fail(sender: String, now: Long) {
        fails.getOrPut(Forwarder.key(sender)) { ArrayList() }.add(now)
    }

    /** true یعنی این پیام «فرمان» بود و دیگر نباید منتقل شود. */
    fun tryHandle(c: Context, sender: String, body: String): Boolean {
        val a = Adv(c)
        val m = FORMAT.find(TextNorm.latinDigits(body)) ?: return false
        val allowed = TextNorm.splitList(a.remoteNumbers)
        if (allowed.none { Forwarder.same(it, sender) }) return false // از شماره‌ی مجاز نیست: پیامک عادی
        val now = System.currentTimeMillis()
        if (locked(sender, now)) return true
        if (a.remotePinHash.isEmpty() || PassCrypto.hashPin(m.groupValues[1], a.remoteSalt) != a.remotePinHash) {
            fail(sender, now)
            Prefs(c).addLog(sender, false, lx("فرمان از راه دور با رمز اشتباه رد شد"))
            return true
        }
        val cmd = TextNorm.fold(m.groupValues[2])
        val arg = m.groupValues[3].trim()
        val reply = execute(c, cmd, arg)
        Prefs(c).addLog(sender, true, lx("فرمان از راه دور اجرا شد: {0}", cmd))
        if (reply.isNotEmpty()) Forwarder.sendText(c, sender, reply, -1, lx("کنترل از راه دور"), "", 0)
        return true
    }

    private fun execute(c: Context, cmd: String, arg: String): String {
        val p = Prefs(c)
        return when (cmd) {
            "ping", "پینگ" -> "pong ✅"
            "status", "وضعیت" -> {
                val rules = p.rules()
                lx("ارسال: ") + (if (p.masterWanted) lx("روشن") else lx("متوقف")) +
                    lx(" | قانون فعال: ") + rules.count { it.enabled } + "/" + rules.size +
                    lx(" | صف: ") + Outbox.pendingCount(c)
            }
            "pause", "توقف", "stop" -> if (p.disableAll()) lx("ارسال خودکار متوقف شد.") else lx("خطا در ذخیره")
            "resume", "ادامه", "start" ->
                if (p.enableWithExisting()) lx("ارسال خودکار دوباره روشن شد.") else lx("قانونی برای روشن‌کردن وجود ندارد.")
            "rules", "قوانین" -> {
                val rules = p.rules()
                if (rules.isEmpty()) lx("قانونی نیست.") else
                    rules.mapIndexed { i, r -> "${i + 1}) " + r.displayName(c, i).take(18) + (if (r.enabled) " ✓" else " ✗") }
                        .joinToString("\n").take(300)
            }
            "on", "روشن", "off", "خاموش" -> {
                val n = arg.toIntOrNull() ?: return lx("شماره‌ی قانون را بنویسید؛ مثلاً: ON 1")
                val rules = p.rules()
                val r = rules.getOrNull(n - 1) ?: return lx("قانون {0} وجود ندارد.", n)
                val on = cmd == "on" || cmd == "روشن"
                if (p.setRuleEnabled(r.id, on)) (if (on) lx("قانون {0} روشن شد.", n) else lx("قانون {0} خاموش شد.", n)) else lx("خطا در ذخیره")
            }
            "help", "راهنما" -> lx("فرمان‌ها: STATUS, PAUSE, RESUME, RULES, ON n, OFF n, PING")
            else -> lx("فرمان ناشناخته. HELP را بفرستید.")
        }
    }
}
