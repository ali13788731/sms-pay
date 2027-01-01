package ir.smsforward

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.LinearLayout
import androidx.core.view.isVisible
import ir.smsforward.databinding.ActivityDeliveryBinding

/** صفحه‌ی «وضعیت ارسال»: صف زنده و نتیجه‌ی هر مقصد */
class DeliveryActivity : BaseActivity() {
    override val rootView: View get() = b.root
    private lateinit var b: ActivityDeliveryBinding
    private val ui by lazy { Ui(this) }

    private var filter = 0 // 0 همه، 1 منتظر، 2 ناموفق، 3 رسیده
    private var page = 0
    private var animate = true
    private var alignChips = true
    private var shown = ""
    private var list: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 3_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Premium.isActive(this)) { finish(); return }
        b = ActivityDeliveryBinding.inflate(layoutInflater)
        setContentView(b.root)
        setSupportActionBar(b.toolbar)
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        supportActionBar?.title = lx("وضعیت ارسال")
        val nav = BottomNav.create(this, BottomNav.Tab.HOME)
        b.root.addView(nav)
        applyEdgeToEdgeBar(b.root, b.topBar, b.pager, nav)
        list = b.content
        b.headText.text = lx("نتیجه‌ی ارسال هر پیام")
        // ردیف کشویی فیلترها مطابق زبان برنامه (فارسی: از راست به چپ)
        b.statusScroll.startByLanguage()
        b.statusGroup.setOnCheckedStateChangeListener { _, ids ->
            val f = listOf(b.fAll.id, b.fWait.id, b.fFail.id, b.fSent.id).indexOf(ids.firstOrNull())
            if (f >= 0) go(f, 0)
        }
        b.btnPrev.setOnClickListener { go(filter, page - 1) }
        b.btnNext.setOnClickListener { go(filter, page + 1) }
    }

    override fun onSupportNavigateUp(): Boolean {
        finish()
        return true
    }

    override fun onPremiumChanged() {
        if (!Premium.isActive(this)) finish()
    }

    override fun onResume() {
        super.onResume()
        if (!::b.isInitialized) return
        if (!Premium.isActive(this)) { finish(); return }
        shown = ""
        animate = true
        alignChips = true
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    private fun go(f: Int, p: Int) {
        filter = f; page = p; shown = ""; animate = true
        render()
        b.scroll.scrollTo(0, 0)
    }

    private fun round(color: Int, radius: Int) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color); cornerRadius = ui.dp(radius).toFloat()
    }

    private fun tint(res: Int, alpha: Int = 32) = androidx.core.graphics.ColorUtils.setAlphaComponent(ui.color(res), alpha)

    private fun retryAll() {
        Outbox.retryNow(this, 0)
        background { Fallback.run(applicationContext, 8_000L) }
    }

    private fun background(f: () -> Unit) {
        Thread {
            try { f() } catch (e: Exception) { }
            runOnUiThread { shown = ""; render() }
        }.start()
    }

    private fun statusText(l: Delivery.Leg, online: Boolean): Pair<String, Int> {
        val stale = l.status == Delivery.SENDING && System.currentTimeMillis() - l.updated > 10 * 60_000L
        return when {
            stale -> "❔ " + lx("نتیجه‌ای از گوشی نرسید") to R.color.on_warn_container
            l.status == Delivery.SENT -> "✅ " + lx(if (l.sms) "پیامک رفت" else "رسید") to R.color.success
            l.status == Delivery.FAILED -> "❌ " + lx("نرفت") to R.color.error
            l.status == Delivery.SKIPPED -> "➖ " + lx("فرستاده نشد") to R.color.on_surface_variant
            l.status == Delivery.CANCELLED -> "🚫 " + lx("لغو شد") to R.color.on_surface_variant
            l.status == Delivery.HELD -> "⏸ " + lx("پیامک پشتیبان منتظر است") to R.color.on_warn_container
            !l.sms && !online -> "📡 " + lx("منتظر وصل شدن اینترنت") to R.color.on_warn_container
            l.status == Delivery.RETRY -> "🔁 " + lx("منتظر تلاش دوباره") to R.color.on_warn_container
            l.status == Delivery.SENDING -> "⏳ " + lx("در حال ارسال") to R.color.on_warn_container
            else -> "🕓 " + lx("در صف") to R.color.on_warn_container
        }
    }

    private fun render() {
        val host = list ?: return
        val u = ui
        val online = NetState.connected(this)
        Delivery.purge(this)
        val n = IntArray(4) { Delivery.count(this, it) }
        val pages = maxOf(1, (n[filter] + 9) / 10)
        page = page.coerceIn(0, pages - 1)
        val msgs = Delivery.page(this, filter, page, 10)
        val key = "$filter|$page|$online|${n.joinToString()}|" + msgs.joinToString { m -> m.legs.joinToString { "${it.id}:${it.status}:${it.note}" } }
        if (key == shown) return
        shown = key
        host.removeAllViews()
        listOf(b.fAll to "همه", b.fWait to "منتظر", b.fFail to "ناموفق", b.fSent to "ارسال‌شده")
            .forEachIndexed { i, (chip, label) -> chip.text = lx(label) + " (" + Fa.num(n[i]) + ")" }
        // فقط یک بار بعد از باز شدن صفحه؛ تایمر سه‌ثانیه‌ای نباید ردیف را جابه‌جا کند
        if (alignChips) { alignChips = false; b.statusScroll.startByLanguage() }
        supportActionBar?.subtitle = if (online) "🟢 " + lx("اینترنت وصل است") else "🔴 " + lx("اینترنت قطع است")
        if (n[1] >= 2) host.addView(u.button(lx("تلاش دوباره‌ی همه‌ی منتظرها")) { retryAll() })
        if (n[0] - n[1] >= 2) host.addView(u.button(lx("پاک کردن تمام‌شده‌ها"), false) { Delivery.clearFinished(this); go(filter, 0) })
        host.addView(u.space(12))
        if (msgs.isEmpty()) {
            host.addView(android.widget.ImageView(this).apply {
                setImageResource(R.drawable.ic_inbox)
                imageTintList = android.content.res.ColorStateList.valueOf(u.color(R.color.outline))
                layoutParams = LinearLayout.LayoutParams(-1, u.dp(56)).apply { topMargin = u.dp(48) }
            })
            host.addView(u.text(lx("موردی نیست."), center = true).apply { setPadding(0, u.dp(12), 0, 0) })
        }
        msgs.forEachIndexed { index, m ->
            val card = u.card {
                addView(u.text(m.sender.ifBlank { "؟" }, 16f, true))
                addView(u.hint(Fa.dateTime(m.time) + " · " + lx("برای جزئیات بزنید")))
                m.legs.forEach { l ->
                    val (text, color) = statusText(l, online)
                    addView(u.column(12).apply {
                        background = round(tint(color, 24), 14)
                        layoutParams = LinearLayout.LayoutParams(-1, -2).apply { topMargin = u.dp(8) }
                        addView(u.text((if (l.sms) "📱 " else "🌐 ") + l.title, 14f, true))
                        addView(u.text(text, 13f, true, color))
                        addView(u.hint(listOf(l.rule, l.note, Fa.dateTime(l.updated)).filter { it.isNotBlank() }.joinToString(" · ")))
                        if (l.status == Delivery.HELD) {
                            addView(u.button(lx("الان پیامک کن"), false) { background { Fallback.sendNow(applicationContext, l.id) } })
                        } else if (!l.sms && l.status in Delivery.PENDING) {
                            addView(u.button(lx("الان تلاش کن"), false) {
                                Outbox.retryNow(this@DeliveryActivity, l.id)
                                background { Fallback.run(applicationContext, 8_000L) }
                            })
                        }
                        if (l.status == Delivery.HELD || l.status == Delivery.RETRY || (!l.sms && l.status == Delivery.QUEUED)) {
                            addView(u.button(lx("لغو این ارسال"), false) {
                                background {
                                    if (l.status == Delivery.HELD) Fallback.cancel(applicationContext, l.id)
                                    else Outbox.cancel(applicationContext, l.id)
                                }
                            })
                        }
                    })
                }
            }
            card.radius = u.dp(20).toFloat()
            card.setOnClickListener { Details.show(this, Delivery.snapshot(this, msg = m.id)) }
            host.addView(card)
            if (animate) {
                card.alpha = 0f
                card.translationY = u.dp(40).toFloat()
                card.animate().alpha(1f).translationY(0f).setStartDelay(index * 60L).setDuration(350).start()
            }
        }
        animate = false
        b.pager.isVisible = pages > 1
        b.pageText.text = getString(R.string.log_page, Fa.num(page + 1), Fa.num(pages))
        b.btnPrev.isEnabled = page > 0
        b.btnNext.isEnabled = page < pages - 1
    }
}
