package com.professor.wifiplus.ui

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Day
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Lists
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Profile
import com.professor.wifiplus.Repo

@Composable
fun FamilyScreen(nav: Nav) {
    Repo.tick.collectAsState().value
    val v by Prefs.version.collectAsState()
    var dialog by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    val profiles = remember(refresh, v) { Repo.db.profiles() }
    val devices by Repo.devices.collectAsState()

    ScreenList(S.tr("family"), actions = { RoundIcon(Ic.Add) { dialog = true } }) {
        item {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF1E1B4B), pal.primary)))
                    .padding(20.dp)
            ) {
                Column {
                    Text("کۆنترۆڵی خێزان", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text("کات، سایت و ئەپەکانی منداڵەکانت ڕێکبخە", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        WhitePill(if (Prefs.pauseAll) "▶ بەردەوامبوون" else "⏸ ڕاگرتنی هەمووان") { Prefs.pauseAll = !Prefs.pauseAll }
                        WhitePill("🌐 مێژووی سایتەکان") { nav.go("history") }
                    }
                }
            }
        }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Shield, "بلۆکی سایتی گەورەساڵان", "بۆ هەموو ئامێرەکان", Prefs.adultBlock, Red) { Prefs.adultBlock = it }
                    Divider()
                    ToggleRow(Ic.Search, "SafeSearch بە زۆرەملێ", "گووگڵ، یوتیوب و بینگ لە دۆخی پارێزراودا", Prefs.safeSearch, Green) { Prefs.safeSearch = it }
                    Divider()
                    ToggleRow(Ic.History, "تۆمارکردنی سایتەکان", "ناوی ئەو سایتانەی هەر ئامێرێک دەیکاتەوە", Prefs.logDomains, Blue) { Prefs.logDomains = it }
                    Divider()
                    ToggleRow(Ic.Bell, "ئاگادارکردنەوەی سایتی بلۆککراو", "کاتێک کەسێک هەوڵی کردنەوەی سایتێکی بلۆککراو دەدات", Prefs.blockedAttemptAlert, Orange) { Prefs.blockedAttemptAlert = it }
                    Divider()
                    ToggleRow(Ic.Bed, "ئاگادارکردنەوەی نیوەشەو", "ئەگەر ئامێرێک لە نێوان ١٢ تا ٥ی بەیانی بەکاربێت", Prefs.midnightAlert, Purple) { Prefs.midnightAlert = it }
                    Divider()
                    ToggleRow(Ic.Vpn, "بلۆکی VPN", "ڕێگە نادات کەس بە VPN خۆی بشارێتەوە", Prefs.blockVpn, Teal) { Prefs.blockVpn = it }
                }
            }
        }

        item { SectionTitle("پرۆفایلەکان", "زیادکردن") { dialog = true } }
        if (profiles.isEmpty()) item { Empty("پرۆفایلێک دروست بکە، بۆ نموونە «برام»، پاشان ئامێرەکانی بۆ زیاد بکە.") }
        items(profiles.size) { i ->
            val p = profiles[i]
            val members = Repo.config.values.filter { it.profile == p.name }
            val today = Day.today()
            val usage = members.sumOf { Repo.db.traffic(it.mac, today, today).let { t -> t.first + t.second } }
            val minutes = members.sumOf { Repo.db.traffic(it.mac, today, today).third }
            val limit = members.maxOfOrNull { it.timeLimitMin } ?: 0
            val color = accentCycle[p.color % accentCycle.size]
            val minute = Day.minuteOfDay()
            WCard(onClick = { nav.go("profile/${p.name}") }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.Person, color, 48.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(p.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            if (Day.inWindow(p.bedStart, p.bedEnd, minute)) Tag("کاتی نووستن", Purple)
                            else if (Day.inWindow(p.studyStart, p.studyEnd, minute)) Tag("کاتی خوێندن", Blue)
                            else if (members.any { m -> devices.any { it.d.mac == m.mac && it.online } }) Tag("ئۆنلاین", Green)
                        }
                        Text("${members.size} ئامێر • ${Fmt.bytes(usage)} • ${Fmt.minutes(minutes)}", style = MaterialTheme.typography.bodySmall)
                        if (limit > 0) {
                            Spacer(Modifier.height(6.dp))
                            LinearBar(minutes / limit.toFloat(), color)
                            Text("${minutes}/${limit} خولەک", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
            }
        }

        item { SectionTitle("ئامێرە بەستراوەکان ئێستا") }
        val online = devices.filter { it.online }
        if (online.isEmpty()) item { Empty("هیچ ئامێرێک بەستراو نییە") }
        items(online.size) { i ->
            val s = online[i]
            val last = Repo.db.domains(s.d.mac, System.currentTimeMillis() - 30 * 60_000L, limit = 3)
            WCard(onClick = { nav.go("device/${s.d.mac}") }) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(deviceIcon(s.d.type), pal.primary, 40.dp)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.d.label, style = MaterialTheme.typography.titleSmall)
                            Text(if (s.d.profile.isNotBlank()) "پرۆفایل: ${s.d.profile}" else "بێ پرۆفایل", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(Fmt.rate(s.rxRate), fontSize = 12.sp, color = pal.sub)
                    }
                    if (last.isNotEmpty()) {
                        Spacer(Modifier.height(8.dp))
                        Text("ئێستا: " + last.joinToString(" • ") { it.domain }, fontSize = 12.sp, color = pal.sub, maxLines = 1)
                    }
                }
            }
        }

        item {
            WCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.Info, Teal)
                    Spacer(Modifier.width(12.dp))
                    Text("ئامۆژگاری: باشترە بە منداڵەکانت بڵێیت کە ئینتەرنێتی ماڵەوە ڕێکخراوە. ئەمە متمانە دروست دەکات و کاریگەرتریشە.", fontSize = 13.sp, color = pal.sub)
                }
            }
        }
    }

    if (dialog) InputDialog("پرۆفایلی نوێ", "", hint = "ناو، بۆ نموونە: برام", onDismiss = { dialog = false }) { name ->
        if (name.isNotBlank()) Repo.db.save(Profile(name, profiles.size % accentCycle.size))
        dialog = false; refresh++
    }
}

@Composable
fun WhitePill(text: String, onClick: () -> Unit) {
    Box(Modifier.clip(RoundedCornerShape(50)).background(Color.White.copy(alpha = 0.18f)).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 8.dp)) {
        Text(text, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ProfileScreen(nav: Nav, name: String) {
    var refresh by remember { mutableIntStateOf(0) }
    val p = remember(refresh) { Repo.db.profiles().firstOrNull { it.name == name } } ?: run {
        ScreenList(name, { nav.back() }) { item { Empty("پرۆفایل نەدۆزرایەوە") } }; return
    }
    var dialog by remember { mutableStateOf("") }
    Repo.tick.collectAsState().value
    fun upd(b: (Profile) -> Unit) { b(p); Repo.db.save(p); refresh++ }
    val members = Repo.config.values.filter { it.profile == name }

    ScreenList(name, { nav.back() }) {
        item {
            WCard {
                Column {
                    Text("خشتەی کات", style = MaterialTheme.typography.titleMedium)
                    NavRow(Ic.Bed, "کاتی نووستن", "ئینتەرنێت لەم کاتەدا دەبڕدرێت", "${Fmt.clock(p.bedStart)} - ${Fmt.clock(p.bedEnd)}", Purple) { dialog = "bed" }
                    NavRow(Ic.School, "کاتی خوێندن", "سۆشیاڵ میدیا، ڤیدیۆ و یاری دادەخرێن", "${Fmt.clock(p.studyStart)} - ${Fmt.clock(p.studyEnd)}", Blue) { dialog = "study" }
                    ToggleRow(Ic.Lock, "خوێندنی توند", "تەنیا سایتە خوێندنییەکان کار دەکەن", p.studyStrict, Orange) { c -> upd { it.studyStrict = c } }
                    NavRow(Ic.Palette, "ڕەنگ", tint = accentCycle[p.color % accentCycle.size]) { upd { it.color = (it.color + 1) % accentCycle.size } }
                }
            }
        }
        item { SectionTitle("ئامێرەکانی ئەم پرۆفایلە") }
        val all = Repo.config.values.sortedByDescending { it.lastSeen }
        if (all.isEmpty()) item { Empty("هیچ ئامێرێک نییە") }
        items(all.size) { i ->
            val d = all[i]
            WCard(padding = 10.dp) {
                ToggleRow(null, d.label, Lists.typeName(d.type) + if (d.profile.isNotBlank() && d.profile != name) " • ${d.profile}" else "", d.profile == name) { c ->
                    d.profile = if (c) name else ""; saveDevice(d); refresh++
                }
            }
        }
        item {
            val week = (6 downTo 0).map { n -> val day = Day.daysAgo(n); members.sumOf { Repo.db.traffic(it.mac, day, day).third }.toFloat() }
            WCard {
                Column {
                    Text("کاتی بەکارهێنان (٧ ڕۆژ)", style = MaterialTheme.typography.titleMedium)
                    BarChart(week, Modifier.padding(top = 8.dp), labels = (6 downTo 0).map { Day.daysAgo(it).takeLast(2) }, highlight = 6)
                }
            }
        }
        item {
            SoftButton("سڕینەوەی پرۆفایل", Modifier.fillMaxWidth(), Ic.Delete, Red) {
                members.forEach { it.profile = ""; Repo.db.save(it) }
                Repo.db.deleteProfile(name); Repo.reloadConfig(); nav.back()
            }
        }
    }

    when (dialog) {
        "bed" -> InputDialog("کاتی نووستن", if (p.bedStart >= 0) "${Fmt.clock(p.bedStart)}-${Fmt.clock(p.bedEnd)}" else "", hint = "22:00-07:00\nبە بەتاڵی بیهێڵەرەوە بۆ لابردن", onDismiss = { dialog = "" }) { t ->
            upd { it.bedStart = parseClock(t.substringBefore('-')); it.bedEnd = parseClock(t.substringAfter('-', "")) }; dialog = ""
        }
        "study" -> InputDialog("کاتی خوێندن", if (p.studyStart >= 0) "${Fmt.clock(p.studyStart)}-${Fmt.clock(p.studyEnd)}" else "", hint = "16:00-19:00\nبە بەتاڵی بیهێڵەرەوە بۆ لابردن", onDismiss = { dialog = "" }) { t ->
            upd { it.studyStart = parseClock(t.substringBefore('-')); it.studyEnd = parseClock(t.substringAfter('-', "")) }; dialog = ""
        }
    }
}

@Composable
fun SmallDot(color: Color) { Box(Modifier.size(8.dp).clip(RoundedCornerShape(50)).background(color)) }

@Composable
fun IconText(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = pal.sub, modifier = Modifier.size(14.dp)); Spacer(Modifier.width(4.dp)); Text(text, fontSize = 12.sp, color = pal.sub)
    }
}
