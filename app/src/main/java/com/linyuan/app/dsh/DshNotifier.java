package com.linyuan.app.dsh;

import com.linyuan.app.R;
import com.linyuan.app.MainActivity;
import com.linyuan.app.DshCompanionService;
import com.linyuan.app.DshApprovalActivity;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.os.Build;

import org.json.JSONObject;

/** 电脑端连接的前台通知、任务完成通知、审批通知。 */
public final class DshNotifier {

    public static final String CH_SERVICE = "dsh_companion_service";
    public static final String CH_TASK = "dsh_task_result";
    public static final String CH_APPROVAL = "dsh_approval";

    public static final int ID_SERVICE = 9300;

    private DshNotifier() { }

    public static int taskId(String requestId) {
        return 10_000 + (Math.abs(requestId == null ? 0 : requestId.hashCode()) % 100_000);
    }

    public static int approvalId(String approvalId) {
        return 200_000 + (Math.abs(approvalId == null ? 0 : approvalId.hashCode()) % 100_000);
    }

    private static NotificationManager nm(Context c) {
        return (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
    }

    public static void ensureChannels(Context c) {
        NotificationManager m = nm(c);
        if (m == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel svc = new NotificationChannel(CH_SERVICE, DshNotifierText.connectionChannel(),
                    NotificationManager.IMPORTANCE_LOW);
            svc.setDescription(DshNotifierText.connectionChannelDesc());
            svc.setShowBadge(false);
            svc.enableVibration(false);
            svc.setSound(null, null);
            m.createNotificationChannel(svc);

            NotificationChannel task = new NotificationChannel(CH_TASK, DshNotifierText.taskChannel(),
                    NotificationManager.IMPORTANCE_DEFAULT);
            task.setDescription(DshNotifierText.taskChannelDesc());
            task.enableVibration(true);
            m.createNotificationChannel(task);

            NotificationChannel approval = new NotificationChannel(CH_APPROVAL, DshNotifierText.approvalChannel(),
                    NotificationManager.IMPORTANCE_HIGH);
            approval.setDescription(DshNotifierText.approvalChannelDesc());
            approval.enableVibration(true);
            approval.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            m.createNotificationChannel(approval);
        }
    }

    private static PendingIntent openApp(Context c, long conversationId, String requestId) {
        Intent open = new Intent(c, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        if (conversationId > 0) open.putExtra("dshConversationId", conversationId);
        if (requestId != null && !requestId.isEmpty()) open.putExtra("dshRequestId", requestId);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= 23) flags |= PendingIntent.FLAG_IMMUTABLE;
        return PendingIntent.getActivity(c, (int) (conversationId + (requestId == null ? 0 : requestId.hashCode())),
                open, flags);
    }

    public static Notification buildServiceNotification(Context c, String state, String detail) {
        ensureChannels(c);
        String title = state;
        String text = detail == null ? "" : detail;
        Notification.Builder b = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(c, CH_SERVICE)
                : new Notification.Builder(c);
        b.setSmallIcon(android.R.drawable.stat_sys_upload_done)
                .setContentTitle(title)
                .setContentText(text)
                .setOngoing(true)
                .setOnlyAlertOnce(true)
                .setShowWhen(false)
                .setContentIntent(openApp(c, 0, null))
                .setCategory(Notification.CATEGORY_SERVICE)
                .setColor(Color.parseColor("#2F6BE6"));
        return b.build();
    }

    public static void updateService(Context c, String state, String detail) {
        try {
            Notification n = buildServiceNotification(c, state, detail);
            NotificationManager m = nm(c);
            if (m != null) m.notify(ID_SERVICE, n);
        } catch (Throwable ignored) { }
    }

    public static void notifyTask(Context c, String requestId, long conversationId,
                                  String title, String status, String text) {
        try {
            ensureChannels(c);
            String label;
            String head;
            if ("done".equals(status)) { label = DshNotifierText.taskDone(); head = title; }
            else if ("cancelled".equals(status)) { label = DshNotifierText.taskCancelled(); head = title; }
            else { label = DshNotifierText.taskFailed(); head = title; }
            String body = text == null || text.trim().isEmpty() ? label : text.trim();
            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CH_TASK)
                    : new Notification.Builder(c);
            b.setSmallIcon("done".equals(status)
                            ? android.R.drawable.stat_sys_download_done
                            : android.R.drawable.stat_notify_error)
                    .setContentTitle(label + " · " + (head == null ? "" : head))
                    .setContentText(body.length() > 160 ? body.substring(0, 160) + "…" : body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setAutoCancel(true)
                    .setContentIntent(openApp(c, conversationId, requestId))
                    .setCategory(Notification.CATEGORY_STATUS);
            NotificationManager m = nm(c);
            if (m != null) m.notify(taskId(requestId), b.build());
        } catch (Throwable t) {
            android.util.Log.w("VC_DSH", DshNotifierText.taskNotifyFailLog(t.getMessage()));
        }
    }

    public static void notifyApproval(Context c, JSONObject a) {
        try {
            ensureChannels(c);
            String id = a.optString("approvalId");
            String tool = a.optString("toolName", DshNotifierText.unknownAction());
            String reason = DshClient.approvalReason(a);
            JSONObject detail = a.optJSONObject("detail");
            String args = detail == null ? "" : detail.optString("arguments", "");
            String text = reason.isEmpty() ? DshNotifierText.toolLine(tool) : reason;
            String big = text + (args.isEmpty() ? "" : "\n\n" + args);

            Intent allow = new Intent(c, DshCompanionService.class)
                    .setAction(DshCompanionService.ACTION_APPROVAL)
                    .putExtra("approvalId", id)
                    .putExtra("decision", "allowed-once");
            Intent deny = new Intent(c, DshCompanionService.class)
                    .setAction(DshCompanionService.ACTION_APPROVAL)
                    .putExtra("approvalId", id)
                    .putExtra("decision", "rejected");
            int pf = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 23) pf |= PendingIntent.FLAG_IMMUTABLE;
            PendingIntent pAllow = PendingIntent.getService(c, (id + "a").hashCode(), allow, pf);
            PendingIntent pDeny = PendingIntent.getService(c, (id + "d").hashCode(), deny, pf);

            Intent open = new Intent(c, DshApprovalActivity.class)
                    .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    .putExtra("approval", a.toString());
            PendingIntent pOpen = PendingIntent.getActivity(c, (id + "o").hashCode(), open, pf);

            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(c, CH_APPROVAL)
                    : new Notification.Builder(c);
            b.setSmallIcon(android.R.drawable.stat_sys_warning)
                    .setContentTitle(DshNotifierText.approvalTitle(tool))
                    .setContentText(text)
                    .setStyle(new Notification.BigTextStyle().bigText(big))
                    .setAutoCancel(false)
                    .setOngoing(false)
                    .setContentIntent(pOpen)
                    .addAction(new Notification.Action.Builder(null, DshNotifierText.allowOnce(), pAllow).build())
                    .addAction(new Notification.Action.Builder(null, DshNotifierText.deny(), pDeny).build())
                    .setPriority(Notification.PRIORITY_HIGH)
                    .setCategory(Notification.CATEGORY_MESSAGE);
            NotificationManager m = nm(c);
            if (m != null) m.notify(approvalId(id), b.build());
        } catch (Throwable t) {
            android.util.Log.w("VC_DSH", DshNotifierText.approvalNotifyFailLog(t.getMessage()));
        }
    }

    public static void cancelApproval(Context c, String approvalId) {
        try {
            NotificationManager m = nm(c);
            if (m != null && approvalId != null && !approvalId.isEmpty()) {
                m.cancel(approvalId(approvalId));
            }
        } catch (Throwable ignored) { }
    }

    public static void cancelTask(Context c, String requestId) {
        try {
            NotificationManager m = nm(c);
            if (m != null && requestId != null && !requestId.isEmpty()) {
                m.cancel(taskId(requestId));
            }
        } catch (Throwable ignored) { }
    }
}
