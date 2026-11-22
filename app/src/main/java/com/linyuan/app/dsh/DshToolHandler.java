package com.linyuan.app.dsh;

import android.content.Context;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

/** 电脑端（dsh）相关的工具：发任务、查状态、看/切电脑端模型与专家角色、插件与设置清单。 */
public final class DshToolHandler {

    public interface Host {
        Context context();

        DshClient client();

        AppDatabase db();

        long conversationId();

        String sendTask(String title, String task) throws Exception;

        JSONObject rpc(String op, JSONObject args) throws Exception;
    }

    private DshToolHandler() { }

    public static String handle(Host host, JSONObject args) throws Exception {
        String action = args == null ? "" : args.optString("action", "");
        DshClient client = host.client();
        if ("send_task".equals(action)) {
            String title = args == null ? "" : args.optString("title", "");
            String task = args == null ? "" : args.optString("task", args.optString("text", ""));
            return host.sendTask(title, task);
        }
        if ("status".equals(action)) return status(host, client);
        if ("task_status".equals(action)) return taskStatus(host, args);
        if ("cancel_task".equals(action)) return cancelTask(host, client, args);
        if ("laptop_status".equals(action)) return laptopStatus(host);
        if ("laptop_models".equals(action)) return laptopModels(host);
        if ("laptop_set_model".equals(action)) return laptopSetModel(host, args);
        if ("laptop_presets".equals(action)) return laptopPresets(host);
        if ("laptop_set_preset".equals(action)) return laptopSetPreset(host, args);
        if ("laptop_plugins".equals(action)) return laptopPlugins(host);
        if ("laptop_settings".equals(action)) return laptopSettings(host);
        return "未知 action：" + action;
    }

    private static String status(Host host, DshClient client) {
        Context c = host.context();
        StringBuilder sb = new StringBuilder();
        sb.append("paired=").append(DshStore.isPaired(c));
        sb.append("\nbaseUrl=").append(DshStore.baseUrl(c));
        sb.append("\nserver=").append(DshStore.serverName(c));
        sb.append("\nstate=").append(client.state());
        sb.append("\ndetail=").append(client.stateDetail());
        long conv = host.conversationId();
        if (conv > 0) {
            AppDatabase.DshBinding b = host.db().getDshBinding(conv);
            sb.append("\nconversationBinding=").append(b == null ? "none" : b.sessionId);
        }
        return sb.toString();
    }

    private static String taskStatus(Host host, JSONObject args) throws Exception {
        String requestId = args == null ? "" : args.optString("request_id", "");
        long conv = host.conversationId();
        AppDatabase.DshTask t = requestId.isEmpty()
                ? host.db().latestDshTask(conv)
                : host.db().getDshTask(requestId);
        if (t == null) return "当前对话还没有电脑任务。";
        StringBuilder sb = new StringBuilder();
        sb.append("title=").append(t.title);
        sb.append("\nstatus=").append(t.status);
        sb.append("\nrequest_id=").append(t.requestId);
        if (t.sessionId != null) sb.append("\nsession_id=").append(t.sessionId);
        if (t.error != null && !t.error.isEmpty()) sb.append("\nerror=").append(t.error);
        if (t.result != null && !t.result.isEmpty()) {
            sb.append("\nresult:\n").append(truncate(t.result, 6000));
        } else if ("queued".equals(t.status) || "running".equals(t.status)) {
            sb.append("\n（电脑还在执行，稍后再查）");
        }
        return sb.toString();
    }

    private static String cancelTask(Host host, DshClient client, JSONObject args) throws Exception {
        String requestId = args == null ? "" : args.optString("request_id", "");
        long conv = host.conversationId();
        AppDatabase.DshTask t = requestId.isEmpty()
                ? host.db().latestDshTask(conv)
                : host.db().getDshTask(requestId);
        if (t == null) return "没有找到要取消的任务。";
        if (!"queued".equals(t.status) && !"running".equals(t.status)) {
            return "任务已经结束了（" + t.status + "），不需要取消。";
        }
        if (!client.cancelTask(t.requestId)) {
            return "取消失败：任务还没被电脑端接收，或连接已断开。";
        }
        return "已向电脑发送取消请求。";
    }

    private static String laptopStatus(Host host) throws Exception {
        JSONObject a = new JSONObject();
        a.put("conversationId", host.conversationId());
        JSONObject r = host.rpc("status", a);
        JSONObject model = r.optJSONObject("model");
        JSONObject binding = r.optJSONObject("binding");
        JSONObject presets = r.optJSONObject("presets");
        StringBuilder sb = new StringBuilder();
        sb.append("电脑：").append(text(r, "server"));
        if (model != null) {
            sb.append("\n模型：").append(text(model, "provider")).append(" / ").append(text(model, "model"));
            String effort = text(model, "reasoningEffort");
            if (!effort.isEmpty()) sb.append("（思考 ").append(effort).append("）");
        }
        if (binding != null) {
            sb.append("\n本对话电脑会话：").append(text(binding, "sessionId"));
            String preset = text(binding, "agentPreset");
            if (!preset.isEmpty()) sb.append("（角色 ").append(preset).append("）");
        } else {
            sb.append("\n本对话还没绑定电脑会话（先发一个任务）");
        }
        if (presets != null) {
            String preferred = text(presets, "preferred");
            sb.append("\n专家角色：").append(preferred.isEmpty() ? "跟随默认" : preferred)
                    .append("（默认 ").append(text(presets, "default")).append("，共 ")
                    .append(presets.optInt("count")).append(" 个；对新会话生效）");
        }
        int plugins = r.optInt("plugins", -1);
        if (plugins >= 0) sb.append("\n插件：").append(plugins).append(" 个");
        return sb.toString();
    }

    private static String laptopModels(Host host) throws Exception {
        JSONObject r = host.rpc("models.list", new JSONObject());
        JSONObject def = r.optJSONObject("default");
        StringBuilder sb = new StringBuilder();
        if (def != null) {
            sb.append("默认：").append(text(def, "provider")).append(" / ").append(text(def, "model")).append("\n");
        }
        JSONArray groups = r.optJSONArray("groups");
        if (groups != null) {
            for (int i = 0; i < groups.length(); i++) {
                JSONObject g = groups.optJSONObject(i);
                if (g == null) continue;
                sb.append("\n[").append(text(g, "id")).append("]");
                JSONArray models = g.optJSONArray("models");
                if (models == null) continue;
                for (int j = 0; j < models.length(); j++) {
                    JSONObject m = models.optJSONObject(j);
                    if (m == null) continue;
                    sb.append("\n· ").append(text(m, "id"));
                    JSONObject reasoning = m.optJSONObject("reasoning");
                    JSONArray efforts = reasoning == null ? null : reasoning.optJSONArray("efforts");
                    if (efforts != null && efforts.length() > 0) {
                        sb.append(" 思考: ");
                        for (int k = 0; k < efforts.length(); k++) {
                            JSONObject eff = efforts.optJSONObject(k);
                            if (eff == null) continue;
                            if (k > 0) sb.append("/");
                            sb.append(text(eff, "id"));
                        }
                    }
                }
            }
        }
        JSONArray failures = r.optJSONArray("failures");
        if (failures != null && failures.length() > 0) {
            sb.append("\n\n不可用：");
            for (int i = 0; i < failures.length(); i++) {
                JSONObject f = failures.optJSONObject(i);
                if (f == null) continue;
                if (i > 0) sb.append("；");
                sb.append(text(f, "id")).append(" ").append(text(f, "message"));
            }
        }
        return sb.toString();
    }

    private static String laptopSetModel(Host host, JSONObject args) throws Exception {
        String provider = args == null ? "" : args.optString("provider", "");
        String model = args == null ? "" : args.optString("model", "");
        String effort = args == null ? "" : args.optString("reasoning_effort", "");
        if (provider.isEmpty() || model.isEmpty()) return "需要 provider 和 model（先用 laptop_models 查）。";
        JSONObject a = new JSONObject();
        a.put("conversationId", host.conversationId());
        a.put("provider", provider);
        a.put("model", model);
        if (!effort.isEmpty()) a.put("reasoningEffort", effort);
        JSONObject r = host.rpc("models.set", a);
        JSONObject sel = r.optJSONObject("selected");
        String label = sel == null ? provider + " / " + model
                : text(sel, "provider") + " / " + text(sel, "model");
        String eff = sel == null ? "" : text(sel, "reasoningEffort");
        return "已把本对话绑定的电脑会话切到：" + label + (eff.isEmpty() ? "" : "（思考 " + eff + "）");
    }

    private static String laptopPresets(Host host) throws Exception {
        JSONObject r = host.rpc("presets.list", new JSONObject());
        JSONArray rows = r.optJSONArray("presets");
        StringBuilder sb = new StringBuilder("电脑端专家角色：");
        if (rows == null || rows.length() == 0) return sb.append("（无）").toString();
        for (int i = 0; i < rows.length(); i++) {
            JSONObject p = rows.optJSONObject(i);
            if (p == null) continue;
            sb.append("\n· ").append(text(p, "id"));
            String name = text(p, "name");
            if (!name.isEmpty() && !name.equals(text(p, "id"))) sb.append("（").append(name).append("）");
            if (p.optBoolean("isDefault", false)) sb.append(" [默认]");
            String desc = text(p, "description");
            if (!desc.isEmpty()) sb.append(" — ").append(desc);
        }
        sb.append("\n\n用 laptop_set_preset 选择；只对之后新建的电脑会话生效。");
        return sb.toString();
    }

    private static String laptopSetPreset(Host host, JSONObject args) throws Exception {
        String preset = args == null ? "" : args.optString("preset", args.optString("id", ""));
        if (preset.isEmpty()) return "需要 preset（先用 laptop_presets 查）。";
        JSONObject a = new JSONObject();
        a.put("id", preset);
        host.rpc("presets.use", a);
        return "已把电脑端之后新建会话的专家角色设为：" + preset + "（已绑定的会话不变）。";
    }

    private static String laptopPlugins(Host host) throws Exception {
        JSONObject r = host.rpc("plugins.list", new JSONObject());
        JSONArray rows = r.optJSONArray("plugins");
        int total = rows == null ? 0 : rows.length();
        int enabled = 0;
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject p = rows.optJSONObject(i);
                if (p != null && p.optBoolean("enabled", false)) enabled++;
            }
        }
        StringBuilder sb = new StringBuilder("电脑端插件 " + total + " 个（启用 " + enabled + "）：\n");
        int shown = 0;
        if (rows != null) {
            for (int i = 0; i < rows.length() && shown < 40; i++) {
                JSONObject p = rows.optJSONObject(i);
                if (p == null || !p.optBoolean("enabled", false)) continue;
                sb.append("· ").append(text(p, "name"));
                String phase = text(p, "phase");
                if (!phase.isEmpty()) sb.append(" [").append(phase).append("]");
                sb.append("\n");
                shown++;
            }
            if (total > shown) sb.append("…（其余省略；这里是只读清单）");
        }
        return sb.toString();
    }

    private static String laptopSettings(Host host) throws Exception {
        JSONObject r = host.rpc("settings.list", new JSONObject());
        JSONArray rows = r.optJSONArray("namespaces");
        StringBuilder sb = new StringBuilder("电脑端设置命名空间 " + (rows == null ? 0 : rows.length()) + " 组");
        sb.append(r.optBoolean("writable", false) ? "（电脑端可写）：" : "（电脑端只读）：");
        if (rows != null) {
            for (int i = 0; i < rows.length(); i++) {
                JSONObject n = rows.optJSONObject(i);
                if (n == null) continue;
                if (i > 0) sb.append(" · ");
                sb.append(text(n, "ns"));
            }
        }
        sb.append("\n\n这里只读；要改具体项，去电脑端设置页，或让我下发任务让电脑端 agent 改。");
        return sb.toString();
    }

    /** JSON 里取字符串；"null" 视作空。 */
    static String text(JSONObject o, String key) {
        String v = o == null ? "" : o.optString(key, "");
        return "null".equals(v) ? "" : v;
    }

    static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() > max ? s.substring(0, max) + "\n…（已截断）" : s;
    }
}