package ir.smsforward

import android.content.Context
import com.google.android.material.color.MaterialColors

/** تم‌های رنگی برنامه. مقدار انتخاب‌شده در Prefs.palette ذخیره می‌شود. */
object Palettes {
    class P(val name: String, val overlay: Int, val swatch: Int)
    val ALL: List<P> get() = listOf(
        P(lx("بنفش"), R.style.ThemeOverlay_Pal_Violet, 0xFF5B2BD9.toInt()),
        P(lx("آبی"), R.style.ThemeOverlay_Pal_Blue, 0xFF1565C0.toInt()),
        P(lx("سبز"), R.style.ThemeOverlay_Pal_Green, 0xFF1B7F4B.toInt()),
        P(lx("صورتی"), R.style.ThemeOverlay_Pal_Rose, 0xFFC2185B.toInt()),
        P(lx("نارنجی"), R.style.ThemeOverlay_Pal_Orange, 0xFFD84315.toInt()),
        P(lx("سرمه‌ای"), R.style.ThemeOverlay_Pal_Slate, 0xFF37474F.toInt())
    )

    fun overlay(i: Int): Int = ALL[i.coerceIn(0, ALL.size - 1)].overlay

    /** رنگ اصلی تم فعلی (در حالت روز/شب درست) */
    fun brand(c: Context): Int = MaterialColors.getColor(c, com.google.android.material.R.attr.colorPrimary, 0xFF5B2BD9.toInt())
    fun onBrand(c: Context): Int = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimary, 0xFFFFFFFF.toInt())
    fun container(c: Context): Int = MaterialColors.getColor(c, com.google.android.material.R.attr.colorPrimaryContainer, 0xFFE9DDFF.toInt())
    fun onContainer(c: Context): Int = MaterialColors.getColor(c, com.google.android.material.R.attr.colorOnPrimaryContainer, 0xFF21005E.toInt())
}
