package com.linyuan.app.dsh;

import com.linyuan.app.data.AppDatabase;
import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.WebSocket;
import okhttp3.WebSocketListener;

/**
 * 手机 ↔ 笔记本 dsh 的长连接。整个进程只有一个实例；前台服务负责让它活着。
 * 所有服务端帧在这里统一落库、发通知、广播，MainActivity 只负责刷新界面。
 */
public final class DshClient {

    private static final String TAG = "VC_DSH";

    public static final String ACTION_STATE = "com.linyuan.app.DSH_STATE";
    public static final String ACTION_TASK = "com.linyuan.app.DSH_TASK";
    public static final String ACTION_APPROVAL = "com.linyuan.app.DSH_APPROVAL";

    public interface Listener {
        void onState(String state, String detail);
    }

    public interface RpcCallback {
        void onResult(boolean ok, JSONObject result, String error);
    }

    private static volatile DshClient sInstance;

    public static DshClient get(Context context) {
        DshClient c = sInstance;
        if (c == null) {
            synchronized (DshClient.class) {
                if (sInstance == null) sInstance = new DshClient(context.getApplicationContext());
                c = sInstance;
            }
        }
        return c;
    }

    /** 单元测试/调试用：拿到当前实例但不自动连接。 */
    public static DshClient peek() {
        return sInstance;
    }

    public static String approvalReason(JSONObject a) {
        String r = a.optString("displayReason", "");
        if (r.isEmpty() || "null".equals(r)) r = a.optString("reason", "");
        return "null".equals(r) ? "" : r;
    }

    private final Context app;
    private final AppDatabase db;
    private final OkHttpClient http;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "dsh-client-io");
        t.setDaemon(true);
        return t;
    });
    private final List<Listener> listeners = new CopyOnWriteArrayList<>();
    private final Map<String, RpcCallback> rpcCallbacks = new ConcurrentHashMap<>();
    private final Map<String, JSONObject> approvals = new ConcurrentHashMap<>();

    private volatile WebSocket ws;
    private volatile boolean started;
    private volatile boolean manualStop;
    private volatile boolean authFailed;
    private volatile String state = "idle";
    private volatile String stateDetail = "";
    private volatile long backoffMs = 1000;
    private volatile Runnable reconnect;

    private DshClient(Context app) {
        this.app = app;
        this.db = new AppDatabase(app);
        this.http = new OkHttpClient.Builder()
                .connectTimeout(15, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .readTimeout(0, TimeUnit.MILLISECONDS)
                .pingInterval(25, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .build();
    }

    public void addListener(Listener l) {
        if (l != null && !listeners.contains(l)) listeners.add(l);
        l.onState(state, stateDetail);
    }

    public void removeListener(Listener l) {
        listeners.remove(l);
    }

    public String state() {
        return state;
    }

    public String stateDetail() {
        return stateDetail;
    }

    public boolean isConnected() {
        WebSocket w = ws;
        return "connected".equals(state) && w != null;
    }

    public synchronized void start() {
        started = true;
        manualStop = false;
        authFailed = false;
        if (!DshStore.isPaired(app)) {
            setState("unpaired", DshClientText.unpairedDetail());
            return;
        }
        if (!DshStore.enabled(app)) {
            setState("disabled", DshClientText.disabledDetail());
            return;
        }
        if (ws != null) return;
        connect();
    }

    public synchronized void stop() {
        started = false;
        manualStop = true;
        cancelReconnect();
        WebSocket w = ws;
        ws = null;
        if (w != null) {
            try { w.close(1000, "phone stop"); } catch (Throwable ignored) { }
        }
        approvals.clear();
        setState("idle", DshClientText.idleDetail());
    }

    public synchronized void reconnectNow() {
        authFailed = false;
        cancelReconnect();
        backoffMs = 1000;
        WebSocket w = ws;
        ws = null;
        if (w != null) { try { w.close(1000, "reconnect"); } catch (Throwable ignored) { } }
        started = true;
        manualStop = false;
        if (DshStore.isPaired(app)) connect();
    }

    private void cancelReconnect() {
        Runnable r = reconnect;
        reconnect = null;
        if (r != null) main.removeCallbacks(r);
    }

    private void scheduleReconnect() {
        if (!started || manualStop || authFailed || !DshStore.isPaired(app)) return;
        if (reconnect != null) return;
        long delay = backoffMs;
        backoffMs = Math.min(30_000, backoffMs * 2);
        Runnable r = () -> {
            reconnect = null;
            if (started && !manualStop && !authFailed && ws == null) connect();
        };
        reconnect = r;
        main.postDelayed(r, delay);
        setState("disconnected", DshClientText.reconnecting((int) Math.max(1, delay / 1000)));
    }

    private void setState(String s, String detail) {
        state = s;
        stateDetail = detail == null ? "" : detail;
        main.post(() -> {
            for (Listener l : listeners) {
                try { l.onState(s, stateDetail); } catch (Throwable ignored) { }
            }
            Intent i = new Intent(ACTION_STATE).setPackage(app.getPackageName());
            i.putExtra("state", s);
            i.putExtra("detail", stateDetail);
            app.sendBroadcast(i);
        });
    }

    private synchronized void connect() {
        if (!DshStore.isPaired(app)) {
            setState("unpaired", DshClientText.unpairedDetail());
            return;
        }
        String base = DshStore.baseUrl(app);
        if (!base.startsWith("https://")) {
            setState("error", DshClientText.httpsOnly(base));
            return;
        }
        String wsUrl = "wss://" + base.substring("https://".length()) + "/companion/ws";
        String token = DshStore.token(app);
        if (token.isEmpty()) {
            setState("error", DshClientText.tokenReadFailed());
            return;
        }
        WebSocket previous = ws;
        if (previous != null) { try { previous.cancel(); } catch (Throwable ignored) { } }
        setState("connecting", DshClientText.connecting(base));
        Request req = buildWsRequest(wsUrl, token);
        final WebSocket[] holder = new WebSocket[1];
        holder[0] = http.newWebSocket(req, new ConnectListener(holder));
        ws = holder[0];
    }

    /** 握手请求：wss 地址 + Bearer 配对令牌。 */
    private static Request buildWsRequest(String wsUrl, String token) {
        return new Request.Builder()
                .url(wsUrl)
                .header("Authorization", "Bearer " + token)
                .build();
    }

    /** 连接生命周期：打开即复位退避并拉任务；关闭/失败按 1008/401/403 区分吊销与断线重连。 */
    private final class ConnectListener extends WebSocketListener {
        private final WebSocket[] holder;

        ConnectListener(WebSocket[] holder) {
            this.holder = holder;
        }

        @Override
        public void onOpen(WebSocket webSocket, Response response) {
            if (ws != holder[0]) { try { webSocket.close(1000, "stale"); } catch (Throwable ignored) { } return; }
            backoffMs = 1000;
            setState("connected", DshStore.serverName(app).isEmpty()
                    ? DshStore.baseUrl(app) : DshStore.serverName(app));
            requestTaskList();
        }

        @Override
        public void onMessage(WebSocket webSocket, String text) {
            JSONObject msg;
            try { msg = new JSONObject(text); } catch (Throwable t) { return; }
            io.execute(() -> handleFrame(msg));
        }

        @Override
        public void onClosing(WebSocket webSocket, int code, String reason) {
            try { webSocket.close(1000, null); } catch (Throwable ignored) { }
        }

        @Override
        public void onClosed(WebSocket webSocket, int code, String reason) {
            if (ws == holder[0]) ws = null;
            if (code == 1008) {
                authFailed = true;
                setState("revoked", DshClientText.revokedDetail());
                return;
            }
            scheduleReconnect();
        }

        @Override
        public void onFailure(WebSocket webSocket, Throwable t, Response response) {
            if (ws == holder[0]) ws = null;
            String msg = t == null ? DshClientText.connectFailed() : String.valueOf(t.getMessage());
            int code = response == null ? 0 : response.code();
            if (code == 401 || code == 403) {
                authFailed = true;
                setState("revoked", DshClientText.pairExpired(code));
                return;
            }
            Log.w(TAG, DshClientText.connectFailedLog(msg, code));
            setState("disconnected", msg);
            scheduleReconnect();
        }
    }

    private void requestTaskList() {
        try {
            sendRaw(new JSONObject().put("type", "task.list")
                    .put("id", "list-" + System.currentTimeMillis()));
        } catch (Throwable ignored) { }
    }

    private boolean sendRaw(JSONObject msg) {
        WebSocket w = ws;
        if (w == null) return false;
        try {
            return w.send(msg.toString());
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean sendTask(String requestId, long conversationId, String title, String text) {
        try {
            JSONObject msg = new JSONObject()
                    .put("type", "task.send")
                    .put("id", requestId)
                    .put("conversationId", conversationId)
                    .put("title", title == null ? "" : title)
                    .put("text", text == null ? "" : text);
            return sendRaw(msg);
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean answerApproval(String approvalId, String decision) {
        try {
            return sendRaw(new JSONObject()
                    .put("type", "approval.answer")
                    .put("id", "ans-" + System.currentTimeMillis())
                    .put("approvalId", approvalId)
                    .put("decision", decision));
        } catch (Throwable t) {
            return false;
        }
    }

    public boolean cancelTask(String requestId) {
        AppDatabase.DshTask t = db.getDshTask(requestId);
        if (t == null || t.dshTaskId == null || t.dshTaskId.isEmpty()) return false;
        try {
            return sendRaw(new JSONObject()
                    .put("type", "task.cancel")
                    .put("id", "cancel-" + System.currentTimeMillis())
                    .put("taskId", t.dshTaskId));
        } catch (Throwable t2) {
            return false;
        }
    }

    public void rpc(String op, JSONObject args, RpcCallback cb) {
        String id = "rpc-" + System.currentTimeMillis() + "-" + Math.abs((op + args).hashCode() % 1000);
        if (cb != null) {
            rpcCallbacks.put(id, cb);
            main.postDelayed(() -> {
                RpcCallback pending = rpcCallbacks.remove(id);
                if (pending != null) pending.onResult(false, null, DshClientText.rpcTimeout());
            }, 20_000);
        }
        try {
            sendRaw(new JSONObject().put("type", "rpc").put("id", id).put("op", op)
                    .put("args", args == null ? new JSONObject() : args));
        } catch (Throwable t) {
            RpcCallback pending = cb == null ? null : rpcCallbacks.remove(id);
            if (pending != null) pending.onResult(false, null, DshClientText.sendFailed(String.valueOf(t.getMessage())));
        }
    }

    private void handleFrame(JSONObject msg) {
        String type = msg.optString("type");
        try {
            switch (type) {
                case "hello":
                    setState("connected", DshStore.serverName(app).isEmpty()
                            ? DshStore.baseUrl(app) : DshStore.serverName(app));
                    break;
                case "snapshot":
                    handleSnapshot(msg);
                    break;
                case "task.accepted":
                    handleAccepted(msg);
                    break;
                case "task.event":
                    handleTaskEvent(msg);
                    break;
                case "task.done":
                    handleTaskFinished(msg, "done");
                    break;
                case "task.cancelled":
                    handleTaskFinished(msg, "cancelled");
                    break;
                case "task.error":
                    handleTaskFinished(msg, "error");
                    break;
                case "task.list":
                    handleTaskList(msg.optJSONArray("tasks"));
                    break;
                case "approval.request":
                    handleApprovalRequest(msg);
                    break;
                case "approval.resolved":
                    handleApprovalResolved(msg);
                    break;
                case "rpc.result": {
                    handleRpcResult(msg);
                    break;
                }
                case "error": {
                    handleErrorFrame(msg);
                    break;
                }
                case "pong":
                default:
                    break;
            }
        } catch (Throwable t) {
            Log.w(TAG, DshClientText.frameFailed(type, String.valueOf(t.getMessage())));
        }
    }

    /** rpc.result：取出回调按 ok/result/error 回抛到主线程；回调早就不在了就丢弃。 */
    private void handleRpcResult(JSONObject msg) {
        RpcCallback cb = rpcCallbacks.remove(msg.optString("id"));
        if (cb != null) {
            final boolean ok = msg.optBoolean("ok", false);
            final JSONObject result = msg.optJSONObject("result");
            final String error = msg.optString("error", "");
            main.post(() -> cb.onResult(ok, result, error));
        }
    }

    /** error：按 requestId 找到任务，标成失败并把失败广播回它所属的对话。 */
    private void handleErrorFrame(JSONObject msg) {
        String requestId = msg.optString("id", "");
        AppDatabase.DshTask t = requestId.isEmpty() ? null : db.getDshTask(requestId);
        if (t != null) {
            db.finishDshTask(requestId, "error", msg.optString("error", DshClientText.remoteError()));
            broadcastTask(t.conversationId, requestId, "error");
        }
    }

    private void handleSnapshot(JSONObject msg) {
        JSONArray approvalsArr = msg.optJSONArray("approvals");
        if (approvalsArr != null) {
            for (int i = 0; i < approvalsArr.length(); i++) {
                JSONObject a = approvalsArr.optJSONObject(i);
                if (a != null) handleApprovalRequest(a);
            }
        }
        JSONArray tasks = msg.optJSONArray("tasks");
        if (tasks != null) {
            for (int i = 0; i < tasks.length(); i++) {
                JSONObject t = tasks.optJSONObject(i);
                if (t == null) continue;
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
        requestTaskList();
    }

    private AppDatabase.DshTask resolveTask(JSONObject t) {
        String requestId = t.optString("requestId", "");
        if (!requestId.isEmpty() && !"null".equals(requestId)) {
            AppDatabase.DshTask local = db.getDshTask(requestId);
            if (local != null) return local;
        }
        AppDatabase.DshTask byServer = db.findDshTaskByServerId(t.optString("taskId", ""));
        if (byServer != null) return byServer;
        long conv = t.optLong("conversationId", 0);
        if (conv > 0) {
            AppDatabase.DshTask latest = db.findLatestDshTaskForConversation(conv);
            if (latest != null && "running".equals(latest.status)) return latest;
        }
        return null;
    }

    private void handleAccepted(JSONObject msg) {
        String requestId = msg.optString("requestId", msg.optString("id", ""));
        AppDatabase.DshTask local = requestId.isEmpty() ? null : db.getDshTask(requestId);
        if (local == null) local = db.findDshTaskByServerId(msg.optString("taskId", ""));
        if (local == null) return;
        String sessionId = msg.optString("sessionId", "");
        String dshTaskId = msg.optString("taskId", "");
        db.updateDshTaskAccepted(local.requestId, dshTaskId, sessionId);
        if (!sessionId.isEmpty()) db.bindConversation(local.conversationId, sessionId,
                msg.optString("title", local.title));
        broadcastTask(local.conversationId, local.requestId, "accepted");
    }

    private void handleTaskEvent(JSONObject msg) {
        AppDatabase.DshTask local = resolveTask(msg);
        if (local == null) return;
        JSONObject event = msg.optJSONObject("event");
        String kind = event == null ? "" : event.optString("kind", "");
        String text = event == null ? "" : event.optString("text", "");
        if ("assistant".equals(kind) && text != null && !text.trim().isEmpty()) {
            db.updateDshTaskProgress(local.requestId, text);
        }
        // 进度不触发整页重绘，避免每 700ms 跳一次；完成/失败才广播刷新。
    }

    private void handleTaskFinished(JSONObject msg, String status) {
        AppDatabase.DshTask local = resolveTask(msg);
        if (local == null) return;
        String text;
        if ("error".equals(status)) text = msg.optString("error", DshClientText.taskFailed());
        else text = msg.optString("text", "");
        db.finishDshTask(local.requestId, status, text);
        if (msg.optString("sessionId", "").isEmpty() == false && local.sessionId == null) {
            db.bindConversation(local.conversationId, msg.optString("sessionId"), local.title);
        }
        DshNotifier.notifyTask(app, local.requestId, local.conversationId, local.title, status, text);
        broadcastTask(local.conversationId, local.requestId, status);
    }

    private void handleTaskList(JSONArray tasks) {
        if (tasks == null) return;
        List<AppDatabase.DshTask> unfinished = db.listUnfinishedDshTasks();
        for (int i = 0; i < tasks.length(); i++) {
            JSONObject t = tasks.optJSONObject(i);
            if (t == null) continue;
            String status = t.optString("status", "");
            boolean terminal = "done".equals(status) || "error".equals(status) || "cancelled".equals(status);
            AppDatabase.DshTask local = resolveTask(t);
            if (local == null) continue;
            if (!terminal) {
                String sid = t.optString("sessionId", "");
                if (local.dshTaskId == null || local.dshTaskId.isEmpty()) {
                    db.updateDshTaskAccepted(local.requestId, t.optString("taskId", ""), sid);
                    if (!sid.isEmpty()) db.bindConversation(local.conversationId, sid, local.title);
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
        if ("cancelled".equals(status)) return DshClientText.taskCancelled();
        if ("done".equals(status)) return DshClientText.taskDone();
        return DshClientText.taskFailed();
    }

    private void handleApprovalRequest(JSONObject a) {
        String id = a.optString("approvalId", "");
        if (id.isEmpty()) return;
        boolean isNew = !approvals.containsKey(id);
        approvals.put(id, a);
        if (isNew) DshNotifier.notifyApproval(app, a);
        Intent i = new Intent(ACTION_APPROVAL).setPackage(app.getPackageName());
        i.putExtra("approval", a.toString());
        app.sendBroadcast(i);
    }

    private void handleApprovalResolved(JSONObject msg) {
        String id = msg.optString("approvalId", "");
        if (!id.isEmpty()) {
            approvals.remove(id);
            DshNotifier.cancelApproval(app, id);
        }
        Intent i = new Intent(ACTION_APPROVAL).setPackage(app.getPackageName());
        i.putExtra("resolved", id);
        i.putExtra("decision", msg.optString("decision", ""));
        app.sendBroadcast(i);
    }

    private void broadcastTask(long conversationId, String requestId, String status) {
        Intent i = new Intent(ACTION_TASK).setPackage(app.getPackageName());
        i.putExtra("conversationId", conversationId);
        i.putExtra("requestId", requestId);
        i.putExtra("status", status);
        app.sendBroadcast(i);
    }

    /** 发任务失败时的本地收尾（比如 WS 刚好断了）。 */
    public void failTaskLocally(String requestId, String reason) {
        AppDatabase.DshTask t = db.getDshTask(requestId);
        if (t == null) return;
        db.finishDshTask(requestId, "error", reason);
        DshNotifier.notifyTask(app, requestId, t.conversationId, t.title, "error", reason);
        broadcastTask(t.conversationId, requestId, "error");
    }

    public List<JSONObject> pendingApprovals() {
        return new ArrayList<>(approvals.values());
    }
}
