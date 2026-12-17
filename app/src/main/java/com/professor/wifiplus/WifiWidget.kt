package com.professor.wifiplus

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.professor.wifiplus.ui.MainActivity

class WifiWidget : AppWidgetProvider() {
    override fun onUpdate(context: Context, mgr: AppWidgetManager, ids: IntArray) {
        update(context, Repo.devices.value.count { it.online })
    }

    companion object {
        private var last = 0L
        fun update(ctx: Context, online: Int) {
            val now = System.currentTimeMillis()
            if (now - last < 10_000) return
            last = now
            try {
                val mgr = AppWidgetManager.getInstance(ctx)
                val ids = mgr.getAppWidgetIds(ComponentName(ctx, WifiWidget::class.java))
                if (ids.isEmpty()) return
                val v = RemoteViews(ctx.packageName, R.layout.widget)
                v.setTextViewText(R.id.w_speed, "↓ ${Fmt.rate(Repo.liveDown.value)}  ↑ ${Fmt.rate(Repo.liveUp.value)}")
                v.setTextViewText(R.id.w_devices, "ئامێری بەستراو: $online" + if (Prefs.pauseAll) " (ڕاگیراوە)" else "")
                val today = Day.today()
                v.setTextViewText(R.id.w_today, "ئەمڕۆ: ${Fmt.bytes(Repo.db.mobileBetween(today, today))}")
                val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
                v.setOnClickPendingIntent(R.id.root, pi)
                mgr.updateAppWidget(ids, v)
            } catch (_: Exception) {}
        }
    }
}
