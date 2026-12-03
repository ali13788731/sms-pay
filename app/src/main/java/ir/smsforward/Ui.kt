package ir.smsforward

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.content.res.ResourcesCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.materialswitch.MaterialSwitch

/** سازنده‌ی ساده‌ی رابط برنامه‌نویسی‌شده (برای صفحه‌های امکانات پیشرفته) با همان رنگ‌ها و فونت برنامه. */
class Ui(val c: Context) {
    val d = c.resources.displayMetrics.density
    fun dp(v: Int): Int = (v * d).toInt()
    /** رنگ‌های برند از تم رنگی انتخاب‌شده خوانده می‌شوند؛ بقیه از منابع ثابت. */
    fun color(id: Int): Int = when (id) {
        R.color.brand -> Palettes.brand(c)
        R.color.on_brand -> Palettes.onBrand(c)
        R.color.brand_container -> Palettes.container(c)
        R.color.on_brand_container -> Palettes.onContainer(c)
        else -> ContextCompat.getColor(c, id)
    }

    /** آیکون تاج کنار هر بخش ویژه */
    fun crown(sizeDp: Int = 16): android.widget.ImageView = android.widget.ImageView(c).apply {
        setImageResource(R.drawable.ic_crown_sm)
        imageTintList = android.content.res.ColorStateList.valueOf(ContextCompat.getColor(c, R.color.premium))
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { marginStart = dp(6); gravity = Gravity.CENTER_VERTICAL }
        contentDescription = lx("ویژه‌ی اشتراک")
        // بعد از خرید اشتراک دیگر هیچ نشانه‌ی تاج/قفل نشان داده نمی‌شود
        if (Premium.isActive(c)) visibility = View.GONE
    }

    /** عنوان بخش؛ برای بخش قفل‌شده برچسب «ویژه‌ی اشتراک» کنارش می‌آید */
    fun sectionTitle(s: CharSequence, locked: Boolean, helpTopic: String? = null): LinearLayout = row().apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(text(s, 15f, true).apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
        if (locked) addView(pill(lx("ویژه‌ی اشتراک")))
        if (helpTopic != null) addView(help(helpTopic))
    }

    /** علامت سؤال انیمیشنی که راهنمای کامل [topic] را باز می‌کند */
    fun help(topic: String, light: Boolean = false): HelpButton = HelpButton(c).apply {
        this.topic = topic
        this.light = light
        layoutParams = LinearLayout.LayoutParams(dp(30), dp(30)).apply { marginStart = dp(6); gravity = Gravity.CENTER_VERTICAL }
    }

    /** نمای [v] با علامت سؤال کنارش؛ [fill] یعنی نما جای خالی ردیف را بگیرد و علامت ته ردیف بیفتد */
    fun withHelp(v: View, topic: String, fill: Boolean = true): LinearLayout = row().apply {
        gravity = Gravity.CENTER_VERTICAL
        val old = v.layoutParams as? LinearLayout.LayoutParams
        v.layoutParams = (if (fill) LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        else LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
            .apply { if (old != null) { topMargin = old.topMargin; bottomMargin = old.bottomMargin } }
        addView(v)
        addView(help(topic))
    }

    /**
     * ردیف تیک: کادر تیک (بدون متن) + متن جدا که همه‌ی عرض باقی‌مانده را می‌گیرد و می‌شکند،
     * تا متن هیچ‌وقت زیر تیک نرود. کل ردیف قابل لمس است.
     */
    fun checkBox(label: String, checked: Boolean, onChange: (Boolean) -> Unit): LinearLayout = row().apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = dp(44)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        val cb = com.google.android.material.checkbox.MaterialCheckBox(c).apply {
            isChecked = checked
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setOnCheckedChangeListener { _, v -> onChange(v) }
        }
        val tv = TextView(c).apply {
            text = label
            typeface = font(false)
            textSize = 14f
            setTextColor(color(R.color.on_surface))
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
            setPadding(0, dp(6), 0, dp(6))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(4); marginEnd = dp(4) }
        }
        addView(cb)
        addView(tv)
        setOnClickListener { cb.toggle() }
    }

    /** عنوان با تاج بغل آن (برای بخش‌های ویژه) */
    fun crownTitle(s: CharSequence, sizeSp: Float = 15f, colorRes: Int = R.color.on_surface): LinearLayout = row().apply {
        gravity = Gravity.CENTER_VERTICAL
        addView(text(s, sizeSp, true, colorRes))
        addView(crown((sizeSp + 3).toInt()))
    }

    private fun font(bold: Boolean): Typeface? =
        ResourcesCompat.getFont(c, if (bold) R.font.vazirmatn_bold else R.font.vazirmatn_regular)

    fun text(s: CharSequence, sizeSp: Float = 14f, bold: Boolean = false, colorRes: Int = R.color.on_surface, center: Boolean = false): TextView =
        TextView(c).apply {
            text = s
            textSize = sizeSp
            typeface = font(bold)
            setTextColor(color(colorRes))
            setLineSpacing(0f, 1.25f)
            textAlignment = if (center) View.TEXT_ALIGNMENT_CENTER else View.TEXT_ALIGNMENT_VIEW_START
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }

    fun title(s: CharSequence) = text(s, 18f, true).also { it.setPadding(0, dp(6), 0, dp(4)) }
    fun body(s: CharSequence) = text(s, 14f, false, R.color.on_surface_variant)
    fun hint(s: CharSequence) = text(s, 12f, false, R.color.on_surface_variant)

    fun column(pad: Int = 0): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        setPadding(dp(pad), dp(pad), dp(pad), dp(pad))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun row(): LinearLayout = LinearLayout(c).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
        layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun space(h: Int): View = View(c).apply { layoutParams = LinearLayout.LayoutParams(1, dp(h)) }

    fun weight(v: View, w: Float = 1f): View {
        v.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, w)
        return v
    }

    /** کارت سفید با حاشیه‌ی ظریف؛ محتوا را در [content] بچینید. */
    fun card(fill: Int = R.color.surface, stroke: Int = R.color.outline_variant, content: LinearLayout.() -> Unit): MaterialCardView =
        MaterialCardView(c).apply {
            radius = dp(16).toFloat()
            cardElevation = 0f
            setCardBackgroundColor(color(fill))
            strokeColor = color(stroke)
            strokeWidth = dp(1)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = dp(12) }
            addView(column(16).apply(content))
        }

    fun button(label: String, filled: Boolean = true, locked: Boolean = false, onClick: () -> Unit): MaterialButton =
        MaterialButton(c, null, if (filled) com.google.android.material.R.attr.materialButtonStyle else com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
            text = label
            typeface = font(true)
            isAllCaps = false
            cornerRadius = dp(14)
            minimumHeight = dp(50)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(8) }
            setOnClickListener { onClick() }
            if (locked && !Premium.isActive(c)) {
                // دکمه‌ی مخصوص اشتراک: تاج دارد و کم‌رنگ است (لمسش همچنان صفحه‌ی اشتراک را باز می‌کند)
                icon = ContextCompat.getDrawable(c, R.drawable.ic_crown_sm)?.mutate()
                iconTint = android.content.res.ColorStateList.valueOf(ContextCompat.getColor(c, R.color.premium))
                iconGravity = MaterialButton.ICON_GRAVITY_TEXT_START
                iconPadding = dp(8)
                alpha = 0.55f
            }
        }

    fun premiumButton(label: String, onClick: () -> Unit): MaterialButton = button(label, true, onClick = onClick).apply {
        setBackgroundColor(color(R.color.premium))
        setTextColor(color(R.color.on_premium))
    }

    fun switch(label: String, checked: Boolean, crown: Boolean = false, help: String? = null, onChange: (Boolean) -> Unit): View {
        val sw = rawSwitch(label, checked, crown, onChange)
        return if (help == null) sw else withHelp(sw, help)
    }

    private fun rawSwitch(label: String, checked: Boolean, crown: Boolean, onChange: (Boolean) -> Unit): MaterialSwitch = MaterialSwitch(c).apply {
        text = label
        if (crown && !Premium.isActive(c)) {
            setCompoundDrawablesRelativeWithIntrinsicBounds(ContextCompat.getDrawable(c, R.drawable.ic_crown_sm)?.mutate()?.also { it.setTint(ContextCompat.getColor(c, R.color.premium)) }, null, null, null)
            compoundDrawablePadding = dp(8)
            alpha = 0.55f
        }
        typeface = font(false)
        isChecked = checked
        setTextColor(color(R.color.on_surface))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        setOnCheckedChangeListener { _, v -> onChange(v) }
    }

    fun input(hintText: String, value: String = "", secret: Boolean = false, number: Boolean = false, multi: Boolean = false, ltr: Boolean = false): EditText =
        EditText(c).apply {
            hint = hintText
            setText(value)
            typeface = font(false)
            textSize = 14f
            setTextColor(color(R.color.on_surface))
            setHintTextColor(color(R.color.on_surface_variant))
            inputType = when {
                number -> InputType.TYPE_CLASS_NUMBER
                secret -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
                multi -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                ltr -> InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
                else -> InputType.TYPE_CLASS_TEXT
            }
            if (ltr) { textDirection = View.TEXT_DIRECTION_LTR; textAlignment = View.TEXT_ALIGNMENT_VIEW_START }
            background = GradientDrawable().apply {
                setColor(color(R.color.surface_variant)); cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = dp(6); bottomMargin = dp(6) }
        }

    /** برچسب گرد کوچک (مثلاً «ویژه») */
    fun pill(s: String, bg: Int = R.color.premium, fg: Int = R.color.on_premium): TextView = text(s, 11f, true, fg).apply {
        background = GradientDrawable().apply { setColor(color(bg)); cornerRadius = dp(20).toFloat() }
        setPadding(dp(10), dp(2), dp(10), dp(2))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    fun divider(): View = View(c).apply {
        setBackgroundColor(color(R.color.outline_variant))
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(8) }
    }
}

/**
 * پایه‌ی صفحه‌های ساخته‌شده با کد: نوار بالا با عنوان و دکمه‌ی برگشت، محتوای اسکرول‌شونده و رعایت حاشیه‌ی سیستم.
 * زیرکلاس [build] را پیاده می‌کند؛ هر بار که صفحه دوباره نمایش داده شود یا [rebuild] صدا زده شود، دوباره ساخته می‌شود.
 */
abstract class PageActivity : BaseActivity() {
    private lateinit var frame: FrameLayout
    private lateinit var content: LinearLayout
    override val rootView: View get() = frame
    protected val ui by lazy { Ui(this) }

    protected abstract val pageTitle: String
    protected abstract fun build(col: LinearLayout)

    /** اگر مقدار داشته باشد، نوار ثابت پایین با همین زبانه‌ی انتخاب‌شده نمایش داده می‌شود */
    protected open val navTab: BottomNav.Tab? = null

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val u = ui
        frame = FrameLayout(this).apply { setBackgroundColor(u.color(R.color.bg)) }
        val outer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
        }
        val bar = u.row().apply {
            setBackgroundColor(u.color(R.color.surface))
            setPaddingRelative(u.dp(16), u.dp(8), u.dp(8), u.dp(8))
            addView(MaterialButton(this@PageActivity, null, com.google.android.material.R.attr.materialIconButtonStyle).apply {
                setIconResource(R.drawable.ic_arrow_forward)
                iconTint = android.content.res.ColorStateList.valueOf(u.color(R.color.on_surface))
                contentDescription = lx("بازگشت")
                setOnClickListener { finish() }
            })
            addView(u.text(pageTitle, 17f, true).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = u.dp(8) }
            })
            addView(HelpToggle.create(this@PageActivity))
        }
        val scroll = ScrollView(this).apply { isFillViewport = false; clipToPadding = false }
        content = u.column(16)
        scroll.addView(content)
        outer.addView(bar)
        outer.addView(scroll, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        val nav = navTab?.let { BottomNav.create(this, it) }
        if (nav != null) outer.addView(nav)
        frame.addView(outer)
        setContentView(frame)
        val navBase = nav?.paddingBottom ?: 0
        ViewCompat.setOnApplyWindowInsetsListener(frame) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val imeVisible = insets.isVisible(WindowInsetsCompat.Type.ime())
            if (nav != null) {
                nav.visibility = if (imeVisible) View.GONE else View.VISIBLE
                nav.updatePadding(bottom = navBase + bars.bottom)
                outer.updatePadding(top = bars.top, bottom = if (imeVisible) ime.bottom else 0)
            } else {
                outer.updatePadding(top = bars.top, bottom = maxOf(bars.bottom, ime.bottom))
            }
            insets
        }
    }

    protected open val rebuildOnResume: Boolean = true
    private var built = false

    override fun onResume() {
        super.onResume()
        if (rebuildOnResume || !built) {
            built = true
            rebuild()
        }
    }

    protected fun rebuild() {
        content.removeAllViews()
        build(content)
    }

    override fun onPremiumChanged() = rebuild()

    protected fun premium(): Boolean = Premium.isActive(this)

    protected fun openPage(cls: Class<*>) = startActivity(android.content.Intent(this, cls))
}
