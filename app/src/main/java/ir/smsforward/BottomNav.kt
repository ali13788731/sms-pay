package ir.smsforward

import android.content.Intent
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.content.res.ResourcesCompat

/**
 * نوار ثابت پایین برنامه (به‌جای منوی بالاآمدنی): خانه، گزارش، ابزارها، تنظیمات، بیشتر.
 * بالای دکمه‌های سیستم می‌نشیند و محتوا هیچ‌وقت زیر آن‌ها نمی‌رود. در «حالت عادی» ابزارها پنهان است.
 */
object BottomNav {

    enum class Tab(@DrawableRes val icon: Int, @StringRes val label: Int) {
        HOME(R.drawable.ic_home, R.string.nav_home),
        LOG(R.drawable.ic_list, R.string.nav_log),
        TOOLS(R.drawable.ic_tools, R.string.nav_tools),
        SETTINGS(R.drawable.ic_settings, R.string.nav_settings),
        MORE(R.drawable.ic_more, R.string.nav_more)
    }

    fun create(a: BaseActivity, selected: Tab): LinearLayout {
        val u = Ui(a)
        val advanced = Prefs(a).advancedMode
        val tabs = Tab.values().filter { advanced || it != Tab.TOOLS }
        val bar = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            elevation = u.dp(10).toFloat()
            setPadding(u.dp(8), u.dp(8), u.dp(8), u.dp(8))
            background = GradientDrawable().apply {
                setColor(u.color(R.color.surface))
                cornerRadii = floatArrayOf(u.dp(24).toFloat(), u.dp(24).toFloat(), u.dp(24).toFloat(), u.dp(24).toFloat(), 0f, 0f, 0f, 0f)
                setStroke(u.dp(1), u.color(R.color.outline_variant))
            }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        bar.addView(modeStrip(a, u, advanced))
        val row = LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        }
        tabs.forEach { tab -> row.addView(item(a, u, tab, tab == selected) { go(a, selected, tab) }) }
        bar.addView(row)
        return bar
    }

    /** نوار ثابت «ساده | پیشرفته» بالای زبانه‌ها؛ با لمس هر کدام حالت همان لحظه عوض می‌شود. */
    private fun modeStrip(a: BaseActivity, u: Ui, advanced: Boolean): View {
        fun seg(label: String, on: Boolean, target: Boolean) = TextView(a).apply {
            text = label
            textSize = 12.5f
            gravity = Gravity.CENTER
            typeface = ResourcesCompat.getFont(a, if (on) R.font.vazirmatn_bold else R.font.vazirmatn_regular) ?: Typeface.DEFAULT
            setTextColor(u.color(if (on) R.color.on_brand else R.color.on_surface_variant))
            if (on) background = GradientDrawable().apply { cornerRadius = u.dp(16).toFloat(); setColor(u.color(R.color.brand)) }
            layoutParams = LinearLayout.LayoutParams(0, u.dp(32), 1f)
            contentDescription = label
            isClickable = true
            isFocusable = true
            setOnClickListener { AdvancedIntro.setAdvanced(a, target) }
        }
        return LinearLayout(a).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutDirection = View.LAYOUT_DIRECTION_LOCALE
            gravity = Gravity.CENTER
            setPadding(u.dp(2), u.dp(2), u.dp(2), u.dp(2))
            background = GradientDrawable().apply { cornerRadius = u.dp(18).toFloat(); setColor(u.color(R.color.surface_variant)) }
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                .apply { marginStart = u.dp(8); marginEnd = u.dp(8); bottomMargin = u.dp(6) }
            addView(seg(a.getString(R.string.mode_normal), !advanced, false))
            addView(seg(a.getString(R.string.mode_advanced), advanced, true))
        }
    }

    private fun item(a: BaseActivity, u: Ui, tab: Tab, on: Boolean, click: () -> Unit): View {
        val col = LinearLayout(a).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setOnClickListener { click() }
            contentDescription = a.getString(tab.label)
        }
        val pill = FrameLayout(a).apply {
            layoutParams = LinearLayout.LayoutParams(u.dp(60), u.dp(32))
            if (on) background = GradientDrawable().apply {
                cornerRadius = u.dp(16).toFloat()
                setColor(u.color(R.color.brand_container))
            }
        }
        pill.addView(ImageView(a).apply {
            setImageResource(tab.icon)
            imageTintList = android.content.res.ColorStateList.valueOf(
                u.color(if (on) R.color.on_brand_container else R.color.on_surface_variant)
            )
            layoutParams = FrameLayout.LayoutParams(u.dp(24), u.dp(24), Gravity.CENTER)
            importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        })
        // «گزارش» مخصوص اشتراک است: تاج کوچک گوشه‌ی آیکون تا اشتراک فعال شود
        if (tab == Tab.LOG && !Premium.isActive(a)) {
            pill.addView(ImageView(a).apply {
                setImageResource(R.drawable.ic_crown_sm)
                imageTintList = android.content.res.ColorStateList.valueOf(u.color(R.color.premium))
                layoutParams = FrameLayout.LayoutParams(u.dp(14), u.dp(14), Gravity.TOP or Gravity.END).apply {
                    topMargin = u.dp(0); marginEnd = u.dp(8)
                }
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
            })
        }
        col.addView(pill)
        col.addView(TextView(a).apply {
            text = a.getString(tab.label)
            textSize = 11f
            typeface = ResourcesCompat.getFont(a, if (on) R.font.vazirmatn_bold else R.font.vazirmatn_regular) ?: Typeface.DEFAULT
            setTextColor(u.color(if (on) R.color.on_surface else R.color.on_surface_variant))
            gravity = Gravity.CENTER
            maxLines = 1
            setPadding(0, u.dp(2), 0, 0)
        })
        if (on) {
            // انیمیشن ورود: حباب انتخاب از وسط باز می‌شود
            pill.scaleX = 0.4f
            pill.animate().scaleX(1f).setDuration(320).setInterpolator(OvershootInterpolator(1.6f)).start()
        }
        return col
    }

    private fun go(a: BaseActivity, from: Tab, to: Tab) {
        if (from == to) return
        val premium = Premium.isActive(a)
        val target: Class<*> = when (to) {
            Tab.HOME -> MainActivity::class.java
            Tab.LOG -> {
                if (!premium) { a.showPremium(Feature.LOG); return }
                LogActivity::class.java
            }
            Tab.TOOLS -> ToolsActivity::class.java
            Tab.SETTINGS -> SettingsActivity::class.java
            Tab.MORE -> MoreActivity::class.java
        }
        val i = Intent(a, target)
        if (to == Tab.HOME) i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        a.startActivity(i)
        @Suppress("DEPRECATION")
        a.overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
        if (from != Tab.HOME && to != Tab.HOME) a.finish()
    }
}
