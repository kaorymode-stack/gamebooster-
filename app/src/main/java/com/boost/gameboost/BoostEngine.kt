package com.boost.gameboost

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ApplicationInfo

object BoostEngine {

    data class Result(
        val freedMb: Long,
        val killedApps: Int,
        val shizukuUsed: Boolean,
        val appliedTweaks: List<String>
    )

    /** Белый список: системное и то, что ломать нельзя. */
    private val PROTECTED = listOf(
        "com.android", "com.samsung.android.incallui", "com.sec.android",
        "com.google.android.gms", "com.google.android.gsf", "android",
        "moe.shizuku.privileged.api", "com.boost.gameboost",
        "com.samsung.android.dialer", "com.samsung.android.messaging",
        "com.android.systemui", "com.samsung.android.honeyboard"
    )

    fun boost(context: Context, profile: PerfProfile): Result {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val before = freeRamMb(am)
        var killed = 0
        val tweaks = mutableListOf<String>()
        val shizuku = ShizukuHelper.hasPermission()

        // 1. Чистим фоновые процессы (без root это всё, что разрешает Android)
        try {
            val pm = context.packageManager
            for (app in pm.getInstalledApplications(0)) {
                val pkg = app.packageName
                if (PROTECTED.any { pkg.startsWith(it) }) continue
                if ((app.flags and ApplicationInfo.FLAG_SYSTEM) != 0) continue
                am.killBackgroundProcesses(pkg)
                killed++
            }
        } catch (_: Exception) { }

        // 2. Через Shizuku — реальные системные твики
        if (shizuku) {
            // Полная остановка фоновых пользовательских приложений
            val stopped = ShizukuHelper.exec(
                "am kill-all"
            )
            if (stopped != null) tweaks.add("Фон остановлен")

            // Отключаем анимации — стабильнее кадры
            if (profile.disableAnimations) {
                ShizukuHelper.exec("settings put global window_animation_scale 0")
                ShizukuHelper.exec("settings put global transition_animation_scale 0")
                ShizukuHelper.exec("settings put global animator_duration_scale 0")
                tweaks.add("Анимации выключены")
            } else {
                ShizukuHelper.exec("settings put global window_animation_scale 1")
                ShizukuHelper.exec("settings put global transition_animation_scale 1")
                ShizukuHelper.exec("settings put global animator_duration_scale 1")
            }

            // Снимаем ограничители производительности Samsung
            if (profile.unlockPower) {
                ShizukuHelper.exec("settings put global sem_enhanced_cpu_responsiveness 1")
                ShizukuHelper.exec("settings put global adaptive_battery_management_enabled 0")
                ShizukuHelper.exec("settings put global app_standby_enabled 0")
                ShizukuHelper.exec("settings put global low_power 0")
                ShizukuHelper.exec("settings put global cached_apps_freezer disabled")
                tweaks.add("Ограничители сняты")
            }

            // Снижаем разрешение рендера — главный честный источник прироста FPS
            if (profile.renderScalePercent < 100) {
                val h = (2400 * profile.renderScalePercent / 100)
                val w = (1080 * profile.renderScalePercent / 100)
                ShizukuHelper.exec("wm size ${w}x${h}")
                tweaks.add("Рендер ${profile.renderScalePercent}%")
            } else {
                ShizukuHelper.exec("wm size reset")
            }

            // Отключаем лишние службы отрисовки
            if (profile.aggressiveGpu) {
                ShizukuHelper.exec("setprop debug.hwui.renderer skiagl")
                ShizukuHelper.exec("setprop debug.sf.latch_unsignaled 1")
                tweaks.add("GPU-режим")
            }

            // Профиль питания Samsung: 0 — максимальная производительность
            if (profile.maxPower) {
                ShizukuHelper.exec("settings put global sem_power_mode 0")
                ShizukuHelper.exec("settings put secure psm_switch 0")
                tweaks.add("Макс. питание")
            }

            // Чистим кэш системы
            ShizukuHelper.exec("pm trim-caches 999999999999")
            tweaks.add("Кэш очищен")
        }

        // 3. Собственный мусор
        Runtime.getRuntime().gc()

        val after = freeRamMb(am)
        return Result(
            freedMb = (after - before).coerceAtLeast(0),
            killedApps = killed,
            shizukuUsed = shizuku,
            appliedTweaks = tweaks
        )
    }

    /** Возврат системы в обычное состояние. */
    fun restore() {
        if (!ShizukuHelper.hasPermission()) return
        ShizukuHelper.exec("wm size reset")
        ShizukuHelper.exec("settings put global window_animation_scale 1")
        ShizukuHelper.exec("settings put global transition_animation_scale 1")
        ShizukuHelper.exec("settings put global animator_duration_scale 1")
        ShizukuHelper.exec("settings put global adaptive_battery_management_enabled 1")
        ShizukuHelper.exec("settings put global app_standby_enabled 1")
        ShizukuHelper.exec("settings put global cached_apps_freezer enabled")
    }

    private fun freeRamMb(am: ActivityManager): Long {
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / (1024 * 1024)
    }
}