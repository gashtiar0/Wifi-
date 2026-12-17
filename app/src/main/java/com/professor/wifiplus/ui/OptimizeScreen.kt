package com.professor.wifiplus.ui

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Optimizer
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Repo
import com.professor.wifiplus.SpeedResult
import com.professor.wifiplus.SpeedTest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun OptimizeScreen(nav: Nav) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var items by remember { mutableStateOf<List<Optimizer.Item>?>(null) }
    var busy by remember { mutableStateOf(false) }
    var step by remember { mutableStateOf("") }
    var compare by remember { mutableStateOf(false) }
    var before by remember { mutableStateOf<SpeedResult?>(null) }
    var after by remember { mutableStateOf<SpeedResult?>(null) }
    val log = remember { mutableStateListOf<String>() }
    var refresh by remember { mutableIntStateOf(0) }

    LaunchedEffect(refresh) { items = withContext(Dispatchers.IO) { Optimizer.scan() } }

    fun applyAll() {
        if (busy) return
        busy = true; log.clear(); before = null; after = null
        scope.launch {
            try {
                if (compare) { step = "تاقیکردنەوەی خێرایی پێشوو…"; before = withContext(Dispatchers.IO) { SpeedTest.run(ctx) } }
                step = "دانانی ڕێکخستنەکان…"
                log.addAll(withContext(Dispatchers.IO) { Optimizer.applyAll() })
                if (compare) { step = "تاقیکردنەوەی خێرایی دواتر…"; after = withContext(Dispatchers.IO) { SpeedTest.run(ctx) } }
            } catch (e: Exception) { log.add("هەڵە: ${e.message}") }
            step = ""; busy = false; refresh++
        }
    }

    ScreenList("ڕێکخستنی ئینتەرنێت", { nav.back() }) {
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF0EA5E9), pal.primary, Color(0xFF8B5CF6)))).padding(20.dp)
            ) {
                Column {
                    Text("باشترین ڕێکخستن بۆ ئینتەرنێتەکەت", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text("DNS، TCP، Data Saver و ڕێکخستنەکانی تۆڕ دەپشکنێت و باشترینیان دادەنێت. هەموو شتێک دەگەڕێتەوە.",
                        color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(Color.White).clickable { applyAll() }
                        .padding(vertical = 14.dp), contentAlignment = Alignment.Center) {
                        Text(if (busy) step.ifBlank { "چاوەڕێ بکە…" } else "✨  باشترین ڕێکخستن دابنێ", color = pal.primary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SoftButton("گەڕاندنەوە", Modifier.weight(1f), Ic.Restore, Red) {
                    scope.launch { log.clear(); log.add(withContext(Dispatchers.IO) { Optimizer.revertAll() }); refresh++ }
                }
            }
        }
        item {
            WCard {
                ToggleRow(Ic.Speed, "بەراوردی خێرایی پێش و پاش", "دوو جار خێرایی دەپشکنێت (نزیکەی ٥٠-١٥٠ MB داتا)", compare, Blue) { compare = it }
            }
        }
        if (Repo.rootOk.value != true) item { Empty("ئەم بەشە پێویستی بە ڕووتە. لە KernelSU ڕێگە بە Wifi+ بدە.") }

        if (log.isNotEmpty()) item {
            WCard {
                Column {
                    Text("ئەنجام", style = MaterialTheme.typography.titleMedium)
                    log.forEach { Text("• $it", fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp)) }
                }
            }
        }
        val b = before; val a = after
        if (b != null && a != null) item {
            WCard {
                Column {
                    Text("پێش و پاش", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    CompareRow("داگرتن", "${Fmt.num(b.down)} Mbps", "${Fmt.num(a.down)} Mbps", a.down >= b.down)
                    CompareRow("ناردن", "${Fmt.num(b.up)} Mbps", "${Fmt.num(a.up)} Mbps", a.up >= b.up)
                    CompareRow("Ping", "${Fmt.num(b.ping, 0)} ms", "${Fmt.num(a.ping, 0)} ms", a.ping <= b.ping)
                    CompareRow("Jitter", "${Fmt.num(b.jitter, 0)} ms", "${Fmt.num(a.jitter, 0)} ms", a.jitter <= b.jitter)
                    Text("خێرایی مۆبایل بەپێی کات دەگۆڕێت، بۆیە جیاوازییەکی بچووک ئاساییە.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }

        item { SectionTitle("پشکنینی ڕێکخستنەکان", "نوێکردنەوە") { refresh++ } }
        val l = items
        if (l == null) item { Empty("پشکنین…") }
        else items(l.size) { i ->
            val x = l[i]
            WCard(padding = 14.dp) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(if (x.ok) Ic.Check else Ic.Warn, if (x.ok) Green else Orange, 38.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(x.title, style = MaterialTheme.typography.titleSmall)
                            Text(x.desc, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Tag("ئێستا: ${x.current}", if (x.ok) Green else Orange)
                        Tag("باشترین: ${x.best}", pal.primary)
                        Spacer(Modifier.weight(1f))
                        when {
                            x.id == "netmode" && !x.ok -> SoftButton("کردنەوە", color = Blue) {
                                try { ctx.startActivity(Intent(Settings.ACTION_NETWORK_OPERATOR_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                            }
                            x.id == "offload" -> SoftButton(if (Prefs.fastTether) "کوژاندنەوە" else "چالاککردن", color = Purple) {
                                scope.launch { log.clear(); log.add(withContext(Dispatchers.IO) { Optimizer.apply("offload") }); refresh++ }
                            }
                            !x.ok && x.canApply -> SoftButton("دانان", color = Green) {
                                val id = x.id
                                scope.launch { log.clear(); log.add(withContext(Dispatchers.IO) { Optimizer.apply(id) }); refresh++ }
                            }
                        }
                    }
                }
            }
        }
        item {
            WCard {
                Text("ڕاستگۆیی: ئەم ڕێکخستنانە خێرایی تاوەر یان پاکێجەکەت زیاد ناکەن. کارەکەیان ئەوەیە کە مۆبایلەکەت باشترین سوود لەو خێراییە وەربگرێت کە هەتە: وێبسایتەکان زووتر دەکرێنەوە، Ping جێگیرتر دەبێت و هیچ ڕێکخستنێکی سیستەم خێراییەکە کەم ناکاتەوە.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
fun CompareRow(label: String, before: String, after: String, better: Boolean) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), fontSize = 13.sp)
        Text(before, color = pal.sub, fontSize = 13.sp)
        Text("  ←  ", color = pal.sub, fontSize = 13.sp)
        Text(after, color = if (better) Green else Red, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
