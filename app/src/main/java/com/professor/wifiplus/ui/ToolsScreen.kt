package com.professor.wifiplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Lists
import com.professor.wifiplus.NetTools
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun ToolsScreen(nav: Nav) {
    var tool by remember { mutableIntStateOf(0) }
    var host by remember { mutableStateOf("google.com") }
    var port by remember { mutableStateOf("443") }
    var mac by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val out = remember { mutableStateListOf<String>() }
    val scope = rememberCoroutineScope()
    val tools = listOf("Ping", "Traceroute", "Jitter", "پۆرت", "IP", "سایت", "WoL", "LAN")

    fun go(block: suspend () -> Unit) {
        if (busy) return
        busy = true; out.clear()
        scope.launch { try { withContext(Dispatchers.IO) { block() } } catch (e: Exception) { out.add("هەڵە: ${e.message}") }; busy = false }
    }

    ScreenList(S.tr("tools"), { nav.back() }) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chips(tools.take(4), if (tool < 4) tool else -1) { tool = it; out.clear() }
                Chips(tools.drop(4), if (tool >= 4) tool - 4 else -1) { tool = it + 4; out.clear() }
            }
        }
        item {
            WCard {
                Column {
                    val desc = listOf(
                        "پشکنینی گەیشتن بە سێرڤەرێک و کاتی وەڵامدانەوە",
                        "ڕێگای پاکێتەکان تا دەگەنە سێرڤەر",
                        "کوالیتی بۆ یاری و پەیوەندی ڤیدیۆیی (Jitter و Packet Loss)",
                        "ئایا پۆرتێک کراوەیە؟",
                        "IPی گشتی و شوێنی تۆڕەکەت",
                        "ئایا وێبسایتێک کار دەکات؟",
                        "کۆمپیوتەرێک لە دوورەوە هەڵبکە (Wake on LAN)",
                        "دۆزینەوەی ئامێرەکانی ناو تۆڕی وایفایەک کە پێوەی بەستراویت",
                    )
                    Text(desc[tool], style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    if (tool in listOf(0, 1, 2, 3, 5)) OutlinedTextField(host, { host = it }, Modifier.fillMaxWidth(), label = { Text("ناونیشان") }, singleLine = true)
                    if (tool == 3) OutlinedTextField(port, { port = it }, Modifier.fillMaxWidth().padding(top = 6.dp), label = { Text("پۆرت") }, singleLine = true)
                    if (tool == 6) OutlinedTextField(mac, { mac = it }, Modifier.fillMaxWidth(), label = { Text("MAC") }, placeholder = { Text("AA:BB:CC:DD:EE:FF") }, singleLine = true)
                    Spacer(Modifier.height(10.dp))
                    PrimaryButton(if (busy) "چاوەڕێ بکە…" else "دەستپێکردن", Modifier.fillMaxWidth(), Ic.Play) {
                        when (tool) {
                            0 -> go { out.addAll(NetTools.ping(host, 6).lines().filter { it.isNotBlank() }) }
                            1 -> go { NetTools.traceroute(host) { out.add(it) } }
                            2 -> go {
                                val s = NetTools.pingStats(host, 25)
                                out.add("تێکڕای Ping: ${Fmt.num(s.avg)} ms")
                                out.add("Jitter: ${Fmt.num(s.jitter)} ms")
                                out.add("Packet loss: ${Fmt.num(s.loss)}%")
                                out.add(if (s.avg < 60 && s.jitter < 15 && s.loss < 1) "✅ بۆ یاری و ڤیدیۆکۆڵ باشە" else if (s.avg < 120 && s.loss < 3) "⚠ مامناوەند" else "❌ بۆ یاری خراپە")
                            }
                            3 -> go { val p = port.toIntOrNull() ?: 0; out.add(if (NetTools.checkPort(host, p)) "✅ پۆرتی $p کراوەیە لە $host" else "❌ پۆرتی $p داخراوە یان ناگات") }
                            4 -> go { out.add(NetTools.publicIp()) }
                            5 -> go { val r = NetTools.checkSite(host); out.add(if (r.ok) "✅ کار دەکات — کۆد ${r.code} — ${r.ms} ms" else "❌ کار ناکات ${if (r.code > 0) "(کۆد ${r.code})" else r.note}") }
                            6 -> go { out.add(if (NetTools.wakeOnLan(mac)) "✅ پاکێتی Wake on LAN نێردرا" else "❌ MAC هەڵەیە") }
                            7 -> go {
                                val seen = HashSet<String>()
                                NetTools.lanScan { ip, m ->
                                    if (ip.isBlank()) out.add(m)
                                    else synchronized(seen) {
                                        if (seen.add(ip + m)) out.add("$ip  $m  ${if (m.isNotBlank()) Lists.vendor(m) else ""}")
                                    }
                                }
                                out.add("— تەواو —")
                            }
                        }
                    }
                }
            }
        }
        if (out.isNotEmpty()) item {
            WCard {
                Column {
                    out.toList().forEach { Text(it, fontFamily = FontFamily.Monospace, fontSize = 12.sp, modifier = Modifier.padding(vertical = 1.dp)) }
                }
            }
        }
    }
}
