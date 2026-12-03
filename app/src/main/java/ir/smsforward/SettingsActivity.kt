package ir.smsforward

import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import androidx.core.content.ContextCompat
import ir.smsforward.databinding.ActivitySettingsBinding

/** تنظیمات برنامه: حالت نمایش، اعلان‌ها و پایداری در پس‌زمینه. */
class SettingsActivity : BaseActivity() {

    private lateinit var b: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    override val rootView: View get() = b.root

    private val themeIds get() = listOf(b.themeAuto.id, b.themeLight.id, b.themeDark.id)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
    }

    /**
     * با عوض‌شدن زبان، همین صفحه دوباره ساخته نمی‌شود (recreate) تا صفحه سیاه/سوسو نزند؛
     * فقط محتوا با زبان و جهت تازه در همان لحظه بازسازی می‌شود. صفحه‌های پشتی بعداً خودشان نو می‌شوند.
     */
    override fun onConfigurationChanged(newConfig: android.content.res.Configuration) {
        super.onConfigurationChanged(newConfig)
        window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        buildUi()
    }

    /** زبانی که صفحه‌ی فعلی با آن ساخته شده (برای اطمینان از بازسازی بعد از عوض‌کردن زبان) */
    private var builtLang = ""

    private fun buildUi() {
        builtLang = Loc.effective(this)
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        val nav = BottomNav.create(this, BottomNav.Tab.SETTINGS)
        b.root.addView(nav)
        applyEdgeToEdge(b.root, b.topBar, b.scroll, nav)
        installHelpToggle()
        prefs = Prefs(this)

        b.themeGroup.check(themeIds[prefs.themeMode])
        b.themeGroup.setOnCheckedStateChangeListener { _, ids ->
            val mode = ids.firstOrNull()?.let { themeIds.indexOf(it) } ?: return@setOnCheckedStateChangeListener
            if (mode < 0 || mode == prefs.themeMode) return@setOnCheckedStateChangeListener
            prefs.themeMode = mode
            App.applyTheme(mode)
            recreate() // همان لحظه اعمال می‌شود؛ نیازی به بستن برنامه نیست
        }

        buildPalettePicker()

        val langIds = listOf(b.langAuto.id, b.langFa.id, b.langEn.id)
        b.langGroup.check(langIds[prefs.lang])
        b.langGroup.setOnCheckedStateChangeListener { _, ids ->
            val m = ids.firstOrNull()?.let { langIds.indexOf(it) } ?: return@setOnCheckedStateChangeListener
            if (m < 0 || m == prefs.lang) return@setOnCheckedStateChangeListener
            prefs.lang = m
            Loc.apply(this) // همین صفحه در onConfigurationChanged بازسازی می‌شود؛ بقیه‌ی صفحه‌ها با زبان تازه ساخته می‌شوند
            // اگر سیستم تغییر تنظیمات را نفرستاد، همین‌جا بازسازی می‌شود
            window.decorView.post {
                if (!isFinishing && !isDestroyed && builtLang != Loc.effective(this)) {
                    window.decorView.layoutDirection = View.LAYOUT_DIRECTION_LOCALE
                    buildUi()
                }
            }
        }


        b.switchReminder.isChecked = prefs.remindersOn
        b.switchReminder.setOnCheckedChangeListener { _, on -> prefs.remindersOn = on }
        b.switchPromo.isChecked = prefs.promoOn
        b.switchPromo.setOnCheckedChangeListener { _, on -> prefs.promoOn = on }

    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    /** انتخاب رنگ تم: دایره‌های رنگی؛ انتخاب فوراً اعمال می‌شود. */
    private fun buildPalettePicker() {
        val d = resources.displayMetrics.density
        b.paletteRow.removeAllViews()
        Palettes.ALL.forEachIndexed { i, p ->
            val sel = i == prefs.palette
            val cell = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.VERTICAL
                gravity = android.view.Gravity.CENTER
                setPadding((4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt(), (6 * d).toInt())
                layoutParams = android.widget.GridLayout.LayoutParams(
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f),
                    android.widget.GridLayout.spec(android.widget.GridLayout.UNDEFINED, 1f)
                ).apply { width = 0 }
            }
            val dot = android.widget.FrameLayout(this).apply {
                layoutParams = android.widget.LinearLayout.LayoutParams((48 * d).toInt(), (48 * d).toInt())
                background = android.graphics.drawable.GradientDrawable().apply {
                    shape = android.graphics.drawable.GradientDrawable.OVAL
                    setColor(p.swatch)
                    if (sel) setStroke((3 * d).toInt(), Palettes.onContainer(this@SettingsActivity))
                }
                if (sel) addView(android.widget.ImageView(this@SettingsActivity).apply {
                    setImageResource(R.drawable.ic_check)
                    imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                    layoutParams = android.widget.FrameLayout.LayoutParams((26 * d).toInt(), (26 * d).toInt(), android.view.Gravity.CENTER)
                })
                contentDescription = p.name
                setOnClickListener {
                    if (prefs.palette != i) { prefs.palette = i; recreate() }
                }
            }
            cell.addView(dot)
            cell.addView(android.widget.TextView(this).apply {
                text = p.name; textSize = 12f; gravity = android.view.Gravity.CENTER
                setPadding(0, (4 * d).toInt(), 0, 0)
                setTextColor(androidx.core.content.ContextCompat.getColor(this@SettingsActivity, R.color.on_surface_variant))
            })
            b.paletteRow.addView(cell)
        }
    }
}
