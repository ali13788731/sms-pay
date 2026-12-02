package ir.smsforward

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** نمودار میله‌ای ساده: برای هر ستون یک جفت (موفق، ناموفق). */
class BarChartView @JvmOverloads constructor(c: Context, a: AttributeSet? = null) : View(c, a) {
    var data: List<Pair<Int, Int>> = emptyList()
        set(v) { field = v; invalidate() }
    var labels: List<String> = emptyList()
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rect = RectF()

    override fun onMeasure(w: Int, h: Int) {
        val hh = (160 * resources.displayMetrics.density).toInt()
        setMeasuredDimension(MeasureSpec.getSize(w), hh)
    }

    override fun onDraw(cv: Canvas) {
        val d = resources.displayMetrics.density
        if (data.isEmpty()) return
        val max = (data.maxOf { it.first + it.second }).coerceAtLeast(1)
        val padB = 22 * d
        val usable = height - padB - 6 * d
        val slot = width.toFloat() / data.size
        val bw = slot * 0.62f
        val ok = Palettes.brand(context)
        val bad = androidx.core.content.ContextCompat.getColor(context, R.color.error_solid)
        val txt = androidx.core.content.ContextCompat.getColor(context, R.color.on_surface_variant)
        p.textSize = 9 * d
        p.textAlign = Paint.Align.CENTER
        data.forEachIndexed { i, (g, b) ->
            val cx = width - (i + 0.5f) * slot // راست‌به‌چپ: قدیمی‌ترین سمت راست
            var bottom = 6 * d + usable
            if (g > 0) {
                val hgt = usable * g / max
                p.color = ok; rect.set(cx - bw / 2, bottom - hgt, cx + bw / 2, bottom); cv.drawRoundRect(rect, 4 * d, 4 * d, p); bottom -= hgt
            }
            if (b > 0) {
                val hgt = usable * b / max
                p.color = bad; rect.set(cx - bw / 2, bottom - hgt, cx + bw / 2, bottom); cv.drawRoundRect(rect, 4 * d, 4 * d, p)
            }
            if (i < labels.size && (data.size <= 7 || i % 2 == 0)) {
                p.color = txt; cv.drawText(labels[i], cx, height - 6 * d, p)
            }
        }
    }
}

/** داشبورد آمار: ارسال‌های ۱۴ روز اخیر، نرخ موفقیت، وضعیت صف. (ویژه‌ی اشتراک) */
class DashboardActivity : PageActivity() {
    override val pageTitle: String get() = lx("داشبورد آمار")

    override fun build(col: LinearLayout) {
        val u = ui
        if (!premium()) {
            col.addView(lockCard(u, Feature.TOOLS, lx("داشبورد آمار ویژه‌ی اشتراک است")))
            return
        }
        val days = 14
        val counts = LogDb.get(this).dailyCounts(days)
        val ok = counts.sumOf { it.first }
        val bad = counts.sumOf { it.second }
        val total = ok + bad
        col.addView(u.card {
            addView(u.crownTitle(lx("ارسال‌های {0} روز اخیر", Fa.num(days))))
            addView(BarChartView(this@DashboardActivity).also { v ->
                v.data = counts
                v.labels = List(days) { i ->
                    val c = java.util.Calendar.getInstance().apply { add(java.util.Calendar.DAY_OF_YEAR, -(days - 1 - i)) }
                    Fa.digits(Template.date(c.timeInMillis).takeLast(5).replace('/', '٫'))
                }
            })
            addView(u.hint(lx("آبی: موفق · قرمز: ناموفق")))
        })
        col.addView(u.card {
            val r = u.row()
            r.addView(u.weight(stat(u, Fa.num(ok), lx("موفق"))))
            r.addView(u.weight(stat(u, Fa.num(bad), lx("ناموفق"))))
            r.addView(u.weight(stat(u, if (total == 0) "—" else Fa.num(ok * 100 / total) + lx("٪"), lx("نرخ موفقیت"))))
            addView(r)
        })
        val q = Outbox.pendingCount(this)
        col.addView(u.card {
            addView(u.text(lx("صف ارسال کانال‌ها"), 15f, true))
            addView(u.body(if (q == 0) lx("صف خالی است؛ همه‌ی پیام‌ها رسیده‌اند. ✅") else lx("{0} پیام منتظر ارسال است.", Fa.num(q))))
            if (q > 0) addView(u.button(lx("تلاش همین حالا"), false) {
                Thread { Outbox.drain(applicationContext, 15_000L); runOnUiThread { if (!isFinishing) rebuild() } }.start()
            })
        })
        val a = Adv(this)
        col.addView(u.card {
            addView(u.text(lx("آخرین پیامک دریافتی"), 15f, true))
            addView(u.body(if (a.lastSmsAt == 0L) lx("هنوز پیامکی دریافت نشده.") else Fa.dateTime(a.lastSmsAt)))
        })
    }

    private fun stat(u: Ui, v: String, l: String) = u.column().apply {
        addView(u.text(v, 22f, true, R.color.brand, true))
        addView(u.hint(l).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
    }
}

fun PageActivity.lockCard(u: Ui, f: Feature, msg: String): View = u.card(R.color.premium_container, R.color.premium) {
    addView(u.crownTitle(msg, 15f, R.color.on_premium_container))
    addView(u.text(getString(f.hint), 13f, false, R.color.on_premium_container))
    addView(u.premiumButton(lx("مشاهده‌ی اشتراک")) { showPremium(f) })
}

/** مدیریت مالی از پیامک‌های بانکی، به تفکیک ماه شمسی و دسته. (ویژه‌ی اشتراک) */
class FinanceActivity : PageActivity() {
    override val pageTitle: String get() = lx("مدیریت مالی")
    private var monthKey: String = ""

    override fun build(col: LinearLayout) {
        val u = ui
        if (!premium()) {
            col.addView(lockCard(u, Feature.TOOLS, lx("مدیریت مالی ویژه‌ی اشتراک است")))
            return
        }
        val a = Adv(this)
        col.addView(u.switch(lx("ثبت تراکنش‌ها از پیامک بانک"), a.financeOn, crown = true) { a.financeOn = it; rebuild() })
        col.addView(u.hint(lx("فقط مبلغ، نوع و دسته ذخیره می‌شود، نه متن پیامک؛ و فقط روی همین گوشی می‌ماند.")))
        if (!a.financeOn) return

        val all = FinanceDb.get(this).since(System.currentTimeMillis() - 400L * 86_400_000L)
        val byMonth = all.groupBy { Template.date(it.time).take(7) }
        if (byMonth.isEmpty()) {
            col.addView(u.card { addView(u.body(lx("هنوز تراکنشی ثبت نشده. با رسیدن پیامک بانکی که مبلغ دارد، اینجا نمایش داده می‌شود."))) })
            return
        }
        val months = byMonth.keys.sortedDescending()
        if (monthKey !in months) monthKey = months.first()
        col.addView(u.button(lx("ماه: ") + Fa.digits(monthKey), false) {
            MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_App_Dialog)
                .setItems(months.map { Fa.digits(it) }.toTypedArray()) { _, i -> monthKey = months[i]; rebuild() }.show()
        })
        val tx = byMonth[monthKey].orEmpty()
        val dep = tx.filter { it.isDeposit }.sumOf { it.amountRial }
        val wd = tx.filter { !it.isDeposit }.sumOf { it.amountRial }
        col.addView(u.card {
            val r = u.row()
            r.addView(u.weight(u.column().apply {
                addView(u.text(Fa.toman(dep / 10), 16f, true, R.color.success, true)); addView(u.hint(lx("واریز")).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
            }))
            r.addView(u.weight(u.column().apply {
                addView(u.text(Fa.toman(wd / 10), 16f, true, R.color.error, true)); addView(u.hint(lx("برداشت")).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
            }))
            addView(r)
            addView(u.hint(lx("خالص: ") + Fa.toman((dep - wd) / 10)))
        })
        val cats = tx.filter { !it.isDeposit }.groupBy { it.category }.mapValues { e -> e.value.sumOf { it.amountRial } }.entries.sortedByDescending { it.value }
        if (cats.isNotEmpty()) col.addView(u.card {
            addView(u.text(lx("برداشت به تفکیک دسته"), 15f, true))
            val top = cats.first().value.coerceAtLeast(1)
            cats.take(8).forEach { (k, v) ->
                addView(u.text("${lx(k)} — ${Fa.toman(v / 10)}", 13f))
                addView(android.widget.ProgressBar(this@FinanceActivity, null, android.R.attr.progressBarStyleHorizontal).apply {
                    max = 100; progress = (v * 100 / top).toInt()
                    layoutParams = LinearLayout.LayoutParams(android.view.ViewGroup.LayoutParams.MATCH_PARENT, u.dp(8)).apply { bottomMargin = u.dp(8) }
                })
            }
        })
        col.addView(u.text(lx("آخرین تراکنش‌ها"), 15f, true))
        Pager<FinanceDb.Tx>(u, col, 15) { t ->
            u.card {
                addView(u.text((if (t.isDeposit) "＋ " else "－ ") + Fa.toman(t.amountRial / 10) + " · " + lx(t.category), 13f, false,
                    if (t.isDeposit) R.color.success else R.color.on_surface))
                addView(u.hint(Fa.dateTime(t.time) + " · " + t.sender))
            }
        }.reset(tx)
        col.addView(u.button(lx("پاک کردن داده‌های مالی"), false) {
            MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_App_Dialog)
                .setTitle(lx("پاک کردن همه‌ی داده‌های مالی؟"))
                .setPositiveButton(lx("پاک کن")) { _, _ -> FinanceDb.get(this).clear(); rebuild() }
                .setNegativeButton(lx("انصراف"), null).show()
        })
    }
}
