package ir.smsforward

import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout

/** صفحه‌ی «وضعیت ارسال»: صف زنده و نتیجه‌ی هر مقصد */
class DeliveryActivity : PageActivity() {
    override val pageTitle: String get() = lx("وضعیت ارسال")
    override val rebuildOnResume: Boolean = false

    private var filter = 0 // 0 همه، 1 منتظر، 2 ناموفق، 3 رسیده
    private var page = 0
    private var animate = true
    private var shown = ""
    private var list: LinearLayout? = null
    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 3_000)
        }
    }

    override fun onResume() {
        super.onResume()
        if (!Premium.isActive(this)) { finish(); return }
        shown = ""
        handler.post(ticker)
    }

    override fun onPause() {
        handler.removeCallbacks(ticker)
        super.onPause()
    }

    override fun build(col: LinearLayout) {
        list = ui.column().also { col.addView(it) }
        shown = ""
        animate = true
        render()
    }

    private fun go(f: Int, p: Int) { filter = f; page = p; shown = ""; animate = true; render() }

    private fun round(color: Int, radius: Int) = android.graphics.drawable.GradientDrawable().apply {
        setColor(color); cornerRadius = ui.dp(radius).toFloat()
    }

    private fun tint(res: Int, alpha: Int = 32) = androidx.core.graphics.ColorUtils.setAlphaComponent(ui.color(res), alpha)

    private fun tile(i: Int, icon: String, label: String, n: Int, color: Int) = ui.column(8).apply {
        gravity = android.view.Gravity.CENTER
        background = round(tint(color, if (filter == i) 70 else 24), 18).apply {
            if (filter == i) setStroke(ui.dp(2), ui.color(color))
        }
        addView(ui.text(icon, 18f, center = true))
        addView(ui.text(Fa.num(n), 20f, true, color, true))
        addView(ui.text(label, 11f, center = true))
        layoutParams = LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(ui.dp(3), 0, ui.dp(3), ui.dp(12)) }
        setOnClickListener { go(i, 0) }
    }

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
        host.addView(u.row().apply {
            addView(tile(0, "📨", lx("همه"), n[0], R.color.on_surface))
            addView(tile(1, "⏳", lx("منتظر"), n[1], R.color.on_warn_container))
            addView(tile(2, "⚠️", lx("ناموفق"), n[2], R.color.error))
            addView(tile(3, "✅", lx("ارسال‌شده"), n[3], R.color.success))
        })
        host.addView(u.hint((if (online) "🟢 " + lx("اینترنت وصل است") else "🔴 " + lx("اینترنت قطع است"))))
        if (n[1] >= 2) host.addView(u.button(lx("تلاش دوباره‌ی همه‌ی منتظرها")) { retryAll() })
        if (n[0] - n[1] >= 2) host.addView(u.button(lx("پاک کردن تمام‌شده‌ها"), false) { Delivery.clearFinished(this); go(filter, 0) })
        host.addView(u.space(12))
        if (msgs.isEmpty()) host.addView(u.text("📭\n" + lx("موردی نیست."), 18f, center = true))
        msgs.forEachIndexed { index, m ->
            val card = u.card {
                addView(u.text(m.sender.ifBlank { "؟" }, 16f, true))
                addView(u.hint(Fa.dateTime(m.time)))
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
            host.addView(card)
            if (animate) {
                card.alpha = 0f
                card.translationY = u.dp(40).toFloat()
                card.animate().alpha(1f).translationY(0f).setStartDelay(index * 60L).setDuration(350).start()
            }
        }
        animate = false
        if (pages > 1) {
            if (page > 0) host.addView(u.button(lx("صفحه‌ی قبل"), false) { go(filter, page - 1) })
            host.addView(u.text(getString(R.string.log_page, Fa.num(page + 1), Fa.num(pages)), center = true))
            if (page < pages - 1) host.addView(u.button(lx("صفحه‌ی بعد"), false) { go(filter, page + 1) })
        }
    }
}
