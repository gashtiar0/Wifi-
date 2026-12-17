package com.professor.wifiplus

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.concurrent.Executors

/**
 * Remote control through the user's own Telegram bot.
 * The chat is linked by sending "/link CODE" (code shown in the app), so strangers cannot control it.
 */
object Telegram {
    private val exec = Executors.newSingleThreadExecutor()

    val enabled get() = Prefs.tgToken.isNotBlank() && Prefs.tgChat.isNotBlank()

    private fun api(method: String, params: String): String? = try {
        val c = URL("https://api.telegram.org/bot${Prefs.tgToken}/$method").openConnection() as HttpURLConnection
        c.connectTimeout = 8000; c.readTimeout = 10000
        c.requestMethod = "POST"; c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.outputStream.use { it.write(params.toByteArray()) }
        val r = c.inputStream.bufferedReader().readText()
        c.disconnect()
        r
    } catch (_: Exception) { null }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    fun send(chat: String, text: String) {
        if (Prefs.tgToken.isBlank() || chat.isBlank()) return
        exec.execute { api("sendMessage", "chat_id=${enc(chat)}&text=${enc(text.take(4000))}") }
    }

    fun notify(text: String) { if (enabled) send(Prefs.tgChat, text) }

    fun test(): Boolean {
        val r = api("getMe", "") ?: return false
        return r.contains("\"ok\":true")
    }

    /** Polls for commands; call from a background thread. */
    fun poll(handler: (String) -> String) {
        if (Prefs.tgToken.isBlank()) return
        val r = api("getUpdates", "offset=${Prefs.tgLastUpdate + 1}&timeout=0&limit=20") ?: return
        try {
            val arr = JSONObject(r).optJSONArray("result") ?: return
            for (i in 0 until arr.length()) {
                val u = arr.getJSONObject(i)
                Prefs.tgLastUpdate = u.getLong("update_id")
                val msg = u.optJSONObject("message") ?: continue
                val chat = msg.getJSONObject("chat").get("id").toString()
                val text = msg.optString("text").trim()
                if (text.startsWith("/link")) {
                    val code = text.removePrefix("/link").trim()
                    if (code.isNotBlank() && code == Prefs.tgLinkCode) {
                        Prefs.tgChat = chat
                        send(chat, "✅ بەستراوە بە Wifi+\nفەرمانەکان: /help")
                    } else send(chat, "❌ کۆدەکە هەڵەیە")
                    continue
                }
                if (chat != Prefs.tgChat) { send(chat, "ئەم بۆتە تایبەتە. /link CODE"); continue }
                send(chat, handler(text))
            }
        } catch (_: Exception) {}
    }

    const val HELP = """فەرمانەکانی Wifi+:
/devices — ئامێرە بەستراوەکان
/block ژمارە — بلۆککردن
/unblock ژمارە — لابردنی بلۆک
/pause — ڕاگرتنی ئینتەرنێت بۆ هەمووان
/resume — بەردەوامبوونەوە
/sites ژمارە — دوایین سایتەکانی ئامێرێک
/report — ڕاپۆرتی ئەمڕۆ
/week — ڕاپۆرتی هەفتانە
/usage — داتای مۆبایل
/hotspot_off — کوژاندنەوەی هۆتسپۆت"""
}
