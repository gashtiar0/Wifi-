package com.professor.wifiplus.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Day
import com.professor.wifiplus.Device
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Lists
import com.professor.wifiplus.NetTools
import com.professor.wifiplus.Notifier
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Reports
import com.professor.wifiplus.Repo

fun saveDevice(d: Device) { Repo.db.save(d); Repo.reloadConfig() }

@Composable
fun DevicesScreen(nav: Nav) {
    val devices by Repo.devices.collectAsState()
    Repo.tick.collectAsState().value
    var tab by remember { mutableIntStateOf(0) }
    var q by remember { mutableStateOf("") }
    val list = devices.filter {
        when (tab) { 1 -> it.online; 2 -> it.blockedNow; else -> true }
    }.filter { q.isBlank() || it.d.label.contains(q, true) || it.ip.contains(q) || it.d.mac.contains(q, true) }

    ScreenList(S.tr("devices")) {
        item {
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("گەڕان بە ناو، IP یان MAC…") },
                leadingIcon = { Icon(Ic.Search, null) }, singleLine = true, shape = RoundedCornerShape(16.dp))
        }
        item { Chips(listOf("هەموو (${devices.size})", "بەستراو (${devices.count { it.online }})", "بلۆک (${devices.count { it.blockedNow }})"), tab) { tab = it } }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Shield, "تەنیا ئامێرە ناسراوەکان", "ئامێری نوێ بلۆک دەبێت تا ڕێگەی پێدەدەیت (لیستی سپی)", Prefs.whitelistMode) { Prefs.whitelistMode = it }
                    Divider()
                    val locked = Prefs.tempLockUntil > System.currentTimeMillis()
                    ToggleRow(Ic.Lock, "قوفڵی کاتی (١ کاتژمێر)", if (locked) "چالاکە تا ${Fmt.time(Prefs.tempLockUntil)}" else "تەنیا ئامێرە ناسراوەکان کار دەکەن", locked) {
                        Prefs.tempLockUntil = if (it) System.currentTimeMillis() + 3_600_000L else 0
                    }
                }
            }
        }
        if (list.isEmpty()) item { Empty("هیچ ئامێرێک نییە. کاتێک کەسێک بە هۆتسپۆتەکەت دەبەسترێتەوە لێرە دەردەکەوێت.") }
        items(list.size) { i -> DeviceRow(list[i]) { nav.go("device/${list[i].d.mac}") } }
    }
}

@Composable
fun DeviceDetail(nav: Nav, mac: String) {
    val devices by Repo.devices.collectAsState()
    Repo.tick.collectAsState().value
    val v by com.professor.wifiplus.Prefs.version.collectAsState()
    val s = devices.firstOrNull { it.d.mac == mac }
    val d = Repo.config[mac] ?: Repo.db.device(mac) ?: run { ScreenList("ئامێر", { nav.back() }) { item { Empty("ئەم ئامێرە نەدۆزرایەوە") } }; return }
    var dialog by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    val speed = remember { mutableStateListOf<Float>() }
    LaunchedEffect(s?.rxRate, Repo.tick.value) {
        speed.add(0, ((s?.rxRate ?: 0L) / 1024f)); while (speed.size > 40) speed.removeAt(speed.size - 1)
    }
    val cycle = Day.cycleStart(Prefs.cycleDay)
    val cycleUse = Repo.db.traffic(mac, cycle).let { it.first + it.second }
    val todayT = Repo.db.traffic(mac, Day.today(), Day.today())
    if (refresh < 0 || v < 0) return

    fun upd(block: (Device) -> Unit) { block(d); saveDevice(d); refresh++ }

    ScreenList(d.label, { nav.back() }) {
        item {
            WCard {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconBadge(deviceIcon(d.type), if (s?.blockedNow == true) Red else pal.primary, 60.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(d.label, style = MaterialTheme.typography.titleLarge)
                            Text("${Lists.typeName(d.type)}${if (d.vendor.isNotBlank()) " • ${d.vendor}" else ""}", style = MaterialTheme.typography.bodySmall)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                if (s?.online == true) Tag("بەستراوە", Green) else Tag("نەبەستراو", pal.sub)
                                if (s?.blockedNow == true) Tag(s.blockReason, Red)
                                if (d.whitelisted) Tag("ناسراو", Teal)
                                if (Lists.isRandomMac(d.mac)) Tag("MACی گۆڕاو", Orange)
                            }
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    InfoLine("IP", s?.ip?.ifBlank { d.lastIp } ?: d.lastIp)
                    InfoLine("MAC", d.mac)
                    if (d.hostname.isNotBlank()) InfoLine("ناوی ئامێر", d.hostname)
                    InfoLine("یەکەم جار", if (d.firstSeen > 0) Fmt.dateTime(d.firstSeen) else "—")
                    if (s != null && s.connectedSince > 0) InfoLine("ماوەی بەستنەوە", Fmt.minutes(((System.currentTimeMillis() - s.connectedSince) / 60000).toInt()))
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(if (d.blocked) "لابردنی بلۆک" else "بلۆککردن", Modifier.fillMaxWidth(), Ic.Block, if (d.blocked) Green else Red) { upd { it.blocked = !it.blocked } }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Down, pal.primary, Fmt.rate(s?.rxRate ?: 0), "داگرتن", Modifier.weight(1f))
                StatTile(Ic.Up, Teal, Fmt.rate(s?.txRate ?: 0), "ناردن", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Data, Orange, Fmt.bytes(todayT.first + todayT.second), "ئەمڕۆ", Modifier.weight(1f))
                StatTile(Ic.Timer, Pink, Fmt.minutes(todayT.third), "کات", Modifier.weight(1f))
            }
        }
        item {
            WCard {
                Column {
                    Text("خێرایی ڕاستەوخۆ", style = MaterialTheme.typography.titleMedium)
                    LineChart(speed.toList(), Modifier.padding(top = 8.dp))
                    Spacer(Modifier.height(8.dp))
                    Text("ئەم خولە: ${Fmt.bytes(cycleUse)}  •  تێچوو: ${Reports.cost(cycleUse)} دینار", style = MaterialTheme.typography.bodySmall)
                    if (d.dataLimitMb > 0) {
                        val left = d.dataLimitMb * 1_048_576L - cycleUse
                        Spacer(Modifier.height(8.dp))
                        LinearBar(cycleUse / (d.dataLimitMb * 1_048_576f), if (left < 0) Red else pal.primary)
                        Text("ماوە: ${if (left > 0) Fmt.bytes(left) else "تەواو بووە"} لە ${d.dataLimitMb} MB", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        item { SectionTitle("ڕێکخستنەکان") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Edit, "ناو", value = d.name.ifBlank { "دانان" }) { dialog = "name" }
                    NavRow(Ic.Person, "پرۆفایلی خێزان", value = d.profile.ifBlank { "هیچ" }, tint = Pink) { dialog = "profile" }
                    ToggleRow(Ic.Check, "ئامێری ناسراو (لیستی سپی)", checked = d.whitelisted, tint = Teal) { c -> upd { it.whitelisted = c } }
                    ToggleRow(Ic.Block, "لیستی ڕەش", "هەمیشە بلۆک، تەنانەت دوای گۆڕینی وشەی نهێنی", d.blacklisted, Red) { c -> upd { it.blacklisted = c } }
                    ToggleRow(Ic.Star, "پێشخستن", "ئەم ئامێرە خێرایی زیاتر وەردەگرێت، ئەوانی تر سنووردار دەکرێن", Prefs.priorityMac == d.mac, Orange) {
                        Prefs.priorityMac = if (it) d.mac else ""
                    }
                }
            }
        }
        item {
            WCard {
                Column {
                    NavRow(Ic.Speed, "سنووری خێرایی", value = if (d.limitKbps > 0) "${d.limitKbps} KB/s" else "بێسنوور", tint = Blue) { dialog = "speed" }
                    NavRow(Ic.Data, "سنووری داتا (بۆ هەر خولێک)", value = if (d.dataLimitMb > 0) "${d.dataLimitMb} MB" else "بێسنوور", tint = Orange) { dialog = "data" }
                    NavRow(Ic.Timer, "سنووری کاتی ڕۆژانە", value = if (d.timeLimitMin > 0) Fmt.minutes(d.timeLimitMin) else "بێسنوور", tint = Pink) { dialog = "time" }
                    NavRow(Ic.Apps, "سنووری کات بۆ ئەپەکان", d.appLimits.ifBlank { "بۆ نموونە TikTok تەنیا ١ کاتژمێر" }, tint = Purple) { dialog = "apps" }
                    NavRow(Ic.Globe, "سایتە بلۆککراوەکان", d.blockedDomains.ifBlank { "هیچ" }, tint = Red) { dialog = "sites" }
                    NavRow(Ic.Gift, "کاتی زیادە (پاداشت)", if (d.bonusDay == Day.today() && d.bonusMin > 0) "ئەمڕۆ +${d.bonusMin} خولەک" else "زیادکردنی کات وەک خەڵات", tint = Green) { dialog = "bonus" }
                    NavRow(Ic.Person, "دۆخی میوان", if (d.guestUntil > 0) "تا ${Fmt.dateTime(d.guestUntil)}" + if (d.guestMb > 0) " • ${d.guestMb} MB" else "" else "کاتی و بە سنووری داتا", tint = Teal) { dialog = "guest" }
                    NavRow(Ic.Bell, "دەنگی بەستنەوە", value = Notifier.soundNames.getOrElse(d.sound) { "" }, tint = Blue) { dialog = "sound" }
                    if (d.type == "laptop" || d.type == "other") NavRow(Ic.Power, "Wake on LAN", "کۆمپیوتەرەکە لە دوورەوە هەڵبکە", tint = Green) {
                        Thread { NetTools.wakeOnLan(d.mac) }.start()
                    }
                }
            }
        }

        // usage charts
        item {
            val hours = Repo.db.deviceHours(mac, Day.today())
            WCard {
                Column {
                    Text("هێڵی کاتی ئەمڕۆ", style = MaterialTheme.typography.titleMedium)
                    Text("چ کاتێک ئینتەرنێتی بەکارهێناوە", style = MaterialTheme.typography.bodySmall)
                    BarChart(hours.map { it / 1_048_576f }, Modifier.padding(top = 8.dp), labels = listOf("0", "", "", "", "", "", "6", "", "", "", "", "", "12", "", "", "", "", "", "18", "", "", "", "", "23"), highlight = Day.hour())
                }
            }
        }
        item {
            val week = Repo.db.deviceDaily(mac, 7)
            WCard {
                Column {
                    Text("٧ ڕۆژی ڕابردوو", style = MaterialTheme.typography.titleMedium)
                    BarChart(week.map { it.second / 1_048_576f }, Modifier.padding(top = 8.dp), labels = week.map { it.first.takeLast(2) }, highlight = week.size - 1)
                }
            }
        }
        item {
            val apps = Repo.db.appMinutes(mac)
            if (apps.isNotEmpty()) WCard {
                Column {
                    Text("کاتی ئەپەکان ئەمڕۆ", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(6.dp))
                    val max = apps.values.maxOrNull() ?: 1
                    apps.entries.sortedByDescending { it.value }.forEachIndexed { i, e ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(e.key, Modifier.width(90.dp), fontSize = 13.sp)
                            LinearBar(e.value / max.toFloat(), accentCycle[i % accentCycle.size], Modifier.weight(1f))
                            Text(" ${e.value}خ", fontSize = 12.sp, color = pal.sub)
                        }
                    }
                }
            }
        }
        item {
            val from = System.currentTimeMillis() - 7 * 86_400_000L
            val cats = Repo.db.categoryCounts(mac, from).entries.sortedByDescending { it.value }.take(6)
            if (cats.isNotEmpty()) WCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Donut(cats.mapIndexed { i, e -> e.value.toFloat() to accentCycle[i % accentCycle.size] }, 110.dp, 18.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text("جۆری سایتەکان", style = MaterialTheme.typography.titleMedium)
                        val total = cats.sumOf { it.value }.coerceAtLeast(1)
                        cats.forEachIndexed { i, e -> Legend(accentCycle[i % accentCycle.size], e.key, "${e.value * 100 / total}%") }
                    }
                }
            }
        }
        item { SectionTitle("زۆرترین ٢٠ سایت (٧ ڕۆژ)", "مێژوو") { nav.go("history/$mac") } }
        item {
            val top = Repo.db.topDomains(mac, System.currentTimeMillis() - 7 * 86_400_000L, 20)
            if (top.isEmpty()) Empty("هێشتا هیچ سایتێک تۆمار نەکراوە")
            else WCard {
                Column {
                    top.forEachIndexed { i, h ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text("${i + 1}", Modifier.width(26.dp), color = pal.sub, fontSize = 12.sp)
                            Text(h.domain, Modifier.weight(1f), maxLines = 1)
                            Tag(h.cat, accentCycle[Lists.categories.indexOf(h.cat).coerceAtLeast(0) % accentCycle.size])
                            Text("  ${h.count}", fontSize = 12.sp, color = pal.sub)
                        }
                    }
                }
            }
        }
        item { SectionTitle("مێژووی بەستنەوە") }
        item {
            val h = Repo.db.connHistory(mac, 15)
            if (h.isEmpty()) Empty("هیچ تۆمارێک نییە")
            else WCard {
                Column {
                    h.forEach { (_, ts, on) ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Tag(if (on) "بەسترایەوە" else "پچڕا", if (on) Green else pal.sub)
                            Spacer(Modifier.width(10.dp))
                            Text(Fmt.dateTime(ts), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
        item {
            SoftButton("سڕینەوەی ئەم ئامێرە لە لیست", Modifier.fillMaxWidth(), Ic.Delete, Red) {
                Repo.db.deleteDevice(mac); Repo.reloadConfig(); nav.back()
            }
        }
    }

    when (dialog) {
        "name" -> InputDialog("ناوی ئامێر", d.name, hint = "بۆ نموونە: مۆبایلی برام", onDismiss = { dialog = "" }) { t -> upd { it.name = t }; dialog = "" }
        "speed" -> InputDialog("سنووری خێرایی (KB/s)", if (d.limitKbps > 0) "${d.limitKbps}" else "", true, "0 = بێسنوور\n250 KB/s ≈ 2 Mbps — بۆ یوتیوبی 480p بەسە", { dialog = "" }) { t -> upd { it.limitKbps = t.toIntOrNull() ?: 0 }; dialog = "" }
        "data" -> InputDialog("سنووری داتا (MB)", if (d.dataLimitMb > 0) "${d.dataLimitMb}" else "", true, "0 = بێسنوور\n5000 = 5 GB. کاتێک تەواو بوو خۆکار بلۆک دەبێت", { dialog = "" }) { t -> upd { it.dataLimitMb = t.toIntOrNull() ?: 0 }; dialog = "" }
        "time" -> InputDialog("سنووری کاتی ڕۆژانە (خولەک)", if (d.timeLimitMin > 0) "${d.timeLimitMin}" else "", true, "0 = بێسنوور\n180 = ٣ کاتژمێر", { dialog = "" }) { t -> upd { it.timeLimitMin = t.toIntOrNull() ?: 0 }; dialog = "" }
        "apps" -> InputDialog("سنووری ئەپەکان", d.appLimits, hint = "TikTok:60;YouTube:90\nئەپەکان: ${Lists.apps.keys.joinToString(", ")}", onDismiss = { dialog = "" }) { t -> upd { it.appLimits = t }; dialog = "" }
        "sites" -> InputDialog("سایتە بلۆککراوەکان", d.blockedDomains, hint = "tiktok.com, TikTok, یاری\nسایت، ناوی ئەپ یان جۆر بنووسە، بە کۆما جیا بکەرەوە", onDismiss = { dialog = "" }) { t -> upd { it.blockedDomains = t }; dialog = "" }
        "bonus" -> ChoiceDialog("کاتی زیادە بۆ ئەمڕۆ", listOf("+15 خولەک", "+30 خولەک", "+60 خولەک", "لابردن"), -1, { dialog = "" }) { i ->
            upd { val add = listOf(15, 30, 60, 0)[i]; it.bonusMin = if (add == 0) 0 else (if (it.bonusDay == Day.today()) it.bonusMin else 0) + add; it.bonusDay = Day.today() }
            dialog = ""
        }
        "guest" -> ChoiceDialog("دۆخی میوان", listOf("١ کاتژمێر • 500 MB", "٣ کاتژمێر • 1 GB", "١ ڕۆژ • 2 GB", "لابردنی دۆخی میوان"), -1, { dialog = "" }) { i ->
            val now = System.currentTimeMillis()
            upd {
                when (i) {
                    0 -> { it.guestUntil = now + 3_600_000L; it.guestMb = 500 }
                    1 -> { it.guestUntil = now + 3 * 3_600_000L; it.guestMb = 1024 }
                    2 -> { it.guestUntil = now + 86_400_000L; it.guestMb = 2048 }
                    else -> { it.guestUntil = 0; it.guestMb = 0 }
                }
            }
            dialog = ""
        }
        "sound" -> ChoiceDialog("دەنگی بەستنەوە", Notifier.soundNames, d.sound, { dialog = "" }) { i -> upd { it.sound = i }; Notifier.tone(i); dialog = "" }
        "profile" -> {
            val profs = listOf("هیچ") + Repo.db.profiles().map { it.name }
            ChoiceDialog("پرۆفایل", profs, profs.indexOf(d.profile.ifBlank { "هیچ" }), { dialog = "" }) { i -> upd { it.profile = if (i == 0) "" else profs[i] }; dialog = "" }
        }
    }
}

@Composable
fun InfoLine(k: String, v: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp)) {
        Text(k, color = pal.sub, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(v, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}
