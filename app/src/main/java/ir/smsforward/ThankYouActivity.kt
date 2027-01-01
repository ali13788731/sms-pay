package ir.smsforward

import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Paint
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.LinearLayout
import kotlin.random.Random

/** صفحه‌ی تشکر، یک بار برای هر خرید یا بازیابی اشتراک */
object ThankYou {
    private fun sp(c: Context) = c.applicationContext.getSharedPreferences("thanks", Context.MODE_PRIVATE)
    fun mark(c: Context, order: String) = sp(c).edit().putString("order", order).apply()
    fun maybeShow(c: Context) {
        val order = sp(c).getString("order", null) ?: return
        if (order == sp(c).getString("shown", null) || !Premium.isActive(c)) return
        sp(c).edit().putString("shown", order).apply()
        c.startActivity(Intent(c, ThankYouActivity::class.java))
    }
}

class ThankYouActivity : BaseActivity() {
    private lateinit var frame: FrameLayout
    override val rootView: View get() = frame
    private var anim: ValueAnimator? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val u = Ui(this)
        frame = FrameLayout(this).apply { setBackgroundColor(u.color(R.color.bg)) }
        val col = u.column(32).apply { gravity = Gravity.CENTER }
        col.addView(u.text("👑", 96f, center = true))
        col.addView(u.text(lx("از خرید اشتراک متشکریم!"), 26f, true, center = true))
        col.addView(u.text(lx("اشتراک شما فعال شد و همه‌ی امکانات ویژه باز است. 💚"), 16f, center = true))
        col.addView(u.space(24))
        col.addView(u.button(lx("بزن بریم")) { finish() })
        val confetti = object : View(this) {
            var t = 0f
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val bits = List(90) { FloatArray(3) { Random.nextFloat() } }
            private val colors = intArrayOf(u.color(R.color.premium), u.color(R.color.success), u.color(R.color.error), u.color(R.color.on_warn_container))
            override fun onDraw(canvas: Canvas) {
                bits.forEachIndexed { i, b ->
                    paint.color = colors[i % colors.size]
                    val y = ((b[1] + t * (1 + i % 3)) % 1f) * height
                    canvas.save()
                    canvas.rotate(t * 360 * (1 + i % 2) + b[2] * 360, b[0] * width, y)
                    canvas.drawRect(b[0] * width, y, b[0] * width + u.dp(6), y + u.dp(11), paint)
                    canvas.restore()
                }
            }
        }
        frame.addView(col, FrameLayout.LayoutParams(-1, -1))
        frame.addView(confetti, FrameLayout.LayoutParams(-1, -1))
        confetti.isClickable = false
        setContentView(frame)
        for (i in 0 until col.childCount) col.getChildAt(i).apply {
            alpha = 0f; scaleX = 0.3f; scaleY = 0.3f
            animate().alpha(1f).scaleX(1f).scaleY(1f).setStartDelay(i * 180L).setDuration(600)
                .setInterpolator(OvershootInterpolator()).start()
        }
        anim = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 5000
            repeatCount = ValueAnimator.INFINITE
            interpolator = android.view.animation.LinearInterpolator()
            addUpdateListener { confetti.t = it.animatedValue as Float; confetti.invalidate() }
            start()
        }
    }

    override fun onDestroy() { anim?.cancel(); super.onDestroy() }
}
