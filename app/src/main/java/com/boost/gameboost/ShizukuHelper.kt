package com.boost.gameboost

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

object ShizukuHelper {

    const val REQUEST_CODE = 1001

    fun isAvailable(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }

    fun hasPermission(): Boolean = try {
        if (!Shizuku.pingBinder()) false
        else if (Shizuku.isPreV11()) false
        else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) { false }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11())
                Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Throwable) { }
    }

    /** newProcess в API 13.x закрыт, вызываем через рефлексию. */
    private fun newProcess(cmd: Array<String>): Process? {
        return try {
            val m = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            m.isAccessible = true
            m.invoke(null, cmd, null, null) as? Process
        } catch (_: Throwable) {
            null
        }
    }

    fun exec(command: String): String? {
        if (!hasPermission()) return null
        return try {
            val process = newProcess(arrayOf("sh", "-c", command)) ?: return null
            val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val err = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            process.waitFor()
            if (out.isNotBlank()) out.trim() else err.trim()
        } catch (_: Throwable) { null }
    }

    fun statusText(): String = when {
        !isAvailable() -> "Shizuku не запущен"
        hasPermission() -> "Shizuku подключён"
        else -> "Shizuku без разрешения"
    }
}