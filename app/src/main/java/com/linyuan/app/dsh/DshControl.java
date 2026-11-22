package com.linyuan.app.dsh;

import android.app.Activity;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.DshCompanionService;
import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.DshPickers;
import com.linyuan.app.ui.DshTaskCard;
import com.linyuan.app.ui.MarkdownRenderer;
import com.linyuan.app.ui.NestedLimitScrollView;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 电脑端（DSH）控制面：第 339 轮从 MainActivity 原样搬出的状态弹窗、控制面板、插件/设置清单、
 * 任务卡、审批弹窗与广播接收器。
 *
 * <p>这一层只做「视图 + 交互 + 广播分发」：RPC 通道、任务投递、工具入口仍留在 MainActivity
 *（经 Host 注入），对话刷新与滚动也由 Activity 负责。接收器与两个弹窗引用随本类一起搬走，
 * 因此一个 Activity 只应持有本类的一个实例。
 */
public final class DshControl {

    public interface Host {
        Activity activity();
        Context context();
        int dp(int value);
        int col(int colorRes);
        void toast(String message);
        AppDatabase db();
        long conversationId();
        String jsonText(JSONObject obj, String key);
        void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback);
        String sendTask(String title, String prompt);
        void refreshChat(long conversationId, long focusMessageId);
        String formatMessageTime(long time);
        void startPairing();
        void switchConversation(long conversationId);
        void scrollToBottom();
        void scrollToMessage(long messageId);
        void postDelayed(Runnable task, long delayMs);
    }

    private final Host host;

    private BroadcastReceiver dshReceiver;
    private boolean dshReceiverRegistered;
    private android.app.Dialog dshApprovalDialog;
    private String dshApprovalDialogId;
    private android.app.Dialog dshControlDialog;
    private TextView dshControlStatusView;
    private Runnable dshControlReload;

    public DshControl(Host host) {
        this.host = host;
    }

    private DshPickers.Host pickersHost() {
        return new DshPickers.Host() {
            @Override public Activity activity() { return host.activity(); }
            @Override public int dp(int value) { return host.dp(value); }
            @Override public int col(int colorRes) { return host.col(colorRes); }
            @Override public void toast(String message) { host.toast(message); }
            @Override public void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback) {
                host.dshRpc(op, args, callback);
            }
            @Override public long conversationId() { return host.conversationId(); }
            @Override public void refreshStatus() { refreshDshControlStatus(); }
            @Override public String jsonText(JSONObject obj, String key) { return host.jsonText(obj, key); }
        };
    }

    public void onDshEntry() {
        if (!DshStore.isPaired(host.context())) {
            StyledDialog.confirm(host.activity(), "连接电脑",
                    "扫一下电脑 dsh 设置页里的二维码，就能把任务交给笔记本上的智能体。\n\n"
                            + "只走公网 HTTPS（" + DshStore.DEFAULT_BASE_URL + "）。",
                    "去扫码", false,
                    () -> host.startPairing());
            return;
        }
        showDshStatusDialog();
    }

    public String dshStateLabel(String state) {
        switch (state == null ? "" : state) {
            case "connected": return "已连接";
            case "connecting": return "正在连接";
            case "disconnected": return "已断开（自动重连中）";
            case "revoked": return "配对已失效";
            case "unpaired": return "未配对";
            case "disabled": return "已关闭";
            case "error": return "连接出错";
            default: return "未启动";
        }
    }

    private void showDshStatusDialog() {
        DshClient c = DshClient.get(host.context());
        LinearLayout card = StyledDialog.card(host.activity());
        card.addView(StyledDialog.title(host.activity(), "💻 电脑端 dsh"));
        card.addView(StyledDialog.body(host.activity(), buildDshStatusSummary(c)));

        Button remote = StyledDialog.primaryBtn(host.activity(), "电脑设置");
        Button reconnect = StyledDialog.ghostBtn(host.activity(), "重新连接");
        Button repair = StyledDialog.ghostBtn(host.activity(), "重新配对");
        Button unpair = StyledDialog.dangerBtn(host.activity(), "断开并忘记电脑");
        Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());
        card.addView(StyledDialog.buttonRows(host.activity(), remote, reconnect, repair, unpair, close));
        android.app.Dialog dlg = StyledDialog.show(host.activity(), card, 0.9f);
        bindDshStatusButtons(dlg, c, remote, reconnect, repair, unpair, close);
    }

    private String buildDshStatusSummary(DshClient c) {
        StringBuilder sb = new StringBuilder();
        sb.append("服务器：").append(DshStore.serverName(host.context()).isEmpty()
                ? DshStore.baseUrl(host.context()) : DshStore.serverName(host.context()) + "（" + DshStore.baseUrl(host.context()) + "）");
        sb.append("\n设备：").append(DshStore.deviceName(host.context()));
        sb.append("\n连接：").append(dshStateLabel(c.state()));
        if (c.stateDetail() != null && !c.stateDetail().isEmpty()
                && !"connected".equals(c.state())) {
            sb.append("（").append(c.stateDetail()).append("）");
        }
        if (host.conversationId() > 0) {
            AppDatabase.DshBinding b = host.db().getDshBinding(host.conversationId());
            if (b == null) {
                sb.append("\n当前对话：还没绑定（第一次发任务时自动建电脑会话）");
            } else {
                sb.append("\n当前对话：已绑定 ").append(shortSession(b.sessionId));
            }
        }
        sb.append("\n\n任务在这个对话里以卡片显示；电脑端要审批的操作会弹通知，只由手机处理。");
        return sb.toString();
    }

    private void bindDshStatusButtons(final android.app.Dialog dlg, final DshClient c, Button remote,
                                      Button reconnect, Button repair, Button unpair, Button close) {
        remote.setOnClickListener(v -> {
            if (dshControlDialog != null && dshControlDialog.isShowing()) return;
            showDshControlDialog();
        });
        reconnect.setOnClickListener(v -> {
            dlg.dismiss();
            DshCompanionService.start(host.context());
            c.reconnectNow();
            host.toast("正在重新连接电脑…");
        });
        repair.setOnClickListener(v -> {
            dlg.dismiss();
            host.startPairing();
        });
        unpair.setOnClickListener(v -> {
            dlg.dismiss();
            StyledDialog.confirm(host.activity(), "断开并忘记电脑",
                    "会删除手机上的配对令牌，并停止后台连接。电脑端的这台设备记录需要你在电脑设置页里撤销。",
                    "断开", true, () -> {
                        DshClient.get(host.context()).stop();
                        DshCompanionService.stop(host.context());
                        DshStore.clearPairing(host.context());
                        host.toast("已断开电脑");
                    });
        });
        close.setOnClickListener(v -> dlg.dismiss());
    }

    private static String shortSession(String sid) {
        if (sid == null || sid.isEmpty()) return "（未知会话）";
        return sid.length() <= 10 ? sid : sid.substring(0, 8) + "…";
    }
    private void showDshControlDialog() {
        LinearLayout card = StyledDialog.card(host.activity());
        card.addView(StyledDialog.title(host.activity(), "🎛 电脑设置"));
        TextView status = StyledDialog.body(host.activity(), "读取中…");
        card.addView(status);

        TextView hint = new TextView(host.activity());
        hint.setText("模型和思考强度改的是当前对话绑定的电脑会话；专家角色对之后新建的电脑会话生效。");
        hint.setTextColor(host.col(R.color.muted));
        hint.setTextSize(11);
        hint.setLineSpacing(host.dp(2), 1f);
        hint.setPadding(0, host.dp(8), 0, 0);
        card.addView(hint);

        Button modelBtn = StyledDialog.primaryBtn(host.activity(), "模型 / 思考");
        Button presetBtn = StyledDialog.ghostBtn(host.activity(), "专家角色");
        Button inventoryBtn = StyledDialog.ghostBtn(host.activity(), "插件 / 设置");
        Button refreshBtn = StyledDialog.ghostBtn(host.activity(), "刷新");
        Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());
        card.addView(StyledDialog.buttonRows(host.activity(), modelBtn, presetBtn, inventoryBtn, refreshBtn, close));

        final android.app.Dialog dlg = StyledDialog.show(host.activity(), card, 0.92f);
        dshControlDialog = dlg;
        dshControlStatusView = status;
        Runnable load = () -> loadDshControlStatus(status);
        dshControlReload = load;
        dlg.setOnDismissListener(d -> {
            if (dshControlDialog == dlg) {
                dshControlDialog = null;
                dshControlStatusView = null;
                dshControlReload = null;
            }
        });
        load.run();
        modelBtn.setOnClickListener(v -> new DshPickers(pickersHost()).showDshModelPicker());
        presetBtn.setOnClickListener(v -> new DshPickers(pickersHost()).showDshPresetPicker());
        inventoryBtn.setOnClickListener(v -> showDshInventoryDialog());
        refreshBtn.setOnClickListener(v -> load.run());
        close.setOnClickListener(v -> dlg.dismiss());
    }

    public void refreshDshControlStatus() {
        if (dshControlDialog != null && dshControlDialog.isShowing()
                && dshControlStatusView != null && dshControlReload != null) {
            dshControlReload.run();
        }
    }

    private void loadDshControlStatus(TextView body) {
        body.setText("读取中…");
        JSONObject args = new JSONObject();
        try { args.put("conversationId", host.conversationId()); } catch (Throwable ignored) { }
        host.dshRpc("status", args, (ok, result, error) -> {
            if (!ok || result == null) {
                body.setText("读取失败：" + (error == null || error.isEmpty() ? "电脑端没有响应" : error));
                return;
            }
            JSONObject model = result.optJSONObject("model");
            JSONObject catalog = result.optJSONObject("catalogDefault");
            JSONObject presets = result.optJSONObject("presets");
            JSONObject binding = result.optJSONObject("binding");
            StringBuilder sb = new StringBuilder();
            if (model == null) {
                sb.append("模型：未知");
            } else {
                sb.append("模型：").append(host.jsonText(model, "provider")).append(" / ").append(host.jsonText(model, "model"));
                String effort = host.jsonText(model, "reasoningEffort");
                if (!effort.isEmpty()) sb.append(" · 思考 ").append(effort);
                if (catalog != null && (!host.jsonText(catalog, "provider").equals(host.jsonText(model, "provider"))
                        || !host.jsonText(catalog, "model").equals(host.jsonText(model, "model")))) {
                    sb.append("\n默认：").append(host.jsonText(catalog, "provider")).append(" / ").append(host.jsonText(catalog, "model"));
                }
            }
            if (binding == null) {
                sb.append("\n当前对话还没绑定电脑会话（先发一个任务）");
            } else {
                sb.append("\n会话：").append(shortSession(host.jsonText(binding, "sessionId")));
                String preset = host.jsonText(binding, "agentPreset");
                if (!preset.isEmpty()) sb.append(" · 角色 ").append(preset);
            }
            if (presets != null) {
                String preferred = host.jsonText(presets, "preferred");
                sb.append("\n专家角色：").append(preferred.isEmpty() ? "跟随默认" : preferred);
                sb.append("（默认 ").append(host.jsonText(presets, "default")).append("，共 ")
                        .append(presets.optInt("count")).append(" 个）");
            }
            int pluginCount = result.optInt("plugins", -1);
            if (pluginCount >= 0) sb.append("\n插件：").append(pluginCount).append(" 个");
            body.setText(sb.toString());
        });
    }

    private void showDshInventoryDialog() {
        final TextView body = showDshInventoryShell();
        host.dshRpc("plugins.list", new JSONObject(), (ok, result, error) -> {
            body.setText(buildDshPluginSummary(ok, result, error));
            host.dshRpc("settings.list", new JSONObject(), (ok2, result2, error2) -> {
                body.setText(buildDshSettingsSummary(body.getText(), ok2, result2, error2));
            });
        });
    }

    /** 先开窗再取数：卡片里只有一个「读取中…」正文，返回它供两次回调改写。 */
    private TextView showDshInventoryShell() {
        LinearLayout card = StyledDialog.card(host.activity());
        card.addView(StyledDialog.title(host.activity(), "插件与设置"));
        TextView body = StyledDialog.body(host.activity(), "读取中…");
        NestedLimitScrollView scroll = new NestedLimitScrollView(host.activity());
        scroll.setMaxHeightPx(host.dp(430));
        scroll.addView(body, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = host.dp(4);
        card.addView(scroll, slp);
        Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());
        card.addView(StyledDialog.buttonRows(host.activity(), close));
        android.app.Dialog dlg = StyledDialog.show(host.activity(), card, 0.92f);
        close.setOnClickListener(v -> dlg.dismiss());
        return body;
    }

    /** 插件段：总数 / 启用数 / 最多 18 条启用名单，超出用「…」收尾。 */
    private String buildDshPluginSummary(boolean ok, JSONObject result, String error) {
        StringBuilder sb = new StringBuilder();
        if (!ok || result == null) {
            sb.append("插件读取失败：").append(error).append("\n\n");
        } else {
            JSONArray plugins = result.optJSONArray("plugins");
            int total = plugins == null ? 0 : plugins.length();
            int enabled = 0;
            if (plugins != null) {
                for (int i = 0; i < plugins.length(); i++) {
                    JSONObject p = plugins.optJSONObject(i);
                    if (p != null && p.optBoolean("enabled", false)) enabled++;
                }
            }
            sb.append("插件 ").append(total).append(" 个（启用 ").append(enabled).append("）\n");
            int shown = 0;
            if (plugins != null) {
                for (int i = 0; i < plugins.length() && shown < 18; i++) {
                    JSONObject p = plugins.optJSONObject(i);
                    if (p == null || !p.optBoolean("enabled", false)) continue;
                    sb.append("· ").append(host.jsonText(p, "name")).append("\n");
                    shown++;
                }
                if (total > shown) sb.append("…");
            }
        }
        return sb.toString();
    }

    /** 设置段：接在插件段后面，列出命名空间与可写性；首版只读，附一句去哪改。 */
    private String buildDshSettingsSummary(CharSequence current, boolean ok, JSONObject result,
                                           String error) {
        StringBuilder sb2 = new StringBuilder(current);
        sb2.append("\n\n");
        if (!ok || result == null) {
            sb2.append("设置读取失败：").append(error);
        } else {
            JSONArray namespaces = result.optJSONArray("namespaces");
            sb2.append("设置命名空间 ").append(namespaces == null ? 0 : namespaces.length()).append(" 组");
            sb2.append(result.optBoolean("writable", false) ? "（电脑端可写）\n" : "（电脑端只读）\n");
            if (namespaces != null) {
                for (int i = 0; i < namespaces.length(); i++) {
                    JSONObject n = namespaces.optJSONObject(i);
                    if (n == null) continue;
                    if (i > 0) sb2.append(" · ");
                    sb2.append(host.jsonText(n, "ns"));
                }
            }
            sb2.append("\n\n首版这里只读；要改具体项，去电脑端设置页，或让我下发任务让电脑端 agent 改。");
        }
        return sb2.toString();
    }
    public void addDshTaskCard(LinearLayout container, AppDatabase.MessageItem item) {
        DshTaskCard.add(new DshTaskCard.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public AppDatabase.DshTask task(String taskId) {
                return taskId == null ? null : host.db().getDshTask(taskId);
            }

            @Override public String statusLabel(String status) { return dshTaskStatusLabel(status); }

            @Override public String shortSession(String sessionId) {
                return shortSession(sessionId);
            }

            @Override public Button smallGhost(String text) {
                return smallGhost(text);
            }

            @Override public boolean cancelTask(String requestId) {
                return DshClient.get(host.context()).cancelTask(requestId);
            }

            @Override public void showDetail(AppDatabase.DshTask t) { showDshTaskDetailDialog(t); }

            @Override public String resend(String title, String prompt) {
                return host.sendTask(title, prompt);
            }

            @Override public void toast(String msg) { host.toast(msg); }
        }, container, item.id, item.taskId);
    }

    private Button smallGhost(String text) {
        Button b = new Button(host.activity());
        b.setText(text);
        b.setTextSize(11);
        b.setAllCaps(false);
        b.setTextColor(host.col(R.color.accent));
        b.setBackgroundResource(R.drawable.btn_ghost);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setPadding(host.dp(10), host.dp(4), host.dp(10), host.dp(4));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.leftMargin = host.dp(6);
        b.setLayoutParams(lp);
        return b;
    }

    private static String dshTaskStatusLabel(String status) {
        if (status == null) return "未知";
        switch (status) {
            case "queued": return "待发送";
            case "running": return "执行中";
            case "done": return "已完成";
            case "error": return "失败";
            case "cancelled": return "已取消";
            default: return status;
        }
    }

    private void showDshTaskDetailDialog(AppDatabase.DshTask t) {
        LinearLayout card = StyledDialog.card(host.activity());
        card.addView(StyledDialog.title(host.activity(), "💻 " + (t.title == null ? "电脑任务" : t.title)));
        StringBuilder meta = new StringBuilder();
        meta.append("状态：").append(dshTaskStatusLabel(t.status));
        meta.append("\n发起：").append(host.formatMessageTime(t.createdAt));
        if (t.sessionId != null) meta.append("\n电脑会话：").append(t.sessionId);
        if (t.dshTaskId != null) meta.append("\n电脑任务：").append(t.dshTaskId);
        card.addView(StyledDialog.body(host.activity(), meta.toString()));

        if (t.prompt != null && !t.prompt.trim().isEmpty()) {
            TextView pt = new TextView(host.activity());
            pt.setText("发给电脑的指令\n" + t.prompt.trim());
            pt.setTextColor(host.col(R.color.text2));
            pt.setTextSize(12);
            pt.setLineSpacing(host.dp(2), 1f);
            pt.setPadding(0, host.dp(10), 0, 0);
            pt.setTextIsSelectable(true);
            card.addView(pt);
        }
        String body = "error".equals(t.status) ? t.error : t.result;
        if (body != null && !body.trim().isEmpty()) {
            TextView result = new TextView(host.activity());
            result.setText(MarkdownRenderer.render(body.trim(), host.col(R.color.text),
                    host.col(R.color.muted), host.col(R.color.accent), false));
            result.setTextColor(host.col(R.color.text));
            result.setTextSize(13);
            result.setLineSpacing(0f, 1.2f);
            result.setTextIsSelectable(true);
            result.setPadding(0, host.dp(12), 0, 0);
            NestedLimitScrollView scroll = new NestedLimitScrollView(host.activity());
            scroll.setMaxHeightPx(host.dp(360));
            scroll.addView(result);
            card.addView(scroll);
        }
        Button close = StyledDialog.primaryBtn(host.activity(), CommonLabels.close());
        card.addView(StyledDialog.buttonRows(host.activity(), close));
        android.app.Dialog dlg = StyledDialog.show(host.activity(), card, 0.92f);
        close.setOnClickListener(v -> dlg.dismiss());
    }

    private void showDshApprovalDialog(String raw) {
        JSONObject a;
        try { a = new JSONObject(raw); } catch (Throwable t) { return; }
        String id = a.optString("approvalId");
        if (id.isEmpty()) return;
        if (dshApprovalDialog != null && dshApprovalDialog.isShowing() && id.equals(dshApprovalDialogId)) return;
        if (dshApprovalDialog != null) {
            try { dshApprovalDialog.dismiss(); } catch (Throwable ignored) { }
        }
        dshApprovalDialogId = id;
        final String approvalId = id;
        String tool = a.optString("toolName", "未知操作");
        String reason = DshClient.approvalReason(a);
        JSONObject detail = a.optJSONObject("detail");
        String args = detail == null ? "" : detail.optString("arguments", "");

        LinearLayout card = StyledDialog.card(host.activity());
        card.addView(StyledDialog.title(host.activity(), "🛡 电脑请求审批"));
        card.addView(StyledDialog.body(host.activity(), "操作：" + tool
                + (reason.isEmpty() ? "" : "\n" + reason)
                + "\n\n允许只生效这一次；不处理的话 30 分钟后自动拒绝。"));
        if (!args.isEmpty()) addDshApprovalArgsBlock(card, args);
        Button allow = StyledDialog.primaryBtn(host.activity(), "允许这一次");
        Button deny = StyledDialog.dangerBtn(host.activity(), "拒绝");
        card.addView(StyledDialog.buttonRows(host.activity(), allow, deny));
        android.app.Dialog dlg = StyledDialog.show(host.activity(), card, 0.92f);
        dshApprovalDialog = dlg;
        dlg.setOnDismissListener(d -> {
            if (dshApprovalDialog == dlg) {
                dshApprovalDialog = null;
                dshApprovalDialogId = null;
            }
        });
        bindDshApprovalActions(dlg, approvalId, allow, deny);
    }

    private void bindDshApprovalActions(final android.app.Dialog dlg, final String approvalId,
                                        Button allow, Button deny) {
        allow.setOnClickListener(v -> {
            answerDshApproval(approvalId, "allowed-once");
            dlg.dismiss();
        });
        deny.setOnClickListener(v -> {
            answerDshApproval(approvalId, "rejected");
            dlg.dismiss();
        });
    }

    private void addDshApprovalArgsBlock(LinearLayout card, String args) {
        TextView body = new TextView(host.activity());
        body.setText(args.length() > 3000 ? args.substring(0, 3000) + "…" : args);
        body.setTextColor(host.col(R.color.text2));
        body.setTextSize(11);
        body.setTypeface(android.graphics.Typeface.MONOSPACE);
        body.setTextIsSelectable(true);
        body.setLineSpacing(host.dp(1), 1f);
        body.setPadding(host.dp(8), host.dp(8), host.dp(8), host.dp(8));
        GradientDrawable codeBg = new GradientDrawable();
        codeBg.setColor(host.col(R.color.surfaceInput));
        codeBg.setCornerRadius(host.dp(8));
        body.setBackground(codeBg);
        NestedLimitScrollView scroll = new NestedLimitScrollView(host.activity());
        scroll.setMaxHeightPx(host.dp(220));
        scroll.addView(body);
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = host.dp(10);
        card.addView(scroll, slp);
    }

    private void answerDshApproval(String approvalId, String decision) {
        DshClient c = DshClient.get(host.context());
        if (!c.isConnected()) {
            DshCompanionService.start(host.context());
            host.toast("电脑连接断了，审批没发出去");
            return;
        }
        if (!c.answerApproval(approvalId, decision)) {
            host.toast("审批发送失败");
            return;
        }
        DshNotifier.cancelApproval(host.context(), approvalId);
        host.toast("allowed-once".equals(decision) ? "已允许这一次" : "已拒绝");
    }

    public void registerDshReceiver() {
        if (dshReceiverRegistered) return;
        dshReceiver = new BroadcastReceiver() {
            @Override
            public void onReceive(Context context, Intent intent) {
                if (intent == null || intent.getAction() == null) return;
                if (DshClient.ACTION_TASK.equals(intent.getAction())) {
                    long conv = intent.getLongExtra("conversationId", 0);
                    String requestId = intent.getStringExtra("requestId");
                    String status = intent.getStringExtra("status");
                    if (conv != host.conversationId()) return;
                    long mid = requestId == null ? -1 : host.db().findDshTaskMessageId(requestId);
                    boolean terminal = "done".equals(status) || "error".equals(status) || "cancelled".equals(status);
                    host.refreshChat(conv, terminal ? mid : 0);
                    return;
                }
                if (DshClient.ACTION_APPROVAL.equals(intent.getAction())) {
                    String raw = intent.getStringExtra("approval");
                    if (raw != null) {
                        showDshApprovalDialog(raw);
                    } else {
                        String resolved = intent.getStringExtra("resolved");
                        if (resolved != null && resolved.equals(dshApprovalDialogId)
                                && dshApprovalDialog != null) {
                            try { dshApprovalDialog.dismiss(); } catch (Throwable ignored) { }
                        }
                    }
                    return;
                }
                if (DshClient.ACTION_STATE.equals(intent.getAction())) {
                    String state = intent.getStringExtra("state");
                    String detail = intent.getStringExtra("detail");
                    if ("revoked".equals(state)) {
                        host.toast(detail == null || detail.isEmpty() ? "电脑端配对被移除了，请重新扫码" : detail);
                    }
                }
            }
        };
        IntentFilter f = new IntentFilter();
        f.addAction(DshClient.ACTION_TASK);
        f.addAction(DshClient.ACTION_APPROVAL);
        f.addAction(DshClient.ACTION_STATE);
        try {
            if (Build.VERSION.SDK_INT >= 33) {
                host.context().registerReceiver(dshReceiver, f, Context.RECEIVER_NOT_EXPORTED);
            } else {
                host.context().registerReceiver(dshReceiver, f);
            }
            dshReceiverRegistered = true;
        } catch (Throwable t) {
            android.util.Log.w("VC_DSH", "注册广播失败: " + t.getMessage());
        }
    }

    public void unregisterDshReceiver() {
        if (!dshReceiverRegistered || dshReceiver == null) return;
        try { host.context().unregisterReceiver(dshReceiver); } catch (Throwable ignored) { }
        dshReceiverRegistered = false;
    }

    public void handleDshIntent(Intent intent) {
        if (intent == null) return;
        long conv = intent.getLongExtra("dshConversationId", 0);
        String requestId = intent.getStringExtra("dshRequestId");
        if (conv <= 0) return;
        if (conv != host.conversationId()) {
            host.switchConversation(conv);
        }
        final String req = requestId;
        host.postDelayed(() -> {
            if (req == null || req.isEmpty()) {
                host.scrollToBottom();
                return;
            }
            long mid = host.db().findDshTaskMessageId(req);
            if (mid > 0) host.scrollToMessage(mid);
        }, 300);
    }
}
