package com.professor.wifiplus

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import com.professor.wifiplus.ui.MainActivity
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object Notifier {
    private var id = 100

    fun alert(ctx: Context, title: String, text: String, type: String = "alert") {
        try { Repo.db.event(type, "$title — $text") } catch (_: Exception) {}
        val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        val n = Notification.Builder(ctx, App.CH_ALERT)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { ctx.getSystemService(NotificationManager::class.java).notify(id++, n) } catch (_: Exception) {}
        Telegram.notify("🔔 $title\n$text")
    }

    /** Short tone for a device connecting (custom per device). */
    fun tone(sound: Int) {
        if (sound <= 0) return
        val t = when (sound) {
            1 -> ToneGenerator.TONE_PROP_BEEP
            2 -> ToneGenerator.TONE_PROP_ACK
            3 -> ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD
            4 -> ToneGenerator.TONE_SUP_CONFIRM
            else -> ToneGenerator.TONE_CDMA_PIP
        }
        try {
            val g = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 90)
            g.startTone(t, 500)
            Thread { Thread.sleep(800); g.release() }.start()
        } catch (_: Exception) {}
    }

    val soundNames = listOf("بێدەنگ", "بیپ", "دووبار", "ئاگاداری", "پشتڕاستکردنەوە", "پیپ")
}

object Fmt {
    fun bytes(b: Long): String {
        if (b < 1024) return "$b B"
        val units = listOf("KB", "MB", "GB", "TB")
        val e = (ln(b.toDouble()) / ln(1024.0)).toInt().coerceIn(1, 4)
        val v = b / 1024.0.pow(e)
        return String.format(Locale.US, if (v >= 100) "%.0f %s" else "%.1f %s", v, units[e - 1])
    }

    fun rate(bps: Long): String = bytes(bps) + "/s"

    fun mbps(bytesPerSec: Long): String = String.format(Locale.US, "%.1f Mbps", bytesPerSec * 8 / 1_000_000.0)

    fun num(d: Double, dec: Int = 1): String = String.format(Locale.US, "%.${dec}f", d)

    fun time(ts: Long): String = java.text.SimpleDateFormat("HH:mm", Locale.US).format(java.util.Date(ts))
    fun dateTime(ts: Long): String = java.text.SimpleDateFormat("MM/dd HH:mm", Locale.US).format(java.util.Date(ts))
    fun date(ts: Long): String = java.text.SimpleDateFormat("yyyy/MM/dd", Locale.US).format(java.util.Date(ts))

    fun minutes(m: Int): String = if (m < 60) "$m خولەک" else "${m / 60} کاتژمێر ${m % 60} خولەک"

    fun clock(minOfDay: Int): String = if (minOfDay < 0) "—" else String.format(Locale.US, "%02d:%02d", minOfDay / 60, minOfDay % 60)

    fun ago(ts: Long): String {
        if (ts <= 0) return "—"
        val s = (System.currentTimeMillis() - ts) / 1000
        return when {
            s < 60 -> "ئێستا"
            s < 3600 -> "${s / 60} خولەک لەمەوبەر"
            s < 86400 -> "${s / 3600} کاتژمێر لەمەوبەر"
            else -> "${s / 86400} ڕۆژ لەمەوبەر"
        }
    }
}
