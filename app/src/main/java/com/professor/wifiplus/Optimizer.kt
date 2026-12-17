package com.professor.wifiplus

/**
 * "Best internet settings": safe, reversible tweaks applied with root.
 * Every item saves the original value so it can be restored.
 */
object Optimizer {
    data class Item(
        val id: String,
        val title: String,
        val desc: String,
        val current: String,
        val best: String,
        val ok: Boolean,          // already at the best value
        val canApply: Boolean,
    )

    private fun read(cmd: String) = Root.run(cmd).trim()
    private fun orig(id: String) = Prefs.sp.getString("opt_orig_$id", null)
    private fun saveOrig(id: String, v: String) { if (orig(id) == null) Prefs.sp.edit().putString("opt_orig_$id", v).apply() }
    private fun clearOrig(id: String) { Prefs.sp.edit().remove("opt_orig_$id").apply() }

    fun dataSaverOn(): Boolean = read("cmd netpolicy get restrict-background").contains("enabled")

    fun congestion(): Pair<String, List<String>> {
        val cur = read("cat /proc/sys/net/ipv4/tcp_congestion_control")
        val avail = read("cat /proc/sys/net/ipv4/tcp_available_congestion_control").split(Regex("\\s+")).filter { it.isNotBlank() }
        return cur to avail
    }

    fun bestCongestion(avail: List<String>): String = when {
        "bbr" in avail -> "bbr"
        "westwood" in avail -> "westwood"
        "cubic" in avail -> "cubic"
        else -> avail.firstOrNull() ?: ""
    }

    fun fastOpen(): String = read("cat /proc/sys/net/ipv4/tcp_fastopen")
    fun initRwnd(): String = read("settings get global tcp_default_init_rwnd")
    fun networkMode(): String = read("settings get global preferred_network_mode; settings get global preferred_network_mode1").lines().firstOrNull { it.isNotBlank() && it != "null" }?.trim() ?: ""
    fun tetherOffloadDisabled(): Boolean = read("settings get global tether_offload_disabled") == "1"

    /** Android RIL network mode ids that include LTE or NR. */
    private fun modeHasLte(v: Int) = v in setOf(8, 9, 10, 11, 12, 15, 17, 19, 20, 22) || v >= 23

    fun modeName(v: Int): String = when {
        v >= 23 -> "5G/4G/3G/2G"
        modeHasLte(v) -> "4G/3G/2G"
        v in 0..7 || v in 13..21 -> "3G/2G (بێ 4G)"
        else -> "نەزانراو"
    }

    fun scan(): List<Item> {
        if (Repo.rootOk.value != true) return emptyList()
        val list = ArrayList<Item>()
        val pdns = NetEngine.privateDns()
        list += Item("dns", "خێراترین DNS", "هەموو DNSەکان دەپشکنێت و خێراترینیان بۆ مۆبایل و هۆتسپۆت دادەنێت",
            if (pdns.isBlank() || pdns == "off" || pdns == "opportunistic") "خۆکار" else pdns, "خێراترین", false, true)

        val ds = dataSaverOn()
        list += Item("datasaver", "Data Saverی سیستەم", "کاتێک چالاکە ئەپەکان لە پشتەوە سنووردار دەکرێن و هەندێک جار خاو دەبن",
            if (ds) "چالاکە" else "کوژاوە", "کوژاوە", !ds, true)

        val (cc, avail) = congestion()
        val best = bestCongestion(avail)
        list += Item("tcp", "ئەلگۆریتمی TCP", "BBR لە تۆڕی مۆبایلدا خێرایی جێگیرتر و Pingی کەمتر دەدات. ئێرە: ${avail.joinToString(", ")}",
            cc.ifBlank { "?" }, best.ifBlank { "?" }, cc == best || best.isBlank(), best.isNotBlank())

        val fo = fastOpen()
        list += Item("fastopen", "TCP Fast Open", "کردنەوەی خێراتری پەیوەندییەکان", fo.ifBlank { "?" }, "3", fo == "3", fo.isNotBlank())

        val rw = initRwnd()
        list += Item("rwnd", "پەنجەرەی سەرەتایی TCP", "داگرتن لە چرکەکانی یەکەمدا خێراتر دەست پێدەکات",
            if (rw.isBlank() || rw == "null") "بنەڕەت" else rw, "60", rw == "60", true)

        val nm = networkMode().toIntOrNull()
        list += Item("netmode", "جۆری تۆڕ", "دەبێت 4G یان 5G چالاک بێت. ئەگەر نا، لە ڕێکخستنی سیستەمەوە بیگۆڕە",
            nm?.let { modeName(it) } ?: "نەزانراو", "4G/5G", nm == null || modeHasLte(nm), false)

        val off = tetherOffloadDisabled()
        list += Item("offload", "خێرایی زۆری هۆتسپۆت (Offload)", "خێراترە و کەمتر گەرم دەبێت، بەڵام ژماردنی داتا، سنووری خێرایی و بلۆکی هەر ئامێرێک کار ناکەن",
            if (off) "کوژاوە (بۆ کۆنترۆڵ)" else "چالاکە", "بە ئارەزووی خۆت", true, true)
        return list
    }

    /** Applies one item; returns a short result message. */
    suspend fun apply(id: String): String {
        when (id) {
            "dns" -> {
                saveOrig("dns_mode", read("settings get global private_dns_mode"))
                saveOrig("dns_spec", read("settings get global private_dns_specifier"))
                saveOrig("dns_up", Prefs.dnsUpstream)
                val res = NetTools.dnsBench { _, _ -> }
                val best = res.firstOrNull { it.second >= 0 && it.first.dot.isNotBlank() } ?: return "هیچ DNSێک وەڵامی نەدایەوە"
                NetEngine.setPrivateDns(best.first.dot)
                Prefs.dnsUpstream = best.first.ip
                return "${best.first.name} دانرا (${best.second} ms)"
            }
            "datasaver" -> {
                saveOrig("datasaver", if (dataSaverOn()) "true" else "false")
                Root.run("cmd netpolicy set restrict-background false")
                return "Data Saver کوژایەوە"
            }
            "tcp" -> {
                val (cur, avail) = congestion()
                val best = bestCongestion(avail)
                if (best.isBlank()) return "پشتیوانی ناکرێت"
                saveOrig("tcp", cur)
                Root.run("echo $best > /proc/sys/net/ipv4/tcp_congestion_control")
                Prefs.sp.edit().putString("opt_tcp", best).apply()
                return "$best دانرا"
            }
            "fastopen" -> {
                saveOrig("fastopen", fastOpen())
                Root.run("echo 3 > /proc/sys/net/ipv4/tcp_fastopen")
                Prefs.sp.edit().putString("opt_fastopen", "3").apply()
                return "چالاک کرا"
            }
            "rwnd" -> {
                saveOrig("rwnd", initRwnd())
                Root.run("settings put global tcp_default_init_rwnd 60")
                return "دانرا (کاریگەری دوای پچڕان و بەستنەوەی داتا دەردەکەوێت)"
            }
            "offload" -> {
                val nowDisabled = tetherOffloadDisabled()
                Prefs.fastTether = nowDisabled // toggle: if disabled now -> enable offload
                Root.run("settings put global tether_offload_disabled ${if (Prefs.fastTether) 0 else 1}")
                NetEngine.resetSetup()
                return if (Prefs.fastTether) "Offload چالاک کرا — هۆتسپۆت بکوژێنەوە و هەڵیبکەرەوە" else "Offload کوژایەوە — کۆنترۆڵی ئامێرەکان گەڕایەوە"
            }
        }
        return ""
    }

    suspend fun applyAll(): List<String> {
        val out = ArrayList<String>()
        for (id in listOf("dns", "datasaver", "tcp", "fastopen", "rwnd")) {
            val r = try { apply(id) } catch (e: Exception) { "هەڵە: ${e.message}" }
            out += r
        }
        Prefs.optApplied = true
        return out
    }

    /** /proc values reset after reboot; called when the service starts. */
    fun reapplyOnBoot() {
        if (!Prefs.optApplied || Repo.rootOk.value != true) return
        val tcp = Prefs.sp.getString("opt_tcp", null)
        val fo = Prefs.sp.getString("opt_fastopen", null)
        val s = StringBuilder()
        if (!tcp.isNullOrBlank()) s.appendLine("echo $tcp > /proc/sys/net/ipv4/tcp_congestion_control")
        if (!fo.isNullOrBlank()) s.appendLine("echo $fo > /proc/sys/net/ipv4/tcp_fastopen")
        if (s.isNotEmpty()) Root.run(s.toString())
    }

    fun revertAll(): String {
        val s = StringBuilder()
        orig("dns_mode")?.let { m ->
            if (m == "hostname") s.appendLine("settings put global private_dns_mode hostname; settings put global private_dns_specifier ${orig("dns_spec") ?: ""}")
            else if (m.isNotBlank() && m != "null") s.appendLine("settings put global private_dns_mode $m")
            else s.appendLine("settings delete global private_dns_mode")
        }
        orig("dns_up")?.let { Prefs.dnsUpstream = it }
        orig("datasaver")?.let { s.appendLine("cmd netpolicy set restrict-background $it") }
        orig("tcp")?.let { if (it.isNotBlank()) s.appendLine("echo $it > /proc/sys/net/ipv4/tcp_congestion_control") }
        orig("fastopen")?.let { if (it.isNotBlank()) s.appendLine("echo $it > /proc/sys/net/ipv4/tcp_fastopen") }
        orig("rwnd")?.let { if (it.isBlank() || it == "null") s.appendLine("settings delete global tcp_default_init_rwnd") else s.appendLine("settings put global tcp_default_init_rwnd $it") }
        Root.run(s.toString())
        listOf("dns_mode", "dns_spec", "dns_up", "datasaver", "tcp", "fastopen", "rwnd").forEach { clearOrig(it) }
        Prefs.sp.edit().remove("opt_tcp").remove("opt_fastopen").apply()
        Prefs.optApplied = false
        return "هەموو ڕێکخستنەکان گەڕێندرانەوە بۆ پێشوو"
    }
}
