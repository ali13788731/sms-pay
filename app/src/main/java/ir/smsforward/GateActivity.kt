package ir.smsforward

import android.content.Intent
import android.net.Uri
import android.os.CountDownTimer
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.ScrollView
import androidx.activity.OnBackPressedCallback
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/** تصمیم این‌که بعد از صفحه‌ی شروع، صفحه‌ی بررسی اشتراک نشان داده شود یا نه. */
object Gate {
    /** نصب تازه (هنوز هیچ‌وقت بررسی نشده) یا کاربر بدون اشتراک: هر اجرای تازه */
    fun shouldShow(c: android.content.Context): Boolean {
        val a = Adv(c)
        return true // هر اجرای تازه: ابتدا اشتراک از بازار بررسی می‌شود
    }
}

/**
 * صفحه‌ی بررسی اشتراک. بلافاصله بعد از نصب (و هر اجرای تازه برای کاربر بدون اشتراک) از کافه‌بازار می‌پرسد:
 * اگر اشتراک فعال بود، خوش‌آمد می‌گوید و ادامه می‌دهد؛ اگر نبود، مقایسه‌ی نسخه‌ی رایگان و ویژه و خرید را نشان می‌دهد.
 * ادامه‌ی رایگان فقط بعد از چند ثانیه فعال می‌شود (و اگر [FreeTier.HARD_LOCK] روشن باشد اصلاً وجود ندارد).
 */
class GateActivity : BaseActivity() {

    private lateinit var content: LinearLayout
    private lateinit var frame: android.widget.FrameLayout
    override val rootView: View get() = frame
    private val ui by lazy { Ui(this) }
    private var timer: CountDownTimer? = null
    private var plan = Plan.YEARLY
    private var moved = false
    private var busy = false

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val u = ui
        frame = android.widget.FrameLayout(this).apply { setBackgroundColor(u.color(R.color.bg)) }
        val scroll = ScrollView(this).apply { clipToPadding = false }
        content = u.column(20)
        scroll.addView(content)
        frame.addView(scroll)
        setContentView(frame)
        ViewCompat.setOnApplyWindowInsetsListener(frame) { _, insets ->
            val s = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            scroll.updatePadding(top = s.top, bottom = s.bottom)
            insets
        }
        // برگشت: خروج از برنامه (دور زدن صفحه با برگشت ممکن نیست)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = finishAffinity()
        })
        check()
    }

    override fun onDestroy() {
        timer?.cancel()
        super.onDestroy()
    }

    // ------------------------------------------------------------------ مراحل

    private fun check() {
        if (!Integrity.ok(this)) return showTamper()
        showChecking()
        LicenseManager.refresh(this) { o ->
            if (isFinishing || isDestroyed) return@refresh
            Adv(this).gateShownAt = System.currentTimeMillis()
            Premium.reconcile(this)
            when {
                Premium.isActive(this) -> showWelcome()
                o == LicenseManager.Outcome.ERROR -> showError()
                else -> showPaywall()
            }
        }
        LicenseManager.refreshPlans(this, true) { if (!isFinishing && !isDestroyed && !moved) Unit }
    }

    private fun clear() {
        timer?.cancel()
        content.removeAllViews()
        content.gravity = android.view.Gravity.NO_GRAVITY
    }

    private fun logo(u: Ui) {
        content.addView(u.text("📨", 44f, false, R.color.on_surface, true))
        content.addView(u.text(getString(R.string.app_name), 22f, true, R.color.brand, true))
    }

    private fun showChecking() {
        clear()
        val u = ui
        content.addView(u.space(120))
        logo(u)
        content.addView(u.space(24))
        content.addView(ProgressBar(this).apply {
            layoutParams = LinearLayout.LayoutParams(u.dp(48), u.dp(48)).apply { gravity = android.view.Gravity.CENTER_HORIZONTAL }
        })
        content.addView(u.space(16))
        content.addView(u.text("در حال بررسی اشتراک شما در کافه‌بازار…", 15f, true, R.color.on_surface, true))
        content.addView(u.hint("چند ثانیه صبر کنید").apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
    }

    private fun showWelcome() {
        clear()
        val u = ui
        content.addView(u.space(56))
        content.addView(u.text("🎉", 64f, false, R.color.on_surface, true))
        content.addView(u.text("از اشتراک شما سپاسگزاریم!", 23f, true, R.color.brand, true).apply { setPadding(0, u.dp(10), 0, u.dp(4)) })
        content.addView(u.body("اشتراک شما در کافه‌بازار تأیید شد و همه‌ی امکانات ویژه برایتان فعال است. حمایت شما به ادامه‌ی توسعه‌ی برنامه کمک می‌کند.")
            .apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
        content.addView(u.space(18))
        content.addView(u.card(R.color.premium_container, R.color.premium) {
            addView(u.text("👑 اشتراک فعال", 16f, true, R.color.on_premium_container, true))
            Countdown.remaining(this@GateActivity)?.let {
                addView(u.text("زمان باقی‌مانده: " + Countdown.format(this@GateActivity, it), 14f, false, R.color.on_premium_container, true))
            }
            addView(u.space(6))
            listOf("ارسال به تلگرام، بله، ایتا، ایمیل و …", "فیلتر هوشمند و زمان‌بندی", "داشبورد، مدیریت مالی و پشتیبان‌گیری", "بدون سقف روزانه")
                .forEach { addView(u.text("✓ $it", 13.5f, false, R.color.on_premium_container)) }
        })
        content.addView(u.button("شروع") { proceed() }.apply {
            minimumHeight = u.dp(58)
            textSize = 17f
        })
    }

    private fun showError() {
        clear()
        val u = ui
        content.addView(u.space(80))
        content.addView(u.text("⚠️", 48f, false, R.color.on_surface, true))
        val noBazaar = !LicenseManager.bazaarInstalled(this)
        content.addView(u.text(if (noBazaar) "کافه‌بازار روی این گوشی نصب نیست" else "بررسی اشتراک انجام نشد", 19f, true, R.color.on_surface, true))
        content.addView(u.body(
            if (noBazaar) "اشتراک فقط از طریق کافه‌بازار قابل بررسی و خرید است. بازار را نصب کنید و دوباره امتحان کنید."
            else "اینترنت گوشی یا برنامه‌ی کافه‌بازار پاسخ نداد. اتصال را بررسی کنید و دوباره امتحان کنید. اگر قبلاً اشتراک تأییدشده داشتید تا ۷ روز بدون اینترنت هم کار می‌کند."
        ).apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
        content.addView(u.button("تلاش دوباره") { check() })
        if (noBazaar) content.addView(u.button("نصب کافه‌بازار", false) { openBazaarSite() })
        addContinueFree(u)
    }

    private fun showTamper() {
        clear()
        val u = ui
        content.addView(u.space(100))
        content.addView(u.text("⛔", 52f, false, R.color.error, true))
        content.addView(u.text("این نسخه‌ی برنامه معتبر نیست", 20f, true, R.color.error, true))
        content.addView(u.body("به‌نظر می‌رسد این نسخه دست‌کاری شده یا از منبع غیررسمی نصب شده است. برای امنیت، امکانات ویژه غیرفعال است. نسخه‌ی اصلی را از کافه‌بازار نصب کنید.").apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
        content.addView(u.button("باز کردن کافه‌بازار") { openBazaarSite() })
        addContinueFree(u)
    }

    private fun showPaywall() {
        clear()
        val u = ui
        content.addView(u.space(8))
        logo(u)
        content.addView(u.text("اشتراک شما پیدا نشد", 17f, true, R.color.on_surface, true).apply { setPadding(0, u.dp(8), 0, 0) })
        content.addView(u.body("با اشتراک، انتقال پیامک حرفه‌ای می‌شود؛ بدون اشتراک فقط نسخه‌ی رایگانِ محدود کار می‌کند.").apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
        content.addView(u.space(12))

        // مقایسه‌ی رایگان و ویژه
        content.addView(u.card {
            addView(compareRow(u, "", "رایگان", "ویژه", true))
            listOf(
                Triple("پیام در روز", "${Fa.num(FreeTier.DAILY_LIMIT)} پیام", "نامحدود"),
                Triple("قانون فعال", "۱ قانون", "نامحدود"),
                Triple("تلگرام، بله، ایتا، روبیکا", "—", "✓"),
                Triple("وب‌هوک، ایمیل، ntfy", "—", "✓"),
                Triple("فیلتر متن/Regex و زمان‌بندی", "—", "✓"),
                Triple("استخراج کد تأیید و مبلغ", "—", "✓"),
                Triple("صف تلاش مجدد خودکار", "—", "✓"),
                Triple("کنترل با پیامک، اعلان برنامه‌ها", "—", "✓"),
                Triple("مدیریت مالی و داشبورد", "—", "✓"),
                Triple("قفل برنامه و پشتیبان‌گیری", "—", "✓")
            ).forEach { addView(compareRow(u, it.first, it.second, it.third, false)) }
        })

        // انتخاب طرح
        val planBox = u.column()
        content.addView(planBox)
        fun renderPlans() {
            planBox.removeAllViews()
            Plan.values().sortedByDescending { it == Plan.YEARLY }.forEach { p ->
                val info = p.info(this)
                val sel = plan == p
                planBox.addView(u.card(
                    fill = if (sel) R.color.premium_container else R.color.surface,
                    stroke = if (sel) R.color.premium else R.color.outline_variant
                ) {
                    val r = u.row()
                    r.addView(u.weight(u.column().apply {
                        addView(u.text(info.title, 16f, true, if (sel) R.color.on_premium_container else R.color.on_surface))
                        addView(u.hint(info.description.ifBlank { getString(R.string.sub_days, Fa.num(info.days)) }))
                    }))
                    r.addView(u.text(info.priceText, 15f, true, if (sel) R.color.on_premium_container else R.color.on_surface).apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    })
                    addView(r)
                    if (p == Plan.YEARLY) Plan.yearlySavingPercent(this@GateActivity)?.let {
                        addView(u.pill("${Fa.num(it)}٪ ارزان‌تر از ماهانه"))
                    }
                }.apply { setOnClickListener { plan = p; renderPlans() } })
            }
        }
        renderPlans()

        val status = u.text("", 13f, false, R.color.error, true)
        content.addView(status)
        content.addView(u.premiumButton("خرید اشتراک از کافه‌بازار") {
            if (busy) return@premiumButton
            startSubscribe(plan,
                onConnecting = { busy = true; status.setTextColor(u.color(R.color.brand)); status.text = "در حال اتصال به کافه‌بازار…" },
                onResult = { r ->
                    busy = false
                    if (r == SubscribeController.Result.SUCCESS) showWelcome()
                    else {
                        status.setTextColor(u.color(R.color.error))
                        status.text = when (r) {
                            SubscribeController.Result.CANCELLED -> getString(R.string.lic_cancelled)
                            SubscribeController.Result.NO_BAZAAR -> getString(R.string.prem_no_bazaar)
                            SubscribeController.Result.NO_KEY -> getString(R.string.lic_sub_error_key)
                            else -> getString(R.string.prem_failed)
                        }
                    }
                })
        })
        content.addView(u.button("قبلاً خریده‌ام؛ بررسی دوباره", false) { check() })
        content.addView(u.hint("پرداخت کامل داخل کافه‌بازار انجام می‌شود و هر زمان از همان‌جا قابل لغو است.").apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
        addContinueFree(u)
    }

    private fun compareRow(u: Ui, a: String, b: String, c: String, head: Boolean): View = u.row().apply {
        setPadding(0, u.dp(5), 0, u.dp(5))
        val col = if (head) R.color.brand else R.color.on_surface
        addView(u.weight(u.text(a, 13f, head, col), 2.2f))
        addView(u.weight(u.text(b, 13f, head, if (head) R.color.on_surface_variant else R.color.on_surface_variant, true), 1f))
        addView(u.weight(u.text(c, 13f, true, if (head) R.color.premium else R.color.success, true), 1f))
    }

    /** ادامه‌ی رایگان: بعد از چند ثانیه فعال می‌شود تا کاربر پیشنهاد را ببیند. با HARD_LOCK اصلاً نیست. */
    private fun addContinueFree(u: Ui) {
        if (FreeTier.HARD_LOCK) {
            content.addView(u.space(8))
            content.addView(u.hint("برای استفاده از برنامه اشتراک لازم است.").apply { textAlignment = View.TEXT_ALIGNMENT_CENTER })
            return
        }
        val btn = u.button("ادامه با نسخه‌ی رایگان", false) { proceed() }
        btn.isEnabled = false
        content.addView(btn)
        timer = object : CountDownTimer(5000, 1000) {
            override fun onTick(ms: Long) { btn.text = "ادامه با نسخه‌ی رایگان (${Fa.num((ms / 1000 + 1).toInt())})" }
            override fun onFinish() { btn.text = "ادامه با نسخه‌ی رایگان"; btn.isEnabled = true }
        }.start()
    }

    private fun openBazaarSite() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("bazaar://details?id=$packageName")))
        } catch (e: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://cafebazaar.ir/app/$packageName")))
            } catch (e2: Exception) {
                snack(R.string.upd_no_browser)
            }
        }
    }

    private fun proceed() {
        if (moved || isFinishing) return
        moved = true
        startActivity(Intent(this, MainActivity::class.java))
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        finish()
    }
}
