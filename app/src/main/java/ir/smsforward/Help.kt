package ir.smsforward

import android.content.Context
import android.content.Intent

internal typealias HelpPair = Pair<String, String>

class HelpTopic(
    val icon: Int,
    val title: String,
    val short: String,
    val what: String,
    val how: List<String>,
    val example: String,
    val tip: String,
    val premium: Boolean
)

/** متن راهنمای همه‌ی بخش‌ها؛ هر متن هم فارسی دارد هم انگلیسی و با زبان گوشی انتخاب می‌شود. */
object Help {
    const val EXTRA = "topic"
    fun open(c: Context, id: String) {
        if (get(id) == null) return
        c.startActivity(Intent(c, HelpActivity::class.java).putExtra(EXTRA, id))
    }

    private fun s(p: HelpPair) = if (Loc.isFa) p.first else p.second

    private fun t(
        icon: Int, title: HelpPair, short: HelpPair, what: HelpPair, how: List<HelpPair>, ex: HelpPair = "" to "", tip: HelpPair = "" to "", prem: Boolean = false
    ) = HelpTopic(icon, s(title), s(short), s(what), how.map { s(it) }, s(ex), s(tip), prem)

    fun get(id: String): HelpTopic? = when (id) {

        // ---------- صفحه‌ی قانون ----------
        "rule_name" -> t(R.drawable.ic_edit,
            "نام قانون" to "Rule name",
            "برای پیدا کردن راحت‌تر قانون" to "To find the rule easily",
            "نام قانون فقط برای خود شماست و در فهرست قانون‌ها و گزارش دیده می‌شود. روی پیام‌های ارسالی اثری ندارد، مگر اینکه در قالب پیام از متغیر {rule} استفاده کنید." to
                "The name is only for you. It shows in the rule list and the log. It does not change the forwarded messages unless you use the {rule} variable in the template.",
            listOf(
                "یک نام کوتاه و گویا بنویسید؛ مثلاً «پیامک‌های بانک» یا «کدهای تأیید دیجی‌کالا»." to "Type a short, clear name, like “Bank messages” or “Shop codes”.",
                "اگر خالی بگذارید، برنامه خودش «قانون ۱»، «قانون ۲» … می‌گذارد." to "If you leave it empty the app names it “Rule 1”, “Rule 2” and so on."
            ),
            "بانک ملی ← همه‌ی پیامک‌های بانک را به همسرم بفرست" to "Bank → forward all bank messages to my partner",
            prem = true)

        "rule_enabled" -> t(R.drawable.ic_toggle,
            "روشن/خاموش بودن قانون" to "Rule on/off",
            "قانون را بدون پاک کردن خاموش کنید" to "Pause a rule without deleting it",
            "وقتی قانون خاموش است هیچ پیامی با آن منتقل نمی‌شود، ولی همه‌ی تنظیماتش می‌ماند. برای وقتی که مدتی به آن نیاز ندارید خوب است." to
                "While a rule is off, nothing is forwarded by it, but all its settings are kept. Handy when you don't need it for a while.",
            listOf(
                "کلید را خاموش کنید؛ قانون در فهرست کم‌رنگ می‌شود." to "Turn the switch off; the rule looks dimmed in the list.",
                "هر وقت خواستید دوباره روشنش کنید، همه‌چیز سر جایش است." to "Turn it on again any time; everything is still there."
            ),
            tip = "کلید اصلی «ارسال خودکار» در صفحه‌ی خانه همه‌ی قانون‌ها را با هم خاموش می‌کند." to "The main “Auto-forward” switch on the home screen pauses all rules at once.",
            prem = true)

        "recv_sim" -> t(R.drawable.ic_sim,
            "سیم‌کارت دریافت" to "Receiving SIM",
            "پیام‌های کدام سیم‌کارت بررسی شود؟" to "Which SIM's messages are checked?",
            "اگر گوشی دو سیم‌کارت دارد می‌توانید مشخص کنید این قانون فقط پیامک‌هایی را بررسی کند که به سیم ۱ یا سیم ۲ رسیده‌اند." to
                "On a dual-SIM phone you can make this rule look only at messages received on SIM 1 or SIM 2.",
            listOf(
                "«هر دو» یعنی پیام هر سیم‌کارتی بررسی شود." to "“Both” means messages from either SIM are checked.",
                "«فقط سیم ۱» یا «فقط سیم ۲» پیام‌های سیم دیگر را نادیده می‌گیرد." to "“Only SIM 1/2” ignores messages that arrive on the other SIM."
            ),
            "سیم ۱ شخصی است و سیم ۲ کاری؛ قانون را فقط برای سیم ۲ بسازید تا پیامک‌های شخصی منتقل نشوند." to
                "SIM 1 is personal and SIM 2 is for work; make the rule only for SIM 2 so personal messages are never forwarded.",
            prem = true)

        "senders" -> t(R.drawable.ic_label,
            "فرستنده‌ها" to "Senders",
            "پیام چه کسانی منتقل شود؟" to "Whose messages are forwarded?",
            "اینجا مشخص می‌کنید قانون روی پیام چه فرستنده‌هایی کار کند: همه‌ی پیام‌ها، یا فقط فرستنده‌هایی که خودتان نام می‌برید." to
                "Here you choose whose messages this rule applies to: everything, or only the senders you list.",
            listOf(
                "«همه‌ی پیام‌ها» هر پیامکی را که برسد منتقل می‌کند." to "“All messages” forwards every incoming SMS.",
                "«فرستنده‌های مشخص» فقط پیام‌های فهرست شما را منتقل می‌کند." to "“Specific senders” forwards only the ones on your list.",
                "فرستنده می‌تواند شماره باشد (۰۹۱۲…)، یا فقط یک نام مثل DigiKala یا Bank؛ این نام‌ها شماره ندارند و در مخاطبین نیستند." to
                    "A sender can be a number (0912…) or just a name such as DigiKala or Bank. Name-only senders have no number and are not in your contacts.",
                "با دکمه‌ی «از پیامک‌ها» فهرست پیامک‌هایتان باز می‌شود؛ پیامک مورد نظر را تیک بزنید تا فرستنده‌اش انتخاب شود. یا از مخاطبین بردارید یا خودتان تایپ کنید." to
                    "Tap “From messages” to open your message list and tick a message to select its sender. Or pick from contacts, or type them yourself."
            ),
            "فقط DigiKala و شماره‌ی همسرم را بنویسید؛ پیام بقیه کاری با این قانون ندارند." to "List only DigiKala and your partner's number; everyone else is ignored by this rule.",
            "برای نمایش فهرست پیامک‌ها، یک بار اجازه‌ی خواندن پیامک پرسیده می‌شود. پیامک‌ها فقط روی صفحه نشان داده می‌شوند و هیچ‌جا ذخیره یا ارسال نمی‌شوند. اگر اجازه ندهید، با فرستنده‌های ذخیره‌شده یا تایپ دستی هم می‌شود کار کرد." to
                "Showing the message list asks for SMS read permission once. Messages are only shown on screen and are never stored or sent. If you decline, you can still use saved senders or type manually.",
            prem = true)

        "targets" -> t(R.drawable.ic_group,
            "مقصد پیام" to "Destination",
            "پیام‌ها به چه شماره‌ای برود؟" to "Where do the messages go?",
            "شماره‌ی کسی (یا چند نفر) که پیامک‌های منتقل‌شده به او فرستاده می‌شود." to
                "The phone number (or several) that forwarded messages are sent to.",
            listOf(
                "شماره را تایپ کنید یا از مخاطبین انتخاب کنید." to "Type a number or pick one from your contacts.",
                "در نسخه‌ی اشتراک می‌توانید چند مقصد بگذارید؛ پیام برای همه‌ی آن‌ها ارسال می‌شود." to "With a subscription you can add several; the message goes to all of them.",
                "اگر پیام از خودِ مقصد آمده باشد، دوباره به همان مقصد برنمی‌گردد (جلوگیری از حلقه)." to "If a message comes from a destination itself it is not sent back to it (loop protection)."
            ),
            "۰۹۱۲۱۲۳۴۵۶۷" to "0912 123 4567",
            "هزینه‌ی هر پیامک ارسالی طبق تعرفه‌ی سیم‌کارت شما حساب می‌شود." to "Each sent SMS is billed by your SIM operator as usual.")

        "template" -> t(R.drawable.ic_template,
            "قالب پیام" to "Message template",
            "شکل پیامی که ارسال می‌شود" to "How the forwarded message looks",
            "قالب مشخص می‌کند پیام منتقل‌شده چه شکلی باشد: می‌توانید متن دلخواه بنویسید و جاهای متغیر را با کلیدهای زیرش وارد کنید." to
                "The template controls the look of the forwarded message. Write any text and insert the variable chips where the real values should appear.",
            listOf(
                "متن را بنویسید؛ هر جا خواستید روی یکی از متغیرها بزنید تا در جای مکان‌نما قرار بگیرد." to "Type your text and tap a variable chip to insert it at the cursor.",
                "هنگام ارسال، هر متغیر با مقدار واقعی همان پیام جایگزین می‌شود." to "When sending, every variable is replaced by the real value of that message.",
                "پیش‌نمایش پایین قالب نشان می‌دهد نتیجه چه شکلی می‌شود." to "The preview below shows how the result will look."
            ),
            "از {sender}:\n{body}" to "From {sender}:\n{body}",
            prem = true)

        "vars" -> t(R.drawable.ic_template,
            "متغیرهای قالب" to "Template variables",
            "قطعه‌های آماده برای ساخت پیام" to "Ready-made pieces for your message",
            "هر متغیر یک «جای خالی» است که موقع ارسال با اطلاعات واقعی پیام پر می‌شود." to
                "A variable is a placeholder that is filled with real data from the message when it is sent.",
            listOf(
                "{sender} ← نام یا شماره‌ی فرستنده." to "{sender} → the sender's name or number.",
                "{body} ← متن کامل پیام." to "{body} → the full message text.",
                "{sim} ← سیم‌کارتی که پیام را گرفته." to "{sim} → the SIM that received it.",
                "{time} و {date} ← ساعت و تاریخ دریافت." to "{time} and {date} → when it was received."
            ),
            "[{date} {time}] {sender}: {body}" to "[{date} {time}] {sender}: {body}",
            prem = true)

        "smart_vars" -> t(R.drawable.ic_template,
            "متغیرهای هوشمند" to "Smart variables",
            "برنامه خودش اطلاعات مهم پیام را پیدا می‌کند" to "The app finds the key facts in the message for you",
            "این متغیرها متن پیامک را می‌خوانند و بخش مهمش را جدا می‌کنند؛ مثلاً فقط کد تأیید یا فقط مبلغ. فقط در حالت پیشرفته دیده می‌شوند." to
                "These variables read the SMS and pull out its important part, such as just the verification code or just the amount. They appear only in advanced mode.",
            listOf(
                "{otp} ← کد تأیید داخل پیام." to "{otp} → the verification code in the message.",
                "{amount} ← مبلغ تراکنش، و {balance} ← مانده‌ی حساب." to "{amount} → the transaction amount, {balance} → the account balance.",
                "{type} ← واریز یا برداشت، و {category} ← دسته‌ی پیام (بانک، تبلیغ، …)." to "{type} → deposit or withdrawal, {category} → the message type (bank, promo, …).",
                "{rule} ← نام همین قانون." to "{rule} → this rule's name."
            ),
            "کد: {otp}\nمبلغ: {amount}" to "Code: {otp}\nAmount: {amount}",
            "اگر چیزی پیدا نشود، آن متغیر خالی می‌ماند و پیام خراب نمی‌شود." to "If nothing is found, that variable stays empty and the message is still sent.",
            prem = true)

        "preview" -> t(R.drawable.ic_search,
            "پیش‌نمایش" to "Preview",
            "نتیجه را قبل از ارسال ببینید" to "See the result before sending",
            "با یک پیام نمونه نشان می‌دهد پیام منتقل‌شده با قالب فعلی چه شکلی می‌شود. هیچ پیامی ارسال نمی‌شود." to
                "Shows how a forwarded message will look with the current template, using a sample message. Nothing is sent.",
            listOf(
                "قالب را تغییر دهید؛ پیش‌نمایش همان لحظه عوض می‌شود." to "Edit the template; the preview updates immediately.",
                "اگر شکلش خوب بود قانون را ذخیره کنید." to "If it looks right, save the rule."
            ))

        "test_send" -> t(R.drawable.ic_send,
            "ارسال آزمایشی" to "Test send",
            "یک پیام واقعی برای امتحان بفرستید" to "Send a real message to try it out",
            "یک پیامک نمونه را با همین قالب و تنظیمات به مقصد می‌فرستد تا مطمئن شوید همه‌چیز درست کار می‌کند." to
                "Sends a sample SMS with this template and these settings to the destination so you can check that everything works.",
            listOf(
                "اول مقصد را وارد کنید." to "Enter the destination first.",
                "دکمه را بزنید؛ باید چند ثانیه بعد پیام به مقصد برسد." to "Tap the button; the message should reach the destination in a few seconds."
            ),
            tip = "این ارسال مثل پیامک عادی هزینه دارد." to "This is a real SMS and is billed as usual.")

        "send_sim" -> t(R.drawable.ic_sim,
            "ارسال با (سیم‌کارت)" to "Send with (SIM)",
            "پیام از کدام سیم‌کارت فرستاده شود؟" to "Which SIM sends the message?",
            "در گوشی دو سیم‌کارت مشخص می‌کند پیامک منتقل‌شده با کدام سیم فرستاده شود." to
                "On a dual-SIM phone this decides which SIM is used to send the forwarded SMS.",
            listOf(
                "«پیش‌فرض گوشی» یعنی همان سیمی که گوشی برای پیامک انتخاب کرده." to "“Phone default” uses the SIM your phone normally uses for SMS.",
                "سیم ۱ یا سیم ۲ را بزنید تا همیشه با همان سیم فرستاده شود." to "Pick SIM 1 or SIM 2 to always send with that one."
            ),
            "سیم ۲ بسته‌ی پیامک ارزان دارد؛ ارسال را روی سیم ۲ بگذارید." to "SIM 2 has a cheap SMS bundle, so set sending to SIM 2.",
            prem = true)

        "channels" -> t(R.drawable.ic_send,
            "کانال‌های اینترنتی" to "Online channels",
            "علاوه بر پیامک، به پیام‌رسان‌ها هم بفرستید" to "Send to messengers as well as SMS",
            "پیام می‌تواند علاوه بر پیامک به تلگرام، بله، ایتا، روبیکا، ایمیل یا آدرس وب‌هوک شما هم فرستاده شود." to
                "Besides SMS, messages can also go to Telegram, Bale, Eitaa, Rubika, email or your webhook URL.",
            listOf(
                "اول در «افزودن کانال» یک کانال بسازید (آموزش مرحله‌به‌مرحله دارد)." to "First create a channel with “Add channel” (it has a step-by-step guide).",
                "اینجا هر کانالی را که می‌خواهید این قانون استفاده کند تیک بزنید." to "Tick the channels this rule should use.",
                "اگر اینترنت قطع باشد پیام در صف می‌ماند و بعداً خودکار ارسال می‌شود." to "If the internet is down the message waits in a queue and is sent automatically later.",
                "با «اول اینترنت، پیامک پشتیبان» تا وقتی پیام از اینترنت برسد پیامکی فرستاده نمی‌شود." to "With “Internet first, SMS backup” no SMS is sent while messages get through online."
            ),
            "پیام‌های بانک هم به همسرم پیامک شود هم به یک گروه تلگرام." to "Bank messages go by SMS to my partner and also to a Telegram group.",
            prem = true)

        "body_filter" -> t(R.drawable.ic_search,
            "فیلتر متن پیام" to "Message text filter",
            "فقط پیام‌هایی که متنشان به درد می‌خورد" to "Only messages whose text matches",
            "با فیلتر می‌گویید فقط پیامی منتقل شود که در متنش کلمه یا الگوی خاصی باشد، و پیام‌های دیگر نادیده گرفته شوند." to
                "The filter lets only messages through whose text contains certain words or a pattern; all others are ignored.",
            listOf(
                "«شامل یکی از»: اگر حتی یکی از کلمه‌ها در پیام باشد منتقل می‌شود." to "“Contains any”: forwarded if at least one of the words is present.",
                "«شامل همه‌ی»: فقط وقتی همه‌ی کلمه‌ها در پیام باشند." to "“Contains all”: only if every word is present.",
                "«عبارت منظم» (Regex): برای الگوهای پیچیده مثل «یک عدد ۵ تا ۶ رقمی»." to "“Regex”: for complex patterns, like “a number with 5 to 6 digits”.",
                "«کلمات ممنوع»: اگر یکی از آن‌ها در پیام باشد، پیام منتقل نمی‌شود." to "“Excluded words”: if any of them is in the message, it is not forwarded.",
                "«حداقل طول»: پیام‌های خیلی کوتاه را رد می‌کند." to "“Minimum length”: skips very short messages."
            ),
            "کلمات: واریز, برداشت\nممنوع: تخفیف, عضویت\n← فقط پیام‌های تراکنش بانکی می‌رسد، تبلیغات نه." to
                "Words: deposit, withdrawal\nExcluded: discount, membership\n→ only bank transaction messages arrive, not ads.",
            "کلمات را با ویرگول جدا کنید. بزرگ/کوچک بودن حروف و تفاوت ی/ک عربی و فارسی مهم نیست." to "Separate words with commas. Letter case and Arabic/Persian letter variants don't matter.",
            prem = true)

        "require_extract" -> t(R.drawable.ic_search,
            "فقط اگر پیام…" to "Only if the message…",
            "منتقل کردن بر اساس محتوای پیام" to "Forward based on what's inside",
            "برنامه خودش متن پیام را می‌خواند. با این گزینه می‌گویید فقط پیام‌هایی که کد تأیید یا مبلغ دارند منتقل شوند." to
                "The app reads the text itself. This option forwards only messages that contain a verification code or an amount.",
            listOf(
                "«هر پیامی»: بدون شرط." to "“Any message”: no condition.",
                "«کد تأیید دارد»: فقط پیام‌هایی که کد (مثلاً ۶ رقمی) دارند." to "“Has a code”: only messages that include a code (e.g. 6 digits).",
                "«مبلغ دارد»: فقط پیام‌هایی که مبلغ پول دارند." to "“Has an amount”: only messages that include a money amount."
            ),
            "برای دریافت فقط کد ورود به حساب‌ها، «کد تأیید دارد» را بزنید." to "To receive only login codes, choose “Has a code”.",
            prem = true)

        "schedule" -> t(R.drawable.ic_history,
            "زمان‌بندی" to "Schedule",
            "قانون فقط در ساعت‌ها و روزهای دلخواه کار کند" to "Run the rule only at chosen hours and days",
            "با زمان‌بندی می‌گویید قانون فقط در یک بازه‌ی ساعتی و/یا روزهای مشخصی از هفته پیام را منتقل کند." to
                "A schedule makes the rule forward messages only within a time window and/or on certain weekdays.",
            listOf(
                "«از» و «تا» را بزنید و ساعت را انتخاب کنید. اگر شروع از پایان بزرگ‌تر باشد، بازه از نیمه‌شب می‌گذرد (مثلاً ۲۲ تا ۶ صبح)." to
                    "Tap “From” and “To” and choose times. If the start is later than the end, the window crosses midnight (e.g. 22:00 to 06:00).",
                "«همه‌ی ساعت‌ها» زمان‌بندی ساعتی را برمی‌دارد." to "“All hours” removes the time window.",
                "روزهای هفته را تیک بزنید؛ اگر هیچ‌کدام را نزنید یعنی همه‌ی روزها." to "Tick weekdays; ticking none means every day."
            ),
            "شنبه تا چهارشنبه، ۸ صبح تا ۱۷ ← فقط در ساعت اداری پیام‌ها منتقل شوند." to "Saturday–Wednesday, 08:00–17:00 → forward only during office hours.",
            "پیامی که خارج از بازه برسد منتقل نمی‌شود و بعداً هم فرستاده نخواهد شد." to "A message that arrives outside the window is not forwarded, and it is not sent later either.",
            prem = true)

        "priority" -> t(R.drawable.ic_sort,
            "اولویت و ترتیب اجرا" to "Priority and order",
            "اگر چند قانون یک پیام را بگیرند، کدام اول؟" to "If several rules match, which goes first?",
            "وقتی یک پیام با چند قانون جور است، قانونی که اولویت بالاتری دارد زودتر بررسی می‌شود. اگر اولویت‌ها برابر باشد، ترتیب فهرست قانون‌ها ملاک است." to
                "When a message matches several rules, the higher-priority rule is processed first. With equal priority, the order in the rule list decides.",
            listOf(
                "«عادی»، «بالا» یا «خیلی بالا» را انتخاب کنید." to "Choose Normal, High or Very high.",
                "قانون مهم‌تر را روی «بالا» بگذارید تا اول اجرا شود." to "Set your more important rule to High so it runs first."
            ),
            "قانون «کد تأیید» روی خیلی بالا؛ قانون «همه‌ی پیام‌ها» روی عادی." to "Put the “Verification codes” rule on Very high and the “All messages” rule on Normal.",
            prem = true)

        "stop_after" -> t(R.drawable.ic_rules,
            "بعد از این قانون، قانون‌های بعدی بررسی نشوند" to "Stop after this rule",
            "پیام فقط به یک قانون برسد" to "Let a message reach only one rule",
            "اگر روشن باشد و پیام با این قانون جور شود و منتقل شود، دیگر هیچ قانون بعدی روی همان پیام اجرا نمی‌شود. برای جلوگیری از ارسال تکراری یک پیام به چند جا مفید است." to
                "If on, once a message matches and is forwarded by this rule, no later rule is applied to it. Useful to avoid sending the same message to several places.",
            listOf(
                "کادر را تیک بزنید تا روشن شود." to "Tick the box to turn it on.",
                "ترتیب قانون‌ها (اولویت) تعیین می‌کند کدام قانون «اول» است، پس آن را درست تنظیم کنید." to "Priority decides which rule is “first”, so set it properly."
            ),
            "قانون «بانک» را پایان‌دهنده کنید تا همان پیام بانک توسط قانون «همه‌ی پیام‌ها» دوباره فرستاده نشود." to
                "Make the “Bank” rule final so the same bank message is not sent again by the “All messages” rule.",
            prem = true)

        // ---------- صفحه‌ی خانه ----------
        "auto_forward" -> t(R.drawable.ic_toggle,
            "ارسال خودکار" to "Auto-forward",
            "کلید اصلی کل برنامه" to "The master switch of the whole app",
            "این کلید اصلی است: وقتی روشن باشد پیامک‌هایی که می‌رسند طبق قانون‌هایتان منتقل می‌شوند، و وقتی خاموش باشد هیچ پیامی منتقل نمی‌شود." to
                "This is the master switch. When on, incoming SMS are forwarded according to your rules; when off, nothing is forwarded.",
            listOf(
                "هر جای کارت را بزنید کلید عوض می‌شود." to "Tap anywhere on the card to flip the switch.",
                "برای اولین بار از شما اجازه‌ی دریافت و ارسال پیامک خواسته می‌شود." to "The first time you turn it on, it asks for SMS receive/send permission.",
                "وقتی روشن است، یک اعلان ثابت نشان می‌دهد برنامه فعال است." to "While on, a persistent notification shows the app is active."
            ),
            tip = "اگر پیام‌ها دیر یا اصلاً منتقل نمی‌شوند، «بهینه‌سازی باتری» را برای برنامه خاموش کنید." to
                "If messages are late or missing, turn off battery optimization for the app.")

        "rules_list" -> t(R.drawable.ic_rules,
            "فهرست قانون‌ها" to "Rules list",
            "هر قانون یک دستور ارسال است" to "Each rule is one forwarding instruction",
            "هر قانون می‌گوید «پیام چه کسی، به چه کسی، با چه شکلی» ارسال شود. می‌توانید چند قانون داشته باشید و هر کدام را جدا روشن و خاموش کنید." to
                "A rule says who’s messages go to whom and in what shape. You can have several rules and switch each one on or off separately.",
            listOf(
                "روی قانون بزنید تا ویرایش شود." to "Tap a rule to edit it.",
                "«افزودن قانون» قانون تازه می‌سازد؛ در نسخه‌ی رایگان تعداد قانون محدود است." to "“Add rule” creates a new one; the free version limits how many rules you can have.",
                "قانون‌ها فقط وقتی کلید «ارسال خودکار» روشن باشد اجرا می‌شوند." to "Rules run only while the “Auto-forward” switch is on."
            ))

        "plan" -> t(R.drawable.ic_crown,
            "اشتراک" to "Subscription",
            "وضعیت نسخه‌ی شما" to "Your plan status",
            "این نوار نشان می‌دهد نسخه‌ی رایگان دارید یا اشتراک فعال است، و در اشتراک فعال زمان باقی‌مانده را نشان می‌دهد." to
                "This bar shows whether you are on the free version or have an active subscription, and the time left if active.",
            listOf(
                "رایگان: چند قانون و امکانات پایه با سهمیه‌ی روزانه." to "Free: a few rules and basic features with a daily quota.",
                "اشتراک: همه‌ی امکانات (با تاج مشخص‌اند) بدون سهمیه." to "Subscription: all features (marked with a crown) with no quota.",
                "با لمس این نوار صفحه‌ی اشتراک باز می‌شود." to "Tap the bar to open the subscription page."
            ))

        // ---------- تنظیمات ----------
        "language" -> t(R.drawable.ic_message,
            "زبان" to "Language",
            "زبان برنامه" to "App language",
            "زبان نمایش برنامه را مشخص می‌کند." to "Sets the language the app is shown in.",
            listOf(
                "«خودکار» همان زبان گوشی را دنبال می‌کند: فارسی اگر گوشی فارسی باشد، وگرنه انگلیسی." to "“Auto” follows the phone: Persian if your phone is Persian, otherwise English.",
                "فارسی یا English را بزنید تا همیشه همان باشد." to "Pick Persian or English to always use that language."
            ))

        "theme" -> t(R.drawable.ic_settings,
            "ظاهر برنامه" to "Appearance",
            "روشن، تاریک و رنگ برنامه" to "Light, dark and app colors",
            "ظاهر برنامه را عوض می‌کند: روشن یا تاریک بودن، و رنگ اصلی برنامه." to
                "Changes how the app looks: light or dark, and the main color.",
            listOf(
                "«خودکار» از تنظیم گوشی پیروی می‌کند." to "“Auto” follows your phone setting.",
                "روشن یا تاریک را بزنید تا همیشه همان بماند." to "Choose Light or Dark to keep it fixed.",
                "یکی از رنگ‌ها را بزنید؛ همان لحظه همه‌ی صفحه‌ها رنگ می‌گیرند." to "Tap a color; all screens switch to it right away."
            ))

        "palette" -> t(R.drawable.ic_settings,
            "رنگ تم" to "Theme color",
            "رنگ اصلی برنامه" to "The main app color",
            "رنگ دکمه‌ها، کارت اصلی و تأکیدها را عوض می‌کند." to "Changes the color of buttons, the main card and highlights.",
            listOf(
                "یکی از دایره‌های رنگی را بزنید." to "Tap one of the color circles.",
                "تغییر همان لحظه در همه‌ی صفحه‌ها اعمال می‌شود." to "The change is applied to every screen at once."
            ))

        "notifs" -> t(R.drawable.ic_bell,
            "اعلان‌ها" to "Notifications",
            "چه چیزهایی به شما اطلاع بدهد" to "What the app tells you about",
            "انتخاب می‌کنید برنامه برای چه موضوع‌هایی برای شما اعلان بفرستد." to "Choose what the app is allowed to notify you about.",
            listOf(
                "هر کلید یک نوع اعلان را روشن یا خاموش می‌کند." to "Each switch turns one kind of notification on or off.",
                "اعلان ثابت «ارسال خودکار فعال است» جزو این‌ها نیست و برای کار کردن برنامه لازم است." to "The persistent “Auto-forward is active” notification is separate and is required for the app to keep working."
            ))

        "reminders" -> t(R.drawable.ic_bell,
            "یادآوری‌ها" to "Reminders",
            "یادآوری اشتراک و وضعیت" to "Subscription and status reminders",
            "اگر روشن باشد، مثلاً نزدیک پایان اشتراک یا وقتی کار برنامه نیاز به توجه دارد، اعلان می‌گیرید." to
                "When on, you get notifications such as when your subscription is about to end or when the app needs your attention.",
            listOf("برای دریافت یادآوری‌ها کلید را روشن بگذارید." to "Leave the switch on to receive reminders."))

        "promo_notifs" -> t(R.drawable.ic_bell,
            "اعلان تخفیف و خبر" to "Offers and news",
            "پیشنهادها و نسخه‌ی جدید" to "Offers and new versions",
            "اگر روشن باشد، از تخفیف‌های اشتراک یا نسخه‌ی جدید برنامه با اعلان باخبر می‌شوید. خاموش کردنش به کار برنامه آسیبی نمی‌زند." to
                "When on, you are told about subscription offers or a new app version. Turning it off does not affect how the app works.",
            listOf("اگر اعلان تبلیغاتی نمی‌خواهید، خاموشش کنید." to "If you don't want promotional notifications, turn it off."))

        "battery" -> t(R.drawable.ic_shield,
            "بهینه‌سازی باتری" to "Battery optimization",
            "تا پیام‌ها از دست نروند" to "So you don't miss messages",
            "بعضی گوشی‌ها برای صرفه‌جویی در باتری برنامه‌های پس‌زمینه را می‌بندند و باعث می‌شوند پیام‌ها دیر یا اصلاً منتقل نشوند. این بخش کمک می‌کند گوشی برنامه را نبندد." to
                "Some phones kill background apps to save battery, so messages arrive late or not at all. This helps keep the app running.",
            listOf(
                "وضعیت فعلی را می‌خوانید: «محدود نشده» خوب است." to "The status shows the current state: “Not restricted” is good.",
                "اگر محدود بود، دکمه را بزنید و برای برنامه «بدون محدودیت» را انتخاب کنید." to "If it is restricted, tap the button and choose “Unrestricted” for the app.",
                "در بعضی گوشی‌ها (شیائومی، سامسونگ، هوآوی) «شروع خودکار» را هم باید در تنظیمات گوشی روشن کنید." to "On some phones (Xiaomi, Samsung, Huawei) also enable “Autostart” in the phone settings."
            ),
            tip = "این مهم‌ترین تنظیم برای قابل‌اعتماد بودن ارسال خودکار است." to "This is the most important setting for reliable auto-forwarding.")

        // ---------- ابزارها ----------
        "dashboard" -> t(R.drawable.ic_history,
            "داشبورد" to "Dashboard",
            "آمار و گزارش ارسال‌ها" to "Statistics and forwarding reports",
            "نمایی کلی از پیام‌های منتقل‌شده، ناموفق‌ها و روند روزانه تا ببینید برنامه چه کرده است." to
                "An overview of forwarded and failed messages and the daily trend, so you can see what the app has done.",
            listOf(
                "عددها و نمودارها از سابقه‌ی همین گوشی ساخته می‌شود." to "The numbers and charts are built from this phone's history.",
                "برای ریز هر پیام به صفحه‌ی «گزارش» بروید." to "For per-message details open the Log tab."
            ), prem = true)

        "finance" -> t(R.drawable.ic_receipt,
            "مدیریت مالی" to "Finance",
            "خرج و درآمد از روی پیامک بانک" to "Spending and income from bank SMS",
            "برنامه مبلغ پیامک‌های بانکی را می‌خواند و واریز و برداشت‌ها را برایتان جمع می‌زند." to
                "The app reads amounts from bank SMS and totals your deposits and withdrawals.",
            listOf(
                "«ثبت تراکنش‌ها از پیامک بانک» را روشن کنید." to "Turn on “Record transactions from bank SMS”.",
                "از آن به بعد هر پیامک بانکی که مبلغ داشته باشد ثبت می‌شود." to "From then on every bank SMS with an amount is recorded.",
                "فقط روی همین گوشی ذخیره می‌شود و جایی فرستاده نمی‌شود." to "It is stored only on this phone and sent nowhere."
            ), prem = true)

        "skip_promo" -> t(R.drawable.ic_shield,
            "نادیده گرفتن پیامک تبلیغاتی" to "Skip promotional SMS",
            "تبلیغات منتقل نشود" to "Don't forward ads",
            "برنامه پیامک‌های تبلیغاتی (تخفیف، عضویت، لغو ۱۱ و …) را تشخیص می‌دهد و منتقل نمی‌کند." to
                "The app recognizes promotional SMS (discounts, memberships, opt-out codes) and does not forward them.",
            listOf(
                "کلید را روشن کنید." to "Turn the switch on.",
                "هر پیام تبلیغاتی در گزارش با توضیح «عمداً منتقل نشد» ثبت می‌شود." to "Every promo message is logged as “deliberately not forwarded”."
            ),
            tip = "تشخیص ۱۰۰٪ دقیق نیست؛ اگر پیام مهمی نرسید یک بار گزارش را نگاه کنید." to "Detection is not 100% exact; if an important message is missing, check the log.",
            prem = true)

        "phishing" -> t(R.drawable.ic_warning,
            "علامت‌گذاری پیامک مشکوک" to "Flag suspicious SMS",
            "هشدار برای لینک و پیام‌های فریبنده" to "A warning for scam links and messages",
            "پیامک‌هایی که شبیه کلاهبرداری یا فیشینگ‌اند (لینک مشکوک، ادعای برنده شدن و …) با علامت ⚠️ و دلیلش منتقل می‌شوند تا به آن‌ها اعتماد نکنید." to
                "Messages that look like scams or phishing (odd links, “you won” claims…) are forwarded with a ⚠️ mark and a reason so you don't trust them.",
            listOf(
                "کلید را روشن کنید." to "Turn the switch on.",
                "پیام مشکوک حذف نمی‌شود؛ فقط یک هشدار اول آن اضافه می‌شود." to "A suspicious message is not removed; a warning is only added to its start."
            ), prem = true)

        "rate_limit" -> t(R.drawable.ic_sort,
            "سقف تعداد پیام در دقیقه" to "Messages-per-minute limit",
            "جلوگیری از ارسال انبوه" to "Prevents floods",
            "اگر در یک دقیقه پیامک‌های زیادی برسد (مثلاً حمله‌ی پیامک یا اشتباه)، بعد از این سقف پیام‌های اضافه منتقل نمی‌شوند تا هزینه‌ی پیامک و ازدحام پیش نیاید." to
                "If many SMS arrive within a minute (an SMS flood or a mistake), messages above this limit are not forwarded to avoid cost and congestion.",
            listOf(
                "عدد مورد نظر را با دکمه‌ی تغییر انتخاب کنید." to "Choose a number with the change button.",
                "پیام‌های ردشده در گزارش با دلیلش ثبت می‌شوند." to "Rejected messages are logged with the reason."
            ),
            tip = "پیامک‌های تکراری در ۹۰ ثانیه هم نادیده گرفته می‌شوند تا یک پیام دو بار نرود." to "Duplicate messages within 90 seconds are also ignored so one message isn't sent twice.",
            prem = true)

        "health" -> t(R.drawable.ic_shield,
            "پایش سلامت" to "Health monitor",
            "اگر چیزی خراب شد خبر بدهد" to "Tells you if something breaks",
            "برنامه هر چند ساعت وضعیت خودش را بررسی می‌کند و اگر دسترسی پیامک گرفته شده یا پیام‌ها در صف مانده باشند اعلان می‌دهد." to
                "Every few hours the app checks itself and notifies you if SMS permission was revoked or messages are stuck in the queue.",
            listOf(
                "کلید پایش سلامت را روشن کنید." to "Turn the health monitor on.",
                "گزینه‌های «تغییر سیم‌کارت» و «سکوت طولانی» از همین بخش کار می‌کنند." to "The “SIM change” and “long silence” options work through this."
            ), prem = true)

        "sim_alert" -> t(R.drawable.ic_sim,
            "هشدار تغییر سیم‌کارت" to "SIM change alert",
            "اگر سیم عوض شد بدانید" to "Know when a SIM is swapped",
            "اگر سیم‌کارت‌های گوشی با دفعه‌ی قبل فرق کند اعلان می‌گیرید؛ ممکن است قانون‌ها دیگر درست کار نکنند." to
                "You get a notification when the phone's SIM cards differ from last time; your rules may stop working correctly.",
            listOf(
                "کلید را روشن کنید (به پایش سلامت نیاز دارد)." to "Turn it on (requires the health monitor).",
                "اگر خودتان سیم را عوض نکرده‌اید، گوشی را بررسی کنید." to "If you didn't swap a SIM yourself, check your phone."
            ), prem = true)

        "silence" -> t(R.drawable.ic_bell,
            "هشدار سکوت طولانی" to "Long-silence alert",
            "اگر مدت‌ها هیچ پیامکی نیامد" to "If no SMS arrives for a long time",
            "اگر بیشتر از چند ساعتی که تعیین می‌کنید هیچ پیامکی نرسد، اعلان می‌گیرید. ممکن است برنامه توسط گوشی بسته شده باشد." to
                "If no SMS arrives for longer than the number of hours you set, you get a notification. The phone may have stopped the app.",
            listOf(
                "با دکمه‌ی تغییر تعداد ساعت را انتخاب کنید؛ ۰ یعنی خاموش." to "Pick the hours with the change button; 0 means off.",
                "اعلان آمد، «بهینه‌سازی باتری» و «شروع خودکار» را بررسی کنید." to "If the alert fires, check battery optimization and autostart."
            ), prem = true)

        "app_lock" -> t(R.drawable.ic_lock,
            "قفل برنامه" to "App lock",
            "فقط خودتان وارد برنامه شوید" to "Only you can open the app",
            "برنامه را با اثر انگشت، چهره یا رمز گوشی قفل می‌کند تا کسی دیگر قانون‌ها و گزارش‌ها را نبیند." to
                "Locks the app with your fingerprint, face or phone PIN so nobody else can see your rules and log.",
            listOf(
                "کلید را روشن کنید و هویت خود را تأیید کنید." to "Turn it on and confirm your identity.",
                "از این به بعد هر بار که برنامه باز شود باید تأیید کنید." to "From then on you must confirm each time the app opens."
            ),
            tip = "قفل صفحه‌ی گوشی باید فعال باشد." to "A screen lock must be set up on your phone.",
            prem = true)

        "backup" -> t(R.drawable.ic_update,
            "پشتیبان‌گیری" to "Backup",
            "یک نسخه‌ی ذخیره از تنظیمات" to "A saved copy of your settings",
            "قانون‌ها و تنظیمات را در یک فایل ذخیره می‌کند تا هنگام عوض کردن گوشی یا پاک شدن برنامه از دست نروند." to
                "Saves your rules and settings into a file so they aren't lost when you change phones or reinstall.",
            listOf(
                "دکمه را بزنید و جای ذخیره‌ی فایل را انتخاب کنید." to "Tap the button and choose where to save the file.",
                "فایل را جای امن نگه دارید؛ ممکن است اطلاعات کانال‌ها در آن باشد." to "Keep the file safe; it may contain channel details."
            ), prem = true)

        "restore" -> t(R.drawable.ic_refresh,
            "بازیابی" to "Restore",
            "برگرداندن از فایل پشتیبان" to "Bring settings back from a backup file",
            "تنظیمات و قانون‌ها را از فایل پشتیبانی که قبلاً گرفته‌اید برمی‌گرداند." to
                "Brings back your rules and settings from a backup file you made earlier.",
            listOf(
                "دکمه را بزنید و فایل پشتیبان را انتخاب کنید." to "Tap the button and choose the backup file.",
                "تنظیمات فعلی با محتوای فایل جایگزین می‌شود." to "Your current settings are replaced by the file's contents."
            ), prem = true)

        "clear_queue" -> t(R.drawable.ic_delete,
            "خالی کردن صف ارسال" to "Clear the send queue",
            "پیام‌های منتظر را پاک کنید" to "Delete waiting messages",
            "پیام‌هایی که هنوز به کانال‌های اینترنتی نرسیده‌اند (مثلاً به‌خاطر قطعی اینترنت) در صف می‌مانند. این دکمه آن‌ها را برای همیشه پاک می‌کند." to
                "Messages that haven't reached online channels yet (for example because the internet was down) wait in a queue. This button deletes them permanently.",
            listOf(
                "اگر پیام‌های قدیمی دیگر لازم نیستند دکمه را بزنید." to "Tap it if the old messages are no longer needed.",
                "این کار برگشت‌پذیر نیست." to "This cannot be undone."
            ))


        // ---------- گزارش ارسال ----------
        "log" -> t(R.drawable.ic_history,
            "گزارش ارسال" to "Send log",
            "فهرست همه‌ی پیامک‌های منتقل‌شده و خطاها" to "History of all forwarded messages and errors",
            "هر پیامکی که توسط قانون‌ها پردازش یا ارسال می‌شود در اینجا ثبت می‌شود. می‌توانید ببینید چه زمانی، از کدام فرستنده و با چه نتیجه‌ای (موفق یا ناموفق) ارسال شده است." to
                "Every SMS processed or forwarded by your rules is recorded here. You can see when, from which sender, and with what result (succeeded or failed) it was sent.",
            listOf(
                "روی هر ردیف بزنید تا جزئیات کامل آن ارسال (قانون، مقصدها و متن پیام) باز شود." to "Tap any row to open full details of that forward (rule, targets and message text).",
                "از دکمه‌ی سطل زباله در بالای صفحه می‌توانید کل تاریخچه‌ی گزارش را پاک کنید." to "Use the trash icon at the top to clear the entire log history.",
                "اگر تعداد ردیف‌ها زیاد باشد، از دکمه‌های «قبلی» و «بعدی» در پایین صفحه بین صفحات جابه‌جا شوید." to "If there are many rows, use Previous and Next at the bottom to move between pages."
            ),
            "پیامک بانک ملی ← موفق · ۱۴:۳۲ · ارسال به ۰۹۱۲***۴۵۶۷ و تلگرام" to "Bank SMS → OK · 14:32 · Sent to 0912***4567 and Telegram",
            tip = "اگر پیامی نرسیده، در همین بخش می‌توانید دلیل دقیق خطا را ببینید." to "If a message didn't arrive, you can see the exact error reason right here.",
            prem = true)

        "log_search" -> t(R.drawable.ic_search,
            "جستجو در گزارش" to "Search the log",
            "پیدا کردن سریع یک شماره یا پیام" to "Quickly find a number or message",
            "با نوشتن بخشی از نام فرستنده، شماره یا توضیح ارسال، فهرست گزارش به‌صورت لحظه‌ای فیلتر می‌شود." to
                "Type part of a sender name, number, or delivery note to filter the log instantly.",
            listOf(
                "کلمه یا شماره را در کادر جستجو بنویسید؛ بعد از مکث کوتاه نتیجه نمایش داده می‌شود." to "Type a word or number in the search box; results update right after a short pause.",
                "برای پاک کردن جستجو روی علامت ضربدر کنار کادر بزنید." to "Tap the clear icon inside the box to reset the search."
            ),
            prem = true)

        "log_filter" -> t(R.drawable.ic_sort,
            "فیلتر و مرتب‌سازی گزارش" to "Filter & sort log",
            "تفکیک موفق/ناموفق، بازه‌ی زمانی و ترتیب نمایش" to "Filter by status, time range and sort order",
            "می‌توانید گزارش‌ها را فقط به موارد «موفق» یا «ناموفق» و همچنین بازه‌های «امروز»، «۷ روز» یا «۳۰ روز» محدود کنید و ترتیب نمایش را بین جدیدترین و قدیمی‌ترین عوض کنید." to
                "You can narrow the log to Succeeded or Failed items, limit it to Today, 7 days, or 30 days, and switch between newest and oldest first.",
            listOf(
                "از ردیف اول وضعیت (همه، موفق، ناموفق) را انتخاب کنید." to "Pick the status (All, OK, Failed) in the first row.",
                "از ردیف دوم بازه‌ی زمانی را مشخص کنید." to "Pick the time range in the second row.",
                "با دکمه‌ی مرتب‌سازی، ترتیب را بین «جدیدترین» و «قدیمی‌ترین» تغییر دهید." to "Tap the sort button to toggle between newest and oldest first."
            ),
            prem = true)

        // ---------- وضعیت ارسال ----------
        "delivery" -> t(R.drawable.ic_send,
            "وضعیت ارسال" to "Delivery status",
            "پیگیری زنده‌ی صف ارسال و نتیجه‌ی هر مقصد" to "Live tracking of the send queue and each destination",
            "وضعیت لحظه‌ای هر پیام را برای تک‌تک مقصدها (پیامک یا کانال‌های اینترنتی مثل تلگرام، بله و…) نشان می‌دهد و هر ۳ ثانیه خودکار به‌روزرسانی می‌شود." to
                "Shows the live status of each message per destination (SMS or online channels like Telegram, Bale, etc.) and refreshes automatically every 3 seconds.",
            listOf(
                "نوار بالای صفحه نشان می‌دهد اینترنت الان وصل است (🟢) یا قطع (🔴)." to "The top bar shows whether the internet is currently online (🟢) or offline (🔴).",
                "روی هر کارت بزنید تا جزئیات فنی و کامل وضعیت آن پیام را ببینید." to "Tap any card to see full technical details of that message.",
                "برای ارسال‌های منتظر یا پشتیبان می‌توانید دکمه‌ی «الان تلاش کن»، «الان پیامک کن» یا «لغو این ارسال» را بزنید." to "For pending or held items you can tap Retry now, Send SMS now, or Cancel."
            ),
            "🌐 تلگرام: 📡 منتظر وصل شدن اینترنت · 📱 پیامک پشتیبان: ⏸ منتظر" to "🌐 Telegram: 📡 Waiting for internet · 📱 Backup SMS: ⏸ Held",
            tip = "وقتی چند پیام تمام‌شده جمع شد، با دکمه‌ی «پاک کردن تمام‌شده‌ها» صفحه را خلوت کنید." to "Once finished items pile up, tap Clear finished to tidy up the list.",
            prem = true)

        "delivery_filters" -> t(R.drawable.ic_sort,
            "فیلتر وضعیت‌ها" to "Status filters",
            "مشاهده‌ی منتظرها، ناموفق‌ها یا ارسال‌شده‌ها" to "View waiting, failed, or sent items",
            "فهرست وضعیت ارسال را بر اساس حالت فعلی هر پیام دسته‌بندی می‌کند و تعداد هر دسته را کنارش نشان می‌دهد." to
                "Groups the delivery queue by current state and shows the count next to each tab.",
            listOf(
                "«منتظر»: پیام‌هایی که در صف هستند، منتظر اینترنت‌اند یا در حال تلاش دوباره هستند." to "“Waiting”: messages queued, waiting for internet, or scheduled for retry.",
                "«ناموفق»: ارسال‌هایی که با خطا متوقف شده‌اند." to "“Failed”: deliveries that stopped with an error.",
                "«ارسال‌شده»: پیام‌هایی که با موفقیت تحویل پیامک یا کانال اینترنتی شده‌اند." to "“Sent”: messages successfully handed off to SMS or the online channel."
            ),
            prem = true)

        else -> null
    }
}
