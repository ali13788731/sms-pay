package ir.smsforward

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray
import org.json.JSONObject

/**
 * وضعیت هر پیام به تفکیک مقصد (هر شماره و هر کانال یک ردیف).
 * متن پیامک رمزشده (Keystore) نگه داشته می‌شود تا جزئیات قابل نمایش باشد (پیش‌فرض ۶۰ روز؛ ۰ = همیشه).
 */
object Delivery {
    const val QUEUED = 0
    const val SENDING = 1
    const val SENT = 2
    const val FAILED = 3
    const val RETRY = 4
    const val HELD = 5       // پیامک پشتیبان، منتظر نتیجه‌ی اینترنت
    const val SKIPPED = 6    // لازم نشد یا طبق تنظیم فرستاده نشد
    const val CANCELLED = 7

    val PENDING = setOf(QUEUED, SENDING, RETRY, HELD)
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("delivery_ui", Context.MODE_PRIVATE)
    fun keepDays(c: Context) = sp(c).getInt("days", 60)
    fun setKeepDays(c: Context, days: Int) { sp(c).edit().putInt("days", days).apply(); purge(c) }

    class Leg(val id: Long, val sms: Boolean, val title: String, val rule: String, val status: Int, val note: String, val updated: Long)
    class Msg(val id: Long, val sender: String, val time: Long, val legs: List<Leg>)

    private class Db(c: Context) : SQLiteOpenHelper(c.applicationContext, "delivery.db", null, 2) {
        override fun onCreate(db: SQLiteDatabase) {
            db.execSQL("CREATE TABLE msg(id INTEGER PRIMARY KEY AUTOINCREMENT, sender TEXT NOT NULL, time INTEGER NOT NULL)")
            db.execSQL(
                "CREATE TABLE leg(id INTEGER PRIMARY KEY AUTOINCREMENT, msg INTEGER NOT NULL, sms INTEGER NOT NULL, " +
                    "title TEXT NOT NULL, rule TEXT NOT NULL, status INTEGER NOT NULL, note TEXT NOT NULL, updated INTEGER NOT NULL)"
            )
            db.execSQL("CREATE INDEX leg_msg ON leg(msg)")
            onUpgrade(db, 1, 2)
        }

        override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {
            if (o < 2) {
                db.execSQL("ALTER TABLE msg ADD COLUMN body TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE msg ADD COLUMN slot INTEGER NOT NULL DEFAULT -1")
                db.execSQL("ALTER TABLE leg ADD COLUMN how TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE leg ADD COLUMN text TEXT NOT NULL DEFAULT ''")
            }
        }
    }

    @Volatile private var helper: Db? = null
    private fun db(c: Context): SQLiteDatabase =
        (helper ?: synchronized(this) { helper ?: Db(c).also { helper = it } }).writableDatabase

    /** خطای این بخش هیچ‌وقت نباید جلوی ارسال را بگیرد */
    private inline fun <T> safe(fallback: T, f: () -> T): T = try { f() } catch (e: Exception) { fallback }

    fun purge(c: Context) {
        if (keepDays(c) <= 0) return
        safe(Unit) {
            val d = db(c)
            val before = arrayOf((System.currentTimeMillis() - keepDays(c) * 86_400_000L).toString())
            d.delete("leg", "msg IN (SELECT id FROM msg WHERE time<?)", before)
            d.delete("msg", "time<?", before)
        }
    }

    /** 0 همه، 1 منتظر، 2 ناموفق، 3 ارسال‌شده */
    private fun where(filter: Int): String = "id IN (SELECT msg FROM leg" + when (filter) {
        1 -> " WHERE status IN ($QUEUED,$SENDING,$RETRY,$HELD)"
        2 -> " WHERE status=$FAILED"
        3 -> " WHERE status=$SENT"
        else -> ""
    } + ")"

    fun count(c: Context, filter: Int): Int = safe(0) {
        db(c).rawQuery("SELECT COUNT(*) FROM msg WHERE " + where(filter), null).use { if (it.moveToFirst()) it.getInt(0) else 0 }
    }

    fun message(c: Context, sender: String, time: Long, body: String, slot: Int): Long = safe(0L) {
        purge(c)
        db(c).insert("msg", null, ContentValues().apply { put("sender", sender); put("time", time); put("slot", slot)
            put("body", SecureStore.encryptOrNull(body) ?: "")
        })
    }

    fun leg(c: Context, msg: Long, sms: Boolean, title: String, rule: String, status: Int = QUEUED): Long =
        if (msg <= 0) 0L else safe(0L) {
            db(c).insert("leg", null, ContentValues().apply {
                put("msg", msg); put("sms", if (sms) 1 else 0); put("title", title); put("rule", rule)
                put("status", status); put("note", ""); put("updated", System.currentTimeMillis())
            })
        }

    /** روش ارسال و متن ارسال‌شده‌ی یک مقصد */
    fun info(c: Context, leg: Long, how: String, text: String) {
        if (leg <= 0) return
        safe(0) {
            db(c).update("leg", ContentValues().apply {
                put("how", how); put("text", SecureStore.encryptOrNull(text) ?: "")
            }, "id=?", arrayOf(leg.toString()))
        }
    }

    private fun dec(s: String): String = if (s.isEmpty()) "" else safe("") { SecureStore.decrypt(s) ?: "" }

    /** جزئیات کامل یک پیام؛ اگر [leg] داده شود فقط همان مقصد. */
    fun snapshot(c: Context, msg: Long = 0, leg: Long = 0): JSONObject? = safe<JSONObject?>(null) {
        val d = db(c)
        val id = if (leg > 0) d.rawQuery("SELECT msg FROM leg WHERE id=?", arrayOf(leg.toString()))
            .use { if (it.moveToFirst()) it.getLong(0) else 0L } else msg
        val o = JSONObject()
        d.rawQuery("SELECT sender,time,body,slot FROM msg WHERE id=?", arrayOf(id.toString())).use {
            if (it.moveToFirst()) o.put("from", it.getString(0)).put("time", it.getLong(1))
                .put("body", dec(it.getString(2))).put("slot", it.getInt(3))
        }
        if (!o.has("from")) return@safe null
        val legs = JSONArray()
        d.rawQuery(
            "SELECT sms,title,rule,status,note,how,text,updated FROM leg WHERE msg=?" +
                (if (leg > 0) " AND id=$leg" else "") + " ORDER BY sms DESC,id", arrayOf(id.toString())
        ).use {
            while (it.moveToNext()) legs.put(
                JSONObject().put("sms", it.getInt(0) == 1).put("title", it.getString(1)).put("rule", it.getString(2))
                    .put("status", it.getInt(3)).put("note", it.getString(4)).put("how", it.getString(5))
                    .put("text", dec(it.getString(6))).put("updated", it.getLong(7))
            )
        }
        o.put("legs", legs)
    }

    fun set(c: Context, leg: Long, status: Int, note: String = "") {
        if (leg <= 0) return
        // در پیامک چندبخشی، موفقیت یک بخش نباید شکست بخش دیگر را پاک کند
        val guard = if (status == SENT) " AND status NOT IN ($FAILED,$RETRY)" else ""
        safe(0) {
            db(c).update("leg", ContentValues().apply {
                put("status", status); put("note", note); put("updated", System.currentTimeMillis())
            }, "id=?$guard", arrayOf(leg.toString()))
        }
    }

    fun page(c: Context, filter: Int, page: Int, size: Int): List<Msg> = safe(emptyList<Msg>()) {
        val out = ArrayList<Msg>()
        db(c).rawQuery("SELECT id,sender,time FROM msg WHERE ${where(filter)} ORDER BY id DESC LIMIT ? OFFSET ?", arrayOf(size.toString(), (page * size).toString())).use { m ->
            while (m.moveToNext()) {
                val legs = ArrayList<Leg>()
                db(c).rawQuery(
                    "SELECT id,sms,title,rule,status,note,updated FROM leg WHERE msg=? ORDER BY sms DESC,id", arrayOf(m.getString(0))
                ).use {
                    while (it.moveToNext()) legs.add(
                        Leg(it.getLong(0), it.getInt(1) == 1, it.getString(2), it.getString(3), it.getInt(4), it.getString(5), it.getLong(6))
                    )
                }
                if (legs.isNotEmpty()) out.add(Msg(m.getLong(0), m.getString(1), m.getLong(2), legs))
            }
        }
        out
    }

    /** (منتظر، ناموفق) برای کارت صفحه‌ی اصلی */
    fun counts(c: Context): Pair<Int, Int> = safe(0 to 0) {
        db(c).rawQuery(
            "SELECT SUM(status IN ($QUEUED,$RETRY,$HELD) OR (status=$SENDING AND updated>?)), SUM(status=$FAILED) FROM leg",
            arrayOf((System.currentTimeMillis() - 10 * 60_000L).toString())
        ).use { if (it.moveToFirst()) it.getInt(0) to it.getInt(1) else 0 to 0 }
    }

    /** فقط پیام‌های تمام‌شده پاک می‌شوند؛ منتظرها می‌مانند. */
    fun clearFinished(c: Context) {
        safe(Unit) {
            val d = db(c)
            val open = "SELECT msg FROM leg WHERE status IN ($QUEUED,$SENDING,$RETRY,$HELD)"
            d.delete("leg", "msg NOT IN ($open)", null)
            d.delete("msg", "id NOT IN (SELECT msg FROM leg)", null)
        }
    }
}
