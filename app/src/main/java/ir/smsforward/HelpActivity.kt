package ir.smsforward

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/** صفحه‌ی راهنمای کامل هر بخش: آیکون متحرک، «برای چیست؟»، «چطور کار می‌کند؟»، مثال و نکته. */
class HelpActivity : PageActivity() {
    override val pageTitle: String get() = lx("راهنما")
    override val rebuildOnResume: Boolean = false

    private val topic: HelpTopic? get() = Help.get(intent.getStringExtra(Help.EXTRA).orEmpty())

    override fun build(col: LinearLayout) {
        val u = ui
        val t = topic
        if (t == null) { finish(); return }
        val items = ArrayList<View>()

        // قهرمان: آیکون با حلقه‌ی تپنده و ورود فنری
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setBackgroundResource(R.drawable.bg_hero)
            setPadding(u.dp(20), u.dp(28), u.dp(20), u.dp(24))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = u.dp(14) }
        }
        val badge = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(u.dp(112), u.dp(112)) }
        val ring = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(u.dp(112), u.dp(112), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x26FFFFFF) }
        }
        badge.addView(ring)
        val disc = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(u.dp(76), u.dp(76), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x40FFFFFF) }
            scaleX = 0.2f; scaleY = 0.2f; alpha = 0f
            addView(ImageView(context).apply {
                setImageResource(t.icon)
                imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                layoutParams = FrameLayout.LayoutParams(u.dp(38), u.dp(38), Gravity.CENTER)
            })
        }
        badge.addView(disc)
        disc.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(650).setInterpolator(OvershootInterpolator(2.2f)).start()
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100
            repeatCount = ValueAnimator.INFINITE
            repeatMode = ValueAnimator.REVERSE
            addUpdateListener {
                val v = it.animatedValue as Float
                ring.scaleX = 1f + 0.12f * v; ring.scaleY = 1f + 0.12f * v; ring.alpha = 1f - 0.65f * v
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {})
            start()
            hero.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {}
                override fun onViewDetachedFromWindow(v: View) { cancel() }
            })
        }
        hero.addView(badge)
        hero.addView(u.text(t.title, 20f, true, R.color.on_brand, true).apply { setTextColor(0xFFFFFFFF.toInt()); setPadding(0, u.dp(14), 0, u.dp(6)) })
        hero.addView(u.text(t.short, 14f, false, R.color.on_brand, true).apply { setTextColor(0xE6FFFFFF.toInt()) })
        items += hero

        if (t.premium && !premium()) {
            items += u.card(R.color.warn_container, R.color.warn_container) {
                addView(u.row().apply {
                    gravity = Gravity.CENTER_VERTICAL
                    addView(u.crown(20).apply { visibility = View.VISIBLE })
                    addView(u.text(lx("این بخش ویژه‌ی اشتراک است"), 14f, true, R.color.on_warn_container).apply { setPadding(u.dp(8), 0, 0, 0) })
                })
            }
        }

        items += u.card {
            addView(u.text(lx("این بخش برای چیست؟"), 15f, true))
            addView(u.space(4))
            addView(u.body(t.what))
        }
        items += u.card {
            addView(u.text(lx("چطور کار می‌کند؟"), 15f, true))
            addView(u.space(6))
            t.how.forEachIndexed { i, line ->
                addView(u.row().apply {
                    setPadding(0, u.dp(5), 0, u.dp(5))
                    addView(u.text(Fa.num(i + 1), 12f, true, R.color.on_brand, true).apply {
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(u.color(R.color.brand)) }
                        setTextColor(u.color(R.color.on_brand))
                        layoutParams = LinearLayout.LayoutParams(u.dp(24), u.dp(24)).apply { marginEnd = u.dp(10); topMargin = u.dp(1) }
                        gravity = Gravity.CENTER
                    })
                    addView(u.body(line).apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) })
                })
            }
        }
        if (t.example.isNotBlank()) {
            items += u.card(R.color.brand_container, R.color.brand_container) {
                addView(u.text(lx("مثال"), 15f, true, R.color.on_brand_container))
                addView(u.space(4))
                addView(u.text(t.example, 13.5f, false, R.color.on_brand_container))
            }
        }
        if (t.tip.isNotBlank()) {
            items += u.card(R.color.warn_container, R.color.warn_container) {
                addView(u.text(lx("نکته"), 15f, true, R.color.on_warn_container))
                addView(u.space(4))
                addView(u.text(t.tip, 13.5f, false, R.color.on_warn_container))
            }
        }
        if (t.premium && !premium()) {
            items += u.premiumButton(lx("مشاهده‌ی اشتراک")) { startActivity(Intent(this, SubscriptionActivity::class.java)) }
        }
        items += u.button(lx("متوجه شدم"), false) { finish() }

        items.forEach { col.addView(it) }
        animateIn(items)
    }
}
