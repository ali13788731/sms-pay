package ir.smsforward

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ContentValues
import android.content.ComponentName
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONObject
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * صف ارسال با تلاش مجدد: اگر اینترنت/آنتن نبود یا سرور پیام‌رسان خطای موقت داد، پیام این‌جا می‌ماند
 * و با فاصله‌های بیشتر دوباره تلاش می‌شود (۱، ۲، ۵، ۱۵، ۳۰ دقیقه، ۱، ۲، ۴ ساعت).
 *
 * حریم خصوصی: متن پیام فقط تا زمان ارسال موفق (یا حداکثر ۲۴ ساعت) و رمزشده با کلید Keystore در گوشی
 * نگه داشته می‌شود و بعد پاک می‌شود. اگر رمزنگاری امن ممکن نباشد، چیزی در صف ذخیره نمی‌شود. هیچ‌چیز به سرور ما نمی‌رود.
 */
object Outbox {
    const val MAX_ATTEMPTS = 8
    const val MAX_SMS_RETRIES = 3
    private const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    private val BACKOFF_MIN = longArrayOf(1, 2, 5, 15, 30, 60, 120, 240)
    private const val JOB_ID = 4501
    private const val SMS_JOB_ID = 4502

    private val inFlight: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    class Item(
        val id: Long, val kind: String, val target: String, val payload: String,
        val attempts: Int, val nextAt: Long, val created: Long, val label: String, val group: Long
    )

    private class Db(c: Context) : SQLiteOpenHelper(c.applicationContext, "outbox.db", null, 3) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE outbox(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, target TEXT NOT NULL, " +
                    "payload TEXT NOT NULL, attempts INTEGER NOT NULL, next_at INTEGER NOT NULL, created INTEGER NOT NULL, label TEXT NOT NULL, grp INTEGER NOT NULL DEFAULT 0, leg INTEGER NOT NULL DEFAULT 0)"
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
            if (o < 2) db.execSQL("ALTER TABLE outbox ADD COLUMN grp INTEGER NOT NULL DEFAULT 0")
            if (o < 3) db.execSQL("ALTER TABLE outbox ADD COLUMN leg INTEGER NOT NULL DEFAULT 0")
        }
    }

    @Volatile private var db: Db? = null
    private fun db(c: Context): Db = db ?: synchronized(this) { db ?: Db(c).also { db = it } }

    // ------------------------------------------------------------------ صف‌کردن

    /** [group]: شناسه‌ی پیامک پشتیبانِ وابسته (۰ = ندارد). خروجی false یعنی در صف قرار نگرفت. */
    fun enqueueChannel(c: Context, channelId: String, m: OutMessage, group: Long = 0, leg: Long = 0): Boolean {
        val o = JSONObject().put("text", m.text).put("sender", m.sender).put("body", m.body).put("sim", m.sim)
            .put("time", m.time).put("rule", m.rule).put("otp", m.otp).put("amt", m.amountRial)
            .put("bal", m.balanceRial).put("kind", m.kind).put("leg", leg)
        return insert(c, "ch", channelId, o.toString(), 0, m.sender + " · " + m.rule, group, leg)
    }

    fun enqueueSms(c: Context, target: String, text: String, subId: Int, label: String, rule: String, attempt: Int, leg: Long = 0) {
        val o = JSONObject().put("text", text).put("sub", subId).put("rule", rule).put("attempt", attempt).put("leg", leg)
        // اولین تلاش مجدد ۱ دقیقه بعد
        if (!insert(c, "sms", target, o.toString(), attempt, label, leg = leg)) Delivery.set(c, leg, Delivery.FAILED)
    }

    private fun insert(c: Context, kind: String, target: String, payload: String, attempts: Int, label: String, group: Long = 0, leg: Long = 0): Boolean {
        val now = System.currentTimeMillis()
        // متن پیام فقط رمزشده در صف می‌ماند؛ اگر رمزنگاری امن ممکن نبود، اصلاً ذخیره نمی‌شود
        val enc = SecureStore.encryptOrNull(payload)
        if (enc == null) {
            Prefs(c).addLog(label, false, lx("ذخیره‌ی امن ممکن نبود؛ پیام در صف تلاش مجدد قرار نگرفت"))
            return false
        }
        val v = ContentValues().apply {
            put("kind", kind); put("target", target); put("payload", enc)
            put("attempts", attempts); put("next_at", now + if (kind == "sms") 60_000L else 0L)
            put("created", now); put("label", label); put("grp", group); put("leg", leg)
        }
        try {
            if (db(c).writableDatabase.insert("outbox", null, v) < 0) return false
        } catch (e: Exception) {
            Prefs(c).addLog(label, false, lx("صف ارسال در دسترس نبود"))
            return false
        }
        schedule(c)
        return true
    }

    private fun legsWhere(c: Context, where: String, args: Array<String>): List<Long> = try {
        db(c).readableDatabase.rawQuery("SELECT leg FROM outbox WHERE $where", args).use {
            val out = ArrayList<Long>()
            while (it.moveToNext()) out.add(it.getLong(0))
            out
        }
    } catch (e: Exception) {
        emptyList()
    }

    /** [leg] صفر = همه */
    fun retryNow(c: Context, leg: Long) {
        try {
            val v = ContentValues().apply { put("next_at", 0L) }
            if (leg > 0) db(c).writableDatabase.update("outbox", v, "leg=?", arrayOf(leg.toString()))
            else db(c).writableDatabase.update("outbox", v, null, null)
        } catch (e: Exception) {
        }
    }

    fun cancel(c: Context, leg: Long) {
        if (leg <= 0) return
        // اگر پیامک پشتیبانی منتظر این کانال است، این کانال برایش «تمام‌شده» حساب می‌شود
        try {
            db(c).readableDatabase.rawQuery("SELECT grp,attempts FROM outbox WHERE leg=?", arrayOf(leg.toString())).use {
                if (it.moveToFirst()) Fallback.channelFailed(c, it.getLong(0), it.getInt(1) == 0, true)
            }
            db(c).writableDatabase.delete("outbox", "leg=?", arrayOf(leg.toString()))
        } catch (e: Exception) {
        }
        Delivery.set(c, leg, Delivery.CANCELLED)
        schedule(c)
    }

    fun removeGroup(c: Context, group: Long) {
        legsWhere(c, "grp=?", arrayOf(group.toString())).forEach {
            Delivery.set(c, it, Delivery.SKIPPED, lx("پیامک رفت و ارسال دیرهنگام خاموش است"))
        }
        try {
            db(c).writableDatabase.delete("outbox", "grp=?", arrayOf(group.toString()))
        } catch (e: Exception) {
        }
    }

    fun pendingCount(c: Context): Int = try {
        db(c).readableDatabase.rawQuery("SELECT COUNT(*) FROM outbox", null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    } catch (e: Exception) {
        0
    }

    fun oldestAgeMs(c: Context): Long = try {
        db(c).readableDatabase.rawQuery("SELECT MIN(created) FROM outbox", null).use {
            if (it.moveToFirst() && !it.isNull(0)) System.currentTimeMillis() - it.getLong(0) else 0L
        }
    } catch (e: Exception) {
        0L
    }

    fun clear(c: Context) {
        legsWhere(c, "1=1", emptyArray()).forEach { Delivery.set(c, it, Delivery.CANCELLED) }
        try {
            db(c).writableDatabase.delete("outbox", null, null)
        } catch (e: Exception) {
        }
        Fallback.clear(c)
    }

    // ------------------------------------------------------------------ ارسال

    /** بدون شبکه، کانال‌ها امتحان نمی‌شوند (تلاش هدر نمی‌رود)؛ پیامک‌ها به اینترنت نیاز ندارند. */
    private fun due(c: Context, now: Long, limit: Int): List<Item> = try {
        db(c).readableDatabase.rawQuery(
            "SELECT id,kind,target,payload,attempts,next_at,created,label,grp FROM outbox WHERE next_at<=? " +
                (if (NetState.connected(c)) "" else "AND kind='sms' ") + "ORDER BY id LIMIT ?",
            arrayOf(now.toString(), limit.toString())
        ).use {
            val out = ArrayList<Item>()
            while (it.moveToNext()) {
                out.add(Item(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getInt(4), it.getLong(5), it.getLong(6), it.getString(7), it.getLong(8)))
            }
            out
        }
    } catch (e: Exception) {
        emptyList()
    }

    /**
     * همین حالا آیتم‌های سررسیدشده را می‌فرستد (حداکثر ۴ تا هم‌زمان) و حداکثر [budgetMs] صبر می‌کند.
     * آنچه تمام نشود در صف می‌ماند و کار پس‌زمینه ادامه می‌دهد. خروجی: تعداد آیتم‌های باقی‌مانده.
     */
    fun drain(c: Context, budgetMs: Long = 9_000L): Int {
        val app = c.applicationContext
        // مهلت ۲۴ ساعته‌ی نگه‌داری متن، حتی وقتی اینترنت قطع است
        val old = arrayOf((System.currentTimeMillis() - MAX_AGE_MS).toString())
        legsWhere(app, "created<?", old).forEach { Delivery.set(app, it, Delivery.FAILED, lx("۲۴ ساعت گذشت")) }
        try { db(app).writableDatabase.delete("outbox", "created<?", old) } catch (e: Exception) { }
        val items = due(app, System.currentTimeMillis(), 40).filter { inFlight.add(it.id) }
        if (items.isNotEmpty()) {
            val pool = Executors.newFixedThreadPool(minOf(4, items.size))
            items.forEach { it0 ->
                pool.execute {
                    try {
                        process(app, it0)
                    } catch (e: Exception) {
                    } finally {
                        inFlight.remove(it0.id)
                    }
                }
            }
            pool.shutdown()
            try {
                pool.awaitTermination(budgetMs, TimeUnit.MILLISECONDS)
            } catch (e: InterruptedException) {
            }
        }
        schedule(app)
        return pendingCount(app)
    }

    private fun process(c: Context, it: Item) {
        val p = Prefs(c)
        val json = try {
            JSONObject(SecureStore.decrypt(it.payload) ?: run { legsWhere(c, "id=?", arrayOf(it.id.toString())).forEach { l -> Delivery.set(c, l, Delivery.FAILED) }
                delete(c, it.id); return })
        } catch (e: Exception) {
            delete(c, it.id); return
        }
        val leg = json.optLong("leg")
        if (it.kind == "sms") {
            delete(c, it.id)
            Forwarder.sendText(
                c, it.target, json.optString("text"), json.optInt("sub", -1), it.label.substringBefore(" · "),
                json.optString("rule"), it.attempts, leg
            )
            return
        }
        val ch = ChannelStore.get(c, it.target)
        if (ch == null || !ch.enabled) {
            delete(c, it.id)
            Fallback.channelFailed(c, it.group, it.attempts == 0, true)
            Delivery.set(c, leg, Delivery.FAILED, lx("کانال حذف یا خاموش است"))
            p.addLog(it.label.substringBefore(" · "), false, lx("کانال حذف یا غیرفعال شده بود؛ پیام ارسال نشد"), leg)
            return
        }
        val m = OutMessage(
            json.optString("text"), json.optString("sender"), json.optString("body"), json.optString("sim"),
            json.optLong("time"), json.optString("rule"), json.optString("otp"), json.optLong("amt"),
            json.optLong("bal"), json.optString("kind")
        )
        Delivery.set(c, leg, Delivery.SENDING)
        val r = ChannelSender.send(ch, m)
        val who = m.sender.ifBlank { "؟" }
        when {
            r.ok -> {
                delete(c, it.id)
                Delivery.set(c, leg, Delivery.SENT)
                p.addLog(who, true, lx("ارسال شد به {0} («{1}») · {2}", ch.type.title, ch.name, m.rule), leg)
                Fallback.delivered(c, it.group, who)
            }
            !r.retryable -> {
                delete(c, it.id)
                Fallback.channelFailed(c, it.group, it.attempts == 0, true)
                Delivery.set(c, leg, Delivery.FAILED, r.error)
                p.addLog(who, false, lx("ارسال به {0} ناموفق: {1}", ch.type.title, r.error), leg)
            }
            else -> {
                val attempts = it.attempts + 1
                val tooOld = System.currentTimeMillis() - it.created > MAX_AGE_MS
                Fallback.channelFailed(c, it.group, it.attempts == 0, attempts >= MAX_ATTEMPTS || tooOld)
                Delivery.set(c, leg, if (attempts >= MAX_ATTEMPTS || tooOld) Delivery.FAILED else Delivery.RETRY, r.error)
                if (attempts >= MAX_ATTEMPTS || tooOld) {
                    delete(c, it.id)
                    p.addLog(who, false, lx("ارسال به {0} پس از چند تلاش انجام نشد: {1}", ch.type.title, r.error), leg)
                } else {
                    val wait = BACKOFF_MIN[(attempts - 1).coerceIn(0, BACKOFF_MIN.size - 1)] * 60_000L
                    val v = ContentValues().apply { put("attempts", attempts); put("next_at", System.currentTimeMillis() + wait) }
                    try {
                        db(c).writableDatabase.update("outbox", v, "id=?", arrayOf(it.id.toString()))
                    } catch (e: Exception) {
                    }
                    if (attempts == 1) p.addLog(who, false, lx("ارسال به {0} نشد ({1}) — خودکار دوباره تلاش می‌شود", ch.type.title, r.error), leg)
                }
            }
        }
    }

    private fun delete(c: Context, id: Long) {
        try {
            db(c).writableDatabase.delete("outbox", "id=?", arrayOf(id.toString()))
        } catch (e: Exception) {
        }
    }

    // ------------------------------------------------------------------ زمان‌بندی

    /** دو کار جدا: کانال‌ها منتظر اینترنت می‌مانند؛ تلاش مجدد پیامک نه (وگرنه در قطعی اینترنت گیر می‌کرد). */
    fun schedule(c: Context) {
        scheduleKind(c, "ch", JOB_ID, true)
        scheduleKind(c, "sms", SMS_JOB_ID, false)
    }

    private fun scheduleKind(c: Context, kind: String, jobId: Int, needsNetwork: Boolean) {
        try {
            val js = c.getSystemService(JobScheduler::class.java) ?: return
            val next = db(c).readableDatabase.rawQuery("SELECT MIN(next_at) FROM outbox WHERE kind=?", arrayOf(kind)).use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else -1L
            }
            if (next < 0) {
                js.cancel(jobId)
                return
            }
            val delay = (next - System.currentTimeMillis()).coerceAtLeast(15_000L)
            val job = JobInfo.Builder(jobId, ComponentName(c, OutboxJobService::class.java))
                .setMinimumLatency(delay)
                .setPersisted(true)
            if (needsNetwork) job.setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
            js.schedule(job.build())
        } catch (e: Exception) {
            // اگر زمان‌بندی نشد، دفعه‌ی بعد که پیامک برسد یا برنامه باز شود دوباره تلاش می‌شود
        }
    }
}

class OutboxJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        Thread {
            try {
                Outbox.drain(app, 25_000L)
                Fallback.tick(app)
            } catch (e: Exception) {
            } finally {
                jobFinished(params, false)
            }
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
