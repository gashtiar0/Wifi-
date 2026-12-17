package com.professor.wifiplus.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Repo
import java.util.concurrent.ConcurrentHashMap

/**
 * Full Arabic / English translation. Every Kurdish text shown by [Text] goes through [I18n.t].
 * Dictionary lives in assets/i18n.tsv (kurdish \t arabic \t english).
 */
object I18n {
    private var ar: Map<String, String> = emptyMap()
    private var en: Map<String, String> = emptyMap()
    private var phrasesAr: List<Pair<String, String>> = emptyList()
    private var phrasesEn: List<Pair<String, String>> = emptyList()
    private val cache = ConcurrentHashMap<String, String>()
    private val regexCache = ConcurrentHashMap<String, Regex>()
    private var loaded = false
    private var cacheLang = ""

    private fun load() {
        if (loaded) return
        loaded = true
        try {
            val a = HashMap<String, String>(); val e = HashMap<String, String>()
            Repo.app.assets.open("i18n.tsv").bufferedReader(Charsets.UTF_8).forEachLine { line ->
                val p = line.split('\t')
                if (p.size >= 3 && p[0].isNotBlank()) { a[p[0]] = p[1]; e[p[0]] = p[2] }
            }
            ar = a; en = e
            phrasesAr = a.entries.filter { it.key.length >= 2 }.sortedByDescending { it.key.length }.map { it.key to it.value }
            phrasesEn = e.entries.filter { it.key.length >= 2 }.sortedByDescending { it.key.length }.map { it.key to it.value }
        } catch (_: Exception) {}
    }

    private val kurdish = Regex("[\\u0600-\\u06FF]")

    fun t(s: String): String {
        val lang = Prefs.effLang
        if (lang != "ar" && lang != "en") return s
        if (!kurdish.containsMatchIn(s)) return s
        load()
        if (cacheLang != lang) { cache.clear(); cacheLang = lang }
        cache[s]?.let { return it }
        val dict = if (lang == "ar") ar else en
        val r = dict[s] ?: run {
            var out = s
            for ((k, v) in (if (lang == "ar") phrasesAr else phrasesEn)) {
                if (out.contains(k)) {
                    val re = regexCache.getOrPut(k) { Regex("(?<![\\u0600-\\u06FF])" + Regex.escape(k) + "(?![\\u0600-\\u06FF])") }
                    out = re.replace(out, Regex.escapeReplacement(v))
                }
                if (!kurdish.containsMatchIn(out)) break
            }
            out.replace("  ", " ").trim()
        }
        cache[s] = r
        return r
    }
}

/** Drop-in replacement for material3 Text that translates automatically. */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    style: TextStyle = LocalTextStyle.current,
) {
    androidx.compose.material3.Text(
        text = I18n.t(text),
        modifier = modifier,
        color = color,
        fontSize = fontSize,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        textAlign = textAlign,
        maxLines = maxLines,
        overflow = overflow,
        style = style,
    )
}
