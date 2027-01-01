package ir.smsforward

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import org.json.JSONArray

/**
 * گزارش ارسال‌ها در SQLite: سریع، قابل جستجو و صفحه‌بندی‌شده.
 * جزئیات هر مورد (شامل متن پیامک) رمزشده در ستون detail می‌ماند.
 */
class LogDb private constructor(private val app: Context) : SQLiteOpenHelper(app, "log.db", null, 2) {

    class Entry(val id: Long, val time: Long, val sender: String, val ok: Boolean, val note: String, val detail: String)

    /** [status]: 0 همه، 1 موفق، 2 ناموفق. [since]: فقط ردیف‌های جدیدتر از این زمان (0 = همه). */
    class Filter(
        val query: String = "",
        val status: Int = 0,
        val since: Long = 0L,
        val newestFirst: Boolean = true
    )

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE log (id INTEGER PRIMARY KEY AUTOINCREMENT, t INTEGER NOT NULL, " +
                "sender TEXT NOT NULL, ok INTEGER NOT NULL, note TEXT NOT NULL)"
        )
        db.execSQL("CREATE INDEX idx_log_t ON log(t)")
        onUpgrade(db, 1, 2)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) db.execSQL("ALTER TABLE log ADD COLUMN detail TEXT NOT NULL DEFAULT ''")
    }

    private fun sp() = app.getSharedPreferences("log_ui", Context.MODE_PRIVATE)
    /** ۰ = همیشه */
    var keepDays: Int
        get() = sp().getInt("days", 60)
        set(v) { sp().edit().putInt("days", v).apply(); purge() }

    fun purge() {
        if (keepDays <= 0) return
        writableDatabase.delete("log", "t<?", arrayOf((System.currentTimeMillis() - keepDays * 86_400_000L).toString()))
    }

    fun add(sender: String, ok: Boolean, note: String, detail: String = "") {
        val db = writableDatabase
        val v = ContentValues().apply {
            put("t", System.currentTimeMillis())
            put("sender", sender)
            put("ok", if (ok) 1 else 0)
            put("note", note)
            put("detail", detail)
        }
        db.insert("log", null, v)
        purge()
    }

    fun clear() {
        writableDatabase.delete("log", null, null)
    }

    /** تعداد ارسال موفق و ناموفق هر روز در [days] روز گذشته (قدیمی‌ترین اول): جفت‌های (موفق، ناموفق). */
    fun dailyCounts(days: Int): List<Pair<Int, Int>> {
        val cal = java.util.Calendar.getInstance().apply {
            set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0)
            set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0)
            add(java.util.Calendar.DAY_OF_YEAR, -(days - 1))
        }
        val start = cal.timeInMillis
        val ok = IntArray(days)
        val bad = IntArray(days)
        try {
            readableDatabase.rawQuery("SELECT t, ok FROM log WHERE t >= ?", arrayOf(start.toString())).use {
                while (it.moveToNext()) {
                    val c2 = java.util.Calendar.getInstance().apply { timeInMillis = it.getLong(0) }
                    val diff = ((c2.timeInMillis - start) / 86_400_000L).toInt().coerceIn(0, days - 1)
                    if (it.getInt(1) == 1) ok[diff]++ else bad[diff]++
                }
            }
        } catch (e: Exception) {
        }
        return List(days) { ok[it] to bad[it] }
    }

    private fun where(f: Filter): Pair<String, Array<String>> {
        val parts = ArrayList<String>()
        val args = ArrayList<String>()
        val q = Fa.latinDigits(f.query.trim())
        if (q.isNotEmpty()) {
            val like = "%" + q.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%"
            parts.add("(sender LIKE ? ESCAPE '\\' OR note LIKE ? ESCAPE '\\')")
            args.add(like)
            args.add(like)
        }
        if (f.status == 1) parts.add("ok = 1") else if (f.status == 2) parts.add("ok = 0")
        if (f.since > 0L) {
            parts.add("t >= ?")
            args.add(f.since.toString())
        }
        val sql = if (parts.isEmpty()) "" else " WHERE " + parts.joinToString(" AND ")
        return sql to args.toTypedArray()
    }

    fun count(f: Filter): Int {
        val (w, args) = where(f)
        readableDatabase.rawQuery("SELECT COUNT(*) FROM log${w}", args).use {
            return if (it.moveToFirst()) it.getInt(0) else 0
        }
    }

    /** شماره‌ی صفحه از صفر شروع می‌شود. */
    fun page(f: Filter, page: Int, size: Int): List<Entry> {
        val (w, args) = where(f)
        val order = if (f.newestFirst) "DESC" else "ASC"
        val out = ArrayList<Entry>()
        readableDatabase.rawQuery(
            "SELECT id, t, sender, ok, note, detail FROM log${w} ORDER BY t ${order}, id ${order} LIMIT ${size} OFFSET ${page * size}",
            args
        ).use {
            while (it.moveToNext()) {
                out.add(Entry(it.getLong(0), it.getLong(1), it.getString(2), it.getInt(3) == 1, it.getString(4), it.getString(5)))
            }
        }
        return out
    }

    /** (کل، موفق، ناموفق) بدون در نظر گرفتن فیلتر */
    fun totals(): Triple<Int, Int, Int> {
        readableDatabase.rawQuery("SELECT COUNT(*), COALESCE(SUM(ok),0) FROM log", null).use {
            if (!it.moveToFirst()) return Triple(0, 0, 0)
            val all = it.getInt(0)
            val ok = it.getInt(1)
            return Triple(all, ok, all - ok)
        }
    }

    /** گزارش‌های نسخه‌های قبل (SharedPreferences) یک بار به پایگاه‌داده منتقل می‌شود. */
    private fun migrateOld() {
        val sp = app.getSharedPreferences("cfg", Context.MODE_PRIVATE)
        val raw = sp.getString("log2", null) ?: return
        try {
            val arr = JSONArray(raw)
            val db = writableDatabase
            db.beginTransaction()
            try {
                // قدیمی‌ترین اول، تا ترتیب شناسه‌ها درست باشد
                for (i in arr.length() - 1 downTo 0) {
                    val o = arr.getJSONObject(i)
                    val v = ContentValues().apply {
                        put("t", o.getLong("t"))
                        put("sender", o.getString("s"))
                        put("ok", if (o.getBoolean("ok")) 1 else 0)
                        put("note", o.optString("n"))
                    }
                    db.insert("log", null, v)
                }
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        } catch (e: Exception) {
            // گزارش قدیمی خراب بود؛ نادیده گرفته می‌شود
        }
        sp.edit().remove("log2").apply()
    }

    companion object {
        @Volatile private var inst: LogDb? = null

        fun get(c: Context): LogDb = inst ?: synchronized(this) {
            inst ?: LogDb(c.applicationContext).also {
                inst = it
                it.migrateOld()
            }
        }
    }
}
