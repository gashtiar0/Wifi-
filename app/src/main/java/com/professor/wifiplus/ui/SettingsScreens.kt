package com.professor.wifiplus.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.BuildConfig
import com.professor.wifiplus.Day
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Lists
import com.professor.wifiplus.NetEngine
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Reports
import com.professor.wifiplus.Repo
import com.professor.wifiplus.Root
import com.professor.wifiplus.Telegram
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

// ---------------- settings ----------------
@Composable
fun SettingsScreen(nav: Nav) {
    val ctx = LocalContext.current
    val v by Prefs.version.collectAsState()
    var dialog by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val backup = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) msg = if (Reports.backup(ctx, uri)) "پاشەکەوت کرا ✓" else "هەڵە ڕوویدا"
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) msg = if (Reports.restore(ctx, uri)) "گەڕێندرایەوە ✓" else "فایلەکە هەڵەیە"
    }
    if (v < 0) return

    ScreenList(S.tr("settings"), { nav.back() }) {
        item { SectionTitle("ڕووکار") }
        item {
            WCard {
                Column {
                    Text("ڕەنگی سەرەکی", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(themeColors.size) { i ->
                            Box(
                                Modifier.size(36.dp).clip(CircleShape).background(themeColors[i])
                                    .border(3.dp, if (Prefs.themeColor == i) pal.text else Color.Transparent, CircleShape)
                                    .clickable { Prefs.themeColor = i }
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text("دۆخ", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Chips(listOf("خۆکار", "ڕووناک", "تاریک"), Prefs.darkMode) { Prefs.darkMode = it }
                    Spacer(Modifier.height(14.dp))
                    Text("فۆنت", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Chips(listOf("خۆکار", "وەزیرمەتن", "Serif", "Mono"), Prefs.fontIdx) { Prefs.fontIdx = it }
                    Text("«خۆکار» فۆنتی مۆبایلەکەت بەکاردەهێنێت. وەزیرمەتن فۆنتێکی کوردییە بۆ ئەوەی پیتەکانی وەک ڕ ڵ ێ ۆ ە ڕوونتر بن.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(14.dp))
                    Text("زمان", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Chips(listOf("خۆکار", "کوردی", "عربي", "English"), listOf("auto", "ckb", "ar", "en").indexOf(Prefs.lang).coerceAtLeast(0)) { Prefs.lang = listOf("auto", "ckb", "ar", "en")[it] }
                    Text("«خۆکار»: ئەگەر مۆبایلەکەت عەرەبی بێت ئەپەکە عەرەبی دەبێت، ئەگەر نا کوردی دەبێت. هەموو ڕووکاری ئەپەکە وەردەگێڕدرێت.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(8.dp))
                    ToggleRow(Ic.Person, "دۆخی ئاسان", "تەنیا دوگمە گەورەکان، بۆ دایک و باوک", Prefs.easyMode, Green) { Prefs.easyMode = it }
                }
            }
        }
        item { SectionTitle("پاسەوان") }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Shield, "پاسەوانی Wifi+", "چاودێری هۆتسپۆت، بلۆک و سنوورەکان", Prefs.guardEnabled, Green) {
                        Prefs.guardEnabled = it
                        if (it) Repo.startService(ctx) else { Repo.stopService(ctx); scope.launch(Dispatchers.IO) { NetEngine.teardown() } }
                    }
                    ToggleRow(Ic.Speed, "خێرایی لە شریتی ئاگادارکردنەوە", checked = Prefs.liveSpeedNotif, tint = Blue) { Prefs.liveSpeedNotif = it }
                    NavRow(Ic.NetCheck, "پشکنینی کێشە", "ڕووت، هۆتسپۆت و پاسەوان", tint = Red) { nav.go("diag") }
                    NavRow(Ic.Tune, "پشکنینی ڕووت", Repo.rootOk.value?.let { if (it) "ڕووت کار دەکات ✓" else "ڕێگە نەدراوە" } ?: "—", tint = Orange) {
                        scope.launch { Repo.rootOk.value = withContext(Dispatchers.IO) { Root.check() } }
                    }
                }
            }
        }
        item { SectionTitle("قوفڵ") }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Lock, "قوفڵی ئەپ", if (Prefs.pin.isBlank()) "سەرەتا PIN دابنێ" else "PIN دانراوە", Prefs.lockEnabled && Prefs.pin.isNotBlank(), Red) {
                        if (it && Prefs.pin.isBlank()) dialog = "pin" else Prefs.lockEnabled = it
                    }
                    NavRow(Ic.Key, "گۆڕینی PIN", tint = Orange) { dialog = "pin" }
                    ToggleRow(Ic.Finger, "پەنجەمۆر", checked = Prefs.biometric, tint = Teal) { Prefs.biometric = it }
                }
            }
        }
        item { SectionTitle("پاشەکەوت") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Backup, "پاشەکەوتکردنی ڕێکخستنەکان", "ئامێر، پرۆفایل و ڕێکخستنەکان وەک JSON", tint = Blue) { backup.launch("wifiplus-backup-${Day.today()}.json") }
                    NavRow(Ic.Restore, "گەڕاندنەوە", tint = Green) { restore.launch(arrayOf("application/json", "*/*")) }
                    if (msg.isNotBlank()) Text(msg, color = Green, fontSize = 13.sp)
                }
            }
        }
        item {
            WCard {
                Text("ویجێت: لە شاشەی سەرەکی دەست ڕابگرە ← Widgets ← Wifi+.\nدوگمەی خێرا: شریتی سەرەوە بکێشە ← ✏ ← «Wifi+ ڕاگرتن» زیاد بکە.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (dialog == "pin") InputDialog("PINی نوێ (٤-٨ ژمارە)", "", true, onDismiss = { dialog = "" }) {
        if (it.length in 4..8 && it.all { c -> c.isDigit() }) { Prefs.pin = it; Prefs.lockEnabled = true }
        dialog = ""
    }
}


// ---------------- telegram ----------------
@Composable
fun TelegramScreen(nav: Nav) {
    val v by Prefs.version.collectAsState()
    var token by remember { mutableStateOf(Prefs.tgToken) }
    var msg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    if (v < 0) return
    if (Prefs.tgLinkCode.isBlank()) Prefs.tgLinkCode = (100000..999999).random().toString()

    ScreenList(S.tr("telegram"), { nav.back() }) {
        item {
            WCard {
                Column {
                    Text("چۆن دروستی بکەیت", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text("١. لە تێلێگرام بۆ @BotFather بنووسە و /newbot بنێرە.\n٢. ئەو Tokenەی پێت دەدات لێرە دابنێ.\n٣. بۆتەکەت بکەرەوە و ئەمە بنێرە:\n/link ${Prefs.tgLinkCode}",
                        fontSize = 14.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(token, { token = it.trim() }, Modifier.fillMaxWidth(), label = { Text("Bot Token") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton("پاشەکەوت و تاقیکردنەوە", Modifier.fillMaxWidth(), Ic.Send) {
                        Prefs.tgToken = token
                        scope.launch { msg = if (withContext(Dispatchers.IO) { Telegram.test() }) "بۆتەکە کار دەکات ✓ ئێستا /link ${Prefs.tgLinkCode} بنێرە" else "Tokenەکە هەڵەیە یان ئینتەرنێت نییە" }
                    }
                    if (msg.isNotBlank()) Text(msg, color = pal.primary, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        item {
            WCard {
                Column {
                    InfoLine("دۆخ", if (Telegram.enabled) "بەستراوە ✓" else "نەبەستراوە")
                    ToggleRow(Ic.Chart, "ڕاپۆرتی ڕۆژانە", "هەموو ڕۆژێک کاتژمێر ٩ی شەو", Prefs.tgDaily, Blue) { Prefs.tgDaily = it }
                    if (Telegram.enabled) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("نامەی تاقیکردنەوە") { Telegram.notify("👋 سڵاو لە Wifi+") }
                        SoftButton("پچڕاندن", color = Red) { Prefs.tgChat = ""; Prefs.tgLinkCode = "" }
                    }
                }
            }
        }
        item { WCard { Text(Telegram.HELP, fontSize = 13.sp) } }
    }
}

// ---------------- reports ----------------
@Composable
fun ReportsScreen(nav: Nav) {
    val ctx = LocalContext.current
    var range by remember { mutableIntStateOf(0) }
    var msg by remember { mutableStateOf("") }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) msg = if (Reports.exportPdf(ctx, uri, "ڕاپۆرتی Wifi+", Reports.fullReportLines())) "PDF دروست کرا ✓" else "هەڵە"
    }
    val png = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) msg = if (Reports.exportPng(ctx, uri, "ڕاپۆرتی Wifi+", Reports.fullReportLines())) "وێنە دروست کرا ✓" else "هەڵە"
    }
    val from = when (range) { 0 -> Day.daysAgo(6); 1 -> Day.cycleStart(Prefs.cycleDay); else -> Day.today() }
    val list = Reports.usageSince(from)
    val total = list.sumOf { it.bytes }.coerceAtLeast(1)

    ScreenList(S.tr("reports"), { nav.back() }) {
        item { Chips(listOf("هەفتە", "ئەم خولە", "ئەمڕۆ"), range) { range = it } }
        item {
            WCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Donut(list.take(6).mapIndexed { i, u -> u.bytes.toFloat() to accentCycle[i % accentCycle.size] }.ifEmpty { listOf(1f to pal.line) }, 120.dp, 20.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("کۆی هۆتسپۆت", style = MaterialTheme.typography.bodySmall)
                        Text(Fmt.bytes(list.sumOf { it.bytes }), style = MaterialTheme.typography.headlineMedium)
                        Text("تێچوو: ${Reports.cost(list.sumOf { it.bytes })} دینار", style = MaterialTheme.typography.bodySmall)
                        Text("مۆبایل: ${Fmt.bytes(Repo.db.mobileBetween(from))}", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        item { SectionTitle("ڕیزبەندی ئامێرەکان") }
        if (list.isEmpty()) item { Empty("هێشتا هیچ زانیارییەک نییە") }
        items(list.size) { i ->
            val u = list[i]
            WCard(padding = 12.dp, onClick = { nav.go("device/${u.d.mac}") }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (i < 3) listOf("🥇", "🥈", "🥉")[i] else "${i + 1}", Modifier.width(30.dp))
                        Column(Modifier.weight(1f)) {
                            Text(u.d.label, style = MaterialTheme.typography.titleSmall)
                            Text("${Fmt.minutes(u.minutes)} • ${Reports.cost(u.bytes)} دینار", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(Fmt.bytes(u.bytes), fontWeight = FontWeight.SemiBold)
                    }
                    LinearBar(u.bytes.toFloat() / total, accentCycle[i % accentCycle.size], Modifier.padding(top = 6.dp))
                }
            }
        }
        item {
            WCard {
                Column {
                    Text("ڕاپۆرتی هەفتانە", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    Text(Reports.weeklyText(), fontSize = 13.sp)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("PDF", Modifier.weight(1f), Ic.Pdf) { pdf.launch("wifiplus-report-${Day.today()}.pdf") }
                PrimaryButton("وێنە", Modifier.weight(1f), Ic.Image, Pink) { png.launch("wifiplus-report-${Day.today()}.png") }
                PrimaryButton("ناردن", Modifier.weight(1f), Ic.Send, Teal) {
                    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, Reports.weeklyText())
                    ctx.startActivity(Intent.createChooser(i, "ناردنی ڕاپۆرت"))
                }
            }
        }
        if (msg.isNotBlank()) item { Text(msg, color = Green) }
    }
}

// ---------------- history ----------------
@Composable
fun HistoryScreen(nav: Nav, mac: String?) {
    var q by remember { mutableStateOf("") }
    var range by remember { mutableIntStateOf(0) }
    var sel by remember { mutableStateOf(mac) }
    var cat by remember { mutableIntStateOf(-1) }
    Repo.tick.collectAsState().value
    val from = System.currentTimeMillis() - when (range) { 0 -> 86_400_000L; 1 -> 7 * 86_400_000L; else -> 30 * 86_400_000L }
    val devs = Repo.config.values.sortedByDescending { it.lastSeen }
    val list = Repo.db.domains(sel, from, q, 400).filter { cat < 0 || it.cat == Lists.categories[cat] }

    ScreenList(S.tr("history"), { nav.back() }) {
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("گەڕان، بۆ نموونە tiktok") },
                leadingIcon = { Icon(Ic.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        }
        item { Chips(listOf("ئەمڕۆ", "هەفتە", "مانگ"), range) { range = it } }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Chips(listOf("هەموو ئامێرەکان"), if (sel == null) 0 else -1) { sel = null } }
                items(devs.size) { i -> Chips(listOf(devs[i].label), if (sel == devs[i].mac) 0 else -1) { sel = devs[i].mac } }
            }
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item { Chips(listOf("هەموو جۆرەکان"), if (cat < 0) 0 else -1) { cat = -1 } }
                items(Lists.categories.size) { i -> Chips(listOf(Lists.categories[i]), if (cat == i) 0 else -1) { cat = i } }
            }
        }
        if (q.isNotBlank()) item {
            WCard {
                Text(if (list.isEmpty()) "❌ «$q» لەم ماوەیەدا نەکراوەتەوە" else "✅ «$q» ${list.size} جار کراوەتەوە، دوایین جار ${Fmt.dateTime(list.first().ts)}", fontSize = 14.sp)
            }
        }
        if (list.isEmpty()) item { Empty("هیچ تۆمارێک نییە") }
        items(list.size.coerceAtMost(300)) { i ->
            val h = list[i]
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(pal.card).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(h.domain, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                    Text("${Fmt.dateTime(h.ts)} • ${Repo.config[h.mac]?.label ?: h.mac}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                }
                if (h.blocked) Tag("بلۆک", Red) else Tag(h.cat, accentCycle[Lists.categories.indexOf(h.cat).coerceAtLeast(0) % accentCycle.size])
            }
        }
    }
}

// ---------------- events ----------------
@Composable
fun EventsScreen(nav: Nav) {
    val list = Repo.db.events(limit = 200)
    ScreenList("ئاگادارکردنەوەکان", { nav.back() }) {
        if (list.isEmpty()) item { Empty("هیچ ئاگادارکردنەوەیەک نییە") }
        items(list.size) { i ->
            val e = list[i]
            val (icon, color) = when (e.type) {
                "security" -> Ic.Shield to Red; "new" -> Ic.Devices to pal.primary; "family" -> Ic.Family to Pink
                "usage" -> Ic.Data to Orange; "hotspot" -> Ic.Hotspot to Green; "blocked" -> Ic.Block to Red; "health" -> Ic.Temp to Orange
                else -> Ic.Bell to Blue
            }
            WCard(padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(icon, color, 38.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.msg, fontSize = 13.sp)
                        Text(Fmt.ago(e.ts), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

// ---------------- about ----------------
@Composable
fun AboutScreen(nav: Nav) {
    val ctx = LocalContext.current
    var update by remember { mutableStateOf("") }
    var url by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    ScreenList(S.tr("about"), { nav.back() }) {
        item {
            WCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.size(86.dp).clip(RoundedCornerShape(26.dp)).background(pal.primary), contentAlignment = Alignment.Center) {
                        Icon(Ic.Wifi, null, tint = Color.White, modifier = Modifier.size(48.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text("Wifi+", style = MaterialTheme.typography.headlineMedium)
                    Text("وەشانی ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    Text("دروستکراوە لەلایەن گەشتیار یوسف و تیمی پرۆفیسۆر", textAlign = TextAlign.Center, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("کەناڵی تێلێگرام", Modifier.fillMaxWidth(), Ic.Send) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/professorkurdish")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    Spacer(Modifier.height(8.dp))
                    SoftButton("پشکنینی وەشانی نوێ", Modifier.fillMaxWidth(), Ic.Update) {
                        scope.launch {
                            update = "پشکنین…"
                            val r = withContext(Dispatchers.IO) {
                                try {
                                    val j = JSONObject(URL("https://api.github.com/repos/gashtiar0/wifi-/releases/latest").readText())
                                    val tag = j.optString("tag_name").removePrefix("v").toIntOrNull() ?: 0
                                    val asset = j.optJSONArray("assets")?.optJSONObject(0)?.optString("browser_download_url") ?: j.optString("html_url")
                                    tag to asset
                                } catch (_: Exception) { -1 to "" }
                            }
                            when {
                                r.first < 0 -> update = "نەتوانرا پشکنین بکرێت"
                                r.first > BuildConfig.VERSION_CODE -> { update = "وەشانی نوێ هەیە: 1.0.${r.first}"; url = r.second }
                                else -> update = "نوێترین وەشانت هەیە ✓"
                            }
                        }
                    }
                    if (update.isNotBlank()) Text(update, color = pal.primary, modifier = Modifier.padding(top = 8.dp))
                    if (url.isNotBlank()) SoftButton("داگرتن", Modifier.padding(top = 6.dp), Ic.Down, Green) {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                }
            }
        }
    }
}

// ---------------- search ----------------
data class Feature(val name: String, val route: String)

val features = listOf(
    Feature("ئامێرە بەستراوەکان", "devices"), Feature("بلۆککردنی ئامێر", "devices"), Feature("لیستی سپی", "devices"), Feature("قوفڵی کاتی", "devices"),
    Feature("خێزان و پرۆفایل", "family"), Feature("کاتی نووستن", "family"), Feature("کاتی خوێندن", "family"), Feature("SafeSearch", "family"),
    Feature("ڕێکخستنی ئینتەرنێت", "optimize"), Feature("باشترین ڕێکخستن", "optimize"), Feature("TCP BBR", "optimize"),
    Feature("تاقیکردنەوەی خێرایی", "speed"), Feature("پشکنەری DNS", "dns"), Feature("ئیشارەت و تاوەر", "signal"), Feature("نەخشەی ئیشارەت", "signal"),
    Feature("داتای پاکێج", "usage"), Feature("پێشبینی داتا", "usage"), Feature("ئەپەکانی مۆبایل", "apps"), Feature("فایەروۆڵ", "apps"),
    Feature("Ping", "tools"), Feature("Traceroute", "tools"), Feature("Wake on LAN", "tools"), Feature("IPی گشتی", "tools"), Feature("پشکنینی پۆرت", "tools"),
    Feature("بلۆکی ڕێکلام", "security"), Feature("بلۆکی VPN", "security"), Feature("تۆرێنت", "security"), Feature("پاشەکەوتی داتا", "security"),
    Feature("هۆتسپۆت", "hotspot"), Feature("QR کۆد", "hotspot"), Feature("وشەی نهێنی", "hotspot"), Feature("خشتەی هۆتسپۆت", "hotspot"),
    Feature("ڕاپۆرت", "reports"), Feature("PDF", "reports"), Feature("تێچوو", "reports"), Feature("مێژووی سایتەکان", "history"),
    Feature("تێلێگرام", "telegram"), Feature("ڕێکخستنەکان", "settings"), Feature("ڕەنگ و تێم", "settings"), Feature("قوفڵی ئەپ", "settings"),
    Feature("پاشەکەوتکردن", "settings"), Feature("گەرمی مۆبایل", "health"), Feature("پاتری", "health"), Feature("دەربارە", "about"),
)

@Composable
fun SearchScreen(nav: Nav) {
    var q by remember { mutableStateOf("") }
    val devs = Repo.config.values.filter { q.isNotBlank() && (it.label.contains(q, true) || it.mac.contains(q, true) || it.lastIp.contains(q)) }
    val feats = features.filter { q.isNotBlank() && it.name.contains(q, true) }
    val doms = if (q.length >= 3) Repo.db.topDomains(null, System.currentTimeMillis() - 30 * 86_400_000L, 200).filter { it.domain.contains(q, true) }.take(10) else emptyList()
    ScreenList(S.tr("search"), { nav.back() }) {
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("ئامێر، تایبەتمەندی یان سایت…") },
                leadingIcon = { Icon(Ic.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        }
        if (feats.isNotEmpty()) {
            item { SectionTitle("تایبەتمەندییەکان") }
            item { WCard { Column { feats.forEach { f -> NavRow(Ic.Star, f.name) { nav.go(f.route) } } } } }
        }
        if (devs.isNotEmpty()) {
            item { SectionTitle("ئامێرەکان") }
            item { WCard { Column { devs.forEach { d -> NavRow(deviceIcon(d.type), d.label, d.lastIp) { nav.go("device/${d.mac}") } } } } }
        }
        if (doms.isNotEmpty()) {
            item { SectionTitle("سایتەکان") }
            item { WCard { Column { doms.forEach { h -> NavRow(Ic.Globe, h.domain, "${h.count} جار") { nav.go("history") } } } } }
        }
        if (q.isBlank()) item {
            WCard { Column { features.take(12).forEach { f -> NavRow(Ic.Star, f.name) { nav.go(f.route) } } } }
        }
    }
}

// ---------------- onboarding ----------------
@Composable
fun Onboarding(onDone: () -> Unit) {
    var page by remember { mutableIntStateOf(0) }
    var rootMsg by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val pages = listOf(
        Triple("تۆڕەکەت،", "ڕێکخراو", "لە یەک شوێندا") to "ببینە کێ بە هۆتسپۆتەکەتەوە بەستراوە، بلۆکی بکە و بزانە چەندی بەکارهێناوە.",
        Triple("خێزانەکەت،", "پارێزراو", "بە ئاسانی") to "کاتی نووستن، کاتی خوێندن، سنووری ئەپەکان و مێژووی سایتەکان.",
        Triple("خێرایی،", "زیاتر", "بە زانیاری") to "خێرایی، باشترین DNS، ئیشارەت و پاکێجەکەت بە وردی بپشکنە.",
    )
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(pal.primarySoft, pal.bg))).statusBarsPadding().navigationBarsPadding().padding(24.dp)) {
        Box(Modifier.size(54.dp).clip(RoundedCornerShape(16.dp)).background(pal.primary), contentAlignment = Alignment.Center) {
            Icon(Ic.Wifi, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.height(26.dp))
        val (t, sub) = pages[page]
        androidx.compose.material3.Text(buildAnnotatedString {
            append(t.first + "\n")
            withStyle(SpanStyle(color = pal.primary)) { append(t.second) }
            append("\n" + t.third)
        }, style = MaterialTheme.typography.headlineLarge.copy(fontSize = 36.sp, lineHeight = 46.sp))
        Spacer(Modifier.height(12.dp))
        Text(sub, color = pal.sub, fontSize = 15.sp)
        Spacer(Modifier.height(24.dp))
        // illustration
        Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
            Box(Modifier.size(220.dp).clip(CircleShape).background(Brush.radialGradient(listOf(pal.primary.copy(alpha = 0.35f), Color.Transparent))))
            Box(Modifier.size(140.dp).shadow(20.dp, RoundedCornerShape(40.dp)).clip(RoundedCornerShape(40.dp)).background(pal.primary), contentAlignment = Alignment.Center) {
                Icon(listOf(Ic.Hotspot, Ic.Family, Ic.Speed)[page], null, tint = Color.White, modifier = Modifier.size(72.dp))
            }
            FloatCard(Modifier.offset(x = 100.dp, y = (-80).dp).rotate(-6f), Ic.Devices, "3", Green)
            FloatCard(Modifier.offset(x = (-100).dp, y = 70.dp).rotate(5f), Ic.Shield, "✓", Orange)
            FloatCard(Modifier.offset(x = (-90).dp, y = (-90).dp).rotate(4f), Ic.Chart, "↑", Pink)
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalArrangement = Arrangement.Center) {
            repeat(3) { i -> Box(Modifier.padding(3.dp).size(if (i == page) 22.dp else 8.dp, 8.dp).clip(CircleShape).background(if (i == page) pal.primary else pal.line)) }
        }
        if (rootMsg.isNotBlank()) Text(rootMsg, color = pal.sub, fontSize = 13.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp))
        Box(
            Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFF1B1B2F)).clickable {
                if (page < 2) page++ else {
                    rootMsg = "داوای ڕێگەی ڕووت دەکرێت…"
                    scope.launch {
                        val ok = withContext(Dispatchers.IO) { Root.check() }
                        Repo.rootOk.value = ok
                        rootMsg = if (ok) "ڕووت ✓" else "ڕووت نەدۆزرایەوە — هەندێک تایبەتمەندی کار ناکەن"
                        onDone()
                    }
                }
            },
            contentAlignment = Alignment.Center
        ) { Text(if (page < 2) "دواتر  ←" else "دەستپێبکە  ←", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
        Spacer(Modifier.height(10.dp))
        Text("گەشتیار یوسف و تیمی پرۆفیسۆر", color = pal.sub, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
    }
}

@Composable
fun FloatCard(modifier: Modifier, icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, color: Color) {
    Row(modifier.shadow(10.dp, RoundedCornerShape(16.dp)).clip(RoundedCornerShape(16.dp)).background(pal.card).padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
        IconBadge(icon, color, 30.dp)
        Spacer(Modifier.width(6.dp))
        Text(text, fontWeight = FontWeight.Bold, color = color)
    }
}

// ---------------- lock ----------------
@Composable
fun LockScreen(onBiometric: () -> Unit, onUnlock: () -> Unit) {
    var pin by remember { mutableStateOf("") }
    var err by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (Prefs.biometric) onBiometric() }
    Column(Modifier.fillMaxSize().background(pal.bg).statusBarsPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        IconBadge(Ic.Lock, pal.primary, 70.dp)
        Spacer(Modifier.height(16.dp))
        Text("PIN بنووسە", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(Prefs.pin.length.coerceAtLeast(4)) { i ->
                Box(Modifier.size(16.dp).clip(CircleShape).background(if (i < pin.length) (if (err) Red else pal.primary) else pal.line))
            }
        }
        Spacer(Modifier.height(30.dp))
        val keys = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "F", "0", "⌫")
        keys.chunked(3).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.padding(vertical = 8.dp)) {
                row.forEach { k ->
                    Box(Modifier.size(70.dp).clip(CircleShape).background(pal.card).clickable {
                        err = false
                        when (k) {
                            "⌫" -> pin = pin.dropLast(1)
                            "F" -> onBiometric()
                            else -> {
                                pin += k
                                if (pin.length >= Prefs.pin.length) { if (pin == Prefs.pin) onUnlock() else { err = true; pin = "" } }
                            }
                        }
                    }, contentAlignment = Alignment.Center) {
                        if (k == "F") Icon(Ic.Finger, null, tint = pal.primary) else Text(k, fontSize = 24.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
