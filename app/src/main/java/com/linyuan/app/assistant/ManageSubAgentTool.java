package com.linyuan.app.assistant;

import android.content.Context;

import com.linyuan.app.AssistantPanel;
import com.linyuan.app.ai.ReasoningNegotiator;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.tools.SubAgentToolCatalog;
import com.linyuan.app.tools.ToolJson;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** manage_sub_agent：子智能体的查看、叫停、创建、修改、删除。 */
public final class ManageSubAgentTool {

    public interface Host {
        Context context();

        /** 已经占着屏幕操作工具的子智能体（排除 excludeId），没有就返回 null。 */
        String screenToolHolder(String agentId, String excludeId);
    }

    private ManageSubAgentTool() { }

    public static String handle(Host host, String agentId, JSONObject args) {
        Context ctx = host.context();

        String action = args == null ? "" : args.optString("action", "").trim();
        String who = args == null ? "" : args.optString("agent", "").trim();
        android.content.SharedPreferences pp = ctx.getSharedPreferences(AssistantPanel.PREFS, Context.MODE_PRIVATE);
        String panelModel = pp.getString("model", "");
        String panelBase = pp.getString("baseUrl", "");
        String panelKey = pp.getString("apiKey", "");
        try {
            if ("jobs".equals(action)) {
                return ok(SubAgentRunner.jobsText());
            }
            if ("stop".equals(action)) return handleStop(who);
            if ("create".equals(action)) {
                return handleCreate(host, ctx, agentId, args, panelModel, panelBase, panelKey);
            }
            if ("update".equals(action) || "delete".equals(action)) {
                return handleUpdateOrDelete(host, ctx, agentId, args, action, who);
            }
            return err("未知 action（只支持 create / update / delete）");
        } catch (Throwable t) {
            return err("管子智能体时出错："
                    + (t.getMessage() == null ? t.toString() : t.getMessage()));
        }
    }

    private static String applyCreateProvider(Context ctx, JSONObject args, String panelBase,
                                             SubAgentStore.Sub s) {
        String wantProv = args.optString("provider", "").trim();
        String wantModel = args.optString("model", "").trim();
        if (!wantProv.isEmpty() || !wantModel.isEmpty()) {
            AsstProviderStore.Prov pick = null;
            if (!wantProv.isEmpty()) {
                pick = AsstProviderStore.byName(ctx, wantProv);
                if (pick == null) pick = AsstProviderStore.byId(ctx, wantProv);
                if (pick == null) {
                    return err("助手的服务商里没有「" + wantProv + "」。有的："
                            + AsstProviderStore.namesText(ctx));
                }
            } else {
                pick = AsstProviderStore.byBaseUrl(ctx, panelBase);
            }
            if (pick == null) {
                return err("要指定 provider 才能用子智能体服务商里的模型。可选的："
                        + AsstProviderStore.namesText(ctx));
            }
            s.baseUrl = pick.baseUrl;
            s.apiKey = pick.apiKey;
            List<String> models = pick.modelList();
            if (models.isEmpty()) {
                return err("「" + pick.name + "」还没有模型列表，让用户先到「子智能体服务商」里补上，你不能自己编一个模型名");
            }
            if (!wantModel.isEmpty()) {
                if (!models.contains(wantModel)) {
                    return err("「" + pick.name + "」里没有模型「" + wantModel + "」。它有："
                            + SubAgentRunner.joinText(models));
                }
                s.model = wantModel;
            } else {
                s.model = models.get(0);
            }
        }
        return null;
    }

    private static String handleStop(String who) {
        // 回报**实际状态**，不是"我发过叫停"（用户 2026-10-20 要求：要有感知反馈）。
        // 起因：助手说"已经叫停了"、实际没停 —— 那一轮它压根没调这个动作；而且旧回执
        // 只给一个数字，就算调了它也无从知道到底停掉了谁、现在还剩什么。
        java.util.List<SubAgentRunner.Job> before = SubAgentRunner.jobs();
        int n = SubAgentRunner.stopJobs(who, false);
        StringBuilder sb = new StringBuilder();
        sb.append(n == 0 ? "没有匹配的活儿可以叫停" : ("已发出叫停（" + n + " 个）"));
        if (!who.isEmpty()) sb.append("，筛选：").append(who);
        sb.append("。实际状态：\n");
        boolean any = false;
        for (SubAgentRunner.Job j : before) {
            if (j.sub == null) continue;
            if (!who.isEmpty() && !who.equals(j.sub.name) && !who.equals(j.sub.id)) continue;
            sb.append("· ").append(j.sub.name).append(" job ").append(j.id)
                    .append(" → ").append(j.state).append("\n");
            any = true;
        }
        if (!any) sb.append("（没有匹配的活儿）\n");
        sb.append("现在系统里的活儿：\n").append(SubAgentRunner.jobsText());
        return ok(sb.toString());
    }

    private static String handleCreate(Host host, Context ctx, String agentId, JSONObject args,
                                     String panelModel, String panelBase, String panelKey) {
        String nm = args.optString("name", "").trim();
        if (nm.isEmpty()) return err("name 不能为空（要给它起个名字）");
        if (SubAgentStore.byName(ctx, agentId, nm) != null) {
            return err("已经有一个叫「" + nm + "」的子智能体了，换个名字，"
                    + "或者用 action=update 改它");
        }
        if (panelModel == null || panelModel.trim().isEmpty()) {
            return err("现在这个助手还没选服务商和模型，先让用户去「设置」里选一个，"
                    + "子智能体跟它用同一个服务商");
        }
        SubAgentStore.Sub s = new SubAgentStore.Sub();
        s.name = nm;
        s.purpose = args.optString("purpose", "").trim();
        s.prompt = args.optString("prompt", "").trim();
        s.model = panelModel.trim();
        s.baseUrl = panelBase == null ? "" : panelBase.trim();
        s.apiKey = panelKey == null ? "" : panelKey.trim();
        String problem = applyCreateProvider(ctx, args, panelBase, s);
        if (problem != null) return problem;
        s.thinkLevel = args.has("think_level") ? args.optInt("think_level", -1) : -1;
        s.ctxTokens = args.has("ctx_tokens")
                ? normalizeCtxTokens(args.optInt("ctx_tokens", SubAgentRunner.DEFAULT_CTX_TOKENS))
                : SubAgentRunner.DEFAULT_CTX_TOKENS;
        List<String> picked = pickedFromArgs(args.optJSONArray("tools"));
        if (picked.isEmpty()) picked = SubAgentStore.subList(SubAgentStore.DEFAULT_TOOLS);
        // 屏幕操作是独占的：一台手机同一时刻只能有一个无障碍操作者。
        // 两个人同时驱动会互相抢焦点、抢输入框，谁都干不成。
        String busy = host.screenToolHolder(agentId, null);
        if (SubAgentToolCatalog.usesScreenTools(picked) && busy != null) {
            return err("不能再建带屏幕操作工具的子智能体：「" + busy
                    + "」已经在管这块屏幕了。一台手机同一时刻只能有一个无障碍操作者，"
                    + "两个会互相抢焦点和输入框，谁都干不成。"
                    + "要加要求就用它的「追加要求」，要换人就先删掉它或改它的工具。");
        }
        s.setTools(picked);
        SubAgentStore.save(ctx, agentId, s);
        return ok("已创建子智能体「" + s.name + "」。职责："
                + (s.purpose.isEmpty() ? "（没写）" : s.purpose)
                + "；工具：" + SubAgentToolCatalog.toolsText(picked)
                + "；上下文：" + s.ctxTokens + " token。"
                + "现在可以用 call_subagent 派活给它。");
    }

    private static String handleUpdateOrDelete(Host host, Context ctx, String agentId, JSONObject args,
                                             String action, String who) {
        if (who.isEmpty()) return err("要指定 agent（改/删哪个子智能体）");
        SubAgentStore.Sub s = SubAgentStore.byName(ctx, agentId, who);
        if (s == null) s = SubAgentStore.byId(ctx, agentId, who);
        if (s == null) {
            return err("没有叫「" + who + "」的子智能体。可用的有：\n"
                    + SubAgentRunner.listText(SubAgentStore.list(ctx, agentId)));
        }
        if ("delete".equals(action)) return handleDelete(ctx, agentId, s);
        if (s.fixed) {
            return err("「" + s.name + "」是用户固定下来的，你改不了 —— "
                    + "它的职责、提示词、工具都由用户自己管。要调整，请让用户到「子智能体」里改。");
        }
        return handleUpdate(host, ctx, agentId, args, s);
    }

    private static String handleDelete(Context ctx, String agentId, SubAgentStore.Sub s) {
        if (s.fixed) {
            return err("「" + s.name + "」是用户固定下来的子智能体，不能删。");
        }
        SubAgentStore.delete(ctx, agentId, s.id);
        return ok("已删除子智能体「" + s.name + "」");
    }

    private static String handleUpdate(Host host, Context ctx, String agentId, JSONObject args,
                                     SubAgentStore.Sub s) {
        StringBuilder changed = new StringBuilder();
        String problem = applyUpdateFields(ctx, agentId, args, s, changed);
        if (problem != null) return problem;
        problem = applyUpdateTools(host, agentId, args, s, changed);
        if (problem != null) return problem;
        problem = applyUpdateProvider(ctx, args, s, changed);
        if (problem != null) return problem;
        SubAgentStore.save(ctx, agentId, s);
        return ok("已更新子智能体「" + s.name + "」（"
                + (changed.length() == 0 ? "没有要改的字段" : changed.toString().trim()) + "）");
    }

    private static String applyUpdateFields(Context ctx, String agentId, JSONObject args,
                                        SubAgentStore.Sub s, StringBuilder changed) {
        if (args.has("name")) {
            String nm = args.optString("name", "").trim();
            if (nm.isEmpty()) return err("name 不能改成空");
            SubAgentStore.Sub other = SubAgentStore.byName(ctx, agentId, nm);
            if (other != null && !other.id.equals(s.id)) {
                return err("已经有一个叫「" + nm + "」的了，换个名字");
            }
            s.name = nm;
            changed.append("名字=").append(nm).append(" ");
        }
        if (args.has("purpose")) {
            s.purpose = args.optString("purpose", "").trim();
            changed.append("职责 ");
        }
        if (args.has("prompt")) {
            s.prompt = args.optString("prompt", "").trim();
            changed.append("提示词 ");
        }
        if (args.has("think_level")) {
            s.thinkLevel = ReasoningNegotiator.clampLevel(args.optInt("think_level", -1));
            changed.append("思考档=").append(s.thinkLevel).append(" ");
        }
        if (args.has("ctx_tokens")) {
            s.ctxTokens = normalizeCtxTokens(args.optInt("ctx_tokens", SubAgentRunner.DEFAULT_CTX_TOKENS));
            changed.append("上下文=").append(s.ctxTokens).append(" ");
        }
        return null;
    }

    private static String applyUpdateTools(Host host, String agentId, JSONObject args,
                                       SubAgentStore.Sub s, StringBuilder changed) {
        if (args.has("tools")) {
            List<String> picked = pickedFromArgs(args.optJSONArray("tools"));
            // 同 create：屏幕操作独占，不能把第二个人也接到这块屏幕上。
            String busy = host.screenToolHolder(agentId, s.id);
            if (SubAgentToolCatalog.usesScreenTools(picked) && busy != null) {
                return err("「" + s.name + "」不能拿屏幕操作工具：「" + busy
                        + "」已经在管这块屏幕了。一台手机同一时刻只能有一个无障碍操作者。");
            }
            s.setTools(picked);
            changed.append("工具=").append(SubAgentToolCatalog.toolsText(picked)).append(" ");
        }
        return null;
    }

    private static String applyUpdateProvider(Context ctx, JSONObject args,
                                          SubAgentStore.Sub s, StringBuilder changed) {
        String upProv = args.optString("provider", "").trim();
        String upModel = args.optString("model", "").trim();
        if (!upProv.isEmpty() || !upModel.isEmpty()) {
            AsstProviderStore.Prov pick = null;
            if (!upProv.isEmpty()) {
                pick = AsstProviderStore.byName(ctx, upProv);
                if (pick == null) pick = AsstProviderStore.byId(ctx, upProv);
                if (pick == null) {
                    return err("助手的服务商里没有「" + upProv + "」。有的："
                            + AsstProviderStore.namesText(ctx));
                }
            } else {
                pick = AsstProviderStore.byBaseUrl(ctx, s.baseUrl);
            }
            if (pick != null) {
                if (!pick.baseUrl.equals(s.baseUrl)) {
                    s.baseUrl = pick.baseUrl;
                    s.apiKey = pick.apiKey;
                    changed.append("服务商=").append(pick.name).append(" ");
                }
                if (!upModel.isEmpty()) {
                    List<String> models = pick.modelList();
                    if (!models.contains(upModel)) {
                        return err(models.isEmpty()
                                ? ("「" + pick.name + "」还没有模型列表，让用户先补上")
                                : ("「" + pick.name + "」里没有模型「" + upModel + "」。它有："
                                        + SubAgentRunner.joinText(models)));
                    }
                    s.model = upModel;
                    changed.append("模型=").append(upModel).append(" ");
                }
            }
        }
        return null;
    }

    /** 只保留已知工具名，重复和空项丢弃。 */
    static List<String> filterKnownTools(List<String> raw) {
        List<String> out = new ArrayList<>();
        if (raw == null) return out;
        for (String t : raw) {
            if (t == null) continue;
            String v = t.trim();
            if (SubAgentToolCatalog.knownTool(v)) out.add(v);
        }
        return out;
    }

    static int normalizeCtxTokens(int v) {
        return v <= 0 ? SubAgentRunner.DEFAULT_CTX_TOKENS : v;
    }

    private static List<String> pickedFromArgs(JSONArray ta) {
        if (ta == null) return new ArrayList<>();
        List<String> raw = new ArrayList<>();
        for (int i = 0; i < ta.length(); i++) raw.add(ta.optString(i, ""));
        return filterKnownTools(raw);
    }

    private static String ok(String msg) {
        return ToolJson.ok(msg);
    }

    private static String err(String msg) {
        return ToolJson.err(msg);
    }
}

