package com.boost.gameboost

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.view.Gravity
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import com.boost.gameboost.databinding.OverlayPanelBinding

class GameBoosterService : Service(), StatsMonitor.Listener {

    companion object {
        var running = false
        const val ACTION_STOP = "com.boost.gameboost.STOP"
    }

    private lateinit var wm: WindowManager
    private lateinit var prefs: Prefs
    private lateinit var monitor: StatsMonitor

    private var badgeView: View? = null
    private var panelBinding: OverlayPanelBinding? = null
    private var blockerView: View? = null

    private var badgeParams: WindowManager.LayoutParams? = null
    private var panelOpen = false

    private var lastStats = StatsMonitor.Stats()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        running = true
        prefs = Prefs(this)
        monitor = StatsMonitor(this)
        wm = getSystemService(WINDOW_SERVICE) as WindowManager
        startAsForeground()
        showBadge()
        monitor.start(this)
        if (prefs.blockGestures) enableGestureBlocker(true)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    // ---------- Бейдж (компактный индикатор) ----------

    private fun showBadge() {
        val view = LayoutInflater.from(this).inflate(R.layout.overlay_badge, null)
        badgeView = view

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = 16
            y = 180
        }
        badgeParams = params

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var moved = false

        view.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    moved = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchX).toInt()
                    val dy = (event.rawY - touchY).toInt()
                    if (kotlin.math.abs(dx) > 12 || kotlin.math.abs(dy) > 12) moved = true
                    params.x = startX + dx
                    params.y = startY + dy
                    runCatching { wm.updateViewLayout(view, params) }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (!moved) togglePanel()
                    true
                }
                else -> false
            }
        }

        wm.addView(view, params)
    }

    // ---------- Большая панель ----------

    private fun togglePanel() {
        if (panelOpen) closePanel() else openPanel()
    }

    private fun openPanel() {
        val b = OverlayPanelBinding.inflate(LayoutInflater.from(this))
        panelBinding = b

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT
        )

        b.root.setOnClickListener { closePanel() }
        b.card.setOnClickListener { }

        b.btnClose.setOnClickListener { closePanel() }

        b.btnBoost.setOnClickListener {
            val result = BoostEngine.boost(this, prefs.profile)
            b.tvBoostResult.text = buildString {
                append("Освобождено ${result.freedMb} МБ, приложений: ${result.killedApps}")
                if (result.appliedTweaks.isNotEmpty()) {
                    append("\n")
                    append(result.appliedTweaks.joinToString(" • "))
                }
                if (!result.shizukuUsed) append("\nShizuku выключен: базовый режим")
            }
            b.tvBoostResult.visibility = View.VISIBLE
        }

        b.chipBattery.setOnClickListener { applyProfile(PerfProfile.BATTERY) }
        b.chipStandard.setOnClickListener { applyProfile(PerfProfile.STANDARD) }
        b.chipHigh.setOnClickListener { applyProfile(PerfProfile.HIGH) }
        b.chipExtreme.setOnClickListener { applyProfile(PerfProfile.EXTREME) }

        b.swGestures.isChecked = prefs.blockGestures
        b.swGestures.setOnCheckedChangeListener { _, checked ->
            prefs.blockGestures = checked
            enableGestureBlocker(checked)
        }

        b.swBrightness.isChecked = prefs.lockBrightness
        b.swBrightness.setOnCheckedChangeListener { _, checked ->
            prefs.lockBrightness = checked
            applyBrightnessLock(checked)
        }

        b.btnStop.setOnClickListener {
            BoostEngine.restore()
            stopSelf()
        }

        highlightProfile(prefs.profile)
        renderPanelStats(lastStats)

        wm.addView(b.root, params)
        panelOpen = true
    }

    private fun closePanel() {
        panelBinding?.let { runCatching { wm.removeView(it.root) } }
        panelBinding = null
        panelOpen = false
    }

    private fun applyProfile(p: PerfProfile) {
        prefs.profile = p
        highlightProfile(p)
        val result = BoostEngine.boost(this, p)
        panelBinding?.tvBoostResult?.apply {
            text = if (result.shizukuUsed) {
                "Режим «${p.title}» применён\n${result.appliedTweaks.joinToString(" • ")}"
            } else {
                "Режим «${p.title}» выбран. Для системных твиков включи Shizuku"
            }
            visibility = View.VISIBLE
        }
    }

    private fun highlightProfile(p: PerfProfile) {
        val b = panelBinding ?: return
        val chips = listOf(
            PerfProfile.BATTERY to b.chipBattery,
            PerfProfile.STANDARD to b.chipStandard,
            PerfProfile.HIGH to b.chipHigh,
            PerfProfile.EXTREME to b.chipExtreme
        )
        for ((profile, chip) in chips) {
            chip.isSelected = profile == p
            chip.setBackgroundResource(
                if (profile == p) R.drawable.bg_chip_active else R.drawable.bg_chip
            )
        }
    }

    // ---------- Блокировка жестов ----------

    private fun enableGestureBlocker(enable: Boolean) {
        if (enable) {
            if (blockerView != null) return
            val view = View(this)
            val params = WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                dp(28),
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT
            ).apply { gravity = Gravity.BOTTOM }
            view.setOnTouchListener { _, _ -> true }
            runCatching { wm.addView(view, params) }
            blockerView = view
        } else {
            blockerView?.let { runCatching { wm.removeView(it) } }
            blockerView = null
        }
    }

    private fun applyBrightnessLock(enable: Boolean) {
        if (!ShizukuHelper.hasPermission()) return
        if (enable) {
            ShizukuHelper.exec("settings put system screen_brightness_mode 0")
        } else {
            ShizukuHelper.exec("settings put system screen_brightness_mode 1")
        }
    }

    // ---------- Статистика ----------

    override fun onStats(stats: StatsMonitor.Stats) {
        lastStats = stats
        badgeView?.findViewById<android.widget.TextView>(R.id.tvBadge)?.text =
            buildString {
                if (prefs.showFps) append("${stats.fps} FPS")
                if (prefs.showTemp && stats.tempCelsius > 0) {
                    append("  ${stats.tempCelsius.toInt()}°")
                }
            }
        if (panelOpen) renderPanelStats(stats)
    }

    private fun renderPanelStats(s: StatsMonitor.Stats) {
        val b = panelBinding ?: return
        b.tvFpsValue.text = if (prefs.showFps) s.fps.toString() else "—"
        b.tvCpuValue.text = if (prefs.showCpu) "${s.cpuPercent}%" else "—"
        b.tvGpuValue.text =
            if (!prefs.showGpu) "—" else if (s.gpuPercent < 0) "н/д" else "${s.gpuPercent}%"
        b.tvRamValue.text =
            if (prefs.showRam) "${s.ramUsedMb / 1024}.${(s.ramUsedMb % 1024) / 103} ГБ" else "—"
        b.tvTempValue.text =
            if (prefs.showTemp && s.tempCelsius > 0) "${s.tempCelsius.toInt()}°C" else "—"
        b.tvRamSub.text = "из ${s.ramTotalMb / 1024} ГБ"
        b.tvShizuku.text = ShizukuHelper.statusText()
    }

    // ---------- Служебное ----------

    private fun startAsForeground() {
        val channelId = "gameboost_panel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(
                NotificationChannel(channelId, "Game Booster+", NotificationManager.IMPORTANCE_LOW)
            )
        }
        val n: Notification = Notification.Builder(this, channelId)
            .setContentTitle("Game Booster+ работает")
            .setContentText("Нажми на значок FPS, чтобы открыть панель")
            .setSmallIcon(R.drawable.ic_stat_boost)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(7, n)
        }
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        super.onDestroy()
        running = false
        monitor.stop()
        closePanel()
        enableGestureBlocker(false)
        badgeView?.let { runCatching { wm.removeView(it) } }
        badgeView = null
    }
}