package ir.smsforward

import android.content.Context

/** جدول کامل «رایگان یا ویژه؟» برای همه‌ی امکانات برنامه؛ یک منبع برای صفحه‌ی درباره و صفحه‌ی بررسی اشتراک. */
object Compare {
    class Row(val title: String, val free: String, val prem: String, val crown: Boolean = true)

    fun rows(c: Context): List<Row> {
        fun s(id: Int) = c.getString(id)
        val no = lx("ندارد")
        val yes = lx("دارد")
        return listOf(
            Row(lx("سقف پیام روزانه"), Fa.num(FreeTier.DAILY_LIMIT) + lx(" پیام"), lx("نامحدود")),
            Row(s(R.string.about_cmp_rules_t), s(R.string.about_cmp_rules_free), s(R.string.about_cmp_rules_prem)),
            Row(s(R.string.about_cmp_simrecv_t), s(R.string.about_cmp_simrecv_free), s(R.string.about_cmp_simrecv_prem)),
            Row(s(R.string.about_cmp_senders_t), s(R.string.about_cmp_senders_free), s(R.string.about_cmp_senders_prem)),
            Row(s(R.string.about_cmp_targets_t), s(R.string.about_cmp_targets_free), s(R.string.about_cmp_targets_prem)),
            Row(s(R.string.about_cmp_template_t), s(R.string.about_cmp_template_free), s(R.string.about_cmp_template_prem)),
            Row(s(R.string.about_cmp_simsend_t), s(R.string.about_cmp_simsend_free), s(R.string.about_cmp_simsend_prem)),
            Row(s(R.string.about_cmp_name_t), s(R.string.about_cmp_name_free), s(R.string.about_cmp_name_prem)),
            Row(s(R.string.about_cmp_toggle_t), s(R.string.about_cmp_toggle_free), s(R.string.about_cmp_toggle_prem)),
            Row(s(R.string.about_cmp_edit_t), s(R.string.about_cmp_edit_free), s(R.string.about_cmp_edit_prem)),
            Row(s(R.string.about_cmp_log_t), s(R.string.about_cmp_log_free), s(R.string.about_cmp_log_prem)),
            Row(lx("تلگرام، بله، ایتا، روبیکا"), no, yes),
            Row(lx("وب‌هوک، ایمیل، ntfy"), no, yes),
            Row(lx("صف تلاش مجدد و اعلان خطا"), no, yes),
            Row(lx("فیلتر متن و Regex"), no, yes),
            Row(lx("زمان‌بندی و اولویت قانون"), no, yes),
            Row(lx("استخراج کد تأیید و مبلغ"), no, yes),
            Row(lx("حذف تبلیغ و هشدار فیشینگ"), no, yes),
            Row(lx("اعلان برنامه‌ها به‌عنوان منبع"), no, yes),
            Row(lx("کنترل از راه دور با پیامک"), no, yes),
            Row(lx("مدیریت مالی از پیامک بانک"), no, yes),
            Row(lx("داشبورد آمار"), no, yes),
            Row(lx("پایش سلامت و هشدار تعویض سیم"), no, yes),
            Row(lx("قفل برنامه"), no, yes),
            Row(lx("پشتیبان‌گیری و بازیابی"), no, yes),
            Row(lx("ویجت و کاشی تنظیمات سریع"), no, yes),
            Row(lx("آموزش‌های قدم‌به‌قدم"), yes, yes, false)
        )
    }
}
