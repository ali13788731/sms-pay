package ir.smsforward

import android.app.TimePickerDialog
import android.view.View
import android.widget.CheckBox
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
class RuleAdvanced(private val act: BaseActivity, host: LinearLayout, private val base: Rule, private val premium: Boolean, private val smartTokenInsert: (String) -> Unit) {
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
    private lateinit var terms: EditText
    private lateinit var regex: EditText
    private lateinit var exclude: EditText
    private lateinit var minLen: EditText
    private lateinit var fromBtn: MaterialButton
    private lateinit var toBtn: MaterialButton
    private val dayChips = ArrayList<Chip>()

    init {
        host.removeAllViews()
        if (!premium) buildLocked(host) else buildForm(host)
    }

    private fun buildLocked(host: LinearLayout) {
        host.addView(u.card(R.color.premium_container, R.color.premium) {
            addView(u.text("👑 امکانات پیشرفته (ویژه‌ی اشتراک)", 15f, true, R.color.on_premium_container))
            addView(u.text("ارسال به تلگرام/بله/ایتا/روبیکا/ایمیل/وب‌هوک، فیلتر متن و Regex، زمان‌بندی، اولویت، منبع اعلان برنامه‌ها و استخراج کد و مبلغ.", 13f, false, R.color.on_premium_container))
            addView(u.premiumButton("مشاهده‌ی اشتراک") { act.showPremium(Feature.ADV_FILTER) })
        })
    }

    private fun section(host: LinearLayout, title: String, content: LinearLayout.() -> Unit) {
        host.addView(u.card { addView(u.text(title, 15f, true)); content() })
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

    private fun buildForm(host: LinearLayout) {
        // کانال‌ها
        section(host, "ارسال به کانال‌های اینترنتی") {
            val all = ChannelStore.all(act)
            if (all.isEmpty()) {
                addView(u.hint("هنوز کانالی ندارید."))
                addView(u.button("افزودن کانال (با آموزش)", false) { act.startActivity(android.content.Intent(act, ChannelsActivity::class.java)) })
            } else all.forEach { ch ->
                addView(CheckBox(act).apply {
                    text = (ch.name.ifBlank { ch.type.title }) + " · " + ch.type.title
                    isChecked = ch.id in channelIds
                    setOnCheckedChangeListener { _, v -> if (v) channelIds.add(ch.id) else channelIds.remove(ch.id) }
                })
            }
        }
        // منبع
        section(host, "منبع پیام") {
            addView(chips(listOf("پیامک", "اعلان برنامه‌ها"), src) { src = it })
            addView(u.hint("برای «اعلان برنامه‌ها» اول در ابزارها دسترسی بدهید و برنامه‌ها را انتخاب کنید؛ فرستنده = نام برنامه."))
        }
        // فیلتر متن
        section(host, "فیلتر متن پیام") {
            addView(chips(listOf("بدون فیلتر", "شامل یکی از", "شامل همه‌ی", "عبارت منظم"), bodyMode) { bodyMode = it })
            terms = u.input("کلمات (با ویرگول): مثلاً واریز, برداشت", base.terms.joinToString(", "))
            regex = u.input("Regex: مثلاً \\d{5,6}", base.regex, ltr = true)
            exclude = u.input("کلمات ممنوع (با ویرگول): مثلاً تخفیف, عضویت", base.exclude.joinToString(", "))
            minLen = u.input("حداقل طول پیام (۰ = بدون قید)", if (base.minLen > 0) base.minLen.toString() else "", number = true)
            addView(terms); addView(regex); addView(exclude); addView(minLen)
            addView(u.hint("فیلتر «شامل» برای حالت ۲ و ۳؛ Regex برای حالت ۴. کلمات ممنوع و حداقل طول همیشه اعمال می‌شود."))
            addView(u.text("فقط اگر پیام…", 13f, true))
            addView(chips(listOf("هر پیامی", "کد تأیید دارد", "مبلغ دارد"), requireExtract) { requireExtract = it })
        }
        // زمان‌بندی
        section(host, "زمان‌بندی") {
            val r = u.row()
            fromBtn = u.button(timeLabel("از", fromMin), false) { pickTime(true) }
            toBtn = u.button(timeLabel("تا", toMin), false) { pickTime(false) }
            r.addView(u.weight(fromBtn)); r.addView(u.weight(toBtn))
            addView(r)
            addView(u.button("همه‌ی ساعت‌ها", false) { fromMin = -1; toMin = -1; refreshTimes() })
            addView(u.text("روزهای هفته (هیچ‌کدام = همه)", 13f, true))
            val g = ChipGroup(act)
            listOf("شنبه", "یکشنبه", "دوشنبه", "سه‌شنبه", "چهارشنبه", "پنجشنبه", "جمعه").forEachIndexed { i, t ->
                val ch = Chip(act).apply {
                    text = t; isCheckable = true; isChecked = days and (1 shl i) != 0
                    setOnCheckedChangeListener { _, v -> days = if (v) days or (1 shl i) else days and (1 shl i).inv() }
                }
                dayChips.add(ch); g.addView(ch)
            }
            addView(g)
        }
        // اولویت
        section(host, "اولویت و ترتیب اجرا") {
            addView(chips(listOf("عادی", "بالا", "خیلی بالا"), priority) { priority = it })
            addView(CheckBox(act).apply {
                text = "بعد از این قانون، قانون‌های بعدی بررسی نشوند"
                isChecked = stopAfter
                setOnCheckedChangeListener { _, v -> stopAfter = v }
            })
        }
        // متغیرهای هوشمند قالب
        section(host, "متغیرهای هوشمند قالب") {
            addView(u.hint("روی هر مورد بزنید تا در قالب پیام درج شود."))
            val g = ChipGroup(act)
            listOf("{otp}" to "کد تأیید", "{amount}" to "مبلغ", "{balance}" to "مانده", "{type}" to "واریز/برداشت", "{category}" to "دسته", "{rule}" to "نام قانون")
                .forEach { (tok, label) ->
                    g.addView(Chip(act).apply { text = "$label  $tok"; setOnClickListener { smartTokenInsert(tok) } })
                }
            addView(g)
        }
    }

    private fun timeLabel(prefix: String, min: Int): String =
        if (min < 0) "$prefix: —" else prefix + ": " + Fa.digits(String.format(java.util.Locale.US, "%02d:%02d", min / 60, min % 60))

    private fun refreshTimes() {
        fromBtn.text = timeLabel("از", fromMin); toBtn.text = timeLabel("تا", toMin)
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
            if (r.isBlank()) out += "عبارت منظم (Regex) را وارد کنید."
            else RuleMatcher.regexError(r)?.let { out += "Regex نامعتبر است: $it" }
        }
        if ((bodyMode == 1 || bodyMode == 2) && TextNorm.splitList(terms.text.toString()).isEmpty()) out += "برای فیلتر «شامل»، حداقل یک کلمه بنویسید."
        if (fromMin >= 0 != (toMin >= 0)) out += "برای زمان‌بندی، هم «از» و هم «تا» را مشخص کنید."
        return out
    }

    fun hasChannels(): Boolean = premium && channelIds.any { ChannelStore.get(act, it) != null }

    /** مقدارهای فرم را روی قانون می‌گذارد */
    fun apply(r: Rule): Rule {
        if (!premium) return r.copy(
            channelIds = base.channelIds, src = base.src, bodyMode = base.bodyMode, terms = base.terms, regex = base.regex,
            exclude = base.exclude, minLen = base.minLen, fromMin = base.fromMin, toMin = base.toMin, daysMask = base.daysMask,
            requireExtract = base.requireExtract, priority = base.priority, stopAfter = base.stopAfter
        )
        return r.copy(
            channelIds = channelIds.filter { ChannelStore.get(act, it) != null },
            src = src, bodyMode = bodyMode,
            terms = TextNorm.splitList(terms.text.toString()),
            regex = regex.text.toString().trim(),
            exclude = TextNorm.splitList(exclude.text.toString()),
            minLen = TextNorm.latinDigits(minLen.text.toString()).toIntOrNull()?.coerceIn(0, 2000) ?: 0,
            fromMin = fromMin, toMin = toMin, daysMask = days,
            requireExtract = requireExtract, priority = priority, stopAfter = stopAfter
        )
    }

    fun snapshot(): String = if (!premium) "" else listOf(
        channelIds.sorted(), src, bodyMode, terms.text, regex.text, exclude.text, minLen.text, fromMin, toMin, days, requireExtract, priority, stopAfter
    ).joinToString("\u0002")
}
