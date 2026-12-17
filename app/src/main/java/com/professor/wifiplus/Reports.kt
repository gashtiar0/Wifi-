package com.professor.wifiplus

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.RectF
import android.graphics.Typeface
import androidx.core.content.res.ResourcesCompat
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

object Reports {
    data class DevUsage(val d: Device, val bytes: Long, val minutes: Int)

    fun usageSince(fromDay: String, toDay: String = "9999"): List<DevUsage> {
        val devs = Repo.db.devices()
        return devs.map { d ->
            val t = Repo.db.traffic(d.mac, fromDay, toDay)
            DevUsage(d, t.first + t.second, t.third)
        }.filter { it.bytes > 0 || it.minutes > 0 }.sortedByDescending { it.bytes }
    }

    fun cost(bytes: Long): Long = (bytes / 1_073_741_824.0 * Prefs.costPerGb).toLong()

    fun weeklyText(): String {
        val from = Day.daysAgo(6)
        val list = usageSince(from)
        val total = Repo.db.mobileBetween(from)
        val sb = StringBuilder()
        sb.appendLine("📊 ڕاپۆرتی هەفتانەی Wifi+")
        sb.appendLine("کۆی داتای مۆبایل: ${Fmt.bytes(total)}")
        sb.appendLine("کۆی Hotspot: ${Fmt.bytes(list.sumOf { it.bytes })}")
        sb.appendLine()
        list.take(10).forEachIndexed { i, u ->
            sb.appendLine("${i + 1}. ${u.d.label}: ${Fmt.bytes(u.bytes)} — ${Fmt.minutes(u.minutes)} — ${cost(u.bytes)} دینار")
        }
        val top = Repo.db.topDomains(null, System.currentTimeMillis() - 7 * 86_400_000L, 5)
        if (top.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("زۆرترین سایت:")
            top.forEach { sb.appendLine("• ${it.domain} (${it.count})") }
        }
        return sb.toString()
    }

    fun dailyText(): String {
        val today = Day.today()
        val list = usageSince(today, today)
        val sb = StringBuilder("📅 ڕاپۆرتی ئەمڕۆ\n")
        sb.appendLine("داتای مۆبایل: ${Fmt.bytes(Repo.db.mobileBetween(today, today))}")
        list.take(10).forEach { sb.appendLine("• ${it.d.label}: ${Fmt.bytes(it.bytes)} — ${Fmt.minutes(it.minutes)}") }
        return sb.toString()
    }

    /** Writes a simple multi-page PDF report to [uri]. */
    fun exportPdf(ctx: Context, uri: Uri, title: String, lines: List<String>): Boolean {
        return try {
            val doc = PdfDocument()
            val tf = font(ctx)
            val paint = Paint().apply { color = Color.rgb(30, 30, 50); textSize = 12f; isAntiAlias = true; textAlign = Paint.Align.RIGHT; typeface = tf }
            val head = Paint(paint).apply { textSize = 18f; isFakeBoldText = true; color = Color.rgb(91, 91, 247) }
            val w = 595; val h = 842
            var pageNo = 1
            var page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
            var y = 60f
            page.canvas.drawText(title, w - 40f, y, head)
            page.canvas.drawText("گەشتیار یوسف و تیمی پرۆفیسۆر — " + Fmt.dateTime(System.currentTimeMillis()), w - 40f, y + 20, paint)
            y += 50
            for (l in lines) {
                if (y > h - 50) {
                    doc.finishPage(page)
                    pageNo++
                    page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, pageNo).create())
                    y = 50f
                }
                page.canvas.drawText(l, w - 40f, y, paint)
                y += 18
            }
            doc.finishPage(page)
            ctx.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
            doc.close()
            true
        } catch (_: Exception) { false }
    }

    fun font(ctx: Context, bold: Boolean = false): Typeface =
        try { ResourcesCompat.getFont(ctx, if (bold) R.font.vazirmatn_bold else R.font.vazirmatn_regular) ?: Typeface.DEFAULT } catch (_: Exception) { Typeface.DEFAULT }

    /** Renders the report as a tall PNG image (good for sharing in Telegram/WhatsApp). */
    fun exportPng(ctx: Context, uri: Uri, title: String, lines: List<String>): Boolean {
        return try {
            val w = 1080
            val lineH = 46
            val h = 260 + lines.size * lineH + 80
            val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val c = Canvas(bmp)
            c.drawColor(Color.rgb(244, 245, 251))
            val card = Paint().apply { color = Color.WHITE; isAntiAlias = true }
            c.drawRoundRect(RectF(30f, 200f, w - 30f, h - 40f), 40f, 40f, card)
            val headBg = Paint().apply { color = Color.rgb(91, 91, 247); isAntiAlias = true }
            c.drawRoundRect(RectF(30f, 30f, w - 30f, 170f), 40f, 40f, headBg)
            val head = Paint().apply { color = Color.WHITE; textSize = 52f; isAntiAlias = true; textAlign = Paint.Align.RIGHT; typeface = font(ctx, true) }
            c.drawText(title, w - 70f, 105f, head)
            val sub = Paint(head).apply { textSize = 28f; typeface = font(ctx) }
            c.drawText("گەشتیار یوسف و تیمی پرۆفیسۆر — " + Fmt.dateTime(System.currentTimeMillis()), w - 70f, 150f, sub)
            val p = Paint().apply { color = Color.rgb(30, 30, 50); textSize = 32f; isAntiAlias = true; textAlign = Paint.Align.RIGHT; typeface = font(ctx) }
            var y = 260f
            for (l in lines) {
                p.isFakeBoldText = l.startsWith("—") || l.startsWith("📊") || l.startsWith("📅")
                c.drawText(l, w - 70f, y, p)
                y += lineH
            }
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()
            true
        } catch (_: Exception) { false }
    }

    fun fullReportLines(): List<String> {
        val out = ArrayList<String>()
        out += weeklyText().lines()
        out += ""
        out += "— خێرایی —"
        Repo.db.speeds(15).forEach { out += "${Fmt.dateTime(it.ts)}  ↓${Fmt.num(it.down)}  ↑${Fmt.num(it.up)} Mbps  ping ${Fmt.num(it.ping, 0)}ms  ${it.net}" }
        out += ""
        out += "— ڕووداوەکان —"
        Repo.db.events(limit = 30).forEach { out += "${Fmt.dateTime(it.ts)}  ${it.msg}".take(95) }
        return out
    }

    // ---------------- backup / restore ----------------
    fun backup(ctx: Context, uri: Uri): Boolean = try {
        val root = JSONObject()
        val devs = JSONArray()
        for (d in Repo.db.devices()) devs.put(JSONObject().apply {
            put("mac", d.mac); put("name", d.name); put("hostname", d.hostname); put("vendor", d.vendor); put("type", d.type)
            put("profile", d.profile); put("blocked", d.blocked); put("whitelisted", d.whitelisted); put("blacklisted", d.blacklisted)
            put("limitKbps", d.limitKbps); put("dataLimitMb", d.dataLimitMb); put("timeLimitMin", d.timeLimitMin); put("sound", d.sound)
            put("blockedDomains", d.blockedDomains); put("appLimits", d.appLimits); put("firstSeen", d.firstSeen)
        })
        root.put("devices", devs)
        val profs = JSONArray()
        for (p in Repo.db.profiles()) profs.put(JSONObject().apply {
            put("name", p.name); put("color", p.color); put("bedStart", p.bedStart); put("bedEnd", p.bedEnd)
            put("studyStart", p.studyStart); put("studyEnd", p.studyEnd); put("studyStrict", p.studyStrict)
        })
        root.put("profiles", profs)
        val prefs = JSONObject()
        for ((k, v) in Prefs.sp.all) if (k != "pin" && k != "tgToken") prefs.put(k, v)
        root.put("prefs", prefs)
        ctx.contentResolver.openOutputStream(uri)?.use { it.write(root.toString(2).toByteArray()) }
        true
    } catch (_: Exception) { false }

    fun restore(ctx: Context, uri: Uri): Boolean = try {
        val text = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) } ?: ""
        val root = JSONObject(text)
        val devs = root.optJSONArray("devices") ?: JSONArray()
        for (i in 0 until devs.length()) {
            val o = devs.getJSONObject(i)
            Repo.db.save(Device(
                mac = o.getString("mac"), name = o.optString("name"), hostname = o.optString("hostname"), vendor = o.optString("vendor"),
                type = o.optString("type"), profile = o.optString("profile"), blocked = o.optBoolean("blocked"),
                whitelisted = o.optBoolean("whitelisted"), blacklisted = o.optBoolean("blacklisted"), limitKbps = o.optInt("limitKbps"),
                dataLimitMb = o.optInt("dataLimitMb"), timeLimitMin = o.optInt("timeLimitMin"), sound = o.optInt("sound"),
                blockedDomains = o.optString("blockedDomains"), appLimits = o.optString("appLimits"), firstSeen = o.optLong("firstSeen"),
            ))
        }
        val profs = root.optJSONArray("profiles") ?: JSONArray()
        for (i in 0 until profs.length()) {
            val o = profs.getJSONObject(i)
            Repo.db.save(Profile(o.getString("name"), o.optInt("color"), o.optInt("bedStart", -1), o.optInt("bedEnd", -1),
                o.optInt("studyStart", -1), o.optInt("studyEnd", -1), o.optBoolean("studyStrict")))
        }
        val prefs = root.optJSONObject("prefs")
        if (prefs != null) {
            val e = Prefs.sp.edit()
            for (k in prefs.keys()) {
                val longKeys = setOf("tempLockUntil", "lastAutoTest", "lastPassChange", "tgLastUpdate")
                when (val v = prefs.get(k)) {
                    is Boolean -> e.putBoolean(k, v)
                    is Int -> if (k in longKeys) e.putLong(k, v.toLong()) else e.putInt(k, v)
                    is Long -> e.putLong(k, v)
                    is String -> e.putString(k, v)
                    is Double -> e.putFloat(k, v.toFloat())
                }
            }
            e.apply()
        }
        Repo.reloadConfig()
        true
    } catch (_: Exception) { false }

    // ---------------- password helpers ----------------
    fun genPassword(len: Int = 12): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnpqrstuvwxyz23456789@#%+"
        val r = java.security.SecureRandom()
        return (1..len).map { chars[r.nextInt(chars.length)] }.joinToString("")
    }

    /** 0..4 strength score. */
    fun strength(p: String): Int {
        var s = 0
        if (p.length >= 8) s++
        if (p.length >= 12) s++
        if (p.any { it.isUpperCase() } && p.any { it.isLowerCase() }) s++
        if (p.any { it.isDigit() } && p.any { !it.isLetterOrDigit() }) s++
        if (p.lowercase() in setOf("12345678", "password", "qwertyui", "00000000", "11111111", "123456789")) s = 0
        return s
    }
}
