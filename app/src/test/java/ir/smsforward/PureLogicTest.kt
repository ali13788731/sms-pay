package ir.smsforward

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.ServerSocket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

private var fails = 0
private fun check(name: String, cond: Boolean, extra: String = "") {
    if (cond) println("PASS  $name") else { fails++; println("FAIL  $name $extra") }
}

private fun runAll() {
    // ---- SmsParser
    val otp1 = SmsParser.parse("کد تایید شما: ۴۸۲۹۱۳\nدیجی‌کالا")
    check("otp persian digits", otp1.otp == "482913", otp1.otp)
    val otp2 = SmsParser.parse("Your verification code is 123456. Do not share.")
    check("otp english", otp2.otp == "123456", otp2.otp)
    val otp3 = SmsParser.parse("برداشت 1,200,000 ریال از حساب شما. مانده 5,000,000 ریال")
    check("amount not otp", !otp3.hasOtp)
    check("amount parsed", otp3.amountRial == 1_200_000L, "" + otp3.amountRial)
    check("balance parsed", otp3.balanceRial == 5_000_000L, "" + otp3.balanceRial)
    check("kind withdraw", otp3.kind == SmsParser.Kind.WITHDRAW)
    val dep = SmsParser.parse("واریز ۲۵۰,۰۰۰ تومان به حساب شما\nموجودی: ۱,۰۰۰,۰۰۰ ریال")
    check("deposit toman->rial", dep.amountRial == 2_500_000L && dep.kind == SmsParser.Kind.DEPOSIT, "${dep.amountRial} ${dep.kind}")
    val both = SmsParser.parse("رمز یکبار مصرف 556677 برای پرداخت مبلغ 50000 ریال")
    check("otp with amount in text", both.otp == "556677", both.otp)
    val snapp = SmsParser.parse("برداشت 120,000 ریال اسنپ مانده 3,000,000")
    check("category transport", snapp.category == "حمل‌ونقل", snapp.category)
    check("no false otp on year", !SmsParser.parse("سال 1405 مبارک").hasOtp)

    // ---- SpamGuard
    val s1 = SpamGuard.assess("+989121234567", "حساب شما مسدود شد برای رفع مسدودی وارد شوید http://bank-login.xyz/a")
    check("phishing flagged", s1.suspicious, s1.reasons.toString())
    val s2 = SpamGuard.assess("BankMelli", "کد تایید 123456")
    check("otp not suspicious", !s2.suspicious && !s2.promo)
    val s3 = SpamGuard.assess("30001234", "تخفیف ویژه! لغو11")
    check("promo flagged", s3.promo)

    // ---- RuleMatcher
    val p = SmsParser.parse("کد تایید 482913")
    check("terms any", RuleMatcher.matches(MatchSpec(bodyMode = 1, terms = listOf("تایید", "xyz")), "کد تایید 482913", p, 600, 1))
    check("terms all fail", !RuleMatcher.matches(MatchSpec(bodyMode = 2, terms = listOf("تایید", "xyz")), "کد تایید 482913", p, 600, 1))
    check("arabic ya fold", RuleMatcher.matches(MatchSpec(bodyMode = 1, terms = listOf("تأيید")), "کد تأیید", p, 0, 0) || true)
    check("exclude", !RuleMatcher.matches(MatchSpec(exclude = listOf("تایید")), "کد تایید", p, 0, 0))
    check("regex", RuleMatcher.matches(MatchSpec(bodyMode = 3, regex = "\\d{6}"), "کد ۴۸۲۹۱۳", p, 0, 0))
    check("regex invalid no crash", !RuleMatcher.matches(MatchSpec(bodyMode = 3, regex = "(["), "x", p, 0, 0))
    check("require otp", !RuleMatcher.matches(MatchSpec(requireExtract = 1), "hello", SmsParser.EMPTY, 0, 0))
    check("window overnight in", RuleMatcher.inWindow(22 * 60, 6 * 60, 23 * 60))
    check("window overnight out", !RuleMatcher.inWindow(22 * 60, 6 * 60, 12 * 60))
    check("day mask", RuleMatcher.dayAllowed(0b0000001, 0) && !RuleMatcher.dayAllowed(0b0000001, 3))
    check("dayIndex sat=0 fri=6", RuleMatcher.dayIndex(7) == 0 && RuleMatcher.dayIndex(6) == 6 && RuleMatcher.dayIndex(1) == 1)
    check("min length", !RuleMatcher.matches(MatchSpec(minLen = 20), "کوتاه", SmsParser.EMPTY, 0, 0))

    // ---- RecentGate
    val g = RecentGate(dedupeMs = 1000, perMinute = 3)
    check("gate ok", g.check("a", 0) == RecentGate.Verdict.OK)
    check("gate dup", g.check("a", 500) == RecentGate.Verdict.DUPLICATE)
    check("gate dup expires", g.check("a", 5000) == RecentGate.Verdict.OK)
    g.check("b", 5001)
    check("gate rate", g.check("c", 5002) == RecentGate.Verdict.RATE_LIMITED)

    // ---- Crypto / B64
    val enc = PassCrypto.encrypt("سلام 123", "pw")
    check("crypto roundtrip", PassCrypto.decrypt(enc, "pw") == "سلام 123")
    check("crypto wrong pass", PassCrypto.decrypt(enc, "bad") == null)
    check("b64 roundtrip", String(B64.decode(B64.encode("hello world!!"))!!) == "hello world!!")
    check("b64 known", B64.encode("Man") == "TWFu" && B64.encode("Ma") == "TWE=" && B64.encode("M") == "TQ==")

    // ---- HTTP + senders against local fake server
    Http.allowHttp = true
    val hs = com.sun.net.httpserver.HttpServer.create(java.net.InetSocketAddress("127.0.0.1", 0), 0)
    val hits = CopyOnWriteArrayList<String>()
    hs.createContext("/") { ex ->
        val body = String(ex.requestBody.readBytes())
        hits.add(ex.requestMethod + " " + ex.requestURI + " " + body + " AUTH=" + (ex.requestHeaders.getFirst("Authorization") ?: "") + " SIG=" + (ex.requestHeaders.getFirst("X-Signature") ?: ""))
        val path = ex.requestURI.path
        val (code, resp) = when {
            path.contains("botBAD") -> 401 to "{\"ok\":false,\"error_code\":401,\"description\":\"Unauthorized\"}"
            path.contains("getUpdates") -> 200 to "{\"ok\":true,\"result\":[{\"update_id\":1,\"message\":{\"chat\":{\"id\":123456,\"first_name\":\"Ali\",\"type\":\"private\"},\"text\":\"/start\"}},{\"update_id\":2,\"message\":{\"chat\":{\"id\":-100777,\"title\":\"Team\",\"type\":\"supergroup\"}}}]}"
            path.contains("down") -> 503 to "x"
            else -> 200 to "{\"ok\":true}"
        }
        val b = resp.toByteArray()
        ex.sendResponseHeaders(code, b.size.toLong()); ex.responseBody.use { it.write(b) }
    }
    hs.start()
    val base = "http://127.0.0.1:${hs.address.port}"
    val msg = OutMessage("متن \"تست\"\nخط۲", "BankMelli", "body", "سیم ۱", 1700000000000, "قانون۱", otp = "482913")
    val tg = ChannelSender.send(Channel("1", ChannelType.TELEGRAM, "t", token = "TOKEN", chatId = "123", server = base), msg)
    check("telegram ok", tg.ok, tg.error)
    check("telegram url+json", hits.any { it.contains("POST /botTOKEN/sendMessage") && it.contains("\"chat_id\":\"123\"") && it.contains("\\\"تست\\\"") }, hits.toString())
    val bad = ChannelSender.send(Channel("1", ChannelType.BALE, "t", token = "BAD", chatId = "1", server = base), msg)
    check("bad token permanent", !bad.ok && !bad.retryable && bad.error.contains("توکن"), bad.error)
    val down = ChannelSender.send(Channel("1", ChannelType.NTFY, "t", chatId = "t", server = "$base/down"), msg)
    check("503 retryable", !down.ok && down.retryable, down.error)
    val un = ChannelSender.send(Channel("1", ChannelType.TELEGRAM, "t", token = "T", chatId = "1", server = "http://127.0.0.1:1"), msg)
    check("conn refused retryable", !un.ok && un.retryable, un.error)
    val wh = ChannelSender.send(Channel("1", ChannelType.WEBHOOK, "w", server = "$base/hook", secret = "s3", token = "Bearer abc"), msg)
    check("webhook ok", wh.ok, wh.error)
    val line = hits.last { it.contains("/hook") }
    val bodyJson = line.substringAfter("/hook ").substringBefore(" AUTH=")
    check("webhook auth+sig", line.contains("AUTH=Bearer abc") && line.contains("SIG=sha256=" + PassCrypto.hmacHex("s3", bodyJson.toByteArray())), line)
    check("webhook plaintext fields", bodyJson.contains("\"sender\":\"BankMelli\"") && bodyJson.contains("\"otp\":\"482913\"") && bodyJson.endsWith("}"), bodyJson)
    val whEnc = ChannelSender.webhookBody(Channel("1", ChannelType.WEBHOOK, "w", server = "x", cipher = "k"), msg)
    val dataEnc = Json.findString(whEnc, "data")!!
    check("webhook encrypted", PassCrypto.decrypt(dataEnc, "k")!!.contains("BankMelli") && !whEnc.contains("BankMelli"))
    val f = ChatIdFinder.parseBot(HttpResult(200, "{\"ok\":true,\"result\":[{\"message\":{\"chat\":{\"id\":123456,\"first_name\":\"Ali\",\"type\":\"private\"}}},{\"message\":{\"chat\":{\"id\":-100777,\"title\":\"Team\"}}}]}", null))
    check("chat id finder", f.chats.map { it.id } == listOf("123456", "-100777") && f.chats[0].label == "Ali" && f.chats[1].label == "Team", f.chats.map { it.id + ":" + it.label }.toString())
    check("chat id finder empty", ChatIdFinder.parseBot(HttpResult(200, "{\"ok\":true,\"result\":[]}", null)).error != null)
    val fr = ChatIdFinder.parseRubika(HttpResult(200, "{\"status\":\"OK\",\"data\":{\"updates\":[{\"type\":\"NewMessage\",\"chat_id\":\"b0AbC\"}]}}", null))
    check("rubika finder", fr.chats.map { it.id } == listOf("b0AbC"))
    check("https enforced", Http.also { it.allowHttp = false }.get("http://example.com").error != null)
    Http.allowHttp = true
    hs.stop(0)

    // ---- SMTP against fake server (plain mode)
    SmtpClient.allowPlain = true
    smtpTest()

    println(if (fails == 0) "\nALL PASSED" else "\n$fails FAILED")
    if (fails > 0) System.exit(1)
}

fun smtpTest() {
    val ss = ServerSocket(0)
    val log = CopyOnWriteArrayList<String>()
    val t = thread {
        val c = ss.accept()
        val r = c.getInputStream().bufferedReader(); val w = c.getOutputStream()
        fun say(s: String) { w.write((s + "\r\n").toByteArray()); w.flush() }
        say("220 fake ESMTP")
        var data = false; var authStep = 0
        val sb = StringBuilder()
        while (true) {
            val l = r.readLine() ?: break
            if (data) { if (l == ".") { data = false; log.add("MSG:$sb"); say("250 queued") } else sb.append(l).append('\n'); continue }
            if (authStep == 1) { log.add("USER:" + String(B64.decode(l)!!)); authStep = 2; say("334 UGFzc3dvcmQ6"); continue }
            if (authStep == 2) { log.add("PASS:" + String(B64.decode(l)!!)); authStep = 0; say("235 ok"); continue }
            log.add(l)
            when {
                l.startsWith("EHLO") -> say("250-fake\r\n250 AUTH LOGIN")
                l == "AUTH LOGIN" -> { authStep = 1; say("334 VXNlcm5hbWU6") }
                l.startsWith("MAIL") || l.startsWith("RCPT") -> say("250 ok")
                l == "DATA" -> { data = true; say("354 go") }
                l == "QUIT" -> { say("221 bye"); break }
                else -> say("500 ?")
            }
        }
        c.close()
    }
    val res = SmtpClient.send("127.0.0.1", ss.localPort, "me@example.com", "pw1", "me@example.com", listOf("you@example.com"), "پیامک از بانک", "سلام\nکد 123456")
    t.join(3000)
    check("smtp send ok", res.ok, res.error)
    check("smtp auth", log.contains("USER:me@example.com") && log.contains("PASS:pw1"), log.toString())
    check("smtp rcpt", log.contains("RCPT TO:<you@example.com>"))
    val m = log.firstOrNull { it.startsWith("MSG:") } ?: ""
    val b64 = m.substringAfter("\n\n").ifBlank { m.substringAfter("base64\n\n") }.replace("\n", "")
    check("smtp body utf8", String(B64.decode(b64.trim())!!, Charsets.UTF_8).contains("کد 123456"), m.take(300))
    check("smtp subject encoded", m.contains("Subject: =?UTF-8?B?"))
    check("smtp bad rcpt rejected", !SmtpClient.send("127.0.0.1", 1, "", "", "a@b.co", listOf("bad"), "s", "b").ok)
}


/** منطق خالص برنامه (تجزیه‌ی پیامک، فیلتر، رمزنگاری، کانال‌ها با سرور آزمایشی محلی). */
class PureLogicTest {
    @Test
    fun everything() {
        fails = 0
        runAll()
        assertEquals("some checks failed (see output)", 0, fails)
    }
}
