package ir.smsforward

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.core.widget.doAfterTextChanged

/**
 * صفحه‌بندی ساده برای فهرست‌های بلند: اول [pageSize] مورد، و دکمه‌ی «نمایش بیشتر» تا آخر فهرست.
 * خودش یک ستون می‌سازد و داخل [col] می‌گذارد؛ با [reset] دوباره از اول ساخته می‌شود (مثلاً بعد از جستجو).
 */
internal class Pager<T>(
    private val u: Ui,
    private val col: LinearLayout,
    private val pageSize: Int,
    private val render: (T) -> View
) {
    private val box = LinearLayout(u.c).apply {
        orientation = LinearLayout.VERTICAL
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }
    private var items: List<T> = emptyList()
    private var shown = 0

    init { col.addView(box) }

    fun reset(list: List<T>) {
        items = list
        shown = 0
        box.removeAllViews()
        more()
    }

    private fun more() {
        // دکمه‌ی قبلی «نمایش بیشتر» برداشته می‌شود و مورد‌های بعدی اضافه می‌شوند
        box.findViewWithTag<View>("more")?.let { box.removeView(it) }
        val end = minOf(items.size, shown + pageSize)
        for (i in shown until end) box.addView(render(items[i]))
        shown = end
        if (shown < items.size) {
            val left = items.size - shown
            box.addView(u.button(lx("نمایش بیشتر ({0} مورد دیگر)", Fa.num(left)), false) { more() }.apply { tag = "more" })
        }
    }
}

/** راهنمای زیبای «فقط فرستنده‌های مشخص»: سه قدم ساده + مثال + نکته. */
internal object SenderGuide {
    fun card(u: Ui): View = u.card(R.color.brand_container, R.color.brand_container) {
        addView(u.text(lx("🎯 انتخاب از پیامک‌ها چطور کار می‌کند؟"), 15f, true, R.color.on_brand_container))
        addView(u.space(8))
        val steps = listOf(
            lx("روی «از پیامک‌ها» بزنید") to lx("فهرست پیامک‌های گوشی باز می‌شود؛ می‌توانید در آن جستجو کنید."),
            lx("پیامک مورد نظر را تیک بزنید") to lx("فرستنده‌ی هر پیامک (مثل Digikala یا شماره) انتخاب می‌شود؛ بعد «تأیید» را بزنید."),
            lx("فقط همین‌ها منتقل می‌شوند") to lx("پیامک بقیه‌ی فرستنده‌ها با این قانون کاری ندارد.")
        )
        steps.forEachIndexed { i, s ->
            addView(u.row().apply {
                setPadding(0, u.dp(5), 0, u.dp(5))
                gravity = Gravity.TOP
                addView(u.pill(Fa.num(i + 1), R.color.brand, R.color.on_brand).apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { marginEnd = u.dp(10) }
                })
                addView(u.weight(u.column().apply {
                    addView(u.text(s.first, 13.5f, true, R.color.on_brand_container))
                    addView(u.text(s.second, 12.5f, false, R.color.on_brand_container))
                }))
            })
        }
        addView(u.space(4))
        addView(u.text(lx("💡 پیامک بانک‌ها و فروشگاه‌ها شماره ندارند و فقط یک نام دارند. اگر پیامکی در فهرست نبود، نام یا شماره را با «افزودن دستی» بنویسید."), 12.5f, false, R.color.on_brand_container))
    }
}

/** کادر جستجوی کوچک: هر بار متن عوض شود [onChange] صدا زده می‌شود. */
internal fun Ui.searchBox(hintText: String, onChange: (String) -> Unit): View {
    val et = input(hintText, "", false, false, false, false)
    et.doAfterTextChanged { onChange(it?.toString().orEmpty().trim()) }
    return et
}
