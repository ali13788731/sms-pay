package ir.smsforward

import android.app.Activity
import android.content.Intent
import android.widget.EditText
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.checkbox.MaterialCheckBox

/**
 * انتخاب پیامک: فهرست پیامک‌های صندوق ورودی (فرستنده + بخشی از متن + تاریخ) نشان داده می‌شود
 * و با تیک‌زدن هر پیامک، فرستنده‌ی آن به قانون اضافه می‌شود (همه‌ی پیامک‌های همان فرستنده تیک می‌خورند).
 * اگر دسترسی خواندن پیامک داده نشود، فرستنده‌هایی که برنامه قبلاً دیده + افزودن دستی نام کار می‌کند.
 * متن پیامک‌ها فقط روی صفحه نمایش داده می‌شود و هرگز ذخیره یا ارسال نمی‌شود. نتیجه به صورت فهرست فرستنده‌ها برمی‌گردد.
 */
class SenderPickerActivity : PageActivity() {
    companion object {
        const val EXTRA_SELECTED = "selected"
        const val EXTRA_RESULT = "result"
        private const val PAGE = 20
    }

    /** یک ردیف فهرست: [body] خالی یعنی فرستنده‌ی ذخیره‌شده (نه پیامک واقعی) */
    private class Row(val sender: String, val title: String, val sub: String, val body: String, val date: Long)

    override val pageTitle: String get() = lx("انتخاب پیامک")
    override val rebuildOnResume = false

    private val chosen = LinkedHashMap<String, String>() // key -> name
    private val boxes = HashMap<String, MutableList<MaterialCheckBox>>() // key -> تیک‌های همان فرستنده
    private lateinit var manual: EditText
    private var query = ""
    private var messages: List<SmsInbox.Msg> = emptyList()
    private var loaded = false
    private var denied = false
    private lateinit var pager: Pager<Row>
    private lateinit var countText: android.widget.TextView

    private val permLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            denied = !granted
            loaded = false
            rebuild()
        }

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        intent.getStringArrayListExtra(EXTRA_SELECTED)?.forEach { chosen[Forwarder.key(it)] = it }
        super.onCreate(savedInstanceState)
    }

    private fun rows(): List<Row> {
        val seen = SeenSenders.all(this)
        val list = ArrayList<Row>()
        // فرستنده‌های انتخاب‌شده‌ی قبلی که در فهرست نیستند، بالا می‌آیند تا بشود برشان داشت
        chosen.values.filter { n -> seen.none { Forwarder.same(it.name, n) } && messages.none { Forwarder.same(it.sender, n) } }
            .forEach { list.add(Row(it, it, lx("ذخیره‌شده"), "", 0L)) }
        if (messages.isNotEmpty()) {
            messages.forEach { m ->
                val label = seen.firstOrNull { Forwarder.same(it.name, m.sender) }?.label.orEmpty()
                list.add(Row(m.sender, label.ifBlank { m.sender }, if (label.isNotBlank()) m.sender else "", m.body, m.date))
            }
        } else {
            seen.forEach {
                val sub = when {
                    it.label.isNotBlank() -> lx("مخاطب شما: {0} · {1}", it.label, it.name)
                    it.count > 0 -> lx("{0} پیام · آخرین: {1}", Fa.num(it.count), Fa.date(it.last))
                    else -> lx("ذخیره‌شده")
                }
                list.add(Row(it.name, it.label.ifBlank { it.name }, sub, "", it.last))
            }
        }
        if (query.isBlank()) return list
        val q = query.lowercase()
        return list.filter { it.sender.lowercase().contains(q) || it.title.lowercase().contains(q) || it.body.lowercase().contains(q) }
    }

    private fun refreshList() {
        boxes.clear()
        pager.reset(rows())
        updateCount()
    }

    private fun updateCount() {
        countText.text = lx("انتخاب‌شده: {0}", Fa.num(chosen.size))
    }

    override fun build(col: LinearLayout) {
        val u = ui
        col.removeAllViews()
        col.addView(SenderGuide.card(u))
        val hasPerm = SmsInbox.hasPermission(this)

        if (!hasPerm) {
            col.addView(u.card {
                addView(u.text(lx("برای دیدن پیامک‌ها اجازه بدهید"), 14f, true))
                addView(u.hint(
                    if (denied) lx("اجازه داده نشد. می‌توانید دوباره امتحان کنید یا از فهرست فرستنده‌های ذخیره‌شده و افزودن دستی استفاده کنید.")
                    else lx("با اجازه‌ی خواندن پیامک، فهرست پیامک‌های گوشی را می‌بینید و با تیک‌زدن هر پیامک، فرستنده‌اش انتخاب می‌شود. متن پیامک‌ها فقط روی صفحه نشان داده می‌شود و ذخیره یا ارسال نمی‌شود.")
                ))
                addView(u.space(6))
                addView(u.button(lx("نمایش پیامک‌ها"), false) { permLauncher.launch(android.Manifest.permission.READ_SMS) })
            })
        }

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
        col.addView(u.text(if (hasPerm) lx("پیامک‌های شما") else lx("فرستنده‌های ذخیره‌شده و دیده‌شده"), 15f, true))
        col.addView(u.searchBox(lx("جستجوی پیامک یا فرستنده…")) { query = it; refreshList() })
        countText = u.hint("")
        col.addView(countText)
        col.addView(u.button(lx("تأیید")) {
            chosen.values.forEach { SeenSenders.remember(this@SenderPickerActivity, it) }
            val out = ArrayList(chosen.values)
            setResult(Activity.RESULT_OK, Intent().putStringArrayListExtra(EXTRA_RESULT, out))
            finish()
        })
        col.addView(u.space(4))

        pager = Pager(u, col, PAGE) { row(u, it) }
        if (hasPerm && !loaded) {
            col.addView(u.hint(lx("در حال بارگذاری…")).apply { tag = "loading" })
            SmsInbox.load(this) { list ->
                if (isFinishing || isDestroyed) return@load
                messages = list
                loaded = true
                col.findViewWithTag<android.view.View>("loading")?.let { col.removeView(it) }
                refreshList()
                if (rows().isEmpty()) emptyHint(u, col)
            }
            updateCount()
        } else {
            refreshList()
            if (rows().isEmpty()) emptyHint(u, col)
        }
    }

    private fun emptyHint(u: Ui, col: LinearLayout) {
        col.addView(u.card {
            if (query.isBlank()) {
                addView(u.text(lx("پیامکی پیدا نشد"), 14f, true))
                addView(u.hint(lx("وقتی پیامک دریافت کنید اینجا نشان داده می‌شود. می‌توانید نام فرستنده را هم دستی اضافه کنید.")))
            } else {
                addView(u.text(lx("موردی پیدا نشد"), 14f, true))
                addView(u.hint(lx("نام را کامل‌تر بنویسید یا با «افزودن دستی» اضافه‌اش کنید.")))
            }
        })
    }

    private fun row(u: Ui, it: Row): android.view.View {
        val k = Forwarder.key(it.sender)
        lateinit var cb: MaterialCheckBox
        return u.card {
            val r = u.row()
            cb = MaterialCheckBox(this@SenderPickerActivity).apply {
                isChecked = chosen.containsKey(k)
                setOnCheckedChangeListener { _, on ->
                    if (on) chosen[k] = it.sender else chosen.remove(k)
                    // همه‌ی پیامک‌های همین فرستنده هم‌زمان تیک می‌خورند یا برمی‌دارند
                    boxes[k]?.forEach { o -> if (o !== this && o.isChecked != on) o.isChecked = on }
                    updateCount()
                }
            }
            boxes.getOrPut(k) { ArrayList() }.add(cb)
            r.addView(cb)
            r.addView(u.weight(u.column().apply {
                addView(u.text(it.title, 15f, true))
                if (it.sub.isNotBlank()) addView(u.hint(it.sub))
                if (it.body.isNotBlank()) {
                    addView(u.text(it.body.replace('\n', ' '), 13f, false, R.color.on_surface_variant).apply {
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    })
                }
                if (it.body.isNotBlank() && it.date > 0) addView(u.hint(Fa.dateTime(it.date)))
            }))
            addView(r)
        }.apply { setOnClickListener { cb.toggle() } }
    }
}
