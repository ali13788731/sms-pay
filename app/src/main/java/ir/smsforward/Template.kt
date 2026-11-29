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
    const val DEFAULT = "پیام از {sender}\nسیم {sim} · {date} · {time}\n\n{body}"

    /** همان قالب پیش‌فرض (دیگر فرقی بین تک‌سیم و دو‌سیم نیست؛ {sim} همیشه مقدار دارد) */
    const val DEFAULT_SINGLE = DEFAULT

    /** قالب‌های پیش‌فرض نسخه‌های قبلی؛ هنوز «پیش‌فرض» حساب می‌شوند و خودکار به قالب جدید می‌روند */
    private val LEGACY = setOf(
        "پیام از {sender} (سیم {sim}):\n{body}",
        "پیام از {sender}:\n{body}"
    )

    @Suppress("UNUSED_PARAMETER")
    fun defaultFor(multi: Boolean): String = DEFAULT

    /** قالب خالی یا قالب پیش‌فرض (فعلی یا قدیمی) یعنی قالب سفارشی (امکان اشتراک) استفاده نشده است. */
    fun isDefault(t: String): Boolean = t.isBlank() || t == DEFAULT || t in LEGACY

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
        "category" to p.category,
        "rule" to ruleName
    )

    fun render(
        template: String, sender: String, body: String, sim: String, millis: Long,
        extras: Map<String, String> = emptyMap()
    ): String {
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
        IcuDateFormat("yyyy/MM/dd", ULocale("en_US@calendar=persian")).format(Date(millis))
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
