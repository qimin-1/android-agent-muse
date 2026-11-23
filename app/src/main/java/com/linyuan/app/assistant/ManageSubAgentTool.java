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
            return err(SubAgentToolText.unknownAction());
        } catch (Throwable t) {
            return err(SubAgentToolText.handleError(
                    t.getMessage() == null ? t.toString() : t.getMessage()));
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
                    return err(SubAgentToolText.providerMissing(wantProv,
                            AsstProviderStore.namesText(ctx)));
                }
            } else {
                pick = AsstProviderStore.byBaseUrl(ctx, panelBase);
            }
            if (pick == null) {
                return err(SubAgentToolText.providerRequiredForModel(
                        AsstProviderStore.namesText(ctx)));
            }
            s.baseUrl = pick.baseUrl;
            s.apiKey = pick.apiKey;
            List<String> models = pick.modelList();
            if (models.isEmpty()) {
                return err(SubAgentToolText.modelListEmpty(pick.name));
            }
            if (!wantModel.isEmpty()) {
                if (!models.contains(wantModel)) {
                    return err(SubAgentToolText.modelMissing(pick.name, wantModel,
                            SubAgentRunner.joinText(models)));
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
        sb.append(n == 0 ? SubAgentToolText.noMatchedJobToStop()
                : SubAgentToolText.stopIssued(n));
        if (!who.isEmpty()) sb.append(SubAgentToolText.filterNote(who));
        sb.append(SubAgentToolText.actualStateHeader());
        boolean any = false;
        for (SubAgentRunner.Job j : before) {
            if (j.sub == null) continue;
            if (!who.isEmpty() && !who.equals(j.sub.name) && !who.equals(j.sub.id)) continue;
            sb.append(SubAgentToolText.jobLine(j.sub.name, j.id, j.state));
            any = true;
        }
        if (!any) sb.append(SubAgentToolText.noMatchedJob());
        sb.append(SubAgentToolText.currentJobsHeader()).append(SubAgentRunner.jobsText());
        return ok(sb.toString());
    }

    private static String handleCreate(Host host, Context ctx, String agentId, JSONObject args,
                                     String panelModel, String panelBase, String panelKey) {
        String nm = args.optString("name", "").trim();
        if (nm.isEmpty()) return err(SubAgentToolText.nameRequired());
        if (SubAgentStore.byName(ctx, agentId, nm) != null) {
            return err(SubAgentToolText.nameTaken(nm));
        }
        if (panelModel == null || panelModel.trim().isEmpty()) {
            return err(SubAgentToolText.panelModelMissing());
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
            return err(SubAgentToolText.screenBusyCreate(busy));
        }
        s.setTools(picked);
        SubAgentStore.save(ctx, agentId, s);
        return ok(SubAgentToolText.created(s.name, s.purpose,
                SubAgentToolCatalog.toolsText(picked), s.ctxTokens));
    }

    private static String handleUpdateOrDelete(Host host, Context ctx, String agentId, JSONObject args,
                                             String action, String who) {
        if (who.isEmpty()) return err(SubAgentToolText.agentRequired());
        SubAgentStore.Sub s = SubAgentStore.byName(ctx, agentId, who);
        if (s == null) s = SubAgentStore.byId(ctx, agentId, who);
        if (s == null) {
            return err(SubAgentToolText.agentNotFound(who,
                    SubAgentRunner.listText(SubAgentStore.list(ctx, agentId))));
        }
        if ("delete".equals(action)) return handleDelete(ctx, agentId, s);
        if (s.fixed) {
            return err(SubAgentToolText.fixedCannotEdit(s.name));
        }
        return handleUpdate(host, ctx, agentId, args, s);
    }

    private static String handleDelete(Context ctx, String agentId, SubAgentStore.Sub s) {
        if (s.fixed) {
            return err(SubAgentToolText.fixedCannotDelete(s.name));
        }
        SubAgentStore.delete(ctx, agentId, s.id);
        return ok(SubAgentToolText.deleted(s.name));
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
        return ok(SubAgentToolText.updated(s.name, changed.toString().trim()));
    }

    private static String applyUpdateFields(Context ctx, String agentId, JSONObject args,
                                        SubAgentStore.Sub s, StringBuilder changed) {
        if (args.has("name")) {
            String nm = args.optString("name", "").trim();
            if (nm.isEmpty()) return err(SubAgentToolText.nameCannotBeEmpty());
            SubAgentStore.Sub other = SubAgentStore.byName(ctx, agentId, nm);
            if (other != null && !other.id.equals(s.id)) {
                return err(SubAgentToolText.nameTakenShort(nm));
            }
            s.name = nm;
            changed.append(SubAgentToolText.changedName(nm));
        }
        if (args.has("purpose")) {
            s.purpose = args.optString("purpose", "").trim();
            changed.append(SubAgentToolText.fieldPurpose());
        }
        if (args.has("prompt")) {
            s.prompt = args.optString("prompt", "").trim();
            changed.append(SubAgentToolText.fieldPrompt());
        }
        if (args.has("think_level")) {
            s.thinkLevel = ReasoningNegotiator.clampLevel(args.optInt("think_level", -1));
            changed.append(SubAgentToolText.changedThink(s.thinkLevel));
        }
        if (args.has("ctx_tokens")) {
            s.ctxTokens = normalizeCtxTokens(args.optInt("ctx_tokens", SubAgentRunner.DEFAULT_CTX_TOKENS));
            changed.append(SubAgentToolText.changedCtx(s.ctxTokens));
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
                return err(SubAgentToolText.screenBusyUpdate(s.name, busy));
            }
            s.setTools(picked);
            changed.append(SubAgentToolText.changedTools(SubAgentToolCatalog.toolsText(picked)));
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
                    return err(SubAgentToolText.providerMissing(upProv,
                            AsstProviderStore.namesText(ctx)));
                }
            } else {
                pick = AsstProviderStore.byBaseUrl(ctx, s.baseUrl);
            }
            if (pick != null) {
                if (!pick.baseUrl.equals(s.baseUrl)) {
                    s.baseUrl = pick.baseUrl;
                    s.apiKey = pick.apiKey;
                    changed.append(SubAgentToolText.changedProvider(pick.name));
                }
                if (!upModel.isEmpty()) {
                    List<String> models = pick.modelList();
                    if (!models.contains(upModel)) {
                        return err(models.isEmpty()
                                ? SubAgentToolText.modelListEmptyShort(pick.name)
                                : SubAgentToolText.modelMissing(pick.name, upModel,
                                        SubAgentRunner.joinText(models)));
                    }
                    s.model = upModel;
                    changed.append(SubAgentToolText.changedModel(upModel));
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