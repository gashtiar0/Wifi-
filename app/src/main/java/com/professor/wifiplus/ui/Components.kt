package com.professor.wifiplus.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.MaterialTheme

/** All icons in one place. */
object Ic {
    val Home = Icons.Rounded.Home
    val Devices = Icons.Rounded.Devices
    val Add = Icons.Rounded.Add
    val Family = Icons.Rounded.FamilyRestroom
    val More = Icons.Rounded.GridView
    val Speed = Icons.Rounded.Speed
    val Dns = Icons.Rounded.Dns
    val Signal = Icons.Rounded.SignalCellularAlt
    val Data = Icons.Rounded.DataUsage
    val Tools = Icons.Rounded.Build
    val Shield = Icons.Rounded.Shield
    val Hotspot = Icons.Rounded.WifiTethering
    val Wifi = Icons.Rounded.Wifi
    val WifiOff = Icons.Rounded.WifiOff
    val Settings = Icons.Rounded.Settings
    val Send = Icons.Rounded.Send
    val Chart = Icons.Rounded.BarChart
    val Info = Icons.Rounded.Info
    val Search = Icons.Rounded.Search
    val Block = Icons.Rounded.Block
    val Check = Icons.Rounded.CheckCircle
    val Lock = Icons.Rounded.Lock
    val Timer = Icons.Rounded.Timer
    val Bed = Icons.Rounded.Bedtime
    val School = Icons.Rounded.School
    val Phone = Icons.Rounded.Smartphone
    val Laptop = Icons.Rounded.Laptop
    val Tv = Icons.Rounded.Tv
    val Tablet = Icons.Rounded.Tablet
    val Game = Icons.Rounded.SportsEsports
    val Print = Icons.Rounded.Print
    val Other = Icons.Rounded.DevicesOther
    val Back = Icons.AutoMirrored.Rounded.ArrowBack
    val Chevron = Icons.Rounded.ChevronLeft
    val Bell = Icons.Rounded.Notifications
    val Edit = Icons.Rounded.Edit
    val Delete = Icons.Rounded.Delete
    val Play = Icons.Rounded.PlayArrow
    val Pause = Icons.Rounded.Pause
    val Refresh = Icons.Rounded.Refresh
    val Down = Icons.Rounded.Download
    val Up = Icons.Rounded.Upload
    val Bolt = Icons.Rounded.Bolt
    val Globe = Icons.Rounded.Public
    val History = Icons.Rounded.History
    val Qr = Icons.Rounded.QrCode
    val Key = Icons.Rounded.VpnKey
    val Temp = Icons.Rounded.Thermostat
    val Battery = Icons.Rounded.BatteryFull
    val Warn = Icons.Rounded.Warning
    val Close = Icons.Rounded.Close
    val Star = Icons.Rounded.Star
    val Gift = Icons.Rounded.CardGiftcard
    val Vpn = Icons.Rounded.VpnLock
    val Finger = Icons.Rounded.Fingerprint
    val Update = Icons.Rounded.SystemUpdate
    val Mic = Icons.Rounded.Mic
    val Palette = Icons.Rounded.Palette
    val Font = Icons.Rounded.TextFields
    val Lang = Icons.Rounded.Language
    val Backup = Icons.Rounded.Backup
    val Restore = Icons.Rounded.Restore
    val Pdf = Icons.Rounded.PictureAsPdf
    val Router = Icons.Rounded.Router
    val NetCheck = Icons.Rounded.NetworkCheck
    val Lan = Icons.Rounded.SettingsEthernet
    val Power = Icons.Rounded.PowerSettingsNew
    val Schedule = Icons.Rounded.Schedule
    val Eye = Icons.Rounded.Visibility
    val EyeOff = Icons.Rounded.VisibilityOff
    val Person = Icons.Rounded.Person
    val Group = Icons.Rounded.Group
    val Apps = Icons.Rounded.Apps
    val Tune = Icons.Rounded.Tune
    val Trend = Icons.Rounded.ShowChart
    val Image = Icons.Rounded.Image
    val Rocket = Icons.Rounded.AutoAwesome
}

fun deviceIcon(type: String): ImageVector = when (type) {
    "phone" -> Ic.Phone; "tablet" -> Ic.Tablet; "laptop" -> Ic.Laptop; "tv" -> Ic.Tv
    "game" -> Ic.Game; "printer" -> Ic.Print; else -> Ic.Other
}

val accentCycle = listOf(Color(0xFF5B5BF7), Green, Orange, Pink, Teal, Blue, Purple, Red)

// ---------------- layout ----------------

@Composable
fun ScreenList(
    title: String,
    onBack: (() -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
    content: LazyListScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(pal.bg)) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack != null) {
                Box(Modifier.size(40.dp).clip(CircleShape).background(pal.card).clickable { onBack() }, contentAlignment = Alignment.Center) {
                    Icon(Ic.Back, null, tint = pal.text)
                }
                Spacer(Modifier.width(12.dp))
            }
            Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            actions()
        }
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}

@Composable
fun WCard(modifier: Modifier = Modifier, padding: Dp = 16.dp, onClick: (() -> Unit)? = null, content: @Composable () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier
            .fillMaxWidth()
            .shadow(if (pal.dark) 0.dp else 6.dp, shape, ambientColor = Color(0x225B5BF7), spotColor = Color(0x225B5BF7))
            .clip(shape)
            .background(pal.card)
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(padding)
    ) { content() }
}

@Composable
fun SectionTitle(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (action != null) Text(action, color = pal.primary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.clickable { onAction() })
    }
}

@Composable
fun IconBadge(icon: ImageVector, tint: Color, size: Dp = 42.dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(14.dp)).background(soft(tint, pal.dark)), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(size * 0.52f))
    }
}

@Composable
fun StatTile(icon: ImageVector, tint: Color, value: String, label: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    WCard(modifier, padding = 14.dp, onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconBadge(icon, tint, 38.dp)
            Spacer(Modifier.width(10.dp))
            Column {
                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1)
                Text(value, style = MaterialTheme.typography.titleLarge, maxLines = 1)
            }
        }
    }
}

@Composable
fun Tag(text: String, color: Color) {
    Box(Modifier.clip(RoundedCornerShape(8.dp)).background(soft(color, pal.dark)).padding(horizontal = 8.dp, vertical = 3.dp)) {
        Text(text, color = color, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

@Composable
fun ToggleRow(icon: ImageVector?, title: String, sub: String = "", checked: Boolean, tint: Color = pal.primary, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { IconBadge(icon, tint, 38.dp); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedTrackColor = pal.primary))
    }
}

@Composable
fun NavRow(icon: ImageVector?, title: String, sub: String = "", value: String = "", tint: Color = pal.primary, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (icon != null) { IconBadge(icon, tint, 38.dp); Spacer(Modifier.width(12.dp)) }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            if (sub.isNotBlank()) Text(sub, style = MaterialTheme.typography.bodySmall, maxLines = 2)
        }
        if (value.isNotBlank()) Text(value, color = pal.sub, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 6.dp))
        Icon(Ic.Chevron, null, tint = pal.sub)
    }
}

@Composable
fun Divider() { Box(Modifier.fillMaxWidth().height(1.dp).background(pal.line)) }

@Composable
fun PrimaryButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = pal.primary, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(18.dp)).background(color).clickable { onClick() }.padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = Color.White, modifier = Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
fun SoftButton(text: String, modifier: Modifier = Modifier, icon: ImageVector? = null, color: Color = pal.primary, onClick: () -> Unit) {
    Row(
        modifier.clip(RoundedCornerShape(14.dp)).background(soft(color, pal.dark)).clickable { onClick() }.padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.Center
    ) {
        if (icon != null) { Icon(icon, null, tint = color, modifier = Modifier.size(18.dp)); Spacer(Modifier.width(6.dp)) }
        Text(text, color = color, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
    }
}

@Composable
fun Chips(items: List<String>, selected: Int, onSelect: (Int) -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEachIndexed { i, s ->
            val sel = i == selected
            Box(
                Modifier.clip(RoundedCornerShape(50)).background(if (sel) pal.primary else pal.card).clickable { onSelect(i) }
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) { Text(s, color = if (sel) Color.White else pal.sub, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }
        }
    }
}

// ---------------- charts ----------------

@Composable
fun ProgressRing(pct: Float, size: Dp, stroke: Dp = 12.dp, color: Color = pal.primary, center: @Composable () -> Unit) {
    val track = pal.line
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            drawArc(track, 0f, 360f, false, topLeft = Offset(s / 2, s / 2), size = Size(this.size.width - s, this.size.height - s), style = Stroke(s))
            drawArc(color, -90f, 360f * pct.coerceIn(0f, 1f), false, topLeft = Offset(s / 2, s / 2),
                size = Size(this.size.width - s, this.size.height - s), style = Stroke(s, cap = StrokeCap.Round))
        }
        center()
    }
}

@Composable
fun LineChart(values: List<Float>, modifier: Modifier = Modifier, color: Color = pal.primary, labels: List<String> = emptyList()) {
    val grid = pal.line
    val sub = pal.sub
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(130.dp)) {
            if (values.isEmpty()) return@Canvas
            val max = (values.maxOrNull() ?: 1f).coerceAtLeast(0.0001f)
            for (i in 0..3) { val y = size.height * i / 3; drawLine(grid, Offset(0f, y), Offset(size.width, y), 1f) }
            val n = values.size
            val step = if (n > 1) size.width / (n - 1) else size.width
            val pts = values.mapIndexed { i, v -> Offset(size.width - i * step, size.height - v / max * size.height * 0.9f) }
            val path = Path().apply { pts.forEachIndexed { i, p -> if (i == 0) moveTo(p.x, p.y) else lineTo(p.x, p.y) } }
            val fill = Path().apply { addPath(path); lineTo(pts.last().x, size.height); lineTo(pts.first().x, size.height); close() }
            drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f), color.copy(alpha = 0.02f))))
            drawPath(path, color, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            pts.forEach { drawCircle(Color.White, 4.dp.toPx(), it); drawCircle(color, 2.5.dp.toPx(), it) }
        }
        if (labels.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEach { Text(it, color = sub, fontSize = 10.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1) }
        }
    }
}

@Composable
fun BarChart(values: List<Float>, modifier: Modifier = Modifier, color: Color = pal.primary, labels: List<String> = emptyList(), highlight: Int = -1) {
    val track = pal.line
    val sub = pal.sub
    Column(modifier) {
        Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            if (values.isEmpty()) return@Canvas
            val max = (values.maxOrNull() ?: 1f).coerceAtLeast(0.0001f)
            val n = values.size
            val slot = size.width / n
            val w = (slot * 0.55f).coerceAtMost(22.dp.toPx())
            values.forEachIndexed { i, v ->
                val x = size.width - (i + 0.5f) * slot - w / 2
                drawRoundRect(track, Offset(x, 0f), Size(w, size.height), CornerRadius(w / 2))
                val h = (v / max) * size.height
                if (h > 0) drawRoundRect(if (i == highlight) Orange else color, Offset(x, size.height - h), Size(w, h), CornerRadius(w / 2))
            }
        }
        if (labels.isNotEmpty()) Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
            labels.forEach { Text(it, color = sub, fontSize = 10.sp, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, maxLines = 1) }
        }
    }
}

@Composable
fun Donut(parts: List<Pair<Float, Color>>, size: Dp = 120.dp, stroke: Dp = 22.dp) {
    Canvas(Modifier.size(size)) {
        val total = parts.sumOf { it.first.toDouble() }.toFloat().coerceAtLeast(0.0001f)
        var start = -90f
        val s = stroke.toPx()
        for ((v, c) in parts) {
            val sweep = 360f * v / total
            drawArc(c, start, (sweep - 2f).coerceAtLeast(0.5f), false, topLeft = Offset(s / 2, s / 2), size = Size(this.size.width - s, this.size.height - s), style = Stroke(s))
            start += sweep
        }
    }
}

@Composable
fun Legend(color: Color, label: String, value: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(color))
        Spacer(Modifier.width(8.dp))
        Text(label, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, fontSize = 13.sp, color = pal.sub)
    }
}

@Composable
fun LinearBar(pct: Float, color: Color = pal.primary, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)).background(pal.line)) {
        Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).height(8.dp).clip(RoundedCornerShape(50)).background(color))
    }
}

// ---------------- dialogs ----------------

@Composable
fun InputDialog(title: String, initial: String, number: Boolean = false, hint: String = "", onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var v by remember { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                OutlinedTextField(v, { v = it }, singleLine = !hint.contains("\n"), placeholder = { Text(hint.substringBefore("\n")) },
                    keyboardOptions = KeyboardOptions(keyboardType = if (number) KeyboardType.Number else KeyboardType.Text))
                if (hint.contains("\n")) Text(hint.substringAfter("\n"), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(top = 6.dp))
            }
        },
        confirmButton = { TextButton({ onDone(v.trim()) }) { Text("پاشەکەوت") } },
        dismissButton = { TextButton(onDismiss) { Text("پاشگەزبوونەوە") } },
    )
}

@Composable
fun ChoiceDialog(title: String, options: List<String>, selected: Int, onDismiss: () -> Unit, onPick: (Int) -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            LazyColumn {
                items(options.size) { i ->
                    Row(Modifier.fillMaxWidth().clickable { onPick(i) }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(18.dp).clip(CircleShape).background(if (i == selected) pal.primary else pal.line))
                        Spacer(Modifier.width(12.dp))
                        Text(options[i])
                    }
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("داخستن") } },
    )
}

/** Parses "22:30" -> minute of day, "" -> -1. */
fun parseClock(s: String): Int {
    if (s.isBlank()) return -1
    val p = s.replace('.', ':').split(':')
    val h = p.getOrNull(0)?.trim()?.toIntOrNull() ?: return -1
    val m = p.getOrNull(1)?.trim()?.toIntOrNull() ?: 0
    if (h !in 0..23 || m !in 0..59) return -1
    return h * 60 + m
}

@Composable
fun Empty(text: String) {
    WCard { Text(text, color = pal.sub, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center) }
}
