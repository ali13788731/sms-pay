package ir.smsforward

import android.content.Context
import android.content.res.Resources
import android.text.TextUtils
import android.view.View
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import java.util.Locale

/**
 * Language helper. The app follows the phone language: Persian (fa) when the phone is Persian,
 * English for everything else (English is the default).
 */
object Loc {
    /** true when the phone/app language is Persian */
    val isFa: Boolean get() = Locale.getDefault().language == "fa"

    /** true when the current language is written right-to-left */
    val isRtl: Boolean get() = TextUtils.getLayoutDirectionFromLocale(Locale.getDefault()) == View.LAYOUT_DIRECTION_RTL

    /** list separator: "، " in Persian, ", " otherwise */
    val sep: String get() = if (isFa) "\u060C " else ", "


    /** "fa" or "en": the user's choice, or the phone language (anything but Persian -> English). */
    fun effective(c: Context): String = when (Prefs(c).lang) {
        1 -> "fa"
        2 -> "en"
        else -> if (Resources.getSystem().configuration.locales.get(0)?.language == "fa") "fa" else "en"
    }

    /** Applies the language to the whole app (UI, resources, direction). Safe to call repeatedly. */
    fun apply(c: Context) {
        val tag = effective(c)
        Locale.setDefault(Locale.forLanguageTag(tag))
        if (AppCompatDelegate.getApplicationLocales().toLanguageTags() != tag) {
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(tag))
        }
    }

    /** Persian text -> English text (key is the Persian source text). */
    fun translate(fa: String): String = En.MAP[fa] ?: fa
}

/**
 * Localized text. [fa] is the Persian source text (it can contain {0}, {1}... placeholders);
 * in English it is looked up in [En.MAP] and the placeholders are replaced with [args].
 */
fun lx(fa: String, vararg args: Any?): String {
    val base = if (Loc.isFa) fa else Loc.translate(fa)
    if (args.isEmpty()) return base
    return Regex("\\{(\\d)\\}").replace(base) { m ->
        val i = m.groupValues[1].toInt()
        if (i < args.size) args[i]?.toString() ?: "" else m.value
    }
}
