package com.linyuan.app;

import com.linyuan.app.dsh.DshClient;
import com.linyuan.app.dsh.DshCompanionText;
import com.linyuan.app.dsh.DshStore;
import com.linyuan.app.dsh.DshNotifier;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.IBinder;
import android.widget.Toast;

/** 让手机与电脑保持长连接的前台服务；任务结果和审批都从这里走通知。 */
public class DshCompanionService extends Service implements DshClient.Listener {

    public static final String ACTION_START = "com.linyuan.app.DSH_START";
    public static final String ACTION_STOP = "com.linyuan.app.DSH_STOP";
    public static final String ACTION_APPROVAL = "com.linyuan.app.DSH_APPROVAL_ANSWER";
    public static final String ACTION_CANCEL_TASK = "com.linyuan.app.DSH_CANCEL_TASK";
    public static final String ACTION_RECONNECT = "com.linyuan.app.DSH_RECONNECT";

    private DshClient client;

    public static void start(Context context) {
        if (context == null || !DshStore.isPaired(context) || !DshStore.enabled(context)) return;
        try {
            Intent i = new Intent(context, DshCompanionService.class).setAction(ACTION_START);
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(i);
            else context.startService(i);
        } catch (Throwable ignored) { }
    }

    public static void stop(Context context) {
        try {
            context.stopService(new Intent(context, DshCompanionService.class));
        } catch (Throwable ignored) { }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onCreate() {
        super.onCreate();
        DshNotifier.ensureChannels(this);
        try {
            startForeground(DshNotifier.ID_SERVICE,
                    DshNotifier.buildServiceNotification(this, DshCompanionText.channelTitle(), DshCompanionText.preparing()));
        } catch (Throwable t) {
            android.util.Log.w("VC_DSH", DshCompanionText.foregroundFailed(t.getMessage()));
        }
        client = DshClient.get(this);
        client.addListener(this);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent == null ? ACTION_START : intent.getAction();
        if (ACTION_APPROVAL.equals(action)) {
            String id = intent.getStringExtra("approvalId");
            String decision = intent.getStringExtra("decision");
            boolean ok = client != null && client.answerApproval(id, decision);
            DshNotifier.cancelApproval(this, id);
            if (!ok) Toast.makeText(this, DshCompanionText.approvalNotSent(), Toast.LENGTH_SHORT).show();
            return START_STICKY;
        }
        if (ACTION_CANCEL_TASK.equals(action)) {
            String requestId = intent.getStringExtra("requestId");
            boolean ok = client != null && client.cancelTask(requestId);
            if (!ok) Toast.makeText(this, DshCompanionText.cancelFailed(), Toast.LENGTH_SHORT).show();
            return START_STICKY;
        }
        if (ACTION_RECONNECT.equals(action)) {
            if (client != null) client.reconnectNow();
            return START_STICKY;
        }
        if (ACTION_STOP.equals(action)) {
            if (client != null) client.stop();
            stopForeground(true);
            stopSelf();
            return START_NOT_STICKY;
        }
        if (client != null) client.start();
        return START_STICKY;
    }

    @Override
    public void onState(String state, String detail) {
        String title;
        switch (state) {
            case "connected":
                title = DshCompanionText.titleConnected();
                break;
            case "connecting":
                title = DshCompanionText.titleConnecting();
                break;
            case "disconnected":
                title = DshCompanionText.titleReconnecting();
                break;
            case "revoked":
                title = DshCompanionText.titleRevoked();
                break;
            case "unpaired":
                title = DshCompanionText.titleNoPair();
                break;
            case "disabled":
                title = DshCompanionText.titleClosed();
                break;
            default:
                title = DshCompanionText.titleDefault();
                break;
        }
        DshNotifier.updateService(this, title, detail == null ? "" : detail);
    }

    @Override
    public void onDestroy() {
        if (client != null) {
            client.removeListener(this);
            client.stop();
        }
        super.onDestroy();
    }
}
