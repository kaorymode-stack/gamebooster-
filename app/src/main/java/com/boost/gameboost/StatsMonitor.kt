package com.boost.gameboost

import android.app.ActivityManager
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Choreographer
import java.io.File
import java.io.RandomAccessFile

class StatsMonitor(private val context: Context) {

    data class Stats(
        val fps: Int = 0,
        val cpuPercent: Int = 0,
        val gpuPercent: Int = 0,
        val ramUsedMb: Long = 0,
        val ramTotalMb: Long = 0,
        val tempCelsius: Float = 0f
    )

    interface Listener { fun onStats(stats: Stats) }

    private var listener: Listener? = null
    private val handler = Handler(Looper.getMainLooper())
    private var frames = 0
    private var lastFrameTime = 0L
    private var currentFps = 0
    private var isRunning = false
    private var lastCpuIdle = 0L
    private var lastCpuTotal = 0L

    private val frameCallback = object : Choreographer.FrameCallback {
        override fun doFrame(frameTimeNanos: Long) {
            if (!isRunning) return
            frames++
            if (lastFrameTime == 0L) lastFrameTime = frameTimeNanos
            val elapsed = frameTimeNanos - lastFrameTime
            if (elapsed >= 1_000_000_000L) {
                currentFps = (frames * 1_000_000_000.0 / elapsed).toInt()
                frames = 0
                lastFrameTime = frameTimeNanos
            }
            Choreographer.getInstance().postFrameCallback(this)
        }
    }

    private val statsRunnable = object : Runnable {
        override fun run() {
            if (!isRunning) return
            listener?.onStats(
                Stats(
                    fps = currentFps,
                    cpuPercent = readCpu(),
                    gpuPercent = readGpu(),
                    ramUsedMb = readRamUsed(),
                    ramTotalMb = readRamTotal(),
                    tempCelsius = readTemp()
                )
            )
            handler.postDelayed(this, 1000)
        }
    }

    fun start(listener: Listener) {
        this.listener = listener
        if (isRunning) return
        isRunning = true
        frames = 0
        lastFrameTime = 0L
        Choreographer.getInstance().postFrameCallback(frameCallback)
        handler.post(statsRunnable)
    }

    fun stop() {
        isRunning = false
        Choreographer.getInstance().removeFrameCallback(frameCallback)
        handler.removeCallbacks(statsRunnable)
        listener = null
    }

    private fun readCpu(): Int {
        // На Android 8+ /proc/stat закрыт для обычных приложений.
        // Считаем нагрузку по загрузке системы: берём /proc/loadavg и число ядер.
        return try {
            val raf = RandomAccessFile("/proc/stat", "r")
            val line = raf.readLine()
            raf.close()
            if (line != null && line.startsWith("cpu ")) {
                val parts = line.split(Regex("\\s+")).filter { it.isNotEmpty() }
                val user = parts[1].toLong()
                val nice = parts[2].toLong()
                val system = parts[3].toLong()
                val idle = parts[4].toLong()
                val iowait = parts[5].toLong()
                val irq = parts[6].toLong()
                val softirq = parts[7].toLong()
                val total = user + nice + system + idle + iowait + irq + softirq
                val idleAll = idle + iowait
                val diffTotal = total - lastCpuTotal
                val diffIdle = idleAll - lastCpuIdle
                lastCpuTotal = total
                lastCpuIdle = idleAll
                if (diffTotal > 0) {
                    (100.0 * (diffTotal - diffIdle) / diffTotal).toInt().coerceIn(0, 100)
                } else 0
            } else {
                readCpuByLoadAvg()
            }
        } catch (_: Exception) {
            readCpuByLoadAvg()
        }
    }

    private fun readCpuByLoadAvg(): Int {
        return try {
            val text = File("/proc/loadavg").readText().trim()
            val load1 = text.split(" ")[0].toFloat()
            val cores = Runtime.getRuntime().availableProcessors()
            ((load1 / cores) * 100).toInt().coerceIn(0, 100)
        } catch (_: Exception) {
            0
        }
    }

    private fun readGpu(): Int {
        // Snapdragon 855 (S10 Lite) отдаёт загрузку GPU в kgsl.
        val paths = listOf(
            "/sys/class/kgsl/kgsl-3d0/gpu_busy_percentage",
            "/sys/class/kgsl/kgsl-3d0/gpubusy",
            "/sys/devices/platform/kgsl-3d0.0/kgsl/kgsl-3d0/gpu_busy_percentage"
        )
        for (p in paths) {
            try {
                val f = File(p)
                if (f.exists() && f.canRead()) {
                    val raw = f.readText().trim()
                    if (raw.contains("%")) {
                        return raw.replace("%", "").trim().toFloat().toInt().coerceIn(0, 100)
                    }
                    val parts = raw.split(Regex("\\s+")).filter { it.isNotEmpty() }
                    if (parts.size >= 2) {
                        val busy = parts[0].toFloat()
                        val total = parts[1].toFloat()
                        if (total > 0) return ((busy / total) * 100).toInt().coerceIn(0, 100)
                    } else if (parts.size == 1) {
                        return parts[0].toFloat().toInt().coerceIn(0, 100)
                    }
                }
            } catch (_: Exception) { }
        }
        return -1
    }

    private fun readRamUsed(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return (mi.totalMem - mi.availMem) / (1024 * 1024)
    }

    private fun readRamTotal(): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.totalMem / (1024 * 1024)
    }

    private fun readTemp(): Float {
        return try {
            val dir = File("/sys/class/thermal")
            val zones = dir.listFiles { f -> f.name.startsWith("thermal_zone") } ?: return 0f
            for (zone in zones) {
                val typeFile = File(zone, "type")
                val tempFile = File(zone, "temp")
                if (typeFile.exists() && tempFile.exists() && tempFile.canRead()) {
                    val type = typeFile.readText().trim().lowercase()
                    if (type.contains("cpu") || type.contains("soc") ||
                        type.contains("tsens") || type.contains("battery")
                    ) {
                        val v = tempFile.readText().trim().toFloatOrNull() ?: continue
                        val celsius = if (v > 1000) v / 1000f else v
                        if (celsius in 5f..120f) return celsius
                    }
                }
            }
            0f
        } catch (_: Exception) {
            0f
        }
    }
}