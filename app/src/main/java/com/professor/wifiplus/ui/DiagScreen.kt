package com.professor.wifiplus.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.professor.wifiplus.BuildConfig
import com.professor.wifiplus.HotspotState
import com.professor.wifiplus.NetEngine
import com.professor.wifiplus.Repo
import com.professor.wifiplus.Root
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class DiagResult(val root: Boolean, val suFile: Boolean, val apOn: Boolean, val iface: String?, val service: Boolean, val raw: String)

/** Opens KernelSU / Magisk manager so the user can grant root. */
fun openRootManager(ctx: Context) {
    for (pkg in listOf("me.weishu.kernelsu", "com.rifsxd.ksunext", "com.topjohnwu.magisk", "io.github.vvb2060.magisk")) {
        val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: continue
        ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); return
    }
}

@Composable
fun DiagScreen(nav: Nav) {
    val ctx = LocalContext.current
    var r by remember { mutableStateOf<DiagResult?>(null) }
    var run by remember { mutableIntStateOf(0) }
    LaunchedEffect(run) {
        r = null
        r = withContext(Dispatchers.IO) {
            val root = Root.check()
            Repo.rootOk.value = root
            val raw = StringBuilder()
            raw.appendLine("Wifi+ ${BuildConfig.VERSION_NAME} • Android ${android.os.Build.VERSION.RELEASE} • ${android.os.Build.MODEL}")
            raw.appendLine("id: " + Root.run("id").trim())
            if (root) {
                raw.appendLine("--- tethering ---")
                raw.appendLine(Root.run("dumpsys tethering 2>/dev/null | grep -i -E 'tether|swlan|ap0|wlan' | head -25"))
                raw.appendLine("--- ip ---")
                raw.appendLine(Root.run("ip -o -4 addr show"))
            }
            DiagResult(root, Root.suBinaryExists(), HotspotState.isOn(ctx), if (root) NetEngine.detectIface() else null, Repo.serviceRunning.value, raw.toString())
        }
    }

    ScreenList("پشکنینی کێشە", { nav.back() }) {
        val d = r
        if (d == null) item { Empty("پشکنین…") }
        else {
            item {
                WCard {
                    Column {
                        DiagLine("ڕێگەی ڕووت", d.root, if (d.root) "دراوە" else "نەدراوە")
                        DiagLine("su لە مۆبایلەکەدا هەیە", d.suFile || d.root, "")
                        DiagLine("هۆتسپۆت هەڵکراوە", d.apOn || d.iface != null, "")
                        DiagLine("ڕووکاری هۆتسپۆت دۆزرایەوە", d.iface != null, d.iface ?: "")
                        DiagLine("پاسەوان کار دەکات", d.service, "")
                    }
                }
            }
            if (!d.root) item {
                WCard {
                    Column {
                        Text("بۆ ئەوەی ئەپەکە ئامێرەکان ببینێت، دەبێت ڕێگەی ڕووتی پێبدەیت:", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        Text("١. KernelSU بکەرەوە\n٢. بڕۆ بۆ بەشی Superuser\n٣. Wifi+ بدۆزەرەوە و سویچەکەی هەڵبکە\n٤. بگەڕێوە ئێرە و «دووبارە پشکنین» دابگرە", fontSize = 14.sp)
                        Spacer(Modifier.height(10.dp))
                        PrimaryButton("کردنەوەی KernelSU", Modifier.fillMaxWidth(), Ic.Shield) { openRootManager(ctx) }
                    }
                }
            }
            if (d.root && d.iface == null && d.apOn) item {
                WCard { Text("هۆتسپۆت هەڵکراوە بەڵام ڕووکارەکەی نەدۆزرایەوە. «کۆپیکردن» دابگرە و دەقەکە بنێرە بۆ ئەوەی چاکی بکرێت.", fontSize = 14.sp) }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    PrimaryButton("دووبارە پشکنین", Modifier.weight(1f), Ic.Refresh) { run++ }
                    SoftButton("کۆپیکردن", Modifier.weight(1f), Ic.Backup) {
                        val cm = ctx.getSystemService(ClipboardManager::class.java)
                        cm.setPrimaryClip(ClipData.newPlainText("Wifi+", d.raw))
                    }
                }
            }
            item {
                WCard {
                    androidx.compose.material3.Text(d.raw, fontFamily = FontFamily.Monospace, fontSize = 11.sp, modifier = Modifier.padding(2.dp))
                }
            }
        }
    }
}

@Composable
fun DiagLine(title: String, ok: Boolean, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(if (ok) "✅" else "❌")
        Spacer(Modifier.padding(4.dp))
        Text(title, Modifier.weight(1f))
        if (value.isNotBlank()) Text(value, color = pal.sub)
    }
}
