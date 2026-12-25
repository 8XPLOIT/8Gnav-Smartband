package com.nemospiritgeek.band9pronav

import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import com.nemospiritgeek.band9pronav.data.NavPrefs
import com.nemospiritgeek.band9pronav.databinding.ActivitySettingsBinding
import com.nemospiritgeek.band9pronav.service.BandNotifier
import com.nemospiritgeek.band9pronav.service.MapsBridgeListenerService

class SettingsActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySettingsBinding
    private lateinit var prefs: NavPrefs
    private lateinit var notifier: BandNotifier

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ActivitySettingsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        val basePad = resources.getDimensionPixelSize(R.dimen.space_lg)
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.settingsContent.updatePadding(
                left = basePad + bars.left,
                right = basePad + bars.right,
                top = basePad + bars.top,
                bottom = basePad + bars.bottom
            )
            insets
        }

        prefs = NavPrefs(this)
        notifier = BandNotifier(this)

        binding.btnBack.setOnClickListener { finish() }

        binding.switchDarkMap.isChecked = prefs.darkMapTiles
        binding.switchDarkMap.setOnCheckedChangeListener { _, checked ->
            prefs.darkMapTiles = checked
        }

        binding.switchAlertPulse.isChecked = prefs.alertPulseEnabled
        binding.switchAlertPulse.setOnCheckedChangeListener { _, checked ->
            prefs.alertPulseEnabled = checked
        }

        binding.switchCompactBand.isChecked = prefs.bandCompactMode
        binding.switchCompactBand.setOnCheckedChangeListener { _, checked ->
            prefs.bandCompactMode = checked
        }

        binding.switchMapsBridge.isChecked = prefs.mapsBridgeEnabled
        binding.switchMapsBridge.setOnCheckedChangeListener { _, checked ->
            prefs.mapsBridgeEnabled = checked
            if (checked && !isNotificationListenerEnabled()) {
                startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
            }
        }

        binding.btnOpenNotifAccess.setOnClickListener {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }

        binding.btnTestBand.setOnClickListener {
            notifier.postTestAlert()
            Toast.makeText(this, R.string.toast_test_sent, Toast.LENGTH_SHORT).show()
        }

        binding.btnAppBatteryInfo.setOnClickListener {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", packageName, null)
            }
            startActivity(intent)
        }
    }

    override fun onResume() {
        super.onResume()
        val enabled = isNotificationListenerEnabled()
        binding.tvBridgeStatus.text = if (enabled) {
            getString(R.string.status_listener_on)
        } else {
            getString(R.string.status_listener_off)
        }
    }

    private fun isNotificationListenerEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val target = ComponentName(this, MapsBridgeListenerService::class.java).flattenToString()
        return flat.contains(target)
    }
}
