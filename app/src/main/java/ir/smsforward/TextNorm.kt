package ir.smsforward

/**
 * کمکی‌های متنی بدون وابستگی به اندروید (قابل تست روی JVM).
 */
object TextNorm {

    /** ارقام فارسی و عربی را به لاتین برمی‌گرداند. */
    fun latinDigits(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    in '۰'..'۹' -> '0' + (ch - '۰')
                    in '٠'..'٩' -> '0' + (ch - '٠')
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    /**
     * شکل یکسان برای مقایسه: ارقام لاتین، حروف کوچک، «ك/ي» عربی به «ک/ی» فارسی،
     * حذف نیم‌فاصله، کشیده و اعراب. (جستجوی «کد» و «كد» یکی می‌شود.)
     */
    fun fold(s: String): String {
        val sb = StringBuilder(s.length)
        for (ch in latinDigits(s)) {
            when (ch) {
                'ك' -> sb.append('ک')
                'ي', 'ى' -> sb.append('ی')
                '‌', '‍', '‎', '‏', 'ـ' -> {}
                in 'ً'..'ٟ' -> {}
                else -> sb.append(ch.lowercaseChar())
            }
        }
        return sb.toString()
    }

    /** شکستن لیست با جداکننده‌های , ، ; و خط جدید */
    fun splitList(raw: String): List<String> =
        raw.split(",", "،", "\n", ";").map { it.trim() }.filter { it.isNotEmpty() }
}

/** Base64 ساده (RFC 4648) بدون وابستگی به اندروید؛ برای SMTP، رمزنگاری و ذخیره. */
object B64 {
    private const val TABLE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private val REV = IntArray(128) { -1 }.also { r -> TABLE.forEachIndexed { i, c -> r[c.code] = i } }

    fun encode(data: ByteArray): String {
        val sb = StringBuilder((data.size + 2) / 3 * 4)
        var i = 0
        while (i < data.size) {
            val b0 = data[i].toInt() and 0xFF
            val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else -1
            val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else -1
            sb.append(TABLE[b0 shr 2])
            sb.append(TABLE[((b0 and 3) shl 4) or (if (b1 >= 0) b1 shr 4 else 0)])
            sb.append(if (b1 >= 0) TABLE[((b1 and 15) shl 2) or (if (b2 >= 0) b2 shr 6 else 0)] else '=')
            sb.append(if (b2 >= 0) TABLE[b2 and 63] else '=')
            i += 3
        }
        return sb.toString()
    }

    /** null اگر ورودی Base64 معتبر نباشد */
    fun decode(text: String): ByteArray? {
        val s = text.filter { !it.isWhitespace() }.trimEnd('=')
        val out = java.io.ByteArrayOutputStream(s.length * 3 / 4)
        var acc = 0
        var bits = 0
        for (ch in s) {
            val v = if (ch.code < 128) REV[ch.code] else -1
            if (v < 0) return null
            acc = (acc shl 6) or v
            bits += 6
            if (bits >= 8) {
                bits -= 8
                out.write((acc shr bits) and 0xFF)
            }
        }
        return out.toByteArray()
    }

    fun encode(s: String): String = encode(s.toByteArray(Charsets.UTF_8))

    /** بریدن به خط‌های ۷۶ نویسه‌ای (برای بدنه‌ی ایمیل) */
    fun wrap(b64: String): String = b64.chunked(76).joinToString("\r\n")
}
