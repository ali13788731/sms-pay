package ir.smsforward

import android.Manifest
import android.animation.ValueAnimator
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * آموزش چندمرحله‌ای و انیمیشنی که فقط بار اول (بعد از نصب) نشان داده می‌شود.
 * صفحه‌ی اول انتخاب زبان است (با همان ظاهر ویزارد)، و آخرین مرحله اجازه‌ی اعلان‌ها را می‌گیرد؛
 * دسترسی‌های پیامک هر وقت لازم شد و با توضیح کلی گرفته می‌شود.
 */
class OnboardingActivity : RtlActivity() {

    private class Page(
        @DrawableRes val icon: Int,
        @StringRes val title: Int,
        @StringRes val desc: Int,
        val isLang: Boolean = false
    )

    private val pages = listOf(
        Page(R.drawable.ic_message, R.string.onb_t0, R.string.onb_d0, isLang = true),
        Page(R.drawable.ic_send, R.string.onb_t1, R.string.onb_d1),
        Page(R.drawable.ic_rules, R.string.onb_t2, R.string.onb_d2),
        Page(R.drawable.ic_tools, R.string.onb_t3, R.string.onb_d3),
        Page(R.drawable.ic_shield, R.string.onb_t4, R.string.onb_d4),
        Page(R.drawable.ic_bell, R.string.onb_t5, R.string.onb_d5)
    )

    private var index = 0
    private lateinit var stage: FrameLayout
    private lateinit var dots: LinearLayout
    private lateinit var btnNext: com.google.android.material.button.MaterialButton
    private lateinit var skip: android.widget.TextView
    private var current: View? = null
    private val pulses = ArrayList<ValueAnimator>()

    private val notifLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { finishOnboarding() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        index = (savedInstanceState?.getInt(STATE_INDEX, 0) ?: 0).coerceIn(0, pages.lastIndex)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        val u = Ui(this)
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            setPadding(u.dp(24), 0, u.dp(24), 0)
        }
        skip = u.text(getString(R.string.onb_skip), 14f, true, R.color.on_brand).apply {
            setTextColor(0xCCFFFFFF.toInt())
            textAlignment = View.TEXT_ALIGNMENT_VIEW_END
            setPadding(u.dp(8), u.dp(16), u.dp(8), u.dp(8))
            setOnClickListener { askNotificationsThenFinish() }
        }
        stage = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f) }
        dots = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = u.dp(18) }
        }
        btnNext = com.google.android.material.button.MaterialButton(this).apply {
            isAllCaps = false
            cornerRadius = u.dp(16)
            minimumHeight = u.dp(54)
            backgroundTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
            setTextColor(0xFF3A1A9E.toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { bottomMargin = u.dp(24) }
            setOnClickListener { next() }
        }
        root.addView(skip)
        root.addView(stage)
        root.addView(dots)
        root.addView(btnNext)
        setContentView(root)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            root.updatePadding(top = bars.top, bottom = bars.bottom)
            insets
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (index > 0) show(index - 1, false) else finishAffinity()
            }
        })
        show(index, true, animate = savedInstanceState == null)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(STATE_INDEX, index)
    }

    override fun onDestroy() {
        pulses.forEach { it.cancel() }
        super.onDestroy()
    }

    private fun next() {
        if (index < pages.size - 1) {
            show(index + 1, true)
            return
        }
        askNotificationsThenFinish()
    }

    /** اجازه‌ی اعلان‌ها (فقط اندروید ۱۳ به بعد)، بعد ورود به برنامه؛ هم با «شروع» و هم با «رد کردن». */
    private fun askNotificationsThenFinish() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else finishOnboarding()
    }

    private fun finishOnboarding() {
        if (isFinishing) return
        Prefs(this).onboarded = true
        startActivity(Intent(this, MainActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }

    private fun show(i: Int, forward: Boolean, animate: Boolean = true) {
        val u = Ui(this)
        index = i
        val dir = (if (Loc.isRtl) -1 else 1) * (if (forward) 1 else -1)
        val shift = dir * u.dp(70).toFloat()
        pulses.forEach { it.cancel() }
        pulses.clear()

        val old = current
        val page = build(pages[i], u)
        stage.addView(page)
        if (animate) {
            page.alpha = 0f
            page.translationX = shift
            page.animate().alpha(1f).translationX(0f).setDuration(380).setInterpolator(DecelerateInterpolator()).start()
            old?.animate()?.alpha(0f)?.translationX(-shift)?.setDuration(260)?.withEndAction { stage.removeView(old) }?.start()
        } else {
            if (old != null) stage.removeView(old)
        }
        current = page

        val last = i == pages.size - 1
        btnNext.setText(if (last) R.string.onb_start else R.string.onb_next)
        skip.visibility = if (last) View.INVISIBLE else View.VISIBLE
        buildDots(u)
    }

    private fun buildDots(u: Ui) {
        dots.removeAllViews()
        pages.indices.forEach { n ->
            dots.addView(View(this).apply {
                val on = n == index
                layoutParams = LinearLayout.LayoutParams(u.dp(if (on) 26 else 8), u.dp(8)).apply { marginStart = u.dp(4); marginEnd = u.dp(4) }
                background = GradientDrawable().apply { cornerRadius = u.dp(4).toFloat(); setColor(if (on) 0xFFFFFFFF.toInt() else 0x55FFFFFF) }
            })
        }
    }

    private fun build(p: Page, u: Ui): View {
        val scroll = ScrollView(this).apply {
            isFillViewport = true
            isVerticalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        val artDp = if (p.isLang) 152 else 200
        val ringDp = if (p.isLang) 96 else 120
        val discDp = if (p.isLang) 86 else 112
        val iconDp = if (p.isLang) 42 else 54

        val art = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(u.dp(artDp), u.dp(artDp)) }
        // دو حلقه‌ی تپنده پشت آیکون
        listOf(0L, 700L).forEach { delay ->
            val ring = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(u.dp(ringDp), u.dp(ringDp), Gravity.CENTER)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(0x00FFFFFF)
                    setStroke(u.dp(2), 0xAAFFFFFF.toInt())
                }
            }
            art.addView(ring)
            pulses += ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 1800
                startDelay = delay
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener {
                    val f = it.animatedValue as Float
                    ring.scaleX = 1f + f * 0.65f
                    ring.scaleY = 1f + f * 0.65f
                    ring.alpha = 1f - f
                }
                start()
            }
        }
        val disc = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(u.dp(discDp), u.dp(discDp), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x33FFFFFF) }
            addView(ImageView(context).apply {
                setImageResource(p.icon)
                imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                layoutParams = FrameLayout.LayoutParams(u.dp(iconDp), u.dp(iconDp), Gravity.CENTER)
            })
        }
        art.addView(disc)
        disc.scaleX = 0.6f
        disc.scaleY = 0.6f
        disc.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).start()

        col.addView(art)
        col.addView(u.text(getString(p.title), 24f, true, R.color.on_brand, true).apply {
            setTextColor(0xFFFFFFFF.toInt()); setPadding(0, u.dp(if (p.isLang) 14 else 20), 0, u.dp(10))
        })
        col.addView(u.text(getString(p.desc), 15.5f, false, R.color.on_brand, true).apply { setTextColor(0xDDFFFFFF.toInt()) })

        if (p.isLang) {
            val options = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LOCALE
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { topMargin = u.dp(22) }
            }
            renderLangOptions(options, u)
            col.addView(options)
        }

        scroll.addView(col)
        return scroll
    }

    /** گزینه‌های انتخاب زبان با همان ظاهر شیشه‌ای/سفید ویزارد */
    private fun renderLangOptions(box: LinearLayout, u: Ui) {
        box.removeAllViews()
        val currentLang = Prefs(this).lang
        val choices = listOf(
            0 to R.string.lang_auto,
            1 to R.string.lang_fa,
            2 to R.string.lang_en
        )
        choices.forEach { (mode, labelRes) ->
            val selected = currentLang == mode
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutDirection = View.LAYOUT_DIRECTION_LOCALE
                isClickable = true
                isFocusable = true
                minimumHeight = u.dp(52)
                setPadding(u.dp(18), u.dp(12), u.dp(18), u.dp(12))
                background = GradientDrawable().apply {
                    cornerRadius = u.dp(16).toFloat()
                    if (selected) {
                        setColor(0xFFFFFFFF.toInt())
                    } else {
                        setColor(0x26FFFFFF)
                        setStroke(u.dp(1), 0x66FFFFFF)
                    }
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = u.dp(10) }
                setOnClickListener {
                    val prefs = Prefs(this@OnboardingActivity)
                    if (prefs.lang == mode) return@setOnClickListener
                    val before = Loc.effective(this@OnboardingActivity)
                    prefs.lang = mode
                    Loc.apply(this@OnboardingActivity)
                    if (Loc.effective(this@OnboardingActivity) == before) {
                        renderLangOptions(box, u)
                    }
                }
            }
            row.addView(u.text(getString(labelRes), 15.5f, selected, R.color.on_brand).apply {
                setTextColor(if (selected) 0xFF3A1A9E.toInt() else 0xFFFFFFFF.toInt())
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            if (selected) {
                row.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_check)
                    imageTintList = android.content.res.ColorStateList.valueOf(0xFF3A1A9E.toInt())
                    layoutParams = LinearLayout.LayoutParams(u.dp(22), u.dp(22)).apply { marginStart = u.dp(8) }
                    importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                })
            }
            box.addView(row)
        }
    }

    companion object {
        private const val STATE_INDEX = "idx"
    }
}
