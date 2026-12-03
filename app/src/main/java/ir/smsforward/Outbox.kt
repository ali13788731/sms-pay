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

    private val inFlight: MutableSet<Long> = ConcurrentHashMap.newKeySet()

    class Item(
        val id: Long, val kind: String, val target: String, val payload: String,
        val attempts: Int, val nextAt: Long, val created: Long, val label: String
    )

    private class Db(c: Context) : SQLiteOpenHelper(c.applicationContext, "outbox.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE outbox(id INTEGER PRIMARY KEY AUTOINCREMENT, kind TEXT NOT NULL, target TEXT NOT NULL, " +
                    "payload TEXT NOT NULL, attempts INTEGER NOT NULL, next_at INTEGER NOT NULL, created INTEGER NOT NULL, label TEXT NOT NULL)"
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}
    }

    @Volatile private var db: Db? = null
    private fun db(c: Context): Db = db ?: synchronized(this) { db ?: Db(c).also { db = it } }

    // ------------------------------------------------------------------ صف‌کردن

    fun enqueueChannel(c: Context, channelId: String, m: OutMessage) {
        val o = JSONObject().put("text", m.text).put("sender", m.sender).put("body", m.body).put("sim", m.sim)
            .put("time", m.time).put("rule", m.rule).put("otp", m.otp).put("amt", m.amountRial)
            .put("bal", m.balanceRial).put("kind", m.kind)
        insert(c, "ch", channelId, o.toString(), 0, m.sender + " · " + m.rule)
    }

    fun enqueueSms(c: Context, target: String, text: String, subId: Int, label: String, rule: String, attempt: Int) {
        val o = JSONObject().put("text", text).put("sub", subId).put("rule", rule).put("attempt", attempt)
        // اولین تلاش مجدد ۱ دقیقه بعد
        insert(c, "sms", target, o.toString(), attempt, label)
    }

    private fun insert(c: Context, kind: String, target: String, payload: String, attempts: Int, label: String) {
        val now = System.currentTimeMillis()
        // متن پیام فقط رمزشده در صف می‌ماند؛ اگر رمزنگاری امن ممکن نبود، اصلاً ذخیره نمی‌شود
        val enc = SecureStore.encryptOrNull(payload)
        if (enc == null) {
            Prefs(c).addLog(label, false, lx("ذخیره‌ی امن ممکن نبود؛ پیام در صف تلاش مجدد قرار نگرفت"))
            return
        }
        val v = ContentValues().apply {
            put("kind", kind); put("target", target); put("payload", enc)
            put("attempts", attempts); put("next_at", now + if (kind == "sms") 60_000L else 0L)
            put("created", now); put("label", label)
        }
        try {
            db(c).writableDatabase.insert("outbox", null, v)
        } catch (e: Exception) {
            Prefs(c).addLog(label, false, lx("صف ارسال در دسترس نبود"))
            return
        }
        schedule(c)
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
        try {
            db(c).writableDatabase.delete("outbox", null, null)
        } catch (e: Exception) {
        }
    }

    // ------------------------------------------------------------------ ارسال

    private fun due(c: Context, now: Long, limit: Int): List<Item> = try {
        db(c).readableDatabase.rawQuery(
            "SELECT id,kind,target,payload,attempts,next_at,created,label FROM outbox WHERE next_at<=? ORDER BY id LIMIT ?",
            arrayOf(now.toString(), limit.toString())
        ).use {
            val out = ArrayList<Item>()
            while (it.moveToNext()) {
                out.add(Item(it.getLong(0), it.getString(1), it.getString(2), it.getString(3), it.getInt(4), it.getLong(5), it.getLong(6), it.getString(7)))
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
            JSONObject(SecureStore.decrypt(it.payload) ?: run { delete(c, it.id); return })
        } catch (e: Exception) {
            delete(c, it.id); return
        }
        if (it.kind == "sms") {
            delete(c, it.id)
            Forwarder.sendText(
                c, it.target, json.optString("text"), json.optInt("sub", -1), it.label.substringBefore(" · "),
                json.optString("rule"), it.attempts
            )
            return
        }
        val ch = ChannelStore.get(c, it.target)
        if (ch == null || !ch.enabled) {
            delete(c, it.id)
            p.addLog(it.label.substringBefore(" · "), false, lx("کانال حذف یا غیرفعال شده بود؛ پیام ارسال نشد"))
            return
        }
        val m = OutMessage(
            json.optString("text"), json.optString("sender"), json.optString("body"), json.optString("sim"),
            json.optLong("time"), json.optString("rule"), json.optString("otp"), json.optLong("amt"),
            json.optLong("bal"), json.optString("kind")
        )
        val r = ChannelSender.send(ch, m)
        val who = m.sender.ifBlank { "؟" }
        when {
            r.ok -> {
                delete(c, it.id)
                p.addLog(who, true, lx("ارسال شد به {0} («{1}») · {2}", ch.type.title, ch.name, m.rule))
            }
            !r.retryable -> {
                delete(c, it.id)
                p.addLog(who, false, lx("ارسال به {0} ناموفق: {1}", ch.type.title, r.error))
            }
            else -> {
                val attempts = it.attempts + 1
                val tooOld = System.currentTimeMillis() - it.created > MAX_AGE_MS
                if (attempts >= MAX_ATTEMPTS || tooOld) {
                    delete(c, it.id)
                    p.addLog(who, false, lx("ارسال به {0} پس از چند تلاش انجام نشد: {1}", ch.type.title, r.error))
                } else {
                    val wait = BACKOFF_MIN[(attempts - 1).coerceIn(0, BACKOFF_MIN.size - 1)] * 60_000L
                    val v = ContentValues().apply { put("attempts", attempts); put("next_at", System.currentTimeMillis() + wait) }
                    try {
                        db(c).writableDatabase.update("outbox", v, "id=?", arrayOf(it.id.toString()))
                    } catch (e: Exception) {
                    }
                    if (attempts == 1) p.addLog(who, false, lx("ارسال به {0} نشد ({1}) — خودکار دوباره تلاش می‌شود", ch.type.title, r.error))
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

    /** کار پس‌زمینه را برای نزدیک‌ترین آیتم سررسیدشونده تنظیم می‌کند (فقط وقتی اینترنت هست اجرا می‌شود). */
    fun schedule(c: Context) {
        try {
            val js = c.getSystemService(JobScheduler::class.java) ?: return
            val next = db(c).readableDatabase.rawQuery("SELECT MIN(next_at) FROM outbox", null).use {
                if (it.moveToFirst() && !it.isNull(0)) it.getLong(0) else -1L
            }
            if (next < 0) {
                js.cancel(JOB_ID)
                return
            }
            val delay = (next - System.currentTimeMillis()).coerceAtLeast(15_000L)
            js.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(c, OutboxJobService::class.java))
                    .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                    .setMinimumLatency(delay)
                    .setPersisted(true)
                    .build()
            )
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
            } catch (e: Exception) {
            } finally {
                jobFinished(params, false)
            }
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
