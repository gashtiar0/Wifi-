package com.professor.wifiplus

import java.io.File
import java.util.concurrent.TimeUnit

/** Runs shell commands as root (KernelSU / Magisk) through `su`. */
object Root {
    @Volatile var available: Boolean? = null

    fun check(): Boolean {
        val r = run("id")
        val ok = r.contains("uid=0")
        available = ok
        return ok
    }

    /** Runs one or many commands (newline separated) in a single su session. */
    fun run(script: String, timeoutSec: Long = 20): String {
        return try {
            val p = ProcessBuilder("su").redirectErrorStream(true).start()
            p.outputStream.bufferedWriter().use { w ->
                w.write(script)
                w.write("\nexit\n")
            }
            val out = StringBuilder()
            val reader = Thread {
                try { p.inputStream.bufferedReader().forEachLine { out.appendLine(it) } } catch (_: Exception) {}
            }
            reader.start()
            if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) p.destroy()
            reader.join(2000)
            out.toString()
        } catch (e: Exception) {
            ""
        }
    }

    fun lines(script: String): List<String> = run(script).lines().filter { it.isNotBlank() }

    /** Non-root shell, for ping and similar. */
    fun sh(cmd: String, timeoutSec: Long = 30): String {
        return try {
            val p = ProcessBuilder("sh", "-c", cmd).redirectErrorStream(true).start()
            val out = StringBuilder()
            val reader = Thread {
                try { p.inputStream.bufferedReader().forEachLine { out.appendLine(it) } } catch (_: Exception) {}
            }
            reader.start()
            if (!p.waitFor(timeoutSec, TimeUnit.SECONDS)) p.destroy()
            reader.join(2000)
            out.toString()
        } catch (e: Exception) { "" }
    }

    fun suBinaryExists(): Boolean =
        listOf("/system/bin/su", "/system/xbin/su", "/sbin/su", "/data/adb/ksu/bin/su", "/debug_ramdisk/su")
            .any { File(it).exists() }

    fun q(s: String): String = "'" + s.replace("'", "'\\''") + "'"
}
