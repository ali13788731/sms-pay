package ir.smsforward

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import android.widget.RemoteViews

/** روشن/خاموش‌کردن ارسال خودکار؛ مشترک بین کاشی تنظیمات سریع و ویجت. (ویژه‌ی اشتراک) */
object QuickToggle {
    /** true = تغییر انجام شد؛ false = اشتراک ندارد یا قانونی نیست */
    fun toggle(c: Context): Boolean {
        if (!Premium.isActive(c)) return false
        val p = Prefs(c)
        val ok = if (p.masterWanted && p.enabled) p.disableAll() else p.enableWithExisting()
        refreshWidgets(c)
        return ok
    }

    fun on(c: Context): Boolean = Prefs(c).enabled

    fun refreshWidgets(c: Context) {
        val mgr = AppWidgetManager.getInstance(c)
        val ids = mgr.getAppWidgetIds(ComponentName(c, StatusWidget::class.java))
        if (ids.isNotEmpty()) StatusWidget.update(c, mgr, ids)
    }

    fun openApp(c: Context) {
        c.startActivity(Intent(c, SplashActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}

class ToggleTileService : TileService() {
    override fun onStartListening() = render()

    override fun onClick() {
        if (!QuickToggle.toggle(this)) {
            if (!Premium.isActive(this)) {
                val i = Intent(this, SplashActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                if (Build.VERSION.SDK_INT >= 34) startActivityAndCollapse(PendingIntent.getActivity(this, 0, i, PendingIntent.FLAG_IMMUTABLE))
                else @Suppress("DEPRECATION") startActivityAndCollapse(i)
            }
        }
        render()
    }

    private fun render() {
        val t = qsTile ?: return
        val on = QuickToggle.on(this)
        t.state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        t.label = lx("انتقال پیامک")
        if (Build.VERSION.SDK_INT >= 29) t.subtitle = if (on) lx("روشن") else lx("خاموش")
        t.icon = Icon.createWithResource(this, R.drawable.ic_stat_notify)
        t.updateTile()
    }
}

class StatusWidget : AppWidgetProvider() {
    override fun onUpdate(c: Context, m: AppWidgetManager, ids: IntArray) = update(c, m, ids)

    override fun onReceive(c: Context, i: Intent) {
        super.onReceive(c, i)
        if (i.action == ACTION_TOGGLE) {
            if (!QuickToggle.toggle(c)) QuickToggle.openApp(c)
        }
    }

    companion object {
        const val ACTION_TOGGLE = "ir.smsforward.WIDGET_TOGGLE"

        fun update(c: Context, m: AppWidgetManager, ids: IntArray) {
            val on = QuickToggle.on(c)
            val v = RemoteViews(c.packageName, R.layout.widget_status)
            v.setTextViewText(R.id.wState, if (on) lx("روشن ✓") else lx("خاموش"))
            v.setTextViewText(R.id.wHint, if (on) lx("برای توقف لمس کنید") else lx("برای روشن‌کردن لمس کنید"))
            v.setTextViewText(R.id.wQueue, lx("صف: ") + Fa.num(Outbox.pendingCount(c)) + lx(" · امروز: ") + Fa.num(FreeTier.used(c)))
            val pi = PendingIntent.getBroadcast(
                c, 1, Intent(c, StatusWidget::class.java).setAction(ACTION_TOGGLE), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            v.setOnClickPendingIntent(R.id.wRoot, pi)
            ids.forEach { m.updateAppWidget(it, v) }
        }
    }
}
