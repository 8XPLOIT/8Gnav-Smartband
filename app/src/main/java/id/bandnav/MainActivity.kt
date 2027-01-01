package id.bandnav

import android.app.Activity
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33)
            requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 96, 48, 48)
        }
        root.addView(TextView(this).apply {
            textSize = 16f
            text = "1. Izinkan BandNav membaca notifikasi.\n" +
                "2. Di Mi Fitness, aktifkan notifikasi untuk BandNav.\n" +
                "3. Tekan Tes, lalu mulai navigasi di Google Maps."
        })
        fun button(label: String, action: () -> Unit) =
            root.addView(Button(this).apply { text = label; setOnClickListener { action() } })

        button("Izin baca notifikasi") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }
        button("Tes kirim ke jam") { BandSender.send(this, "Belok kiri 200 m", "Jl. Contoh") }
        setContentView(root)
    }
}
