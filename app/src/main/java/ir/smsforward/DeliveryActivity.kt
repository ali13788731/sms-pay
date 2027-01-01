package ir.smsforward

import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/** صفحه‌ی «وضعیت ارسال»: صف زنده و نتیجه‌ی هر مقصد */
class DeliveryActivity : PageActivity() {
    override val pageTitle: String get() = lx("وضعیت ارسال")
    override val rebuildOnResume: Boolean = false

    private var filter = 0 // 0 همه، 1 منتظر، 2 ناموفق، 3 رسیده
    private var limit = 30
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
        val u = ui
        col.addView(ChipGroup(this).apply {
            isSingleSelection = true
            isSelectionRequired = true
            listOf(lx("همه"), lx("منتظر"), lx("ناموفق"), lx("ارسال‌شده")).forEachIndexed { i, t ->
                addView(Chip(context).apply {
                    text = t; isCheckable = true; id = android.view.View.generateViewId(); isChecked = i == filter
                    setOnClickListener { filter = i; shown = ""; render() }
                })
            }
        })
        col.addView(u.button(lx("تلاش دوباره‌ی همه‌ی منتظرها"), false) { retryAll() })
        col.addView(u.button(lx("پاک کردن تمام‌شده‌ها"), false) { Delivery.clearFinished(this); shown = ""; render() })
        col.addView(u.space(12))
        list = u.column().also { col.addView(it) }
        shown = ""
        render()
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

    private fun matches(m: Delivery.Msg) = when (filter) {
        1 -> m.legs.any { it.status in Delivery.PENDING }
        2 -> m.legs.any { it.status == Delivery.FAILED }
        3 -> m.legs.any { it.status == Delivery.SENT }
        else -> true
    }

    private fun render() {
        val host = list ?: return
        val u = ui
        val online = NetState.connected(this)
        val all = Delivery.recent(this, limit)
        val msgs = all.filter { matches(it) }
        // فقط وقتی چیزی عوض شده دوباره ساخته می‌شود (بدون پرش صفحه)
        val key = "$filter|$limit|$online|" + msgs.joinToString { m -> m.legs.joinToString { "${it.id}:${it.status}:${it.note}" } }
        if (key == shown) return
        shown = key
        host.removeAllViews()
        host.addView(u.hint(if (online) lx("اینترنت وصل است") else lx("اینترنت قطع است")))
        if (msgs.isEmpty()) host.addView(u.body(lx("موردی نیست.")))
        msgs.forEach { m ->
            host.addView(u.card {
                addView(u.text(m.sender.ifBlank { "؟" }, 15f, true))
                addView(u.hint(Fa.dateTime(m.time)))
                // خلاصه‌ی یک‌خطی: «0912… پیامک رفت · روبیکا منتظر اینترنت»
                addView(u.text(m.legs.joinToString(" · ") { it.title + ": " + statusText(it, online).first }, 13f, true))
                m.legs.forEach { l ->
                    val (text, color) = statusText(l, online)
                    addView(u.space(8))
                    addView(u.text((if (l.sms) "📱 " else "🌐 ") + l.title + " — " + text, 14f, false, color))
                    val detail = listOf(l.rule, l.note, Fa.dateTime(l.updated)).filter { it.isNotBlank() }.joinToString(" · ")
                    addView(u.hint(detail))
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
                }
            })
        }
        if (all.size >= limit) host.addView(u.button(lx("نمایش بیشتر"), false) { limit += 30; shown = ""; render() })
    }
}
