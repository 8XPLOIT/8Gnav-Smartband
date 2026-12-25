package id.bandnav.pro

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class MainActivity : Activity() {

    private lateinit var bridge: WearableBridge
    private lateinit var accessStatusText: TextView
    private lateinit var sdkStatusText: TextView
    private lateinit var payloadText: TextView
    private lateinit var metaText: TextView

    private val stateListener: (BridgeSnapshot) -> Unit = { snap ->
        runOnUiThread {
            payloadText.text = snap.lastJson
            metaText.text = "Sumber: ${snap.source} | ${snap.lastUpdatedAt}\n${snap.lastTransportNote}"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bridge = WearableBridge(applicationContext)
        setContentView(buildUi())
        requestBluetoothPermissionIfNeeded()
    }

    override fun onResume() {
        super.onResume()
        refreshAccessStatus()
        NavStateStore.addListener(stateListener)
    }

    override fun onPause() {
        NavStateStore.removeListener(stateListener)
        super.onPause()
    }

    private fun buildUi(): View {
        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#000000"))
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(28), dp(20), dp(28))
        }

        val title = TextView(this).apply {
            text = "Band9ProNav"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#F5F5F7"))
        }
        val subtitle = TextView(this).apply {
            text = "Bridge Google Maps ke Xiaomi Smart Band 9 Pro"
            textSize = 14f
            setTextColor(Color.parseColor("#A1A1AA"))
            setPadding(0, dp(4), 0, dp(18))
        }

        accessStatusText = statusLabel()
        sdkStatusText = statusLabel().apply {
            text = if (BuildConfig.HAS_XMS_SDK) {
                "Transport: ${bridge.modeLabel()}"
            } else {
                "Transport: Stub simulasi (tambahkan SDK Xiaomi ke app/libs/)"
            }
            setTextColor(Color.parseColor(if (BuildConfig.HAS_XMS_SDK) "#22C55E" else "#EF4444"))
        }

        val statusCard = card().apply {
            addView(accessStatusText)
            addView(spacer(dp(6)))
            addView(sdkStatusText)
        }

        val actionNotif = actionButton("Buka Akses Notifikasi", accent = true) {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        val actionBattery = actionButton("Setelan Baterai / Autostart") {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:$packageName")
            }
            startActivity(intent)
        }

        val simLeft = actionButton("Simulasi Belok Kiri (80 m)") {
            pushSimulation(
                NavPayload("navigating", "LEFT", "80 m", 80, "Jl. Raya Praya", "14:35", "3,2 km")
            )
        }
        val simArrive = actionButton("Simulasi Tiba") {
            pushSimulation(
                NavPayload("navigating", "ARRIVE", "0 m", 0, "Tujuan tercapai", "14:38", "0 m")
            )
        }
        val simIdle = actionButton("Reset Siaga") {
            pushSimulation(NavPayload.idle("Menunggu Google Maps"))
        }

        payloadText = TextView(this).apply {
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#F5F5F7"))
        }
        metaText = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#A1A1AA"))
            setPadding(0, dp(10), 0, 0)
        }

        val previewCard = card().apply {
            addView(TextView(this@MainActivity).apply {
                text = "PAYLOAD TERAKHIR"
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#71717A"))
                setPadding(0, 0, 0, dp(8))
            })
            addView(payloadText)
            addView(metaText)
        }

        root.addView(title)
        root.addView(subtitle)
        root.addView(statusCard)
        root.addView(spacer(dp(16)))
        root.addView(actionNotif)
        root.addView(spacer(dp(10)))
        root.addView(actionBattery)
        root.addView(spacer(dp(18)))
        root.addView(previewCard)
        root.addView(spacer(dp(16)))
        root.addView(simLeft)
        root.addView(spacer(dp(10)))
        root.addView(simArrive)
        root.addView(spacer(dp(10)))
        root.addView(simIdle)

        scroll.addView(root)
        return scroll
    }

    private fun pushSimulation(payload: NavPayload) {
        val json = payload.toJsonString()
        NavStateStore.update(json, "Simulasi via ${bridge.modeLabel()}", "SIMULASI")
        bridge.sendNavJson(json, force = true)
    }

    private fun refreshAccessStatus() {
        val enabled = isNotificationAccessEnabled()
        accessStatusText.text = if (enabled) {
            "Akses Notifikasi: AKTIF"
        } else {
            "Akses Notifikasi: BELUM AKTIF"
        }
        accessStatusText.setTextColor(Color.parseColor(if (enabled) "#22C55E" else "#EF4444"))
    }

    private fun isNotificationAccessEnabled(): Boolean {
        val flat = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        val target = ComponentName(this, MapsNavListenerService::class.java).flattenToString()
        return flat.split(":").any { it.equals(target, ignoreCase = true) }
    }

    private fun requestBluetoothPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                requestPermissions(arrayOf(Manifest.permission.BLUETOOTH_CONNECT), 101)
            }
        }
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable().apply {
            setColor(Color.parseColor("#111113"))
            cornerRadius = dp(16).toFloat()
            setStroke(dp(1), Color.parseColor("#27272A"))
        }
    }

    private fun statusLabel(): TextView = TextView(this).apply {
        textSize = 14f
        typeface = Typeface.DEFAULT_BOLD
    }

    private fun actionButton(label: String, accent: Boolean = false, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#F5F5F7"))
            minimumHeight = dp(48)
            background = GradientDrawable().apply {
                setColor(Color.parseColor(if (accent) "#EF4444" else "#18181B"))
                cornerRadius = dp(12).toFloat()
                if (!accent) setStroke(dp(1), Color.parseColor("#3F3F46"))
            }
            setOnClickListener { onClick() }
        }
    }

    private fun spacer(heightPx: Int): View = View(this).apply {
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, heightPx)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }
}
