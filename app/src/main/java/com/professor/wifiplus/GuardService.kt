package com.professor.wifiplus

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.net.TrafficStats
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import com.professor.wifiplus.ui.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class GuardService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // counters
    private val lastCounter = HashMap<String, Long>()
    private val minuteBytes = HashMap<String, LongArray>() // mac -> [rx, tx]
    private val rates = HashMap<String, Pair<Long, Long>>()
    private val lastActive = HashMap<String, Long>()
    private val onlineSince = HashMap<String, Long>()
    private val wasOnline = HashSet<String>()
    private var lastTick = 0L
    private var lastMinute = 0L
    private var lastHostScan = 0L
    private var hostnames: Map<String, String> = emptyMap()
    private var prevIface: String? = "?"
    private var lastTotalRx = -1L
    private var lastTotalTx = -1L
    private var lastMobRx = -1L
    private var lastMobTx = -1L
    private var idleSince = 0L
    private var lastScheduleMin = -1
    private var lastTg = 0L
    private var lastRootRetry = 0L
    @Volatile private var tgBusy = false
    private var lastPwCheck = 0L
    private val alertThrottle = HashMap<String, Long>()
    private val seenFailedMacs = HashSet<String>()
    private val heavySince = HashMap<String, Long>()
    private val bigUntil = HashMap<String, Long>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        val n = buildNotif("Wifi+ چالاکە", "")
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        else startForeground(1, n)
        Repo.serviceRunning.value = true
        scope.launch { loop() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        DnsProxy.stop()
        Repo.serviceRunning.value = false
        super.onDestroy()
    }

    private fun buildNotif(title: String, text: String): Notification {
        val pi = PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)
        return Notification.Builder(this, App.CH_GUARD)
            .setSmallIcon(R.drawable.ic_launcher)
            .setContentTitle(title)
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(pi)
            .build()
    }

    private fun throttled(key: String, ms: Long): Boolean {
        val now = System.currentTimeMillis()
        val last = alertThrottle[key] ?: 0L
        if (now - last < ms) return true
        alertThrottle[key] = now
        return false
    }

    private suspend fun loop() {
        Repo.rootOk.value = Root.check()
        if (Repo.rootOk.value == true) { NetEngine.grantUsageAccess(packageName); Optimizer.reapplyOnBoot() }
        while (scope.isActive) {
            try { tick() } catch (e: Exception) { Repo.lastError.value = e.message ?: e.toString() }
            delay(3000)
        }
    }

    private fun tick() {
        val now = System.currentTimeMillis()
        val dt = if (lastTick == 0L) 3000L else (now - lastTick).coerceAtLeast(500)
        lastTick = now
        val root = Repo.rootOk.value == true

        // ----- phone live speed -----
        val trx = TrafficStats.getTotalRxBytes(); val ttx = TrafficStats.getTotalTxBytes()
        if (lastTotalRx >= 0 && trx >= lastTotalRx) {
            Repo.liveDown.value = (trx - lastTotalRx) * 1000 / dt
            Repo.liveUp.value = (ttx - lastTotalTx) * 1000 / dt
            Repo.speedHistory.value = (Repo.speedHistory.value + (Repo.liveDown.value to Repo.liveUp.value)).takeLast(60)
        }
        lastTotalRx = trx; lastTotalTx = ttx

        // ----- hotspot interface -----
        if (!root && now - lastRootRetry > 30_000) { lastRootRetry = now; Repo.rootOk.value = Root.check() }
        val iface = if (Repo.rootOk.value == true) NetEngine.detectIface() else null
        val apOn = iface != null || HotspotState.isOn(this)
        Repo.hotspotOn.value = apOn
        if (iface != prevIface) {
            if (prevIface != "?") {
                Repo.db.hotspotState(apOn)
                Repo.db.event("hotspot", if (apOn) "هۆتسپۆت هەڵکرا (${iface ?: "?"})" else "هۆتسپۆت کوژایەوە")
            }
            prevIface = iface
            if (iface == null) DnsProxy.stop()
        }
        Repo.iface.value = iface

        val devStates = ArrayList<DevState>()
        if (iface != null && root && Prefs.guardEnabled) {
            NetEngine.setup(iface, true)
            if (!DnsProxy.running) DnsProxy.start()
            handleClients(iface, now, dt, devStates)
        } else if (root && !Prefs.guardEnabled) {
            DnsProxy.stop()
        }
        Repo.devices.value = devStates.sortedWith(compareByDescending<DevState> { it.online }.thenByDescending { it.rxRate + it.txRate })

        // ----- every minute -----
        if (now - lastMinute >= 60_000) {
            lastMinute = now
            try { minuteTasks(iface, now) } catch (e: Exception) { Repo.lastError.value = "min: ${e.message}" }
        }

        // ----- telegram -----
        if (Prefs.tgToken.isNotBlank() && now - lastTg > 5000 && !tgBusy) {
            lastTg = now
            tgBusy = true
            scope.launch { try { Telegram.poll { cmd -> handleCommand(cmd) } } finally { tgBusy = false } }
        }

        // ----- notification + widget -----
        val online = devStates.count { it.online }
        if (Prefs.liveSpeedNotif) {
            val title = "↓ ${Fmt.rate(Repo.liveDown.value)}   ↑ ${Fmt.rate(Repo.liveUp.value)}"
            val text = if (iface != null) "هۆتسپۆت: $online ئامێر بەستراوە" + (if (Prefs.pauseAll) " — ڕاگیراوە" else "") else "هۆتسپۆت کوژاوەتەوە"
            getSystemService(NotificationManager::class.java).notify(1, buildNotif(title, text))
        }
        WifiWidget.update(this, online)
        Repo.tick.value = now
    }

    private fun handleClients(iface: String, now: Long, dt: Long, out: MutableList<DevState>) {
        val neigh = NetEngine.neighbors(iface)
        if (now - lastHostScan > 30_000) { hostnames = NetEngine.hostnames(); lastHostScan = now }

        Repo.ipToMac.clear()
        neigh.forEach { Repo.ipToMac[it.ip] = it.mac }

        // register new devices
        var changed = false
        for (n in neigh) {
            var d = Repo.config[n.mac]
            val hn = hostnames[n.mac] ?: ""
            if (d == null) {
                val vendor = Lists.vendor(n.mac)
                d = Device(n.mac, hostname = hn, vendor = vendor, type = Lists.guessType(hn, vendor, n.mac), firstSeen = now, lastSeen = now, lastIp = n.ip)
                // MAC change detection: same hostname, different MAC
                if (hn.isNotBlank()) {
                    val same = Repo.config.values.firstOrNull { it.hostname.equals(hn, true) && it.mac != n.mac }
                    if (same != null) {
                        Notifier.alert(this, "MAC گۆڕاوە", "«${same.label}» بە MACی نوێ گەڕایەوە (${n.mac}). ڕێکخستنەکانی کۆپی کران.", "security")
                        d = d.copy(name = same.name, profile = same.profile, blocked = same.blocked, whitelisted = same.whitelisted,
                            blacklisted = same.blacklisted, limitKbps = same.limitKbps, dataLimitMb = same.dataLimitMb,
                            timeLimitMin = same.timeLimitMin, blockedDomains = same.blockedDomains, appLimits = same.appLimits, sound = same.sound)
                    }
                }
                Repo.db.save(d)
                changed = true
                if (Prefs.newDeviceAlert) Notifier.alert(this, "ئامێرێکی نوێ بەسترایەوە", "${d.label} — ${n.ip}", "new")
                if (Prefs.whitelistMode && !d.whitelisted) Notifier.alert(this, "ئامێری نەناسراو", "${d.label} بلۆک کرا چونکە لە لیستی سپیدا نییە", "security")
            } else if ((hn.isNotBlank() && d.hostname != hn) || d.lastIp != n.ip) {
                d.hostname = if (hn.isNotBlank()) hn else d.hostname
                if (d.type.isBlank() || d.type == "other") d.type = Lists.guessType(d.hostname, d.vendor, d.mac)
                d.lastIp = n.ip
                Repo.db.save(d); changed = true
            }
        }
        if (changed) Repo.reloadConfig()

        NetEngine.ensureAccounting(neigh.map { it.ip })
        val counters = NetEngine.counters()

        // per device deltas
        for (n in neigh) {
            val rx = counters["rx:${n.ip}"] ?: 0L
            val tx = counters["tx:${n.ip}"] ?: 0L
            val vpn = counters["vpn:${n.ip}"] ?: 0L
            val drx = delta("rx:${n.ip}", rx); val dtx = delta("tx:${n.ip}", tx)
            val dvpn = delta("vpn:${n.ip}", vpn)
            rates[n.mac] = (drx * 1000 / dt) to (dtx * 1000 / dt)
            val mb = minuteBytes.getOrPut(n.mac) { LongArray(2) }
            mb[0] += drx; mb[1] += dtx
            if (drx + dtx > 2048) lastActive[n.mac] = now
            if (dvpn > 0 && Prefs.vpnAlert && !throttled("vpn${n.mac}", 30 * 60_000L)) {
                val d = Repo.config[n.mac]
                Notifier.alert(this, "VPN ناسرایەوە", "${d?.label ?: n.mac} وا دیارە VPN یان DNSی شاراوە بەکاردەهێنێت" + if (Prefs.blockVpn) " (بلۆک کرا)" else "", "security")
            }
        }

        // big downloads: throttle a device that downloads very fast for over a minute
        if (Prefs.bigDlLimit) for (n in neigh) {
            val r = rates[n.mac]?.first ?: 0L
            if (r > Prefs.bigDlTrigger * 1024L) heavySince.putIfAbsent(n.mac, now) else heavySince.remove(n.mac)
            val hs = heavySince[n.mac]
            if (hs != null && now - hs > 60_000 && (bigUntil[n.mac] ?: 0L) < now) {
                bigUntil[n.mac] = now + 600_000L
                heavySince.remove(n.mac)
                Notifier.alert(this, "داگرتنی گەورە", "${Repo.config[n.mac]?.label ?: n.mac} فایلێکی گەورە دادەگرێت — بۆ ١٠ خولەک خێرایی سنووردار کرا", "usage")
            }
        }

        // online state & connection history
        val onlineNow = HashSet<String>()
        for (n in neigh) {
            val active = (now - (lastActive[n.mac] ?: 0L)) < 180_000
            val on = n.state in setOf("REACHABLE", "DELAY", "PROBE", "PERMANENT") || active
            if (on) onlineNow += n.mac
        }
        for (mac in onlineNow) if (mac !in wasOnline) {
            onlineSince[mac] = now
            val d = Repo.config[mac]
            Repo.db.conn(mac, true, d?.lastIp ?: "")
            d?.let { Notifier.tone(it.sound) }
        }
        for (mac in wasOnline) if (mac !in onlineNow) { Repo.db.conn(mac, false, ""); onlineSince.remove(mac) }
        wasOnline.clear(); wasOnline.addAll(onlineNow)

        // compute rules
        computeBlocks(now)
        val blocked = ArrayList<Pair<String, String>>()
        val limits = ArrayList<Triple<String, Int, String>>()
        for (d in Repo.config.values) {
            val ip = neigh.firstOrNull { it.mac == d.mac }?.ip ?: ""
            if (Repo.blockedNow.containsKey(d.mac)) blocked += d.mac to ip
            val big = Prefs.bigDlLimit && (bigUntil[d.mac] ?: 0L) > now
            val lim = when {
                big && d.limitKbps > 0 -> minOf(d.limitKbps, Prefs.bigDlCap)
                big -> Prefs.bigDlCap
                else -> d.limitKbps
            }
            if (lim > 0 && ip.isNotBlank()) limits += Triple(ip, lim, "")
        }
        val prioIp = if (Prefs.priorityMac.isNotBlank()) neigh.firstOrNull { it.mac == Prefs.priorityMac }?.ip ?: "" else ""
        NetEngine.applyRules(NetEngine.Rules(
            iface, blocked.sortedBy { it.first }, limits.sortedBy { it.first }, Prefs.pauseAll, Prefs.blockTorrent, Prefs.blockVpn,
            if (Prefs.dataSaver) Prefs.dataSaverKbps else 0, prioIp, Prefs.priorityOthersKbps
        ))

        // blocked site attempts
        if (Prefs.blockedAttemptAlert) {
            for ((mac, dom) in DnsProxy.blockedAttempts) {
                if (!throttled("ba$mac$dom", 10 * 60_000L)) {
                    Notifier.alert(this, "هەوڵی سایتی بلۆککراو", "${Repo.config[mac]?.label ?: mac} ویستی $dom بکاتەوە", "blocked")
                }
            }
        }
        DnsProxy.blockedAttempts.clear()

        // build state list
        val today = Day.today()
        for (n in neigh) {
            val d = Repo.config[n.mac] ?: continue
            val t = Repo.db.traffic(n.mac, today, today)
            val pending = minuteBytes[n.mac]?.let { it[0] + it[1] } ?: 0L
            val r = rates[n.mac] ?: (0L to 0L)
            out += DevState(d, n.mac in onlineNow, n.ip, r.first, r.second, t.first + t.second + pending, t.third,
                Repo.blockedNow.containsKey(n.mac), Repo.blockedNow[n.mac] ?: "", onlineSince[n.mac] ?: 0L)
        }
        // also show known offline devices
        for (d in Repo.config.values) if (neigh.none { it.mac == d.mac }) {
            val t = Repo.db.traffic(d.mac, today, today)
            out += DevState(d, false, d.lastIp, 0, 0, t.first + t.second, t.third, Repo.blockedNow.containsKey(d.mac), Repo.blockedNow[d.mac] ?: "", 0)
        }

        // update lastSeen occasionally
        for (mac in onlineNow) Repo.config[mac]?.let { if (now - it.lastSeen > 60_000) { it.lastSeen = now; Repo.db.save(it) } }
    }

    private fun delta(key: String, value: Long): Long {
        val last = lastCounter[key]
        lastCounter[key] = value
        return when {
            last == null -> 0L
            value >= last -> value - last
            else -> value // chain was reset
        }
    }

    private fun computeBlocks(now: Long) {
        val today = Day.today()
        val cycle = Day.cycleStart(Prefs.cycleDay)
        val profiles = Repo.db.profiles().associateBy { it.name }
        val minute = Day.minuteOfDay()
        Repo.blockedNow.clear()
        Repo.studyNow.clear()
        for (d in Repo.config.values) {
            val prof = profiles[d.profile]
            val reason = when {
                d.blocked -> "بلۆکی دەستی"
                d.blacklisted -> "لیستی ڕەش"
                Prefs.whitelistMode && !d.whitelisted -> "تەنیا ئامێرە ناسراوەکان"
                Prefs.tempLockUntil > now && !d.whitelisted -> "قوفڵی کاتی"
                d.guestUntil > 0 && now > d.guestUntil -> "کاتی میوان تەواو بوو"
                prof != null && Day.inWindow(prof.bedStart, prof.bedEnd, minute) -> "کاتی نووستن"
                d.dataLimitMb > 0 && Repo.db.traffic(d.mac, cycle).let { it.first + it.second } >= d.dataLimitMb * 1_048_576L -> "سنووری داتا تەواو بوو"
                d.guestMb > 0 && Repo.db.traffic(d.mac, cycle).let { it.first + it.second } >= d.guestMb * 1_048_576L -> "داتای میوان تەواو بوو"
                d.timeLimitMin > 0 && Repo.db.traffic(d.mac, today, today).third >= d.timeLimitMin + (if (d.bonusDay == today) d.bonusMin else 0) -> "کاتی ڕۆژانە تەواو بوو"
                else -> null
            }
            if (reason != null) Repo.blockedNow[d.mac] = reason
            if (prof != null && Day.inWindow(prof.studyStart, prof.studyEnd, minute)) Repo.studyNow[d.mac] = prof.studyStrict
        }
    }

    private fun minuteTasks(iface: String?, now: Long) {
        val today = Day.today()

        // flush device traffic + online minutes
        for ((mac, b) in minuteBytes) {
            val activeMinute = (b[0] + b[1]) > 20_000
            Repo.db.addTraffic(mac, b[0], b[1], if (activeMinute) 1 else 0)
            b[0] = 0; b[1] = 0
        }

        // app minutes + app time limits
        val hits = HashMap(DnsProxy.appMinuteHits)
        DnsProxy.appMinuteHits.clear()
        for ((mac, apps) in hits) for (a in apps) Repo.db.addAppMinute(mac, a)
        for (d in Repo.config.values) {
            if (d.appLimits.isBlank()) { Repo.appBlocked.remove(d.mac); continue }
            val used = Repo.db.appMinutes(d.mac, today)
            val blockedApps = HashSet<String>()
            for (item in d.appLimits.split(';')) {
                val app = item.substringBefore(':').trim()
                val lim = item.substringAfter(':', "").trim().toIntOrNull() ?: continue
                val bonus = if (d.bonusDay == today) d.bonusMin else 0
                if ((used[app] ?: 0) >= lim + bonus) blockedApps += app
            }
            val prev = Repo.appBlocked[d.mac] ?: emptySet()
            for (a in blockedApps - prev) Notifier.alert(this, "کاتی $a تەواو بوو", "${d.label} گەیشتە سنووری ڕۆژانەی $a", "family")
            Repo.appBlocked[d.mac] = blockedApps
        }

        // phone mobile data
        val mrx = TrafficStats.getMobileRxBytes(); val mtx = TrafficStats.getMobileTxBytes()
        if (lastMobRx >= 0 && mrx >= lastMobRx && mtx >= lastMobTx) Repo.db.addMobile(mrx - lastMobRx, mtx - lastMobTx)
        lastMobRx = mrx; lastMobTx = mtx

        // signal sample
        NetTools.cell(this)?.let { Repo.db.addSignal(it.dbm, it.type, "") }

        // plan alert
        if (Prefs.planGb > 0) {
            val cycle = Day.cycleStart(Prefs.cycleDay)
            val used = Repo.db.mobileBetween(cycle)
            val pct = used * 100 / (Prefs.planGb * 1_073_741_824L)
            if (pct >= Prefs.monthlyAlertPct && Prefs.lastPlanAlert != cycle) {
                Prefs.lastPlanAlert = cycle
                Notifier.alert(this, "داتای پاکێج", "$pct%ی پاکێجەکەت بەکارهاتووە (${Fmt.bytes(used)} لە ${Prefs.planGb} GB)", "usage")
            }
        }

        // unusual hourly usage
        val hourBytes = Repo.db.mobileHourLast()
        if (Prefs.unusualMbPerHour > 0 && hourBytes > Prefs.unusualMbPerHour * 1_048_576L && !throttled("unusual", 3_600_000L)) {
            Notifier.alert(this, "بەکارهێنانی نائاسایی", "لەم کاتژمێرەدا ${Fmt.bytes(hourBytes)} داتا بەکارهاتووە", "usage")
        }

        // midnight usage
        if (Prefs.midnightAlert && Day.hour() in 0..4) {
            for (s in Repo.devices.value) if (s.online && s.rxRate + s.txRate > 30_000 && !throttled("mid${s.d.mac}$today", 6 * 3_600_000L)) {
                Notifier.alert(this, "بەکارهێنانی نیوەشەو", "${s.d.label} لە نیوەشەودا ئینتەرنێت بەکاردەهێنێت", "family")
            }
        }

        // failed hotspot password attempts
        if (Repo.rootOk.value == true && iface != null && now - lastPwCheck > 120_000) {
            lastPwCheck = now
            for (mac in NetEngine.failedPasswordMacs()) if (seenFailedMacs.add(mac)) {
                Notifier.alert(this, "وشەی نهێنیی هەڵە", "ئامێرێک ($mac) بە وشەی نهێنیی هەڵە هەوڵی بەستنەوەی دا", "security")
                if (seenFailedMacs.size > 3) {
                    val d = Repo.config[mac] ?: Device(mac, firstSeen = now)
                    d.blacklisted = true; Repo.db.save(d); Repo.reloadConfig()
                }
            }
        }

        // hotspot schedule
        val m = Day.minuteOfDay()
        if (m != lastScheduleMin && Repo.rootOk.value == true) {
            lastScheduleMin = m
            if (m == Prefs.scheduleOn && iface == null) {
                NetEngine.startHotspot(Prefs.hsSsid, Prefs.hsPass, Prefs.hsBand)
                Repo.db.event("hotspot", "هۆتسپۆت بە خشتە هەڵکرا")
            }
            if (m == Prefs.scheduleOff && iface != null) {
                NetEngine.stopHotspot()
                Repo.db.event("hotspot", "هۆتسپۆت بە خشتە کوژایەوە")
            }
        }

        // auto off when idle
        if (iface != null && Prefs.autoOffIdleMin > 0) {
            if (Repo.devices.value.none { it.online }) {
                if (idleSince == 0L) idleSince = now
                if (now - idleSince > Prefs.autoOffIdleMin * 60_000L) {
                    NetEngine.stopHotspot(); idleSince = 0
                    Repo.db.event("hotspot", "هۆتسپۆت کوژایەوە چونکە کەس بەستراو نەبوو")
                }
            } else idleSince = 0
        } else idleSince = 0

        // weekly password change
        if (Prefs.autoPassWeekly && iface != null && now - Prefs.lastPassChange > 7 * 86_400_000L) {
            val p = Reports.genPassword()
            Prefs.hsPass = p; Prefs.lastPassChange = now
            NetEngine.stopHotspot()
            Thread.sleep(1500)
            NetEngine.startHotspot(Prefs.hsSsid, p, Prefs.hsBand)
            Notifier.alert(this, "وشەی نهێنی گۆڕا", "وشەی نهێنیی نوێی هۆتسپۆت: $p", "security")
        }

        // temperature / battery
        val bat = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val temp = (bat?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10
        if (iface != null && temp >= Prefs.tempLimit && !throttled("temp", 15 * 60_000L)) {
            Notifier.alert(this, "مۆبایلەکە گەرم بووە", "پلەی گەرمی $temp°C" + if (Prefs.thermalOff) " — هۆتسپۆت کوژایەوە" else "", "health")
            if (Prefs.thermalOff) NetEngine.stopHotspot()
        }

        // auto speed test (hourly)
        if (Prefs.autoSpeedTest && now - Prefs.lastAutoTest > 3_600_000L) {
            Prefs.lastAutoTest = now
            scope.launch { try { SpeedTest.run(this@GuardService) } catch (_: Exception) {} }
        }

        // telegram daily report at 21:00
        if (Prefs.tgDaily && Telegram.enabled && Day.hour() == 21 && Prefs.tgLastDaily != today) {
            Prefs.tgLastDaily = today
            Telegram.notify(Reports.dailyText())
        }

        // phone app firewall
        if (Repo.rootOk.value == true) {
            val uids = Prefs.sp.getStringSet("fwUids", emptySet())?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
            NetEngine.applyAppFirewall(uids)
        }

        if (Day.hour() == 3 && m % 60 == 0) Repo.db.pruneDomains(30)
    }

    private fun handleCommand(cmd: String): String {
        val parts = cmd.split(Regex("\\s+"))
        val list = Repo.devices.value
        fun pick(): DevState? = parts.getOrNull(1)?.toIntOrNull()?.let { list.getOrNull(it - 1) }
        return when (parts[0].lowercase().substringBefore('@')) {
            "/start", "/help" -> Telegram.HELP
            "/devices" -> if (list.isEmpty()) "هیچ ئامێرێک نییە" else list.mapIndexed { i, s ->
                "${i + 1}. ${if (s.online) "🟢" else "⚪"} ${s.d.label} — ${s.ip}\n   ئەمڕۆ ${Fmt.bytes(s.todayBytes)}" + if (s.blockedNow) " ⛔ ${s.blockReason}" else ""
            }.joinToString("\n")
            "/block" -> pick()?.let { s -> s.d.blocked = true; Repo.db.save(s.d); Repo.reloadConfig(); "⛔ ${s.d.label} بلۆک کرا" } ?: "ژمارەی ئامێر بنووسە: /block 1"
            "/unblock" -> pick()?.let { s -> s.d.blocked = false; Repo.db.save(s.d); Repo.reloadConfig(); "✅ ${s.d.label} ئازاد کرا" } ?: "ژمارەی ئامێر بنووسە: /unblock 1"
            "/pause" -> { Prefs.pauseAll = true; "⏸ ئینتەرنێت بۆ هەمووان ڕاگیرا" }
            "/resume" -> { Prefs.pauseAll = false; "▶️ ئینتەرنێت گەڕایەوە" }
            "/sites" -> pick()?.let { s ->
                val h = Repo.db.domains(s.d.mac, System.currentTimeMillis() - 86_400_000L, limit = 25)
                "🌐 ${s.d.label}:\n" + h.joinToString("\n") { "${Fmt.time(it.ts)} ${it.domain}" + if (it.blocked) " ⛔" else "" }
            } ?: "ژمارەی ئامێر بنووسە: /sites 1"
            "/report" -> Reports.dailyText()
            "/week" -> Reports.weeklyText()
            "/usage" -> "📶 ئەم خولە: ${Fmt.bytes(Repo.db.mobileBetween(Day.cycleStart(Prefs.cycleDay)))}" + if (Prefs.planGb > 0) " لە ${Prefs.planGb} GB" else ""
            "/hotspot_off" -> { NetEngine.stopHotspot(); "📴 هۆتسپۆت کوژایەوە" }
            else -> "فەرمانی نەناسراو. /help"
        }
    }
}
