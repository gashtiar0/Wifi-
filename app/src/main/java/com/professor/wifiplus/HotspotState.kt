package com.professor.wifiplus

import android.content.Context
import android.net.wifi.WifiManager

/** Hotspot on/off without root, through the (hidden) WifiManager API. */
object HotspotState {
    fun isOn(ctx: Context): Boolean = try {
        val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        val m = wm.javaClass.getDeclaredMethod("isWifiApEnabled")
        m.isAccessible = true
        m.invoke(wm) as Boolean
    } catch (_: Throwable) {
        try {
            val wm = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
            val m = wm.javaClass.getDeclaredMethod("getWifiApState")
            m.isAccessible = true
            (m.invoke(wm) as Int) == 13 // WIFI_AP_STATE_ENABLED
        } catch (_: Throwable) { false }
    }
}
