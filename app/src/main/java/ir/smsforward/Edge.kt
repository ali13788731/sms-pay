package ir.smsforward

import android.app.Activity
import android.content.res.Configuration
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * نمایش تمام‌صفحه (Edge-to-Edge) مطابق الزام اندروید ۱۵:
 * فاصله‌ی نوار وضعیت به نوار بالا، و فاصله‌ی نوار ناوبری/کیبورد به پایین‌ترین بخش لیست داده می‌شود.
 */
fun Activity.applyEdgeToEdge(root: View, topBar: View, scroll: View, nav: View? = null) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = !night
        isAppearanceLightNavigationBars = !night
    }
    val basePadding = scroll.paddingBottom
    val navBase = nav?.paddingBottom ?: 0
    ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
        root.updatePadding(left = bars.left, right = bars.right)
        topBar.updatePadding(top = bars.top)
        if (nav != null) {
            // نوار پایین بالای دکمه‌های سیستم؛ با کیبورد باز پنهان می‌شود
            nav.visibility = if (imeVisible) View.GONE else View.VISIBLE
            nav.updatePadding(bottom = navBase + bars.bottom)
            scroll.updatePadding(bottom = basePadding + if (imeVisible) ime.bottom else 0)
        } else {
            scroll.updatePadding(bottom = basePadding + maxOf(bars.bottom, ime.bottom))
        }
        insets
    }
}

/**
 * مثل [applyEdgeToEdge] برای صفحه‌ای که نوار ثابت پایین (دکمه‌ی ذخیره) دارد:
 * نوار پایین بالای نوار ناوبری می‌ماند و هنگام باز بودن کیبورد بالای آن قرار می‌گیرد.
 */
fun Activity.applyEdgeToEdgeBar(root: View, topBar: View, bottomBar: View, nav: View? = null) {
    WindowCompat.setDecorFitsSystemWindows(window, false)
    val night = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
        Configuration.UI_MODE_NIGHT_YES
    WindowCompat.getInsetsController(window, window.decorView).apply {
        isAppearanceLightStatusBars = !night
        isAppearanceLightNavigationBars = !night
    }
    val base = bottomBar.paddingBottom
    val navBase = nav?.paddingBottom ?: 0
    ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
        val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
        root.updatePadding(left = bars.left, right = bars.right, bottom = if (imeVisible) ime.bottom else 0)
        topBar.updatePadding(top = bars.top)
        if (nav != null) {
            nav.visibility = if (imeVisible) View.GONE else View.VISIBLE
            nav.updatePadding(bottom = navBase + bars.bottom)
            bottomBar.updatePadding(bottom = base)
        } else {
            bottomBar.updatePadding(bottom = base + if (imeVisible) 0 else bars.bottom)
        }
        insets
    }
}
