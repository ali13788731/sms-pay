package ir.smsforward

import android.app.AlarmManager
import android.app.PendingIntent
import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar

/** وضعیت شبکه‌ی گوشی */
object NetState {
    private fun caps(c: Context): NetworkCapabilities? = try {
        val cm = c.getSystemService(ConnectivityManager::class.java)
        cm?.getNetworkCapabilities(cm.activeNetwork)
    } catch (e: Exception) {
        null
    }

    fun connected(c: Context): Boolean = caps(c)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

    fun validated(c: Context): Boolean = caps(c)?.let {
        it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    } == true
}

/**
 * پیامک‌های پشتیبانِ منتظر: تا وقتی معلوم شود پیام از اینترنت رسیده یا نه، رمزشده نگه داشته می‌شوند.
 * هر ردیف فقط یک بار «برداشته» می‌شود (حذف اتمی)، پس پیامک دو بار فرستاده نمی‌شود.
 */
object Fallback {
    private const val JOB_ID = 4503

    private class Db(c: Context) : SQLiteOpenHelper(c.applicationContext, "fallback.db", null, 1) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL(
                "CREATE TABLE fb(id INTEGER PRIMARY KEY AUTOINCREMENT, payload TEXT NOT NULL, created INTEGER NOT NULL, " +
                    "total INTEGER NOT NULL, failed INTEGER NOT NULL DEFAULT 0, dead INTEGER NOT NULL DEFAULT 0)"
            )
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}
    }

    @Volatile private var db: Db? = null
    private fun db(c: Context): SQLiteDatabase =
        (db ?: synchronized(this) { db ?: Db(c).also { db = it } }).writableDatabase

    /** یک پیامک پشتیبان ثبت می‌کند؛ ۱- یعنی ذخیره‌ی امن ممکن نبود (باید همان لحظه پیامک شود). */
    fun create(c: Context, rule: Rule, ruleName: String, label: String, targets: List<String>, text: String, sendSub: Int, channels: Int, legs: List<Long>): Long = try {
        val o = JSONObject().put("ruleId", rule.id).put("rule", ruleName).put("label", label)
            .put("targets", JSONArray(targets)).put("text", text).put("sub", sendSub)
            .put("wait", rule.backupWaitMin).put("offlineOnly", rule.backupOfflineOnly)
            .put("legs", JSONArray(legs)).put("late", rule.backupLate).put("cap", rule.backupCap)
        val enc = SecureStore.encryptOrNull(o.toString())
        if (enc == null) -1L else db(c).insert("fb", null, ContentValues().apply {
            put("payload", enc); put("created", System.currentTimeMillis()); put("total", channels)
        })
    } catch (e: Exception) {
        -1L
    }

    private fun claim(c: Context, id: Long): Boolean = try {
        db(c).delete("fb", "id=?", arrayOf(id.toString())) == 1
    } catch (e: Exception) {
        false
    }

    /** پیام به یک کانال رسید: پیامک لازم نیست. */
    fun delivered(c: Context, id: Long, label: String) {
        if (id <= 0) return
        val row = rows(c).firstOrNull { it.id == id } ?: return
        if (claim(c, id)) {
            mark(c, open(row), Delivery.SKIPPED, lx("از اینترنت رسید"))
            Prefs(c).addLog(label, true, lx("از اینترنت رسید؛ پیامک پشتیبان لازم نشد"), open(row)?.optJSONArray("legs")?.optLong(0) ?: 0L)
        }
    }

    private fun open(r: Row): JSONObject? = try {
        SecureStore.decrypt(r.payload)?.let { JSONObject(it) }
    } catch (e: Exception) {
        null
    }

    private fun mark(c: Context, o: JSONObject?, status: Int, note: String) {
        val legs = o?.optJSONArray("legs") ?: return
        for (i in 0 until legs.length()) Delivery.set(c, legs.optLong(i), status, note)
    }

    private fun rowOfLeg(c: Context, leg: Long): Pair<Row, JSONObject>? {
        for (r in rows(c)) {
            val o = open(r) ?: continue
            val legs = o.optJSONArray("legs") ?: continue
            if ((0 until legs.length()).any { legs.optLong(it) == leg }) return r to o
        }
        return null
    }

    /** دکمه‌ی «الان پیامک کن»: همه‌ی شماره‌های همان برنامه‌ی پشتیبان */
    fun sendNow(c: Context, leg: Long) {
        val (r, o) = rowOfLeg(c, leg) ?: return
        if (claim(c, r.id)) send(c, r.id, o, null)
        tick(c)
    }

    fun cancel(c: Context, leg: Long) {
        val (r, o) = rowOfLeg(c, leg) ?: return
        if (claim(c, r.id)) mark(c, o, Delivery.CANCELLED, "")
        tick(c)
    }

    fun channelFailed(c: Context, id: Long, first: Boolean, dead: Boolean) {
        if (id <= 0) return
        try {
            db(c).execSQL(
                "UPDATE fb SET failed=failed+?, dead=dead+? WHERE id=?",
                arrayOf<Any>(if (first) 1 else 0, if (dead) 1 else 0, id)
            )
        } catch (e: Exception) {
        }
    }

    fun clear(c: Context) {
        rows(c).forEach { mark(c, open(it), Delivery.CANCELLED, "") }
        try {
            db(c).delete("fb", null, null)
        } catch (e: Exception) {
        }
        tick(c)
    }

    private class Row(val id: Long, val payload: String, val created: Long, val total: Int, val failed: Int, val dead: Int)

    private fun rows(c: Context): List<Row> = try {
        db(c).rawQuery("SELECT id,payload,created,total,failed,dead FROM fb ORDER BY id", null).use {
            val out = ArrayList<Row>()
            while (it.moveToNext()) out.add(Row(it.getLong(0), it.getString(1), it.getLong(2), it.getInt(3), it.getInt(4), it.getInt(5)))
            out
        }
    } catch (e: Exception) {
        emptyList()
    }

    /** همه‌ی ردیف‌ها را بررسی می‌کند، پیامک‌های سررسیدشده را می‌فرستد و بیدارباش بعدی را تنظیم می‌کند. */
    @Synchronized
    fun tick(c: Context) {
        val app = c.applicationContext
        val p = Prefs(app)
        var next = Long.MAX_VALUE
        for (r in rows(app)) {
            val o = try {
                JSONObject(SecureStore.decrypt(r.payload) ?: run { claim(app, r.id); null } ?: continue)
            } catch (e: Exception) {
                claim(app, r.id); continue
            }
            val label = o.optString("label")
            // کاربر وسط انتظار، ارسال خودکار یا این قانون را خاموش کرده
            val rule = p.rule(o.optString("ruleId"))
            if (!p.enabled || rule == null || !rule.enabled) {
                mark(app, o, Delivery.CANCELLED, lx("قانون یا ارسال خودکار خاموش شد"))
                claim(app, r.id); continue
            }
            val age = (System.currentTimeMillis() - r.created).coerceAtLeast(0)
            val waitMs = o.optInt("wait") * 60_000L
            val offlineOnly = o.optBoolean("offlineOnly")
            val d = FallbackPolicy.decide(
                age, waitMs, offlineOnly, NetState.connected(app), NetState.validated(app), r.total, r.failed, r.dead
            )
            when (d) {
                FallbackPolicy.Decision.WAIT -> next = minOf(next, FallbackPolicy.nextCheckMs(age, waitMs, offlineOnly))
                FallbackPolicy.Decision.DROP -> if (claim(app, r.id)) {
                    mark(app, o, Delivery.SKIPPED, lx("اینترنت وصل است"))
                    p.addLog(label, false, lx("کانال‌ها ناموفق بودند ولی اینترنت وصل است؛ طبق تنظیم قانون پیامک نشد"), o.optJSONArray("legs")?.optLong(0) ?: 0L)
                }
                else -> if (claim(app, r.id)) send(app, r.id, o, d)
            }
        }
        schedule(app, next)
    }

    private fun send(c: Context, id: Long, o: JSONObject, d: FallbackPolicy.Decision?) {
        val p = Prefs(c)
        val label = o.optString("label")
        if (d != null && !takeQuota(c, o.optString("ruleId"), o.optInt("cap"))) {
            mark(c, o, Delivery.SKIPPED, lx("سقف روزانه پر شده"))
            p.addLog(label, false, lx("سقف روزانه‌ی پیامک پشتیبان پر شده؛ پیامک نشد"), o.optJSONArray("legs")?.optLong(0) ?: 0L)
            return
        }
        if (d != null) p.addLog(
            label, true,
            if (d == FallbackPolicy.Decision.SEND_NO_INTERNET) lx("اینترنت قطع است؛ با پیامک پشتیبان فرستاده می‌شود")
            else lx("ارسال اینترنتی ناموفق بود؛ با پیامک پشتیبان فرستاده می‌شود"),
            o.optJSONArray("legs")?.optLong(0) ?: 0L
        )
        // قبل از ارسال: اگر کاربر نمی‌خواهد بعداً هم به کانال برسد، از صف کانال‌ها حذف می‌شود
        if (!o.optBoolean("late", true)) Outbox.removeGroup(c, id)
        val targets = o.optJSONArray("targets") ?: return
        for (i in 0 until targets.length()) {
            Forwarder.sendText(c, targets.getString(i), o.optString("text"), o.optInt("sub", -1), label, o.optString("rule"), 0, o.optJSONArray("legs")?.optLong(i) ?: 0L)
        }
    }

    /** سقف روزانه‌ی هر قانون (۰ = بدون سقف) */
    private fun takeQuota(c: Context, ruleId: String, cap: Int): Boolean {
        if (cap <= 0) return true
        val sp = c.getSharedPreferences("fallback_cap", Context.MODE_PRIVATE)
        val cal = Calendar.getInstance()
        val day = "" + cal.get(Calendar.YEAR) + "-" + cal.get(Calendar.DAY_OF_YEAR)
        val old = sp.getString(ruleId, "").orEmpty().split(":")
        val used = if (old.size == 2 && old[0] == day) old[1].toIntOrNull() ?: 0 else 0
        if (used >= cap) return false
        sp.edit().putString(ruleId, day + ":" + (used + 1)).apply()
        return true
    }

    /** آلارم (برای دقت در حالت خواب گوشی) + کار پایدار (برای بعد از خاموش/روشن شدن). هیچ‌کدام اینترنت نمی‌خواهند. */
    private fun schedule(c: Context, delayMs: Long) {
        try {
            val am = c.getSystemService(AlarmManager::class.java)
            val pi = PendingIntent.getBroadcast(
                c, 0, Intent(c, FallbackReceiver::class.java),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val js = c.getSystemService(JobScheduler::class.java)
            if (delayMs == Long.MAX_VALUE) {
                am?.cancel(pi)
                js?.cancel(JOB_ID)
                return
            }
            val delay = delayMs.coerceAtLeast(5_000L)
            am?.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + delay, pi)
            js?.schedule(
                JobInfo.Builder(JOB_ID, ComponentName(c, FallbackJobService::class.java))
                    .setMinimumLatency(delay)
                    .setPersisted(true)
                    .build()
            )
        } catch (e: Exception) {
        }
    }

    /** اول یک فرصت دیگر به کانال‌ها، بعد تصمیم درباره‌ی پیامک */
    fun run(c: Context, budgetMs: Long) {
        Outbox.drain(c, budgetMs)
        tick(c)
    }
}

class FallbackReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val app = c.applicationContext
        val pending = goAsync()
        Thread {
            try {
                Fallback.run(app, 7_000L)
            } catch (e: Exception) {
            } finally {
                pending.finish()
            }
        }.start()
    }
}

class FallbackJobService : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val app = applicationContext
        Thread {
            try {
                Fallback.run(app, 20_000L)
            } catch (e: Exception) {
            } finally {
                jobFinished(params, false)
            }
        }.start()
        return true
    }

    override fun onStopJob(params: JobParameters): Boolean = false
}
