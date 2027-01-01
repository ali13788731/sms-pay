package ir.smsforward

import android.icu.text.SimpleDateFormat as IcuDateFormat
import android.icu.util.ULocale
import android.telephony.SmsMessage
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * قالب پیامِ ارسالی. متغیرهای قابل استفاده:
 * {sender} فرستنده، {body} متن پیام، {sim} شماره‌ی سیم، {time} ساعت، {date} تاریخ شمسی.
 */
object Template {
    /** قالب پیش‌فرض: از همه‌ی متغیرها (فرستنده، سیم، تاریخ، ساعت، متن) استفاده می‌کند */
    const val DEFAULT_FA = "پیام از {sender}\nسیم {sim} · {date} · {time}\n\n{body}"
    const val DEFAULT_EN = "Message from {sender}\nSIM {sim} · {date} · {time}\n\n{body}"

    /** قالب پیش‌فرض به زبان گوشی (فارسی یا انگلیسی) */
    val DEFAULT: String get() = if (Loc.isFa) DEFAULT_FA else DEFAULT_EN

    /** قالب‌های پیش‌فرض نسخه‌های قبلی؛ هنوز «پیش‌فرض» حساب می‌شوند و خودکار به قالب جدید می‌روند */
    private val LEGACY = setOf(
        "پیام از {sender} (سیم {sim}):\n{body}",
        "پیام از {sender}:\n{body}",
        "Message from {sender} (SIM {sim}):\n{body}",
        "Message from {sender}:\n{body}"
    )

    @Suppress("UNUSED_PARAMETER")
    fun defaultFor(multi: Boolean): String = DEFAULT

    /** قالب خالی یا قالب پیش‌فرض (فعلی یا قدیمی) یعنی قالب سفارشی (امکان اشتراک) استفاده نشده است. */
    fun isDefault(t: String): Boolean = t.isBlank() || t == DEFAULT_FA || t == DEFAULT_EN || t in LEGACY

    /** نام متغیرها به ترتیب نمایش در رابط کاربری */
    val TOKENS = listOf("{sender}", "{body}", "{sim}", "{time}", "{date}")

    /** متغیرهای هوشمند (ویژه‌ی اشتراک): از متن پیامک استخراج می‌شوند */
    val SMART_TOKENS = listOf("{otp}", "{amount}", "{balance}", "{type}", "{category}", "{rule}")

    /** همه‌ی متغیرهای مجاز در قالب */
    val ALL_TOKENS: List<String> get() = TOKENS + SMART_TOKENS

    private val tokenRegex = Regex("\\{(sender|body|sim|time|date|otp|amount|balance|type|category|rule)\\}")

    /** فیلدهای هوشمند برای [render] از نتیجه‌ی تجزیه‌ی پیامک */
    fun extras(p: SmsParser.Result, ruleName: String): Map<String, String> = mapOf(
        "otp" to p.otp,
        "amount" to if (p.hasAmount) Fa.toman(p.amountRial / 10) else "",
        "balance" to if (p.balanceRial > 0) Fa.toman(p.balanceRial / 10) else "",
        "type" to p.kindLabel(),
        "category" to p.categoryLabel(),
        "rule" to ruleName
    )

    /** سربرگ قالب پیش‌فرض (فارسی یا انگلیسی) در ابتدای متن */
    private val HEADER = Regex("^(پیام از [^\\r\\n]+\\r?\\nسیم |Message from [^\\r\\n]+\\r?\\nSIM )[^\\r\\n]*\\r?\\n\\r?\\n")

    /**
     * اگر متن دریافتی قبلاً با قالب پیش‌فرض فوروارد شده، سربرگ دوم اضافه نمی‌شود.
     * اگر چند سربرگ روی هم باشد، فقط آخری (مربوط به فرستنده‌ی اصلی) می‌ماند. متن عادی: null
     */
    fun alreadyForwarded(body: String): String? {
        var text = body
        var header = HEADER.find(text) ?: return null
        while (true) {
            val rest = text.substring(header.value.length)
            header = HEADER.find(rest) ?: return text
            text = rest
        }
    }

    fun render(
        template: String, sender: String, body: String, sim: String, millis: Long,
        extras: Map<String, String> = emptyMap()
    ): String {
        if (isDefault(template)) alreadyForwarded(body)?.let { return it }
        val t = template.ifBlank { "{body}" }
        // جایگزینی در یک مرحله تا اگر متن پیام خودش شامل {sender} بود دوباره جایگزین نشود
        val out = tokenRegex.replace(t) { m ->
            when (m.groupValues[1]) {
                "sender" -> sender
                "body" -> body
                "sim" -> sim
                "time" -> time(millis)
                "date" -> date(millis)
                else -> extras[m.groupValues[1]].orEmpty()
            }
        }
        return out.ifBlank { body }
    }

    fun time(millis: Long): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date(millis))

    /** تاریخ شمسی با ارقام لاتین، مثلاً 1405/08/08 */
    fun date(millis: Long): String = try {
        if (Loc.isFa) IcuDateFormat("yyyy/MM/dd", ULocale("en_US@calendar=persian")).format(Date(millis))
        else SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(millis))
    } catch (e: Exception) {
        SimpleDateFormat("yyyy/MM/dd", Locale.US).format(Date(millis))
    }

    fun dateTime(millis: Long): String = "${date(millis)} · ${time(millis)}"

    /** (تعداد بخش‌های پیامک، تعداد نویسه) */
    fun segments(text: String): Pair<Int, Int> = try {
        val r = SmsMessage.calculateLength(text, false)
        r[0] to r[1]
    } catch (e: Exception) {
        1 to text.length
    }
}
