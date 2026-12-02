package ir.smsforward

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.util.AttributeSet
import androidx.appcompat.widget.AppCompatImageView

/** علامت سؤال ثابت و هم‌رنگ تم (دایره‌ی کم‌رنگ + علامت پررنگ)؛ راهنمای همان بخش را باز می‌کند. */
class HelpButton @JvmOverloads constructor(c: Context, attrs: AttributeSet? = null, def: Int = 0) : AppCompatImageView(c, attrs, def) {
    var topic: String = ""
    var light: Boolean = false
        set(v) { field = v; applyColors() }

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
        setOnClickListener { Help.open(context, topic) }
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
    }
}
