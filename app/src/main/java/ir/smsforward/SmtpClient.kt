package ir.smsforward

import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * کلاینت ساده‌ی SMTP (بدون کتابخانه‌ی اضافه).
 * پورت ۴۶۵ = SSL مستقیم؛ پورت‌های دیگر = STARTTLS (اجباری وقتی نام کاربری داده شده).
 * [allowPlain] فقط برای تست است و در برنامه روشن نمی‌شود.
 */
object SmtpClient {
    var allowPlain = false

    private class Session(val sock: Socket, host: String) {
        var reader = BufferedReader(InputStreamReader(sock.getInputStream(), Charsets.UTF_8))
        var out: OutputStream = sock.getOutputStream()
        val host = host

        fun send(line: String) {
            out.write((line + "\r\n").toByteArray(Charsets.UTF_8))
            out.flush()
        }

        /** پاسخ چندخطی: «250-…» تا «250 …» */
        fun reply(): Pair<Int, String> {
            val sb = StringBuilder()
            var code = 0
            while (true) {
                val line = reader.readLine() ?: throw java.io.IOException(lx("اتصال قطع شد"))
                sb.append(line).append('\n')
                if (line.length >= 3) code = line.substring(0, 3).toIntOrNull() ?: code
                if (line.length < 4 || line[3] != '-') break
            }
            return code to sb.toString()
        }

        fun expect(vararg ok: Int): Pair<Int, String> {
            val r = reply()
            if (r.first !in ok) throw SmtpError(r.first, r.second)
            return r
        }

        fun cmd(line: String, vararg ok: Int): Pair<Int, String> {
            send(line)
            return expect(*ok)
        }
    }

    private class SmtpError(val code: Int, val text: String) : Exception(text)

    fun encodeHeader(s: String): String =
        if (s.all { it.code in 32..126 }) s else "=?UTF-8?B?" + B64.encode(s) + "?="

    fun buildMessage(from: String, to: List<String>, subject: String, body: String, host: String, now: Long = System.currentTimeMillis()): String {
        val date = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss Z", Locale.US).format(Date(now))
        val domain = from.substringAfter('@', host).ifBlank { host }
        return buildString {
            append("From: ").append(from).append("\r\n")
            append("To: ").append(to.joinToString(", ")).append("\r\n")
            append("Subject: ").append(encodeHeader(subject)).append("\r\n")
            append("Date: ").append(date).append("\r\n")
            append("Message-ID: <").append(UUID.randomUUID()).append('@').append(domain).append(">\r\n")
            append("MIME-Version: 1.0\r\n")
            append("Content-Type: text/plain; charset=UTF-8\r\n")
            append("Content-Transfer-Encoding: base64\r\n")
            append("\r\n")
            append(B64.wrap(B64.encode(body)))
            append("\r\n")
        }
    }

    fun isEmail(s: String): Boolean = Regex("^[^\\s@<>]+@[^\\s@<>]+\\.[^\\s@<>]{2,}$").matches(s.trim())

    fun send(
        host: String, port: Int, user: String, pass: String, from: String, to: List<String>,
        subject: String, body: String, timeoutMs: Int = 12_000
    ): SendResult {
        if (host.isBlank()) return SendResult.fail(lx("سرور SMTP تعیین نشده"))
        if (to.isEmpty() || to.any { !isEmail(it) }) return SendResult.fail(lx("آدرس گیرنده معتبر نیست"))
        val sender = from.ifBlank { user }
        if (!isEmail(sender)) return SendResult.fail(lx("آدرس فرستنده معتبر نیست"))
        val p = if (port > 0) port else 587
        var s: Session? = null
        return try {
            val raw = Socket()
            raw.connect(InetSocketAddress(host, p), timeoutMs)
            raw.soTimeout = timeoutMs
            var sock: Socket = raw
            if (p == 465) sock = upgrade(raw, host, p)
            val ses = Session(sock, host)
            s = ses
            ses.expect(220)
            var ehlo = ses.cmd("EHLO smsforwarder", 250)
            if (p != 465) {
                val canTls = ehlo.second.contains("STARTTLS", ignoreCase = true)
                if (canTls) {
                    ses.cmd("STARTTLS", 220)
                    val tls = upgrade(ses.sock, host, p)
                    ses.reader = BufferedReader(InputStreamReader(tls.getInputStream(), Charsets.UTF_8))
                    ses.out = tls.getOutputStream()
                    ehlo = ses.cmd("EHLO smsforwarder", 250)
                } else if (!allowPlain && user.isNotBlank()) {
                    return SendResult.fail(lx("این سرور رمزنگاری (STARTTLS) ندارد؛ برای امنیت رمز شما ارسال نشد. پورت ۴۶۵ یا ۵۸۷ را امتحان کنید."))
                }
            }
            if (user.isNotBlank()) {
                ses.cmd("AUTH LOGIN", 334)
                ses.cmd(B64.encode(user), 334)
                ses.cmd(B64.encode(pass), 235)
            }
            ses.cmd("MAIL FROM:<${sender}>", 250)
            to.forEach { ses.cmd("RCPT TO:<${it.trim()}>", 250, 251) }
            ses.cmd("DATA", 354)
            ses.out.write(buildMessage(sender, to, subject, body, host).toByteArray(Charsets.UTF_8))
            ses.out.write(".\r\n".toByteArray())
            ses.out.flush()
            ses.expect(250)
            try {
                ses.cmd("QUIT", 221)
            } catch (e: Exception) {
            }
            SendResult.OK
        } catch (e: SmtpError) {
            classify(e)
        } catch (e: java.net.SocketTimeoutException) {
            SendResult.retry(lx("پاسخی از سرور ایمیل نرسید (مهلت تمام شد)"))
        } catch (e: java.net.UnknownHostException) {
            SendResult.retry(lx("آدرس سرور ایمیل پیدا نشد (اینترنت یا آدرس سرور را بررسی کنید)"))
        } catch (e: javax.net.ssl.SSLException) {
            SendResult.fail(lx("خطای امنیتی اتصال: ") + (e.message ?: lx("گواهی سرور معتبر نیست")))
        } catch (e: java.io.IOException) {
            SendResult.retry(lx("اتصال به سرور ایمیل برقرار نشد: ") + (e.message ?: ""))
        } catch (e: Exception) {
            SendResult.fail(e.message ?: e.javaClass.simpleName)
        } finally {
            try {
                s?.sock?.close()
            } catch (e: Exception) {
            }
        }
    }

    private fun upgrade(raw: Socket, host: String, port: Int): SSLSocket {
        val f = SSLSocketFactory.getDefault() as SSLSocketFactory
        val ssl = f.createSocket(raw, host, port, true) as SSLSocket
        val params = ssl.sslParameters
        params.endpointIdentificationAlgorithm = "HTTPS" // بررسی نام سرور در گواهی
        ssl.sslParameters = params
        ssl.soTimeout = raw.soTimeout
        ssl.startHandshake()
        return ssl
    }

    private fun classify(e: SmtpError): SendResult = when {
        e.code == 535 || e.code == 534 || e.code == 530 ->
            SendResult.fail(lx("نام کاربری یا رمز اشتباه است. برای جیمیل باید «رمز برنامه» (App Password) بسازید، نه رمز اصلی حساب."))
        e.code in 400..499 -> SendResult.retry(lx("سرور ایمیل موقتاً پذیرفت نکرد ({0}): ", e.code) + e.text.trim().take(120))
        else -> SendResult.fail(lx("سرور ایمیل رد کرد ({0}): ", e.code) + e.text.trim().take(160))
    }
}
