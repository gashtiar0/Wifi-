package com.professor.wifiplus.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.Day
import com.professor.wifiplus.Fmt
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Repo

@Composable
fun MoreScreen(nav: Nav) {
    val devices by Repo.devices.collectAsState()
    val iface by Repo.iface.collectAsState()
    val apOn by Repo.hotspotOn.collectAsState()
    val root by Repo.rootOk.collectAsState()
    val speeds = Repo.db.speeds(1)

    ScreenList(S.tr("more")) {
        item {
            Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp)).background(Color(0xFF1B1B3A)).padding(20.dp)) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Box(Modifier.size(72.dp).clip(CircleShape).background(pal.primary), contentAlignment = Alignment.Center) {
                        Icon(Ic.Hotspot, null, tint = Color.White, modifier = Modifier.size(38.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(Prefs.hsSsid.ifBlank { "Wifi+" }, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Text(
                        (if (apOn) "هۆتسپۆت چالاکە • $iface" else "هۆتسپۆت کوژاوەتەوە") + " • " + (if (root == true) "ڕووت ✓" else "بێ ڕووت"),
                        color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp
                    )
                    Spacer(Modifier.height(16.dp))
                    Row(Modifier.fillMaxWidth()) {
                        HeaderStat("${devices.size}", "ئامێر", Modifier.weight(1f))
                        HeaderStat(Fmt.bytes(Repo.db.mobileBetween(Day.cycleStart(Prefs.cycleDay))), "ئەم خولە", Modifier.weight(1f))
                        HeaderStat(speeds.firstOrNull()?.let { "${Fmt.num(it.down, 0)}" } ?: "—", "Mbps", Modifier.weight(1f))
                    }
                }
            }
        }
        item { SectionTitle("تۆڕ") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Rocket, "ڕێکخستنی ئینتەرنێت", "باشترین ڕێکخستن بە یەک دەست لێدان", tint = pal.primary) { nav.go("optimize") }
                    NavRow(Ic.Hotspot, S.tr("hotspot"), "هەڵکردن، وشەی نهێنی، QR، خشتە، باند", tint = Green) { nav.go("hotspot") }
                    NavRow(Ic.Speed, S.tr("speed"), "Download، Upload، Ping، Jitter و مێژوو", tint = Blue) { nav.go("speed") }
                    NavRow(Ic.Dns, S.tr("dns"), "خێراترین DNS بدۆزەرەوە و دایبنێ", tint = Teal) { nav.go("dns") }
                    NavRow(Ic.Signal, S.tr("signal"), "هێزی ئیشارەت، تاوەر و باشترین شوێن", tint = Orange) { nav.go("signal") }
                    NavRow(Ic.Tools, S.tr("tools"), "Ping، Traceroute، پۆرت، IP، Wake on LAN", tint = Purple) { nav.go("tools") }
                }
            }
        }
        item { SectionTitle("بەکارهێنان") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Data, S.tr("usage"), "پاکێج، پێشبینی، ئاگادارکردنەوە", tint = Orange) { nav.go("usage") }
                    NavRow(Ic.Apps, S.tr("apps"), "داتای ئەپەکان و فایەروۆڵ", tint = Pink) { nav.go("apps") }
                    NavRow(Ic.Chart, S.tr("reports"), "ڕاپۆرتی هەفتانە، PDF، تێچوو", tint = Blue) { nav.go("reports") }
                    NavRow(Ic.History, S.tr("history"), "گەڕان لە سایتەکانی هەموو ئامێرەکان", tint = Teal) { nav.go("history") }
                    NavRow(Ic.Battery, S.tr("health"), "گەرمی و پاتری لە کاتی هۆتسپۆت", tint = Green) { nav.go("health") }
                }
            }
        }
        item { SectionTitle("پاراستن و ڕێکخستن") }
        item {
            WCard {
                Column {
                    NavRow(Ic.Shield, S.tr("security"), "فایەروۆڵ، VPN، ڕێکلام، تۆماری ئاسایش", tint = Red) { nav.go("security") }
                    NavRow(Ic.Send, S.tr("telegram"), "کۆنترۆڵ لە دوورەوە و ڕاپۆرتی ڕۆژانە", tint = Blue) { nav.go("telegram") }
                    NavRow(Ic.NetCheck, "پشکنینی کێشە", "ئەگەر شتێک کار ناکات", tint = Orange) { nav.go("diag") }
                    NavRow(Ic.Settings, S.tr("settings"), "ڕووکار، زمان، قوفڵ، پاشەکەوت", tint = pal.sub) { nav.go("settings") }
                    NavRow(Ic.Info, S.tr("about"), "گەشتیار یوسف و تیمی پرۆفیسۆر", tint = pal.primary) { nav.go("about") }
                }
            }
        }
    }
}

@Composable
fun HeaderStat(value: String, label: String, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, textAlign = TextAlign.Center)
        Text(label, color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
    }
}
