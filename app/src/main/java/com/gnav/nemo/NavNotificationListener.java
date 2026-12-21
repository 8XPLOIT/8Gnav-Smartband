package com.gnav.nemo;

import android.app.Notification;
import android.app.NotificationManager;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;

public class NavNotificationListener extends NotificationListenerService {

    private static final String GOOGLE_MAPS_PKG = "com.google.android.apps.maps";
    private String lastContent = "";

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !GOOGLE_MAPS_PKG.equals(sbn.getPackageName())) {
            return;
        }

        Notification notification = sbn.getNotification();
        if (notification == null || notification.extras == null) {
            return;
        }

        Bundle extras = notification.extras;
        CharSequence titleSeq = extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence textSeq = extras.getCharSequence(Notification.EXTRA_TEXT);
        CharSequence subTextSeq = extras.getCharSequence(Notification.EXTRA_SUB_TEXT);

        String title = titleSeq != null ? titleSeq.toString().trim() : "";
        String text = textSeq != null ? textSeq.toString().trim() : "";
        String subText = subTextSeq != null ? subTextSeq.toString().trim() : "";

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(text)) {
            return;
        }

        String combined = title + "|" + text;
        if (combined.equals(lastContent)) {
            return;
        }
        lastContent = combined;

        String displayTitle = !TextUtils.isEmpty(title) ? title : "Navigasi";
        String displayBody = text;
        if (!TextUtils.isEmpty(subText)) {
            displayBody = displayBody + " (" + subText + ")";
        }

        forwardToBand(displayTitle, displayBody);
    }

    private void forwardToBand(String title, String body) {
        MainActivity.ensureNotificationChannel(this);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(this, MainActivity.CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_stat_nav)
                .setColor(ContextCompat.getColor(this, R.color.accent_red))
                .setContentTitle(title)
                .setContentText(body)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setCategory(NotificationCompat.CATEGORY_NAVIGATION)
                .setAutoCancel(true);

        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager != null) {
            manager.notify(8801, builder.build());
        }
    }
}
