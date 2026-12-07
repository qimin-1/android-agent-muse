package com.linyuan.app.dsh;

import android.content.Context;
import android.content.Intent;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;
import java.util.Map;

/**
 * DSH 下行任务帧的落库 / 通知 / 广播（V3-021 从 DshClient 外提，判定与文案一行未改）。
 * DshClient 保留同名方法做一行委托；连接、RPC 回调与错误帧仍在 DshClient。
 */
final class DshTaskFrames {

    private final Context app;
    private final AppDatabase db;
    private final Map<String, JSONObject> approvals;
    private final Runnable requestTaskList;

    DshTaskFrames(Context app, AppDatabase db, Map<String, JSONObject> approvals,
                  Runnable requestTaskList) {
        this.app = app;
        this.db = db;
        this.approvals = approvals;
        this.requestTaskList = requestTaskList;
    }

    void handleSnapshot(JSONObject msg) {
        JSONArray approvalsArr = msg.optJSONArray("approvals");
        if (approvalsArr != null) {
            for (int i = 0; i < approvalsArr.length(); i++) {
                JSONObject a = approvalsArr.optJSONObject(i);
                if (a != null) {
                    handleApprovalRequest(a);
                }
            }
        }
        JSONArray tasks = msg.optJSONArray("tasks");
        if (tasks != null) {
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject t = tasks.optJSONObject(i);
                if (t == null) {
                    continue;
                }
                AppDatabase.DshTask local = resolveTask(t);
                if (local != null) {
                    db.updateDshTaskAccepted(local.requestId, t.optString("taskId", local.dshTaskId),
                            t.optString("sessionId", local.sessionId));
                    if (local.sessionId == null || !local.sessionId.equals(t.optString("sessionId"))) {
                        db.bindConversation(local.conversationId, t.optString("sessionId", ""), local.title);
                    }
                    broadcastTask(local.conversationId, local.requestId, "running");
                }
            }
        }
        requestTaskList.run();
    }

    private AppDatabase.DshTask resolveTask(JSONObject t) {
        String requestId = t.optString("requestId", "");
        if (!requestId.isEmpty() && !"null".equals(requestId)) {
            AppDatabase.DshTask local = db.getDshTask(requestId);
            if (local != null) {
                return local;
            }
        }
        AppDatabase.DshTask byServer = db.findDshTaskByServerId(t.optString("taskId", ""));
        if (byServer != null) {
            return byServer;
        }
        long conv = t.optLong("conversationId", 0);
        if (conv > 0) {
            AppDatabase.DshTask latest = db.findLatestDshTaskForConversation(conv);
            if (latest != null && "running".equals(latest.status)) {
                return latest;
            }
        }
        return null;
    }

    void handleAccepted(JSONObject msg) {
        String requestId = msg.optString("requestId", msg.optString("id", ""));
        AppDatabase.DshTask local = requestId.isEmpty() ? null : db.getDshTask(requestId);
        if (local == null) {
            local = db.findDshTaskByServerId(msg.optString("taskId", ""));
        }
        if (local == null) {
            return;
        }
        String sessionId = msg.optString("sessionId", "");
        String dshTaskId = msg.optString("taskId", "");
        db.updateDshTaskAccepted(local.requestId, dshTaskId, sessionId);
        if (!sessionId.isEmpty()) {
            db.bindConversation(local.conversationId, sessionId, msg.optString("title", local.title));
        }
        broadcastTask(local.conversationId, local.requestId, "accepted");
    }

    void handleTaskEvent(JSONObject msg) {
        AppDatabase.DshTask local = resolveTask(msg);
        if (local == null) {
            return;
        }
        JSONObject event = msg.optJSONObject("event");
        String kind = event == null ? "" : event.optString("kind", "");
        String text = event == null ? "" : event.optString("text", "");
        if ("assistant".equals(kind) && text != null && !text.trim().isEmpty()) {
            db.updateDshTaskProgress(local.requestId, text);
        }
        // 进度不触发整页重绘，避免每 700ms 跳一次；完成/失败才广播刷新。
    }

    void handleTaskFinished(JSONObject msg, String status) {
        AppDatabase.DshTask local = resolveTask(msg);
        if (local == null) {
            return;
        }
        String text;
        if ("error".equals(status)) {
            text = msg.optString("error", DshClientText.taskFailed());
        } else {
            text = msg.optString("text", "");
        }
        db.finishDshTask(local.requestId, status, text);
        if (!msg.optString("sessionId", "").isEmpty() && local.sessionId == null) {
            db.bindConversation(local.conversationId, msg.optString("sessionId"), local.title);
        }
        DshNotifier.notifyTask(app, local.requestId, local.conversationId, local.title, status, text);
        broadcastTask(local.conversationId, local.requestId, status);
    }

    void handleTaskList(JSONArray tasks) {
        if (tasks == null) {
            return;
        }
        List<AppDatabase.DshTask> unfinished = db.listUnfinishedDshTasks();
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t == null) {
                continue;
            }
            String status = t.optString("status", "");
            boolean terminal = "done".equals(status) || "error".equals(status) || "cancelled".equals(status);
            AppDatabase.DshTask local = resolveTask(t);
            if (local == null) {
                continue;
            }
            if (!terminal) {
                String sid = t.optString("sessionId", "");
                if (local.dshTaskId == null || local.dshTaskId.isEmpty()) {
                    db.updateDshTaskAccepted(local.requestId, t.optString("taskId", ""), sid);
                    if (!sid.isEmpty()) {
                        db.bindConversation(local.conversationId, sid, local.title);
                    }
                }
                continue;
            }
            boolean localUnfinished = "queued".equals(local.status) || "running".equals(local.status);
            if (localUnfinished) {
                String text = "error".equals(status) ? t.optString("error", DshClientText.taskFailed())
                        : t.optString("text", terminalText(status));
                db.finishDshTask(local.requestId, status, text);
                DshNotifier.notifyTask(app, local.requestId, local.conversationId, local.title, status, text);
                broadcastTask(local.conversationId, local.requestId, status);
            }
        }
    }

    private static String terminalText(String status) {
        if ("cancelled".equals(status)) {
            return DshClientText.taskCancelled();
        }
        if ("done".equals(status)) {
            return DshClientText.taskDone();
        }
        return DshClientText.taskFailed();
    }

    void handleApprovalRequest(JSONObject a) {
        String id = a.optString("approvalId", "");
        if (id.isEmpty()) {
            return;
        }
        boolean isNew = !approvals.containsKey(id);
        approvals.put(id, a);
        if (isNew) {
            DshNotifier.notifyApproval(app, a);
        }
        Intent i = new Intent(DshClient.ACTION_APPROVAL).setPackage(app.getPackageName());
        i.putExtra("approval", a.toString());
        app.sendBroadcast(i);
    }

    void handleApprovalResolved(JSONObject msg) {
        String id = msg.optString("approvalId", "");
        if (!id.isEmpty()) {
            approvals.remove(id);
            DshNotifier.cancelApproval(app, id);
        }
        Intent i = new Intent(DshClient.ACTION_APPROVAL).setPackage(app.getPackageName());
        i.putExtra("resolved", id);
        i.putExtra("decision", msg.optString("decision", ""));
        app.sendBroadcast(i);
    }

    void broadcastTask(long conversationId, String requestId, String status) {
        Intent i = new Intent(DshClient.ACTION_TASK).setPackage(app.getPackageName());
        i.putExtra("conversationId", conversationId);
        i.putExtra("requestId", requestId);
        i.putExtra("status", status);
        app.sendBroadcast(i);
    }

    /** 发任务失败时的本地收尾（比如 WS 刚好断了）。 */
    void failTaskLocally(String requestId, String reason) {
        AppDatabase.DshTask t = db.getDshTask(requestId);
        if (t == null) {
            return;
        }
        db.finishDshTask(requestId, "error", reason);
        DshNotifier.notifyTask(app, requestId, t.conversationId, t.title, "error", reason);
        broadcastTask(t.conversationId, requestId, "error");
    }
}