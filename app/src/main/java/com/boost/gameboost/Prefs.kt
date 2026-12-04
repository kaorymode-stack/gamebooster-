package com.boost.gameboost

import android.content.Context

class Prefs(context: Context) {

    private val sp = context.getSharedPreferences("gameboost", Context.MODE_PRIVATE)

    var profile: PerfProfile
        get() = PerfProfile.fromName(sp.getString("profile", PerfProfile.STANDARD.name))
        set(v) = sp.edit().putString("profile", v.name).apply()

    var showFps: Boolean
        get() = sp.getBoolean("show_fps", true)
        set(v) = sp.edit().putBoolean("show_fps", v).apply()

    var showCpu: Boolean
        get() = sp.getBoolean("show_cpu", true)
        set(v) = sp.edit().putBoolean("show_cpu", v).apply()

    var showGpu: Boolean
        get() = sp.getBoolean("show_gpu", true)
        set(v) = sp.edit().putBoolean("show_gpu", v).apply()

    var showRam: Boolean
        get() = sp.getBoolean("show_ram", true)
        set(v) = sp.edit().putBoolean("show_ram", v).apply()

    var showTemp: Boolean
        get() = sp.getBoolean("show_temp", true)
        set(v) = sp.edit().putBoolean("show_temp", v).apply()

    var blockGestures: Boolean
        get() = sp.getBoolean("block_gestures", false)
        set(v) = sp.edit().putBoolean("block_gestures", v).apply()

    var lockBrightness: Boolean
        get() = sp.getBoolean("lock_brightness", false)
        set(v) = sp.edit().putBoolean("lock_brightness", v).apply()

    var autoBoost: Boolean
        get() = sp.getBoolean("auto_boost", true)
        set(v) = sp.edit().putBoolean("auto_boost", v).apply()
}