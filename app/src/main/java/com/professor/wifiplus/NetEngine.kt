package com.professor.wifiplus

/**
 * Root-level network control: finds the hotspot interface, lists clients,
 * manages iptables rules (block, limits, accounting, DNS redirect) and reads counters.
 */
object NetEngine {
    const val DNS_PORT = 5354
    private val macRe = Regex("([0-9a-fA-F]{2}(:[0-9a-fA-F]{2}){5})")
    private val hotspotPrefixes = listOf("swlan", "softap", "ap", "wlan1", "wlan2", "rndis", "ncm", "bt-pan", "wigig")
    private val mobileIfaces = listOf("rmnet+", "ccmni+", "seth_lte+", "v4-rmnet+", "rmnet_data+", "clat4+")

    data class Neighbor(val ip: String, val mac: String, val state: String)

    @Volatile private var setupIface: String? = null
    @Volatile private var acctIps = HashSet<String>()
    @Volatile private var fwdSignature = ""
    @Volatile private var appSignature = ""

    // ---------------- discovery ----------------
    /** Interfaces Android's tethering service reports as tethered (most reliable on Android 11+). */
    fun tetheredIfaces(): List<String> {
        val t = Root.run("dumpsys tethering 2>/dev/null | head -150")
        val names = LinkedHashSet<String>()
        Regex("([A-Za-z_][A-Za-z0-9_\\-]*\\d)\\s*-\\s*TETHERED").findAll(t).forEach { names += it.groupValues[1] }
        for (l in t.lines()) if (l.contains("TetheredState") || l.contains("state=TETHERED", true)) {
            Regex("\\b(swlan\\d+|wlan\\d+|ap\\d+|softap\\d+|ap_br_\\w+)\\b").find(l)?.let { names += it.groupValues[1] }
        }
        return names.toList()
    }

    fun detectIface(): String? {
        val teth = tetheredIfaces()
        teth.firstOrNull { n -> listOf("swlan", "wlan", "ap", "softap").any { n.startsWith(it) } }?.let { return it }
        teth.firstOrNull()?.let { return it }
        val out = Root.lines("ip -o -4 addr show")
        for (l in out) {
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.size < 4) continue
            val name = parts[1].substringBefore('@')
            if (name == "lo" || name == "wlan0" && !l.contains("192.168.")) continue
            if (hotspotPrefixes.any { name.startsWith(it) } && parts.contains("inet")) return name
        }
        // Some Samsung phones run the hotspot on wlan0 when Wi-Fi client is off
        for (l in out) {
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.size < 4) continue
            val name = parts[1].substringBefore('@')
            val inet = parts.getOrNull(parts.indexOf("inet") + 1) ?: continue
            if (name.startsWith("wlan") && (inet.startsWith("192.168.43.") || inet.startsWith("10.") && inet.endsWith(".1/24"))) {
                if (inet.substringBefore('/').endsWith(".1")) return name
            }
        }
        // any wifi-like interface other than the client wlan0 that has an address
        for (l in out) {
            val parts = l.trim().split(Regex("\\s+"))
            if (parts.size < 4) continue
            val name = parts[1].substringBefore('@')
            if (name != "wlan0" && (name.startsWith("swlan") || name.startsWith("ap_br") || name.startsWith("wlan")) && parts.contains("inet")) return name
        }
        return null
    }

    fun ifaceAddress(iface: String): String {
        val l = Root.run("ip -o -4 addr show dev $iface")
        return Regex("inet (\\d+\\.\\d+\\.\\d+\\.\\d+)").find(l)?.groupValues?.get(1) ?: ""
    }

    fun neighbors(iface: String): List<Neighbor> {
        val out = Root.run("ip neigh show dev $iface; echo ---; cat /proc/net/arp")
        val (neigh, arp) = out.split("---").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        val map = LinkedHashMap<String, Neighbor>()
        for (l in neigh.lines()) {
            val p = l.trim().split(Regex("\\s+"))
            if (p.size < 3 || !p[0].contains('.')) continue
            val mac = macRe.find(l)?.value?.uppercase() ?: continue
            map[p[0]] = Neighbor(p[0], mac, p.last())
        }
        for (l in arp.lines()) {
            val p = l.trim().split(Regex("\\s+"))
            if (p.size < 6 || p[5] != iface || p[2] != "0x2") continue
            val mac = p[3].uppercase()
            if (mac == "00:00:00:00:00:00") continue
            if (!map.containsKey(p[0])) map[p[0]] = Neighbor(p[0], mac, "STALE")
        }
        return map.values.toList()
    }

    /** mac -> hostname from DHCP leases (dnsmasq or Android's own DHCP server). */
    fun hostnames(): Map<String, String> {
        val out = Root.run(
            "cat /data/misc/dhcp/dnsmasq.leases /data/vendor/dhcp/dnsmasq.leases /data/misc/wifi/dnsmasq.leases 2>/dev/null; " +
                "echo ===; dumpsys network_stack 2>/dev/null | grep -i -E 'hwAddr|hostname' | head -200", 15
        )
        val res = HashMap<String, String>()
        val (leases, dump) = out.split("===").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
        for (l in leases.lines()) {
            val p = l.trim().split(Regex("\\s+"))
            if (p.size >= 4 && macRe.matches(p[1]) && p[3] != "*") res[p[1].uppercase()] = p[3]
        }
        for (l in dump.lines()) {
            val mac = macRe.find(l)?.value?.uppercase() ?: continue
            val hn = Regex("[Hh]ost[Nn]ame[:=]\\s*([^,\\s}]+)").find(l)?.groupValues?.get(1) ?: continue
            if (hn != "null" && hn.isNotBlank()) res[mac] = hn
        }
        return res
    }

    // ---------------- setup ----------------
    /** Creates our chains once per interface. Also disables tethering BPF offload so iptables sees traffic. */
    fun setup(iface: String, dnsProxy: Boolean) {
        if (setupIface == iface) return
        val s = StringBuilder()
        s.appendLine("settings put global tether_offload_disabled ${if (Prefs.fastTether) 0 else 1}")
        for (t in listOf("iptables", "ip6tables")) {
            s.appendLine("$t -N WFP_FWD 2>/dev/null; $t -F WFP_FWD")
            s.appendLine("$t -C FORWARD -j WFP_FWD 2>/dev/null || $t -I FORWARD 1 -j WFP_FWD")
            s.appendLine("$t -N WFP_APP 2>/dev/null")
            s.appendLine("$t -C OUTPUT -j WFP_APP 2>/dev/null || $t -I OUTPUT 1 -j WFP_APP")
        }
        s.appendLine("iptables -N WFP_ACCT 2>/dev/null; iptables -F WFP_ACCT")
        s.appendLine("iptables -C FORWARD -j WFP_ACCT 2>/dev/null || iptables -I FORWARD 2 -j WFP_ACCT")
        s.appendLine("iptables -t nat -N WFP_DNS 2>/dev/null; iptables -t nat -F WFP_DNS")
        s.appendLine("iptables -t nat -C PREROUTING -j WFP_DNS 2>/dev/null || iptables -t nat -I PREROUTING 1 -j WFP_DNS")
        s.appendLine("iptables -N WFP_IN 2>/dev/null; iptables -F WFP_IN")
        s.appendLine("iptables -C INPUT -j WFP_IN 2>/dev/null || iptables -I INPUT 1 -j WFP_IN")
        if (dnsProxy) {
            s.appendLine("iptables -t nat -A WFP_DNS -i $iface -p udp --dport 53 -j REDIRECT --to-ports $DNS_PORT")
            s.appendLine("iptables -A WFP_IN -i $iface -p udp --dport $DNS_PORT -j ACCEPT")
        }
        Root.run(s.toString())
        acctIps = HashSet()
        fwdSignature = ""
        setupIface = iface
    }

    fun resetSetup() { setupIface = null; fwdSignature = "" }

    fun setDnsRedirect(iface: String, on: Boolean) {
        val s = StringBuilder("iptables -t nat -F WFP_DNS; iptables -F WFP_IN\n")
        if (on) {
            s.appendLine("iptables -t nat -A WFP_DNS -i $iface -p udp --dport 53 -j REDIRECT --to-ports $DNS_PORT")
            s.appendLine("iptables -A WFP_IN -i $iface -p udp --dport $DNS_PORT -j ACCEPT")
        }
        Root.run(s.toString())
    }

    /** Removes all our rules (used when guard is turned off). */
    fun teardown() {
        val s = StringBuilder()
        for (t in listOf("iptables", "ip6tables")) {
            s.appendLine("$t -D FORWARD -j WFP_FWD 2>/dev/null; $t -F WFP_FWD 2>/dev/null; $t -X WFP_FWD 2>/dev/null")
        }
        s.appendLine("iptables -D FORWARD -j WFP_ACCT 2>/dev/null; iptables -F WFP_ACCT; iptables -X WFP_ACCT")
        s.appendLine("iptables -t nat -D PREROUTING -j WFP_DNS 2>/dev/null; iptables -t nat -F WFP_DNS; iptables -t nat -X WFP_DNS")
        s.appendLine("iptables -D INPUT -j WFP_IN 2>/dev/null; iptables -F WFP_IN; iptables -X WFP_IN")
        Root.run(s.toString())
        setupIface = null
        acctIps = HashSet()
        fwdSignature = ""
    }

    fun ensureAccounting(ips: Collection<String>) {
        val add = ips.filter { it !in acctIps }
        if (add.isEmpty()) return
        val s = StringBuilder()
        for (ip in add) {
            s.appendLine("iptables -A WFP_ACCT -d $ip -m comment --comment rx:$ip")
            s.appendLine("iptables -A WFP_ACCT -s $ip -m comment --comment tx:$ip")
            s.appendLine("iptables -A WFP_ACCT -s $ip -p udp -m multiport --dports 1194,51820,4500,500 -m comment --comment vpn:$ip")
            s.appendLine("iptables -A WFP_ACCT -s $ip -p tcp -m multiport --dports 853,1194,1723 -m comment --comment vpn:$ip")
        }
        Root.run(s.toString())
        acctIps = HashSet(acctIps).apply { addAll(add) }
    }

    /** Reads counters: key like "rx:1.2.3.4" -> bytes. */
    fun counters(): Map<String, Long> {
        val out = Root.run("iptables -L WFP_ACCT -v -n -x; iptables -L WFP_FWD -v -n -x")
        val res = HashMap<String, Long>()
        val cre = Regex("/\\* (\\S+) \\*/")
        for (l in out.lines()) {
            val key = cre.find(l)?.groupValues?.get(1) ?: continue
            val p = l.trim().split(Regex("\\s+"))
            val bytes = p.getOrNull(1)?.toLongOrNull() ?: continue
            res[key] = (res[key] ?: 0L) + bytes
        }
        return res
    }

    data class Rules(
        val iface: String,
        val blocked: List<Pair<String, String>>, // mac, ip
        val limits: List<Triple<String, Int, String>>, // ip, KB/s, tag
        val pauseAll: Boolean,
        val torrent: Boolean,
        val vpn: Boolean,
        val dataSaverKbps: Int,
        val priorityIp: String,
        val othersKbps: Int,
    )

    /** Rebuilds WFP_FWD only when something changed. */
    fun applyRules(r: Rules) {
        val sig = r.toString()
        if (sig == fwdSignature) return
        val s = StringBuilder("iptables -F WFP_FWD\nip6tables -F WFP_FWD\n")
        val i = r.iface
        if (r.pauseAll) {
            s.appendLine("iptables -A WFP_FWD -i $i -m comment --comment blk:ALL -j DROP")
            s.appendLine("iptables -A WFP_FWD -o $i -j DROP")
            s.appendLine("ip6tables -A WFP_FWD -i $i -j DROP; ip6tables -A WFP_FWD -o $i -j DROP")
        }
        for ((mac, ip) in r.blocked) {
            s.appendLine("iptables -A WFP_FWD -i $i -m mac --mac-source $mac -m comment --comment blk:$mac -j DROP")
            s.appendLine("ip6tables -A WFP_FWD -i $i -m mac --mac-source $mac -j DROP")
            if (ip.isNotBlank()) s.appendLine("iptables -A WFP_FWD -d $ip -j DROP")
        }
        if (r.torrent) {
            s.appendLine("iptables -A WFP_FWD -i $i -p tcp --dport 6881:6999 -j DROP")
            s.appendLine("iptables -A WFP_FWD -i $i -p udp --dport 6881:6999 -j DROP")
            s.appendLine("iptables -A WFP_FWD -i $i -p udp --dport 6969 -j DROP")
        }
        if (r.vpn) {
            s.appendLine("iptables -A WFP_FWD -i $i -p udp -m multiport --dports 1194,51820,4500,500 -j DROP")
            s.appendLine("iptables -A WFP_FWD -i $i -p tcp -m multiport --dports 853,1194,1723 -j DROP")
        }
        var n = 0
        for ((ip, kbps, tag) in r.limits) {
            if (kbps <= 0) continue
            n++
            s.appendLine("iptables -A WFP_FWD -d $ip -m hashlimit --hashlimit-name wd$n$tag --hashlimit-above ${kbps}kb/s --hashlimit-burst ${kbps * 2}kb --hashlimit-mode dstip -j DROP")
            s.appendLine("iptables -A WFP_FWD -s $ip -m hashlimit --hashlimit-name wu$n$tag --hashlimit-above ${kbps}kb/s --hashlimit-burst ${kbps * 2}kb --hashlimit-mode srcip -j DROP")
        }
        if (r.priorityIp.isNotBlank() && r.othersKbps > 0) {
            s.appendLine("iptables -A WFP_FWD -o $i ! -d ${r.priorityIp} -m hashlimit --hashlimit-name wprio --hashlimit-above ${r.othersKbps}kb/s --hashlimit-mode dstip -j DROP")
        }
        if (r.dataSaverKbps > 0) {
            s.appendLine("iptables -A WFP_FWD -o $i -m hashlimit --hashlimit-name wsave --hashlimit-above ${r.dataSaverKbps}kb/s --hashlimit-mode dstip -j DROP")
        }
        Root.run(s.toString())
        fwdSignature = sig
    }

    // ---------------- phone app firewall ----------------
    fun applyAppFirewall(uids: Set<Int>) {
        val sig = uids.sorted().joinToString(",")
        if (sig == appSignature) return
        val s = StringBuilder("iptables -F WFP_APP 2>/dev/null; ip6tables -F WFP_APP 2>/dev/null\n")
        for (t in listOf("iptables", "ip6tables")) {
            s.appendLine("$t -N WFP_APP 2>/dev/null; $t -C OUTPUT -j WFP_APP 2>/dev/null || $t -I OUTPUT 1 -j WFP_APP")
            for (u in uids) for (m in mobileIfaces) s.appendLine("$t -A WFP_APP -o $m -m owner --uid-owner $u -j DROP")
        }
        Root.run(s.toString())
        appSignature = sig
    }

    // ---------------- hotspot control ----------------
    fun startHotspot(ssid: String, pass: String, band: Int): String {
        val sec = if (pass.length >= 8) Prefs.hsSecurity.ifBlank { "wpa2" } else "open"
        val b = when (band) { 5 -> "5"; 6 -> "6"; 0 -> "any"; else -> "2" }
        val cmd = "cmd wifi start-softap ${Root.q(ssid)} $sec ${if (sec == "open") "" else Root.q(pass)} -b $b"
        return Root.run(cmd)
    }

    fun stopHotspot(): String = Root.run("cmd wifi stop-softap; cmd wifi stop-lohs 2>/dev/null")

    fun hotspotInfo(): String = Root.run("dumpsys wifi 2>/dev/null | grep -i -E 'SoftApConfiguration|SecurityType|ssid=|passphrase' | head -20")

    /** Security type of the current hotspot config: 0 open, 1 WPA2, 2 WPA3 transition, 3 WPA3, -1 unknown. */
    fun hotspotSecurity(): Int {
        val out = Root.run("dumpsys wifi 2>/dev/null | grep -i -E 'securityType' | head -5")
        return Regex("(?i)securityType\\s*[=:]\\s*(\\d)").find(out)?.groupValues?.get(1)?.toIntOrNull() ?: -1
    }

    fun securityName(t: Int): String = when (t) {
        0 -> "کراوە (بێ وشەی نهێنی)"; 1 -> "WPA2"; 2 -> "WPA2/WPA3"; 3 -> "WPA3"; 4, 5 -> "OWE"; else -> "نەزانراو"
    }

    fun setPrivateDns(host: String?) {
        if (host.isNullOrBlank()) Root.run("settings put global private_dns_mode off")
        else Root.run("settings put global private_dns_mode hostname; settings put global private_dns_specifier $host")
    }

    fun privateDns(): String {
        val r = Root.run("settings get global private_dns_mode; settings get global private_dns_specifier").lines()
        val mode = r.getOrNull(0)?.trim() ?: ""
        return if (mode == "hostname") r.getOrNull(1)?.trim() ?: "" else mode
    }

    fun grantUsageAccess(pkg: String) {
        Root.run("appops set $pkg GET_USAGE_STATS allow; pm grant $pkg android.permission.POST_NOTIFICATIONS 2>/dev/null; pm grant $pkg android.permission.ACCESS_FINE_LOCATION 2>/dev/null; pm grant $pkg android.permission.READ_PHONE_STATE 2>/dev/null")
    }

    /** MACs that recently failed the hotspot password (from hostapd logs). */
    fun failedPasswordMacs(): List<String> {
        val out = Root.run("logcat -d -t 400 2>/dev/null | grep -i -E '4-Way Handshake failed|pre-shared key may be incorrect|invalid MIC|WRONG_KEY'", 10)
        return out.lines().mapNotNull { macRe.find(it)?.value?.uppercase() }.distinct()
    }

    fun deviceTemp(): Float {
        val out = Root.run("cat /sys/class/thermal/thermal_zone0/temp 2>/dev/null")
        val v = out.trim().toFloatOrNull() ?: return 0f
        return if (v > 1000) v / 1000f else v
    }
}
