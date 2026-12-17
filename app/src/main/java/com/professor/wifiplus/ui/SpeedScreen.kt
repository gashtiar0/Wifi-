package com.professor.wifiplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Lists
import com.professor.wifiplus.NetEngine
import com.professor.wifiplus.NetTools
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Repo
import com.professor.wifiplus.SpeedResult
import com.professor.wifiplus.SpeedTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Calendar

@Composable
fun SpeedScreen(nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    var phase by remember { mutableStateOf("") }
    var live by remember { mutableDoubleStateOf(0.0) }
    var pct by remember { mutableFloatStateOf(0f) }
    var server by remember { mutableIntStateOf(0) }
    var result by remember { mutableStateOf<SpeedResult?>(null) }
    var refresh by remember { mutableIntStateOf(0) }
    val history = remember(refresh) { Repo.db.speeds(100) }

    ScreenList(S.tr("speed"), { nav.back() }) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SpeedTest.servers.size) { i ->
                    Chips(listOf(SpeedTest.servers[i].name), if (server == i) 0 else -1) { server = i }
                }
            }
        }
        item {
            WCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val shown = if (running) live else result?.down ?: 0.0
                    ProgressRing(if (running) pct else (shown / 100.0).toFloat().coerceAtMost(1f), 200.dp, 16.dp,
                        if (phase == "upload") Teal else pal.primary) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(Fmt.num(shown), fontSize = 44.sp, fontWeight = FontWeight.Bold)
                            Text("Mbps", color = pal.sub)
                            Text(when (phase) { "ping" -> "Ping…"; "download" -> "داگرتن ↓"; "upload" -> "ناردن ↑"; "done" -> "تەواو"; else -> "" }, color = pal.primary, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    PrimaryButton(if (running) "چاوەڕێ بکە…" else "دەستپێکردن", Modifier.fillMaxWidth(), Ic.Play) {
                        if (running) return@PrimaryButton
                        running = true
                        scope.launch {
                            try {
                                result = withContext(Dispatchers.IO) {
                                    SpeedTest.run(ctx, SpeedTest.servers[server]) { p -> phase = p.phase; live = p.mbps; pct = p.pct }
                                }
                            } catch (_: Exception) {}
                            running = false; refresh++
                        }
                    }
                    Text("هەر تاقیکردنەوەیەک نزیکەی ٢٠-٨٠ MB داتا بەکاردەهێنێت", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        result?.let { r ->
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Ic.Down, pal.primary, Fmt.num(r.down), "داگرتن Mbps", Modifier.weight(1f))
                    StatTile(Ic.Up, Teal, Fmt.num(r.up), "ناردن Mbps", Modifier.weight(1f))
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatTile(Ic.Bolt, Orange, "${Fmt.num(r.ping, 0)}", "Ping ms", Modifier.weight(1f))
                    StatTile(Ic.Trend, Pink, "${Fmt.num(r.jitter, 0)}", "Jitter ms", Modifier.weight(1f))
                    StatTile(Ic.Warn, Red, "${Fmt.num(r.loss, 0)}%", "Loss", Modifier.weight(1f))
                }
            }
            item {
                WCard {
                    Column {
                        Text("بۆ چی باشە؟", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Legend(if (r.down >= 25) Green else if (r.down >= 5) Orange else Red, "ڤیدیۆی 4K", if (r.down >= 25) "باشە" else "خاوە")
                        Legend(if (r.down >= 5) Green else Red, "ڤیدیۆی HD", if (r.down >= 5) "باشە" else "خاوە")
                        Legend(if (r.ping < 60 && r.jitter < 20 && r.loss < 1) Green else if (r.ping < 120) Orange else Red, "یاری ئۆنلاین (PUBG)", if (r.ping < 60 && r.jitter < 20) "باشە" else if (r.ping < 120) "مامناوەند" else "خراپە")
                        Legend(if (r.up >= 2 && r.jitter < 30) Green else Orange, "پەیوەندی ڤیدیۆیی", if (r.up >= 2 && r.jitter < 30) "باشە" else "مامناوەند")
                    }
                }
            }
        }
        item {
            WCard {
                ToggleRow(Ic.Schedule, "تاقیکردنەوەی خۆکار", "هەر کاتژمێرێک جارێک — داتا بەکاردەهێنێت", Prefs.autoSpeedTest, Purple) { Prefs.autoSpeedTest = it }
            }
        }
        if (history.isNotEmpty()) {
            item {
                WCard {
                    Column {
                        Text("مێژووی خێرایی", style = MaterialTheme.typography.titleMedium)
                        LineChart(history.take(20).map { it.down.toFloat() }, Modifier.padding(top = 8.dp))
                    }
                }
            }
            item {
                // best hour
                val byHour = history.groupBy { Calendar.getInstance().apply { timeInMillis = it.ts }.get(Calendar.HOUR_OF_DAY) }
                    .mapValues { e -> e.value.map { it.down }.average() }
                val best = byHour.maxByOrNull { it.value }
                val worst = byHour.minByOrNull { it.value }
                val byNet = history.groupBy { it.net }.mapValues { e -> e.value.map { it.down }.average() }
                WCard {
                    Column {
                        Text("باشترین کات و جۆری تۆڕ", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        if (best != null) Legend(Green, "خێراترین کاتژمێر", "${best.key}:00 • ${Fmt.num(best.value)} Mbps")
                        if (worst != null && byHour.size > 1) Legend(Red, "خاوترین کاتژمێر", "${worst.key}:00 • ${Fmt.num(worst.value)} Mbps")
                        byNet.forEach { (net, avg) -> Legend(Blue, "تێکڕای $net", "${Fmt.num(avg)} Mbps") }
                        if (history.size < 5) Text("بۆ ئەنجامی وردتر، لە کاتە جیاوازەکاندا تاقیکردنەوە بکە.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
            item { SectionTitle("دوایین ئەنجامەکان") }
            items(history.size.coerceAtMost(15)) { i ->
                val h = history[i]
                WCard(padding = 12.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.Speed, accentCycle[i % accentCycle.size], 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("↓ ${Fmt.num(h.down)}  ↑ ${Fmt.num(h.up)} Mbps", style = MaterialTheme.typography.titleSmall)
                            Text("${Fmt.dateTime(h.ts)} • ${h.net} • ${h.server}", style = MaterialTheme.typography.bodySmall, maxLines = 1)
                        }
                        Tag("${Fmt.num(h.ping, 0)} ms", Orange)
                    }
                }
            }
        }
    }
}

@Composable
fun DnsScreen(nav: Nav) {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf(false) }
    val results = remember { mutableStateListOf<Pair<Lists.DnsServer, Long>>() }
    var current by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(Unit) { current = withContext(Dispatchers.IO) { NetEngine.privateDns() } }

    ScreenList(S.tr("dns"), { nav.back() }) {
        item {
            WCard {
                Column {
                    Text("DNSی ئێستای مۆبایل", style = MaterialTheme.typography.bodySmall)
                    Text(current.ifBlank { "خۆکار" }.let { if (it == "off") "کوژاوە (DNSی کۆمپانیا)" else it }, style = MaterialTheme.typography.titleLarge)
                    Text("DNSی ئامێرەکانی هۆتسپۆت: ${Prefs.dnsUpstream}", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(if (running) "پشکنین…" else "پشکنینی هەموو DNSەکان", Modifier.fillMaxWidth(), Ic.NetCheck) {
                        if (running) return@PrimaryButton
                        running = true; results.clear()
                        scope.launch {
                            val r = NetTools.dnsBench { _, _ -> }
                            results.clear(); results.addAll(r); running = false
                        }
                    }
                    if (msg.isNotBlank()) Text(msg, color = Green, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        if (results.isNotEmpty()) {
            val best = results.firstOrNull { it.second >= 0 }
            if (best != null) item {
                WCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(Ic.Star, Orange)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("خێراترین بۆ تۆ: ${best.first.name}", style = MaterialTheme.typography.titleMedium)
                            Text("${best.second} ms • ${best.first.note}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
            val max = results.maxOfOrNull { it.second }?.coerceAtLeast(1) ?: 1
            items(results.size) { i ->
                val (s, ms) = results[i]
                WCard(padding = 12.dp) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}. ${s.name}", style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Tag(if (ms < 0) "کار ناکات" else "$ms ms", if (ms < 0) Red else if (i == 0) Green else pal.primary)
                        }
                        Text("${s.ip} • ${s.note}", style = MaterialTheme.typography.bodySmall)
                        if (ms >= 0) LinearBar(1f - ms / (max * 1.1f), if (i == 0) Green else pal.primary, Modifier.padding(vertical = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (s.dot.isNotBlank()) SoftButton("دانان بۆ مۆبایل") {
                                scope.launch { withContext(Dispatchers.IO) { NetEngine.setPrivateDns(s.dot) }; current = s.dot; msg = "${s.name} دانرا بۆ مۆبایلەکەت" }
                            }
                            SoftButton("بۆ هۆتسپۆت", color = Teal) { Prefs.dnsUpstream = s.ip; msg = "ئامێرەکانی هۆتسپۆت ئێستا ${s.name} بەکاردەهێنن" }
                        }
                    }
                }
            }
        }
        item {
            SoftButton("گەڕانەوە بۆ DNSی کۆمپانیا (Off)", Modifier.fillMaxWidth(), Ic.Restore, Red) {
                scope.launch { withContext(Dispatchers.IO) { NetEngine.setPrivateDns(null) }; current = "off"; msg = "Private DNS کوژایەوە" }
            }
        }
        item {
            Text("تێبینی: DNS خێرایی داگرتن زیاد ناکات، تەنیا وێبسایتەکان زووتر دەکاتەوە. ئەگەر هەستت کرد خاوتر بووە، بیگەڕێنەوە بۆ Off.",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}
