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
 * آخرین مرحله اجازه‌ی اعلان‌ها را می‌گیرد؛ دسترسی‌های پیامک هر وقت لازم شد و با توضیح کلی گرفته می‌شود.
 */
class OnboardingActivity : RtlActivity() {

    private class Page(@DrawableRes val icon: Int, @StringRes val title: Int, @StringRes val desc: Int)

    private val pages = listOf(
        Page(R.drawable.ic_message, R.string.onb_lang_t, R.string.onb_lang_d),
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
        // انتخاب زبان صفحه را از نو می‌سازد؛ از همان مرحله ادامه می‌دهیم
        show((savedInstanceState?.getInt(KEY_PAGE) ?: 0).coerceIn(0, pages.size - 1), true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putInt(KEY_PAGE, index)
    }

    /** دو دکمه‌ی زبان، هم‌شکل دکمه‌ی پایین ویزارد: انتخاب‌شده سفید، دیگری کم‌رنگ */
    private fun languageButtons(u: Ui): View {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { topMargin = u.dp(16) }
        }
        val current = Loc.effective(this)
        listOf(Triple("fa", 1, R.string.lang_fa), Triple("en", 2, R.string.lang_en)).forEach { (tag, value, label) ->
            val selected = tag == current
            box.addView(com.google.android.material.button.MaterialButton(this).apply {
                isAllCaps = false
                setText(label)
                cornerRadius = u.dp(16)
                minimumHeight = u.dp(54)
                backgroundTintList = android.content.res.ColorStateList.valueOf(if (selected) 0xFFFFFFFF.toInt() else 0x33FFFFFF)
                setTextColor(if (selected) 0xFF3A1A9E.toInt() else 0xFFFFFFFF.toInt())
                isSelected = selected
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = u.dp(6) }
                setOnClickListener {
                    if (tag == Loc.effective(this@OnboardingActivity)) return@setOnClickListener
                    Prefs(this@OnboardingActivity).lang = value
                    Loc.apply(this@OnboardingActivity)
                }
            })
        }
        return box
    }

    private companion object {
        const val KEY_PAGE = "page"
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

    private fun show(i: Int, forward: Boolean) {
        val u = Ui(this)
        index = i
        val dir = (if (Loc.isRtl) -1 else 1) * (if (forward) 1 else -1)
        val shift = dir * u.dp(70).toFloat()
        pulses.forEach { it.cancel() }
        pulses.clear()

        val old = current
        val page = build(pages[i], u)
        stage.addView(page)
        page.alpha = 0f
        page.translationX = shift
        page.animate().alpha(1f).translationX(0f).setDuration(380).setInterpolator(DecelerateInterpolator()).start()
        old?.animate()?.alpha(0f)?.translationX(-shift)?.setDuration(260)?.withEndAction { stage.removeView(old) }?.start()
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
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        val art = FrameLayout(this).apply { layoutParams = LinearLayout.LayoutParams(u.dp(200), u.dp(200)) }
        // دو حلقه‌ی تپنده پشت آیکون
        listOf(0L, 700L).forEach { delay ->
            val ring = View(this).apply {
                layoutParams = FrameLayout.LayoutParams(u.dp(120), u.dp(120), Gravity.CENTER)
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
            layoutParams = FrameLayout.LayoutParams(u.dp(112), u.dp(112), Gravity.CENTER)
            background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x33FFFFFF) }
            addView(ImageView(context).apply {
                setImageResource(p.icon)
                imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                layoutParams = FrameLayout.LayoutParams(u.dp(54), u.dp(54), Gravity.CENTER)
            })
        }
        art.addView(disc)
        disc.scaleX = 0.6f
        disc.scaleY = 0.6f
        disc.animate().scaleX(1f).scaleY(1f).setDuration(500).setInterpolator(android.view.animation.OvershootInterpolator(1.8f)).start()

        col.addView(art)
        col.addView(u.text(getString(p.title), 24f, true, R.color.on_brand, true).apply {
            setTextColor(0xFFFFFFFF.toInt()); setPadding(0, u.dp(20), 0, u.dp(10))
        })
        col.addView(u.text(getString(p.desc), 15.5f, false, R.color.on_brand, true).apply { setTextColor(0xDDFFFFFF.toInt()) })
        if (p.title == R.string.onb_lang_t) {
            // دو دکمه هم باید در صفحه‌های کوتاه جا شوند
            col.clipChildren = false
            (art.layoutParams as LinearLayout.LayoutParams).apply { topMargin = -u.dp(24); bottomMargin = -u.dp(24) }
            col.addView(languageButtons(u))
        }
        return col
    }
}
