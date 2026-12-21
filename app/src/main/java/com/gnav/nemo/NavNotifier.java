package com.gnav.nemo;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.Locale;

public class NavNotifier {

    private NavNotifier() {
    }

    public static void ensureChannel(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager == null) {
                return;
            }
            if (manager.getNotificationChannel(NavPrefs.OLD_CHANNEL_ID) != null) {
                manager.deleteNotificationChannel(NavPrefs.OLD_CHANNEL_ID);
            }
            NotificationChannel existing = manager.getNotificationChannel(NavPrefs.CHANNEL_ID);
            if (existing == null) {
                NotificationChannel channel = new NotificationChannel(
                        NavPrefs.CHANNEL_ID,
                        "8Gnav Arah Navigasi",
                        NotificationManager.IMPORTANCE_HIGH
                );
                channel.setDescription("Meneruskan notifikasi petunjuk arah Google Maps ke Xiaomi Smart Band 9 Pro lewat Mi Fitness");
                channel.enableVibration(true);
                channel.setVibrationPattern(new long[]{0, 220, 100, 220});
                channel.enableLights(true);
                channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
                manager.createNotificationChannel(channel);
            }
        }
    }

    public static boolean areNotificationsReady(Context context) {
        ensureChannel(context);
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return false;
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                NotificationChannel channel = manager.getNotificationChannel(NavPrefs.CHANNEL_ID);
                if (channel != null && channel.getImportance() < NotificationManager.IMPORTANCE_DEFAULT) {
                    return false;
                }
            }
        }
        return true;
    }

    public static String getBlockReason(Context context) {
        if (!NotificationManagerCompat.from(context).areNotificationsEnabled()) {
            return "Izin notifikasi aplikasi 8Gnav masih mati/diblokir.";
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationManager manager = context.getSystemService(NotificationManager.class);
            if (manager != null) {
                NotificationChannel channel = manager.getNotificationChannel(NavPrefs.CHANNEL_ID);
                if (channel != null && channel.getImportance() < NotificationManager.IMPORTANCE_DEFAULT) {
                    return "Channel '8Gnav Arah Navigasi' disenyapkan atau dimatikan.";
                }
            }
        }
        return "";
    }

    public static String detectDirectionTag(String title, String body) {
        String combined = ((title != null ? title : "") + " " + (body != null ? body : ""))
                .toLowerCase(Locale.ROOT);

        if (combined.contains("putar balik") || combined.contains("u-turn") || combined.contains("uturn")) {
            return "PUTAR BALIK";
        }
        if (combined.contains("bundaran") || combined.contains("roundabout")) {
            return "BUNDARAN";
        }
        if (combined.contains("tiba") || combined.contains("sampai") || combined.contains("arrived") || combined.contains("destination")) {
            return "TIBA";
        }
        if (combined.contains("kanan") || combined.contains("right")) {
            return "KANAN";
        }
        if (combined.contains("kiri") || combined.contains("left")) {
            return "KIRI";
        }
        if (combined.contains("lurus") || combined.contains("terus") || combined.contains("continue") || combined.contains("straight") || combined.contains("head ")) {
            return "LURUS";
        }
        return "";
    }

    public static String formatTitle(String rawTitle, String rawBody, boolean compactFormat) {
        String base = !TextUtils.isEmpty(rawTitle) ? rawTitle.trim() : "Navigasi";
        if (!compactFormat) {
            return base;
        }
        String tag = detectDirectionTag(rawTitle, rawBody);
        if (TextUtils.isEmpty(tag)) {
            return base;
        }
        String prefix = "[" + tag + "] ";
        if (base.toUpperCase(Locale.ROOT).startsWith(prefix)) {
            return base;
        }
        return prefix + base;
    }

    public static boolean postAlert(Context context, String title, String body) {
        if (!areNotificationsReady(context)) {
            return false;
        }

        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return false;
        }

        int prevId = NavPrefs.getLastNotificationId(context);
        if (prevId > 0) {
            manager.cancel(prevId);
        }
        int newId = NavPrefs.nextNotificationId(context);

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        int piFlags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            piFlags |= PendingIntent.FLAG_IMMUTABLE;
        }
        PendingIntent contentIntent = PendingIntent.getActivity(context, 0, openIntent, piFlags);

        String safeTitle = TextUtils.isEmpty(title) ? "8Gnav" : title;
        String safeBody = body != null ? body : "";

        // Use CATEGORY_MESSAGE + ongoing=false so Mi Fitness mirrors it reliably to Smart Band 9 Pro
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, NavPrefs.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_nav)
                .setColor(ContextCompat.getColor(context, R.color.accent_red))
                .setContentTitle(safeTitle)
                .setContentText(safeBody)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(safeBody))
                .setCategory(NotificationCompat.CATEGORY_MESSAGE)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setWhen(System.currentTimeMillis())
                .setShowWhen(true)
                .setOngoing(false)
                .setOnlyAlertOnce(false)
                .setAutoCancel(true)
                .setContentIntent(contentIntent);

        try {
            manager.notify(newId, builder.build());
            return true;
        } catch (SecurityException e) {
            return false;
        }
    }
}
