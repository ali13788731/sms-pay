package ir.smsforward

import android.content.Context
import java.util.Calendar

/** یک رویداد ورودی: پیامک (src=0) یا اعلان یک برنامه (src=1). */
class Incoming(
    val src: Int,
    val sender: String,
    val body: String,
    val subId: Int,
    val slot: Int,
    val time: Long = System.currentTimeMillis()
)

/**
 * مسیر مرکزی پردازش پیام: حذف تکراری و سقف نرخ ← تجزیه (کد/مبلغ) ← پیامک تبلیغاتی/مشکوک ←
 * دفتر مالی ← قانون‌ها (به ترتیب اولویت) ← ارسال به شماره‌ها و کانال‌ها.
 * باید روی ترد پس‌زمینه صدا زده شود (ارسال به کانال‌ها شبکه می‌خواهد).
 */
object Pipeline {
    @Volatile private var gate = RecentGate()
    @Volatile private var gateLimit = 30

    private fun gateFor(limit: Int): RecentGate {
        if (limit != gateLimit) {
            synchronized(this) {
                if (limit != gateLimit) {
                    gate = RecentGate(perMinute = limit)
                    gateLimit = limit
                }
            }
        }
        return gate
    }

    fun handle(c: Context, inc: Incoming) {
        val p = Prefs(c)
        val adv = Adv(c)
        Premium.reconcile(c)
        val premium = Premium.isActive(c)
        if (FreeTier.HARD_LOCK && !premium) return
        if (inc.src == 0) adv.lastSmsAt = inc.time

        val parsed = SmsParser.parse(inc.body)
        if (premium && adv.financeOn && inc.src == 0 && parsed.hasAmount) FinanceDb.get(c).add(inc.sender, parsed, inc.time)

        if (!p.enabled) return
        val all = p.rules()
        val runnable = Premium.runnable(c, all)
        if (runnable.isEmpty()) return

        val key = inc.src.toString() + "|" + Forwarder.key(inc.sender) + "|" + inc.body.hashCode()
        when (gateFor(if (premium) adv.rateLimit else 30).check(key, inc.time)) {
            RecentGate.Verdict.DUPLICATE -> return
            RecentGate.Verdict.RATE_LIMITED -> {
                p.addLog(inc.sender, false, lx("سقف تعداد پیام در دقیقه رد شد؛ این پیام منتقل نشد"), body = inc.body)
                return
            }
            RecentGate.Verdict.OK -> {}
        }

        var outBody = inc.body
        if (premium) {
            val v = SpamGuard.assess(inc.sender, inc.body)
            if (adv.skipPromo && v.promo) {
                p.addLog(inc.sender, true, lx("پیامک تبلیغاتی بود و عمداً منتقل نشد"), body = inc.body)
                return
            }
            if (adv.flagSuspicious && v.suspicious) {
                outBody = lx("⚠️ پیامک مشکوک (") + v.reasons.firstOrNull().orEmpty() + ")\n" + inc.body
            }
        }

        val cal = Calendar.getInstance().apply { timeInMillis = inc.time }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val dayIdx = RuleMatcher.dayIndex(cal.get(Calendar.DAY_OF_WEEK))
        val runnableIds = runnable.map { it.id }.toSet()
        val ordered = all.withIndex().filter { it.value.id in runnableIds }
            .sortedWith(compareByDescending<IndexedValue<Rule>> { if (premium) it.value.priority else 0 }.thenBy { it.index })

        val sent = HashSet<String>()
        var consumed = false
        var queued = false
        var record = 0L
        fun msgId(): Long {
            if (record == 0L) record = Delivery.message(c, inc.sender, inc.time, inc.body, inc.slot)
            return record
        }
        val backups = ArrayList<PendingSms>()
        for ((index, rule) in ordered) {
            if (rule.src != inc.src) continue
            if (inc.src == 0) {
                if (rule.recvSim == 1 && inc.slot != 0) continue
                if (rule.recvSim == 2 && inc.slot != 1) continue
            }
            if (!rule.allSenders && rule.senders.none { Forwarder.same(inc.sender, it) }) continue
            if (premium && !RuleMatcher.matches(rule.spec(), inc.body, parsed, nowMin, dayIdx)) continue

            // جلوگیری از حلقه: پیامی که از یکی از مقصدها آمده به همان مقصد برنمی‌گردد
            val targets = rule.targets.filterNot { Forwarder.same(inc.sender, it) }
            val channels = if (premium) rule.channelIds.mapNotNull { ChannelStore.get(c, it) }.filter { it.enabled } else emptyList()
            if (targets.isEmpty() && channels.isEmpty()) continue

            // نسخه‌ی رایگان: سهمیه‌ی روزانه (هر پیام یک بار حساب می‌شود)
            if (!premium && !consumed) {
                if (!FreeTier.tryConsume(c)) {
                    p.addLog(inc.sender, false, lx("سهمیه‌ی روزانه‌ی نسخه‌ی رایگان تمام شده؛ این پیام منتقل نشد"), body = inc.body)
                    FreeTier.notifyExhaustedOnce(c)
                    return
                }
                consumed = true
            }

            val name = rule.displayName(c, index)
            val extras = Template.extras(parsed, name)
            // اولویت اینترنت: پیامک فعلاً نگه داشته می‌شود. اگر کانال فعالی نباشد، مثل همیشه پیامک می‌شود.
            val backup = rule.smsBackup && targets.isNotEmpty() && channels.isNotEmpty()
            if (targets.isNotEmpty() && !backup) {
                Forwarder.forward(
                    c, rule.copy(targets = targets), name, inc.sender, outBody, inc.subId, inc.slot,
                    dedupe = sent, extras = extras, msgId = msgId()
                )
            }
            if (channels.isNotEmpty()) {
                val text = try {
                    Forwarder.renderText(c, rule, inc.sender, outBody, inc.slot, extras)
                } catch (e: Exception) {
                    outBody
                }
                val simLabel = if (inc.slot >= 0) (inc.slot + 1).toString() else "—"
                val msg = OutMessage(
                    text, inc.sender, outBody, simLabel, inc.time, name,
                    parsed.otp, parsed.amountRial, parsed.balanceRial, parsed.kindLabel()
                )
                if (backup) backups.add(PendingSms(rule, name, targets, text, Forwarder.sendSubOf(c, rule, inc.subId), channels, msg))
                else channels.forEach { enqueue(c, msgId(), it, msg, name, 0) }
                queued = true
            }
            if (rule.stopAfter) break
        }
        // بعد از همه‌ی قانون‌ها: شماره‌هایی که همین حالا پیامک گرفته‌اند پشتیبان نمی‌خواهند
        for (b in backups) {
            val left = b.targets.filter { sent.add(Forwarder.key(it) + "|" + b.sendSub + "|" + b.text.hashCode()) }
            val legs = left.map { Delivery.leg(c, msgId(), true, it, b.name, Delivery.HELD) }
            legs.forEachIndexed { i, l -> Delivery.info(c, l, lx("پیامک پشتیبان به {0}", left[i]), b.text) }
            val id = if (left.isEmpty()) 0L
            else Fallback.create(c, b.rule, b.name, inc.sender, left, b.text, b.sendSub, b.channels.size, legs)
            if (id < 0) left.forEachIndexed { i, t -> Forwarder.sendText(c, t, b.text, b.sendSub, inc.sender, b.name, 0, legs[i]) }
            b.channels.forEach {
                if (!enqueue(c, msgId(), it, b.msg, b.name, maxOf(id, 0L))) Fallback.channelFailed(c, id, true, true)
            }
        }
        if (queued) Outbox.drain(c, 8_000L)
        if (backups.isNotEmpty()) Fallback.tick(c)
    }

    private fun enqueue(c: Context, msgId: Long, ch: Channel, m: OutMessage, rule: String, group: Long): Boolean {
        val leg = Delivery.leg(c, msgId, false, ch.name.ifBlank { ch.type.title }, rule)
        Delivery.info(c, leg, lx("اینترنت · {0} «{1}»", ch.type.title, ch.name), m.text)
        val ok = Outbox.enqueueChannel(c, ch.id, m, group, leg)
        if (!ok) Delivery.set(c, leg, Delivery.FAILED, lx("در صف قرار نگرفت"))
        return ok
    }

    private class PendingSms(
        val rule: Rule, val name: String, val targets: List<String>, val text: String,
        val sendSub: Int, val channels: List<Channel>, val msg: OutMessage
    )
}
