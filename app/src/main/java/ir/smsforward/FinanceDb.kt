package ir.smsforward

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

/**
 * دفتر مالی ساده از پیامک‌های بانکی. فقط مبلغ، نوع، دسته و فرستنده ذخیره می‌شود،
 * نه متن پیامک. (ویژه‌ی اشتراک؛ پیش‌فرض خاموش و فقط روی گوشی.)
 */
class FinanceDb private constructor(c: Context) : SQLiteOpenHelper(c.applicationContext, "finance.db", null, 1) {

    class Tx(val id: Long, val time: Long, val sender: String, val kind: Int, val amountRial: Long, val balanceRial: Long, val category: String) {
        val isDeposit: Boolean get() = kind == 1
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE tx(id INTEGER PRIMARY KEY AUTOINCREMENT, t INTEGER NOT NULL, sender TEXT NOT NULL, kind INTEGER NOT NULL, " +
                "amount INTEGER NOT NULL, balance INTEGER NOT NULL, cat TEXT NOT NULL)"
        )
        db.execSQL("CREATE INDEX tx_t ON tx(t)")
    }

    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    fun add(sender: String, p: SmsParser.Result, time: Long) {
        if (!p.hasAmount || p.kind == SmsParser.Kind.NONE) return
        val v = ContentValues().apply {
            put("t", time); put("sender", sender.take(40)); put("kind", if (p.kind == SmsParser.Kind.DEPOSIT) 1 else 2)
            put("amount", p.amountRial); put("balance", p.balanceRial); put("cat", p.category.ifBlank { "سایر" })
        }
        try {
            writableDatabase.insert("tx", null, v)
        } catch (e: Exception) {
        }
    }

    fun since(fromMs: Long): List<Tx> = try {
        readableDatabase.rawQuery(
            "SELECT id,t,sender,kind,amount,balance,cat FROM tx WHERE t>=? ORDER BY t DESC LIMIT 2000", arrayOf(fromMs.toString())
        ).use {
            val out = ArrayList<Tx>()
            while (it.moveToNext()) out.add(Tx(it.getLong(0), it.getLong(1), it.getString(2), it.getInt(3), it.getLong(4), it.getLong(5), it.getString(6)))
            out
        }
    } catch (e: Exception) {
        emptyList()
    }

    fun clear() {
        try {
            writableDatabase.delete("tx", null, null)
        } catch (e: Exception) {
        }
    }

    companion object {
        @Volatile private var inst: FinanceDb? = null
        fun get(c: Context): FinanceDb = inst ?: synchronized(this) { inst ?: FinanceDb(c).also { inst = it } }
    }
}
