package ir.smsforward

/**
 * مدل پیشنهاد شماره/فرستنده و جستجوی آن. برنامه هیچ دسترسی به مخاطبین یا صندوق پیامک ندارد؛
 * پیشنهادها فقط از دفترچه‌ی محلی خود برنامه ([SeenSenders]) می‌آیند.
 */
object Sources {

    enum class Kind { CONTACT, SMS }

    /** [title] عنوان نمایشی، [value] مقداری که داخل فیلد نوشته می‌شود، [subtitle] توضیح زیر عنوان */
    data class Entry(val title: String, val value: String, val subtitle: String, val kind: Kind)

    // ------------------------------------------------------------ جستجو

    private fun digitsOf(s: String) = Forwarder.normalizeTarget(s).filter { it in '0'..'9' }

    fun matches(e: Entry, query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        val lq = q.lowercase()
        if (e.title.lowercase().contains(lq) || e.value.lowercase().contains(lq)) return true
        if (!Forwarder.isNumericLike(q)) return false
        val d = digitsOf(q)
        val ed = digitsOf(e.value)
        return ed.contains(d) || (d.length > 1 && d.startsWith("0") && ed.contains(d.drop(1)))
    }
}
