package ir.smsforward

import android.view.View
import android.widget.HorizontalScrollView
import androidx.core.view.doOnPreDraw

/**
 * ردیف کشویی فیلترها را مطابق زبان برنامه می‌چیند و به ابتدای آن می‌برد:
 * فارسی از راست، انگلیسی از چپ. (بعد از عوض شدن زبان، جای قبلی اسکرول نباید بماند.)
 */
fun HorizontalScrollView.startByLanguage() {
    val rtl = Loc.isRtl
    val dir = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
    layoutDirection = dir
    getChildAt(0)?.layoutDirection = dir
    // بعد از چیده شدن صفحه، وقتی عرض واقعی دکمه‌ها معلوم است
    doOnPreDraw {
        val row = getChildAt(0) ?: return@doOnPreDraw
        val hidden = (row.width - (width - paddingLeft - paddingRight)).coerceAtLeast(0)
        scrollTo(if (rtl) hidden else 0, 0)
    }
}
