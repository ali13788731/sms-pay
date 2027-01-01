package ir.smsforward

import android.content.Intent

/** پیام شروع برنامه: وقتی حالت پیشرفته خاموش است توضیح می‌دهد چه چیزهایی اضافه می‌شود. */
object AdvancedIntro {
    private var shownThisLaunch = false

    fun maybeShow(a: BaseActivity) {
        val p = Prefs(a)
        if (shownThisLaunch || p.advancedMode || p.advancedIntroOff || !p.onboarded) return
        shownThisLaunch = true
        AppDialog(a)
            .icon(R.drawable.ic_tools)
            .title(lx("حالت پیشرفته فعال نیست"))
            .message(
                lx(
                    "الان در «حالت ساده» هستید؛ برای شروع کار همین کافی است:\n• انتخاب فرستنده (همه یا فرستنده‌های مشخص)\n• انتخاب شماره‌ی مقصد\n• قالب پیام و ارسال آزمایشی\n• روشن/خاموش‌کردن ارسال خودکار\n\nبا روشن‌کردن «حالت پیشرفته» اضافه می‌شود:\n• انتخاب سیم‌کارت دریافت و ارسال\n• ارسال به تلگرام، بله، ایتا، روبیکا، ایمیل و وب‌هوک\n• فیلتر متن، زمان‌بندی و اولویت قانون\n• متغیرهای هوشمند قالب (کد تأیید، مبلغ، مانده…)\n• تب «ابزارها»: داشبورد آمار، مدیریت مالی، پایش سلامت، پشتیبان‌گیری و قفل برنامه\n\nبعضی از این امکانات ویژه‌ی اشتراک‌اند و با تاج مشخص شده‌اند. هر وقت خواستید، از نوار پایین صفحه بین «ساده» و «پیشرفته» جابه‌جا شوید."
                )
            )
            .positive(lx("روشن‌کردن حالت پیشرفته")) { setAdvanced(a, true) }
            .neutral(lx("ادامه با حالت ساده")) {}
            .negative(lx("دیگر نشان نده")) { p.advancedIntroOff = true }
            .show()
    }

    /** تغییر حالت از هر جای برنامه؛ صفحه‌ی فعلی همان لحظه با گزینه‌های تازه ساخته می‌شود. */
    fun setAdvanced(a: BaseActivity, on: Boolean) {
        val p = Prefs(a)
        if (p.advancedMode == on) return
        p.advancedMode = on
        if (!on && a is ToolsActivity) {
            // تب «ابزارها» فقط در حالت پیشرفته هست
            a.startActivity(Intent(a, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
            a.finish()
        } else a.recreate()
    }
}
