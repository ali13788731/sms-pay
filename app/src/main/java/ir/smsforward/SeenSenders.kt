package ir.smsforward

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * فرستنده‌های پیامک‌های دریافتی (مثل Digikala یا نام بانک) که برنامه هنگام رسیدن پیام دیده است.
 * فقط نام/شماره‌ی فرستنده، تعداد و زمان آخرین پیام نگه داشته می‌شود؛ متن پیام هرگز ذخیره نمی‌شود
 * و به مجوز خواندن صندوق پیامک (READ_SMS) هم نیازی نیست.
 */
object SeenSenders {
    class Item(val name: String, val count: Int, val last: Long)

    private const val KEY = "seen_senders"
    private const val MAX = 150

    @Synchronized
    fun record(c: Context, sender: String) {
        val s = sender.trim()
        if (s.isEmpty()) return
        val list = load(c).toMutableList()
        val k = Forwarder.key(s)
        val i = list.indexOfFirst { Forwarder.key(it.name) == k }
        val now = System.currentTimeMillis()
        if (i >= 0) list[i] = Item(list[i].name, list[i].count + 1, now) else list.add(Item(s, 1, now))
        list.sortByDescending { it.last }
        save(c, list.take(MAX))
    }

    @Synchronized
    fun all(c: Context): List<Item> = load(c).sortedByDescending { it.last }

    @Synchronized
    fun remove(c: Context, name: String) {
        val k = Forwarder.key(name)
        save(c, load(c).filter { Forwarder.key(it.name) != k })
    }

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("seen", Context.MODE_PRIVATE)

    private fun load(c: Context): List<Item> = try {
        val a = JSONArray(sp(c).getString(KEY, "[]"))
        (0 until a.length()).map { val o = a.getJSONObject(it); Item(o.getString("n"), o.optInt("c", 1), o.optLong("t", 0L)) }
    } catch (e: Exception) { emptyList() }

    private fun save(c: Context, list: List<Item>) {
        val a = JSONArray()
        list.forEach { a.put(JSONObject().put("n", it.name).put("c", it.count).put("t", it.last)) }
        sp(c).edit().putString(KEY, a.toString()).apply()
    }
}
