package ir.smsforward

import android.app.KeyguardManager
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** مرکز ابزارها: همه‌ی امکانات پیشرفته (بیشترشان ویژه‌ی اشتراک) در یک صفحه. */
class ToolsActivity : PageActivity() {
    override val pageTitle: String get() = lx("ابزارها و امکانات پیشرفته")

    private var pendingExport = ""
    private val exportLauncher = registerForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) try {
            contentResolver.openOutputStream(uri)?.use { it.write(pendingExport.toByteArray()) }
            snack(lx("پشتیبان ذخیره شد."))
        } catch (e: Exception) {
            snack(lx("ذخیره‌ی فایل انجام نشد."))
        }
        pendingExport = ""
    }
    private val importLauncher = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            val text = contentResolver.openInputStream(uri)?.use { String(it.readBytes()) }.orEmpty()
            askPass(lx("رمز فایل (اگر رمز ندارد خالی بگذارید)")) { pass ->
                val r = Backup.import(this, text, pass)
                snack(r.error ?: lx("وارد شد: {0} قانون و {1} کانال", Fa.num(r.rules), Fa.num(r.channels)))
                rebuild()
            }
        } catch (e: Exception) {
            snack(lx("خواندن فایل انجام نشد."))
        }
    }

    private fun askPass(title: String, done: (String) -> Unit) {
        val et = ui.input(lx("رمز"), secret = true)
        MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_App_Dialog)
            .setTitle(title).setView(et)
            .setPositiveButton(lx("تأیید")) { _, _ -> done(et.text.toString()) }
            .setNegativeButton(lx("انصراف"), null).show()
    }

    private fun nav(col: LinearLayout, icon: String, title: String, sub: String, locked: Boolean, f: Feature?, go: () -> Unit) {
        val u = ui
        col.addView(u.card {
            val r = u.row()
            r.addView(u.text(icon, 24f).apply { layoutParams = LinearLayout.LayoutParams(u.dp(40), android.view.ViewGroup.LayoutParams.WRAP_CONTENT) })
            r.addView(u.weight(u.column().apply {
                addView(u.text(title, 15f, true)); addView(u.hint(sub))
            }))
            if (f != null) r.addView(u.crown(20))
            addView(r)
        }.apply { setOnClickListener { if (locked && f != null) showPremium(f) else go() } })
    }

    override fun build(col: LinearLayout) {
        val u = ui
        val prem = premium()
        val a = Adv(this)
        val lock = !prem

        col.addView(u.text(lx("اتصال و ارسال"), 16f, true, R.color.brand))
        nav(col, "📡", lx("کانال‌ها"), lx("تلگرام، بله، ایتا، روبیکا، وب‌هوک، ایمیل، ntfy"), lock, Feature.CHANNELS) { openPage(ChannelsActivity::class.java) }
        nav(col, "📖", lx("آموزش‌ها"), lx("اتصال قدم‌به‌قدم هر بخش"), false, null) { openPage(GuideActivity::class.java) }
        nav(col, "📊", lx("داشبورد آمار"), lx("نمودار ارسال‌ها و وضعیت صف"), lock, Feature.TOOLS) { openPage(DashboardActivity::class.java) }
        nav(col, "💰", lx("مدیریت مالی"), lx("گزارش واریز و برداشت از پیامک بانک"), lock, Feature.TOOLS) { openPage(FinanceActivity::class.java) }

        col.addView(u.text(lx("فیلتر هوشمند"), 16f, true, R.color.brand).apply { setPadding(0, u.dp(12), 0, 0) })
        col.addView(u.card {
            addView(u.switch(lx("پیامک‌های تبلیغاتی منتقل نشوند"), a.skipPromo && !lock, crown = true) { if (lock) { showPremium(Feature.SMART); rebuild() } else a.skipPromo = it })
            addView(u.switch(lx("هشدار روی پیامک‌های مشکوک (فیشینگ)"), a.flagSuspicious && !lock, crown = true) { if (lock) { showPremium(Feature.SMART); rebuild() } else a.flagSuspicious = it })
            addView(u.divider())
            addView(u.hint(lx("سقف تعداد پیام در دقیقه (۰ = بدون سقف): ") + Fa.num(a.rateLimit)))
            addView(u.button(lx("تغییر سقف"), false) {
                if (lock) return@button showPremium(Feature.SMART)
                val et = ui.input(lx("عدد"), a.rateLimit.toString(), number = true)
                MaterialAlertDialogBuilder(this@ToolsActivity, R.style.ThemeOverlay_App_Dialog)
                    .setTitle(lx("سقف پیام در دقیقه")).setView(et)
                    .setPositiveButton(lx("ذخیره")) { _, _ -> a.rateLimit = TextNorm.latinDigits(et.text.toString()).toIntOrNull() ?: 30; rebuild() }
                    .setNegativeButton(lx("انصراف"), null).show()
            })
        })

        col.addView(u.text(lx("منبع و کنترل"), 16f, true, R.color.brand))
        col.addView(u.card {
            addView(u.crownTitle(lx("📲 اعلان برنامه‌ها")))
            addView(u.hint(lx("اعلان برنامه‌ی بانک و مشابه هم مثل پیامک منتقل شود.")))
            addView(u.switch(lx("فعال"), a.notifOn && !lock, crown = true) {
                if (lock) { showPremium(Feature.NOTIF_SRC); rebuild() } else a.notifOn = it
            })
            addView(u.button(if (AppNotificationService.isEnabled(this@ToolsActivity)) lx("✅ دسترسی داده شده؛ تغییر برنامه‌ها") else lx("دادن دسترسی به اعلان‌ها"), false) {
                if (lock) return@button showPremium(Feature.NOTIF_SRC)
                if (!AppNotificationService.isEnabled(this@ToolsActivity)) {
                    try { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) } catch (e: Exception) { snack(lx("باز نشد")) }
                } else pickApps()
            })
            addView(u.hint(lx("برنامه‌های انتخاب‌شده: ") + Fa.num(a.notifApps.size)))
            addView(u.button(lx("📖 آموزش"), false) { Guides.open(this@ToolsActivity, "notif") })
        })
        col.addView(u.card {
            addView(u.crownTitle(lx("📟 کنترل از راه دور با پیامک")))
            addView(u.hint(lx("نمونه: #1234 STATUS . فقط از شماره‌های مجاز و با رمز.")))
            addView(u.switch(lx("فعال"), a.remoteOn && !lock, crown = true) {
                if (lock) { showPremium(Feature.TOOLS); rebuild() } else a.remoteOn = it
            })
            addView(u.button(if (RemoteControl.hasPin(this@ToolsActivity)) lx("تغییر رمز") else lx("تعیین رمز (۴ تا ۸ رقم)"), false) {
                if (lock) return@button showPremium(Feature.TOOLS)
                val et = ui.input(lx("رمز عددی"), number = true, secret = true)
                MaterialAlertDialogBuilder(this@ToolsActivity, R.style.ThemeOverlay_App_Dialog)
                    .setTitle(lx("رمز کنترل از راه دور")).setView(et)
                    .setPositiveButton(lx("ذخیره")) { _, _ ->
                        if (RemoteControl.setPin(this@ToolsActivity, TextNorm.latinDigits(et.text.toString()))) snack(lx("رمز ذخیره شد.")) else snack(lx("رمز باید ۴ تا ۸ رقم باشد."))
                    }.setNegativeButton(lx("انصراف"), null).show()
            })
            addView(u.hint(lx("شماره‌های مجاز: ") + a.remoteNumbers.ifBlank { lx("هیچ") }))
            addView(u.button(lx("ویرایش شماره‌های مجاز"), false) {
                if (lock) return@button showPremium(Feature.TOOLS)
                val et = ui.input(lx("مثلاً 0912..., 0935..."), a.remoteNumbers, ltr = true)
                MaterialAlertDialogBuilder(this@ToolsActivity, R.style.ThemeOverlay_App_Dialog)
                    .setTitle(lx("شماره‌های مجاز (با ویرگول)")).setView(et)
                    .setPositiveButton(lx("ذخیره")) { _, _ -> a.remoteNumbers = et.text.toString().trim(); rebuild() }
                    .setNegativeButton(lx("انصراف"), null).show()
            })
            addView(u.button(lx("📖 آموزش"), false) { Guides.open(this@ToolsActivity, "remote") })
        })

        col.addView(u.text(lx("پایداری"), 16f, true, R.color.brand))
        col.addView(u.card {
            addView(u.switch(lx("پایش سلامت (دسترسی‌ها، سیم‌کارت، صف)"), a.healthOn && !lock, crown = true) {
                if (lock) { showPremium(Feature.TOOLS); rebuild() } else { a.healthOn = it; if (it) HealthJobService.schedule(this@ToolsActivity) }
            })
            addView(u.switch(lx("هشدار تعویض سیم‌کارت"), a.simAlert && !lock, crown = true) {
                if (lock) { showPremium(Feature.TOOLS); rebuild() } else a.simAlert = it
            })
            addView(u.hint(lx("هشدار سکوت: اگر این‌قدر ساعت پیامکی نرسید (۰ = خاموش): ") + Fa.num(a.silenceHours)))
            addView(u.button(lx("تغییر ساعت سکوت"), false) {
                if (lock) return@button showPremium(Feature.TOOLS)
                val et = ui.input(lx("ساعت"), a.silenceHours.toString(), number = true)
                MaterialAlertDialogBuilder(this@ToolsActivity, R.style.ThemeOverlay_App_Dialog)
                    .setTitle(lx("هشدار سکوت (ساعت)")).setView(et)
                    .setPositiveButton(lx("ذخیره")) { _, _ -> a.silenceHours = TextNorm.latinDigits(et.text.toString()).toIntOrNull() ?: 0; rebuild() }
                    .setNegativeButton(lx("انصراف"), null).show()
            })
            val ignoring = (getSystemService(PowerManager::class.java))?.isIgnoringBatteryOptimizations(packageName) == true
            addView(u.divider())
            addView(u.text(if (ignoring) lx("🔋 بهینه‌سازی باتری برای برنامه خاموش است ✅") else lx("🔋 بهینه‌سازی باتری روشن است؛ ممکن است پیامک‌ها دیر برسند"), 13f, true,
                if (ignoring) R.color.success else R.color.on_warn_container))
            if (!ignoring) addView(u.button(lx("رفع مشکل باتری"), false) {
                try {
                    startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${packageName}")))
                } catch (e: Exception) {
                    try { startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) } catch (e2: Exception) { snack(lx("باز نشد")) }
                }
            })
            addView(u.button(lx("📖 راهنمای شروع خودکار (به‌تفکیک برند گوشی)"), false) { Guides.open(this@ToolsActivity, "battery") })
        })

        col.addView(u.text(lx("امنیت و داده"), 16f, true, R.color.brand))
        col.addView(u.card {
            val secure = getSystemService(KeyguardManager::class.java)?.isDeviceSecure == true
            addView(u.switch(lx("قفل برنامه با قفل صفحه‌ی گوشی"), a.appLock && !lock && secure, crown = true) {
                if (lock) { showPremium(Feature.TOOLS); rebuild() }
                else if (!secure) { snack(lx("اول در تنظیمات گوشی قفل صفحه (پین/الگو/اثرانگشت) بگذارید.")); rebuild() }
                else a.appLock = it
            })
            addView(u.divider())
            addView(u.button(lx("📤 پشتیبان‌گیری (خروجی فایل)"), false) {
                if (lock) return@button showPremium(Feature.TOOLS)
                askPass(lx("رمز فایل (اختیاری؛ خالی = بدون رمز)")) { pass ->
                    MaterialAlertDialogBuilder(this@ToolsActivity, R.style.ThemeOverlay_App_Dialog)
                        .setTitle(lx("توکن‌ها هم در فایل باشند؟"))
                        .setMessage(lx("اگر بله، فایل را با رمز نگه دارید. اگر نه، بعد از بازیابی باید توکن‌ها را دوباره وارد کنید."))
                        .setPositiveButton(if (pass.isEmpty()) lx("بله (بدون رمز؛ خطرناک)") else lx("بله")) { _, _ -> doExport(true, pass) }
                        .setNegativeButton(lx("نه")) { _, _ -> doExport(false, pass) }.show()
                }
            })
            addView(u.button(lx("📥 بازیابی از فایل"), false) {
                if (lock) return@button showPremium(Feature.TOOLS)
                importLauncher.launch(arrayOf("application/json", "text/plain", "application/octet-stream"))
            })
            addView(u.button(lx("🗑 پاک کردن صف ارسال"), false) {
                Outbox.clear(this@ToolsActivity); snack(lx("صف پاک شد.")); rebuild()
            })
        })
        col.addView(u.hint(lx("نکته‌ی حریم خصوصی: هر کانال اینترنتی یعنی متن پیامک به همان سرویس می‌رود. پیام‌های منتظر ارسال حداکثر ۲۴ ساعت رمزشده روی گوشی می‌مانند.")))
    }

    private fun doExport(secrets: Boolean, pass: String) {
        pendingExport = Backup.export(this, secrets, pass)
        exportLauncher.launch("sms-forward-backup.json")
    }

    private fun pickApps() {
        val a = Adv(this)
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = pm.queryIntentActivities(intent, 0)
            .map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != packageName }.distinctBy { it.first }.sortedBy { it.second }
        if (apps.isEmpty()) return snack(lx("فهرست برنامه‌ها خوانده نشد."))
        val sel = BooleanArray(apps.size) { apps[it].first in a.notifApps }
        MaterialAlertDialogBuilder(this, R.style.ThemeOverlay_App_Dialog)
            .setTitle(lx("اعلان کدام برنامه‌ها خوانده شود؟"))
            .setMultiChoiceItems(apps.map { it.second }.toTypedArray(), sel) { _, i, v -> sel[i] = v }
            .setPositiveButton(lx("ذخیره")) { _, _ ->
                a.notifApps = apps.indices.filter { sel[it] }.map { apps[it].first }.toSet()
                rebuild()
            }.setNegativeButton(lx("انصراف"), null).show()
    }
}
