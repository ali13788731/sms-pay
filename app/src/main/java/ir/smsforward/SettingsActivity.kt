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
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        val nav = BottomNav.create(this, BottomNav.Tab.SETTINGS)
        b.root.addView(nav)
        showKeepDays()
        applyEdgeToEdge(b.root, b.topBar, b.scroll, nav)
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
            Loc.apply(this) // همه‌ی صفحه‌ها همان لحظه با زبان تازه ساخته می‌شوند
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

    /** کارت «نگهداری تاریخچه»: برای هر مورد، مدت نگهداری با یک لمس روی دکمه‌ی آن انتخاب می‌شود. */
    private fun showKeepDays() {
        val ui = Ui(this)
        val log = LogDb.get(this)
        b.keepBox.removeAllViews()
        b.keepBox.addView(ui.card {
            addView(ui.text(lx("نگهداری تاریخچه"), 16f, true))
            addView(ui.hint(lx("موارد قدیمی‌تر از مدت انتخابی خودکار پاک می‌شوند.")))
            keepSection(ui, this, R.drawable.ic_send, lx("وضعیت ارسال"), Delivery.keepDays(this@SettingsActivity)) {
                Delivery.setKeepDays(this@SettingsActivity, it)
            }
            addView(ui.space(14))
            addView(View(this@SettingsActivity).apply {
                setBackgroundColor(ui.color(R.color.outline_variant))
                layoutParams = android.widget.LinearLayout.LayoutParams(-1, ui.dp(1))
            })
            keepSection(ui, this, R.drawable.ic_history, lx("گزارش ارسال"), log.keepDays) { log.keepDays = it }
        })
    }

    private fun keepSection(
        ui: Ui, col: android.widget.LinearLayout, icon: Int, title: String, current: Int, save: (Int) -> Unit
    ) {
        fun label(d: Int) = if (d == 0) lx("همیشه") else Fa.num(d) + " " + lx("روز")
        fun apply(d: Int) { save(d); showKeepDays() }
        col.addView(ui.row().apply {
            setPadding(0, ui.dp(14), 0, ui.dp(4))
            addView(android.widget.ImageView(this@SettingsActivity).apply {
                setImageResource(icon)
                imageTintList = android.content.res.ColorStateList.valueOf(ui.color(R.color.brand))
                layoutParams = android.widget.LinearLayout.LayoutParams(ui.dp(22), ui.dp(22))
            })
            addView(ui.weight(ui.text(title, 14f, true).apply { setPadding(ui.dp(8), 0, ui.dp(8), 0) }))
        })
        val group = com.google.android.material.chip.ChipGroup(this)
        intArrayOf(7, 30, 60, 90, 180, 365, 0).forEach { d ->
            val chip = layoutInflater.inflate(R.layout.chip_choice, group, false) as com.google.android.material.chip.Chip
            chip.text = label(d)
            chip.isChecked = d == current
            chip.setOnClickListener {
                when {
                    d == current -> chip.isChecked = true
                    d != 0 -> apply(d)
                    else -> {
                        chip.isChecked = false // تا تأیید نشود، انتخاب قبلی می‌ماند
                        AppDialog.confirm(
                            this, lx("هشدار حافظه"),
                            lx("اگر هیچ‌وقت پاک نشود، با گذشت زمان حافظه‌ی زیادی از گوشی مصرف می‌شود. ادامه می‌دهید؟"),
                            lx("بله، همیشه بماند")
                        ) { apply(0) }
                    }
                }
            }
            group.addView(chip)
        }
        col.addView(group)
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
