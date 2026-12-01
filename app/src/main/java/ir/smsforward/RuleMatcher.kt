package ir.smsforward

/**
 * شرط‌های پیشرفته‌ی یک قانون؛ جدا از [Rule] تا بدون اندروید قابل تست باشد.
 *
 * [bodyMode]: 0 بدون فیلتر، 1 شامل «هرکدام» از کلمه‌ها، 2 شامل «همه‌ی» کلمه‌ها، 3 عبارت منظم (Regex).
 * [fromMin]/[toMin]: بازه‌ی روزانه به دقیقه از نیمه‌شب (۱- = خاموش). اگر شروع بزرگ‌تر از پایان باشد بازه از نیمه‌شب می‌گذرد.
 * [daysMask]: بیت ۰ = شنبه … بیت ۶ = جمعه؛ ۰ یعنی همه‌ی روزها.
 * [requireExtract]: 0 هیچ، 1 فقط اگر کد تأیید داشته باشد، 2 فقط اگر مبلغ داشته باشد.
 */
class MatchSpec(
    val bodyMode: Int = 0,
    val terms: List<String> = emptyList(),
    val regex: String = "",
    val exclude: List<String> = emptyList(),
    val minLen: Int = 0,
    val fromMin: Int = -1,
    val toMin: Int = -1,
    val daysMask: Int = 0,
    val requireExtract: Int = 0
) {
    val hasBodyFilter: Boolean get() = bodyMode != 0 || exclude.isNotEmpty() || minLen > 0
    val hasSchedule: Boolean get() = (fromMin >= 0 && toMin >= 0) || (daysMask in 1..126)
}

object RuleMatcher {
    const val ALL_DAYS = 127

    /** Calendar.DAY_OF_WEEK (یکشنبه=۱ … شنبه=۷) ← نمایه‌ی ایرانی (شنبه=۰ … جمعه=۶) */
    fun dayIndex(calendarDow: Int): Int = calendarDow % 7

    fun inWindow(fromMin: Int, toMin: Int, nowMin: Int): Boolean {
        if (fromMin < 0 || toMin < 0) return true
        return if (fromMin <= toMin) nowMin in fromMin..toMin else nowMin >= fromMin || nowMin <= toMin
    }

    fun dayAllowed(mask: Int, dayIdx: Int): Boolean {
        if (mask <= 0 || mask >= ALL_DAYS) return true
        return (mask shr dayIdx) and 1 == 1
    }

    /** true اگر [body] با همه‌ی شرط‌های [s] بخواند. [dayIdx] نمایه‌ی ایرانی روز هفته است. */
    fun matches(s: MatchSpec, body: String, parsed: SmsParser.Result, nowMin: Int, dayIdx: Int): Boolean {
        if (!inWindow(s.fromMin, s.toMin, nowMin)) return false
        if (!dayAllowed(s.daysMask, dayIdx)) return false
        if (s.minLen > 0 && body.trim().length < s.minLen) return false
        when (s.requireExtract) {
            1 -> if (!parsed.hasOtp) return false
            2 -> if (!parsed.hasAmount) return false
        }
        val t = TextNorm.fold(body)
        if (s.exclude.any { it.isNotBlank() && t.contains(TextNorm.fold(it)) }) return false
        return when (s.bodyMode) {
            1 -> s.terms.isEmpty() || s.terms.any { it.isNotBlank() && t.contains(TextNorm.fold(it)) }
            2 -> s.terms.all { it.isBlank() || t.contains(TextNorm.fold(it)) }
            3 -> regexMatches(s.regex, body)
            else -> true
        }
    }

    /** Regex نامعتبر یعنی «نخواند» (و برنامه خراب نمی‌شود). متن بسیار بلند بریده می‌شود. */
    fun regexMatches(pattern: String, body: String): Boolean {
        if (pattern.isBlank()) return true
        return try {
            Regex(pattern, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
                .containsMatchIn(TextNorm.latinDigits(body).take(2000))
        } catch (e: Exception) {
            false
        }
    }

    /** پیام خطای خوانا برای Regex نامعتبر؛ null یعنی معتبر است. */
    fun regexError(pattern: String): String? {
        if (pattern.isBlank()) return lx("عبارت منظم خالی است")
        return try {
            Regex(pattern)
            null
        } catch (e: Exception) {
            e.message?.lineSequence()?.firstOrNull() ?: lx("عبارت منظم معتبر نیست")
        }
    }
}

/** حذف پیامک تکراری (بعضی گوشی‌ها یک پیامک را دو بار می‌رسانند) و سقف تعداد در دقیقه. */
class RecentGate(private val dedupeMs: Long = 90_000L, private val perMinute: Int = 30) {
    private val seen = HashMap<String, Long>()
    private val stamps = ArrayDeque<Long>()

    enum class Verdict { OK, DUPLICATE, RATE_LIMITED }

    @Synchronized
    fun check(key: String, now: Long): Verdict {
        val it = seen.entries.iterator()
        while (it.hasNext()) if (now - it.next().value > dedupeMs || now < 0) it.remove()
        val prev = seen[key]
        if (prev != null && now - prev in 0..dedupeMs) return Verdict.DUPLICATE
        while (stamps.isNotEmpty() && now - stamps.first() > 60_000L) stamps.removeFirst()
        if (perMinute > 0 && stamps.size >= perMinute) return Verdict.RATE_LIMITED
        seen[key] = now
        stamps.addLast(now)
        return Verdict.OK
    }
}
