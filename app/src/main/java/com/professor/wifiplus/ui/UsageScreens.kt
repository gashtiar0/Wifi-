package com.professor.wifiplus.ui

import android.app.usage.NetworkStats
import android.app.usage.NetworkStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.os.BatteryManager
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Day
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Lists
import com.professor.wifiplus.NetEngine
import com.professor.wifiplus.NetTools
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Reports
import com.professor.wifiplus.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

// ---------------- signal ----------------
@Composable
fun SignalScreen(nav: Nav) {
    val ctx = LocalContext.current
    var cell by remember { mutableStateOf<NetTools.Cell?>(null) }
    var room by remember { mutableStateOf("") }
    var refresh by remember { mutableIntStateOf(0) }
    var saving by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) { while (true) { cell = withContext(Dispatchers.IO) { NetTools.cell(ctx) }; delay(2000) } }
    val hist = remember(refresh) { Repo.db.signals(null, System.currentTimeMillis() - 86_400_000L, 120) }
    val rooms = remember(refresh) { Repo.db.roomSignals() }

    ScreenList(S.tr("signal"), { nav.back() }) {
        item {
            val c = cell
            WCard {
                if (c == null) Text("زانیاری ئیشارەت بەردەست نییە. ڕێگەی شوێن (Location) بە ئەپەکە بدە.", color = pal.sub)
                else Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    val q = signalQuality(c.dbm)
                    ProgressRing(((c.dbm + 130) / 60f).coerceIn(0f, 1f), 170.dp, 14.dp, q.second) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("${c.dbm}", fontSize = 40.sp, style = MaterialTheme.typography.headlineLarge)
                            Text("dBm", color = pal.sub)
                            Tag(q.first, q.second)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                    InfoLine("جۆری تۆڕ", c.type)
                    InfoLine("کۆمپانیا", c.operator)
                    c.rsrq?.let { InfoLine("RSRQ", "$it dB") }
                    c.sinr?.let { InfoLine("SINR", "$it dB") }
                    c.band?.takeIf { it > 0 }?.let { InfoLine("باند", "B$it ${Lists.bandFreq(it)}") }
                    c.earfcn?.let { InfoLine("EARFCN", "$it") }
                    c.pci?.let { InfoLine("PCI", "$it") }
                    c.ci?.let { InfoLine("ژمارەی تاوەر (CI)", "$it" + if (it > 255) "  (eNB ${it / 256})" else "") }
                    c.tac?.let { InfoLine("TAC", "$it") }
                    c.distanceM?.let { InfoLine("دووری لە تاوەر (نزیکەیی)", if (it < 1000) "$it m" else "${Fmt.num(it / 1000.0)} km") }
                }
            }
        }
        item {
            WCard {
                Column {
                    Text("هێزی ئیشارەت (٢٤ کاتژمێر)", style = MaterialTheme.typography.titleMedium)
                    LineChart(hist.map { (it.dbm + 140).toFloat() }, Modifier.padding(top = 8.dp), color = Orange)
                    Text("هەتا بەرزتر بێت باشترە. هەر خولەکێک تۆمار دەکرێت.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { SectionTitle("نەخشەی ئیشارەتی ماڵەکەت") }
        item {
            WCard {
                Column {
                    Text("بڕۆ بۆ هەر ژوورێک، ناوەکەی بنووسە و تۆماری بکە. پاشان باشترین شوێن بۆ مۆبایلەکەت دەبینیت.", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(room, { room = it }, Modifier.fillMaxWidth(), placeholder = { Text("بۆ نموونە: ژووری نووستن") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    PrimaryButton(if (saving) "تۆمارکردن…" else "تۆمارکردنی ئیشارەتی ئێرە", Modifier.fillMaxWidth(), Ic.Signal) {
                        if (room.isBlank() || saving) return@PrimaryButton
                        saving = true
                        scope.launch {
                            withContext(Dispatchers.IO) {
                                repeat(5) { NetTools.cell(ctx)?.let { Repo.db.addSignal(it.dbm, it.type, room.trim()) }; Thread.sleep(1000) }
                            }
                            saving = false; refresh++
                        }
                    }
                }
            }
        }
        if (rooms.isNotEmpty()) item {
            WCard {
                Column {
                    rooms.forEachIndexed { i, (name, dbm) ->
                        val q = signalQuality(dbm)
                        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(if (i == 0) "🏆" else "${i + 1}", Modifier.width(30.dp))
                            Text(name, Modifier.weight(1f))
                            Tag("$dbm dBm • ${q.first}", q.second)
                        }
                    }
                }
            }
        }
    }
}

fun signalQuality(dbm: Int) = when {
    dbm >= -85 -> "نایاب" to Green
    dbm >= -95 -> "باش" to Teal
    dbm >= -105 -> "مامناوەند" to Orange
    else -> "لاواز" to Red
}

// ---------------- usage ----------------
fun systemMobileBytes(ctx: Context, start: Long, end: Long): Long? = try {
    val nsm = ctx.getSystemService(NetworkStatsManager::class.java)
    @Suppress("DEPRECATION")
    val b = nsm.querySummaryForDevice(ConnectivityManager.TYPE_MOBILE, null, start, end)
    b.rxBytes + b.txBytes
} catch (_: Throwable) { null }

fun dayMillis(day: String): Long = try { SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(day)!!.time } catch (_: Exception) { 0L }

@Composable
fun UsageScreen(nav: Nav) {
    val ctx = LocalContext.current
    val v by Prefs.version.collectAsState()
    var dialog by remember { mutableStateOf("") }
    if (v < 0) return
    val cycleStart = Day.cycleStart(Prefs.cycleDay)
    val start = dayMillis(cycleStart)
    val sys = remember(v) { systemMobileBytes(ctx, start, System.currentTimeMillis()) }
    val used = sys ?: Repo.db.mobileBetween(cycleStart)
    val plan = Prefs.planGb * 1_073_741_824L
    val next = Day.nextCycle(Prefs.cycleDay)
    val daysLeft = ((next.timeInMillis - System.currentTimeMillis()) / 86_400_000L).toInt() + 1
    val daysUsed = ((System.currentTimeMillis() - start) / 86_400_000.0).coerceAtLeast(0.5)
    val perDay = used / daysUsed
    val forecast = (used + perDay * daysLeft).toLong()
    val finishDays = if (plan > 0 && perDay > 0) ((plan - used) / perDay).toInt() else -1
    val prevStart = Calendar.getInstance().apply { timeInMillis = start; add(Calendar.MONTH, -1) }.timeInMillis
    val prev = remember(v) { systemMobileBytes(ctx, prevStart, start) }
    val days = Repo.db.mobileDays(30)
    val hours = Repo.db.mobileHourProfile(14)

    ScreenList(S.tr("usage"), { nav.back() }) {
        item {
            WCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing(if (plan > 0) used.toFloat() / plan else 0f, 120.dp, 12.dp, if (plan > 0 && used > plan * 0.9) Red else pal.primary) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(if (plan > 0) "${used * 100 / plan}%" else "—", style = MaterialTheme.typography.titleLarge)
                            Text("بەکارهاتوو", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Fmt.bytes(used), style = MaterialTheme.typography.headlineMedium)
                        Text(if (plan > 0) "لە ${Prefs.planGb} GB" else "پاکێجەکەت دیاری بکە", style = MaterialTheme.typography.bodySmall)
                        if (plan > 0) Text("ماوە: ${Fmt.bytes((plan - used).coerceAtLeast(0))}", color = Green, fontSize = 13.sp)
                        Text("نوێبوونەوە: $daysLeft ڕۆژی تر", style = MaterialTheme.typography.bodySmall)
                        Text(if (sys != null) "سەرچاوە: سیستەمی ئەندرۆید" else "سەرچاوە: Wifi+ (لە کاتی دابەزاندنەوە)", style = MaterialTheme.typography.labelSmall)
                    }
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Trend, Orange, Fmt.bytes(perDay.toLong()), "تێکڕای ڕۆژانە", Modifier.weight(1f))
                StatTile(Ic.Chart, Purple, Fmt.bytes(forecast), "پێشبینی خول", Modifier.weight(1f))
            }
        }
        if (plan > 0) item {
            WCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(if (finishDays in 0 until daysLeft) Ic.Warn else Ic.Check, if (finishDays in 0 until daysLeft) Red else Green)
                    Spacer(Modifier.width(12.dp))
                    Text(
                        if (finishDays in 0 until daysLeft) "بەم شێوەیە بەکارهێنان، داتاکەت لە ماوەی $finishDays ڕۆژدا تەواو دەبێت، پێش نوێبوونەوە."
                        else "بەم شێوەیە بەکارهێنان، داتاکەت تا نوێبوونەوە بەس دەکات.", fontSize = 14.sp
                    )
                }
            }
        }
        if (prev != null) item {
            WCard {
                Column {
                    Text("بەراوردی مانگەکان", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(8.dp))
                    val mx = maxOf(prev, used).coerceAtLeast(1)
                    Text("ئەم خولە: ${Fmt.bytes(used)}", fontSize = 13.sp); LinearBar(used.toFloat() / mx, pal.primary, Modifier.padding(vertical = 4.dp))
                    Text("خولی پێشوو: ${Fmt.bytes(prev)}", fontSize = 13.sp); LinearBar(prev.toFloat() / mx, pal.sub, Modifier.padding(vertical = 4.dp))
                    val diff = if (prev > 0) ((used - prev) * 100 / prev) else 0L
                    Text(if (diff >= 0) "$diff% زیاتر" else "${-diff}% کەمتر", color = if (diff > 0) Red else Green, fontSize = 13.sp)
                }
            }
        }
        item {
            WCard {
                Column {
                    Text("٣٠ ڕۆژی ڕابردوو", style = MaterialTheme.typography.titleMedium)
                    BarChart(days.map { it.second / 1_048_576f }, Modifier.padding(top = 8.dp), highlight = days.size - 1)
                }
            }
        }
        item {
            val maxH = hours.indices.maxByOrNull { hours[it] } ?: 0
            WCard {
                Column {
                    Text("ئاماری کاتژمێرەکان", style = MaterialTheme.typography.titleMedium)
                    Text("زۆرترین بەکارهێنان: کاتژمێر $maxH:00", style = MaterialTheme.typography.bodySmall)
                    BarChart(hours.map { it / 1_048_576f }, Modifier.padding(top = 8.dp), labels = listOf("0", "", "", "", "", "", "6", "", "", "", "", "", "12", "", "", "", "", "", "18", "", "", "", "", "23"), highlight = maxH)
                }
            }
        }
        item { SectionTitle("ڕێکخستنی پاکێج") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Data, "قەبارەی پاکێج", value = if (Prefs.planGb > 0) "${Prefs.planGb} GB" else "دیاری نەکراوە", tint = Orange) { dialog = "plan" }
                    NavRow(Ic.Schedule, "ڕۆژی نوێبوونەوە", value = "${Prefs.cycleDay}ی مانگ", tint = Blue) { dialog = "cycle" }
                    NavRow(Ic.Gift, "نرخی هەر گیگایەک", value = "${Prefs.costPerGb} دینار", tint = Green) { dialog = "cost" }
                    NavRow(Ic.Bell, "ئاگادارکردنەوە لە", value = "${Prefs.monthlyAlertPct}%", tint = Red) { dialog = "pct" }
                    NavRow(Ic.Warn, "بەکارهێنانی نائاسایی", "ئاگادارکردنەوە ئەگەر لە یەک کاتژمێردا زیاتر لەمە بەکاربێت", "${Prefs.unusualMbPerHour} MB", tint = Pink) { dialog = "unusual" }
                }
            }
        }
        item { SoftButton("تێچووی هەر ئامێرێک ←", Modifier.fillMaxWidth(), Ic.Chart) { nav.go("reports") } }
    }

    when (dialog) {
        "plan" -> InputDialog("قەبارەی پاکێج (GB)", "${Prefs.planGb}", true, "0 = بێسنوور", { dialog = "" }) { Prefs.planGb = it.toIntOrNull() ?: 0; dialog = "" }
        "cycle" -> InputDialog("ڕۆژی نوێبوونەوە (1-28)", "${Prefs.cycleDay}", true, onDismiss = { dialog = "" }) { Prefs.cycleDay = (it.toIntOrNull() ?: 1).coerceIn(1, 28); dialog = "" }
        "cost" -> InputDialog("نرخی هەر گیگایەک (دینار)", "${Prefs.costPerGb}", true, onDismiss = { dialog = "" }) { Prefs.costPerGb = it.toIntOrNull() ?: 0; dialog = "" }
        "pct" -> InputDialog("ئاگادارکردنەوە لە چەند %", "${Prefs.monthlyAlertPct}", true, onDismiss = { dialog = "" }) { Prefs.monthlyAlertPct = (it.toIntOrNull() ?: 80).coerceIn(1, 100); dialog = "" }
        "unusual" -> InputDialog("سنووری کاتژمێرێک (MB)", "${Prefs.unusualMbPerHour}", true, "0 = کوژاوە", { dialog = "" }) { Prefs.unusualMbPerHour = it.toIntOrNull() ?: 0; dialog = "" }
    }
}

// ---------------- phone apps ----------------
data class AppUse(val uid: Int, val name: String, val bytes: Long)

fun appUsage(ctx: Context, start: Long): List<AppUse> {
    val res = HashMap<Int, Long>()
    try {
        val nsm = ctx.getSystemService(NetworkStatsManager::class.java)
        @Suppress("DEPRECATION")
        val st = nsm.querySummary(ConnectivityManager.TYPE_MOBILE, null, start, System.currentTimeMillis())
        val b = NetworkStats.Bucket()
        while (st.hasNextBucket()) { st.getNextBucket(b); res[b.uid] = (res[b.uid] ?: 0L) + b.rxBytes + b.txBytes }
        st.close()
    } catch (_: Throwable) {}
    val pm = ctx.packageManager
    return res.map { (uid, bytes) ->
        val name = when (uid) {
            -5 -> "Hotspot (ئامێرەکانی تر)"
            -4 -> "ئەپە سڕاوەکان"
            1000 -> "سیستەمی ئەندرۆید"
            0 -> "Root"
            else -> try {
                val pkg = pm.getPackagesForUid(uid)?.firstOrNull()
                if (pkg != null) pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() else "UID $uid"
            } catch (_: Exception) { "UID $uid" }
        }
        AppUse(uid, name, bytes)
    }.sortedByDescending { it.bytes }
}

@Composable
fun AppsScreen(nav: Nav) {
    val ctx = LocalContext.current
    var list by remember { mutableStateOf<List<AppUse>?>(null) }
    var fw by remember { mutableStateOf(Prefs.sp.getStringSet("fwUids", emptySet())?.toSet() ?: emptySet()) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(Unit) {
        list = withContext(Dispatchers.IO) {
            if (Repo.rootOk.value == true) NetEngine.grantUsageAccess(ctx.packageName)
            appUsage(ctx, dayMillis(Day.cycleStart(Prefs.cycleDay)))
        }
    }
    ScreenList(S.tr("apps"), { nav.back() }) {
        item {
            WCard {
                Text("ئەم لیستە ئەوە پیشان دەدات کام ئەپ لەم خولەدا زۆرترین داتای مۆبایلی بەکارهێناوە. بە کوژاندنەوەی سویچەکە، ئەو ئەپە ناتوانێت داتای مۆبایل بەکاربهێنێت (فایەروۆڵ).",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
        val l = list
        if (l == null) item { Empty("بارکردن…") }
        else if (l.isEmpty()) item { Empty("زانیاری بەردەست نییە. ڕێگەی Usage access بدە بە Wifi+.") }
        else {
            val max = l.firstOrNull()?.bytes?.coerceAtLeast(1) ?: 1
            items(l.size.coerceAtMost(60)) { i ->
                val a = l[i]
                WCard(padding = 12.dp) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(a.name, style = MaterialTheme.typography.titleSmall, maxLines = 1)
                                Text(Fmt.bytes(a.bytes) + " • ${Reports.cost(a.bytes)} دینار", style = MaterialTheme.typography.bodySmall)
                            }
                            if (a.uid >= 10000) androidx.compose.material3.Switch(!fw.contains("${a.uid}"), { allow ->
                                val s = fw.toMutableSet(); if (allow) s.remove("${a.uid}") else s.add("${a.uid}")
                                fw = s; Prefs.sp.edit().putStringSet("fwUids", s).apply()
                                scope.launch(Dispatchers.IO) { NetEngine.applyAppFirewall(s.mapNotNull { it.toIntOrNull() }.toSet()) }
                            })
                        }
                        LinearBar(a.bytes.toFloat() / max, accentCycle[i % accentCycle.size], Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }
}

// ---------------- phone health ----------------
@Composable
fun HealthScreen(nav: Nav) {
    val ctx = LocalContext.current
    var tick by remember { mutableIntStateOf(0) }
    var cpu by remember { mutableStateOf(0f) }
    var dialog by remember { mutableStateOf(false) }
    val v by Prefs.version.collectAsState()
    LaunchedEffect(Unit) { while (true) { cpu = withContext(Dispatchers.IO) { NetEngine.deviceTemp() }; tick++; delay(3000) } }
    if (tick < 0 || v < 0) return
    val bat = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    val level = bat?.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) ?: 0
    val temp = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f
    val volt = bat?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0
    val health = when (bat?.getIntExtra(BatteryManager.EXTRA_HEALTH, 0)) {
        BatteryManager.BATTERY_HEALTH_GOOD -> "باش"
        BatteryManager.BATTERY_HEALTH_OVERHEAT -> "زۆر گەرم"
        BatteryManager.BATTERY_HEALTH_DEAD -> "تێکچووە"
        BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "ڤۆڵتی زۆر"
        BatteryManager.BATTERY_HEALTH_COLD -> "سارد"
        else -> "نەزانراو"
    }
    val plugged = (bat?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0

    ScreenList(S.tr("health"), { nav.back() }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Battery, Green, "$level%", if (plugged) "پاتری • شەحن دەبێت" else "پاتری", Modifier.weight(1f))
                StatTile(Ic.Temp, if (temp >= Prefs.tempLimit) Red else Orange, "${Fmt.num(temp.toDouble())}°", "گەرمی پاتری", Modifier.weight(1f))
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Check, Teal, health, "تەندروستی", Modifier.weight(1f))
                StatTile(Ic.Bolt, Purple, "${Fmt.num(volt / 1000.0, 2)}V", "ڤۆڵت", Modifier.weight(1f))
            }
        }
        if (cpu > 0) item { StatTile(Ic.Temp, Pink, "${Fmt.num(cpu.toDouble())}°", "گەرمی پرۆسێسەر") }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Power, "کوژاندنەوەی خۆکاری هۆتسپۆت", "کاتێک مۆبایلەکە زۆر گەرم دەبێت", Prefs.thermalOff, Red) { Prefs.thermalOff = it }
                    NavRow(Ic.Temp, "سنووری گەرمی", value = "${Prefs.tempLimit}°C", tint = Orange) { dialog = true }
                }
            }
        }
        item {
            WCard {
                Text("ئامۆژگاری: هۆتسپۆت مۆبایل گەرم دەکات. لە کاتی شەحنکردندا بەکارهێنانی زۆر زیان بە پاتری دەگەیەنێت. مۆبایلەکە لە شوێنێکی فێنک دابنێ و کەیسەکەی لابە.",
                    style = MaterialTheme.typography.bodySmall)
            }
        }
    }
    if (dialog) InputDialog("سنووری گەرمی (°C)", "${Prefs.tempLimit}", true, onDismiss = { dialog = false }) { Prefs.tempLimit = (it.toIntOrNull() ?: 45).coerceIn(30, 70); dialog = false }
}
