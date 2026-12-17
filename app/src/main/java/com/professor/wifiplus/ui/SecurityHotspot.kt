package com.professor.wifiplus.ui

import android.content.Intent
import android.graphics.Bitmap
import android.provider.Settings
import androidx.compose.foundation.Image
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.NetEngine
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Reports
import com.professor.wifiplus.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SecurityScreen(nav: Nav) {
    val v by Prefs.version.collectAsState()
    val q by Repo.dnsQueries.collectAsState()
    val b by Repo.dnsBlocked.collectAsState()
    var bigDialog by remember { mutableStateOf("") }
    if (v < 0) return
    val log = Repo.db.events("security", 40)
    ScreenList(S.tr("security"), { nav.back() }) {
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile(Ic.Dns, Blue, "$q", "پرسیاری DNS", Modifier.weight(1f))
                StatTile(Ic.Shield, Red, "$b", "بلۆککراو", Modifier.weight(1f))
            }
        }
        item { SectionTitle("پاراستن") }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Shield, "بلۆکی سایتە مەترسیدارەکان", "ڤایرۆس، فیشینگ و سایتی «UCی بێبەرامبەر»", Prefs.malwareBlock, Red) { Prefs.malwareBlock = it }
                    Divider()
                    ToggleRow(Ic.Block, "بلۆکی ڕێکلام", "بۆ هەموو ئامێرەکانی هۆتسپۆت", Prefs.adBlock, Orange) { Prefs.adBlock = it }
                    Divider()
                    ToggleRow(Ic.Vpn, "بلۆکی VPN و DNSی شاراوە", "OpenVPN، WireGuard، IPSec، DoT", Prefs.blockVpn, Purple) { Prefs.blockVpn = it }
                    Divider()
                    ToggleRow(Ic.Down, "بلۆکی تۆرێنت", "داگرتنی گەورە بە BitTorrent", Prefs.blockTorrent, Teal) { Prefs.blockTorrent = it }
                    Divider()
                    ToggleRow(Ic.Down, "سنووردارکردنی داگرتنی گەورە", "ئەگەر ئامێرێک ١ خولەک بە خێرایی ${Prefs.bigDlTrigger} KB/s دابگرێت، بۆ ١٠ خولەک دەکرێتە ${Prefs.bigDlCap} KB/s", Prefs.bigDlLimit, Orange) { Prefs.bigDlLimit = it }
                    if (Prefs.bigDlLimit) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(bottom = 6.dp)) {
                        SoftButton("دەستپێک: ${Prefs.bigDlTrigger}", color = Orange) { bigDialog = "trigger" }
                        SoftButton("سنوور: ${Prefs.bigDlCap}", color = Orange) { bigDialog = "cap" }
                    }
                    Divider()
                    ToggleRow(Ic.Update, "بلۆکی ئەپدەیتی گەورە", "ئەپدەیتی ویندۆز، یاری و سیستەم لەسەر هۆتسپۆت", Prefs.blockUpdates, Blue) { Prefs.blockUpdates = it }
                    Divider()
                    ToggleRow(Ic.Data, "دۆخی پاشەکەوتی داتا", "خێرایی هەر ئامێرێک بۆ ~1.6 Mbps (بەسە بۆ ڤیدیۆی 480p)", Prefs.dataSaver, Green) { Prefs.dataSaver = it }
                }
            }
        }
        item { SectionTitle("ئاگادارکردنەوەکان") }
        item {
            WCard {
                Column {
                    ToggleRow(Ic.Bell, "ئامێری نوێ", checked = Prefs.newDeviceAlert) { Prefs.newDeviceAlert = it }
                    ToggleRow(Ic.Warn, "ئامێری نەناسراو", "لە دۆخی لیستی سپیدا", Prefs.unknownAlert, Orange) { Prefs.unknownAlert = it }
                    ToggleRow(Ic.Vpn, "ناسینەوەی VPN", checked = Prefs.vpnAlert, tint = Purple) { Prefs.vpnAlert = it }
                }
            }
        }
        item { SectionTitle("تۆماری ئاسایش", "هەموو ڕووداوەکان") { nav.go("events") } }
        if (log.isEmpty()) item { Empty("هیچ ڕووداوێکی ئاسایش نییە ✓") }
        items(log.size) { i ->
            val e = log[i]
            WCard(padding = 12.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(Ic.Warn, Red, 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(e.msg, fontSize = 13.sp)
                        Text(Fmt.dateTime(e.ts), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
    when (bigDialog) {
        "trigger" -> InputDialog("خێرایی دەستپێک (KB/s)", "${Prefs.bigDlTrigger}", true, "1500 KB/s ≈ 12 Mbps", { bigDialog = "" }) { Prefs.bigDlTrigger = (it.toIntOrNull() ?: 1500).coerceAtLeast(100); bigDialog = "" }
        "cap" -> InputDialog("سنووری خێرایی (KB/s)", "${Prefs.bigDlCap}", true, "300 KB/s ≈ 2.4 Mbps", { bigDialog = "" }) { Prefs.bigDlCap = (it.toIntOrNull() ?: 300).coerceAtLeast(50); bigDialog = "" }
    }
}

fun qrBitmap(text: String, size: Int = 512): Bitmap? = try {
    val m = QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size)
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.RGB_565)
    for (x in 0 until size) for (y in 0 until size) bmp.setPixel(x, y, if (m[x, y]) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
    bmp
} catch (_: Exception) { null }

fun wifiQrText(ssid: String, pass: String): String {
    fun esc(s: String) = s.replace("\\", "\\\\").replace(";", "\\;").replace(",", "\\,").replace(":", "\\:").replace("\"", "\\\"")
    return if (pass.isBlank()) "WIFI:T:nopass;S:${esc(ssid)};;" else "WIFI:T:WPA;S:${esc(ssid)};P:${esc(pass)};;"
}

@Composable
fun HotspotScreen(nav: Nav) {
    val ctx = LocalContext.current
    val iface by Repo.iface.collectAsState()
    val apOn by Repo.hotspotOn.collectAsState()
    val root by Repo.rootOk.collectAsState()
    val v by Prefs.version.collectAsState()
    var ssid by remember { mutableStateOf(Prefs.hsSsid) }
    var pass by remember { mutableStateOf(Prefs.hsPass) }
    var show by remember { mutableStateOf(false) }
    var msg by remember { mutableStateOf("") }
    var dialog by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    if (v < 0) return
    var secNow by remember { mutableStateOf(-2) }
    androidx.compose.runtime.LaunchedEffect(iface) { secNow = if (root == true) withContext(Dispatchers.IO) { NetEngine.hotspotSecurity() } else -1 }
    val qr = remember(ssid, pass) { qrBitmap(wifiQrText(ssid, pass)) }
    val strength = Reports.strength(pass)
    val strengthColor = listOf(Red, Red, Orange, Teal, Green)[strength]

    ScreenList(S.tr("hotspot"), { nav.back() }) {
        item {
            WCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconBadge(if (apOn) Ic.Hotspot else Ic.WifiOff, if (apOn) Green else Red, 54.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(if (apOn) "هۆتسپۆت چالاکە" else "هۆتسپۆت کوژاوەتەوە", style = MaterialTheme.typography.titleLarge)
                        Text(if (iface != null) "ڕووکار: $iface" else if (apOn) "ڕووت نییە بۆیە ئامێرەکان نابینرێن" else "هەڵیبکە بۆ بینینی ئامێرەکان", style = MaterialTheme.typography.bodySmall)
                        if (secNow >= -1) Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Tag("پاراستن: ${NetEngine.securityName(secNow)}", when (secNow) { 0 -> Red; 1 -> Orange; 2, 3 -> Green; else -> pal.sub })
                            if (secNow == 1) Tag("WPA3 پێشنیار دەکرێت", Teal)
                        }
                    }
                }
            }
        }
        item {
            WCard {
                Column {
                    OutlinedTextField(ssid, { ssid = it }, Modifier.fillMaxWidth(), label = { Text("ناوی تۆڕ (SSID)") }, singleLine = true)
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("وشەی نهێنی") }, singleLine = true,
                        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                        trailingIcon = { Icon(if (show) Ic.EyeOff else Ic.Eye, null, Modifier.clip(RoundedCornerShape(50)).clickable { show = !show }.padding(4.dp)) })
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        LinearBar((strength + 1) / 5f, strengthColor, Modifier.weight(1f))
                        Spacer(Modifier.width(8.dp))
                        Text(listOf("زۆر لاواز", "لاواز", "مامناوەند", "باش", "بەهێز")[strength], color = strengthColor, fontSize = 12.sp)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("وشەی نهێنیی بەهێز", icon = Ic.Key) { pass = Reports.genPassword(); show = true }
                        SoftButton(if (show) "شاردنەوە" else "پیشاندان", icon = if (show) Ic.EyeOff else Ic.Eye, color = pal.sub) { show = !show }
                    }
                    Spacer(Modifier.height(12.dp))
                    Text("باند", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Chips(listOf("2.4 GHz", "5 GHz", "خۆکار"), when (Prefs.hsBand) { 5 -> 1; 0 -> 2; else -> 0 }) { Prefs.hsBand = listOf(2, 5, 0)[it] }
                    Text("2.4GHz دوورتر دەگات، 5GHz خێراترە بەڵام دووری کەمترە.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(12.dp))
                    Text("جۆری پاراستن", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    Chips(listOf("WPA2", "WPA2/WPA3", "WPA3"), listOf("wpa2", "wpa3_transition", "wpa3").indexOf(Prefs.hsSecurity).coerceAtLeast(0)) {
                        Prefs.hsSecurity = listOf("wpa2", "wpa3_transition", "wpa3")[it]
                    }
                    Text("WPA3 پارێزراوترە، بەڵام ئامێرە کۆنەکان پشتیوانی ناکەن. WPA2/WPA3 هەردووکیان قبووڵ دەکات.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 4.dp))
                    Spacer(Modifier.height(14.dp))
                    PrimaryButton("پاشەکەوت و هەڵکردن", Modifier.fillMaxWidth(), Ic.Power, Green) {
                        Prefs.hsSsid = ssid; Prefs.hsPass = pass; Prefs.lastPassChange = System.currentTimeMillis()
                        if (root != true) { msg = "پێویستی بە ڕووتە"; return@PrimaryButton }
                        scope.launch {
                            val r = withContext(Dispatchers.IO) {
                                if (iface != null) { NetEngine.stopHotspot(); Thread.sleep(1500) }
                                NetEngine.startHotspot(ssid, pass, Prefs.hsBand)
                            }
                            msg = if (r.contains("rror") || r.contains("nknown")) "سیستەمەکەت ڕێگە بەم فەرمانە نادات. لە ڕێکخستنەکانی مۆبایلەوە هەڵیبکە." else "نێردرا ✓ (چەند چرکەیەک چاوەڕێ بکە)"
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoftButton("کوژاندنەوە", Modifier.weight(1f), Ic.Power, Red) { scope.launch(Dispatchers.IO) { NetEngine.stopHotspot() } }
                        SoftButton("ڕێکخستنی سیستەم", Modifier.weight(1f), Ic.Settings, pal.sub) {
                            try { ctx.startActivity(Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                            catch (_: Exception) { try { ctx.startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} }
                        }
                    }
                    if (msg.isNotBlank()) Text(msg, color = pal.primary, fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp))
                    Text("تێبینی: هەڵکردن و گۆڕینی وشەی نهێنی بە ڕووت تاقیکارییە و لەسەر هەموو مۆبایلێک کار ناکات. ئەگەر کاری نەکرد، دوگمەی «ڕێکخستنی سیستەم» بەکاربهێنە.",
                        style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 8.dp))
                }
            }
        }
        item {
            WCard {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Text("QR کۆد بۆ بەستنەوە", style = MaterialTheme.typography.titleMedium)
                    Text("بە کامێرای مۆبایلەکەی تر سکانی بکە — پێویست بە نووسینی وشەی نهێنی ناکات", style = MaterialTheme.typography.bodySmall)
                    Spacer(Modifier.height(10.dp))
                    if (qr != null) Box(Modifier.clip(RoundedCornerShape(18.dp)).background(Color.White).padding(12.dp)) {
                        Image(qr.asImageBitmap(), null, Modifier.size(210.dp))
                    }
                }
            }
        }
        item { SectionTitle("خۆکاری") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Schedule, "خشتەی هەڵکردن و کوژاندنەوە", value = "${Fmt.clock(Prefs.scheduleOn)} - ${Fmt.clock(Prefs.scheduleOff)}", tint = Blue) { dialog = "sched" }
                    NavRow(Ic.Timer, "کوژاندنەوە کاتێک کەس بەستراو نییە", value = if (Prefs.autoOffIdleMin > 0) "${Prefs.autoOffIdleMin} خولەک" else "کوژاوە", tint = Orange) { dialog = "idle" }
                    ToggleRow(Ic.Key, "گۆڕینی وشەی نهێنی هەموو هەفتەیەک", "وشە نهێنییە نوێیەکە بۆت دەنێردرێت (ئاگادارکردنەوە/تێلێگرام)", Prefs.autoPassWeekly, Purple) { Prefs.autoPassWeekly = it }
                    ToggleRow(Ic.EyeOff, "شاردنەوەی ناوی تۆڕ", "لە ڕێکخستنی سیستەمی سامسۆنگدا: Mobile Hotspot ← Configure ← Hidden network", Prefs.hsHidden, pal.sub) {
                        Prefs.hsHidden = it
                        try { ctx.startActivity(Intent().setClassName("com.android.settings", "com.android.settings.TetherSettings").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
                    }
                }
            }
        }
        item { SectionTitle("مێژووی هۆتسپۆت") }
        item {
            val h = Repo.db.hotspotHistory(20)
            if (h.isEmpty()) Empty("هیچ تۆمارێک نییە")
            else WCard {
                Column {
                    h.forEach { (ts, on) ->
                        Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                            Tag(if (on) "هەڵکرا" else "کوژایەوە", if (on) Green else Red)
                            Spacer(Modifier.width(10.dp))
                            Text(Fmt.dateTime(ts), fontSize = 13.sp)
                        }
                    }
                }
            }
        }
    }

    when (dialog) {
        "sched" -> InputDialog("خشتە", if (Prefs.scheduleOn >= 0) "${Fmt.clock(Prefs.scheduleOn)}-${Fmt.clock(Prefs.scheduleOff)}" else "", hint = "08:00-23:30\nبە بەتاڵی بیهێڵەرەوە بۆ لابردن", onDismiss = { dialog = "" }) { t ->
            Prefs.scheduleOn = parseClock(t.substringBefore('-')); Prefs.scheduleOff = parseClock(t.substringAfter('-', "")); dialog = ""
        }
        "idle" -> InputDialog("کوژاندنەوە دوای (خولەک)", "${Prefs.autoOffIdleMin}", true, "0 = کوژاوە", { dialog = "" }) { Prefs.autoOffIdleMin = it.toIntOrNull() ?: 0; dialog = "" }
    }
}
