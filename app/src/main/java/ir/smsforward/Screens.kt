package ir.smsforward

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes

/** کارت‌ردیف لمس‌شدنی با آیکون، عنوان و توضیح (برای صفحه‌ی «بیشتر» و صفحه‌ی راهنما). */
internal fun Ui.tapRow(
    @DrawableRes icon: Int, title: CharSequence, hint: CharSequence, locked: Boolean, onClick: () -> Unit
): View = card {
    val r = row()
    r.addView(FrameLayout(c).apply {
        layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { marginEnd = dp(14) }
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(color(R.color.brand_container)) }
        addView(ImageView(c).apply {
            setImageResource(icon)
            imageTintList = android.content.res.ColorStateList.valueOf(color(R.color.on_brand_container))
            layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
        })
    })
    val col = column().apply { layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f) }
    col.addView(text(title, 15f, true))
    if (hint.isNotEmpty()) col.addView(hint(hint))
    r.addView(col)
    if (locked) r.addView(crown(18))
    r.addView(ImageView(c).apply {
        setImageResource(R.drawable.ic_chevron_left)
        layoutParams = LinearLayout.LayoutParams(dp(24), dp(24)).apply { marginStart = dp(6) }
    })
    addView(r)
}.apply {
    isClickable = true
    isFocusable = true
    if (locked) alpha = 0.55f
    setOnClickListener { onClick() }
}

/** ورود نرم و پله‌ای: هر عنصر کمی دیرتر از قبلی از پایین بالا می‌آید. */
internal fun animateIn(views: List<View>, startDelay: Long = 0L) {
    views.forEachIndexed { i, v ->
        val target = v.alpha // کم‌رنگیِ بخش‌های قفل نباید با انیمیشن ورود از بین برود
        v.alpha = 0f
        v.translationY = 28f * v.resources.displayMetrics.density
        v.animate().alpha(target).translationY(0f).setStartDelay(startDelay + i * 70L).setDuration(380)
            .setInterpolator(DecelerateInterpolator()).start()
    }
}

/**
 * زبانه‌ی «بیشتر»: اشتراک، آموزش‌ها، حریم خصوصی، درباره، و در حالت پیشرفته کانال‌ها/داشبورد/مدیریت مالی.
 */
class MoreActivity : PageActivity() {
    override val pageTitle: String get() = getString(R.string.nav_more)
    override val navTab: BottomNav.Tab? = BottomNav.Tab.MORE

    override fun build(col: LinearLayout) {
        val u = ui
        val prem = premium()
        val adv = Prefs(this).advancedMode
        val items = ArrayList<View>()

        // کارت اشتراک
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_hero)
            setPadding(u.dp(20), u.dp(20), u.dp(20), u.dp(20))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = u.dp(14) }
            isClickable = true
            isFocusable = true
            setOnClickListener { openPage(SubscriptionActivity::class.java) }
        }
        hero.addView(u.text(getString(R.string.app_name), 19f, true, R.color.on_brand).apply { setTextColor(0xFFFFFFFF.toInt()) })
        hero.addView(u.text(
            if (prem) lx("اشتراک شما فعال است؛ همه‌ی امکانات باز است.") else lx("با اشتراک همه‌ی امکانات پیشرفته باز می‌شود."),
            13.5f, false, R.color.on_brand
        ).apply { setTextColor(0xE6FFFFFF.toInt()); setPadding(0, u.dp(6), 0, u.dp(12)) })
        hero.addView(u.text(if (prem) lx("اشتراک من") else lx("خرید اشتراک"), 14f, true, R.color.on_brand).apply {
            setTextColor(0xFFFFFFFF.toInt())
            setPadding(u.dp(18), u.dp(9), u.dp(18), u.dp(9))
            background = GradientDrawable().apply { cornerRadius = u.dp(22).toFloat(); setColor(0x33FFFFFF) }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        items += hero

        if (adv) {
            items += u.tapRow(R.drawable.ic_send, lx("کانال‌ها"), lx("تلگرام، بله، ایمیل و…"), !prem) {
                if (prem) openPage(ChannelsActivity::class.java) else showPremium(Feature.CHANNELS)
            }
            items += u.tapRow(R.drawable.ic_history, lx("داشبورد"), lx("نمودار و آمار"), !prem) {
                if (prem) openPage(DashboardActivity::class.java) else showPremium(Feature.TOOLS)
            }
            items += u.tapRow(R.drawable.ic_receipt, lx("مدیریت مالی"), lx("واریز و برداشت"), !prem) {
                if (prem) openPage(FinanceActivity::class.java) else showPremium(Feature.TOOLS)
            }
        }
        items += u.tapRow(R.drawable.ic_book, lx("آموزش‌ها"), lx("قدم‌به‌قدم"), false) { openPage(GuideActivity::class.java) }
        items += u.tapRow(R.drawable.ic_shield, lx("حریم خصوصی"), lx("داده‌ها فقط روی گوشی"), false) { showPrivacy() }
        items += u.tapRow(R.drawable.ic_info, lx("درباره"), lx("نسخه و جدول اشتراک"), false) { openPage(AboutActivity::class.java) }

        items.forEach { col.addView(it) }
        animateIn(items)
    }
}

/**
 * صفحه‌ی راهنمای یک امکان ویژه (به‌جای پنجره‌ی بالاپر): توضیح خوش‌خوان، فهرست بقیه‌ی امکانات
 * و یک دکمه‌ی خرید که صفحه‌ی اشتراک را باز می‌کند.
 */
class PremiumInfoActivity : PageActivity() {
    override val pageTitle: String get() = getString(R.string.pinfo_title)
    override val rebuildOnResume: Boolean = false

    private val feature: Feature? get() = intent.getStringExtra(EXTRA)?.let { n -> Feature.values().firstOrNull { it.name == n } }

    override fun onResume() {
        super.onResume()
        if (premium()) finish() // اشتراک فعال شد؛ این صفحه دیگر لازم نیست
    }

    override fun build(col: LinearLayout) {
        val u = ui
        val f = feature
        val items = ArrayList<View>()

        // قهرمان صفحه: آیکون با حلقه‌ی تپنده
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
        badge.addView(FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(u.dp(76), u.dp(76), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x40FFFFFF) }
            addView(ImageView(context).apply {
                setImageResource(f?.icon ?: R.drawable.ic_crown)
                imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                layoutParams = FrameLayout.LayoutParams(u.dp(38), u.dp(38), Gravity.CENTER)
            })
        })
        ring.animate().scaleX(1.12f).scaleY(1.12f).alpha(0.35f).setDuration(1100).withEndAction(object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed) return
                val grow = ring.scaleX < 1.05f
                ring.animate().scaleX(if (grow) 1.12f else 1f).scaleY(if (grow) 1.12f else 1f)
                    .alpha(if (grow) 0.35f else 1f).setDuration(1100).withEndAction(this).start()
            }
        }).start()
        hero.addView(badge)
        hero.addView(u.text(if (f != null) getString(f.title) else getString(R.string.pinfo_generic_title), 20f, true, R.color.on_brand, true)
            .apply { setTextColor(0xFFFFFFFF.toInt()); setPadding(0, u.dp(14), 0, u.dp(6)) })
        hero.addView(u.text(if (f != null) getString(f.hint) else getString(R.string.prem_subtitle_generic), 14f, false, R.color.on_brand, true)
            .apply { setTextColor(0xE6FFFFFF.toInt()) })
        items += hero

        if (f != null) {
            items += u.card {
                addView(u.text(getString(R.string.pinfo_what), 15f, true))
                addView(u.space(4))
                addView(u.body(getString(f.desc)))
            }
        }

        // بقیه‌ی امکانات اشتراک
        items += u.card {
            addView(u.text(getString(R.string.pinfo_all), 15f, true))
            addView(u.space(6))
            Feature.values().filter { it != f && it != Feature.NOTIF_SRC }.forEach { x ->
                addView(u.row().apply {
                    setPadding(0, u.dp(5), 0, u.dp(5))
                    addView(ImageView(context).apply {
                        setImageResource(R.drawable.ic_check)
                        imageTintList = android.content.res.ColorStateList.valueOf(u.color(R.color.success))
                        layoutParams = LinearLayout.LayoutParams(u.dp(18), u.dp(18)).apply { marginEnd = u.dp(10) }
                    })
                    addView(u.text(getString(x.title), 13.5f, false))
                })
            }
        }

        items += u.premiumButton(getString(R.string.pinfo_buy)) {
            startActivity(Intent(this, SubscriptionActivity::class.java))
            finish()
        }
        items += u.button(getString(R.string.prem_later), false) { finish() }

        items.forEach { col.addView(it) }
        animateIn(items)
    }

    companion object {
        const val EXTRA = "feature"
    }
}
