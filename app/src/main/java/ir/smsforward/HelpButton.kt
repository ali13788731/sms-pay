package ir.smsforward

import android.animation.ValueAnimator
import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.appcompat.widget.AppCompatImageView

/** علامت سؤال انیمیشنی (تپش آرام) که راهنمای کامل همان بخش را در یک صفحه‌ی متحرک باز می‌کند. */
class HelpButton @JvmOverloads constructor(c: Context, attrs: AttributeSet? = null, def: Int = 0) : AppCompatImageView(c, attrs, def) {
    var topic: String = ""
    var light: Boolean = false
        set(v) {
            field = v
            imageTintList = ColorStateList.valueOf(if (v) 0xFFFFFFFF.toInt() else Ui(context).color(R.color.brand))
        }
    private var pulse: ValueAnimator? = null

    init {
        var lightAttr = false
        if (attrs != null) {
            val t = c.obtainStyledAttributes(attrs, R.styleable.HelpButton)
            topic = t.getString(R.styleable.HelpButton_helpTopic).orEmpty()
            lightAttr = t.getBoolean(R.styleable.HelpButton_helpLight, false)
            t.recycle()
        }
        setImageResource(R.drawable.ic_help)
        light = lightAttr
        val pad = (3 * resources.displayMetrics.density).toInt()
        setPadding(pad, pad, pad, pad)
        contentDescription = lx("راهنما")
        isClickable = true
        isFocusable = true
        setBackgroundResource(android.R.color.transparent)
        setOnClickListener {
            animate().rotationBy(360f).setDuration(380).start()
            Help.open(context, topic)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        pulse?.cancel()
        pulse = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 950
            startDelay = (Math.random() * 700).toLong()
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                val v = it.animatedValue as Float
                scaleX = 1f + 0.16f * v
                scaleY = 1f + 0.16f * v
                alpha = 0.78f + 0.22f * v
            }
            start()
        }
    }

    override fun onDetachedFromWindow() {
        pulse?.cancel()
        pulse = null
        super.onDetachedFromWindow()
    }
}
