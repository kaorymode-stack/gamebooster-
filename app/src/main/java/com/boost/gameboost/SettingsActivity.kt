package com.boost.gameboost

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.boost.gameboost.databinding.ActivitySettingsBinding

class SettingsActivity : AppCompatActivity() {

    private lateinit var b: ActivitySettingsBinding
    private lateinit var prefs: Prefs

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(b.root)
        prefs = Prefs(this)

        b.btnBack.setOnClickListener { finish() }

        b.swFps.isChecked = prefs.showFps
        b.swCpu.isChecked = prefs.showCpu
        b.swGpu.isChecked = prefs.showGpu
        b.swRam.isChecked = prefs.showRam
        b.swTemp.isChecked = prefs.showTemp
        b.swAutoBoost.isChecked = prefs.autoBoost
        b.swGestures.isChecked = prefs.blockGestures
        b.swBrightness.isChecked = prefs.lockBrightness

        b.swFps.setOnCheckedChangeListener { _, v -> prefs.showFps = v }
        b.swCpu.setOnCheckedChangeListener { _, v -> prefs.showCpu = v }
        b.swGpu.setOnCheckedChangeListener { _, v -> prefs.showGpu = v }
        b.swRam.setOnCheckedChangeListener { _, v -> prefs.showRam = v }
        b.swTemp.setOnCheckedChangeListener { _, v -> prefs.showTemp = v }
        b.swAutoBoost.setOnCheckedChangeListener { _, v -> prefs.autoBoost = v }
        b.swGestures.setOnCheckedChangeListener { _, v -> prefs.blockGestures = v }
        b.swBrightness.setOnCheckedChangeListener { _, v -> prefs.lockBrightness = v }

        b.btnRestore.setOnClickListener {
            BoostEngine.restore()
            Toast.makeText(this, "Системные настройки возвращены", Toast.LENGTH_SHORT).show()
        }
    }
}