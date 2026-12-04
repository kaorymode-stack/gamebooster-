package com.boost.gameboost

import android.content.pm.PackageManager
import rikka.shizuku.Shizuku
import java.io.BufferedReader
import java.io.InputStreamReader

object ShizukuHelper {

    const val REQUEST_CODE = 1001

    fun isAvailable(): Boolean = try {
        Shizuku.pingBinder()
    } catch (_: Throwable) {
        false
    }

    fun hasPermission(): Boolean = try {
        if (!Shizuku.pingBinder()) false
        else if (Shizuku.isPreV11()) false
        else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
    } catch (_: Throwable) {
        false
    }

    fun requestPermission() {
        try {
            if (Shizuku.pingBinder() && !Shizuku.isPreV11()) {
                Shizuku.requestPermission(REQUEST_CODE)
            }
        } catch (_: Throwable) { }
    }

    /** Выполняет команду через Shizuku. Возвращает вывод или null, если не вышло. */
    fun exec(command: String): String? {
        if (!hasPermission()) return null
        return try {
            val process = Shizuku.newProcess(arrayOf("sh", "-c", command), null, null)
            val out = BufferedReader(InputStreamReader(process.inputStream)).use { it.readText() }
            val err = BufferedReader(InputStreamReader(process.errorStream)).use { it.readText() }
            process.waitFor()
            if (out.isNotBlank()) out.trim() else err.trim()
        } catch (_: Throwable) {
            null
        }
    }

    fun statusText(): String = when {
        !isAvailable() -> "Shizuku не запущен"
        hasPermission() -> "Shizuku подключён"
        else -> "Shizuku без разрешения"
    }
}