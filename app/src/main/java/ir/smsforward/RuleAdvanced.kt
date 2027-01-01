package ir.smsforward

import android.app.TimePickerDialog
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup

/**
 * بخش «پیشرفته» صفحه‌ی ویرایش قانون (برنامه‌نویسی‌شده): کانال‌ها، منبع، فیلتر متن، زمان‌بندی، اولویت.
 * بدون اشتراک فقط کارت قفل نشان داده می‌شود و مقدارهای قبلی قانون دست‌نخورده می‌مانند.
 */
class RuleAdvanced(private val act: BaseActivity, host: LinearLayout, channelsHost: LinearLayout, private val base: Rule, private val premium: Boolean, private val smartTokenInsert: (String) -> Unit) {
    private val u = Ui(act)
    private var channelIds = base.channelIds.toMutableSet()
    private var src = base.src
    private var bodyMode = base.bodyMode
    private var requireExtract = base.requireExtract
    private var priority = base.priority
    private var stopAfter = base.stopAfter
    private var fromMin = base.fromMin
    private var toMin = base.toMin
    private var days = base.daysMask
    private var smsBackup = base.smsBackup
    private var offlineOnly = base.backupOfflineOnly
    private var waitMin = base.backupWaitMin
    private var late = base.backupLate
    private var cap = base.backupCap
    private lateinit var terms: EditText
    private lateinit var regex: EditText
    private lateinit var exclude: EditText
    private lateinit var minLen: EditText
    private lateinit var fromBtn: MaterialButton
    private lateinit var toBtn: MaterialButton
    private val dayChips = ArrayList<Chip>()

    /** بدون اشتراک همه‌ی گزینه‌ها دیده می‌شوند ولی کم‌رنگ‌اند و لمسشان صفحه‌ی راهنمای اشتراک را باز می‌کند */
    private val locked = !premium

    init {
        host.removeAllViews()
        channelsHost.removeAllViews()
        buildChannels(channelsHost)
        if (locked) host.addView(u.hint(act.getString(R.string.adv_locked_hint)).apply { setPadding(u.dp(4), 0, u.dp(4), u.dp(10)) })
        buildForm(host)
    }

    private fun disable(v: View) {
        v.isEnabled = false
        if (v is ViewGroup) for (i in 0 until v.childCount) disable(v.getChildAt(i))
    }

    private fun section(host: LinearLayout, title: String, feat: Feature, help: String, content: LinearLayout.() -> Unit) {
        val body = u.column()
        body.content()
        // عنوان و علامت سؤال همیشه قابل لمس‌اند؛ فقط خودِ گزینه‌ها برای بدون اشتراک قفل می‌شوند
        val card = u.card {
            addView(u.sectionTitle(title, locked, help))
            if (!locked) addView(body) else {
                body.alpha = 0.55f
                disable(body)
                addView(FrameLayout(act).apply {
                    addView(body)
                    addView(View(act).apply {
                        layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                        isClickable = true
                        setOnClickListener { act.showPremium(feat) }
                    })
                })
            }
        }
        host.addView(card)
    }

    private fun chips(options: List<String>, selected: Int, onPick: (Int) -> Unit): ChipGroup = ChipGroup(act).apply {
        isSingleSelection = true
        isSelectionRequired = true
        options.forEachIndexed { i, t ->
            addView(Chip(act).apply {
                text = t; isCheckable = true; id = View.generateViewId(); isChecked = i == selected
                setOnClickListener { onPick(i) }
            })
        }
    }

    /** کانال‌های اینترنتی: داخل کارت «به چه کسانی ارسال شود؟» کنار شماره‌ها؛ هر کدام یا هر دو قابل انتخاب‌اند. */
    private fun buildChannels(host: LinearLayout) {
        host.addView(u.sectionTitle(lx("ارسال به کانال‌های اینترنتی"), locked, "channels"))
        host.addView(u.hint(lx("اختیاری: می‌توانید فقط به شماره‌ها، فقط به کانال‌ها یا هر دو بفرستید.")).apply { setPadding(0, u.dp(4), 0, u.dp(6)) })
        val body = u.column()
        val all = ChannelStore.all(act)
        if (all.isEmpty()) {
            body.addView(u.hint(lx("هنوز کانالی ندارید.")))
            body.addView(u.button(lx("افزودن کانال (با آموزش)"), false) { act.startActivity(android.content.Intent(act, ChannelsActivity::class.java)) })
        } else all.forEach { ch ->
            body.addView(u.checkBox((ch.name.ifBlank { ch.type.title }) + " · " + ch.type.title, ch.id in channelIds) { v ->
                if (v) channelIds.add(ch.id) else channelIds.remove(ch.id)
            })
        }
        buildRoute(body)
        if (!locked) host.addView(body) else {
            body.alpha = 0.55f
            disable(body)
            host.addView(FrameLayout(act).apply {
                addView(body)
                addView(View(act).apply {
                    layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                    isClickable = true
                    setOnClickListener { act.showPremium(Feature.CHANNELS) }
                })
            })
        }
    }

    /** اولویت ارسال: هم‌زمان، یا اول اینترنت و پیامک فقط پشتیبان */
    private fun buildRoute(host: LinearLayout) {
        val waits = listOf(0, 1, 5, 15)
        val caps = listOf(0, 10, 30, 100)
        val details = u.column()
        host.addView(u.text(lx("اولویت ارسال"), 13f, true).apply { setPadding(0, u.dp(10), 0, 0) })
        host.addView(chips(listOf(lx("هم‌زمان پیامک و اینترنت"), lx("اول اینترنت، پیامک پشتیبان")), if (smsBackup) 1 else 0) {
            smsBackup = it == 1
            details.visibility = if (smsBackup) View.VISIBLE else View.GONE
        })
        details.addView(u.hint(lx("تا وقتی پیام از اینترنت برسد پیامکی فرستاده نمی‌شود. رسیدن به یک کانال کافی است. شماره و کانال هر دو لازم‌اند.")))
        details.addView(u.text(lx("پیامک شود وقتی…"), 13f, true))
        details.addView(chips(listOf(lx("پیام از اینترنت نرسید"), lx("فقط گوشی اینترنت ندارد")), if (offlineOnly) 1 else 0) { offlineOnly = it == 1 })
        details.addView(u.hint(lx("گزینه‌ی اول قطعی، فیلترشدن و خرابی سرویس را هم پوشش می‌دهد.")))
        details.addView(u.text(lx("قبل از پیامک صبر کن"), 13f, true))
        details.addView(chips(waits.map { if (it == 0) lx("فوری") else lx("{0} دقیقه", Fa.num(it)) }, waits.indexOf(waitMin).coerceAtLeast(0)) { waitMin = waits[it] })
        details.addView(u.text(lx("سقف پیامک پشتیبان در روز"), 13f, true))
        details.addView(chips(caps.map { if (it == 0) lx("بدون سقف") else Fa.num(it) }, caps.indexOf(cap).coerceAtLeast(0)) { cap = caps[it] })
        details.addView(u.checkBox(lx("بعد از پیامک، وقتی اینترنت برگشت به کانال هم بفرست"), late) { late = it })
        details.addView(u.hint(lx("ممکن است گوشی در حالت خواب چند دقیقه دیرتر پیامک کند. «ارسال آزمایشی» هر دو راه را هم‌زمان امتحان می‌کند.")))
        details.visibility = if (smsBackup) View.VISIBLE else View.GONE
        host.addView(details)
    }

    /** کانال‌های انتخاب‌شده‌ی موجود (برای ارسال آزمایشی) */
    fun selectedChannels(): List<Channel> =
        if (!premium) emptyList() else channelIds.mapNotNull { ChannelStore.get(act, it) }

    private fun buildForm(host: LinearLayout) {
        // فیلتر متن
        section(host, lx("فیلتر متن پیام"), Feature.ADV_FILTER, "body_filter") {
            addView(chips(listOf(lx("بدون فیلتر"), lx("شامل یکی از"), lx("شامل همه‌ی"), lx("عبارت منظم")), bodyMode) { bodyMode = it })
            terms = u.input(lx("کلمات (با ویرگول): مثلاً واریز, برداشت"), base.terms.joinToString(", "))
            regex = u.input(lx("Regex: مثلاً \\d{5,6}"), base.regex, ltr = true)
            exclude = u.input(lx("کلمات ممنوع (با ویرگول): مثلاً تخفیف, عضویت"), base.exclude.joinToString(", "))
            minLen = u.input(lx("حداقل طول پیام (۰ = بدون قید)"), if (base.minLen > 0) base.minLen.toString() else "", number = true)
            addView(terms); addView(regex); addView(exclude); addView(minLen)
            addView(u.hint(lx("فیلتر «شامل» برای حالت ۲ و ۳؛ Regex برای حالت ۴. کلمات ممنوع و حداقل طول همیشه اعمال می‌شود.")))
            addView(u.withHelp(u.text(lx("فقط اگر پیام…"), 13f, true), "require_extract", fill = false))
            addView(chips(listOf(lx("هر پیامی"), lx("کد تأیید دارد"), lx("مبلغ دارد")), requireExtract) { requireExtract = it })
        }
        // زمان‌بندی
        section(host, lx("زمان‌بندی"), Feature.SCHEDULE, "schedule") {
            val r = u.row()
            fromBtn = u.button(timeLabel(lx("از"), fromMin), false) { pickTime(true) }
            toBtn = u.button(timeLabel(lx("تا"), toMin), false) { pickTime(false) }
            r.addView(u.weight(fromBtn)); r.addView(u.weight(toBtn))
            addView(r)
            addView(u.button(lx("همه‌ی ساعت‌ها"), false) { fromMin = -1; toMin = -1; refreshTimes() })
            addView(u.text(lx("روزهای هفته (هیچ‌کدام = همه)"), 13f, true))
            val g = ChipGroup(act)
            listOf(lx("شنبه"), lx("یکشنبه"), lx("دوشنبه"), lx("سه‌شنبه"), lx("چهارشنبه"), lx("پنجشنبه"), lx("جمعه")).forEachIndexed { i, t ->
                val ch = Chip(act).apply {
                    text = t; isCheckable = true; isChecked = days and (1 shl i) != 0
                    setOnCheckedChangeListener { _, v -> days = if (v) days or (1 shl i) else days and (1 shl i).inv() }
                }
                dayChips.add(ch); g.addView(ch)
            }
            addView(g)
        }
        // اولویت
        section(host, lx("اولویت و ترتیب اجرا"), Feature.ADV_FILTER, "priority") {
            addView(chips(listOf(lx("عادی"), lx("بالا"), lx("خیلی بالا")), priority) { priority = it })
            addView(u.withHelp(u.checkBox(lx("بعد از این قانون، قانون‌های بعدی بررسی نشوند"), stopAfter) { stopAfter = it }, "stop_after"))
        }
    }

    private fun timeLabel(prefix: String, min: Int): String =
        if (min < 0) "${prefix}: —" else prefix + ": " + Fa.digits(String.format(java.util.Locale.US, "%02d:%02d", min / 60, min % 60))

    private fun refreshTimes() {
        fromBtn.text = timeLabel(lx("از"), fromMin); toBtn.text = timeLabel(lx("تا"), toMin)
    }

    private fun pickTime(from: Boolean) {
        val cur = (if (from) fromMin else toMin).let { if (it < 0) (if (from) 9 * 60 else 22 * 60) else it }
        TimePickerDialog(act, { _, h, m ->
            if (from) fromMin = h * 60 + m else toMin = h * 60 + m
            if (fromMin < 0) fromMin = 0
            if (toMin < 0) toMin = 23 * 60 + 59
            refreshTimes()
        }, cur / 60, cur % 60, true).show()
    }

    /** خطاهای فرم پیشرفته (فارسی) */
    fun errors(): List<String> {
        if (!premium) return emptyList()
        val out = ArrayList<String>()
        if (bodyMode == 3) {
            val r = regex.text.toString()
            if (r.isBlank()) out += lx("عبارت منظم (Regex) را وارد کنید.")
            else RuleMatcher.regexError(r)?.let { out += lx("Regex نامعتبر است: {0}", it) }
        }
        if ((bodyMode == 1 || bodyMode == 2) && TextNorm.splitList(terms.text.toString()).isEmpty()) out += lx("برای فیلتر «شامل»، حداقل یک کلمه بنویسید.")
        if (fromMin >= 0 != (toMin >= 0)) out += lx("برای زمان‌بندی، هم «از» و هم «تا» را مشخص کنید.")
        return out
    }

    fun hasChannels(): Boolean = premium && channelIds.any { ChannelStore.get(act, it) != null }

    /** مقدارهای فرم را روی قانون می‌گذارد */
    fun apply(r: Rule): Rule {
        if (!premium) return r.copy(
            channelIds = base.channelIds, src = base.src, bodyMode = base.bodyMode, terms = base.terms, regex = base.regex,
            exclude = base.exclude, minLen = base.minLen, fromMin = base.fromMin, toMin = base.toMin, daysMask = base.daysMask,
            requireExtract = base.requireExtract, priority = base.priority, stopAfter = base.stopAfter,
            smsBackup = base.smsBackup, backupOfflineOnly = base.backupOfflineOnly, backupWaitMin = base.backupWaitMin,
            backupLate = base.backupLate, backupCap = base.backupCap
        )
        return r.copy(
            channelIds = channelIds.filter { ChannelStore.get(act, it) != null },
            src = src, bodyMode = bodyMode,
            terms = TextNorm.splitList(terms.text.toString()),
            regex = regex.text.toString().trim(),
            exclude = TextNorm.splitList(exclude.text.toString()),
            minLen = TextNorm.latinDigits(minLen.text.toString()).toIntOrNull()?.coerceIn(0, 2000) ?: 0,
            fromMin = fromMin, toMin = toMin, daysMask = days,
            requireExtract = requireExtract, priority = priority, stopAfter = stopAfter,
            smsBackup = smsBackup, backupOfflineOnly = offlineOnly, backupWaitMin = waitMin, backupLate = late, backupCap = cap
        )
    }

    fun snapshot(): String = if (!premium) "" else listOf(
        channelIds.sorted(), src, bodyMode, terms.text, regex.text, exclude.text, minLen.text, fromMin, toMin, days, requireExtract, priority, stopAfter, smsBackup, offlineOnly, waitMin, late, cap
    ).joinToString("\u0002")
}
