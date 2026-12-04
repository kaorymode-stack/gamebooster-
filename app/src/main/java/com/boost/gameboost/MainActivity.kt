package com.boost.gameboost

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import com.boost.gameboost.databinding.ActivityMainBinding
import rikka.shizuku.Shizuku

class MainActivity : AppCompatActivity() {

    private lateinit var b: ActivityMainBinding
    private lateinit var prefs: Prefs
    private lateinit var monitor: StatsMonitor
    private lateinit var adapter: GameAdapter

    private val permissionListener =
        Shizuku.OnRequestPermissionResultListener { _, result ->
            Handler(Looper.getMainLooper()).post {
                updateShizukuUi()
                if (result == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    Toast.makeText(this, "Shizuku подключён", Toast.LENGTH_SHORT).show()
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityMainBinding.inflate(layoutInflater)
        setContentView(b.root)

        prefs = Prefs(this)
        monitor = StatsMonitor(this)

        runCatching { Shizuku.addRequestPermissionResultListener(permissionListener) }

        adapter = GameAdapter { game -> launchGame(game) }
        b.rvGames.layoutManager = GridLayoutManager(this, 4)
        b.rvGames.adapter = adapter

        b.btnPanel.setOnClickListener { togglePanel() }
        b.btnBoost.setOnClickListener { doBoost() }
        b.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        b.cardShizuku.setOnClickListener { handleShizukuClick() }

        b.chipBattery.setOnClickListener { selectProfile(PerfProfile.BATTERY) }
        b.chipStandard.setOnClickListener { selectProfile(PerfProfile.STANDARD) }
        b.chipHigh.setOnClickListener { selectProfile(PerfProfile.HIGH) }
        b.chipExtreme.setOnClickListener { selectProfile(PerfProfile.EXTREME) }

        loadGames()
        highlightProfile(prefs.profile)
    }

    override fun onResume() {
        super.onResume()
        updateShizukuUi()
        b.btnPanel.text =
            if (GameBoosterService.running) "Выключить панель" else "Включить игровую панель"
        monitor.start(object : StatsMonitor.Listener {
            override fun onStats(stats: StatsMonitor.Stats) {
                b.tvFps.text = stats.fps.toString()
                b.tvCpu.text = "${stats.cpuPercent}%"
                b.tvGpu.text = if (stats.gpuPercent < 0) "н/д" else "${stats.gpuPercent}%"
                b.tvRam.text = "${stats.ramUsedMb / 1024}.${(stats.ramUsedMb % 1024) / 103}"
                b.tvRamTotal.text = "из ${stats.ramTotalMb / 1024} ГБ"
                b.tvTemp.text =
                    if (stats.tempCelsius > 0) "${stats.tempCelsius.toInt()}°C" else "—"
            }
        })
    }

    override fun onPause() {
        super.onPause()
        monitor.stop()
    }

    private fun loadGames() {
        val games = GameAppsManager.getInstalledGames(this)
        adapter.submitList(games)
        b.tvGamesEmpty.visibility = if (games.isEmpty()) View.VISIBLE else View.GONE
        b.tvGamesCount.text = "${games.size} игр"
    }

    private fun launchGame(game: GameApp) {
        if (prefs.autoBoost) BoostEngine.boost(this, prefs.profile)
        if (!GameBoosterService.running) {
            if (Settings.canDrawOverlays(this)) startPanelService()
        }
        packageManager.getLaunchIntentForPackage(game.packageName)?.let { startActivity(it) }
    }

    private fun togglePanel() {
        if (!Settings.canDrawOverlays(this)) {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
            Toast.makeText(this, "Разреши показ поверх других окон", Toast.LENGTH_LONG).show()
            return
        }
        if (GameBoosterService.running) {
            stopService(Intent(this, GameBoosterService::class.java))
            b.btnPanel.text = "Включить игровую панель"
        } else {
            startPanelService()
            b.btnPanel.text = "Выключить панель"
        }
    }

    private fun startPanelService() {
        val svc = Intent(this, GameBoosterService::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc)
        else startService(svc)
    }

    private fun doBoost() {
        val r = BoostEngine.boost(this, prefs.profile)
        val msg = buildString {
            append("Освобождено ${r.freedMb} МБ, закрыто ${r.killedApps}")
            if (r.appliedTweaks.isNotEmpty()) append("\n${r.appliedTweaks.joinToString(" • ")}")
            if (!r.shizukuUsed) append("\nВключи Shizuku для полного буста")
        }
        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
    }

    private fun selectProfile(p: PerfProfile) {
        prefs.profile = p
        highlightProfile(p)
        val r = BoostEngine.boost(this, p)
        Toast.makeText(
            this,
            if (r.shizukuUsed) "Режим «${p.title}» применён" else "Режим «${p.title}» выбран",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun highlightProfile(p: PerfProfile) {
        val chips = listOf(
            PerfProfile.BATTERY to b.chipBattery,
            PerfProfile.STANDARD to b.chipStandard,
            PerfProfile.HIGH to b.chipHigh,
            PerfProfile.EXTREME to b.chipExtreme
        )
        for ((profile, chip) in chips) {
            chip.setBackgroundResource(
                if (profile == p) R.drawable.bg_chip_active else R.drawable.bg_chip
            )
        }
        b.tvProfileHint.text = p.subtitle
    }

    private fun handleShizukuClick() {
        when {
            !ShizukuHelper.isAvailable() -> {
                Toast.makeText(
                    this,
                    "Установи и запусти Shizuku, затем вернись сюда",
                    Toast.LENGTH_LONG
                ).show()
                runCatching {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://shizuku.rikka.app/")
                        )
                    )
                }
            }
            !ShizukuHelper.hasPermission() -> ShizukuHelper.requestPermission()
            else -> Toast.makeText(this, "Shizuku уже подключён", Toast.LENGTH_SHORT).show()
        }
    }

    private fun updateShizukuUi() {
        val ok = ShizukuHelper.hasPermission()
        b.tvShizukuStatus.text = ShizukuHelper.statusText()
        b.tvShizukuHint.text =
            if (ok) "Доступны все системные твики" else "Нажми, чтобы подключить"
        b.viewShizukuDot.setBackgroundResource(
            if (ok) R.drawable.dot_green else R.drawable.dot_red
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        runCatching { Shizuku.removeRequestPermissionResultListener(permissionListener) }
    }
}