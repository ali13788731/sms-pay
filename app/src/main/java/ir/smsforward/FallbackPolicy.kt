package ir.smsforward

/**
 * تصمیم «پیامک پشتیبان»: منطق خالص (بدون وابستگی به اندروید) تا قابل تست باشد.
 *
 * connected = گوشی به شبکه‌ای وصل است (وای‌فای/دیتا) · validated = اندروید اینترنت آن شبکه را تأیید کرده.
 * total/failed/dead = تعداد کانال‌ها / آن‌هایی که دست‌کم یک بار شکست خورده‌اند / آن‌هایی که دیگر تلاش نمی‌شوند.
 * رسیدن پیام به حتی یک کانال، برنامه‌ی پشتیبان را همان لحظه حذف می‌کند و به این‌جا نمی‌رسد.
 */
object FallbackPolicy {
    enum class Decision { WAIT, SEND_NO_INTERNET, SEND_CHANNEL_FAILED, DROP }

    /** بیشترین انتظار برای پاسخ کانال وقتی تأخیر «فوری» است و شبکه وصل است */
    const val HANG_MS = 60_000L
    const val MAX_AGE_MS = 24L * 60 * 60 * 1000
    private const val RECHECK_MS = 5L * 60 * 1000

    fun decide(
        ageMs: Long, waitMs: Long, offlineOnly: Boolean, connected: Boolean, validated: Boolean,
        total: Int, failed: Int, dead: Int
    ): Decision {
        val waited = ageMs >= waitMs
        val offline = if (offlineOnly) !validated else !connected
        if (offline) return if (waited) Decision.SEND_NO_INTERNET else Decision.WAIT
        if (offlineOnly) return if (dead >= total || ageMs >= MAX_AGE_MS) Decision.DROP else Decision.WAIT
        val allFailed = failed >= total || dead >= total
        return if (waited && (allFailed || ageMs >= maxOf(waitMs, HANG_MS))) Decision.SEND_CHANNEL_FAILED
        else Decision.WAIT
    }

    /** زمان بررسی بعدی (میلی‌ثانیه از همین حالا) */
    fun nextCheckMs(ageMs: Long, waitMs: Long, offlineOnly: Boolean): Long = when {
        ageMs < waitMs -> waitMs - ageMs
        !offlineOnly && ageMs < HANG_MS -> HANG_MS - ageMs
        else -> RECHECK_MS
    }
}
