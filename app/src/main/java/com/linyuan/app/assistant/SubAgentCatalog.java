package com.linyuan.app.assistant;

import com.linyuan.app.AssistantPanel;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.tools.SubAgentToolCatalog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

/** 子智能体的工具/提示词装配（V3-021 从 SubAgentRunner 外提，工具名与文案不变）。 */
final class SubAgentCatalog {

    private SubAgentCatalog() { }

    static JSONArray buildTools(SubAgentHost act, List<String> granted) {
        JSONArray out = new JSONArray();
        if (granted == null || granted.isEmpty()) { return out; }
        JSONArray all = act.buildAssistantTools();
        for (String name : granted) {
            // 主助手侧不给主对话专属的定时任务三件套：旧 prefs 里存着也在这里排掉
            if (SubAgentToolCatalog.isMainChatOnly(name)) { continue; }
            for (int i = 0; i < all.length(); i++) {
                JSONObject t = all.optJSONObject(i);
                JSONObject fn = t == null ? null : t.optJSONObject("function");
                if (fn != null && name.equals(fn.optString("name"))) {
                    out.put(t);
                    break;
                }
            }
        }
        return out;
    }

    /** 主助手在面板里勾选的那套工具（派活/管理两个由 fullAssistantTools 单独补）。 */
    static List<String> grantedToolsFromPrefs(android.content.Context c) {
        String raw = c.getSharedPreferences(AssistantPanel.PREFS, android.content.Context.MODE_PRIVATE)
                .getString("mainTools", "");
        List<String> out = new ArrayList<>();
        for (String s : raw.split(",")) {
            String t = s.trim();
            if (!t.isEmpty() && SubAgentToolCatalog.knownTool(t)) { out.add(t); }
        }
        return out;
    }

    /** 面板里说话用的那一整套工具：勾选的 + 派活 + 管理。 */
    static JSONArray fullAssistantTools(SubAgentHost act, String agentId) throws Exception {
        JSONArray tools = buildTools(act, grantedToolsFromPrefs(act.context()));
        JSONArray subTools = buildTool(SubAgentStore.list(act.context(), agentId));
        for (int i = 0; i < subTools.length(); i++) { tools.put(subTools.get(i)); }
        List<String> grantable = SubAgentToolCatalog.grantableNames(true);
        List<String> provNames = new ArrayList<>();
        for (AsstProviderStore.Prov pvd : AsstProviderStore.list(act.context())) {
            provNames.add(pvd.name + "（" + joinText(pvd.modelList()) + "）");
        }
        JSONArray mgTools = buildManageTool(grantable, provNames);
        for (int i = 0; i < mgTools.length(); i++) { tools.put(mgTools.get(i)); }
        return tools;
    }

    static JSONArray buildTool(List<SubAgentStore.Sub> subs) {
        JSONArray arr = new JSONArray();
        List<SubAgentStore.Sub> usable = new ArrayList<>();
        if (subs != null) {
            for (SubAgentStore.Sub s : subs) {
                if (s != null && s.usable()) {
                    usable.add(s);
                }
            }
        }
        if (usable.isEmpty()) { return arr; }
        try {
            JSONObject fn = new JSONObject();
            fn.put("name", "call_subagent");
            fn.put("description", "Dispatch a task to a dedicated sub-agent. This returns IMMEDIATELY with a dispatch receipt - "
                    + "the job runs in the background and you are NOT waiting for it. "
                    + "Say in your reply who you dispatched and what for, then end your turn normally; when the job finishes it comes back to you as a new message "
                    + "and you get another turn to decide (report it to the user, dispatch the next step, or wrap up). "
                    + "You may dispatch several sub-agents in a row - they run in parallel - so never hold one job open waiting for another one. "
                    + "Never state its result before it has reported back - you do not know it yet. "
                    + "Fits work that has an owner or needs repeated research, e.g. checking the latest news, dedicated lookup work, or organizing things in a fixed routine. "
                    + "task must be a self-contained, complete task description - the sub-agent cannot see your conversation with the user, "
                    + "so spell out the background, the requirements, and the format you want.");

            JSONObject props = new JSONObject();
            JSONArray names = new JSONArray();
            StringBuilder who = new StringBuilder("Which sub-agent to dispatch to. Options: ");
            for (int i = 0; i < usable.size(); i++) {
                SubAgentStore.Sub s = usable.get(i);
                names.put(s.name);
                who.append(i == 0 ? "" : "; ").append(s.name);
                if (s.purpose != null && !s.purpose.trim().isEmpty()) {
                    who.append(" (").append(s.purpose.trim()).append(")");
                }
            }
            who.append(".");
            JSONObject agentProp = new JSONObject();
            agentProp.put("type", "string");
            agentProp.put("enum", names);
            agentProp.put("description", who.toString());
            props.put("agent", agentProp);
            props.put("task", new JSONObject().put("type", "string")
                    .put("description", "The concrete task for it to do: self-contained, with background and requirements spelled out"));
            props.put("delay_minutes", new JSONObject().put("type", "integer")
                    .put("description", "Optional. When the user says to do it later (\"6 minutes from now\", \"after 9\"), "
                            + "put the number of minutes here - the system holds the job and it starts on its own at that time. "
                            + "Do NOT dispatch it immediately and tell it to wait in the task text; pass delay_minutes instead. "
                            + "0 or omitted = start right now. Max 1440."));

            fn.put("parameters", new JSONObject().put("type", "object")
                    .put("properties", props)
                    .put("required", new JSONArray().put("agent").put("task")));
            arr.put(new JSONObject().put("type", "function").put("function", fn));
        } catch (Exception ignored) { }
        return arr;
    }

    static String promptBlock(List<SubAgentStore.Sub> subs, List<String> toolNames,
                              List<String> providers) {
        StringBuilder sb = new StringBuilder();
        sb.append("\n[Your sub-agents]\n");
        List<SubAgentStore.Sub> usable = new ArrayList<>();
        if (subs != null) {
            for (SubAgentStore.Sub s : subs) {
                if (s != null && s.usable()) {
                    usable.add(s);
                }
            }
        }
        if (usable.isEmpty()) {
            sb.append("You currently have no workers. For jobs that need repeated research - checking the latest news, "
                    + "dedicated lookup work, organizing things in a fixed routine - rather than researching from scratch yourself, "
                    + "first create a dedicated sub-agent with manage_subagent, then dispatch the job to it.\n");
        } else {
            sb.append("These dedicated sub-agents work for you; use call_subagent to dispatch specialized tasks to them:\n");
            sb.append(listText(usable));
            sb.append("Rule of thumb: if a job has a dedicated owner or needs repeated research, dispatch it to the matching sub-agent "
                    + "instead of researching from scratch yourself; when dispatching, write the task description in full (they cannot see your conversation with the user).\n");
            // 2026-10-17 加：把"已经派出去、还没回报"的活儿直接写进提示词。
            // 用户反馈的"旧任务又被拉起来"真相就是：助手没有派发记录，看到 job 空跑就重派一遍。
            // 有了这一段，它每次开口前就知道自己手里还有谁在跑。
            String live = SubAgentRunner.jobsText();
            if (!live.startsWith(SubAgentJobText.jobsNone())) {
                sb.append("**Jobs you have already dispatched (still not reported back)**:\n").append(live)
                        .append("Do NOT dispatch the same work again while it is listed here - it will report back on its own.\n\n");
            }
            sb.append("**Dispatch is asynchronous**: call_subagent returns at once with a receipt - tell the user what you sent and to whom, then stop. "
                    + "When the job finishes it comes back to you as a new message and you get another turn to decide how to report it. "
                    + "Several sub-agents can run in parallel - never dispatch one and sit waiting, and never state a result before it has reported back.\n");
            sb.append("**Do not create a new agent when an existing one already covers the role**: if someone above already handles this kind of work, "
                    + "use that one instead of building another that does the same thing - two agents on the same capability "
                    + "fight over the same tools and the same screen, and each keeps its own duplicate log. "
                    + SubAgentPromptText.screenOperatorExample()
                    + "if a dedicated researcher already exists, do not create another one. "
                    + SubAgentPromptText.builtinCannotModify()
                    + "you may only assign work within their fixed role; to add requirements for them, the user must write the extra requirements themselves under Sub-agents.\n");
        }
        sb.append("Use manage_subagent to create, modify, or remove agents: "
                + "grant tool permissions based on what the task actually needs (tools takes tool names; if omitted, it gets only web search and page fetching); "
                + "you also set the context window and thinking level according to task difficulty.");
        if (toolNames != null && !toolNames.isEmpty()) {
            sb.append("Tools you can grant right now: ").append(joinText(toolNames)).append(".");
        }
        if (providers != null && !providers.isEmpty()) {
            sb.append("\nWhen creating a sub-agent you can pick which provider and model to use (provider / model). "
                    + "These providers are reserved for you: ").append(joinText(providers))
                    .append(". If not specified, the one you are currently using applies.");
        }
        sb.append("\n");
        return sb.toString();
    }

    static String joinText(List<String> list) {
        if (list == null || list.isEmpty()) { return ""; }
        StringBuilder sb = new StringBuilder();
        for (String s : list) {
            if (sb.length() > 0) { sb.append("、"); }
            sb.append(s);
        }
        return sb.toString();
    }

    static JSONArray buildManageTool(List<String> grantable, List<String> providers) {
        JSONArray arr = new JSONArray();
        try {
            JSONObject fn = new JSONObject();
            fn.put("name", "manage_subagent");
            fn.put("description", manageSubagentDescription());

            JSONObject props = manageSubagentProperties(grantable, providers);

            fn.put("parameters", new JSONObject().put("type", "object")
                    .put("properties", props)
                    .put("required", new JSONArray().put("action")));
            arr.put(new JSONObject().put("type", "function").put("function", fn));
        } catch (Exception ignored) { }
        return arr;
    }

    /** manage_subagent 的说明文案（含内置子智能体的边界）。 */
    private static String manageSubagentDescription() {
        return "Create / modify / delete your own sub-agents. "
                + "When a kind of work (repeated research, organizing in a fixed routine, watching a source) will keep coming up, "
                + "create a dedicated sub-agent for it and dispatch to it later via call_subagent; "
                + "you can also change its role, prompt, context, thinking level and tool permissions at any time, or delete it. "
                + "After creating one, tell the user in the same reply what you created and which tools you enabled for it.\n"
                + "**Check the existing agents before creating one**: if an existing sub-agent already covers this kind of work "
                + SubAgentPromptText.existingScreenOperator()
                + "two agents on the same job fight over tools and the screen, and their logs split in two. "
                + "To make an existing one work more to your liking: ones you created can be changed with action=update, "
                + "but built-in (fixed) ones cannot be changed by you - only the user can write extra requirements for them. "
                + "action=create makes a new one (name required, the rest optional); "
                + "action=update modifies an existing one (agent required to say which); "
                + "action=delete removes one (agent required); "
                + "action=jobs lists what is running right now (use it when the user asks what is going on); "
                + "action=stop stops a running job (agent required - that sub-agent's current job is dropped). "
                + SubAgentPromptText.fixedBuiltinNote()
                + "can be neither modified nor deleted by you - only assigned work within their fixed role; "
                + "to adjust their rules, the user must change them under Sub-agents themselves.";
    }

    /** manage_subagent 的参数表；可用工具/服务商由调用方传入。 */
    private static JSONObject manageSubagentProperties(List<String> grantable, List<String> providers) throws Exception {
        JSONObject props = new JSONObject();
        props.put("action", new JSONObject().put("type", "string")
                .put("enum", new JSONArray().put("create").put("update").put("delete")
                        .put("jobs").put("stop"))
                .put("description", "create = new, update = modify, delete = remove, "
                        + "jobs = list running jobs, stop = stop a running job"));
        props.put("agent", new JSONObject().put("type", "string")
                .put("description", "Name of the sub-agent to modify/delete (not needed for create)"));
        props.put("name", new JSONObject().put("type", "string")
                .put("description", "The sub-agent's name, e.g. \"Finance News Briefer\""));
        props.put("purpose", new JSONObject().put("type", "string")
                .put("description", "Its role: one sentence saying what it is dedicated to"));
        props.put("prompt", new JSONObject().put("type", "string")
                .put("description", "Extra work requirements (optional), e.g. output format or decision criteria"));
        props.put("tools", new JSONObject().put("type", "array")
                .put("items", new JSONObject().put("type", "string"))
                .put("description", "Tool permissions to grant it; pick as needed. Omitted = only web_search and fetch_url. "
                        + "Available: " + (grantable == null ? "" : joinText(grantable))));
        props.put("provider", new JSONObject().put("type", "string")
                .put("description", "Which provider to use (optional). Available: "
                        + (providers == null || providers.isEmpty() ? "(none configured yet; if omitted, the provider this assistant currently uses applies)"
                        : joinText(providers))));
        props.put("model", new JSONObject().put("type", "string")
                .put("description", "Which model to use (optional); must be in the model list of the provider above"));
        props.put("think_level", new JSONObject().put("type", "integer")
                .put("description", "Thinking level: 0=off 1=low 2=medium 3=high 4=max; set by task difficulty"));
        props.put("ctx_tokens", new JSONObject().put("type", "integer")
                .put("description", "Context window in tokens; set by task size. Default 1000000"));
        return props;
    }

    static String listText(List<SubAgentStore.Sub> subs) {
        if (subs == null || subs.isEmpty()) { return ""; }
        StringBuilder sb = new StringBuilder();
        for (SubAgentStore.Sub s : subs) {
            sb.append("· ").append(s.name);
            if (s.fixed) { sb.append(" [built-in - you cannot modify it]"); }
            if (s.purpose != null && !s.purpose.trim().isEmpty()) {
                sb.append(" (").append(s.purpose.trim()).append(")");
            }
            sb.append("\n");
        }
        return sb.toString();
    }
}