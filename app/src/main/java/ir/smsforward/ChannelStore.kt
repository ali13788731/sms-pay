package ir.smsforward

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** ذخیره‌ی کانال‌ها؛ توکن‌ها، رمزها و کلیدها با [SecureStore] رمز می‌شوند. */
object ChannelStore {
    private const val FILE = "channels"
    private const val KEY = "list"
    private val LOCK = Any()

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun newId(): String = UUID.randomUUID().toString().take(8)

    fun all(c: Context): List<Channel> = synchronized(LOCK) {
        val raw = sp(c).getString(KEY, null) ?: return emptyList()
        try {
            val a = JSONArray(raw)
            (0 until a.length()).mapNotNull { fromJson(a.getJSONObject(it)) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun get(c: Context, id: String): Channel? = all(c).firstOrNull { it.id == id }

    fun save(c: Context, ch: Channel): Boolean = synchronized(LOCK) {
        val list = all(c).toMutableList()
        val i = list.indexOfFirst { it.id == ch.id }
        if (i >= 0) list[i] = ch else list.add(ch)
        write(c, list)
    }

    /** کانال را حذف می‌کند و از قانون‌هایی که به آن اشاره می‌کردند هم برمی‌دارد. */
    fun delete(c: Context, id: String): Boolean = synchronized(LOCK) {
        val ok = write(c, all(c).filterNot { it.id == id })
        val p = Prefs(c)
        val rules = p.rules()
        if (rules.any { id in it.channelIds }) {
            p.saveRules(rules.map { if (id in it.channelIds) it.copy(channelIds = it.channelIds - id) else it })
        }
        ok
    }

    fun replaceAll(c: Context, list: List<Channel>): Boolean = synchronized(LOCK) { write(c, list) }

    private fun write(c: Context, list: List<Channel>): Boolean {
        val a = JSONArray()
        try {
            list.forEach { a.put(toJson(it)) }
        } catch (e: IllegalStateException) {
            // رمزنگاری امن (Keystore) در دسترس نیست؛ توکن و رمزها هرگز بدون رمز ذخیره نمی‌شوند
            return false
        }
        return sp(c).edit().putString(KEY, a.toString()).commit()
    }

    /** مقدارهای قدیمیِ بدون رمز («p:») را، اگر Keystore کار می‌کند، به ذخیره‌ی رمزشده منتقل می‌کند. */
    fun migrateLegacy(c: Context) = synchronized(LOCK) {
        val raw = sp(c).getString(KEY, null) ?: return@synchronized
        if (!raw.contains("\"p:")) return@synchronized
        write(c, all(c))
        Unit
    }

    /** برای پشتیبان‌گیری: [withSecrets] = false توکن و رمزها را خالی می‌کند */
    fun toPlainJson(ch: Channel, withSecrets: Boolean): JSONObject = JSONObject()
        .put("id", ch.id).put("type", ch.type.code).put("name", ch.name)
        .put("token", if (withSecrets) ch.token else "")
        .put("chatId", ch.chatId).put("server", ch.server).put("user", ch.user).put("from", ch.from)
        .put("port", ch.port)
        .put("secret", if (withSecrets) ch.secret else "")
        .put("cipher", if (withSecrets) ch.cipher else "")
        .put("enabled", ch.enabled)

    fun fromPlainJson(o: JSONObject): Channel? {
        val type = ChannelType.byCode(o.optString("type")) ?: return null
        return Channel(
            id = o.optString("id").ifBlank { newId() }, type = type, name = o.optString("name").ifBlank { type.title },
            token = o.optString("token"), chatId = o.optString("chatId"), server = o.optString("server"),
            user = o.optString("user"), from = o.optString("from"), port = o.optInt("port", 0),
            secret = o.optString("secret"), cipher = o.optString("cipher"), enabled = o.optBoolean("enabled", true)
        )
    }

    private fun toJson(ch: Channel): JSONObject = toPlainJson(ch, true).apply {
        put("token", SecureStore.encryptOrNull(ch.token) ?: throw IllegalStateException("no secure storage"))
        put("secret", SecureStore.encryptOrNull(ch.secret) ?: throw IllegalStateException("no secure storage"))
        put("cipher", SecureStore.encryptOrNull(ch.cipher) ?: throw IllegalStateException("no secure storage"))
    }

    private fun fromJson(o: JSONObject): Channel? {
        val ch = fromPlainJson(o) ?: return null
        return ch.copy(
            token = SecureStore.decrypt(o.optString("token")) ?: "",
            secret = SecureStore.decrypt(o.optString("secret")) ?: "",
            cipher = SecureStore.decrypt(o.optString("cipher")) ?: ""
        )
    }
}
