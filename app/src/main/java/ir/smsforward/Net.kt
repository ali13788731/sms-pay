package ir.smsforward

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.net.UnknownHostException

/** نتیجه‌ی یک درخواست HTTP. [code] صفر یعنی اصلاً پاسخی نیامد. */
class HttpResult(val code: Int, val body: String, val error: String?) {
    val ok: Boolean get() = code in 200..299
}

/** HTTP ساده (بدون کتابخانه‌ی اضافه). فقط HTTPS مگر اینکه [allowHttp] صریحاً روشن شود (فقط برای تست). */
object Http {
    var allowHttp = false

    fun request(
        method: String, url: String, headers: Map<String, String> = emptyMap(),
        body: ByteArray? = null, timeoutMs: Int = 8000
    ): HttpResult {
        if (!url.startsWith("https://") && !(allowHttp && url.startsWith("http://"))) {
            return HttpResult(0, "", lx("فقط آدرس https:// پذیرفته می‌شود"))
        }
        var conn: HttpURLConnection? = null
        return try {
            conn = URL(url).openConnection() as HttpURLConnection
            conn.requestMethod = method
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.instanceFollowRedirects = false
            conn.setRequestProperty("User-Agent", "SmsForwarder/3")
            headers.forEach { (k, v) -> conn.setRequestProperty(k, v) }
            if (body != null) {
                conn.doOutput = true
                conn.setFixedLengthStreamingMode(body.size)
                conn.outputStream.use { it.write(body) }
            }
            val code = conn.responseCode
            val stream = if (code in 200..399) conn.inputStream else conn.errorStream
            HttpResult(code, stream?.let { readLimited(it) } ?: "", null)
        } catch (e: UnknownHostException) {
            HttpResult(0, "", lx("آدرس پیدا نشد (اینترنت یا فیلترشکن را بررسی کنید)"))
        } catch (e: SocketTimeoutException) {
            HttpResult(0, "", lx("پاسخی نرسید (مهلت تمام شد)"))
        } catch (e: IOException) {
            HttpResult(0, "", lx("اتصال برقرار نشد: ") + (e.message ?: e.javaClass.simpleName))
        } catch (e: Exception) {
            HttpResult(0, "", e.message ?: e.javaClass.simpleName)
        } finally {
            try {
                conn?.disconnect()
            } catch (e: Exception) {
            }
        }
    }

    fun postJson(url: String, json: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 8000): HttpResult =
        request(
            "POST", url,
            headers + mapOf("Content-Type" to "application/json; charset=utf-8", "Accept" to "application/json"),
            json.toByteArray(Charsets.UTF_8), timeoutMs
        )

    /** POST فرم (application/x-www-form-urlencoded)؛ برای سرویس‌هایی مثل ایتایار که فرم می‌خواهند */
    fun postForm(url: String, fields: Map<String, String>, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 10_000): HttpResult {
        val body = fields.entries.joinToString("&") {
            java.net.URLEncoder.encode(it.key, "UTF-8") + "=" + java.net.URLEncoder.encode(it.value, "UTF-8")
        }
        return request(
            "POST", url,
            headers + mapOf("Content-Type" to "application/x-www-form-urlencoded; charset=utf-8", "Accept" to "application/json"),
            body.toByteArray(Charsets.UTF_8), timeoutMs
        )
    }

    fun get(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 8000): HttpResult =
        request("GET", url, headers, null, timeoutMs)

    private fun readLimited(s: java.io.InputStream): String {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(4096)
        var total = 0
        while (true) {
            val n = s.read(buf)
            if (n < 0) break
            total += n
            if (total > 256 * 1024) break
            out.write(buf, 0, n)
        }
        return String(out.toByteArray(), Charsets.UTF_8)
    }
}

/** ساخت JSON دستی (بدون وابستگی به org.json تا روی JVM هم تست شود). */
object Json {
    fun str(s: String): String {
        val sb = StringBuilder(s.length + 2)
        sb.append('"')
        for (ch in s) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch < ' ') sb.append(String.format("\\u%04x", ch.code)) else sb.append(ch)
            }
        }
        return sb.append('"').toString()
    }

    fun obj(vararg pairs: Pair<String, Any?>): String =
        pairs.filter { it.second != null }.joinToString(",", "{", "}") { (k, v) ->
            str(k) + ":" + when (v) {
                is String -> str(v)
                is Number, is Boolean -> v.toString()
                else -> str(v.toString())
            }
        }

    /** مقدار رشته‌ای یک کلید ساده (فقط برای پاسخ‌های کوچک سرور؛ نه JSON کامل) */
    fun findString(json: String, key: String): String? =
        Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"").find(json)?.groupValues?.get(1)

    fun findBool(json: String, key: String): Boolean? =
        Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(true|false)").find(json)?.groupValues?.get(1)?.toBoolean()
}
