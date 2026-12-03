package ir.smsforward

/** ارسال پیام به کانال‌های اینترنتی. بدون وابستگی به اندروید؛ خطاها فارسی و قابل فهم‌اند. */
object ChannelSender {

    const val TELEGRAM_BASE = "https://api.telegram.org"
    const val BALE_BASE = "https://tapi.bale.ai"
    const val RUBIKA_BASE = "https://botapi.rubika.ir/v3"
    const val EITAA_BASE = "https://eitaayar.ir/api"
    const val NTFY_BASE = "https://ntfy.sh"

    fun send(ch: Channel, m: OutMessage): SendResult = try {
        when (ch.type) {
            ChannelType.TELEGRAM -> botApi(ch, base(ch, TELEGRAM_BASE), m.text, lx("تلگرام"))
            ChannelType.BALE -> botApi(ch, base(ch, BALE_BASE), m.text, lx("بله"))
            ChannelType.RUBIKA -> rubika(ch, m)
            ChannelType.EITAA -> eitaa(ch, m)
            ChannelType.WEBHOOK -> webhook(ch, m)
            ChannelType.EMAIL -> email(ch, m)
            ChannelType.NTFY -> ntfy(ch, m)
        }
    } catch (e: Exception) {
        SendResult.retry(e.message ?: e.javaClass.simpleName)
    }

    private fun base(ch: Channel, def: String): String =
        ch.server.trim().trimEnd('/').ifBlank { def }

    private fun clip(s: String, max: Int = 4000) = if (s.length <= max) s else s.take(max - 1) + "…"

    /** ربات به سبک Telegram Bot API (تلگرام و بله): POST {base}/bot{token}/sendMessage */
    private fun botApi(ch: Channel, base: String, text: String, label: String): SendResult {
        if (ch.token.isBlank()) return SendResult.fail(lx("توکن ربات خالی است"))
        if (ch.chatId.isBlank()) return SendResult.fail(lx("شناسه‌ی چت خالی است"))
        val r = Http.postJson(
            "${base}/bot${ch.token.trim()}/sendMessage",
            Json.obj("chat_id" to ch.chatId.trim(), "text" to clip(text), "disable_web_page_preview" to true)
        )
        if (r.ok && Json.findBool(r.body, "ok") != false) return SendResult.OK
        return botError(r, label)
    }

    private fun botError(r: HttpResult, label: String): SendResult {
        if (r.code == 0) return SendResult.retry(r.error ?: lx("ارتباط برقرار نشد"))
        val desc = Json.findString(r.body, "description") ?: ""
        val retry = r.code == 429 || r.code >= 500
        val msg = when {
            r.code == 401 || r.code == 404 -> lx("توکن ربات {0} اشتباه است (از BotFather دوباره کپی کنید)", label)
            r.code == 403 -> lx("ربات اجازه‌ی ارسال ندارد؛ ربات را بلاک کرده‌اید یا از گروه/کانال حذف شده")
            r.code == 400 && desc.contains("chat not found", true) ->
                lx("چت پیدا نشد؛ اول در {0} به ربات پیام Start بدهید (یا ربات را به گروه/کانال اضافه و ادمین کنید) و بعد «پیدا کردن خودکار شناسه» را بزنید", label)
            r.code == 429 -> lx("{0} موقتاً ارسال را محدود کرده؛ بعداً دوباره تلاش می‌شود", label)
            else -> lx("خطای {0} ({1}): ", label, r.code) + desc.ifBlank { r.body.take(100) }
        }
        return if (retry) SendResult.retry(msg) else SendResult.fail(msg)
    }

    private fun rubika(ch: Channel, m: OutMessage): SendResult {
        if (ch.token.isBlank()) return SendResult.fail(lx("توکن ربات خالی است"))
        if (ch.chatId.isBlank()) return SendResult.fail(lx("شناسه‌ی چت (chat_id) خالی است"))
        val r = Http.postJson(
            "${base(ch, RUBIKA_BASE)}/${ch.token.trim()}/sendMessage",
            Json.obj("chat_id" to ch.chatId.trim(), "text" to clip(m.text))
        )
        if (r.ok && Json.findString(r.body, "status").let { it == null || it.equals("OK", true) }) return SendResult.OK
        if (r.code == 0) return SendResult.retry(r.error ?: lx("ارتباط برقرار نشد"))
        val msg = when {
            r.code == 401 || r.code == 403 || r.code == 404 -> lx("توکن ربات روبیکا اشتباه است یا ربات دسترسی ندارد")
            else -> lx("خطای روبیکا ({0}): ", r.code) + (Json.findString(r.body, "status_det") ?: Json.findString(r.body, "dev_message") ?: r.body.take(100))
        }
        return if (r.code == 429 || r.code >= 500) SendResult.retry(msg) else SendResult.fail(msg)
    }

    /** شناسه‌ی کانال ایتا: «@» و آدرس کامل (eitaa.com/…) حذف می‌شود؛ ایتایار نام کاربری را بدون @ می‌خواهد. */
    fun eitaaChatId(raw: String): String {
        var s = raw.trim()
        s = s.removePrefix("https://").removePrefix("http://").removePrefix("www.")
        for (p in listOf("eitaa.com/", "eitaayar.ir/")) if (s.startsWith(p, true)) s = s.substring(p.length)
        return s.substringBefore('?').trim('/').trimStart('@').trim()
    }

    private fun eitaa(ch: Channel, m: OutMessage): SendResult {
        if (ch.token.isBlank()) return SendResult.fail(lx("توکن ایتایار خالی است"))
        val chat = eitaaChatId(ch.chatId)
        if (chat.isBlank()) return SendResult.fail(lx("شناسه‌ی کانال خالی است"))
        val r = Http.postForm(
            "${base(ch, EITAA_BASE)}/${ch.token.trim()}/sendMessage",
            linkedMapOf(
                "chat_id" to chat,
                "text" to clip(m.text),
                "title" to (lx("پیامک از ") + m.sender.ifBlank { "؟" }.take(40))
            )
        )
        if (r.code == 0) return SendResult.retry(r.error ?: lx("ارتباط برقرار نشد"))
        if (r.ok && Json.findBool(r.body, "ok") != false) return SendResult.OK
        val desc = Json.findString(r.body, "description") ?: Json.findString(r.body, "message") ?: r.body.take(100)
        val hint = lx(" — توکن ایتایار، شناسه‌ی کانال (بدون @) و مدیر بودن ربات ایتایار در کانال را بررسی کنید")
        val msg = when {
            r.code == 401 || r.code == 403 -> lx("توکن ایتایار اشتباه است یا ربات در کانال ادمین نیست")
            else -> lx("خطای ایتایار ({0}): ", r.code) + desc + hint
        }
        return if (r.code == 429 || r.code >= 500) SendResult.retry(msg) else SendResult.fail(msg)
    }

    /** بدنه‌ی JSON وب‌هوک؛ اگر [cipher] داده شده، فیلدهای حساس رمز می‌شوند. */
    fun webhookBody(ch: Channel, m: OutMessage): String {
        val inner = Json.obj(
            "sender" to m.sender, "body" to m.body, "text" to m.text, "sim" to m.sim,
            "time" to m.time, "rule" to m.rule, "otp" to m.otp.ifEmpty { null },
            "amount_rial" to m.amountRial.takeIf { it > 0 }, "balance_rial" to m.balanceRial.takeIf { it > 0 },
            "kind" to m.kind.ifEmpty { null }
        )
        return if (ch.cipher.isNotBlank())
            Json.obj("app" to "sms-forwarder", "version" to 1, "encrypted" to true, "time" to m.time, "data" to PassCrypto.encrypt(inner, ch.cipher))
        else
            inner.removeSuffix("}") + ",\"app\":\"sms-forwarder\",\"version\":1,\"encrypted\":false}"
    }

    private fun webhook(ch: Channel, m: OutMessage): SendResult {
        val url = ch.server.trim()
        if (!url.startsWith("https://") && !(Http.allowHttp && url.startsWith("http://"))) return SendResult.fail(lx("آدرس وب‌هوک باید با https:// شروع شود"))
        val body = webhookBody(ch, m)
        val headers = HashMap<String, String>()
        if (ch.token.isNotBlank()) headers["Authorization"] = ch.token.trim()
        if (ch.secret.isNotBlank()) headers["X-Signature"] = "sha256=" + PassCrypto.hmacHex(ch.secret, body.toByteArray(Charsets.UTF_8))
        val r = Http.postJson(url, body, headers, 10_000)
        if (r.ok) return SendResult.OK
        if (r.code == 0) return SendResult.retry(r.error ?: lx("ارتباط برقرار نشد"))
        val msg = lx("سرور شما پاسخ {0} داد", r.code) + if (r.body.isNotBlank()) ": " + r.body.take(100) else ""
        return if (r.code == 408 || r.code == 429 || r.code >= 500) SendResult.retry(msg) else SendResult.fail(msg)
    }

    private fun ntfy(ch: Channel, m: OutMessage): SendResult {
        val topic = ch.chatId.trim()
        if (topic.isEmpty()) return SendResult.fail(lx("نام topic خالی است"))
        val headers = HashMap<String, String>()
        if (ch.token.isNotBlank()) headers["Authorization"] = "Bearer " + ch.token.trim()
        val r = Http.postJson(
            base(ch, NTFY_BASE),
            Json.obj("topic" to topic, "title" to (lx("پیامک از ") + m.sender.ifBlank { "؟" }.take(40)), "message" to clip(m.text, 3500), "priority" to 4)
                .removeSuffix("}") + ",\"tags\":[\"speech_balloon\"]}",
            headers
        )
        if (r.ok) return SendResult.OK
        if (r.code == 0) return SendResult.retry(r.error ?: lx("ارتباط برقرار نشد"))
        val msg = if (r.code == 401 || r.code == 403) lx("ntfy دسترسی نداد؛ توکن را بررسی کنید") else lx("خطای ntfy ({0}): ", r.code) + r.body.take(100)
        return if (r.code == 429 || r.code >= 500) SendResult.retry(msg) else SendResult.fail(msg)
    }

    private fun email(ch: Channel, m: OutMessage): SendResult {
        val to = TextNorm.splitList(ch.chatId)
        val subject = lx("پیامک از ") + m.sender.ifBlank { "؟" }.take(60)
        val body = buildString {
            append(m.text)
            append("\n\n—\n")
            append(lx("فرستنده: ")).append(m.sender).append(lx("\nسیم: ")).append(m.sim)
            if (m.otp.isNotEmpty()) append(lx("\nکد: ")).append(m.otp)
        }
        return SmtpClient.send(ch.server.trim(), ch.port, ch.user.trim(), ch.token, ch.from.trim(), to, subject, body)
    }

    /** پیام تست برای دکمه‌ی «تست اتصال» */
    fun testMessage(): OutMessage = OutMessage(
        text = lx("✅ تست موفق بود. از این به بعد پیامک‌ها به همین‌جا هم می‌رسند."),
        sender = lx("انتقال پیامک"), body = lx("پیام آزمایشی"), sim = "—", time = System.currentTimeMillis(), rule = lx("تست")
    )
}

/** پیدا کردن خودکار شناسه‌ی چت: کاربر به ربات Start می‌زند و برنامه آخرین چت‌ها را می‌خواند. */
object ChatIdFinder {

    class Chat(val id: String, val label: String)
    class Found(val chats: List<Chat>, val error: String?)

    fun find(type: ChannelType, token: String, server: String = ""): Found {
        if (token.isBlank()) return Found(emptyList(), lx("اول توکن ربات را وارد کنید"))
        return when (type) {
            ChannelType.TELEGRAM, ChannelType.BALE -> {
                val def = if (type == ChannelType.TELEGRAM) ChannelSender.TELEGRAM_BASE else ChannelSender.BALE_BASE
                val r = Http.get("${server.trim().trimEnd('/').ifBlank { def }}/bot${token.trim()}/getUpdates?limit=50&timeout=0")
                parseBot(r)
            }
            ChannelType.RUBIKA -> {
                val r = Http.postJson("${ChannelSender.RUBIKA_BASE}/${token.trim()}/getUpdates", Json.obj("limit" to 50))
                parseRubika(r)
            }
            else -> Found(emptyList(), lx("برای این کانال شناسه را باید دستی وارد کنید"))
        }
    }

    fun parseBot(r: HttpResult): Found {
        if (r.code == 0) return Found(emptyList(), r.error ?: lx("ارتباط برقرار نشد"))
        if (r.code == 401 || r.code == 404) return Found(emptyList(), lx("توکن اشتباه است"))
        if (!r.ok) return Found(emptyList(), lx("خطا ({0})", r.code))
        val re = Regex("\"chat\"\\s*:\\s*\\{\\s*\"id\"\\s*:\\s*(-?\\d+)([^}]*)\\}")
        val map = LinkedHashMap<String, String>()
        for (m in re.findAll(r.body)) {
            val rest = m.groupValues[2]
            val label = Json.findString("{${rest}}", "title") ?: Json.findString("{${rest}}", "first_name")
                ?: Json.findString("{${rest}}", "username") ?: ""
            map[m.groupValues[1]] = label
        }
        if (map.isEmpty()) return Found(emptyList(), lx("هنوز پیامی به ربات نرسیده؛ در چت ربات Start بزنید (یا در گروه/کانال پیامی بفرستید) و دوباره امتحان کنید"))
        return Found(map.map { Chat(it.key, it.value) }, null)
    }

    fun parseRubika(r: HttpResult): Found {
        if (r.code == 0) return Found(emptyList(), r.error ?: lx("ارتباط برقرار نشد"))
        if (!r.ok) return Found(emptyList(), lx("خطا ({0}); توکن را بررسی کنید", r.code))
        val ids = Regex("\"chat_id\"\\s*:\\s*\"([^\"]+)\"").findAll(r.body).map { it.groupValues[1] }.distinct().toList()
        if (ids.isEmpty()) return Found(emptyList(), lx("هنوز پیامی به ربات نرسیده؛ به ربات پیام بدهید و دوباره امتحان کنید"))
        return Found(ids.map { Chat(it, "") }, null)
    }
}
