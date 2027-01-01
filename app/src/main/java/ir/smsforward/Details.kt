package ir.smsforward

import android.app.Activity
import android.widget.TextView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import org.json.JSONObject

/** پنجره‌ی «جزئیات پیامک» برای وضعیت ارسال و گزارش ارسال */
object Details {
    fun show(a: Activity, o: JSONObject?, extra: String = "") {
        val s = StringBuilder()
        if (extra.isNotBlank()) s.append(extra).append("\n\n")
        val missing = lx("متن ذخیره نشده است (مورد قدیمی یا آزمایشی)")
        if (o == null) s.append(missing) else {
            s.append(lx("فرستنده")).append(": ").append(o.optString("from")).append('\n')
            if (o.has("time")) s.append(lx("زمان دریافت")).append(": ").append(Fa.dateTime(o.optLong("time"))).append('\n')
            if (o.optInt("slot", -1) >= 0) s.append(lx("سیم دریافت‌کننده")).append(": ").append(Fa.num(o.optInt("slot") + 1)).append('\n')
            s.append('\n').append(lx("متن پیامک دریافتی")).append(":\n").append(o.optString("body").ifEmpty { missing })
            val legs = o.optJSONArray("legs")
            for (i in 0 until (legs?.length() ?: 0)) {
                val l = legs!!.getJSONObject(i)
                s.append("\n\n──────────\n").append(if (l.optBoolean("sms")) "📱 " else "🌐 ").append(l.optString("title"))
                s.append('\n').append(lx("وضعیت")).append(": ").append(status(l.optInt("status")))
                if (l.optString("how").isNotEmpty()) s.append('\n').append(lx("روش ارسال")).append(": ").append(l.optString("how"))
                s.append('\n').append(lx("قانون")).append(": ").append(l.optString("rule"))
                if (l.optString("note").isNotEmpty()) s.append('\n').append(lx("توضیح")).append(": ").append(l.optString("note"))
                s.append('\n').append(lx("آخرین تغییر")).append(": ").append(Fa.dateTime(l.optLong("updated")))
                if (l.optString("text").isNotEmpty()) s.append('\n').append(lx("متن ارسالی")).append(":\n").append(l.optString("text"))
            }
        }
        val d = MaterialAlertDialogBuilder(a).setTitle(lx("جزئیات پیامک"))
            .setMessage(s.toString()).setPositiveButton(R.string.ok, null).show()
        d.findViewById<TextView>(android.R.id.message)?.setTextIsSelectable(true)
    }

    private fun status(s: Int) = lx(
        when (s) {
            Delivery.SENDING -> "در حال ارسال"
            Delivery.SENT -> "ارسال‌شده"
            Delivery.FAILED -> "نرفت"
            Delivery.RETRY -> "منتظر تلاش دوباره"
            Delivery.HELD -> "پیامک پشتیبان منتظر است"
            Delivery.SKIPPED -> "فرستاده نشد"
            Delivery.CANCELLED -> "لغو شد"
            else -> "در صف"
        }
    )
}
