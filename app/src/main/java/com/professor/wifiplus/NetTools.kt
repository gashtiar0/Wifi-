package com.professor.wifiplus

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.telephony.CellInfoGsm
import android.telephony.CellInfoLte
import android.telephony.CellInfoNr
import android.telephony.CellInfoWcdma
import android.telephony.CellSignalStrengthNr
import android.telephony.CellIdentityNr
import android.telephony.TelephonyManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.util.concurrent.atomic.AtomicLong
import kotlin.math.abs

object SpeedTest {
    data class Server(val name: String, val down: String, val up: String?, val ping: String)

    val servers = listOf(
        Server("Cloudflare (نزیکترین)", "https://speed.cloudflare.com/__down?bytes=25000000", "https://speed.cloudflare.com/__up", "https://speed.cloudflare.com/__down?bytes=0"),
        Server("ئەوروپا (Hetzner)", "https://fsn1-speed.hetzner.com/100MB.bin", null, "https://fsn1-speed.hetzner.com/"),
        Server("ئەوروپا (Tele2)", "http://speedtest.tele2.net/100MB.zip", "http://speedtest.tele2.net/upload.php", "http://speedtest.tele2.net/"),
    )

    data class Progress(val phase: String, val mbps: Double, val pct: Float)

    private fun mbps(bytes: Long, ms: Long) = if (ms <= 0) 0.0 else bytes * 8.0 / ms / 1000.0

    suspend fun ping(server: Server, count: Int = 10): Triple<Double, Double, Double> = withContext(Dispatchers.IO) {
        val times = ArrayList<Double>()
        var fail = 0
        repeat(count) {
            try {
                val t0 = System.nanoTime()
                val c = URL(server.ping).openConnection() as HttpURLConnection
                c.connectTimeout = 3000; c.readTimeout = 3000
                c.requestMethod = "GET"; c.useCaches = false
                c.setRequestProperty("Connection", "close")
                c.inputStream.use { it.read() }
                c.disconnect()
                times += (System.nanoTime() - t0) / 1e6
            } catch (_: Exception) { fail++ }
        }
        if (times.isEmpty()) return@withContext Triple(0.0, 0.0, 100.0)
        val sorted = times.sorted()
        val best = sorted.take((sorted.size / 2).coerceAtLeast(1)).average()
        val jitter = if (times.size > 1) times.zipWithNext { a, b -> abs(a - b) }.average() else 0.0
        Triple(best, jitter, fail * 100.0 / count)
    }

    suspend fun download(server: Server, seconds: Int = 8, onProgress: (Double, Float) -> Unit): Double = coroutineScope {
        val total = AtomicLong(0)
        val start = System.currentTimeMillis()
        val end = start + seconds * 1000L
        val jobs = (1..4).map {
            async(Dispatchers.IO) {
                while (System.currentTimeMillis() < end) {
                    try {
                        val c = URL(server.down).openConnection() as HttpURLConnection
                        c.connectTimeout = 5000; c.readTimeout = 5000; c.useCaches = false
                        c.inputStream.use { ins ->
                            val buf = ByteArray(64 * 1024)
                            while (System.currentTimeMillis() < end) {
                                val n = ins.read(buf)
                                if (n <= 0) break
                                total.addAndGet(n.toLong())
                            }
                        }
                        c.disconnect()
                    } catch (_: Exception) { Thread.sleep(200) }
                }
            }
        }
        val monitor = async(Dispatchers.IO) {
            while (System.currentTimeMillis() < end) {
                Thread.sleep(250)
                val el = System.currentTimeMillis() - start
                onProgress(mbps(total.get(), el), (el / (seconds * 1000f)).coerceIn(0f, 1f))
            }
        }
        (jobs + monitor).awaitAll()
        mbps(total.get(), System.currentTimeMillis() - start)
    }

    suspend fun upload(server: Server, seconds: Int = 6, onProgress: (Double, Float) -> Unit): Double = coroutineScope {
        val url = server.up ?: servers[0].up!!
        val total = AtomicLong(0)
        val start = System.currentTimeMillis()
        val end = start + seconds * 1000L
        val chunk = ByteArray(256 * 1024) { (it % 251).toByte() }
        val jobs = (1..3).map {
            async(Dispatchers.IO) {
                while (System.currentTimeMillis() < end) {
                    try {
                        val c = URL(url).openConnection() as HttpURLConnection
                        c.connectTimeout = 5000; c.readTimeout = 8000
                        c.doOutput = true; c.requestMethod = "POST"
                        c.setFixedLengthStreamingMode(chunk.size * 8)
                        c.setRequestProperty("Content-Type", "application/octet-stream")
                        c.outputStream.use { o ->
                            repeat(8) {
                                if (System.currentTimeMillis() < end) { o.write(chunk); total.addAndGet(chunk.size.toLong()) }
                                else o.write(chunk)
                            }
                        }
                        try { c.inputStream.use { it.readBytes() } } catch (_: Exception) {}
                        c.disconnect()
                    } catch (_: Exception) { Thread.sleep(200) }
                }
            }
        }
        val monitor = async(Dispatchers.IO) {
            while (System.currentTimeMillis() < end) {
                Thread.sleep(250)
                val el = System.currentTimeMillis() - start
                onProgress(mbps(total.get(), el), (el / (seconds * 1000f)).coerceIn(0f, 1f))
            }
        }
        (jobs + monitor).awaitAll()
        mbps(total.get(), System.currentTimeMillis() - start)
    }

    /** Full test; stores result. */
    suspend fun run(ctx: Context, server: Server = servers[0], onProgress: (Progress) -> Unit = {}): SpeedResult {
        onProgress(Progress("ping", 0.0, 0f))
        val (p, j, loss) = ping(server)
        onProgress(Progress("download", 0.0, 0f))
        val d = download(server) { v, pct -> onProgress(Progress("download", v, pct)) }
        onProgress(Progress("upload", 0.0, 0f))
        val u = upload(server) { v, pct -> onProgress(Progress("upload", v, pct)) }
        val r = SpeedResult(System.currentTimeMillis(), d, u, p, j, loss, server.name, NetTools.networkType(ctx))
        Repo.db.addSpeed(r)
        onProgress(Progress("done", d, 1f))
        return r
    }
}

object NetTools {
    fun networkType(ctx: Context): String {
        return try {
            val cm = ctx.getSystemService(ConnectivityManager::class.java)
            val caps = cm.getNetworkCapabilities(cm.activeNetwork)
            if (caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) return "Wi-Fi"
            val tm = ctx.getSystemService(TelephonyManager::class.java)
            @Suppress("MissingPermission", "DEPRECATION")
            when (tm.dataNetworkType) {
                TelephonyManager.NETWORK_TYPE_NR -> "5G"
                TelephonyManager.NETWORK_TYPE_LTE -> "4G"
                TelephonyManager.NETWORK_TYPE_HSPAP, TelephonyManager.NETWORK_TYPE_HSPA, TelephonyManager.NETWORK_TYPE_HSDPA,
                TelephonyManager.NETWORK_TYPE_HSUPA, TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
                TelephonyManager.NETWORK_TYPE_EDGE, TelephonyManager.NETWORK_TYPE_GPRS -> "2G"
                else -> "?"
            }
        } catch (_: Exception) { "?" }
    }

    data class Cell(
        val type: String, val dbm: Int, val level: Int, val rsrq: Int?, val sinr: Int?,
        val pci: Int?, val ci: Long?, val tac: Int?, val earfcn: Int?, val band: Int?, val ta: Int?, val operator: String,
    ) {
        val distanceM: Int? get() = ta?.takeIf { it in 0..1281 }?.let { it * 78 }
    }

    @Suppress("MissingPermission")
    fun cell(ctx: Context): Cell? {
        return try {
            val tm = ctx.getSystemService(TelephonyManager::class.java)
            val infos = tm.allCellInfo ?: return null
            val reg = infos.firstOrNull { it.isRegistered } ?: infos.firstOrNull() ?: return null
            val op = tm.networkOperatorName ?: ""
            when (reg) {
                is CellInfoLte -> {
                    val s = reg.cellSignalStrength; val id = reg.cellIdentity
                    val earfcn = id.earfcn
                    Cell("4G LTE", s.dbm, s.level, s.rsrq.takeIf { it != Int.MAX_VALUE }, s.rssnr.takeIf { it != Int.MAX_VALUE },
                        id.pci, id.ci.toLong(), id.tac, earfcn, Lists.lteBand(earfcn), s.timingAdvance.takeIf { it != Int.MAX_VALUE }, op)
                }
                is CellInfoNr -> if (android.os.Build.VERSION.SDK_INT < 29) null else {
                    val s = reg.cellSignalStrength as CellSignalStrengthNr
                    val id = reg.cellIdentity as CellIdentityNr
                    Cell("5G NR", s.dbm, s.level, s.ssRsrq.takeIf { it != Int.MAX_VALUE }, s.ssSinr.takeIf { it != Int.MAX_VALUE },
                        id.pci, id.nci, id.tac, id.nrarfcn, null, null, op)
                }
                is CellInfoWcdma -> {
                    val s = reg.cellSignalStrength; val id = reg.cellIdentity
                    Cell("3G", s.dbm, s.level, null, null, id.psc, id.cid.toLong(), id.lac, id.uarfcn, null, null, op)
                }
                is CellInfoGsm -> {
                    val s = reg.cellSignalStrength; val id = reg.cellIdentity
                    Cell("2G", s.dbm, s.level, null, null, null, id.cid.toLong(), id.lac, id.arfcn, null, s.timingAdvance.takeIf { it != Int.MAX_VALUE }, op)
                }
                else -> null
            }
        } catch (_: Throwable) { null }
    }

    /** Ping using the system ping binary. */
    fun ping(host: String, count: Int = 4): String = Root.sh("ping -c $count -W 2 $host", 30)

    data class PingStats(val avg: Double, val jitter: Double, val loss: Double, val raw: String)

    fun pingStats(host: String, count: Int = 20): PingStats {
        val out = Root.sh("ping -c $count -i 0.3 -W 2 $host", 40)
        val times = Regex("time=([0-9.]+)").findAll(out).mapNotNull { it.groupValues[1].toDoubleOrNull() }.toList()
        val loss = Regex("([0-9.]+)% packet loss").find(out)?.groupValues?.get(1)?.toDoubleOrNull() ?: if (times.isEmpty()) 100.0 else 0.0
        val jitter = if (times.size > 1) times.zipWithNext { a, b -> abs(a - b) }.average() else 0.0
        return PingStats(if (times.isEmpty()) 0.0 else times.average(), jitter, loss, out)
    }

    /** Traceroute built from ping with increasing TTL. */
    fun traceroute(host: String, maxHops: Int = 20, onHop: (String) -> Unit) {
        val target = try { InetAddress.getByName(host).hostAddress } catch (_: Exception) { onHop("ناو نەدۆزرایەوە"); return }
        for (ttl in 1..maxHops) {
            val out = Root.sh("ping -c 1 -W 2 -t $ttl $host", 5)
            val from = Regex("[Ff]rom ([0-9.]+)").find(out)?.groupValues?.get(1)
                ?: Regex("bytes from ([0-9.]+)").find(out)?.groupValues?.get(1)
            val time = Regex("time=([0-9.]+)").find(out)?.groupValues?.get(1)
            onHop("$ttl.  ${from ?: "*"}  ${time?.let { "$it ms" } ?: ""}")
            if (from == target) break
        }
    }

    fun checkPort(host: String, port: Int, timeout: Int = 2500): Boolean = try {
        Socket().use { it.connect(InetSocketAddress(host, port), timeout); true }
    } catch (_: Exception) { false }

    fun publicIp(): String = try {
        val t = URL("https://www.cloudflare.com/cdn-cgi/trace").readText()
        val ip = Regex("ip=(.+)").find(t)?.groupValues?.get(1) ?: ""
        val loc = Regex("loc=(.+)").find(t)?.groupValues?.get(1) ?: ""
        val colo = Regex("colo=(.+)").find(t)?.groupValues?.get(1) ?: ""
        "$ip  ($loc, $colo)"
    } catch (e: Exception) { "هەڵە: ${e.message}" }

    data class SiteCheck(val ok: Boolean, val code: Int, val ms: Long, val note: String)

    fun checkSite(url0: String): SiteCheck {
        val url = if (url0.startsWith("http")) url0 else "https://$url0"
        return try {
            val t0 = System.currentTimeMillis()
            val c = URL(url).openConnection() as HttpURLConnection
            c.connectTimeout = 6000; c.readTimeout = 6000; c.instanceFollowRedirects = true
            c.requestMethod = "GET"
            val code = c.responseCode
            c.disconnect()
            SiteCheck(code in 200..399, code, System.currentTimeMillis() - t0, "")
        } catch (e: Exception) { SiteCheck(false, 0, 0, e.message ?: "") }
    }

    fun wakeOnLan(mac: String, broadcast: String = "255.255.255.255"): Boolean = try {
        val macBytes = mac.split(':', '-').map { it.toInt(16).toByte() }.toByteArray()
        require(macBytes.size == 6)
        val packet = ByteArray(6 + 16 * 6)
        for (i in 0 until 6) packet[i] = 0xFF.toByte()
        for (i in 1..16) System.arraycopy(macBytes, 0, packet, i * 6, 6)
        DatagramSocket().use { s ->
            s.broadcast = true
            s.send(DatagramPacket(packet, packet.size, InetAddress.getByName(broadcast), 9))
        }
        true
    } catch (_: Exception) { false }

    /** Scans the /24 of the Wi-Fi network the phone is connected to. */
    fun lanScan(onFound: (String, String) -> Unit) {
        val out = Root.sh("ip -o -4 addr show wlan0")
        val ip = Regex("inet (\\d+\\.\\d+\\.\\d+)\\.(\\d+)").find(out) ?: run { onFound("", "بە وایفایەوە نەبەستراویت"); return }
        val prefix = ip.groupValues[1]
        val pool = java.util.concurrent.Executors.newFixedThreadPool(32)
        for (i in 1..254) pool.execute {
            val host = "$prefix.$i"
            try {
                if (InetAddress.getByName(host).isReachable(600)) onFound(host, "")
            } catch (_: Exception) {}
        }
        pool.shutdown()
        pool.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS)
        val arp = Root.run("cat /proc/net/arp")
        for (l in arp.lines()) {
            val p = l.trim().split(Regex("\\s+"))
            if (p.size >= 6 && p[0].startsWith("$prefix.") && p[2] == "0x2") onFound(p[0], p[3].uppercase())
        }
    }

    /** Benchmarks DNS servers: name -> median ms (or -1). */
    suspend fun dnsBench(onEach: (String, Long) -> Unit): List<Pair<Lists.DnsServer, Long>> = withContext(Dispatchers.IO) {
        val hosts = listOf("google.com", "youtube.com", "facebook.com", "tiktok.com", "wikipedia.org", "instagram.com")
        val res = ArrayList<Pair<Lists.DnsServer, Long>>()
        for (s in Lists.dnsServers) {
            val times = hosts.map { h -> DnsProxy.queryTime(s.ip, "${(1000..9999).random()}.$h").let { if (it < 0) DnsProxy.queryTime(s.ip, h) else it } }
                .filter { it >= 0 }.sorted()
            val med = if (times.isEmpty()) -1L else times[times.size / 2]
            res += s to med
            onEach(s.name, med)
        }
        res.sortedBy { if (it.second < 0) Long.MAX_VALUE else it.second }
    }
}
