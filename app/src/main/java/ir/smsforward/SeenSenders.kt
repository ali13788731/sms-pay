package ir.smsforward

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * دفترچه‌ی محلی فرستنده‌ها و شماره‌ها (فقط روی همین گوشی، بدون هیچ دسترسی اضافه):
 * - فرستنده‌هایی که برنامه هنگام رسیدن پیامک دیده است (مثل Digikala یا نام بانک)
 * - مخاطب‌هایی که با «از مخاطبین» انتخاب کرده‌اید (نام + شماره)
 * - مواردی که دستی نوشته‌اید یا در قانون‌ها استفاده کرده‌اید
 * متن پیامک هرگز ذخیره نمی‌شود. برای پیشنهاد خودکار هنگام تایپ و انتخاب در قانون‌های بعدی به کار می‌رود.
 */
object SeenSenders {
    /** [name] نام/شماره‌ی فرستنده، [label] نام مخاطب (اگر از مخاطبین آمده)، [count] تعداد پیام‌های دیده‌شده */
    class Item(val name: String, val count: Int, val last: Long, val label: String = "")

    private const val KEY = "seen_senders"
    private const val MAX = 300

    /** ثبت پیامک دریافتی */
    @Synchronized
    fun record(c: Context, sender: String) {
        val s = sender.trim()
        if (s.isEmpty()) return
        val list = load(c).toMutableList()
        val i = indexOf(list, s)
        val now = System.currentTimeMillis()
        if (i >= 0) list[i] = Item(list[i].name, list[i].count + 1, now, list[i].label)
        else list.add(Item(s, 1, now))
        save(c, list)
    }

    /** نگه‌داشتن یک مورد برای قانون‌های بعدی (از مخاطبین، دستی یا استفاده‌شده در قانون) */
    @Synchronized
    fun remember(c: Context, value: String, label: String = "") {
        val s = value.trim()
        if (s.isEmpty()) return
        val list = load(c).toMutableList()
        val i = indexOf(list, s)
        if (i >= 0) {
            val old = list[i]
            list[i] = Item(old.name, old.count, old.last, label.ifBlank { old.label })
        } else {
            list.add(Item(s, 0, System.currentTimeMillis(), label.trim()))
        }
        save(c, list)
    }

    @Synchronized
    fun all(c: Context): List<Item> = load(c).sortedByDescending { it.last }

    @Synchronized
    fun remove(c: Context, name: String) {
        val k = Forwarder.key(name)
        save(c, load(c).filter { Forwarder.key(it.name) != k })
    }

    /** مورد برای پیشنهاد خودکار هنگام تایپ؛ [numbersOnly] برای فیلد مقصد (فقط شماره‌ها) */
    fun suggestions(c: Context, numbersOnly: Boolean): List<Sources.Entry> =
        all(c).filter { it.label.isNotBlank() && (!numbersOnly || Forwarder.isNumericLike(it.name)) }.map {
            val kind = if (it.label.isNotBlank()) Sources.Kind.CONTACT else Sources.Kind.SMS
            val sub = when {
                it.label.isNotBlank() -> lx("مخاطب شما: {0} · {1}", it.label, it.name)
                it.count > 0 -> lx("{0} پیام · آخرین: {1}", Fa.num(it.count), Fa.date(it.last))
                else -> lx("ذخیره‌شده")
            }
            val value = if (Forwarder.isNumericLike(it.name)) Forwarder.normalizeTarget(it.name) else it.name
            Sources.Entry(it.label.ifBlank { it.name }, value, sub, kind)
        }

    private fun indexOf(list: List<Item>, s: String): Int {
        val k = Forwarder.key(s)
        return list.indexOfFirst { Forwarder.key(it.name) == k }
    }

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("seen", Context.MODE_PRIVATE)

    private fun load(c: Context): List<Item> = try {
        val a = JSONArray(sp(c).getString(KEY, "[]"))
        (0 until a.length()).map {
            val o = a.getJSONObject(it)
            Item(o.getString("n"), o.optInt("c", 0), o.optLong("t", 0L), o.optString("l", ""))
        }
    } catch (e: Exception) { emptyList() }

    private fun save(c: Context, list: List<Item>) {
        val a = JSONArray()
        list.sortedByDescending { it.last }.take(MAX).forEach {
            a.put(JSONObject().put("n", it.name).put("c", it.count).put("t", it.last).put("l", it.label))
        }
        sp(c).edit().putString(KEY, a.toString()).apply()
    }
}
