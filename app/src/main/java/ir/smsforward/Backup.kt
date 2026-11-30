package ir.smsforward

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * پشتیبان‌گیری: قانون‌ها، کانال‌ها و تنظیمات پیشرفته در یک فایل JSON.
 * اختیاری: رمزنگاری کل فایل با رمز کاربر (AES-256-GCM) و گذاشتن توکن‌ها داخل فایل. رمز پین کنترل از راه دور هیچ‌وقت خارج نمی‌شود.
 */
object Backup {
    class ImportResult(val rules: Int, val channels: Int, val error: String?)

    fun export(c: Context, withSecrets: Boolean, pass: String): String {
        val p = Prefs(c)
        val a = Adv(c)
        val root = JSONObject()
            .put("app", "ir.smsforward")
            .put("version", 1)
            .put("secrets", withSecrets)
        val rules = JSONArray()
        p.rules().forEach { rules.put(it.toJson()) }
        root.put("rules", rules)
        val chs = JSONArray()
        ChannelStore.all(c).forEach { chs.put(ChannelStore.toPlainJson(it, withSecrets)) }
        root.put("channels", chs)
        root.put(
            "adv", JSONObject()
                .put("skipPromo", a.skipPromo).put("flagSuspicious", a.flagSuspicious).put("rateLimit", a.rateLimit)
                .put("finance", a.financeOn).put("silenceHours", a.silenceHours).put("simAlert", a.simAlert)
                .put("health", a.healthOn).put("remoteNumbers", a.remoteNumbers)
        )
        val text = root.toString(2)
        return if (pass.isNotEmpty()) PassCrypto.encrypt(text, pass) else text
    }

    fun import(c: Context, raw: String, pass: String): ImportResult {
        var text = raw.trim()
        if (PassCrypto.isEncrypted(text)) {
            if (pass.isEmpty()) return ImportResult(0, 0, lx("این فایل رمزنگاری شده؛ رمز را وارد کنید."))
            text = PassCrypto.decrypt(text, pass) ?: return ImportResult(0, 0, lx("رمز اشتباه است یا فایل خراب است."))
        }
        return try {
            val o = JSONObject(text)
            if (o.optString("app") != "ir.smsforward") return ImportResult(0, 0, lx("این فایل پشتیبان این برنامه نیست."))
            val rules = o.optJSONArray("rules") ?: JSONArray()
            val list = (0 until rules.length()).map { Rule.fromJson(rules.getJSONObject(it)) }
            val chs = o.optJSONArray("channels") ?: JSONArray()
            val channels = (0 until chs.length()).mapNotNull { ChannelStore.fromPlainJson(chs.getJSONObject(it)) }
            // کانال‌هایی که فایل توکنشان را نداشت اما همین گوشی دارد، توکن قبلی را نگه می‌دارند
            val old = ChannelStore.all(c).associateBy { it.id }
            val merged = channels.map { n ->
                val prev = old[n.id]
                if (prev != null && n.token.isBlank() && n.secret.isBlank() && n.cipher.isBlank())
                    n.copy(token = prev.token, secret = prev.secret, cipher = prev.cipher) else n
            }
            // بدون اشتراک قانون‌های وارد‌شده هم با همان قیدها اجرا می‌شوند (Premium.runnable)
            if (!Prefs(c).saveRules(list)) return ImportResult(0, 0, lx("ذخیره‌ی قانون‌ها انجام نشد."))
            ChannelStore.replaceAll(c, merged)
            o.optJSONObject("adv")?.let {
                val a = Adv(c)
                a.skipPromo = it.optBoolean("skipPromo", a.skipPromo)
                a.flagSuspicious = it.optBoolean("flagSuspicious", a.flagSuspicious)
                a.rateLimit = it.optInt("rateLimit", a.rateLimit)
                a.financeOn = it.optBoolean("finance", a.financeOn)
                a.silenceHours = it.optInt("silenceHours", a.silenceHours)
                a.simAlert = it.optBoolean("simAlert", a.simAlert)
                a.healthOn = it.optBoolean("health", a.healthOn)
                a.remoteNumbers = it.optString("remoteNumbers", a.remoteNumbers)
            }
            Premium.reconcile(c)
            ImportResult(list.size, merged.size, null)
        } catch (e: Exception) {
            ImportResult(0, 0, lx("فایل خراب است: ") + (e.message ?: ""))
        }
    }
}
