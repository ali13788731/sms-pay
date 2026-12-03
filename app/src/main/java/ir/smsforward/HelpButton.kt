package ir.smsforward

import android.content.Context
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.widget.AppCompatImageView

/** وضعیت نمایش علامت‌های راهنما (پیش‌فرض: پنهان)؛ با دکمه‌ی بالای هر صفحه روشن/خاموش می‌شود. */
object HelpState {
    const val KEY = "help_on"
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("cfg", Context.MODE_PRIVATE)
    fun on(c: Context): Boolean = sp(c).getBoolean(KEY, false)
    fun toggle(c: Context): Boolean { val v = !on(c); sp(c).edit().putBoolean(KEY, v).apply(); return v }
    fun prefs(c: Context): SharedPreferences = sp(c)
}

/** علامت سؤال هم‌رنگ تم (دایره‌ی کم‌رنگ + علامت پررنگ)؛ راهنمای همان بخش را باز می‌کند. فقط وقتی راهنماها روشن‌اند دیده می‌شود. */
class HelpButton @JvmOverloads constructor(c: Context, attrs: AttributeSet? = null, def: Int = 0) : AppCompatImageView(c, attrs, def) {
    var topic: String = ""
    var light: Boolean = false
        set(v) { field = v; applyColors() }

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == HelpState.KEY) post { applyVisibility() }
    }

    init {
        var lightAttr = false
        if (attrs != null) {
            val t = c.obtainStyledAttributes(attrs, R.styleable.HelpButton)
            topic = t.getString(R.styleable.HelpButton_helpTopic).orEmpty()
            lightAttr = t.getBoolean(R.styleable.HelpButton_helpLight, false)
            t.recycle()
        }
        setImageResource(R.drawable.ic_help_q)
        val pad = (6 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad)
        contentDescription = lx("راهنما")
        isClickable = true
        isFocusable = true
        light = lightAttr
        applyVisibility()
        setOnClickListener { Help.open(context, topic) }
    }

    private fun applyVisibility() {
        visibility = if (HelpState.on(context)) View.VISIBLE else View.GONE
    }

    private fun applyColors() {
        val ctx = context
        val bg: Int
        val fg: Int
        if (light) { bg = 0x33FFFFFF; fg = 0xFFFFFFFF.toInt() }
        else { bg = Palettes.container(ctx); fg = Palettes.onContainer(ctx) }
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bg) }
        imageTintList = ColorStateList.valueOf(fg)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        applyColors()
        applyVisibility()
        // فاصله از چک‌باکس/سوئیچ/دکمه‌ی کناری: از دو طرف حداقل ۸dp
        val m = (8 * resources.displayMetrics.density).toInt()
        (layoutParams as? ViewGroup.MarginLayoutParams)?.let {
            if (it.marginStart < m || it.marginEnd < m) {
                it.marginStart = maxOf(it.marginStart, m)
                it.marginEnd = maxOf(it.marginEnd, m)
                layoutParams = it
            }
        }
        HelpState.prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    override fun onDetachedFromWindow() {
        HelpState.prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
        super.onDetachedFromWindow()
    }

    /** وقتی از صفحه‌ی دیگر برمی‌گردیم وضعیت سراسری راهنما دوباره اعمال می‌شود */
    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) applyVisibility()
    }
}

/**
 * دکمه‌ی بالای صفحه: نمایش/پنهان‌کردن همه‌ی علامت‌های راهنمای برنامه.
 * فقط در صفحه‌ای دیده می‌شود که دست‌کم یک علامت راهنما ([HelpButton]) داشته باشد؛ در صفحه‌های بدون راهنما پنهان است.
 */
class HelpToggle @JvmOverloads constructor(c: Context, attrs: AttributeSet? = null) : AppCompatImageView(c, attrs) {
    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
        if (key == HelpState.KEY) post { paint() }
    }

    /** صفحه‌ی بدون هیچ علامت راهنما، دکمه‌ی راهنما هم نمی‌خواهد */
    private val layoutListener = android.view.ViewTreeObserver.OnGlobalLayoutListener { syncVisibility() }

    private fun hasHelpButton(v: View): Boolean {
        if (v is HelpButton) return true
        if (v is ViewGroup) for (i in 0 until v.childCount) if (hasHelpButton(v.getChildAt(i))) return true
        return false
    }

    private fun syncVisibility() {
        val want = if (hasHelpButton(rootView)) View.VISIBLE else View.GONE
        if (visibility != want) visibility = want
    }

    init {
        setImageResource(R.drawable.ic_help_q)
        val d = resources.displayMetrics.density
        val pad = (8 * d).toInt()
        setPadding(pad, pad, pad, pad)
        isClickable = true
        isFocusable = true
        contentDescription = lx("نمایش یا پنهان‌کردن راهنماها")
        setOnClickListener {
            val on = HelpState.toggle(context)
            android.widget.Toast.makeText(
                context,
                if (on) lx("راهنماها نمایش داده می‌شوند") else lx("راهنماها پنهان شدند"),
                android.widget.Toast.LENGTH_SHORT
            ).show()
        }
        paint()
    }

    private fun paint() {
        val on = HelpState.on(context)
        val bg = if (on) Palettes.brand(context) else Palettes.container(context)
        val fg = if (on) Palettes.onBrand(context) else Palettes.onContainer(context)
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(bg) }
        imageTintList = ColorStateList.valueOf(fg)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        paint()
        HelpState.prefs(context).registerOnSharedPreferenceChangeListener(listener)
        viewTreeObserver.addOnGlobalLayoutListener(layoutListener)
        post { syncVisibility() }
    }

    override fun onDetachedFromWindow() {
        HelpState.prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
        if (viewTreeObserver.isAlive) viewTreeObserver.removeOnGlobalLayoutListener(layoutListener)
        super.onDetachedFromWindow()
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        if (visibility == View.VISIBLE) paint()
    }

    companion object {
        fun create(c: Context): HelpToggle {
            val d = c.resources.displayMetrics.density
            return HelpToggle(c).apply { layoutParams = android.widget.LinearLayout.LayoutParams((40 * d).toInt(), (40 * d).toInt()) }
        }
    }
}
