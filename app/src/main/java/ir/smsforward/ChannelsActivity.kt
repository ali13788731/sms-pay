package ir.smsforward

import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** فهرست کانال‌های اینترنتی (تلگرام، بله، …). افزودن و ویرایش ویژه‌ی اشتراک است. */
class ChannelsActivity : PageActivity() {
    override val pageTitle: String get() = lx("کانال‌های ارسال")

    override fun build(col: LinearLayout) {
        val u = ui
        val prem = premium()
        col.addView(u.body(lx("پیامک‌ها علاوه بر شماره‌ی موبایل، به پیام‌رسان‌ها، ایمیل و سرور شما هم فرستاده می‌شوند. هر کانال را در قانون‌ها تیک می‌زنید.")))
        if (!prem) {
            col.addView(u.card(R.color.premium_container, R.color.premium) {
                addView(u.crownTitle(lx("ویژه‌ی اشتراک"), 15f, R.color.on_premium_container))
                addView(u.text(lx("با اشتراک می‌توانید پیامک‌ها را به تلگرام، بله، ایتا، روبیکا، وب‌هوک، ایمیل و ntfy بفرستید."), 13f, false, R.color.on_premium_container))
                addView(u.premiumButton(lx("مشاهده‌ی اشتراک")) { showPremium(Feature.CHANNELS) })
            })
        }
        val list = ChannelStore.all(this)
        if (list.isEmpty()) {
            col.addView(u.card {
                addView(u.text(lx("هنوز کانالی اضافه نکرده‌اید"), 15f, true))
                addView(u.body(lx("از دکمه‌ی پایین یکی را اضافه کنید؛ آموزش قدم‌به‌قدم داخل هر فرم هست.")))
            })
        }
        val pager = Pager<Channel>(u, col, 10) { ch ->
            u.card {
                val r = u.row()
                r.addView(u.weight(u.column().apply {
                    addView(u.text(ch.name.ifBlank { ch.type.title }, 15f, true))
                    addView(u.hint(ch.type.title + " · " + ch.summary()))
                }))
                r.addView(u.pill(if (ch.enabled) lx("فعال") else lx("خاموش"), if (ch.enabled) R.color.success else R.color.outline, R.color.on_brand))
                addView(r)
            }.apply {
                setOnClickListener {
                    if (!prem) showPremium(Feature.CHANNELS)
                    else startActivity(Intent(this@ChannelsActivity, ChannelEditActivity::class.java).putExtra(ChannelEditActivity.EXTRA_ID, ch.id))
                }
            }
        }
        pager.reset(list)
        col.addView(u.button(lx("➕ افزودن کانال"), true) {
            if (!prem) return@button showPremium(Feature.CHANNELS)
            startActivity(Intent(this, ChannelTypeActivity::class.java))
        })
        col.addView(u.button(lx("📖 آموزش اتصال کانال‌ها"), false) { Guides.open(this, "telegram") })
        val q = Outbox.pendingCount(this)
        if (q > 0) col.addView(u.card(R.color.warn_container, R.color.warn_container) {
            addView(u.text(lx("{0} پیام در صف ارسال است", Fa.num(q)), 14f, true, R.color.on_warn_container))
            addView(u.text(lx("اگر اینترنت قطع بوده، خودکار دوباره تلاش می‌شود."), 12.5f, false, R.color.on_warn_container))
            addView(u.button(lx("تلاش همین حالا"), false) {
                Thread { Outbox.drain(applicationContext, 15_000L); runOnUiThread { if (!isFinishing) rebuild() } }.start()
            })
        })
    }
}

/** افزودن/ویرایش یک کانال، با آموزش، پیداکردن خودکار شناسه‌ی چت و آزمایش اتصال. */
class ChannelEditActivity : PageActivity() {
    companion object {
        const val EXTRA_ID = "id"
        const val EXTRA_TYPE = "type"
    }

    private var existing: Channel? = null
    private lateinit var type: ChannelType
    override val pageTitle: String get() = lx("کانال")

    private val fields = HashMap<String, EditText>()
    private var enabled = true
    private lateinit var statusView: TextView

    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        existing = intent.getStringExtra(EXTRA_ID)?.let { ChannelStore.get(this, it) }
        type = existing?.type ?: ChannelType.byCode(intent.getStringExtra(EXTRA_TYPE) ?: "") ?: ChannelType.TELEGRAM
        enabled = existing?.enabled ?: true
        super.onCreate(savedInstanceState)
    }

    // صفحه فقط یک‌بار ساخته می‌شود تا با برگشت از بیرون (مثلاً آموزش)، ورودی‌ها پاک نشوند
    override val rebuildOnResume = false

    override fun onPremiumChanged() {}

    private fun f(key: String, hintText: String, value: String, secret: Boolean = false, number: Boolean = false, ltr: Boolean = true): EditText =
        (fields[key] ?: ui.input(hintText, value, secret, number, false, ltr)).also {
            fields[key] = it
            (it.parent as? android.view.ViewGroup)?.removeView(it)
        }

    private fun v(key: String) = fields[key]?.text?.toString()?.trim().orEmpty()

    override fun build(col: LinearLayout) {
        val u = ui
        val e = existing
        col.addView(u.text(type.title, 20f, true))
        col.addView(u.body(type.tagline))
        col.addView(u.space(6))
        Guides.inline(u, col, Guides.forChannel(type))

        col.addView(u.text(lx("اطلاعات کانال"), 15f, true))
        col.addView(labeled(lx("نام نمایشی (اختیاری)"), f("name", lx("مثلاً: تلگرام من"), e?.name ?: "", ltr = false)))
        when (type) {
            ChannelType.TELEGRAM, ChannelType.BALE, ChannelType.EITAA, ChannelType.RUBIKA -> {
                col.addView(labeled(lx("توکن ربات"), f("token", lx("توکن"), e?.token ?: "", secret = true)))
                col.addView(labeled(lx("شناسه‌ی چت (chat id)"), f("chat", if (type == ChannelType.EITAA) lx("نام کاربری کانال بدون @ (یا شناسه)") else lx("عدد یا @نام_کانال"), e?.chatId ?: "")))
                if (type != ChannelType.EITAA) {
                    col.addView(u.button(lx("🔍 پیدا کردن خودکار شناسه‌ی چت"), false) { findChat() })
                }
                if (type == ChannelType.TELEGRAM) {
                    col.addView(labeled(lx("آدرس سرور API جایگزین (اختیاری؛ برای فیلتر)"), f("server", "https://…", e?.server ?: "")))
                }
            }
            ChannelType.WEBHOOK -> {
                col.addView(labeled(lx("آدرس (https)"), f("server", "https://example.com/sms", e?.server ?: "")))
                col.addView(labeled(lx("هدر Authorization (اختیاری)"), f("token", "Bearer …", e?.token ?: "", secret = true)))
                col.addView(labeled(lx("کلید امضای HMAC (اختیاری)"), f("secret", lx("یک رشته‌ی تصادفی"), e?.secret ?: "", secret = true)))
                col.addView(labeled(lx("رمز رمزنگاری AES (اختیاری)"), f("cipher", lx("رمز"), e?.cipher ?: "", secret = true)))
            }
            ChannelType.EMAIL -> {
                col.addView(labeled(lx("سرور SMTP"), f("server", "smtp.gmail.com", e?.server ?: "")))
                col.addView(labeled(lx("پورت (465 یا 587)"), f("port", "465", if ((e?.port ?: 0) > 0) e!!.port.toString() else "465", number = true)))
                col.addView(labeled(lx("نام کاربری"), f("user", "you@gmail.com", e?.user ?: "")))
                col.addView(labeled(lx("رمز (برای جیمیل: رمز برنامه)"), f("token", lx("رمز"), e?.token ?: "", secret = true)))
                col.addView(labeled(lx("فرستنده (From)"), f("from", "you@gmail.com", e?.from ?: "")))
                col.addView(labeled(lx("گیرنده(ها)"), f("chat", "a@x.com, b@y.com", e?.chatId ?: "")))
            }
            ChannelType.NTFY -> {
                col.addView(labeled(lx("سرور (خالی = ntfy.sh)"), f("server", "https://ntfy.sh", e?.server ?: "")))
                col.addView(labeled(lx("نام topic"), f("chat", "sms-ali-8f3k2x", e?.chatId ?: "")))
                col.addView(labeled(lx("توکن دسترسی (اختیاری)"), f("token", "tk_…", e?.token ?: "", secret = true)))
            }
        }
        col.addView(u.switch(lx("فعال"), enabled) { enabled = it })
        statusView = u.text("", 13f, false, R.color.brand)
        col.addView(statusView)
        col.addView(u.button(lx("🧪 آزمایش اتصال"), false) { test() })
        col.addView(u.button(lx("ذخیره")) { save() })
        if (e != null) col.addView(u.button(lx("حذف کانال"), false) {
            MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_App_Dialog)
                .setTitle(lx("حذف کانال؟"))
                .setMessage(lx("کانال از همه‌ی قانون‌ها هم برداشته می‌شود."))
                .setPositiveButton(lx("حذف")) { _, _ -> ChannelStore.delete(this, e.id); finish() }
                .setNegativeButton(lx("انصراف"), null).show()
        })
    }

    private fun labeled(label: String, field: EditText): View = ui.column().apply {
        addView(ui.hint(label))
        addView(field)
    }

    private fun current(): Channel {
        val id = existing?.id ?: ChannelStore.newId()
        return Channel(
            id = id, type = type, name = v("name"), token = v("token"), chatId = v("chat"), server = v("server").trimEnd('/'),
            user = v("user"), from = v("from"), port = v("port").toIntOrNull() ?: 0, secret = v("secret"), cipher = v("cipher"),
            enabled = enabled
        )
    }

    private fun validate(ch: Channel): String? = when (type) {
        ChannelType.TELEGRAM, ChannelType.BALE, ChannelType.EITAA, ChannelType.RUBIKA ->
            if (ch.token.isBlank()) lx("توکن ربات را وارد کنید.") else if (ch.chatId.isBlank()) lx("شناسه‌ی چت را وارد کنید (یا «پیدا کردن خودکار» را بزنید).") else null
        ChannelType.WEBHOOK -> if (!ch.server.startsWith("https://")) lx("آدرس باید با https:// شروع شود.") else null
        ChannelType.EMAIL ->
            if (ch.server.isBlank() || ch.user.isBlank() || ch.token.isBlank()) lx("سرور، نام کاربری و رمز لازم است.")
            else if (TextNorm.splitList(ch.chatId).none { SmtpClient.isEmail(it) }) lx("یک ایمیل گیرنده‌ی معتبر وارد کنید.") else null
        ChannelType.NTFY -> if (ch.chatId.length < 4) lx("نام topic را وارد کنید (حداقل ۴ حرف).") else null
    }

    private fun save() {
        val ch = current()
        validate(ch)?.let { return snack(it) }
        if (ChannelStore.save(this, ch)) {
            snack(lx("ذخیره شد."))
            finish()
        } else snack(lx("ذخیره نشد؛ دوباره تلاش کنید."))
    }

    private fun test() {
        val ch = current()
        validate(ch)?.let { return snack(it) }
        statusView.setTextColor(ui.color(R.color.brand))
        statusView.text = lx("در حال ارسال پیام آزمایشی…")
        // ارسال آزمایشی کانال هم در «وضعیت ارسال» ثبت می‌شود
        val app = applicationContext
        val msg = ChannelSender.testMessage()
        val record = Delivery.message(app, getString(R.string.log_test), msg.time, msg.body, -1)
        val leg = Delivery.leg(app, record, false, ch.name.ifBlank { ch.type.title }, msg.rule, Delivery.SENDING)
        Delivery.info(app, leg, lx("اینترنت · {0} «{1}»", ch.type.title, ch.name), msg.text)
        Thread {
            val r = ChannelSender.send(ch, msg)
            Delivery.set(app, leg, if (r.ok) Delivery.SENT else Delivery.FAILED, if (r.ok) "" else r.error)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                statusView.setTextColor(ui.color(if (r.ok) R.color.success else R.color.error))
                statusView.text = if (r.ok) lx("✅ پیام آزمایشی ارسال شد. کانال آماده است.") else "❌ " + r.error
            }
        }.start()
    }

    private fun findChat() {
        val tok = v("token")
        if (tok.isBlank()) return snack(lx("اول توکن ربات را وارد کنید."))
        statusView.setTextColor(ui.color(R.color.brand))
        statusView.text = lx("در حال پیدا کردن چت‌ها… (قبلش به ربات یک پیام بفرستید)")
        val server = v("server")
        Thread {
            val r = ChatIdFinder.find(type, tok, server)
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                if (r.error != null) {
                    statusView.setTextColor(ui.color(R.color.error)); statusView.text = "❌ " + r.error
                } else if (r.chats.isEmpty()) {
                    statusView.setTextColor(ui.color(R.color.error))
                    statusView.text = lx("چتی پیدا نشد. ربات را باز کنید، یک پیام بفرستید (یا ربات را به گروه اضافه کنید و در گروه پیام بنویسید) و دوباره بزنید.")
                } else {
                    statusView.text = ""
                    MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_App_Dialog)
                        .setTitle(lx("کدام چت؟"))
                        .setItems(r.chats.map { it.label + "\n" + it.id }.toTypedArray()) { _, i -> fields["chat"]?.setText(r.chats[i].id) }
                        .show()
                }
            }
        }.start()
    }
}


/** صفحه‌ی انتخاب نوع کانال: برای هر برنامه یک کارت با رنگ و دکمه‌ی خودش (بدون پنجره‌ی بازشو). */
class ChannelTypeActivity : PageActivity() {
    override val pageTitle: String get() = lx("افزودن کانال")

    private fun look(t: ChannelType): Pair<String, Int> = when (t) {
        ChannelType.TELEGRAM -> "✈️" to 0xFF229ED9.toInt()
        ChannelType.BALE -> (if (Loc.isFa) "ب" else "B") to 0xFF1BA784.toInt()
        ChannelType.EITAA -> (if (Loc.isFa) "ا" else "E") to 0xFFF26B1D.toInt()
        ChannelType.RUBIKA -> (if (Loc.isFa) "ر" else "R") to 0xFF7B2FBE.toInt()
        ChannelType.WEBHOOK -> "🔗" to 0xFF455A64.toInt()
        ChannelType.EMAIL -> "✉️" to 0xFFD93025.toInt()
        ChannelType.NTFY -> "🔔" to 0xFF338574.toInt()
    }

    override fun build(col: LinearLayout) {
        val u = ui
        col.addView(u.body(lx("پیام‌رسان یا سرویسی را که می‌خواهید پیامک‌ها به آن برسد انتخاب کنید.")))
        col.addView(u.space(4))
        ChannelType.values().forEach { t ->
            val (icon, tint) = look(t)
            val card = MaterialCardView(this).apply {
                radius = u.dp(18).toFloat()
                cardElevation = 0f
                setCardBackgroundColor(u.color(R.color.surface))
                strokeColor = Color.argb(90, Color.red(tint), Color.green(tint), Color.blue(tint))
                strokeWidth = u.dp(1)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                    .apply { bottomMargin = u.dp(12) }
            }
            val inner = u.column(16)
            val head = u.row()
            val badge = TextView(this).apply {
                text = icon
                textSize = 22f
                gravity = Gravity.CENTER
                setTextColor(tint)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.argb(38, Color.red(tint), Color.green(tint), Color.blue(tint)))
                }
                layoutParams = LinearLayout.LayoutParams(u.dp(48), u.dp(48)).apply { marginEnd = u.dp(12) }
            }
            head.addView(badge)
            head.addView(u.weight(u.column().apply {
                addView(u.text(t.title, 16f, true))
                addView(u.hint(t.tagline))
            }))
            inner.addView(head)
            inner.addView(u.button(lx("انتخاب") + " " + t.title, true) { open(t) }.apply {
                backgroundTintList = ColorStateList.valueOf(tint)
                setTextColor(Color.WHITE)
            })
            card.addView(inner)
            card.setOnClickListener { open(t) }
            col.addView(card)
        }
    }

    private fun open(t: ChannelType) {
        startActivity(Intent(this, ChannelEditActivity::class.java).putExtra(ChannelEditActivity.EXTRA_TYPE, t.code))
        finish()
    }
}
