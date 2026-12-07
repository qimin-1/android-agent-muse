package com.linyuan.app.dsh;

import android.app.Activity;
import android.content.Intent;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.ui.DshTaskCard;

import org.json.JSONObject;

import java.util.function.Consumer;
import java.util.function.Function;

/**
 * DshControl 的流程外提（V3-021）：状态弹窗按钮接线、控制面板取数、任务卡宿主、深链跳转。
 * 只搬实现，文案与判定一行未改；DshControl 里保留同名方法做一行委托（结构测试锁着声明顺序）。
 */
final class DshControlFlows {

    private DshControlFlows() { }

    static void onEntry(DshControl.Host host, Runnable showStatus) {
        if (!DshStore.isPaired(host.context())) {
            StyledDialog.confirm(host.activity(), DshControlText.pairTitle(),
                    DshControlText.pairMessage(DshStore.DEFAULT_BASE_URL),
                    DshControlText.pairAction(), false,
                    () -> host.startPairing());
            return;
        }
        showStatus.run();
    }

    /** 控制面板标题下的一行提示（字号/间距与原实现逐项一致）。 */
    static TextView controlHint(DshControl.Host host) {
        TextView hint = new TextView(host.activity());
        hint.setText(DshControlText.controlHint());
        hint.setTextColor(host.col(R.color.muted));
        hint.setTextSize(11);
        hint.setLineSpacing(host.dp(2), 1f);
        hint.setPadding(0, host.dp(8), 0, 0);
        return hint;
    }

    static void loadControlStatus(DshControl.Host host, TextView body,
                                  Function<String, String> shortSession) {
        body.setText(DshControlText.loading());
        JSONObject args = new JSONObject();
        try {
            args.put("conversationId", host.conversationId());
        } catch (Throwable ignored) {
            // 会话号缺失时按 0 传给服务端，和旧实现一致
        }
        host.dshRpc("status", args, (ok, result, error) -> {
            if (!ok || result == null) {
                body.setText(DshControlText.readFailed(error));
                return;
            }
            JSONObject model = result.optJSONObject("model");
            JSONObject catalog = result.optJSONObject("catalogDefault");
            JSONObject presets = result.optJSONObject("presets");
            JSONObject binding = result.optJSONObject("binding");
            StringBuilder sb = new StringBuilder();
            if (model == null) {
                sb.append(DshControlText.modelUnknown());
            } else {
                sb.append(DshControlText.modelLine(host.jsonText(model, "provider"), host.jsonText(model, "model")));
                String effort = host.jsonText(model, "reasoningEffort");
                if (!effort.isEmpty()) {
                    sb.append(DshControlText.effortSuffix(effort));
                }
                if (catalog != null && (!host.jsonText(catalog, "provider").equals(host.jsonText(model, "provider"))
                        || !host.jsonText(catalog, "model").equals(host.jsonText(model, "model")))) {
                    sb.append(DshControlText.catalogLine(host.jsonText(catalog, "provider"), host.jsonText(catalog, "model")));
                }
            }
            if (binding == null) {
                sb.append(DshControlText.convNoBinding());
            } else {
                sb.append(DshControlText.sessionLine(shortSession.apply(host.jsonText(binding, "sessionId"))));
                String preset = host.jsonText(binding, "agentPreset");
                if (!preset.isEmpty()) {
                    sb.append(DshControlText.presetSuffix(preset));
                }
            }
            if (presets != null) {
                String preferred = host.jsonText(presets, "preferred");
                sb.append(DshControlText.presetsLine(preferred, host.jsonText(presets, "default"),
                        presets.optInt("count")));
            }
            int pluginCount = result.optInt("plugins", -1);
            if (pluginCount >= 0) {
                sb.append(DshControlText.pluginsLine(pluginCount));
            }
            body.setText(sb.toString());
        });
    }

    static void addTaskCard(DshControl.Host host, LinearLayout container, AppDatabase.MessageItem item,
                            Function<String, String> statusLabel,
                            Function<String, String> shortSession,
                            Consumer<AppDatabase.DshTask> showDetail) {
        DshTaskCard.add(new DshTaskCard.Host() {
            @Override public Activity activity() { return host.activity(); }

            @Override public int dp(int value) { return host.dp(value); }

            @Override public int col(int colorRes) { return host.col(colorRes); }

            @Override public AppDatabase.DshTask task(String taskId) {
                return taskId == null ? null : host.db().getDshTask(taskId);
            }

            @Override public String statusLabel(String status) { return statusLabel.apply(status); }

            @Override public String shortSession(String sessionId) {
                return shortSession.apply(sessionId);
            }

            @Override public Button smallGhost(String text) {
                return DshControlFlows.smallGhost(host, text);
            }

            @Override public boolean cancelTask(String requestId) {
                return DshClient.get(host.context()).cancelTask(requestId);
            }

            @Override public void showDetail(AppDatabase.DshTask t) { showDetail.accept(t); }

            @Override public String resend(String title, String prompt) {
                return host.sendTask(title, prompt);
            }

            @Override public void toast(String msg) { host.toast(msg); }
        }, container, item.id, item.taskId);
    }

    static Button smallGhost(DshControl.Host host, String text) {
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

    static void handleIntent(DshControl.Host host, Intent intent) {
        if (intent == null) {
            return;
        }
        long conv = intent.getLongExtra("dshConversationId", 0);
        String requestId = intent.getStringExtra("dshRequestId");
        if (conv <= 0) {
            return;
        }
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
            if (mid > 0) {
                host.scrollToMessage(mid);
            }
        }, 300);
    }
}