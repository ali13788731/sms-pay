package ir.smsforward

import android.content.res.Configuration
import android.view.View
import androidx.appcompat.app.AppCompatActivity

/**
 * Base of all screens. The language, the layout direction and the day/night theme follow the user's
 * choice (or the phone). A screen that is showing the wrong theme re-creates itself at once.
 */
abstract class RtlActivity : AppCompatActivity() {

    private var nightAtCreate = false
    private var fixedOnce = false
    private var paletteAtCreate = -1
    private var advancedAtCreate = false

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        paletteAtCreate = Prefs(this).palette
        advancedAtCreate = Prefs(this).advancedMode
        theme.applyStyle(Palettes.overlay(paletteAtCreate), true) // user's chosen color theme
        super.onCreate(savedInstanceState)
        nightAtCreate = isNightNow()
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
    }

    override fun onResume() {
        super.onResume()
        // اگر تم عوض شده ولی این صفحه هنوز با رنگ قبلی است، همان لحظه دوباره ساخته می‌شود
        val mode = Prefs(this).themeMode
        if (Prefs(this).palette != paletteAtCreate) { // رنگ تم عوض شده؛ صفحه‌های پشتی هم همان لحظه نو شوند
            recreate()
            return
        }
        // حالت «ساده/پیشرفته» برای کل برنامه یکی است؛ اگر در صفحه‌ی دیگری عوض شده، این صفحه هم همان لحظه هماهنگ می‌شود
        if (this is BaseActivity && Prefs(this).advancedMode != advancedAtCreate) {
            if (this is ToolsActivity && !Prefs(this).advancedMode) {
                startActivity(android.content.Intent(this, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP or android.content.Intent.FLAG_ACTIVITY_SINGLE_TOP))
                finish()
            } else recreate()
            return
        }
        if (!fixedOnce && isNightNow() != App.wantsNight(mode)) {
            fixedOnce = true
            App.applyTheme(mode)
            recreate()
        }
    }

    private fun isNightNow(): Boolean =
        (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
}
