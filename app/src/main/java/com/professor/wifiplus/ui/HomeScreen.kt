package com.professor.wifiplus.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Day
import com.professor.wifiplus.DevState
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Repo
import com.professor.wifiplus.Lists

@Composable
fun HomeScreen(nav: Nav, onVoice: () -> Unit) {
    val devices by Repo.devices.collectAsState()
    val iface by Repo.iface.collectAsState()
    val apOn by Repo.hotspotOn.collectAsState()
    val root by Repo.rootOk.collectAsState()
    val down by Repo.liveDown.collectAsState()
    val up by Repo.liveUp.collectAsState()
    val hist by Repo.speedHistory.collectAsState()
    val blockedDns by Repo.dnsBlocked.collectAsState()
    val running by Repo.serviceRunning.collectAsState()
    Repo.tick.collectAsState().value

    val online = devices.filter { it.online }
    val today = Day.today()
    val todayMobile = Repo.db.mobileBetween(today, today)
    val cycleUsed = Repo.db.mobileBetween(Day.cycleStart(Prefs.cycleDay))

    LazyColumn(
        Modifier.fillMaxSize().background(pal.bg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 120.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(S.tr("hello") + "،", style = MaterialTheme.typography.bodyMedium, color = pal.sub)
                    Text("Wifi+ 👋", style = MaterialTheme.typography.headlineMedium)
                    Text("ئەمە کورتەی تۆڕەکەتە بۆ ئەمڕۆ", style = MaterialTheme.typography.bodySmall)
                }
                RoundIcon(Ic.Mic) { onVoice() }
                Spacer(Modifier.width(8.dp))
                RoundIcon(Ic.Search) { nav.go("search") }
                Spacer(Modifier.width(8.dp))
                RoundIcon(Ic.Bell) { nav.go("events") }
            }
        }

        if (root == false || (apOn && iface == null)) item {
            WCard(onClick = { nav.go("diag") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.Warn, Red)
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(if (root == false) "ڕێگەی ڕووت نەدراوە" else "ئامێرەکان نابینرێن", style = MaterialTheme.typography.titleSmall)
                        Text(if (root == false) "لە KernelSU ڕێگە بە Wifi+ بدە. دەست لێدە بۆ ڕێنمایی." else "دەست لێدە بۆ پشکنینی کێشەکە.", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        // hero card
        item {
            val pct = if (Prefs.planGb > 0) cycleUsed.toFloat() / (Prefs.planGb * 1_073_741_824f) else (online.size / 8f)
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
                    .background(Brush.linearGradient(listOf(pal.primary, pal.primary.copy(alpha = 0.75f), Color(0xFF8B5CF6))))
                    .clickable { nav.go("hotspot") }.padding(20.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (apOn) "هۆتسپۆت چالاکە" else "هۆتسپۆت کوژاوەتەوە", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(4.dp))
                        Text("${online.size} ئامێر بەستراوە" + if (Prefs.pauseAll) " • ڕاگیراوە" else "", color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Text("↓ ${Fmt.mbps(down)}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        Text("↑ ${Fmt.mbps(up)}", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
                        if (!running) Text("پاسەوان وەستاوە — دەستپێکردن", color = Color.White, fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp).clickable { Repo.startService(Repo.app) })
                    }
                    Box(contentAlignment = Alignment.Center) {
                        ProgressRing(pct, 104.dp, 11.dp, Color.White) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(if (Prefs.planGb > 0) "${(pct * 100).toInt()}%" else "${online.size}", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                Text(if (Prefs.planGb > 0) "پاکێج" else "ئامێر", color = Color.White.copy(alpha = 0.85f), fontSize = 11.sp)
                            }
                        }
                    }
                }
            }
        }

        // stats
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Devices, pal.primary, "${online.size}", S.tr("connected"), Modifier.weight(1f)) { nav.tab("devices") }
                StatTile(Ic.Data, Orange, Fmt.bytes(todayMobile), S.tr("today"), Modifier.weight(1f)) { nav.go("usage") }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Block, Red, "${devices.count { it.blockedNow }}", "بلۆککراو", Modifier.weight(1f)) { nav.tab("devices") }
                StatTile(Ic.Shield, Green, "$blockedDns", "سایتی بلۆککراو", Modifier.weight(1f)) { nav.go("security") }
            }
        }

        // quick actions
        item { SectionTitle("کردارە خێراکان") }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                QuickCircle(if (Prefs.pauseAll) Ic.Play else Ic.Pause, if (Prefs.pauseAll) "بەردەوام" else "ڕاگرتن", Red) { Prefs.pauseAll = !Prefs.pauseAll }
                QuickCircle(Ic.Speed, "خێرایی", Blue) { nav.go("speed") }
                QuickCircle(Ic.Dns, "DNS", Teal) { nav.go("dns") }
                QuickCircle(Ic.Rocket, "ڕێکخستن", Orange) { nav.go("optimize") }
                QuickCircle(Ic.Chart, "ڕاپۆرت", Pink) { nav.go("reports") }
            }
        }

        // live chart
        item {
            WCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("خێرایی ڕاستەوخۆ", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        Tag("دوایین ٣ خولەک", pal.primary)
                    }
                    Spacer(Modifier.height(10.dp))
                    LineChart(hist.reversed().map { it.first / 1024f }, color = pal.primary)
                }
            }
        }

        // devices
        item { SectionTitle("ئامێرە بەستراوەکان", "هەمووی") { nav.tab("devices") } }
        if (online.isEmpty()) item { Empty(if (!apOn) "هۆتسپۆت کوژاوەتەوە" else "هیچ ئامێرێک بەستراو نییە") }
        items(online.size.coerceAtMost(5)) { i -> DeviceRow(online[i]) { nav.go("device/${online[i].d.mac}") } }

        // top sites today
        item {
            val top = Repo.db.topDomains(null, System.currentTimeMillis() - 86_400_000L, 5)
            if (top.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionTitle("زۆرترین سایتی ئەمڕۆ", "مێژوو") { nav.go("history") }
                WCard {
                    Column {
                        top.forEachIndexed { i, h ->
                            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(accentCycle[i % accentCycle.size]))
                                Spacer(Modifier.width(10.dp))
                                Text(h.domain, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Tag(h.cat, accentCycle[i % accentCycle.size])
                                Spacer(Modifier.width(8.dp))
                                Text("${h.count}", color = pal.sub, fontSize = 12.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RoundIcon(icon: ImageVector, onClick: () -> Unit) {
    Box(Modifier.size(42.dp).clip(CircleShape).background(pal.card).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = pal.text, modifier = Modifier.size(22.dp))
    }
}

@Composable
fun QuickCircle(icon: ImageVector, label: String, color: Color, onClick: () -> Unit) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.clickable { onClick() }) {
        Box(Modifier.size(56.dp).clip(RoundedCornerShape(18.dp)).background(soft(color, pal.dark)), contentAlignment = Alignment.Center) {
            Icon(icon, null, tint = color, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 12.sp, color = pal.text)
    }
}

@Composable
fun DeviceRow(s: DevState, onClick: () -> Unit) {
    WCard(padding = 12.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                IconBadge(deviceIcon(s.d.type), if (s.blockedNow) Red else if (s.online) pal.primary else pal.sub, 46.dp)
                Box(Modifier.size(12.dp).clip(CircleShape).background(pal.card).padding(2.dp).align(Alignment.BottomEnd)) {
                    Box(Modifier.fillMaxSize().clip(CircleShape).background(if (s.online) Green else pal.sub))
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.d.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    if (s.online) "↓ ${Fmt.rate(s.rxRate)}  •  ${s.ip}" else "دوایین جار: ${Fmt.ago(s.d.lastSeen)}",
                    style = MaterialTheme.typography.bodySmall, maxLines = 1
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                if (s.blockedNow) Tag("بلۆک", Red) else Tag(Lists.typeName(s.d.type), pal.primary)
                Spacer(Modifier.height(4.dp))
                Text(Fmt.bytes(s.todayBytes), fontSize = 12.sp, color = pal.sub)
            }
        }
    }
}

/** Simple home for parents: only the big buttons. */
@Composable
fun EasyHome(nav: Nav) {
    val devices by Repo.devices.collectAsState()
    val iface by Repo.iface.collectAsState()
    val apOn by Repo.hotspotOn.collectAsState()
    Repo.tick.collectAsState().value
    ScreenList("Wifi+") {
        item {
            WCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(if (apOn) Ic.Hotspot else Ic.WifiOff, null, tint = if (apOn) Green else Red, modifier = Modifier.size(56.dp))
                    Text(if (apOn) "ئینتەرنێت کار دەکات" else "هۆتسپۆت کوژاوەتەوە", style = MaterialTheme.typography.titleLarge)
                    Text("${devices.count { it.online }} ئامێر بەستراوە", color = pal.sub)
                }
            }
        }
        item { BigButton(if (Prefs.pauseAll) "▶  ئینتەرنێت بگەڕێنەوە" else "⏸  ئینتەرنێت ڕاگرە", Red) { Prefs.pauseAll = !Prefs.pauseAll } }
        item { BigButton("📱  ئامێرەکان", pal.primary) { nav.tab("devices") } }
        item { BigButton("📶  هۆتسپۆت", Green) { nav.go("hotspot") } }
        item { BigButton("⚡  خێرایی", Blue) { nav.go("speed") } }
        item { BigButton("⚙  دۆخی ئاسان بکوژێنەوە", pal.sub) { Prefs.easyMode = false } }
    }
}

@Composable
fun BigButton(text: String, color: Color, onClick: () -> Unit) {
    Box(Modifier.fillMaxWidth().height(76.dp).clip(RoundedCornerShape(24.dp)).background(color).clickable { onClick() }, contentAlignment = Alignment.Center) {
        Text(text, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
