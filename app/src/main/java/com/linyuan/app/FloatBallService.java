package com.linyuan.app;

import com.linyuan.app.ui.BallWaveView;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;

public class FloatBallService extends Service {

    private static final int NOTIFY_ID = 9201;
    private static final String CHANNEL_ID = "float_ball";

    private WindowManager windowManager;
    private View ballView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private static volatile BallWaveView sBallWave;

    private static volatile FloatBallService sInstance;

    private static volatile boolean sAppInForeground = true;

    public static void hideBallForForeground() {
        sAppInForeground = true;
        FloatBallService inst = sInstance;
        if (inst != null) inst.mainHandler.post(inst::removeBall);
    }

    public static void showBallForBackground() {
        sAppInForeground = false;
        FloatBallService inst = sInstance;
        if (inst != null) inst.mainHandler.post(inst::removeBall);
    }

    public static void postLevel(float level) {
        BallWaveView v = sBallWave;
        if (v != null) v.setLevel(level);
    }

    public static void postLoading(boolean loading) {
        BallWaveView v = sBallWave;
        if (v != null) v.setLoading(loading);
    }

    public static void start(Context context) {
        try {
            Intent intent = new Intent(context, FloatBallService.class);
            if (Build.VERSION.SDK_INT >= 26) {
                context.startForegroundService(intent);
            } else {
                context.startService(intent);
            }
        } catch (Exception ignored) {

        }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, FloatBallService.class));
        } catch (Exception ignored) {
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        sInstance = this;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        createChannel();
        try {
            startForeground(NOTIFY_ID, buildNotification());
        } catch (Exception e) {

            sInstance = null;
            stopSelf();
            return;
        }

    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {

        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        sBallWave = null;
        sInstance = null;
        removeBall();
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTIFY_ID);
        super.onDestroy();
    }



    private void removeBall() {
        if (ballView != null && windowManager != null) {
            try {
                windowManager.removeView(ballView);
            } catch (Exception ignored) {
            }
        }
        ballView = null;
    }




    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        PendingIntent pi = PendingIntent.getActivity(this, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);
        builder.setSmallIcon(android.R.drawable.ic_menu_compass)
                .setContentTitle(FloatBallServiceText.runningTitle())
                .setContentText(FloatBallServiceText.runningText())
                .setContentIntent(pi)
                .setOngoing(true);
        return builder.build();
    }

    private void createChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm == null) return;
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, FloatBallServiceText.channelName(), NotificationManager.IMPORTANCE_LOW);
            channel.setDescription(FloatBallServiceText.channelDescription());
            nm.createNotificationChannel(channel);
        }
    }

}
