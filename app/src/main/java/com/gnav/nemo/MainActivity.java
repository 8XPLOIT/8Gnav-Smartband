package com.gnav.nemo;

import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.text.TextUtils;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

public class MainActivity extends AppCompatActivity {

    private static final int REQ_POST_NOTIF = 101;
    private static final String[][] TEST_SAMPLES = new String[][]{
            {"Belok kanan 150 m", "Jl. Raya Praya - Lombok Tengah"},
            {"Belok kiri 300 m", "Jl. Jenderal Sudirman"},
            {"Lurus terus 500 m", "Tetap di jalur utama menuju tujuan"}
    };

    private TextView tvOverallTitle, tvOverallBadge;
    private TextView tvListenerDesc, badgeListener;
    private TextView tvPostNotifDesc, badgePostNotif;
    private TextView tvBatteryDesc, badgeBattery;
    private TextView tvMiFitnessDesc, badgeMiFitness;
    private TextView tvCooldownValue, tvLastNav, tvLastNavMeta;

    private MaterialButton btnEnableAccess, btnRebindListener, btnEnablePostNotif, btnDisableBatteryOpt;
    private MaterialButton btnTestNow, btnTestDelayed, btnOpenMiFitness;
    private SwitchCompat switchCompactFormat;

    private int testIndex = 0;
    private int delayedCountdown = 0;
    private PowerManager.WakeLock testWakeLock;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable delayedTickRunnable;

    private final SharedPreferences.OnSharedPreferenceChangeListener prefsListener =
            (sharedPreferences, key) -> {
                if (NavPrefs.KEY_LAST_EVENT_TITLE.equals(key)
                        || NavPrefs.KEY_LAST_EVENT_META.equals(key)
                        || NavPrefs.KEY_LISTENER_BOUND.equals(key)) {
                    runOnUiThread(() -> {
                        updateLastEventUI();
                        updateChecklistUI();
                    });
                }
            };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        bindViews();
        NavNotifier.ensureChannel(this);
        setupListeners();

        switchCompactFormat.setChecked(NavPrefs.isCompactFormat(this));
        updateCooldownUI();
        updateLastEventUI();
        updateChecklistUI();
    }

    private void bindViews() {
        tvOverallTitle = findViewById(R.id.tvOverallTitle);
        tvOverallBadge = findViewById(R.id.tvOverallBadge);

        tvListenerDesc = findViewById(R.id.tvListenerDesc);
        badgeListener = findViewById(R.id.badgeListener);
        btnEnableAccess = findViewById(R.id.btnEnableAccess);
        btnRebindListener = findViewById(R.id.btnRebindListener);

        tvPostNotifDesc = findViewById(R.id.tvPostNotifDesc);
        badgePostNotif = findViewById(R.id.badgePostNotif);
        btnEnablePostNotif = findViewById(R.id.btnEnablePostNotif);

        tvBatteryDesc = findViewById(R.id.tvBatteryDesc);
        badgeBattery = findViewById(R.id.badgeBattery);
        btnDisableBatteryOpt = findViewById(R.id.btnDisableBatteryOpt);

        tvMiFitnessDesc = findViewById(R.id.tvMiFitnessDesc);
        badgeMiFitness = findViewById(R.id.badgeMiFitness);
        btnOpenMiFitness = findViewById(R.id.btnOpenMiFitness);

        btnTestNow = findViewById(R.id.btnTestNow);
        btnTestDelayed = findViewById(R.id.btnTestDelayed);

        switchCompactFormat = findViewById(R.id.switchCompactFormat);
        tvCooldownValue = findViewById(R.id.tvCooldownValue);

        tvLastNav = findViewById(R.id.tvLastNav);
        tvLastNavMeta = findViewById(R.id.tvLastNavMeta);
    }

    private void setupListeners() {
        btnEnableAccess.setOnClickListener(v -> openNotificationListenerSettings());

        btnRebindListener.setOnClickListener(v -> {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                try {
                    NotificationListenerService.requestRebind(
                            new ComponentName(this, NavNotificationListener.class)
                    );
                    Toast.makeText(this, "Mencoba menghubungkan ulang listener...", Toast.LENGTH_SHORT).show();
                } catch (Exception e) {
                    openNotificationListenerSettings();
                }
            } else {
                openNotificationListenerSettings();
            }
            handler.postDelayed(this::updateChecklistUI, 800);
        });

        btnEnablePostNotif.setOnClickListener(v -> requestOrOpenNotificationSettings());

        btnDisableBatteryOpt.setOnClickListener(v -> requestIgnoreBatteryOptimization());

        btnTestNow.setOnClickListener(v -> {
            if (!checkNotificationsOrPrompt()) {
                return;
            }
            dispatchSampleTest("Tes instan terkirim");
        });

        btnTestDelayed.setOnClickListener(v -> {
            if (!checkNotificationsOrPrompt()) {
                return;
            }
            startDelayedTest();
        });

        switchCompactFormat.setOnCheckedChangeListener((buttonView, isChecked) ->
                NavPrefs.setCompactFormat(this, isChecked));

        MaterialButton btnMinus = findViewById(R.id.btnCooldownMinus);
        MaterialButton btnPlus = findViewById(R.id.btnCooldownPlus);
        btnMinus.setOnClickListener(v -> {
            NavPrefs.setCooldownSeconds(this, NavPrefs.getCooldownSeconds(this) - 1);
            updateCooldownUI();
        });
        btnPlus.setOnClickListener(v -> {
            NavPrefs.setCooldownSeconds(this, NavPrefs.getCooldownSeconds(this) + 1);
            updateCooldownUI();
        });

        btnOpenMiFitness.setOnClickListener(v -> openMiFitnessApp());
        findViewById(R.id.btnOpenAppSettings).setOnClickListener(v -> openAppDetailsSettings());
    }

    @Override
    protected void onResume() {
        super.onResume();
        NavPrefs.prefs(this).registerOnSharedPreferenceChangeListener(prefsListener);
        updateChecklistUI();
        updateLastEventUI();
    }

    @Override
    protected void onPause() {
        NavPrefs.prefs(this).unregisterOnSharedPreferenceChangeListener(prefsListener);
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        cancelDelayedTest();
        super.onDestroy();
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, @NonNull String[] permissions, @NonNull int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_POST_NOTIF) {
            updateChecklistUI();
            if (!NavNotifier.areNotificationsReady(this)) {
                openAppNotificationSettings();
            }
        }
    }

    private void updateChecklistUI() {
        boolean listenerEnabled = isNotificationServiceEnabled();
        boolean listenerBound = NavPrefs.isListenerBound(this);
        boolean postNotifReady = NavNotifier.areNotificationsReady(this);
        boolean batteryOk = isIgnoringBatteryOptimizations();
        String miFitnessPkg = findInstalledMiFitnessPkg();

        // 1. Notification listener row (hide enable button completely when granted)
        if (listenerEnabled) {
            setBadge(badgeListener, "AKTIF", R.drawable.bg_pill_ok, R.color.status_ok);
            btnEnableAccess.setVisibility(View.GONE);
            if (listenerBound) {
                tvListenerDesc.setText("Terhubung dan siap membaca Google Maps");
                btnRebindListener.setVisibility(View.GONE);
            } else {
                tvListenerDesc.setText("Izin aktif, menunggu layanan terhubung otomatis");
                btnRebindListener.setVisibility(View.VISIBLE);
            }
        } else {
            setBadge(badgeListener, "BELUM", R.drawable.bg_pill_err, R.color.accent_red);
            tvListenerDesc.setText("Wajib aktif untuk membaca arah dari Google Maps");
            btnEnableAccess.setVisibility(View.VISIBLE);
            btnRebindListener.setVisibility(View.GONE);
        }

        // 2. Post notifications + channel row (hide button when granted)
        if (postNotifReady) {
            setBadge(badgePostNotif, "AKTIF", R.drawable.bg_pill_ok, R.color.status_ok);
            tvPostNotifDesc.setText("Channel prioritas tinggi aktif dan siap dikirim");
            btnEnablePostNotif.setVisibility(View.GONE);
        } else {
            setBadge(badgePostNotif, "BLOKIR", R.drawable.bg_pill_err, R.color.accent_red);
            String reason = NavNotifier.getBlockReason(this);
            tvPostNotifDesc.setText(TextUtils.isEmpty(reason) ? "Izin notifikasi 8Gnav belum aktif" : reason);
            btnEnablePostNotif.setVisibility(View.VISIBLE);
        }

        // 3. Battery optimization row (hide button when exempted)
        if (batteryOk) {
            setBadge(badgeBattery, "BEBAS", R.drawable.bg_pill_ok, R.color.status_ok);
            tvBatteryDesc.setText("Tidak dibatasi penghemat baterai");
            btnDisableBatteryOpt.setVisibility(View.GONE);
        } else {
            setBadge(badgeBattery, "DIBATASI", R.drawable.bg_pill_warn, R.color.status_warn);
            tvBatteryDesc.setText("Matikan pembatasan agar tetap jalan saat layar mati");
            btnDisableBatteryOpt.setVisibility(View.VISIBLE);
        }

        // 4. Mi Fitness row
        if (miFitnessPkg != null) {
            setBadge(badgeMiFitness, "ADA", R.drawable.bg_pill_ok, R.color.status_ok);
            tvMiFitnessDesc.setText("Pastikan toggle 8Gnav aktif di Notifikasi Aplikasi");
            btnOpenMiFitness.setEnabled(true);
            btnOpenMiFitness.setAlpha(1f);
        } else {
            setBadge(badgeMiFitness, "TIDAK ADA", R.drawable.bg_pill_err, R.color.accent_red);
            tvMiFitnessDesc.setText("Instal Mi Fitness lalu hubungkan Smart Band 9 Pro");
            btnOpenMiFitness.setEnabled(false);
            btnOpenMiFitness.setAlpha(0.5f);
        }

        // Overall readiness banner
        if (listenerEnabled && postNotifReady && batteryOk) {
            tvOverallTitle.setText("Semua izin 8Gnav sudah siap dipakai");
            setBadge(tvOverallBadge, "SIAP", R.drawable.bg_pill_ok, R.color.status_ok);
        } else if (listenerEnabled && postNotifReady) {
            tvOverallTitle.setText("Siap uji coba (bebaskan baterai agar stabil)");
            setBadge(tvOverallBadge, "CEK", R.drawable.bg_pill_warn, R.color.status_warn);
        } else {
            tvOverallTitle.setText("Lengkapi izin yang masih bertanda merah");
            setBadge(tvOverallBadge, "PERLU IZIN", R.drawable.bg_pill_err, R.color.accent_red);
        }
    }

    private void setBadge(TextView view, String label, int bgRes, int textColorRes) {
        view.setText(label);
        view.setBackgroundResource(bgRes);
        view.setTextColor(ContextCompat.getColor(this, textColorRes));
    }

    private void updateCooldownUI() {
        int sec = NavPrefs.getCooldownSeconds(this);
        tvCooldownValue.setText(sec == 0 ? "0 dtk" : (sec + " dtk"));
    }

    private void updateLastEventUI() {
        tvLastNav.setText(NavPrefs.getLastEventTitle(this));
        tvLastNavMeta.setText(NavPrefs.getLastEventMeta(this));
    }

    private boolean checkNotificationsOrPrompt() {
        if (NavNotifier.areNotificationsReady(this)) {
            return true;
        }
        String reason = NavNotifier.getBlockReason(this);
        new AlertDialog.Builder(this)
                .setTitle("Notifikasi 8Gnav Belum Aktif")
                .setMessage(reason + "\n\nMi Fitness tidak akan menerima apa pun jika notifikasi 8Gnav diblokir di HP.")
                .setPositiveButton("Aktifkan Sekarang", (dialog, which) -> requestOrOpenNotificationSettings())
                .setNegativeButton("Tutup", null)
                .show();
        return false;
    }

    private void dispatchSampleTest(String sourceLabel) {
        String[] sample = TEST_SAMPLES[testIndex % TEST_SAMPLES.length];
        testIndex++;

        String formattedTitle = NavNotifier.formatTitle(
                sample[0],
                sample[1],
                NavPrefs.isCompactFormat(this)
        );

        boolean sent = NavNotifier.postAlert(this, formattedTitle, sample[1]);
        if (sent) {
            NavPrefs.recordEvent(this, formattedTitle, sourceLabel + " -> " + sample[1]);
            Toast.makeText(this, "Notifikasi tes diposting. Cek bar HP & Smart Band 9 Pro.", Toast.LENGTH_SHORT).show();
        } else {
            NavPrefs.recordEvent(this, "Gagal kirim tes", NavNotifier.getBlockReason(this));
            Toast.makeText(this, "Gagal mengirim notifikasi tes.", Toast.LENGTH_SHORT).show();
        }
    }

    private void startDelayedTest() {
        cancelDelayedTest();
        delayedCountdown = 5;
        btnTestDelayed.setEnabled(false);

        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            testWakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "8Gnav:DelayedTest");
            testWakeLock.acquire(10000L);
        }

        delayedTickRunnable = new Runnable() {
            @Override
            public void run() {
                if (delayedCountdown > 0) {
                    btnTestDelayed.setText("Kunci layar sekarang... (" + delayedCountdown + ")");
                    delayedCountdown--;
                    handler.postDelayed(this, 1000L);
                } else {
                    try {
                        dispatchSampleTest("Tes tunda 5 dtk terkirim");
                    } finally {
                        resetDelayedTestUI();
                        releaseWakeLock();
                    }
                }
            }
        };
        handler.post(delayedTickRunnable);
    }

    private void cancelDelayedTest() {
        if (delayedTickRunnable != null) {
            handler.removeCallbacks(delayedTickRunnable);
            delayedTickRunnable = null;
        }
        resetDelayedTestUI();
        releaseWakeLock();
    }

    private void resetDelayedTestUI() {
        if (btnTestDelayed != null) {
            btnTestDelayed.setEnabled(true);
            btnTestDelayed.setText("Tes Tunda 5 Detik (Kunci Layar)");
        }
    }

    private void releaseWakeLock() {
        if (testWakeLock != null && testWakeLock.isHeld()) {
            try {
                testWakeLock.release();
            } catch (Exception ignored) {
            }
        }
        testWakeLock = null;
    }

    private boolean isNotificationServiceEnabled() {
        String pkgName = getPackageName();
        String flat = Settings.Secure.getString(getContentResolver(), "enabled_notification_listeners");
        if (!TextUtils.isEmpty(flat)) {
            String[] names = flat.split(":");
            for (String name : names) {
                ComponentName cn = ComponentName.unflattenFromString(name);
                if (cn != null && TextUtils.equals(pkgName, cn.getPackageName())) {
                    return true;
                }
            }
        }
        return false;
    }

    private boolean isIgnoringBatteryOptimizations() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return true;
        }
        PowerManager pm = (PowerManager) getSystemService(Context.POWER_SERVICE);
        return pm != null && pm.isIgnoringBatteryOptimizations(getPackageName());
    }

    private void requestOrOpenNotificationSettings() {
        if (Build.VERSION.SDK_INT >= 33
                && ContextCompat.checkSelfPermission(this, "android.permission.POST_NOTIFICATIONS") != PackageManager.PERMISSION_GRANTED) {
            ActivityCompat.requestPermissions(this, new String[]{"android.permission.POST_NOTIFICATIONS"}, REQ_POST_NOTIF);
        } else {
            openAppNotificationSettings();
        }
    }

    private void openNotificationListenerSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
        } catch (Exception e) {
            openAppDetailsSettings();
        }
    }

    private void openAppNotificationSettings() {
        try {
            Intent intent;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName());
            } else {
                intent = new Intent("android.settings.APP_NOTIFICATION_SETTINGS")
                        .putExtra("app_package", getPackageName())
                        .putExtra("app_uid", getApplicationInfo().uid);
            }
            startActivity(intent);
        } catch (Exception e) {
            openAppDetailsSettings();
        }
    }

    private void requestIgnoreBatteryOptimization() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M) {
            return;
        }
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception e) {
            try {
                startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
            } catch (Exception ignored) {
                openAppDetailsSettings();
            }
        }
    }

    private void openAppDetailsSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
            intent.setData(Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Exception ignored) {
        }
    }

    private String findInstalledMiFitnessPkg() {
        PackageManager pm = getPackageManager();
        String[] candidates = {NavPrefs.MI_FITNESS_GLOBAL_PKG, NavPrefs.MI_FITNESS_ALT_PKG};
        for (String pkg : candidates) {
            try {
                pm.getPackageInfo(pkg, 0);
                return pkg;
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }
        return null;
    }

    private void openMiFitnessApp() {
        String pkg = findInstalledMiFitnessPkg();
        if (pkg == null) {
            Toast.makeText(this, "Aplikasi Mi Fitness belum terinstal.", Toast.LENGTH_SHORT).show();
            return;
        }
        Intent launch = getPackageManager().getLaunchIntentForPackage(pkg);
        if (launch != null) {
            startActivity(launch);
        } else {
            Toast.makeText(this, "Tidak bisa membuka Mi Fitness.", Toast.LENGTH_SHORT).show();
        }
    }
}
