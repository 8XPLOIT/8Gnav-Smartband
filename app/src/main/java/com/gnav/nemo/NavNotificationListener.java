package com.gnav.nemo;

import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.text.TextUtils;

public class NavNotificationListener extends NotificationListenerService {

    private String lastSignature = "";

    @Override
    public void onListenerConnected() {
        super.onListenerConnected();
        NavPrefs.setListenerBound(this, true);
    }

    @Override
    public void onListenerDisconnected() {
        super.onListenerDisconnected();
        NavPrefs.setListenerBound(this, false);
    }

    @Override
    public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || !NavPrefs.GOOGLE_MAPS_PKG.equals(sbn.getPackageName())) {
            return;
        }

        Notification notification = sbn.getNotification();
        if (notification == null || notification.extras == null) {
            return;
        }

        if ((notification.flags & Notification.FLAG_GROUP_SUMMARY) != 0) {
            return;
        }

        Bundle extras = notification.extras;
        String title = getCharSeq(extras, Notification.EXTRA_TITLE);
        String text = getCharSeq(extras, Notification.EXTRA_TEXT);
        String bigText = getCharSeq(extras, Notification.EXTRA_BIG_TEXT);
        String subText = getCharSeq(extras, Notification.EXTRA_SUB_TEXT);

        String body = !TextUtils.isEmpty(bigText) ? bigText : text;
        if (TextUtils.isEmpty(body)) {
            CharSequence[] lines = extras.getCharSequenceArray(Notification.EXTRA_TEXT_LINES);
            if (lines != null && lines.length > 0 && lines[0] != null) {
                body = lines[0].toString().trim();
            }
        }
        if (!TextUtils.isEmpty(subText) && !body.contains(subText)) {
            body = TextUtils.isEmpty(body) ? subText : (body + " (" + subText + ")");
        }

        if (TextUtils.isEmpty(title) && TextUtils.isEmpty(body)) {
            return;
        }

        String signature = title + "|" + body;
        if (signature.equals(lastSignature)) {
            return;
        }

        String dirTag = NavNotifier.detectDirectionTag(title, body);
        long now = System.currentTimeMillis();
        long cooldownMs = NavPrefs.getCooldownSeconds(this) * 1000L;
        long elapsed = now - NavPrefs.getLastSentMs(this);
        boolean directionChanged = !TextUtils.isEmpty(dirTag) && !dirTag.equals(NavPrefs.getLastSentDir(this));

        if (!directionChanged && elapsed < cooldownMs) {
            return;
        }

        lastSignature = signature;

        boolean compact = NavPrefs.isCompactFormat(this);
        String displayTitle = NavNotifier.formatTitle(title, body, compact);

        boolean posted = NavNotifier.postAlert(this, displayTitle, body);
        if (posted) {
            NavPrefs.markSent(this, dirTag);
            NavPrefs.recordEvent(this, displayTitle, "Diteruskan dari Google Maps: " + body);
        } else {
            String reason = NavNotifier.getBlockReason(this);
            if (TextUtils.isEmpty(reason)) {
                reason = "Gagal meneruskan notifikasi.";
            }
            NavPrefs.recordEvent(this, "Terblokir: " + displayTitle, reason);
        }
    }

    private String getCharSeq(Bundle extras, String key) {
        CharSequence seq = extras.getCharSequence(key);
        return seq != null ? seq.toString().trim() : "";
    }
}
