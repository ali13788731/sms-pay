package ir.smsforward

import android.app.Activity
import android.content.Intent
import android.view.Gravity
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import com.google.android.material.checkbox.MaterialCheckBox

/**
 * انتخاب فرستنده‌ی پیامک بدون دسترسی به صندوق پیامک: فرستنده‌هایی که برنامه تا حالا دیده
 * (مثل Digikala یا بانک‌ها) + افزودن دستی نام. نتیجه به صورت فهرست برمی‌گردد.
 */
class SenderPickerActivity : PageActivity() {
    companion object {
        const val EXTRA_SELECTED = "selected"
        const val EXTRA_RESULT = "result"
    }

    override val pageTitle: String get() = lx("انتخاب فرستنده")
    override val rebuildOnResume = false

    private val chosen = LinkedHashMap<String, String>() // key -> name
    private lateinit var manual: EditText

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        intent.getStringArrayListExtra(EXTRA_SELECTED)?.forEach { chosen[Forwarder.key(it)] = it }
        super.onCreate(savedInstanceState)
    }

    override fun build(col: LinearLayout) {
        val u = ui
        col.removeAllViews()
        col.addView(u.body(lx("پیامک‌های بانک‌ها و فروشگاه‌ها (مثل Digikala) شماره‌ی مخاطب ندارند و نام متنی دارند. نام هر فرستنده بعد از اولین پیامی که می‌رسد اینجا ظاهر می‌شود؛ یا می‌توانید نام را خودتان بنویسید.")))

        col.addView(u.text(lx("افزودن دستی"), 15f, true))
        manual = u.input(lx("مثلاً Digikala یا نام بانک"), "", false, false, false, true)
        col.addView(manual)
        col.addView(u.button(lx("افزودن به فهرست"), false) {
            val raw = manual.text?.toString().orEmpty()
            Forwarder.parseList(raw).forEach { chosen[Forwarder.key(it)] = it; SeenSenders.remember(this@SenderPickerActivity, it) }
            manual.setText("")
            build(col)
        })

        col.addView(u.space(6))
        col.addView(u.text(lx("فرستنده‌های ذخیره‌شده و دیده‌شده"), 15f, true))
        val seen = SeenSenders.all(this)
        val extras = chosen.values.filter { n -> seen.none { Forwarder.same(it.name, n) } }
        if (seen.isEmpty() && extras.isEmpty()) {
            col.addView(u.card {
                addView(u.text(lx("هنوز پیامی ثبت نشده"), 14f, true))
                addView(u.hint(lx("بعد از رسیدن اولین پیامک، نام فرستنده‌اش اینجا می‌آید.")))
            })
        }
        (extras.map { SeenSenders.Item(it, 0, 0L) } + seen).forEach { it ->
            val k = Forwarder.key(it.name)
            lateinit var cb: MaterialCheckBox
            col.addView(u.card {
                val r = u.row()
                cb = MaterialCheckBox(this@SenderPickerActivity).apply {
                    isChecked = chosen.containsKey(k)
                    setOnCheckedChangeListener { _, on -> if (on) chosen[k] = it.name else chosen.remove(k) }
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
            }.apply { setOnClickListener { cb.toggle() } })
        }

        col.addView(u.button(lx("تأیید")) {
            chosen.values.forEach { SeenSenders.remember(this@SenderPickerActivity, it) }
            val out = ArrayList(chosen.values)
            setResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(EXTRA_RESULT, out))
            finish()
        })
    }
}
