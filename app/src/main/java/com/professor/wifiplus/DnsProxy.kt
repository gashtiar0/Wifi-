package com.professor.wifiplus

import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/**
 * Small DNS proxy. Hotspot clients' DNS (UDP 53) is redirected here by iptables.
 * It logs which site each device opens, enforces family rules and forwards to the chosen DNS.
 */
object DnsProxy {
    @Volatile private var socket: DatagramSocket? = null
    @Volatile var running = false
        private set
    private val pool = Executors.newFixedThreadPool(8)
    private val lastLogged = ConcurrentHashMap<String, Long>()
    private val safeIps = ConcurrentHashMap<String, ByteArray>()
    /** mac -> (minute -> apps used in that minute), consumed by the service. */
    val appMinuteHits = ConcurrentHashMap<String, MutableSet<String>>()
    /** blocked attempts waiting to be notified: mac -> domain */
    val blockedAttempts = ConcurrentHashMap<String, String>()

    fun start() {
        if (running) return
        running = true
        Thread {
            try {
                val s = DatagramSocket(null)
                s.reuseAddress = true
                s.bind(InetSocketAddress(NetEngine.DNS_PORT))
                socket = s
                val buf = ByteArray(1500)
                while (running) {
                    val p = DatagramPacket(buf, buf.size)
                    s.receive(p)
                    val data = p.data.copyOf(p.length)
                    val addr = p.address
                    val port = p.port
                    pool.execute { handle(s, data, addr, port) }
                }
            } catch (e: Exception) {
                Repo.lastError.value = "DNS: ${e.message}"
            } finally {
                running = false
                try { socket?.close() } catch (_: Exception) {}
                socket = null
            }
        }.apply { isDaemon = true; name = "wfp-dns" }.start()
    }

    fun stop() {
        running = false
        try { socket?.close() } catch (_: Exception) {}
    }

    private fun handle(s: DatagramSocket, q: ByteArray, addr: InetAddress, port: Int) {
        try {
            val (name, qtype) = parseQuestion(q) ?: run { forward(s, q, addr, port); return }
            val ip = addr.hostAddress ?: ""
            val mac = Repo.ipToMac[ip] ?: ""
            Repo.dnsQueries.value = Repo.dnsQueries.value + 1
            val decision = decide(mac, name)
            val cat = Lists.category(name)

            // log (once per device+site per minute)
            if (Prefs.logDomains && mac.isNotEmpty()) {
                val base = Lists.base(name)
                val key = "$mac|$base|${decision != null}"
                val now = System.currentTimeMillis()
                val last = lastLogged[key] ?: 0L
                if (now - last > 60_000 && cat != Lists.CAT_SYSTEM && cat != Lists.CAT_ADS) {
                    lastLogged[key] = now
                    try { Repo.db.addDomain(mac, base, cat, decision != null) } catch (_: Exception) {}
                }
                Lists.appOf(name)?.let { app -> appMinuteHits.getOrPut(mac) { ConcurrentHashMap.newKeySet() }.add(app) }
            }

            if (decision != null) {
                Repo.dnsBlocked.value = Repo.dnsBlocked.value + 1
                if (mac.isNotEmpty() && decision != "ad" && cat != Lists.CAT_SYSTEM) blockedAttempts[mac] = Lists.base(name)
                reply(s, buildBlocked(q, qtype), addr, port)
                return
            }

            if (Prefs.safeSearch || profileSafe(mac)) {
                val target = Lists.safeSearchTarget(name)
                if (target != null && qtype == 1) {
                    val tip = resolveA(target)
                    if (tip != null) { reply(s, buildA(q, tip), addr, port); return }
                }
                if (target != null && qtype == 28) { reply(s, buildEmpty(q), addr, port); return }
            }
            forward(s, q, addr, port)
        } catch (_: Exception) {}
    }

    private fun profileSafe(mac: String): Boolean = false

    /** Returns a reason when the site must be blocked for this device, else null. */
    fun decide(mac: String, name: String): String? {
        val d = name.lowercase()
        if (Prefs.malwareBlock && Lists.isMalicious(d)) return "malware"
        if (Prefs.adultBlock && Lists.inCat(d, Lists.CAT_ADULT)) return "adult"
        if (Prefs.adBlock && Lists.inCat(d, Lists.CAT_ADS)) return "ad"
        if (Prefs.blockUpdates && Lists.matches(d, Lists.updateDomains)) return "update"
        if (mac.isEmpty()) return null
        val dev = Repo.config[mac]
        if (dev != null && dev.blockedDomains.isNotBlank()) {
            val list = dev.blockedDomains.split(',', '\n', ' ').filter { it.isNotBlank() }
            for (item in list) {
                // allow blocking by app name ("TikTok") or category name
                val appDomains = Lists.apps.entries.firstOrNull { it.key.equals(item, true) }?.value
                if (appDomains != null && Lists.matches(d, appDomains)) return "custom"
                if (Lists.categories.contains(item) && Lists.inCat(d, item)) return "custom"
                if (Lists.matches(d, listOf(item))) return "custom"
            }
        }
        Repo.appBlocked[mac]?.let { apps ->
            for (a in apps) if (Lists.matches(d, Lists.apps[a] ?: emptyList())) return "applimit"
        }
        Repo.studyNow[mac]?.let { strict ->
            val cat = Lists.category(d)
            if (strict) {
                if (!Lists.matches(d, Lists.studyAllow) && cat != Lists.CAT_SYSTEM && cat != Lists.CAT_STUDY) return "study"
            } else if (cat == Lists.CAT_SOCIAL || cat == Lists.CAT_GAMES || cat == Lists.CAT_VIDEO) return "study"
        }
        return null
    }

    // ---------------- DNS wire format ----------------
    private fun parseQuestion(q: ByteArray): Pair<String, Int>? {
        if (q.size < 17) return null
        val qd = ((q[4].toInt() and 0xff) shl 8) or (q[5].toInt() and 0xff)
        if (qd < 1) return null
        var i = 12
        val sb = StringBuilder()
        while (i < q.size) {
            val len = q[i].toInt() and 0xff
            if (len == 0) { i++; break }
            if ((len and 0xC0) != 0) return null
            if (i + 1 + len > q.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            sb.append(String(q, i + 1, len, Charsets.US_ASCII))
            i += len + 1
        }
        if (i + 4 > q.size) return null
        val qtype = ((q[i].toInt() and 0xff) shl 8) or (q[i + 1].toInt() and 0xff)
        return sb.toString() to qtype
    }

    private fun questionEnd(q: ByteArray): Int {
        var i = 12
        while (i < q.size) {
            val len = q[i].toInt() and 0xff
            if (len == 0) { i++; break }
            i += len + 1
        }
        return (i + 4).coerceAtMost(q.size)
    }

    private fun header(q: ByteArray, rcode: Int, answers: Int): ByteArray {
        val h = ByteArray(12)
        h[0] = q[0]; h[1] = q[1]
        val rd = q[2].toInt() and 0x01
        h[2] = (0x80 or rd).toByte()          // QR=1, RD copied
        h[3] = (0x80 or rcode).toByte()       // RA=1
        h[4] = 0; h[5] = 1
        h[6] = (answers shr 8).toByte(); h[7] = answers.toByte()
        return h
    }

    private fun buildEmpty(q: ByteArray): ByteArray {
        val end = questionEnd(q)
        return header(q, 0, 0) + q.copyOfRange(12, end)
    }

    private fun buildA(q: ByteArray, ip: ByteArray): ByteArray {
        val end = questionEnd(q)
        val ans = byteArrayOf(0xC0.toByte(), 0x0C, 0, 1, 0, 1, 0, 0, 0, 60, 0, 4) + ip
        return header(q, 0, 1) + q.copyOfRange(12, end) + ans
    }

    private fun buildBlocked(q: ByteArray, qtype: Int): ByteArray =
        if (qtype == 1) buildA(q, byteArrayOf(0, 0, 0, 0)) else buildEmpty(q)

    private fun upstream(): InetAddress = try { InetAddress.getByName(Prefs.dnsUpstream.ifBlank { "1.1.1.1" }) } catch (_: Exception) { InetAddress.getByName("1.1.1.1") }

    private fun forward(s: DatagramSocket, q: ByteArray, addr: InetAddress, port: Int) {
        try {
            DatagramSocket().use { up ->
                up.soTimeout = 4000
                up.send(DatagramPacket(q, q.size, upstream(), 53))
                val buf = ByteArray(4096)
                val p = DatagramPacket(buf, buf.size)
                up.receive(p)
                reply(s, p.data.copyOf(p.length), addr, port)
            }
        } catch (_: Exception) {}
    }

    private fun reply(s: DatagramSocket, data: ByteArray, addr: InetAddress, port: Int) {
        try { s.send(DatagramPacket(data, data.size, addr, port)) } catch (_: Exception) {}
    }

    private fun resolveA(host: String): ByteArray? {
        safeIps[host]?.let { return it }
        return try {
            val ip = InetAddress.getAllByName(host).firstOrNull { it.address.size == 4 }?.address
            if (ip != null) safeIps[host] = ip
            ip
        } catch (_: Exception) { null }
    }

    // ---------------- DNS benchmark helper ----------------
    /** Sends one A query for [host] to [server], returns latency ms or -1. */
    fun queryTime(server: String, host: String): Long {
        return try {
            val id = (Math.random() * 65535).toInt()
            val q = java.io.ByteArrayOutputStream()
            q.write(byteArrayOf((id shr 8).toByte(), id.toByte(), 1, 0, 0, 1, 0, 0, 0, 0, 0, 0))
            for (label in host.split('.')) { q.write(label.length); q.write(label.toByteArray()) }
            q.write(byteArrayOf(0, 0, 1, 0, 1))
            val bytes = q.toByteArray()
            DatagramSocket().use { sock ->
                sock.soTimeout = 2500
                val t0 = System.nanoTime()
                sock.send(DatagramPacket(bytes, bytes.size, InetAddress.getByName(server), 53))
                val buf = ByteArray(1024)
                sock.receive(DatagramPacket(buf, buf.size))
                (System.nanoTime() - t0) / 1_000_000
            }
        } catch (_: Exception) { -1 }
    }
}
