package ir.smsforward

import android.content.Intent
import android.widget.LinearLayout

/** آموزش‌های قدم‌به‌قدم داخل برنامه (متن ثابت، بدون اینترنت). */
/** [level]: 0 = برای همه، 1 = فقط حالت ساده، 2 = فقط حالت پیشرفته */
class Guide(val id: String, val icon: String, val title: String, val subtitle: String, val steps: List<Pair<String, String>>, val tips: List<String> = emptyList(), val level: Int = 0)

object Guides {
    val ALL: List<Guide> get() = listOf(
        Guide(
            "first", "🚀", lx("اولین قانون انتقال"), lx("از صفر تا اولین پیامک منتقل‌شده، ۳ دقیقه"),
            listOf(
                lx("دسترسی‌ها را بدهید") to lx("هنگام اولین ورود برنامه سه دسترسی می‌خواهد: دریافت پیامک، ارسال پیامک و وضعیت گوشی. بدون «دریافت» و «ارسال» برنامه کار نمی‌کند."),
                lx("روی «افزودن قانون» بزنید") to lx("هر قانون می‌گوید: چه پیامک‌هایی (از کدام سیم‌کارت/فرستنده) به کجا بروند."),
                lx("فرستنده را مشخص کنید") to lx("می‌توانید «همه‌ی پیامک‌ها» را انتخاب کنید یا فقط فرستنده‌های خاص (مثلاً شماره‌ی بانک: 3000xxxx)."),
                lx("مقصد را انتخاب کنید") to lx("یک یا چند شماره‌ی موبایل، و/یا کانال‌های اینترنتی (تلگرام، بله و…؛ ویژه‌ی اشتراک)."),
                lx("ذخیره و روشن‌کردن") to lx("قانون را ذخیره کنید و کلید اصلی صفحه‌ی اول را روشن بگذارید. با دکمه‌ی «ارسال آزمایشی» می‌توانید قبل از انتظار پیامک واقعی، درستی کار را ببینید.")
            ),
            listOf(lx("اگر پیام نرسید: اول «بهینه‌سازی باتری و شروع خودکار» را درست کنید (راهنمای باتری)."), lx("بخش «گزارش» دلیل دقیق هر ارسال یا خطا را نشان می‌دهد."))
        ),
        Guide(
            "telegram", "✈️", lx("اتصال به تلگرام"), lx("ساخت ربات و دریافت شناسه‌ی چت؛ حدود ۵ دقیقه"),
            listOf(
                lx("ساخت ربات") to lx("در تلگرام @BotFather را جستجو کنید (تیک آبی دارد)، /newbot را بفرستید، یک نام و یک نام‌کاربری که به bot ختم شود بدهید."),
                lx("کپی توکن") to lx("BotFather یک «توکن» مثل 123456:ABC-DEF… می‌دهد. آن را کپی کنید؛ مثل رمز عبور است و به کسی ندهید."),
                lx("شروع گفتگو با ربات") to lx("ربات تازه‌ساخته‌تان را باز کنید و /start بزنید (یا ربات را به گروه/کانال اضافه کنید؛ برای کانال، ربات باید «مدیر» باشد)."),
                lx("افزودن کانال در برنامه") to lx("«ابزارها ← کانال‌ها ← افزودن ← تلگرام». توکن را بچسبانید و «پیدا کردن خودکار شناسه‌ی چت» را بزنید؛ چت‌های ربات فهرست می‌شوند، یکی را انتخاب کنید."),
                lx("آزمایش اتصال") to lx("دکمه‌ی «آزمایش اتصال» یک پیام نمونه می‌فرستد. اگر رسید، کانال آماده است؛ آن را در قانون‌هایتان تیک بزنید."),
                lx("اگر تلگرام در شبکه‌ی شما فیلتر است") to lx("در فرم کانال، «آدرس سرور API جایگزین» را پر کنید (یک پروکسی/ریورس‌پروکسی HTTPS شخصی که api.telegram.org را به جلو می‌فرستد). یا به‌جای تلگرام از «بله» یا «ایتا» استفاده کنید.")
            ),
            listOf(lx("شناسه‌ی گروه معمولاً با - شروع می‌شود (مثل -100123…)."), lx("هر کانال را می‌شود در چند قانون استفاده کرد.")),
            level = 2
        ),
        Guide(
            "bale", "💬", lx("اتصال به بله"), lx("ربات بله؛ بدون فیلترشکن"),
            listOf(
                lx("ساخت ربات") to lx("در بله با «بات‌فادر» (BotFather بله، @botfather) گفتگو کنید و ربات بسازید؛ توکن می‌دهد."),
                lx("شروع گفتگو") to lx("ربات را باز کنید و یک پیام (مثلاً /start) بفرستید تا شناسه‌ی چت ساخته شود."),
                lx("افزودن کانال در برنامه") to lx("نوع «بله» را بزنید، توکن را بچسبانید، «پیدا کردن خودکار شناسه‌ی چت» را بزنید و چت خودتان را انتخاب کنید."),
                lx("آزمایش") to lx("«آزمایش اتصال» را بزنید؛ پیام نمونه در بله می‌آید.")
            ),
            listOf(lx("برای گروه: ربات را به گروه اضافه کنید و در گروه یک پیام بنویسید تا شناسه‌ی گروه پیدا شود.")),
            level = 2
        ),
        Guide(
            "eitaa", "📢", lx("اتصال به ایتا"), lx("ارسال به کانال ایتا با ایتایار"),
            listOf(
                lx("ثبت‌نام در ایتایار") to lx("در سایت eitaayar.ir وارد شوید و یک «بات/توکن» بسازید (طبق راهنمای خود ایتایار)."),
                lx("ربات را مدیر کانال کنید") to lx("ربات ایتایار را به کانال ایتای خود اضافه و مدیر کنید."),
                lx("اطلاعات را در برنامه وارد کنید") to lx("نوع «ایتا» را بزنید؛ توکن ایتایار و شناسه‌ی کانال (chat_id) را بنویسید."),
                lx("آزمایش") to lx("«آزمایش اتصال» را بزنید و در کانال پیام نمونه را ببینید.")
            ),
            listOf(lx("ایتایار برای ارسال ممکن است محدودیت یا هزینه‌ی خودش را داشته باشد؛ شرایطش را در سایتش ببینید.")),
            level = 2
        ),
        Guide(
            "rubika", "🔷", lx("اتصال به روبیکا"), lx("ربات روبیکا"),
            listOf(
                lx("ساخت ربات") to lx("در روبیکا با «بات‌فادر روبیکا» (@botfather) گفتگو و ربات بسازید؛ توکن می‌گیرید."),
                lx("شروع گفتگو") to lx("ربات را باز کنید و یک پیام بفرستید."),
                lx("افزودن کانال در برنامه") to lx("نوع «روبیکا»، توکن، و «پیدا کردن خودکار شناسه‌ی چت»."),
                lx("آزمایش") to lx("«آزمایش اتصال» را بزنید.")
            ),
            level = 2
        ),
        Guide(
            "webhook", "🧩", lx("وب‌هوک (برای برنامه‌نویس‌ها)"), lx("ارسال JSON به سرور خودتان، n8n، Zapier، Make"),
            listOf(
                lx("آدرس را بدهید") to lx("یک آدرس https که POST بپذیرد (مثلاً https://example.com/sms). فقط https پذیرفته می‌شود."),
                lx("بدنه‌ی JSON") to lx("فیلدها: text, sender, body, sim, time, rule و در صورت وجود otp, amount, balance, kind."),
                lx("امضا (پیشنهادی)") to lx("یک «کلید امضا» بگذارید؛ هر درخواست هدر X-Signature: sha256=<HMAC-SHA256 بدنه> می‌گیرد تا سرور بفهمد پیام از شماست. در سرور، HMAC بدنه‌ی خام را با همان کلید حساب و مقایسه کنید."),
                lx("رمزنگاری (اختیاری)") to lx("اگر «رمز AES» بگذارید، بدنه به‌صورت {\"enc\":\"smsfwd1:…\"} (AES-256-GCM با کلید مشتق از رمز با PBKDF2) می‌رود و فقط سرور شما با همان رمز باز می‌کند."),
                lx("هدر Authorization (اختیاری)") to lx("اگر سرورتان توکن می‌خواهد، در فیلد توکن بنویسید؛ همان‌طور که هست در هدر Authorization می‌رود.")
            ),
            listOf(lx("پاسخ‌های ۲xx موفق حساب می‌شوند؛ خطای ۵xx و قطعی اینترنت در صف دوباره تلاش می‌شود.")),
            level = 2
        ),
        Guide(
            "email", "✉️", lx("ارسال به ایمیل"), lx("جیمیل، یاهو یا سرور خودتان"),
            listOf(
                lx("برای جیمیل «رمز برنامه» بسازید") to lx("حساب Google ← Security ← تأیید دومرحله‌ای را روشن کنید ← App passwords ← یک رمز ۱۶ حرفی بسازید. رمز اصلی حساب را استفاده نکنید."),
                lx("مشخصات سرور") to lx("جیمیل: smtp.gmail.com پورت 465 (SSL) یا 587 (STARTTLS). نام کاربری = آدرس کامل ایمیل، رمز = همان رمز برنامه."),
                lx("فرستنده و گیرنده") to lx("«از» معمولاً همان ایمیل شماست؛ «به» ایمیل مقصد (چند گیرنده با ویرگول)."),
                lx("آزمایش") to lx("«آزمایش اتصال» را بزنید؛ اگر خطا بود، متن خطا دلیلش را به فارسی می‌گوید.")
            ),
            listOf(lx("رمز ایمیل فقط روی همین گوشی و رمزشده ذخیره می‌شود.")),
            level = 2
        ),
        Guide(
            "ntfy", "🔔", lx("ntfy (اعلان فوری رایگان)"), lx("اعلان روی گوشی یا کامپیوتر دیگر بدون ثبت‌نام"),
            listOf(
                lx("نصب ntfy") to lx("برنامه‌ی ntfy را روی گوشی/دستگاه دیگر نصب کنید (یا از وب ntfy.sh استفاده کنید)."),
                lx("یک topic دلخواه بسازید") to lx("یک نام طولانی و غیرقابل‌حدس مثل sms-ali-8f3k2x انتخاب کنید و در ntfy روی آن «Subscribe» بزنید. هر کس نام topic را بداند می‌تواند بخواند، پس ساده انتخاب نکنید."),
                lx("در برنامه") to lx("نوع ntfy را بزنید و همان topic را بنویسید (سرور پیش‌فرض ntfy.sh است؛ سرور شخصی هم می‌شود)."),
                lx("آزمایش") to lx("«آزمایش اتصال» را بزنید؛ اعلان باید فوراً برسد.")
            ),
            level = 2
        ),
        Guide(
            "filters", "🎯", lx("فیلتر هوشمند و زمان‌بندی"), lx("فقط پیامک‌های مهم منتقل شود"),
            listOf(
                lx("فیلتر متن") to lx("در قانون، بخش «پیشرفته»: پیام فقط وقتی منتقل شود که شامل یکی از کلمات (یا همه‌ی آن‌ها) باشد؛ یا یک عبارت منظم (Regex) بنویسید."),
                lx("کلمات ممنوع") to lx("اگر پیام شامل این کلمات بود منتقل نشود (مثلاً «تخفیف، عضویت»)."),
                lx("بازه‌ی ساعت و روز") to lx("مثلاً فقط ۹ تا ۲۲ و فقط روزهای کاری."),
                lx("فقط کد/مبلغ‌دار") to lx("فقط پیامک‌هایی که کد تأیید یا مبلغ دارند منتقل شوند."),
                lx("اولویت و توقف") to lx("اگر چند قانون دارید، قانون با اولویت بالاتر اول اجرا می‌شود؛ «توقف بعد از این قانون» از اجرای بقیه جلوگیری می‌کند."),
                lx("متغیرهای قالب") to lx("در قالب پیام می‌توانید {otp} {amount} {balance} {type} {category} {rule} بگذارید تا کد و مبلغ به‌صورت تمیز بیاید.")
            ),
            level = 2
        ),
        Guide(
            "finance", "💰", lx("مدیریت مالی از پیامک بانک"), lx("گزارش ماهانه‌ی واریز و برداشت، فقط روی گوشی"),
            listOf(
                lx("روشن‌کردن") to lx("«ابزارها ← مدیریت مالی» را باز کنید و روشن کنید. از این پس مبلغ، نوع (واریز/برداشت) و دسته از پیامک‌های بانکی ذخیره می‌شود، نه متن پیامک."),
                lx("گزارش") to lx("صفحه‌ی مدیریت مالی جمع واریز، برداشت و سهم هر دسته را برای ماه شمسی جاری نشان می‌دهد."),
                lx("حذف داده") to lx("با «پاک کردن داده‌های مالی» همه چیز حذف می‌شود.")
            ),
            level = 2
        ),
        Guide(
            "battery", "🔋", lx("باتری و شروع خودکار"), lx("مهم‌ترین دلیل نرسیدن پیامک روی بعضی گوشی‌ها"),
            listOf(
                lx("بهینه‌سازی باتری") to lx("تنظیمات ← برنامه‌ها ← انتقال پیامک ← باتری ← «بدون محدودیت»."),
                lx("شیائومی/ردمی (MIUI/HyperOS)") to lx("امنیت ← مجوزها ← شروع خودکار ← روشن؛ و در باتری، «بدون محدودیت»."),
                lx("سامسونگ") to lx("باتری ← محدودیت‌های پس‌زمینه ← «برنامه‌های هرگز نخوابنده» ← افزودن این برنامه."),
                lx("اوپو/ریلمی/وان‌پلاس") to lx("مدیریت برنامه‌ها ← شروع خودکار و اجازه‌ی فعالیت در پس‌زمینه."),
                lx("هواوی/آنر") to lx("راه‌اندازی برنامه ← مدیریت دستی ← هر سه گزینه روشن."),
                lx("قفل برنامه در لیست اخیر") to lx("در بعضی گوشی‌ها برنامه را در فهرست اخیر «قفل» کنید تا بسته نشود.")
            ),
            listOf(lx("با «پایش سلامت» (ویژه) اگر مدتی پیامکی نرسد اعلان می‌گیرید."))
        )
    )

    fun byId(id: String): Guide? = ALL.firstOrNull { it.id == id }

    /** آموزش‌های مناسب حالت فعلی: ساده ← ساده‌ها (و مشترک‌ها)، پیشرفته ← پیشرفته‌ها (و مشترک‌ها) */
    fun forMode(advanced: Boolean): List<Guide> = ALL.filter { it.level == 0 || it.level == (if (advanced) 2 else 1) }

    fun forChannel(t: ChannelType): String = when (t) {
        ChannelType.TELEGRAM -> "telegram"
        ChannelType.BALE -> "bale"
        ChannelType.EITAA -> "eitaa"
        ChannelType.RUBIKA -> "rubika"
        ChannelType.WEBHOOK -> "webhook"
        ChannelType.EMAIL -> "email"
        ChannelType.NTFY -> "ntfy"
    }

    fun open(c: android.content.Context, id: String) {
        c.startActivity(Intent(c, GuideActivity::class.java).putExtra(GuideActivity.EXTRA, id))
    }

    /** کارت آموزش درون‌صفحه‌ای (برای فرم کانال) */
    fun inline(u: Ui, col: LinearLayout, id: String) {
        val g = byId(id) ?: return
        col.addView(u.card(R.color.brand_container, R.color.brand_container) {
            addView(u.text(lx("📖 آموزش: {0}", g.title), 14f, true, R.color.on_brand_container))
            g.steps.forEachIndexed { i, s ->
                addView(u.text("${Fa.num(i + 1)}. ${s.first}", 13f, true, R.color.on_brand_container).apply { setPadding(0, u.dp(8), 0, 0) })
                addView(u.text(s.second, 12.5f, false, R.color.on_brand_container))
            }
        })
    }
}

/** فهرست آموزش‌ها یا یک آموزش مشخص (با EXTRA). */
class GuideActivity : PageActivity() {
    companion object { const val EXTRA = "guide" }

    private val gid: String? get() = intent.getStringExtra(EXTRA)
    override val pageTitle: String get() = Guides.byId(gid ?: "")?.title ?: lx("آموزش‌ها")

    override fun build(col: LinearLayout) {
        val u = ui
        val g = Guides.byId(gid ?: "")
        if (g == null) {
            col.addView(u.body(lx("برای هر بخش، قدم‌به‌قدم توضیح داده شده است. یکی را انتخاب کنید.")))
            col.addView(u.space(8))
            val adv = Prefs(this).advancedMode
            col.addView(u.hint(if (adv) lx("آموزش‌های حالت پیشرفته نمایش داده می‌شود.") else lx("آموزش‌های حالت ساده نمایش داده می‌شود؛ برای بقیه، «پیشرفته» را روشن کنید.")))
            col.addView(u.space(6))
            Guides.forMode(adv).forEach { gd ->
                col.addView(u.card {
                    val r = u.row()
                    r.addView(u.text(gd.icon, 26f))
                    r.getChildAt(0).layoutParams = LinearLayout.LayoutParams(u.dp(44), android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
                    r.addView(u.weight(u.column().apply {
                        addView(u.text(gd.title, 15f, true))
                        addView(u.hint(gd.subtitle))
                    }))
                    addView(r)
                }.apply { setOnClickListener { Guides.open(this@GuideActivity, gd.id) } })
            }
            return
        }
        col.addView(u.text("${g.icon} ${g.title}", 20f, true))
        col.addView(u.body(g.subtitle))
        col.addView(u.space(10))
        g.steps.forEachIndexed { i, s ->
            col.addView(u.card {
                val r = u.row()
                r.addView(u.pill(Fa.num(i + 1), R.color.brand, R.color.on_brand))
                r.addView(u.text(s.first, 15f, true).apply {
                    layoutParams = LinearLayout.LayoutParams(0, android.view.ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = u.dp(10) }
                })
                addView(r)
                addView(u.body(s.second).apply { setPadding(0, u.dp(8), 0, 0) })
            })
        }
        if (g.tips.isNotEmpty()) col.addView(u.card(R.color.warn_container, R.color.warn_container) {
            addView(u.text(lx("💡 نکته"), 14f, true, R.color.on_warn_container))
            g.tips.forEach { addView(u.text("• ${it}", 13f, false, R.color.on_warn_container)) }
        })
        if (g.id in setOf("telegram", "bale", "eitaa", "rubika", "webhook", "email", "ntfy")) {
            col.addView(u.button(lx("افزودن این کانال")) {
                startActivity(Intent(this, ChannelEditActivity::class.java).putExtra(ChannelEditActivity.EXTRA_TYPE, g.id))
            })
        }
    }
}
