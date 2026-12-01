package ir.smsforward

/**
 * استخراج کد تأیید (OTP)، مبلغ و مانده از پیامک بانک و سرویس‌ها. بدون وابستگی به اندروید.
 * ارقام فارسی/عربی خودکار به لاتین تبدیل می‌شوند. مبلغ‌ها «ریال» برگردانده می‌شوند
 * (اگر پیامک «تومان» نوشته باشد ×۱۰ می‌شود).
 */
object SmsParser {

    enum class Kind { NONE, DEPOSIT, WITHDRAW }

    class Result(
        val otp: String,
        val amountRial: Long,
        val balanceRial: Long,
        val kind: Kind,
        val links: List<String>,
        val category: String
    ) {
        val hasOtp: Boolean get() = otp.isNotEmpty()
        val hasAmount: Boolean get() = amountRial > 0L
        val hasLink: Boolean get() = links.isNotEmpty()

        /** «واریز» / «برداشت» / خالی */
        /** نام دسته به زبان گوشی (داخل پایگاه داده همیشه فارسی می‌ماند) */
        fun categoryLabel(): String = lx(category)

        fun kindLabel(): String = when (kind) {
            Kind.DEPOSIT -> lx("واریز")
            Kind.WITHDRAW -> lx("برداشت")
            Kind.NONE -> ""
        }
    }

    val EMPTY = Result("", 0L, 0L, Kind.NONE, emptyList(), "")

    private val OTP_WORDS = Regex(
        "(کد|رمز|پسورد|گذرواژه|password|passcode|code|otp|pin|تایید|تأیید|احراز|verification|verify)",
        RegexOption.IGNORE_CASE
    )
    private val CODE = Regex("(?<![\\d,٬.])(\\d{4,8})(?!\\d|[,٬.]\\d)")
    private val MONEY_BEFORE = Regex("(مبلغ|amount|مانده|موجودی|balance|مبلغی)", RegexOption.IGNORE_CASE)
    private val MONEY_AFTER = Regex("^[\\s:]{0,3}(ریال|تومان|rial|irr|toman)", RegexOption.IGNORE_CASE)

    private val AMOUNT = Regex("(?:مبلغ|برداشت|واریز|خرید|پرداخت|انتقال|amount)[^\\d\\n]{0,15}(\\d[\\d,٬]{2,})")
    private val BALANCE = Regex("(?:مانده|موجودی|balance)[^\\d\\n]{0,15}(\\d[\\d,٬]{2,})", RegexOption.IGNORE_CASE)
    private val LOOSE_AMOUNT = Regex("(\\d{1,3}(?:[,٬]\\d{3})+)\\s*(ریال|تومان)")

    private val DEPOSIT = Regex("واریز|deposit|دریافت وجه|credit|افزایش موجودی|حقوق")
    private val WITHDRAW = Regex("برداشت|خرید|پرداخت|انتقال|withdraw|purchase|debit|کارت به کارت|کارمزد|قبض")

    private val LINK = Regex(
        "(?:https?://|www\\.)\\S+|\\b[a-z0-9][a-z0-9-]*\\.(?:ir|com|net|org|xyz|top|click|icu|cc|ly|me|info|online|site|shop|link|co|tk)\\b(?:/\\S*)?",
        RegexOption.IGNORE_CASE
    )

    /** نام دسته‌بندی ← کلمه‌هایی که در متن پیامک می‌آید (برای مدیریت مالی؛ متن پیامک ذخیره نمی‌شود) */
    private val CATEGORIES = listOf(
        "حمل‌ونقل" to Regex("اسنپ|snapp|تپسی|tap30|مترو|بلیط|اتوبوس|تاکسی|کرایه|عوارض|پارک"),
        "سوخت" to Regex("بنزین|سوخت|گازوئیل|جایگاه|پمپ"),
        "خوراک" to Regex("رستوران|کافه|فست ?فود|نانوایی|سوپرمارکت|هایپر|اسنپ ?فود|snappfood|کباب|پیتزا|قنادی|میوه"),
        "خرید" to Regex("دیجی|digikala|فروشگاه|شاپ|مال|بازار|پوشاک|ترب|basalam|باسلام|شهر ?فرش"),
        "قبض و شارژ" to Regex("قبض|شارژ|اینترنت|همراه ?اول|ایرانسل|رایتل|برق|گاز|آب|تلفن"),
        "درمان" to Regex("دارو|داروخانه|بیمارستان|درمانگاه|پزشک|دکتر|آزمایشگاه|بیمه"),
        "کارمزد" to Regex("کارمزد|سود|جریمه"),
        "انتقال" to Regex("کارت به کارت|پایا|ساتنا|انتقال|حواله")
    )

    fun links(body: String): List<String> = LINK.findAll(body).map { it.value }.toList()

    fun parse(body: String): Result {
        if (body.isBlank()) return EMPTY
        val t = TextNorm.fold(body)
        val otp = findOtp(t)
        var amount = 0L
        var amountEnd = -1
        AMOUNT.find(t)?.let {
            amount = digitsToLong(it.groupValues[1])
            amountEnd = it.range.last + 1
        }
        if (amount == 0L) {
            LOOSE_AMOUNT.find(t)?.let {
                amount = digitsToLong(it.groupValues[1])
                if (it.groupValues[2] == "تومان") amount *= 10
            }
        } else if (amountEnd >= 0) {
            val tail = t.substring(amountEnd, minOf(t.length, amountEnd + 8))
            if (tail.contains("تومان")) amount *= 10
        }
        var balance = 0L
        BALANCE.find(t)?.let {
            balance = digitsToLong(it.groupValues[1])
            val tail = t.substring(it.range.last + 1, minOf(t.length, it.range.last + 9))
            if (tail.contains("تومان")) balance *= 10
        }
        val kind = kindOf(t, amount > 0)
        val cat = if (amount > 0) categoryOf(t) else ""
        return Result(otp, amount, balance, kind, links(body), cat)
    }

    private fun findOtp(t: String): String {
        for (m in CODE.findAll(t)) {
            val start = m.range.first
            val end = m.range.last + 1
            val before = t.substring(maxOf(0, start - 30), start)
            val after = t.substring(end, minOf(t.length, end + 25))
            if (MONEY_BEFORE.containsMatchIn(before.takeLast(14))) continue
            if (MONEY_AFTER.containsMatchIn(after)) continue
            if (OTP_WORDS.containsMatchIn(before) || OTP_WORDS.containsMatchIn(after)) return m.value
        }
        return ""
    }

    private fun digitsToLong(s: String): Long {
        val d = s.filter { it in '0'..'9' }
        return if (d.isEmpty() || d.length > 15) 0L else d.toLong()
    }

    private fun kindOf(t: String, hasAmount: Boolean): Kind {
        if (!hasAmount) return Kind.NONE
        val dep = DEPOSIT.find(t)?.range?.first ?: Int.MAX_VALUE
        val wd = WITHDRAW.find(t)?.range?.first ?: Int.MAX_VALUE
        if (dep != Int.MAX_VALUE || wd != Int.MAX_VALUE) return if (dep < wd) Kind.DEPOSIT else Kind.WITHDRAW
        if (Regex("\\d[\\d,]*\\+").containsMatchIn(t)) return Kind.DEPOSIT
        if (Regex("-\\s?\\d[\\d,]*").containsMatchIn(t)) return Kind.WITHDRAW
        return Kind.NONE
    }

    private fun categoryOf(t: String): String =
        CATEGORIES.firstOrNull { it.second.containsMatchIn(t) }?.first ?: "سایر"
}

/** تشخیص پیامک تبلیغاتی و مشکوک (فیشینگ). همه‌چیز روی خود گوشی است. */
object SpamGuard {

    class Verdict(val promo: Boolean, val suspicious: Boolean, val reasons: List<String>)

    private val SHORTENERS = Regex(
        "\\b(bit\\.ly|tinyurl\\.com|cutt\\.ly|t\\.co|rb\\.gy|is\\.gd|goo\\.gl|shorturl\\.at|rebrand\\.ly|tiny\\.cc|ow\\.ly)\\b",
        RegexOption.IGNORE_CASE
    )
    private val BAD_TLD = Regex("\\.(xyz|top|click|icu|cc|tk|ly|link|online|site|work|buzz|rest)(/|\\b)", RegexOption.IGNORE_CASE)
    private val IP_URL = Regex("https?://\\d{1,3}(?:\\.\\d{1,3}){3}")
    private val URGENT = Regex(
        "مسدود|بلاک|مسدودی|تعلیق|منقضی|بروزرسانی ?حساب|به ?روزرسانی ?حساب|تایید ?هویت|احراز ?هویت|برنده|جایزه|کمک ?هزینه|یارانه|سهام ?عدالت|وام|ثبت ?نام|جریمه|پلیس|راهور|ثنا|رمز ?دوم|رمز ?پویا|cvv2?|verify|suspend|locked|prize"
    )
    private val ASKS_SECRET = Regex("رمز ?دوم|cvv2?|کد ?cvv|شماره ?کارت.*رمز|پین ?کارت|رمز ?اینترنتی")
    private val PROMO = Regex("لغو\\s*[0-9]{1,3}|لغو ?عضویت|ارسال ?لغو|تخفیف|%\\s?تخفیف|فروش ?ویژه|کد ?تخفیف|off\\b|sale\\b", RegexOption.IGNORE_CASE)

    fun assess(sender: String, body: String): Verdict {
        val t = TextNorm.fold(body)
        val reasons = ArrayList<String>()
        val links = SmsParser.links(body)
        var suspicious = false
        if (ASKS_SECRET.containsMatchIn(t)) {
            suspicious = true
            reasons += lx("درخواست رمز دوم/CVV2")
        }
        if (links.isNotEmpty()) {
            val joined = links.joinToString(" ")
            if (IP_URL.containsMatchIn(joined)) { suspicious = true; reasons += lx("لینک با آدرس عددی (IP)") }
            if (SHORTENERS.containsMatchIn(joined)) { suspicious = true; reasons += lx("لینک کوتاه‌شده") }
            if (BAD_TLD.containsMatchIn(joined)) { suspicious = true; reasons += lx("دامنه‌ی مشکوک") }
            if (URGENT.containsMatchIn(t)) { suspicious = true; reasons += lx("لینک همراه با پیام فوری/تهدیدی") }
        }
        // پیام فوری بدون لینک ولی از فرستنده‌ی شماره‌ی معمولی (نه سرشماره‌ی بانک/سازمان)
        val numericSender = sender.isNotBlank() && sender.trim().let { s -> s.all { it.isDigit() || it == '+' } && s.length >= 10 }
        if (!suspicious && numericSender && URGENT.containsMatchIn(t) && links.isNotEmpty()) {
            suspicious = true
            reasons += lx("شماره‌ی عادی با لینک و پیام فوری")
        }
        val promo = PROMO.containsMatchIn(t) && !suspicious
        return Verdict(promo, suspicious, reasons.distinct())
    }
}
