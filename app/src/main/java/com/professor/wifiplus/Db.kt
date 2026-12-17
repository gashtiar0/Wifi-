package com.professor.wifiplus

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class Device(
    val mac: String,
    var name: String = "",
    var hostname: String = "",
    var vendor: String = "",
    var type: String = "",
    var profile: String = "",
    var blocked: Boolean = false,
    var whitelisted: Boolean = false,
    var blacklisted: Boolean = false,
    var limitKbps: Int = 0,
    var dataLimitMb: Int = 0,
    var timeLimitMin: Int = 0,
    var sound: Int = 0,
    var guestUntil: Long = 0,
    var guestMb: Int = 0,
    var firstSeen: Long = 0,
    var lastSeen: Long = 0,
    var lastIp: String = "",
    var blockedDomains: String = "",
    var appLimits: String = "",
    var bonusMin: Int = 0,
    var bonusDay: String = "",
) {
    val label: String get() = name.ifBlank { hostname.ifBlank { vendor.ifBlank { mac } } }
}

data class Profile(
    val name: String,
    var color: Int = 0,
    var bedStart: Int = -1,
    var bedEnd: Int = -1,
    var studyStart: Int = -1,
    var studyEnd: Int = -1,
    var studyStrict: Boolean = false,
)

data class DomainHit(val mac: String, val domain: String, val cat: String, val ts: Long, val blocked: Boolean, val count: Int = 1)
data class SpeedResult(val ts: Long, val down: Double, val up: Double, val ping: Double, val jitter: Double, val loss: Double, val server: String, val net: String)
data class EventRow(val ts: Long, val type: String, val msg: String)
data class SignalRow(val ts: Long, val dbm: Int, val net: String, val label: String)

object Day {
    private val f = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    fun today(): String = f.format(Date())
    fun of(ts: Long): String = f.format(Date(ts))
    fun daysAgo(n: Int): String { val c = Calendar.getInstance(); c.add(Calendar.DAY_OF_YEAR, -n); return f.format(c.time) }
    fun hour(): Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    fun minuteOfDay(): Int { val c = Calendar.getInstance(); return c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE) }
    fun cycleStart(cycleDay: Int): String {
        val c = Calendar.getInstance()
        val d = cycleDay.coerceIn(1, 28)
        if (c.get(Calendar.DAY_OF_MONTH) < d) c.add(Calendar.MONTH, -1)
        c.set(Calendar.DAY_OF_MONTH, d)
        return f.format(c.time)
    }
    fun nextCycle(cycleDay: Int): Calendar {
        val c = Calendar.getInstance()
        val d = cycleDay.coerceIn(1, 28)
        if (c.get(Calendar.DAY_OF_MONTH) >= d) c.add(Calendar.MONTH, 1)
        c.set(Calendar.DAY_OF_MONTH, d)
        return c
    }
    fun inWindow(start: Int, end: Int, now: Int = minuteOfDay()): Boolean {
        if (start < 0 || end < 0 || start == end) return false
        return if (start < end) now in start until end else now >= start || now < end
    }
}

class Db(ctx: Context) : SQLiteOpenHelper(ctx, "wifiplus.db", null, 1) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""CREATE TABLE devices(mac TEXT PRIMARY KEY, name TEXT, hostname TEXT, vendor TEXT, type TEXT, profile TEXT,
            blocked INT, whitelisted INT, blacklisted INT, limitKbps INT, dataLimitMb INT, timeLimitMin INT, sound INT,
            guestUntil INT, guestMb INT, firstSeen INT, lastSeen INT, lastIp TEXT, blockedDomains TEXT, appLimits TEXT,
            bonusMin INT, bonusDay TEXT)""")
        db.execSQL("CREATE TABLE profiles(name TEXT PRIMARY KEY, color INT, bedStart INT, bedEnd INT, studyStart INT, studyEnd INT, studyStrict INT)")
        db.execSQL("CREATE TABLE traffic(mac TEXT, day TEXT, rx INT, tx INT, minutes INT, PRIMARY KEY(mac, day))")
        db.execSQL("CREATE TABLE dev_hour(mac TEXT, day TEXT, hour INT, bytes INT, PRIMARY KEY(mac, day, hour))")
        db.execSQL("CREATE TABLE app_min(mac TEXT, day TEXT, app TEXT, minutes INT, PRIMARY KEY(mac, day, app))")
        db.execSQL("CREATE TABLE domains(id INTEGER PRIMARY KEY AUTOINCREMENT, mac TEXT, domain TEXT, cat TEXT, ts INT, blocked INT)")
        db.execSQL("CREATE INDEX idx_dom ON domains(mac, ts)")
        db.execSQL("CREATE TABLE events(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INT, type TEXT, msg TEXT)")
        db.execSQL("CREATE TABLE speed(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INT, down REAL, up REAL, ping REAL, jitter REAL, loss REAL, server TEXT, net TEXT)")
        db.execSQL("CREATE TABLE signal(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INT, dbm INT, net TEXT, label TEXT)")
        db.execSQL("CREATE TABLE hotspot_hist(id INTEGER PRIMARY KEY AUTOINCREMENT, ts INT, state INT)")
        db.execSQL("CREATE TABLE mobile_day(day TEXT PRIMARY KEY, rx INT, tx INT)")
        db.execSQL("CREATE TABLE mobile_hour(day TEXT, hour INT, bytes INT, PRIMARY KEY(day, hour))")
        db.execSQL("CREATE TABLE conn_hist(id INTEGER PRIMARY KEY AUTOINCREMENT, mac TEXT, ts INT, state INT, ip TEXT)")
    }

    override fun onUpgrade(db: SQLiteDatabase, o: Int, n: Int) {}

    private fun Cursor.s(c: String) = getString(getColumnIndexOrThrow(c)) ?: ""
    private fun Cursor.i(c: String) = getInt(getColumnIndexOrThrow(c))
    private fun Cursor.l(c: String) = getLong(getColumnIndexOrThrow(c))
    private fun Cursor.d(c: String) = getDouble(getColumnIndexOrThrow(c))

    // ---------- devices ----------
    fun devices(): List<Device> {
        val out = ArrayList<Device>()
        readableDatabase.rawQuery("SELECT * FROM devices ORDER BY lastSeen DESC", null).use { c ->
            while (c.moveToNext()) out += Device(
                c.s("mac"), c.s("name"), c.s("hostname"), c.s("vendor"), c.s("type"), c.s("profile"),
                c.i("blocked") == 1, c.i("whitelisted") == 1, c.i("blacklisted") == 1,
                c.i("limitKbps"), c.i("dataLimitMb"), c.i("timeLimitMin"), c.i("sound"),
                c.l("guestUntil"), c.i("guestMb"), c.l("firstSeen"), c.l("lastSeen"), c.s("lastIp"),
                c.s("blockedDomains"), c.s("appLimits"), c.i("bonusMin"), c.s("bonusDay")
            )
        }
        return out
    }

    fun device(mac: String): Device? = devices().firstOrNull { it.mac == mac }

    fun save(d: Device) {
        val v = ContentValues().apply {
            put("mac", d.mac); put("name", d.name); put("hostname", d.hostname); put("vendor", d.vendor)
            put("type", d.type); put("profile", d.profile)
            put("blocked", if (d.blocked) 1 else 0); put("whitelisted", if (d.whitelisted) 1 else 0)
            put("blacklisted", if (d.blacklisted) 1 else 0); put("limitKbps", d.limitKbps)
            put("dataLimitMb", d.dataLimitMb); put("timeLimitMin", d.timeLimitMin); put("sound", d.sound)
            put("guestUntil", d.guestUntil); put("guestMb", d.guestMb); put("firstSeen", d.firstSeen)
            put("lastSeen", d.lastSeen); put("lastIp", d.lastIp); put("blockedDomains", d.blockedDomains)
            put("appLimits", d.appLimits); put("bonusMin", d.bonusMin); put("bonusDay", d.bonusDay)
        }
        writableDatabase.insertWithOnConflict("devices", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteDevice(mac: String) { writableDatabase.delete("devices", "mac=?", arrayOf(mac)) }

    // ---------- profiles ----------
    fun profiles(): List<Profile> {
        val out = ArrayList<Profile>()
        readableDatabase.rawQuery("SELECT * FROM profiles", null).use { c ->
            while (c.moveToNext()) out += Profile(c.s("name"), c.i("color"), c.i("bedStart"), c.i("bedEnd"), c.i("studyStart"), c.i("studyEnd"), c.i("studyStrict") == 1)
        }
        return out
    }

    fun save(p: Profile) {
        val v = ContentValues().apply {
            put("name", p.name); put("color", p.color); put("bedStart", p.bedStart); put("bedEnd", p.bedEnd)
            put("studyStart", p.studyStart); put("studyEnd", p.studyEnd); put("studyStrict", if (p.studyStrict) 1 else 0)
        }
        writableDatabase.insertWithOnConflict("profiles", null, v, SQLiteDatabase.CONFLICT_REPLACE)
    }

    fun deleteProfile(name: String) { writableDatabase.delete("profiles", "name=?", arrayOf(name)) }

    // ---------- traffic ----------
    fun addTraffic(mac: String, rx: Long, tx: Long, minutes: Int) {
        val day = Day.today()
        val db = writableDatabase
        db.execSQL("INSERT OR IGNORE INTO traffic(mac, day, rx, tx, minutes) VALUES(?,?,0,0,0)", arrayOf(mac, day))
        db.execSQL("UPDATE traffic SET rx = rx + ?, tx = tx + ?, minutes = minutes + ? WHERE mac=? AND day=?", arrayOf<Any>(rx, tx, minutes, mac, day))
        if (rx + tx > 0) {
            val h = Day.hour()
            db.execSQL("INSERT OR IGNORE INTO dev_hour(mac, day, hour, bytes) VALUES(?,?,?,0)", arrayOf<Any>(mac, day, h))
            db.execSQL("UPDATE dev_hour SET bytes = bytes + ? WHERE mac=? AND day=? AND hour=?", arrayOf<Any>(rx + tx, mac, day, h))
        }
    }

    /** Returns rx, tx, minutes for a device since [fromDay] inclusive. */
    fun traffic(mac: String, fromDay: String, toDay: String = "9999"): Triple<Long, Long, Int> {
        readableDatabase.rawQuery("SELECT IFNULL(SUM(rx),0), IFNULL(SUM(tx),0), IFNULL(SUM(minutes),0) FROM traffic WHERE mac=? AND day>=? AND day<=?", arrayOf(mac, fromDay, toDay)).use { c ->
            if (c.moveToFirst()) return Triple(c.getLong(0), c.getLong(1), c.getInt(2))
        }
        return Triple(0, 0, 0)
    }

    fun trafficAll(fromDay: String, toDay: String = "9999"): Map<String, Long> {
        val m = HashMap<String, Long>()
        readableDatabase.rawQuery("SELECT mac, SUM(rx+tx) FROM traffic WHERE day>=? AND day<=? GROUP BY mac", arrayOf(fromDay, toDay)).use { c ->
            while (c.moveToNext()) m[c.getString(0)] = c.getLong(1)
        }
        return m
    }

    fun deviceDaily(mac: String, days: Int): List<Pair<String, Long>> =
        (days - 1 downTo 0).map { val d = Day.daysAgo(it); d to traffic(mac, d, d).let { t -> t.first + t.second } }

    fun deviceHours(mac: String, day: String): LongArray {
        val arr = LongArray(24)
        readableDatabase.rawQuery("SELECT hour, bytes FROM dev_hour WHERE mac=? AND day=?", arrayOf(mac, day)).use { c ->
            while (c.moveToNext()) arr[c.getInt(0).coerceIn(0, 23)] = c.getLong(1)
        }
        return arr
    }

    // ---------- app minutes ----------
    fun addAppMinute(mac: String, app: String) {
        val day = Day.today()
        writableDatabase.execSQL("INSERT OR IGNORE INTO app_min(mac, day, app, minutes) VALUES(?,?,?,0)", arrayOf(mac, day, app))
        writableDatabase.execSQL("UPDATE app_min SET minutes = minutes + 1 WHERE mac=? AND day=? AND app=?", arrayOf(mac, day, app))
    }

    fun appMinutes(mac: String, day: String = Day.today()): Map<String, Int> {
        val m = HashMap<String, Int>()
        readableDatabase.rawQuery("SELECT app, minutes FROM app_min WHERE mac=? AND day=?", arrayOf(mac, day)).use { c ->
            while (c.moveToNext()) m[c.getString(0)] = c.getInt(1)
        }
        return m
    }

    // ---------- domains ----------
    fun addDomain(mac: String, domain: String, cat: String, blocked: Boolean) {
        val v = ContentValues().apply {
            put("mac", mac); put("domain", domain); put("cat", cat); put("ts", System.currentTimeMillis()); put("blocked", if (blocked) 1 else 0)
        }
        writableDatabase.insert("domains", null, v)
    }

    fun domains(mac: String?, fromTs: Long, query: String = "", limit: Int = 300): List<DomainHit> {
        val out = ArrayList<DomainHit>()
        val where = StringBuilder("ts>=?")
        val args = arrayListOf(fromTs.toString())
        if (mac != null) { where.append(" AND mac=?"); args += mac }
        if (query.isNotBlank()) { where.append(" AND domain LIKE ?"); args += "%$query%" }
        readableDatabase.rawQuery("SELECT mac, domain, cat, ts, blocked FROM domains WHERE $where ORDER BY ts DESC LIMIT $limit", args.toTypedArray()).use { c ->
            while (c.moveToNext()) out += DomainHit(c.getString(0), c.getString(1), c.getString(2) ?: "", c.getLong(3), c.getInt(4) == 1)
        }
        return out
    }

    fun topDomains(mac: String?, fromTs: Long, limit: Int = 20): List<DomainHit> {
        val out = ArrayList<DomainHit>()
        val args = if (mac != null) arrayOf(fromTs.toString(), mac) else arrayOf(fromTs.toString())
        val sql = "SELECT domain, cat, MAX(ts), COUNT(*) FROM domains WHERE ts>=?" + (if (mac != null) " AND mac=?" else "") + " GROUP BY domain ORDER BY COUNT(*) DESC LIMIT $limit"
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out += DomainHit(mac ?: "", c.getString(0), c.getString(1) ?: "", c.getLong(2), false, c.getInt(3))
        }
        return out
    }

    fun categoryCounts(mac: String?, fromTs: Long): Map<String, Int> {
        val m = HashMap<String, Int>()
        val args = if (mac != null) arrayOf(fromTs.toString(), mac) else arrayOf(fromTs.toString())
        readableDatabase.rawQuery("SELECT cat, COUNT(*) FROM domains WHERE ts>=?" + (if (mac != null) " AND mac=?" else "") + " GROUP BY cat", args).use { c ->
            while (c.moveToNext()) m[c.getString(0) ?: ""] = c.getInt(1)
        }
        return m
    }

    fun pruneDomains(days: Int = 30) {
        writableDatabase.delete("domains", "ts<?", arrayOf((System.currentTimeMillis() - days * 86_400_000L).toString()))
    }

    // ---------- events ----------
    fun event(type: String, msg: String) {
        val v = ContentValues().apply { put("ts", System.currentTimeMillis()); put("type", type); put("msg", msg) }
        writableDatabase.insert("events", null, v)
    }

    fun events(type: String? = null, limit: Int = 200): List<EventRow> {
        val out = ArrayList<EventRow>()
        val sql = "SELECT ts, type, msg FROM events" + (if (type != null) " WHERE type=?" else "") + " ORDER BY ts DESC LIMIT $limit"
        readableDatabase.rawQuery(sql, if (type != null) arrayOf(type) else null).use { c ->
            while (c.moveToNext()) out += EventRow(c.getLong(0), c.getString(1), c.getString(2))
        }
        return out
    }

    // ---------- speed ----------
    fun addSpeed(r: SpeedResult) {
        val v = ContentValues().apply {
            put("ts", r.ts); put("down", r.down); put("up", r.up); put("ping", r.ping); put("jitter", r.jitter)
            put("loss", r.loss); put("server", r.server); put("net", r.net)
        }
        writableDatabase.insert("speed", null, v)
    }

    fun speeds(limit: Int = 200): List<SpeedResult> {
        val out = ArrayList<SpeedResult>()
        readableDatabase.rawQuery("SELECT * FROM speed ORDER BY ts DESC LIMIT $limit", null).use { c ->
            while (c.moveToNext()) out += SpeedResult(c.l("ts"), c.d("down"), c.d("up"), c.d("ping"), c.d("jitter"), c.d("loss"), c.s("server"), c.s("net"))
        }
        return out
    }

    // ---------- signal ----------
    fun addSignal(dbm: Int, net: String, label: String) {
        val v = ContentValues().apply { put("ts", System.currentTimeMillis()); put("dbm", dbm); put("net", net); put("label", label) }
        writableDatabase.insert("signal", null, v)
    }

    fun signals(label: String? = null, fromTs: Long = 0, limit: Int = 500): List<SignalRow> {
        val out = ArrayList<SignalRow>()
        val sql = "SELECT ts, dbm, net, label FROM signal WHERE ts>=?" + (if (label != null) " AND label=?" else "") + " ORDER BY ts DESC LIMIT $limit"
        val args = if (label != null) arrayOf(fromTs.toString(), label) else arrayOf(fromTs.toString())
        readableDatabase.rawQuery(sql, args).use { c ->
            while (c.moveToNext()) out += SignalRow(c.getLong(0), c.getInt(1), c.getString(2) ?: "", c.getString(3) ?: "")
        }
        return out
    }

    fun roomSignals(): List<Pair<String, Int>> {
        val out = ArrayList<Pair<String, Int>>()
        readableDatabase.rawQuery("SELECT label, AVG(dbm) FROM signal WHERE label<>'' GROUP BY label ORDER BY AVG(dbm) DESC", null).use { c ->
            while (c.moveToNext()) out += c.getString(0) to c.getDouble(1).toInt()
        }
        return out
    }

    // ---------- hotspot / connections ----------
    fun hotspotState(on: Boolean) {
        val v = ContentValues().apply { put("ts", System.currentTimeMillis()); put("state", if (on) 1 else 0) }
        writableDatabase.insert("hotspot_hist", null, v)
    }

    fun hotspotHistory(limit: Int = 100): List<Pair<Long, Boolean>> {
        val out = ArrayList<Pair<Long, Boolean>>()
        readableDatabase.rawQuery("SELECT ts, state FROM hotspot_hist ORDER BY ts DESC LIMIT $limit", null).use { c ->
            while (c.moveToNext()) out += c.getLong(0) to (c.getInt(1) == 1)
        }
        return out
    }

    fun conn(mac: String, on: Boolean, ip: String) {
        val v = ContentValues().apply { put("mac", mac); put("ts", System.currentTimeMillis()); put("state", if (on) 1 else 0); put("ip", ip) }
        writableDatabase.insert("conn_hist", null, v)
    }

    fun connHistory(mac: String?, limit: Int = 100): List<Triple<String, Long, Boolean>> {
        val out = ArrayList<Triple<String, Long, Boolean>>()
        val sql = "SELECT mac, ts, state FROM conn_hist" + (if (mac != null) " WHERE mac=?" else "") + " ORDER BY ts DESC LIMIT $limit"
        readableDatabase.rawQuery(sql, if (mac != null) arrayOf(mac) else null).use { c ->
            while (c.moveToNext()) out += Triple(c.getString(0), c.getLong(1), c.getInt(2) == 1)
        }
        return out
    }

    // ---------- phone mobile data ----------
    fun addMobile(rx: Long, tx: Long) {
        val day = Day.today()
        val db = writableDatabase
        db.execSQL("INSERT OR IGNORE INTO mobile_day(day, rx, tx) VALUES(?,0,0)", arrayOf(day))
        db.execSQL("UPDATE mobile_day SET rx = rx + ?, tx = tx + ? WHERE day=?", arrayOf<Any>(rx, tx, day))
        val h = Day.hour()
        db.execSQL("INSERT OR IGNORE INTO mobile_hour(day, hour, bytes) VALUES(?,?,0)", arrayOf<Any>(day, h))
        db.execSQL("UPDATE mobile_hour SET bytes = bytes + ? WHERE day=? AND hour=?", arrayOf<Any>(rx + tx, day, h))
    }

    fun mobileBetween(from: String, to: String = "9999"): Long {
        readableDatabase.rawQuery("SELECT IFNULL(SUM(rx+tx),0) FROM mobile_day WHERE day>=? AND day<=?", arrayOf(from, to)).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        return 0
    }

    fun mobileDays(days: Int): List<Pair<String, Long>> =
        (days - 1 downTo 0).map { val d = Day.daysAgo(it); d to mobileBetween(d, d) }

    /** Average bytes per hour-of-day over the last [days] days. */
    fun mobileHourProfile(days: Int = 14): LongArray {
        val arr = LongArray(24)
        readableDatabase.rawQuery("SELECT hour, AVG(bytes) FROM mobile_hour WHERE day>=? GROUP BY hour", arrayOf(Day.daysAgo(days))).use { c ->
            while (c.moveToNext()) arr[c.getInt(0).coerceIn(0, 23)] = c.getDouble(1).toLong()
        }
        return arr
    }

    fun mobileHourLast(): Long {
        readableDatabase.rawQuery("SELECT IFNULL(bytes,0) FROM mobile_hour WHERE day=? AND hour=?", arrayOf(Day.today(), Day.hour().toString())).use { c ->
            if (c.moveToFirst()) return c.getLong(0)
        }
        return 0
    }
}
