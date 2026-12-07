package com.linyuan.app;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.os.Looper;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.json.JSONObject;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.dsh.DshClient;
import com.linyuan.app.dsh.DshControl;
import com.linyuan.app.dsh.DshStore;
import com.linyuan.app.ui.DshPickers;
import com.linyuan.app.dsh.DshToolHandler;

/**
 * V3-030：桌面助手（Dsh）的 RPC 通道与任务投递。
 *
 * <p>原来 MainActivity 里 rpc/rpcSync、任务落库与发送、刷新、两个 Host 适配连成 140 行；
 * 外提后 Activity 只保留 `dshControl()` 与 `handleDshTool` 的转发。RPC 超时、断线、任务被本地丢弃
 * 的文案全部照搬。
 */
final class DshBridge {

    interface Host {
        MainActivity activity();

        Context context();

        AppDatabase db();

        long conversationId();

        void setConversation(long conversationId);

        void renderAllMessages();

        void scrollToBottom();

        void scrollToMessage(long messageId);

        void postDelayed(Runnable task, long delayMs);

        boolean isGenerating();

        boolean isFinishingUi();

        void keepScrollOnNextRender();

        void refreshDshControlStatus();

        int dp(int value);

        int col(int colorRes);

        void toast(String message);
    }

    private final Host host;
    private DshControl dshControl;

    DshBridge(Host host) {
        this.host = host;
    }

    private void dshRpc(String op, JSONObject args, DshClient.RpcCallback cb) {
        DshClient c = DshClient.get(host.context());
        if (!c.isConnected()) {
            DshCompanionService.start(host.context());
            if (cb != null) {
                cb.onResult(false, null, com.linyuan.app.core.DshTaskText.rpcDisconnected());
            }
            return;
        }
        c.rpc(op, args == null ? new JSONObject() : args, cb);
    }

    private JSONObject dshRpcSync(String op, JSONObject args) throws Exception {
        if (Looper.myLooper() == Looper.getMainLooper()) {
            throw new IllegalStateException(com.linyuan.app.core.DshTaskText.rpcMainThread());
        }
        final JSONObject[] out = new JSONObject[1];
        final String[] err = new String[1];
        CountDownLatch latch = new CountDownLatch(1);
        dshRpc(op, args, (ok, result, error) -> {
            out[0] = ok ? result : null;
            err[0] = error;
            latch.countDown();
        });
        if (!latch.await(18, TimeUnit.SECONDS)) {
            throw new Exception(com.linyuan.app.core.DshTaskText.rpcTimeout());
        }
        if (out[0] == null) {
            throw new Exception(err[0] == null || err[0].isEmpty()
                    ? com.linyuan.app.core.DshTaskText.rpcFailed() : err[0]);
        }
        return out[0];
    }

    DshControl dshControl() {
        if (dshControl == null) {
            dshControl = new DshControl(dshControlHost());
        }
        return dshControl;
    }

    private DshControl.Host dshControlHost() {
        return new DshControl.Host() {
            @Override public Activity activity() { return host.activity(); }
            @Override public Context context() { return host.context(); }
            @Override public int dp(int value) { return host.dp(value); }
            @Override public int col(int colorRes) { return host.col(colorRes); }
            @Override public void toast(String message) { host.toast(message); }
            @Override public AppDatabase db() { return host.db(); }
            @Override public long conversationId() { return host.conversationId(); }
            @Override public String jsonText(JSONObject obj, String key) {
                return com.linyuan.app.core.JsonText.text(obj, key);
            }
            @Override public void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback) {
                DshBridge.this.dshRpc(op, args, callback);
            }
            @Override public String sendTask(String title, String prompt) {
                return sendDshTaskInternal(title, prompt);
            }
            @Override public void refreshChat(long conversationId, long focusMessageId) {
                DshBridge.this.refreshDshChat(conversationId, focusMessageId);
            }
            @Override public String formatMessageTime(long time) {
                return host.activity().formatMessageTime(time);
            }
            @Override public void startPairing() {
                host.activity().startActivity(new Intent(host.activity(), DshPairActivity.class));
            }
            @Override public void switchConversation(long conversationId) {
                host.setConversation(conversationId);
                host.renderAllMessages();
            }
            @Override public void scrollToBottom() { host.scrollToBottom(); }
            @Override public void scrollToMessage(long messageId) { host.scrollToMessage(messageId); }
            @Override public void postDelayed(Runnable task, long delayMs) {
                host.postDelayed(task, delayMs);
            }
        };
    }

    private void refreshDshChat(long conversationId, long focusMessageId) {
        refreshDshChat(conversationId, focusMessageId, 0);
    }

    private void refreshDshChat(long conversationId, long focusMessageId, int attempt) {
        host.activity().runOnUiThread(() -> {
            if (host.isFinishingUi()) {
                return;
            }
            if (host.isGenerating() && attempt < 120) {
                host.postDelayed(() -> refreshDshChat(conversationId, focusMessageId, attempt + 1), 800);
                return;
            }
            if (conversationId != host.conversationId()) {
                return;
            }
            if (focusMessageId > 0) {
                host.keepScrollOnNextRender();
            }
            host.renderAllMessages();
            if (focusMessageId > 0) {
                host.postDelayed(() -> host.scrollToMessage(focusMessageId), 120);
            }
        });
    }

    private String sendDshTaskInternal(String title, String prompt) {
        if (!DshStore.isPaired(host.context())) {
            return com.linyuan.app.core.DshTaskText.notPaired();
        }
        if (!DshStore.enabled(host.context())) {
            return com.linyuan.app.core.DshTaskText.disabled();
        }
        String text = prompt == null ? "" : prompt.trim();
        if (text.isEmpty()) {
            return com.linyuan.app.core.DshTaskText.emptyTask();
        }
        final long conv = host.conversationId();
        if (conv <= 0) {
            return com.linyuan.app.core.DshTaskText.noConversation();
        }
        DshClient client = DshClient.get(host.context());
        if (!client.isConnected()) {
            DshCompanionService.start(host.context());
            return com.linyuan.app.core.DshTaskText.disconnected(dshControl().dshStateLabel(client.state()));
        }
        String t = title == null ? "" : title.trim();
        if (t.isEmpty()) {
            String first = text.split("\\r?\\n", 2)[0].trim();
            t = first.length() > 30 ? first.substring(0, 30) + "…" : first;
        }
        String requestId = java.util.UUID.randomUUID().toString();
        host.db().createDshTask(requestId, conv, t, text);
        long mid = host.db().insertDshTaskMessage(conv, requestId, t);
        boolean sent = client.sendTask(requestId, conv, t, text);
        if (!sent) {
            client.failTaskLocally(requestId, com.linyuan.app.core.DshTaskText.droppedLocally());
            refreshDshChat(conv, mid);
            return com.linyuan.app.core.DshTaskText.droppedReply();
        }
        refreshDshChat(conv, mid);
        return com.linyuan.app.core.DshTaskText.delivered(requestId);
    }

    DshPickers.Host dshPickerHost() {
        return new DshPickers.Host() {
            @Override public Activity activity() { return host.activity(); }
            @Override public int dp(int value) { return host.dp(value); }
            @Override public int col(int colorRes) { return host.col(colorRes); }
            @Override public void toast(String message) { host.toast(message); }
            @Override public void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback) {
                DshBridge.this.dshRpc(op, args, callback);
            }
            @Override public long conversationId() { return host.conversationId(); }
            @Override public void refreshStatus() { host.refreshDshControlStatus(); }
            @Override public String jsonText(JSONObject obj, String key) {
                return com.linyuan.app.core.JsonText.text(obj, key);
            }
        };
    }

    DshToolHandler.Host dshTools() {
        return new DshToolHandler.Host() {
            public Context context() { return host.context(); }

            public DshClient client() { return DshClient.get(host.context()); }

            public AppDatabase db() { return host.db(); }

            public long conversationId() { return host.conversationId(); }

            public String sendTask(String title, String task) { return sendDshTaskInternal(title, task); }

            public JSONObject rpc(String op, JSONObject a) throws Exception { return dshRpcSync(op, a); }
        };
    }
}