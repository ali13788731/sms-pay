package ir.smsforward

/** نوع کانال ارسال (غیر از پیامک). */
enum class ChannelType(val code: String, val title: String, val tagline: String) {
    TELEGRAM("telegram", lx("تلگرام"), lx("ارسال به چت، گروه یا کانال با ربات تلگرام")),
    BALE("bale", lx("بله"), lx("ارسال با ربات بله؛ بدون نیاز به فیلترشکن")),
    EITAA("eitaa", lx("ایتا (ایتایار)"), lx("ارسال به کانال ایتا از طریق سرویس ایتایار")),
    RUBIKA("rubika", lx("روبیکا"), lx("ارسال با ربات روبیکا؛ بدون نیاز به فیلترشکن")),
    WEBHOOK("webhook", lx("وب‌هوک (سرور شما)"), lx("ارسال JSON به آدرس دلخواه؛ برای برنامه‌نویس‌ها، n8n، Zapier و…")),
    EMAIL("email", lx("ایمیل"), lx("ارسال با SMTP (جیمیل، یاهو، سرور خودتان)")),
    NTFY("ntfy", lx("ntfy (اعلان فوری)"), lx("اعلان روی گوشی/کامپیوتر دیگر بدون ثبت‌نام"));

    companion object {
        fun byCode(code: String): ChannelType? = values().firstOrNull { it.code == code }
    }
}

/**
 * یک کانال ذخیره‌شده. معنی فیلدها به نوع بستگی دارد:
 * - تلگرام/بله: [token] توکن ربات، [chatId] شناسه‌ی چت، [server] آدرس جایگزین API (اختیاری؛ برای پروکسی)
 * - ایتا/روبیکا: [token] توکن ربات، [chatId] شناسه‌ی کانال/چت
 * - وب‌هوک: [server] آدرس، [token] مقدار هدر Authorization (اختیاری)، [secret] کلید امضای HMAC (اختیاری)،
 *   [cipher] رمز رمزنگاری AES (اختیاری)
 * - ایمیل: [server] سرور SMTP، [port]، [user] نام کاربری، [token] رمز، [from] فرستنده، [chatId] گیرنده(ها)
 * - ntfy: [server] سرور (پیش‌فرض ntfy.sh)، [chatId] نام topic، [token] توکن دسترسی (اختیاری)
 */
data class Channel(
    val id: String,
    val type: ChannelType,
    val name: String,
    val token: String = "",
    val chatId: String = "",
    val server: String = "",
    val user: String = "",
    val from: String = "",
    val port: Int = 0,
    val secret: String = "",
    val cipher: String = "",
    val enabled: Boolean = true
) {
    /** شکل کوتاه برای نمایش در فهرست (بدون افشای توکن) */
    fun summary(): String = when (type) {
        ChannelType.TELEGRAM, ChannelType.BALE, ChannelType.RUBIKA, ChannelType.EITAA ->
            lx("چت: ") + chatId.ifBlank { lx("تعیین نشده") }
        ChannelType.WEBHOOK -> server.removePrefix("https://").take(40)
        ChannelType.EMAIL -> lx("به: ") + chatId
        ChannelType.NTFY -> "topic: " + chatId
    }
}

/** پیامی که به یک کانال می‌رود: متن آماده + فیلدهای ساختاریافته (برای وب‌هوک/ایمیل) */
class OutMessage(
    val text: String,
    val sender: String,
    val body: String,
    val sim: String,
    val time: Long,
    val rule: String,
    val otp: String = "",
    val amountRial: Long = 0L,
    val balanceRial: Long = 0L,
    val kind: String = ""
)

class SendResult(val ok: Boolean, val retryable: Boolean, val error: String) {
    companion object {
        val OK = SendResult(true, false, "")
        fun retry(e: String) = SendResult(false, true, e)
        fun fail(e: String) = SendResult(false, false, e)
    }
}
