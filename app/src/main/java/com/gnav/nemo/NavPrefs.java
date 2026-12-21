package com.gnav.nemo;

import android.content.Context;
import android.content.SharedPreferences;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class NavPrefs {

    public static final String PREFS_NAME = "8gnav_prefs";

    public static final String CHANNEL_ID = "8gnav_alerts_v2";
    public static final String OLD_CHANNEL_ID = "8gnav_channel";

    public static final String GOOGLE_MAPS_PKG = "com.google.android.apps.maps";
    public static final String MI_FITNESS_GLOBAL_PKG = "com.xiaomi.wearable";
    public static final String MI_FITNESS_ALT_PKG = "com.mi.health";

    public static final String KEY_LISTENER_BOUND = "listener_bound";
    public static final String KEY_COMPACT_FORMAT = "compact_format";
    public static final String KEY_COOLDOWN_SEC = "cooldown_sec";
    public static final String KEY_LAST_NOTIF_ID = "last_notif_id";
    public static final String KEY_LAST_SENT_MS = "last_sent_ms";
    public static final String KEY_LAST_SENT_DIR = "last_sent_dir";
    public static final String KEY_LAST_EVENT_TITLE = "last_event_title";
    public static final String KEY_LAST_EVENT_META = "last_event_meta";
    public static final String KEY_LAST_EVENT_MS = "last_event_ms";

    private NavPrefs() {
    }

    public static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isListenerBound(Context context) {
        return prefs(context).getBoolean(KEY_LISTENER_BOUND, false);
    }

    public static void setListenerBound(Context context, boolean bound) {
        prefs(context).edit().putBoolean(KEY_LISTENER_BOUND, bound).apply();
    }

    public static boolean isCompactFormat(Context context) {
        return prefs(context).getBoolean(KEY_COMPACT_FORMAT, true);
    }

    public static void setCompactFormat(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_COMPACT_FORMAT, enabled).apply();
    }

    public static int getCooldownSeconds(Context context) {
        int val = prefs(context).getInt(KEY_COOLDOWN_SEC, 3);
        if (val < 0) return 0;
        if (val > 15) return 15;
        return val;
    }

    public static void setCooldownSeconds(Context context, int seconds) {
        int clamped = Math.max(0, Math.min(15, seconds));
        prefs(context).edit().putInt(KEY_COOLDOWN_SEC, clamped).apply();
    }

    public static int getLastNotificationId(Context context) {
        return prefs(context).getInt(KEY_LAST_NOTIF_ID, -1);
    }

    public static int nextNotificationId(Context context) {
        int last = getLastNotificationId(context);
        int next = (last < 9100 || last >= 9199) ? 9100 : (last + 1);
        prefs(context).edit().putInt(KEY_LAST_NOTIF_ID, next).apply();
        return next;
    }

    public static long getLastSentMs(Context context) {
        return prefs(context).getLong(KEY_LAST_SENT_MS, 0L);
    }

    public static String getLastSentDir(Context context) {
        return prefs(context).getString(KEY_LAST_SENT_DIR, "");
    }

    public static void markSent(Context context, String directionKey) {
        prefs(context).edit()
                .putLong(KEY_LAST_SENT_MS, System.currentTimeMillis())
                .putString(KEY_LAST_SENT_DIR, directionKey != null ? directionKey : "")
                .apply();
    }

    public static void recordEvent(Context context, String title, String meta) {
        String timeStr = new SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(new Date());
        prefs(context).edit()
                .putString(KEY_LAST_EVENT_TITLE, title)
                .putString(KEY_LAST_EVENT_META, "[" + timeStr + "] " + meta)
                .putLong(KEY_LAST_EVENT_MS, System.currentTimeMillis())
                .apply();
    }

    public static String getLastEventTitle(Context context) {
        return prefs(context).getString(KEY_LAST_EVENT_TITLE, "Belum ada instruksi navigasi terbaca.");
    }

    public static String getLastEventMeta(Context context) {
        return prefs(context).getString(KEY_LAST_EVENT_META, "Mulai rute di Google Maps atau tekan tombol tes di atas.");
    }
}
