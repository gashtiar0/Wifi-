package com.professor.wifiplus

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlin.reflect.KProperty

object Prefs {
    lateinit var sp: SharedPreferences
    /** Bumped on every write so Compose screens can recompose. */
    val version = MutableStateFlow(0)

    fun init(c: Context) {
        sp = c.getSharedPreferences("wifiplus", Context.MODE_PRIVATE)
    }

    private fun bump() { version.value = version.value + 1 }

    class B(private val k: String, private val d: Boolean) {
        operator fun getValue(t: Any?, p: KProperty<*>) = sp.getBoolean(k, d)
        operator fun setValue(t: Any?, p: KProperty<*>, v: Boolean) { sp.edit().putBoolean(k, v).apply(); bump() }
    }
    class I(private val k: String, private val d: Int) {
        operator fun getValue(t: Any?, p: KProperty<*>) = sp.getInt(k, d)
        operator fun setValue(t: Any?, p: KProperty<*>, v: Int) { sp.edit().putInt(k, v).apply(); bump() }
    }
    class L(private val k: String, private val d: Long) {
        operator fun getValue(t: Any?, p: KProperty<*>) = sp.getLong(k, d)
        operator fun setValue(t: Any?, p: KProperty<*>, v: Long) { sp.edit().putLong(k, v).apply(); bump() }
    }
    class S(private val k: String, private val d: String) {
        operator fun getValue(t: Any?, p: KProperty<*>) = sp.getString(k, d) ?: d
        operator fun setValue(t: Any?, p: KProperty<*>, v: String) { sp.edit().putString(k, v).apply(); bump() }
    }

    // General / UI
    var onboarded by B("onboarded", false)
    var lockEnabled by B("lockEnabled", false)
    var pin by S("pin", "")
    var biometric by B("biometric", false)
    var themeColor by I("themeColor", 0)
    var darkMode by I("darkMode", 0) // 0 system, 1 light, 2 dark
    var fontIdx by I("fontMode", 0) // 0 phone system font, 1 Vazirmatn, 2 serif, 3 mono
    var easyMode by B("easyMode", false)
    var lang by S("langMode", "auto") // auto, ckb, ar, en

    /** Language actually used. "auto" follows the phone: Arabic phone -> Arabic, otherwise Kurdish. */
    val effLang: String
        get() {
            val l = lang
            if (l != "auto") return l
            return if (java.util.Locale.getDefault().language == "ar") "ar" else "ckb"
        }

    // Guard
    var guardEnabled by B("guardEnabled", true)
    var whitelistMode by B("whitelistMode", false)
    var pauseAll by B("pauseAll", false)
    var tempLockUntil by L("tempLockUntil", 0)
    var adBlock by B("adBlock", false)
    var adultBlock by B("adultBlock", false)
    var malwareBlock by B("malwareBlock", true)
    var safeSearch by B("safeSearch", false)
    var blockVpn by B("blockVpn", false)
    var blockTorrent by B("blockTorrent", false)
    var blockUpdates by B("blockUpdates", false)
    var dataSaver by B("dataSaver", false)
    var dataSaverKbps by I("dataSaverKbps", 200) // KB/s (~1.6 Mbps, enough for 480p)
    var dnsUpstream by S("dnsUpstream", "1.1.1.1")
    var priorityMac by S("priorityMac", "")
    var priorityOthersKbps by I("priorityOthersKbps", 250)
    var logDomains by B("logDomains", true)
    var connectNotice by B("connectNotice", true)

    // Alerts
    var newDeviceAlert by B("newDeviceAlert", true)
    var unknownAlert by B("unknownAlert", true)
    var midnightAlert by B("midnightAlert", false)
    var blockedAttemptAlert by B("blockedAttemptAlert", true)
    var unusualMbPerHour by I("unusualMbPerHour", 3000)
    var vpnAlert by B("vpnAlert", true)

    // Plan / usage
    var planGb by I("planGb", 0)
    var cycleDay by I("cycleDay", 1)
    var costPerGb by I("costPerGb", 1000)
    var monthlyAlertPct by I("monthlyAlertPct", 80)
    var lastPlanAlert by S("lastPlanAlert", "")

    // Speed
    var autoSpeedTest by B("autoSpeedTest", false)
    var lastAutoTest by L("lastAutoTest", 0)
    var liveSpeedNotif by B("liveSpeedNotif", true)

    // Phone health
    var tempLimit by I("tempLimit", 45)
    var thermalOff by B("thermalOff", false)

    // Hotspot
    var hsSsid by S("hsSsid", "Wifi+")
    var hsPass by S("hsPass", "")
    var hsBand by I("hsBand", 2)
    var hsHidden by B("hsHidden", false)
    var hsSecurity by S("hsSecurity", "wpa2")
    var fastTether by B("fastTether", false)
    var optApplied by B("optApplied", false)
    var bigDlLimit by B("bigDlLimit", false)
    var bigDlTrigger by I("bigDlTrigger", 1500) // KB/s sustained 1 minute
    var bigDlCap by I("bigDlCap", 300) // KB/s for 10 minutes
    var autoOffIdleMin by I("autoOffIdleMin", 0)
    var scheduleOn by I("scheduleOn", -1)  // minute of day
    var scheduleOff by I("scheduleOff", -1)
    var autoPassWeekly by B("autoPassWeekly", false)
    var lastPassChange by L("lastPassChange", 0)

    // Telegram
    var tgToken by S("tgToken", "")
    var tgChat by S("tgChat", "")
    var tgLinkCode by S("tgLinkCode", "")
    var tgDaily by B("tgDaily", false)
    var tgLastUpdate by L("tgLastUpdate", 0)
    var tgLastDaily by S("tgLastDaily", "")
}
