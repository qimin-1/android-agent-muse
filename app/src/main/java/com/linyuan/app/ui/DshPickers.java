package com.linyuan.app.ui;

import android.app.Activity;
import android.app.Dialog;
import android.graphics.drawable.GradientDrawable;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.linyuan.app.R;
import com.linyuan.app.core.CommonLabels;
import com.linyuan.app.core.StyledDialog;
import com.linyuan.app.dsh.DshClient;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * 电脑端（DSH）的模型 / 思考强度 / 专家角色三个选择器：第 338 轮从 MainActivity 原样搬出的半屏弹窗。
 *
 * <p>三者的共同流程：先 dshRpc 拉清单 → 构建卡片与滚动列表 → 点击后 RPC 应用并刷新控制页状态。
 * 所有 Activity 依赖（dp/col/toast/当前会话/刷新）收进 Host，本类只负责视图与交互。
 */
public final class DshPickers {

    public interface Host {
        Activity activity();
        int dp(int value);
        int col(int colorRes);
        void toast(String message);
        void dshRpc(String op, JSONObject args, DshClient.RpcCallback callback);
        long conversationId();
        void refreshStatus();
        String jsonText(JSONObject obj, String key);
    }

    private final Host host;

    public DshPickers(Host host) {
        this.host = host;
    }

    private TextView dshPickRow(LinearLayout parent, String title, String sub, Runnable onClick) {
        TextView row = new TextView(host.activity());
        row.setText(sub == null || sub.isEmpty() ? title : title + "\n" + sub);
        row.setTextColor(host.col(R.color.text));
        row.setTextSize(13);
        row.setLineSpacing(host.dp(2), 1f);
        row.setPadding(host.dp(12), host.dp(10), host.dp(12), host.dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(host.col(R.color.surfaceInput));
        bg.setCornerRadius(host.dp(10));
        row.setBackground(bg);
        row.setClickable(true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = host.dp(6);
        parent.addView(row, lp);
        row.setOnClickListener(v -> onClick.run());
        return row;
    }

    private LinearLayout dshPickerCard(String title, String hint) {
        LinearLayout card = StyledDialog.card(host.activity());
        card.addView(StyledDialog.title(host.activity(), title));
        if (hint != null && !hint.isEmpty()) {
            TextView h = StyledDialog.body(host.activity(), hint);
            card.addView(h);
        }
        return card;
    }

    public void showDshModelPicker() {
        host.dshRpc("models.list", new JSONObject(), (ok, result, error) -> {
            if (!ok || result == null) {
                host.toast("读取模型失败：" + (error == null ? "电脑端没有响应" : error));
                return;
            }
            LinearLayout card = dshPickerCard("选择电脑模型", "点击模型即可切换；带思考档位的会再选强度。");
            NestedLimitScrollView scroll = buildDshScroll(360);
            LinearLayout list = new LinearLayout(host.activity());
            list.setOrientation(LinearLayout.VERTICAL);
            JSONArray groups = result.optJSONArray("groups");
            final android.app.Dialog[] holder = new android.app.Dialog[1];
            addDshModelGroups(list, groups, holder);
            attachDshPickerCard(card, scroll, list, holder);
        });
    }

    private NestedLimitScrollView buildDshScroll(int maxHeightDp) {
        NestedLimitScrollView scroll = new NestedLimitScrollView(host.activity());
        scroll.setMaxHeightPx(host.dp(maxHeightDp));
        return scroll;
    }

    private void addDshModelGroups(LinearLayout list, JSONArray groups,
                                   final android.app.Dialog[] holder) {
        if (groups != null) {
            for (int i = 0; i < groups.length(); i++) {
                JSONObject group = groups.optJSONObject(i);
                if (group == null) continue;
                TextView header = new TextView(host.activity());
                header.setText(host.jsonText(group, "name") + "（" + host.jsonText(group, "id") + "）");
                header.setTextColor(host.col(R.color.muted));
                header.setTextSize(11);
                header.setPadding(host.dp(2), host.dp(10), 0, host.dp(2));
                list.addView(header);
                JSONArray models = group.optJSONArray("models");
                if (models == null) continue;
                for (int j = 0; j < models.length(); j++) {
                    JSONObject m = models.optJSONObject(j);
                    if (m == null) continue;
                    addDshModelRow(list, group, m, holder);
                }
            }
        }
    }

    private void addDshModelRow(LinearLayout list, JSONObject group, JSONObject m,
                                final android.app.Dialog[] holder) {
        String provider = host.jsonText(group, "id");
        String modelId = host.jsonText(m, "id");
        JSONObject reasoning = m.optJSONObject("reasoning");
        JSONArray efforts = reasoning == null ? null : reasoning.optJSONArray("efforts");
        StringBuilder sub = new StringBuilder(provider);
        if (efforts != null && efforts.length() > 0) {
            sub.append(" · 思考 ");
            for (int k = 0; k < efforts.length(); k++) {
                JSONObject eff = efforts.optJSONObject(k);
                if (eff == null) continue;
                if (k > 0) sub.append("/");
                sub.append(host.jsonText(eff, "id"));
            }
        }
        String desc = host.jsonText(m, "description");
        if (!desc.isEmpty()) sub.append(" · ").append(desc);
        dshPickRow(list, host.jsonText(m, "name"), sub.toString(), () -> {
            Runnable onApplied = () -> {
                if (holder[0] != null) holder[0].dismiss();
            };
            if (efforts != null && efforts.length() > 0) {
                showDshEffortPicker(provider, modelId, reasoning, onApplied);
            } else {
                applyDshModel(provider, modelId, null, onApplied);
            }
        });
    }

    private void attachDshPickerCard(LinearLayout card, NestedLimitScrollView scroll,
                                    LinearLayout list, final android.app.Dialog[] holder) {
        scroll.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = host.dp(8);
        card.addView(scroll, slp);
        Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());
        card.addView(StyledDialog.buttonRows(host.activity(), close));
        holder[0] = StyledDialog.show(host.activity(), card, 0.92f);
        close.setOnClickListener(v -> holder[0].dismiss());
    }

    private void showDshEffortPicker(String provider, String modelId, JSONObject reasoning, Runnable onApplied) {
        LinearLayout card = dshPickerCard("思考强度", modelId + " 支持这些档位；不选则用模型默认。");
        NestedLimitScrollView scroll = new NestedLimitScrollView(host.activity());
        scroll.setMaxHeightPx(host.dp(320));
        LinearLayout list = new LinearLayout(host.activity());
        list.setOrientation(LinearLayout.VERTICAL);
        final android.app.Dialog[] holder = new android.app.Dialog[1];
        JSONArray efforts = reasoning == null ? null : reasoning.optJSONArray("efforts");
        if (efforts != null) {
            for (int i = 0; i < efforts.length(); i++) {
                JSONObject eff = efforts.optJSONObject(i);
                if (eff == null) continue;
                String id = host.jsonText(eff, "id");
                String name = host.jsonText(eff, "name");
                dshPickRow(list, name.isEmpty() ? id : name, host.jsonText(eff, "description"), () -> {
                    if (holder[0] != null) holder[0].dismiss();
                    applyDshModel(provider, modelId, id, onApplied);
                });
            }
        }
        String def = host.jsonText(reasoning, "defaultEffort");
        dshPickRow(list, "用模型默认" + (def.isEmpty() ? "" : "（" + def + "）"), "", () -> {
            if (holder[0] != null) holder[0].dismiss();
            applyDshModel(provider, modelId, null, onApplied);
        });
        scroll.addView(list, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        slp.topMargin = host.dp(8);
        card.addView(scroll, slp);
        Button close = StyledDialog.ghostBtn(host.activity(), CommonLabels.close());
        card.addView(StyledDialog.buttonRows(host.activity(), close));
        holder[0] = StyledDialog.show(host.activity(), card, 0.92f);
        close.setOnClickListener(v -> holder[0].dismiss());
    }

    private void applyDshModel(String provider, String modelId, String effort, Runnable onApplied) {
        JSONObject args = new JSONObject();
        try {
            args.put("conversationId", host.conversationId());
            args.put("provider", provider);
            args.put("model", modelId);
            if (effort != null && !effort.isEmpty()) args.put("reasoningEffort", effort);
        } catch (Throwable ignored) { }
        host.toast("正在切换电脑模型…");
        host.dshRpc("models.set", args, (ok, result, error) -> {
            if (!ok) {
                host.toast("切换失败：" + (error == null || error.isEmpty() ? "电脑端没有响应" : error));
                return;
            }
            JSONObject selected = result == null ? null : result.optJSONObject("selected");
            String label = selected == null ? modelId
                    : host.jsonText(selected, "provider") + " / " + host.jsonText(selected, "model");
            String eff = selected == null ? "" : host.jsonText(selected, "reasoningEffort");
            host.toast("已切到 " + label + (eff.isEmpty() ? "" : " · " + eff));
            if (onApplied != null) onApplied.run();
            host.refreshStatus();
        });
    }

    public void showDshPresetPicker() {
        host.dshRpc("presets.list", new JSONObject(), (ok, result, error) -> {
            if (!ok || result == null) {
                host.toast("读取专家角色失败：" + (error == null ? "电脑端没有响应" : error));
                return;
            }
            LinearLayout card = dshPickerCard("专家角色",
                    "选中的角色只对之后新建的电脑会话生效；已经绑定的会话保持原角色。");
            NestedLimitScrollView scroll = buildDshScroll(360);
            LinearLayout list = new LinearLayout(host.activity());
            list.setOrientation(LinearLayout.VERTICAL);
            final android.app.Dialog[] holder = new android.app.Dialog[1];
            addDshDefaultPresetRow(list, holder);
            addDshPresetRows(list, result.optJSONArray("presets"), holder);
            attachDshPickerCard(card, scroll, list, holder);
        });
    }

    /** 「跟随默认」行：清空 presets.use 的 id，让电脑端回到自己的默认专家角色。 */
    private void addDshDefaultPresetRow(LinearLayout list, final android.app.Dialog[] holder) {
        dshPickRow(list, "跟随默认", "不指定，使用电脑端的默认专家角色", () -> {
            if (holder[0] != null) holder[0].dismiss();
            JSONObject args = new JSONObject();
            try { args.put("id", ""); } catch (Throwable ignored) { }
            host.dshRpc("presets.use", args, (ok2, result2, error2) -> {
                if (!ok2) {
                    host.toast("设置失败：" + (error2 == null || error2.isEmpty() ? "电脑端没有响应" : error2));
                    return;
                }
                host.toast("已改为跟随电脑默认角色");
                host.refreshStatus();
            });
        });
    }

    private void addDshPresetRows(LinearLayout list, JSONArray presets,
                                  final android.app.Dialog[] holder) {
        if (presets != null) {
            for (int i = 0; i < presets.length(); i++) {
                JSONObject p = presets.optJSONObject(i);
                if (p == null) continue;
                addDshPresetRow(list, p, holder);
            }
        }
    }

    /** 单个专家角色行：副标题 = id ·（默认）· 描述；点选后 presets.use 并刷新状态。 */
    private void addDshPresetRow(LinearLayout list, JSONObject p, final android.app.Dialog[] holder) {
        String id = host.jsonText(p, "id");
        String name = host.jsonText(p, "name");
        boolean isDefault = p.optBoolean("isDefault", false);
        StringBuilder sub = new StringBuilder(id);
        if (isDefault) sub.append(" · 默认");
        String desc = host.jsonText(p, "description");
        if (!desc.isEmpty()) sub.append(" · ").append(desc);
        dshPickRow(list, name.isEmpty() ? id : name, sub.toString(), () -> {
            if (holder[0] != null) holder[0].dismiss();
            JSONObject args = new JSONObject();
            try { args.put("id", id); } catch (Throwable ignored) { }
            host.dshRpc("presets.use", args, (ok2, result2, error2) -> {
                if (!ok2) {
                    host.toast("设置失败：" + (error2 == null || error2.isEmpty() ? "电脑端没有响应" : error2));
                    return;
                }
                host.toast("新电脑会话将使用角色：" + (name.isEmpty() ? id : name));
                host.refreshStatus();
            });
        });
    }
}
