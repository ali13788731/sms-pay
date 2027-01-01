package ir.smsforward

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * یک «قانون انتقال»: چه پیامک‌هایی (سیم و فرستنده)، به چه کسانی (یک یا چند مقصد)،
 * با چه قالبی و از کدام سیم ارسال شود. هر قانون مستقل از قانون‌های دیگر است.
 */
data class Rule(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val enabled: Boolean = true,
    /** سیم دریافت: 0=هر دو، 1=سیم ۱، 2=سیم ۲ */
    val recvSim: Int = 0,
    val allSenders: Boolean = true,
    val senders: List<String> = emptyList(),
    val targets: List<String> = emptyList(),
    /** ارسال با: 0=همان سیم دریافت، 1=سیم ۱، 2=سیم ۲ */
    val sendSim: Int = 0,
    val template: String = Template.DEFAULT,
    /**
     * خالی = عادی. «expired» = با پایان اشتراک، چون از امکانات ویژه استفاده می‌کرد غیرفعال شده
     * و با تمدید اشتراک دوباره فعال می‌شود.
     */
    val lock: String = "",
    /** کد امکانات ویژه‌ای که این قانون استفاده می‌کرد (فقط وقتی [lock] پر است) */
    val lockedUses: List<String> = emptyList(),

    // ---------------------------------------------------------- امکانات پیشرفته (ویژه‌ی اشتراک)
    /** شناسه‌ی کانال‌های اینترنتی (تلگرام، بله، …) که این قانون به آن‌ها هم می‌فرستد */
    val channelIds: List<String> = emptyList(),
    /** منبع پیام: 0=پیامک، 1=اعلان برنامه‌ها */
    val src: Int = 0,
    /** فیلتر متن: 0 بدون فیلتر، 1 شامل هرکدام، 2 شامل همه، 3 عبارت منظم */
    val bodyMode: Int = 0,
    val terms: List<String> = emptyList(),
    val regex: String = "",
    val exclude: List<String> = emptyList(),
    val minLen: Int = 0,
    /** بازه‌ی زمانی روزانه (دقیقه از نیمه‌شب)، ۱- = خاموش */
    val fromMin: Int = -1,
    val toMin: Int = -1,
    /** روزهای هفته؛ بیت ۰ = شنبه … بیت ۶ = جمعه؛ ۰ = همه */
    val daysMask: Int = 0,
    /** 0 هیچ، 1 فقط اگر کد تأیید دارد، 2 فقط اگر مبلغ دارد */
    val requireExtract: Int = 0,
    /** اولویت اجرا: ۰ عادی، ۱ بالا، ۲ خیلی بالا */
    val priority: Int = 0,
    /** بعد از این قانون، قانون‌های بعدی بررسی نشوند */
    val stopAfter: Boolean = false,

    // ---------------------------------------------------------- اولویت ارسال: اینترنت یا پیامک
    /** false = هم‌زمان پیامک و کانال (رفتار قبلی)؛ true = اول اینترنت، پیامک فقط پشتیبان */
    val smsBackup: Boolean = false,
    /** true = پیامک فقط وقتی گوشی اینترنت ندارد؛ false = هر وقت پیام از اینترنت نرسید */
    val backupOfflineOnly: Boolean = false,
    /** چند دقیقه صبر برای برگشتن اینترنت (۰ = فوری) */
    val backupWaitMin: Int = 0,
    /** بعد از پیامک، وقتی اینترنت برگشت به کانال هم برسد */
    val backupLate: Boolean = true,
    /** سقف پیامک پشتیبان در روز (۰ = بدون سقف) */
    val backupCap: Int = 0
) {
    fun spec(): MatchSpec = MatchSpec(bodyMode, terms, regex, exclude, minLen, fromMin, toMin, daysMask, requireExtract)

    /** آیا هیچ‌کدام از تنظیمات پیشرفته‌ی فیلتر/زمان/اولویت فعال است */
    fun hasAdvancedFilter(): Boolean =
        spec().hasBodyFilter || requireExtract != 0 || priority != 0 || stopAfter

    fun hasSchedule(): Boolean = spec().hasSchedule

    fun displayName(c: Context, index: Int): String =
        name.takeUnless { it.matches(Regex("(Rule|قانون) [0-9۰-۹]+")) }.orEmpty().ifBlank { c.getString(R.string.rule_default_name, index + 1) }

    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("name", name)
        .put("enabled", enabled)
        .put("recvSim", recvSim)
        .put("allSenders", allSenders)
        .put("senders", JSONArray(senders))
        .put("targets", JSONArray(targets))
        .put("sendSim", sendSim)
        .put("template", template)
        .put("lock", lock)
        .put("lockedUses", JSONArray(lockedUses))
        .put("channelIds", JSONArray(channelIds))
        .put("src", src)
        .put("bodyMode", bodyMode)
        .put("terms", JSONArray(terms))
        .put("regex", regex)
        .put("exclude", JSONArray(exclude))
        .put("minLen", minLen)
        .put("fromMin", fromMin)
        .put("toMin", toMin)
        .put("daysMask", daysMask)
        .put("requireExtract", requireExtract)
        .put("priority", priority)
        .put("stopAfter", stopAfter)
        .put("smsBackup", smsBackup)
        .put("backupOfflineOnly", backupOfflineOnly)
        .put("backupWaitMin", backupWaitMin)
        .put("backupLate", backupLate)
        .put("backupCap", backupCap)

    companion object {
        private fun strings(a: JSONArray?): List<String> =
            if (a == null) emptyList() else (0 until a.length()).map { a.getString(it) }

        fun fromJson(o: JSONObject) = Rule(
            id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
            name = o.optString("name"),
            enabled = o.optBoolean("enabled", true),
            recvSim = o.optInt("recvSim", 0).coerceIn(0, 2),
            allSenders = o.optBoolean("allSenders", true),
            senders = strings(o.optJSONArray("senders")),
            targets = strings(o.optJSONArray("targets")),
            sendSim = o.optInt("sendSim", 0).coerceIn(0, 2),
            template = o.optString("template", Template.DEFAULT),
            lock = o.optString("lock"),
            lockedUses = strings(o.optJSONArray("lockedUses")),
            channelIds = strings(o.optJSONArray("channelIds")),
            src = o.optInt("src", 0).coerceIn(0, 1),
            bodyMode = o.optInt("bodyMode", 0).coerceIn(0, 3),
            terms = strings(o.optJSONArray("terms")),
            regex = o.optString("regex"),
            exclude = strings(o.optJSONArray("exclude")),
            minLen = o.optInt("minLen", 0).coerceAtLeast(0),
            fromMin = o.optInt("fromMin", -1),
            toMin = o.optInt("toMin", -1),
            daysMask = o.optInt("daysMask", 0).coerceIn(0, 127),
            requireExtract = o.optInt("requireExtract", 0).coerceIn(0, 2),
            priority = o.optInt("priority", 0).coerceIn(0, 2),
            stopAfter = o.optBoolean("stopAfter", false),
            smsBackup = o.optBoolean("smsBackup", false),
            backupOfflineOnly = o.optBoolean("backupOfflineOnly", false),
            backupWaitMin = o.optInt("backupWaitMin", 0).coerceIn(0, 60),
            backupLate = o.optBoolean("backupLate", true),
            backupCap = o.optInt("backupCap", 0).coerceIn(0, 1000)
        )

        const val LOCK_EXPIRED = "expired"
    }
}
