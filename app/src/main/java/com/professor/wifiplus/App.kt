package com.professor.wifiplus

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.concurrent.ConcurrentHashMap

/** Live (not persisted) state of a connected device. */
data class DevState(
    val d: Device,
    val online: Boolean,
    val ip: String,
    val rxRate: Long,     // bytes/s the device downloads
    val txRate: Long,     // bytes/s the device uploads
    val todayBytes: Long,
    val minutesToday: Int,
    val blockedNow: Boolean,
    val blockReason: String,
    val connectedSince: Long,
)

object Repo {
    lateinit var db: Db
    lateinit var app: Context

    val devices = MutableStateFlow<List<DevState>>(emptyList())
    val iface = MutableStateFlow<String?>(null)
    val hotspotOn = MutableStateFlow(false)
    val rootOk = MutableStateFlow<Boolean?>(null)
    val serviceRunning = MutableStateFlow(false)
    val liveDown = MutableStateFlow(0L)
    val liveUp = MutableStateFlow(0L)
    val speedHistory = MutableStateFlow<List<Pair<Long, Long>>>(emptyList())
    val dnsQueries = MutableStateFlow(0L)
    val dnsBlocked = MutableStateFlow(0L)
    val lastError = MutableStateFlow("")
    val tick = MutableStateFlow(0L)

    /** ip -> mac for devices on the hotspot. */
    val ipToMac = ConcurrentHashMap<String, String>()
    /** mac -> device config (cache used by DNS proxy). */
    val config = ConcurrentHashMap<String, Device>()
    /** mac -> set of apps blocked right now because their time limit ran out. */
    val appBlocked = ConcurrentHashMap<String, Set<String>>()
    /** mac -> reason if fully blocked right now. */
    val blockedNow = ConcurrentHashMap<String, String>()
    /** mac -> true if the device's profile is in study mode now (value = strict). */
    val studyNow = ConcurrentHashMap<String, Boolean>()

    fun reloadConfig() {
        val list = db.devices()
        config.clear()
        list.forEach { config[it.mac] = it }
        tick.value = System.currentTimeMillis()
    }

    fun startService(c: Context) {
        val i = Intent(c, GuardService::class.java)
        if (Build.VERSION.SDK_INT >= 26) c.startForegroundService(i) else c.startService(i)
    }

    fun stopService(c: Context) {
        c.stopService(Intent(c, GuardService::class.java))
    }
}

class App : Application() {
    override fun onCreate() {
        super.onCreate()
        Prefs.init(this)
        Repo.app = this
        Repo.db = Db(this)
        Repo.reloadConfig()
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_GUARD, "پاسەوانی Wifi+", NotificationManager.IMPORTANCE_LOW))
        nm.createNotificationChannel(NotificationChannel(CH_ALERT, "ئاگادارکردنەوەکان", NotificationManager.IMPORTANCE_HIGH))
    }

    companion object {
        const val CH_GUARD = "guard"
        const val CH_ALERT = "alerts"
    }
}
