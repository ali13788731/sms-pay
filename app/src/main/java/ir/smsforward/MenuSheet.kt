package ir.smsforward

import android.app.Activity
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.annotation.DrawableRes
import androidx.core.widget.NestedScrollView
import com.google.android.material.bottomsheet.BottomSheetDialog

/**
 * منوی اصلی: سربرگ رنگی با وضعیت اشتراک و دکمه‌ی «خرید اشتراک»، و زیر آن شبکه‌ی دوستونه‌ی کاشی‌های آیکون‌دار.
 * بخش‌های ویژه‌ی اشتراک همیشه تاج دارند.
 */
object MenuSheet {

    class Actions(
        val onSubscription: () -> Unit,
        val onLog: () -> Unit,
        val onSettings: () -> Unit,
        val onPrivacy: () -> Unit,
        val onAbout: () -> Unit,
        val onTools: () -> Unit = {},
        val onGuide: () -> Unit = {},
        val onChannels: () -> Unit = {},
        val onDashboard: () -> Unit = {},
        val onFinance: () -> Unit = {}
    )

    fun show(activity: Activity, premium: Boolean, a: Actions) {
        val dialog = BottomSheetDialog(activity)
        val u = Ui(activity)
        val root = LinearLayout(activity).apply { orientation = LinearLayout.VERTICAL }

        // سربرگ
        root.addView(LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(u.dp(20), u.dp(22), u.dp(20), u.dp(20))
            setBackgroundResource(R.drawable.bg_hero)
            addView(LinearLayout(activity).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(ImageView(activity).apply {
                    setImageResource(if (premium) R.drawable.ic_verified else R.drawable.ic_crown)
                    imageTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                    layoutParams = LinearLayout.LayoutParams(u.dp(28), u.dp(28)).apply { marginEnd = u.dp(10) }
                })
                addView(u.text(activity.getString(R.string.app_name), 18f, true, R.color.on_brand))
            })
            addView(u.text(
                if (premium) lx("اشتراک شما فعال است؛ همه‌ی امکانات باز است.") else lx("با اشتراک همه‌ی امکانات پیشرفته باز می‌شود."),
                13f, false, R.color.on_brand
            ).apply { alpha = 0.9f; setPadding(0, u.dp(6), 0, 0) })
            addView(u.button(if (premium) lx("اشتراک من") else lx("خرید اشتراک"), true) { dialog.dismiss(); a.onSubscription() }.apply {
                backgroundTintList = android.content.res.ColorStateList.valueOf(0xFFFFFFFF.toInt())
                setTextColor(Palettes.brand(activity))
                (layoutParams as? LinearLayout.LayoutParams)?.topMargin = u.dp(14)
            })
        })

        // شبکه‌ی کاشی‌ها
        val grid = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(u.dp(12), u.dp(14), u.dp(12), u.dp(20))
        }
        val tiles = ArrayList<View>()
        fun tile(@DrawableRes icon: Int, title: String, hint: String, crown: Boolean, action: () -> Unit) {
            tiles += FrameLayout(activity).apply {
                background = GradientDrawable().apply {
                    cornerRadius = u.dp(18).toFloat()
                    setColor(u.color(R.color.surface_variant))
                }
                isClickable = true; isFocusable = true
                foreground = androidx.core.content.ContextCompat.getDrawable(activity, android.R.drawable.list_selector_background)
                setOnClickListener { dialog.dismiss(); action() }
                addView(LinearLayout(activity).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(u.dp(14), u.dp(14), u.dp(14), u.dp(14))
                    addView(FrameLayout(activity).apply {
                        layoutParams = LinearLayout.LayoutParams(u.dp(44), u.dp(44))
                        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(u.color(R.color.brand_container)) }
                        addView(ImageView(activity).apply {
                            setImageResource(icon)
                            imageTintList = android.content.res.ColorStateList.valueOf(u.color(R.color.on_brand_container))
                            layoutParams = FrameLayout.LayoutParams(u.dp(24), u.dp(24), Gravity.CENTER)
                        })
                    })
                    addView(u.text(title, 14f, true).apply { setPadding(0, u.dp(10), 0, 0) })
                    addView(u.hint(hint))
                })
                if (crown) addView(u.crown(18).apply {
                    layoutParams = FrameLayout.LayoutParams(u.dp(18), u.dp(18), Gravity.TOP or Gravity.END).apply { topMargin = u.dp(10); marginEnd = u.dp(10) }
                })
            }
        }
        tile(R.drawable.ic_list, lx("گزارش ارسال"), lx("سابقه‌ی همه‌ی پیام‌ها"), true, a.onLog)
        tile(R.drawable.ic_send, lx("کانال‌ها"), lx("تلگرام، بله، ایمیل و…"), true, a.onChannels)
        tile(R.drawable.ic_history, lx("داشبورد"), lx("نمودار و آمار"), true, a.onDashboard)
        tile(R.drawable.ic_receipt, lx("مدیریت مالی"), lx("واریز و برداشت"), true, a.onFinance)
        tile(R.drawable.ic_toggle, lx("ابزارها"), lx("فیلتر، امنیت، پشتیبان"), true, a.onTools)
        tile(R.drawable.ic_book, lx("آموزش‌ها"), lx("قدم‌به‌قدم"), false, a.onGuide)
        tile(R.drawable.ic_settings, lx("تنظیمات"), lx("تم، رنگ، یادآوری"), false, a.onSettings)
        tile(R.drawable.ic_shield, lx("حریم خصوصی"), lx("داده‌ها فقط روی گوشی"), false, a.onPrivacy)
        tile(R.drawable.ic_info, lx("درباره"), lx("نسخه و جدول اشتراک"), false, a.onAbout)

        tiles.chunked(2).forEach { pair ->
            grid.addView(LinearLayout(activity).apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                weightSum = 2f
                pair.forEachIndexed { i, v ->
                    v.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f).apply {
                        setMargins(u.dp(4), u.dp(4), u.dp(4), u.dp(4))
                    }
                    addView(v)
                }
                if (pair.size == 1) addView(View(activity).apply { layoutParams = LinearLayout.LayoutParams(0, 1, 1f) })
            })
        }
        root.addView(grid)

        dialog.setContentView(NestedScrollView(activity).apply { addView(root) })
        dialog.show()
    }
}
