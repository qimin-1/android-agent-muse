package com.linyuan.app;

import com.linyuan.app.auto.AutoReplyText;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;

/** 前台通知与唤醒锁（V3-018 从 AutoReplyService 外提，频道/标志位不变）。 */
final class AutoReplyRuntime {

    private static final String CHANNEL_ID = "vc_autoreply_run";
    private static final int NOTIFY_ID = 9311;
    private static PowerManager.WakeLock WAKE_LOCK;

    private AutoReplyRuntime() { }

static Notification notification(AutoReplyService svc, String text) {
        try {
            NotificationManager nm = (NotificationManager) svc.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null && Build.VERSION.SDK_INT >= 26) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID, AutoReplyText.channelName(), NotificationManager.IMPORTANCE_LOW);
                ch.setDescription(AutoReplyText.channelDescription());
                nm.createNotificationChannel(ch);
            }
            Intent open = new Intent(svc, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                flags |= PendingIntent.FLAG_IMMUTABLE;
            }
            PendingIntent pi = PendingIntent.getActivity(svc, NOTIFY_ID, open, flags);
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(svc, CHANNEL_ID)
                    : new Notification.Builder(svc);
            return b.setSmallIcon(android.R.drawable.ic_dialog_email)
                    .setContentTitle(AutoReplyText.notificationTitle())
                    .setContentText(text)
                    .setContentIntent(pi)
                    .setOngoing(true)
                    .build();
        } catch (Throwable t) {

            return new Notification();
        }
    }

    static void acquireWakeLock(AutoReplyService svc) {
        try {
            PowerManager pm = (PowerManager) svc.getSystemService(Context.POWER_SERVICE);
            if (pm == null) {
                return;
            }
            WAKE_LOCK = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "linyuan:autoreply");
            WAKE_LOCK.setReferenceCounted(false);
            WAKE_LOCK.acquire(10 * 60_000L);
        } catch (Throwable ignored) { /* 忽略 */ }
    }

    static void releaseWakeLock() {
        try {
            if (WAKE_LOCK != null && WAKE_LOCK.isHeld()) {
                WAKE_LOCK.release();
            }
        } catch (Throwable ignored) { /* 忽略 */ }
        WAKE_LOCK = null;
    }
}
