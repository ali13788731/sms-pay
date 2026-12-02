package ir.smsforward

import android.app.Activity
import android.content.Intent
import android.widget.EditText
import android.widget.LinearLayout
import com.google.android.material.checkbox.MaterialCheckBox

/**
 * انتخاب فرستنده‌ی پیامک بدون دسترسی به صندوق پیامک: فرستنده‌هایی که برنامه تا حالا دیده
 * (مثل Digikala یا بانک‌ها) + افزودن دستی نام. بالای صفحه راهنما و جستجو هست و فهرست صفحه‌بندی می‌شود.
 * نتیجه به صورت فهرست برمی‌گردد.
 */
class SenderPickerActivity : PageActivity() {
    companion object {
        const val EXTRA_SELECTED = "selected"
        const val EXTRA_RESULT = "result"
        private const val PAGE = 20
    }

    override val pageTitle: String get() = lx("انتخاب فرستنده")
    override val rebuildOnResume = false

    private val chosen = LinkedHashMap<String, String>() // key -> name
    private lateinit var manual: EditText
    private var query = ""
    private lateinit var pager: Pager<SeenSenders.Item>
    private lateinit var countText: android.widget.TextView
    private var extrasKeys = LinkedHashSet<String>()

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        intent.getStringArrayListExtra(EXTRA_SELECTED)?.forEach { chosen[Forwarder.key(it)] = it }
        super.onCreate(savedInstanceState)
    }

    private fun items(): List<SeenSenders.Item> {
        val seen = SeenSenders.all(this)
        val extras = chosen.values.filter { n -> seen.none { Forwarder.same(it.name, n) } }
        val all = extras.map { SeenSenders.Item(it, 0, 0L) } + seen
        if (query.isBlank()) return all
        val q = query.lowercase()
        return all.filter { it.name.lowercase().contains(q) || it.label.lowercase().contains(q) }
    }

    private fun refreshList() {
        pager.reset(items())
        countText.text = lx("انتخاب‌شده: {0}", Fa.num(chosen.size))
    }

    override fun build(col: LinearLayout) {
        val u = ui
        col.removeAllViews()
        col.addView(SenderGuide.card(u))

        col.addView(u.text(lx("افزودن دستی"), 15f, true))
        manual = u.input(lx("مثلاً Digikala یا نام بانک"), "", false, false, false, true)
        col.addView(manual)
        col.addView(u.button(lx("افزودن به فهرست"), false) {
            val raw = manual.text?.toString().orEmpty()
            Forwarder.parseList(raw).forEach { chosen[Forwarder.key(it)] = it; SeenSenders.remember(this@SenderPickerActivity, it) }
            manual.setText("")
            refreshList()
        })

        col.addView(u.space(6))
        col.addView(u.text(lx("فرستنده‌های ذخیره‌شده و دیده‌شده"), 15f, true))
        col.addView(u.searchBox(lx("جستجوی فرستنده…")) { query = it; refreshList() })
        countText = u.hint("")
        col.addView(countText)
        col.addView(u.space(4))

        pager = Pager(u, col, PAGE) { it -> row(u, it) }
        refreshList()
        if (items().isEmpty()) emptyHint(u, col)

        col.addView(u.button(lx("تأیید")) {
            chosen.values.forEach { SeenSenders.remember(this@SenderPickerActivity, it) }
            val out = ArrayList(chosen.values)
            setResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(EXTRA_RESULT, out))
            finish()
        })
    }

    private fun emptyHint(u: Ui, col: LinearLayout) {
        col.addView(u.card {
            if (query.isBlank()) {
                addView(u.text(lx("هنوز پیامی ثبت نشده"), 14f, true))
                addView(u.hint(lx("بعد از رسیدن اولین پیامک، نام فرستنده‌اش اینجا می‌آید.")))
            } else {
                addView(u.text(lx("موردی پیدا نشد"), 14f, true))
                addView(u.hint(lx("نام را کامل‌تر بنویسید یا با «افزودن دستی» اضافه‌اش کنید.")))
            }
        })
    }

    private fun row(u: Ui, it: SeenSenders.Item): android.view.View {
        val k = Forwarder.key(it.name)
        lateinit var cb: MaterialCheckBox
        return u.card {
            val r = u.row()
            cb = MaterialCheckBox(this@SenderPickerActivity).apply {
                isChecked = chosen.containsKey(k)
                setOnCheckedChangeListener { _, on ->
                    if (on) chosen[k] = it.name else chosen.remove(k)
                    countText.text = lx("انتخاب‌شده: {0}", Fa.num(chosen.size))
                }
            }
            r.addView(cb)
            r.addView(u.weight(u.column().apply {
                addView(u.text(it.label.ifBlank { it.name }, 15f, true))
                when {
                    it.label.isNotBlank() -> addView(u.hint(lx("مخاطب شما: {0} · {1}", it.label, it.name)))
                    it.count > 0 -> addView(u.hint(lx("{0} پیام · آخرین: {1}", Fa.num(it.count), Fa.date(it.last))))
                    else -> addView(u.hint(lx("ذخیره‌شده")))
                }
            }))
            addView(r)
        }.apply { setOnClickListener { cb.toggle() } }
    }
}
