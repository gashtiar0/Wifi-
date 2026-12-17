package com.professor.wifiplus.ui

import android.Manifest
import android.content.Intent
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.NetEngine
import com.professor.wifiplus.Prefs
import com.professor.wifiplus.Repo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Prefs.onboarded && Prefs.guardEnabled) try { Repo.startService(this) } catch (_: Exception) {}
        setContent {
            val v by Prefs.version.collectAsState()
            key(Prefs.themeColor, Prefs.darkMode, Prefs.fontIdx, Prefs.lang) {
                WifiTheme {
                    val dir = if (Prefs.effLang == "en") LayoutDirection.Ltr else LayoutDirection.Rtl
                    CompositionLocalProvider(LocalLayoutDirection provides dir) {
                        if (v >= 0) Root(this)
                    }
                }
            }
        }
    }

    fun biometric(onOk: () -> Unit) {
        if (Build.VERSION.SDK_INT < 28) return
        try {
            val p = BiometricPrompt.Builder(this).setTitle("Wifi+").setSubtitle("پەنجەمۆر بەکاربهێنە")
                .setNegativeButton("PIN", mainExecutor) { _, _ -> }.build()
            p.authenticate(CancellationSignal(), mainExecutor, object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) { onOk() }
            })
        } catch (_: Exception) {}
    }
}

class Nav {
    val stack = mutableStateListOf("home")
    val current get() = stack.last()
    fun go(r: String) { stack.add(r) }
    fun tab(r: String) { stack.clear(); stack.add(r) }
    fun back() { if (stack.size > 1) stack.removeAt(stack.size - 1) }
}

@Composable
fun Root(act: MainActivity) {
    var unlocked by remember { mutableStateOf(!Prefs.lockEnabled || Prefs.pin.isBlank()) }
    var onboarded by remember { mutableStateOf(Prefs.onboarded) }
    val ctx = LocalContext.current

    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }
    LaunchedEffect(onboarded) {
        if (onboarded) {
            val list = arrayListOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.READ_PHONE_STATE)
            if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
            perms.launch(list.toTypedArray())
        }
    }

    Box(Modifier.fillMaxSize().background(pal.bg)) {
        when {
            !onboarded -> Onboarding {
                Prefs.onboarded = true; onboarded = true
                Repo.startService(ctx)
            }
            !unlocked -> LockScreen(onBiometric = { act.biometric { unlocked = true } }) { unlocked = true }
            else -> MainShell()
        }
    }
}

@Composable
fun MainShell() {
    val nav = remember { Nav() }
    var quick by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    BackHandler(nav.stack.size > 1 || quick) { if (quick) quick = false else nav.back() }

    val voice = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val text = r.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: return@rememberLauncherForActivityResult
        handleVoice(text, nav)
    }

    Box(Modifier.fillMaxSize()) {
        val r = nav.current
        when {
            r == "home" -> if (Prefs.easyMode) EasyHome(nav) else HomeScreen(nav, onVoice = {
                val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ckb")
                i.putExtra(RecognizerIntent.EXTRA_PROMPT, "فەرمانێک بڵێ…")
                try { voice.launch(i) } catch (_: Exception) {}
            })
            r == "devices" -> DevicesScreen(nav)
            r.startsWith("device/") -> DeviceDetail(nav, r.removePrefix("device/"))
            r == "family" -> FamilyScreen(nav)
            r.startsWith("profile/") -> ProfileScreen(nav, r.removePrefix("profile/"))
            r == "more" -> MoreScreen(nav)
            r == "speed" -> SpeedScreen(nav)
            r == "dns" -> DnsScreen(nav)
            r == "optimize" -> OptimizeScreen(nav)
            r == "diag" -> DiagScreen(nav)
            r == "signal" -> SignalScreen(nav)
            r == "usage" -> UsageScreen(nav)
            r == "apps" -> AppsScreen(nav)
            r == "health" -> HealthScreen(nav)
            r == "tools" -> ToolsScreen(nav)
            r == "security" -> SecurityScreen(nav)
            r == "hotspot" -> HotspotScreen(nav)
            r == "settings" -> SettingsScreen(nav)
            r == "telegram" -> TelegramScreen(nav)
            r == "reports" -> ReportsScreen(nav)
            r == "history" -> HistoryScreen(nav, null)
            r.startsWith("history/") -> HistoryScreen(nav, r.removePrefix("history/"))
            r == "events" -> EventsScreen(nav)
            r == "about" -> AboutScreen(nav)
            r == "search" -> SearchScreen(nav)
            else -> HomeScreen(nav) {}
        }

        if (nav.current in listOf("home", "devices", "family", "more")) {
            BottomBar(nav, Modifier.align(Alignment.BottomCenter)) { quick = true }
        }

        AnimatedVisibility(quick, enter = fadeIn(), exit = fadeOut()) {
            QuickActions(nav) { quick = false }
        }
    }
}

fun handleVoice(text: String, nav: Nav) {
    val t = text.lowercase()
    when {
        (t.contains("هۆتسپۆت") || t.contains("hotspot")) && (t.contains("بکوژێنەوە") || t.contains("off") || t.contains("کوژاندن")) -> Thread { NetEngine.stopHotspot() }.start()
        (t.contains("هۆتسپۆت") || t.contains("hotspot")) && (t.contains("هەڵبکە") || t.contains("on")) ->
            Thread { NetEngine.startHotspot(Prefs.hsSsid, Prefs.hsPass, Prefs.hsBand) }.start()
        t.contains("ڕاگرە") || t.contains("بوەستێنە") || t.contains("pause") || t.contains("وەستان") -> Prefs.pauseAll = true
        t.contains("بەردەوام") || t.contains("resume") || t.contains("بیکەرەوە") -> Prefs.pauseAll = false
        t.contains("خێرایی") || t.contains("speed") || t.contains("سرعة") -> nav.go("speed")
        t.contains("ئامێر") || t.contains("device") -> nav.tab("devices")
        t.contains("خێزان") || t.contains("family") -> nav.tab("family")
        t.contains("داتا") || t.contains("data") -> nav.go("usage")
        else -> nav.go("search")
    }
}

@Composable
fun BottomBar(nav: Nav, modifier: Modifier, onPlus: () -> Unit) {
    Box(modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp)) {
        Row(
            Modifier.fillMaxWidth().height(66.dp).shadow(14.dp, RoundedCornerShape(26.dp), ambientColor = Color(0x335B5BF7), spotColor = Color(0x335B5BF7))
                .clip(RoundedCornerShape(26.dp)).background(pal.card).padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            NavItem(Ic.Home, S.tr("home"), nav.current == "home", Modifier.weight(1f)) { nav.tab("home") }
            NavItem(Ic.Devices, S.tr("devices"), nav.current == "devices", Modifier.weight(1f)) { nav.tab("devices") }
            Spacer(Modifier.weight(1f))
            NavItem(Ic.Family, S.tr("family"), nav.current == "family", Modifier.weight(1f)) { nav.tab("family") }
            NavItem(Ic.More, S.tr("more"), nav.current == "more", Modifier.weight(1f)) { nav.tab("more") }
        }
        Box(
            Modifier.align(Alignment.TopCenter).offset(y = (-14).dp).size(58.dp)
                .shadow(10.dp, CircleShape, spotColor = pal.primary).clip(CircleShape).background(pal.primary).clickable { onPlus() },
            contentAlignment = Alignment.Center
        ) { Icon(Ic.Add, null, tint = Color.White, modifier = Modifier.size(30.dp)) }
    }
}

@Composable
fun NavItem(icon: ImageVector, label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    Column(modifier.clip(RoundedCornerShape(16.dp)).clickable { onClick() }.padding(vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, null, tint = if (selected) pal.primary else pal.sub, modifier = Modifier.size(24.dp))
        Text(label, fontSize = 11.sp, color = if (selected) pal.primary else pal.sub, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1)
    }
}

@Composable
fun QuickActions(nav: Nav, onClose: () -> Unit) {
    Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { onClose() }, contentAlignment = Alignment.BottomCenter) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)).background(pal.card)
                .clickable(enabled = false) {}.navigationBarsPadding().padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text("کردارە خێراکان", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(Ic.Speed, "خێرایی", Blue, Modifier.weight(1f)) { onClose(); nav.go("speed") }
                QuickTile(if (Prefs.pauseAll) Ic.Play else Ic.Pause, if (Prefs.pauseAll) S.tr("resume") else S.tr("pause"), Red, Modifier.weight(1f)) { Prefs.pauseAll = !Prefs.pauseAll; onClose() }
                QuickTile(Ic.Hotspot, "هۆتسپۆت", Green, Modifier.weight(1f)) { onClose(); nav.go("hotspot") }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(Ic.Dns, "DNS", Teal, Modifier.weight(1f)) { onClose(); nav.go("dns") }
                QuickTile(Ic.Rocket, "ڕێکخستن", Purple, Modifier.weight(1f)) { onClose(); nav.go("optimize") }
                QuickTile(Ic.Search, "گەڕان", Orange, Modifier.weight(1f)) { onClose(); nav.go("search") }
            }
        }
    }
}

@Composable
fun QuickTile(icon: ImageVector, label: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.clip(RoundedCornerShape(20.dp)).background(soft(color, pal.dark)).clickable { onClick() }.padding(vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, null, tint = color, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(6.dp))
        Text(label, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = pal.text, maxLines = 1)
    }
}
