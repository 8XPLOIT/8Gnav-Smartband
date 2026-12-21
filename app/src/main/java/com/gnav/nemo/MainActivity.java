package com.gnav.nemo;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.TextUtils;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.app.ActivityCompat;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

public class MainActivity extends AppCompatActivity {

    public static final String CHANNEL_ID = "8gnav_channel";
    private TextView tvStatus, tvLastNav;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        tvStatus = findViewById(R.id.tvStatus);
        tvLastNav = findViewById(R.id.tvLastNav);
        MaterialButton btnEnableAccess = findViewById(R.id.btnEnableAccess);
        MaterialButton btnTestNav = findViewById(R.id.btnTestNav);

        ensureNotificationChannel(this);
        requestNotificationPermissionIfNeeded();

        btnEnableAccess.setOnClickListener(v -> {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        });

        btnTestNav.setOnClickListener(v -> {
            sendBandNotification("Belok Kanan (150m)", "Jl. Raya Praya - Lombok Tengah");
            tvLastNav.setText("Tes terkirim: Belok Kanan (150m) -> Jl. Raya Praya");
            Toast.makeText(this, "Notifikasi tes dikirim ke 8Gnav!", Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (isNotificationServiceEnabled()) {
            tvStatus.setText("Izin Akses Notifikasi: AKTIF");
            tvStatus.setTextColor(ContextCompat.getColor(this, android.R.color.holo_green_light));
        } else {
            tvStatus.setText("Izin Akses Notifikasi: Belum Aktif");
            tvStatus.setTextColor(ContextCompat.getColor(this, R.color.accent_red));
        }
    }

    private boolean isNotificationServiceEnabled() {
        String pkgName = getPackageName();
        final String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (!TextUtils.isEmpty(flat)) {
            final String[] names = flat.split(":");
            for (String name : names) {
                final ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null && TextUtils.equals(pkgName, cn.getPackageName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, new String[]{"android.permission.POST_NOTIFICATIONS"}, 101);
            }
        }
    }

    public static void ensureNotificationChannel(android.content.Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID,
                    "8Gnav Directions",
                    NotificationManager.IMPORTANCE_HIGH
            );
            channel.setDescription("Meneruskan petunjuk arah Google Maps ke Xiaomi Smart Band 9 Pro");
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(channel);
            }
        }
    }

    private void sendBandNotification(String title, String text) {
        ensureNotificationChannel(this);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_nav)
                .setColor(ContextCompat.getColor(this, R.color.accent_red))
                .setContentTitle(title)
                .setContentText(text)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(8801, builder.build());
        }
    }
}
