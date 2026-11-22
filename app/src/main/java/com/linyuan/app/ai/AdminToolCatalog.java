package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;

/** 群聊「管理员」模型的工具清单。纯 JSON 构建，不含任何请求逻辑。 */
final class AdminToolCatalog {

    private AdminToolCatalog() { }

    static JSONArray build() {
        JSONArray arr = new JSONArray();
        try {
            addListExperts(arr);
            addReadDiscussion(arr);
            addReadPlans(arr);
            addReadUsage(arr);
            addReadFeedback(arr);
            addProposeOrder(arr);
            addProposeMemberConfig(arr);
            addReadRoleLibrary(arr);
            addProposeAddMember(arr);
            addProposeRemoveMember(arr);
            addReadQuestions(arr);
            addReadExpertDetail(arr);
            addReadAnomalies(arr);
            addRetryFailedRole(arr);
            addRequestReenroll(arr);
            JSONArray web = SpeakToolCatalog.buildWebTools();
            for (int i = 0; i < web.length(); i++) arr.put(web.get(i));
            addReadBasicInfo(arr);
            addApplyBasicInfo(arr);
            addReadProgress(arr);
            JSONObject sua = SpeakToolCatalog.buildSearchUserArchiveTool();
            if (sua != null) arr.put(sua);
            JSONObject fua = SpeakToolCatalog.buildFetchUserArchiveTool();
            if (fua != null) arr.put(fua);
        } catch (Exception ignored) { }
        return arr;
    }

    private static void addListExperts(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "list_experts");
        f.put("description", "List every expert (role) in this group: name, role summary, current speaking order, provider, model, "
                + "thinking level, whether they currently participate in the discussion, messages spoken, and tokens used. Call this first to see the current state before reordering anyone or changing models.");
        f.put("parameters", new JSONObject().put("type", "object")
                .put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadDiscussion(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_discussion");
        f.put("description", "Read this group's recent discussion messages (public speech text only — no private thinking, no tool materials). "
                + "The user asked that the admin \"can also see the discussion content in the group chat\"; use it to judge whether the speaking order is sensible and whether experts are complaining about their positions. "
                + "By default it returns full message bodies (a single expert message can run to tens of thousands of characters — trimming to just the opening would make you judge content you cannot see); "
                + "when context cost is a concern, use limit to cap the **number of messages** instead of using maxChars to truncate each one.");
        JSONObject p = new JSONObject();
        p.put("limit", new JSONObject().put("type", "integer")
                .put("description", "How many recent messages to read. Default 60, max 300 (this is the knob for saving context)."));
        p.put("seq", new JSONObject().put("type", "integer")
                .put("description", "Optional. Read only the message numbered #N (cheapest on context)."));
        p.put("full", new JSONObject().put("type", "boolean")
                .put("description", "Optional. Defaults to true (full bodies); pass false to truncate by maxChars."));
        p.put("maxChars", new JSONObject().put("type", "integer")
                .put("description", "Optional. Truncation cap per message body; takes effect only when full=false (omit = no truncation)."));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadPlans(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_plans");
        f.put("description", "Read the implementation plans this group has exported (title + body summary). The user asked that the admin "
                + "\"can also see the content inside my plans\".");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadUsage(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_usage");
        f.put("description", "Read this group's usage statistics: how many tokens each expert has used and how many messages they have sent, aggregated by model, "
                + "plus context occupancy. The user asked that the admin \"can also see all the data in the usage statistics\".");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadFeedback(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_feedback");
        f.put("description", "Read the feedback the group's experts have submitted to you (bugs / anomalies / suggestions / tools they want, including their opinions on the speaking order). "
                + "The user explicitly asked that experts can report ordering issues to you so you can adjust accordingly.");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addProposeOrder(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "propose_order");
        f.put("description", "Submit a **speaking-order change proposal**; it takes effect only after the user taps 「✔ 允许」(Allow) in the UI. "
                + "You only list the order — you don't change any data. Pass expert names in order in `order` (use the exact names from list_experts, "
                + "character for character). List only the experts that need placing; anyone not listed keeps their current position.");
        JSONObject p = new JSONObject();
        p.put("order", new JSONObject().put("type", "string")
                .put("description", "Expert names in speaking order, separated by commas or newlines"));
        p.put("summary", new JSONObject().put("type", "string")
                .put("description", "One sentence explaining why you ordered it this way (shown to the user, within 30 characters)"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p)
                .put("required", new JSONArray().put("order")));
        t.put("function", f);
        arr.put(t);
    }

    private static void addProposeMemberConfig(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "propose_member_config");
        f.put("description", "Submit an **expert configuration change proposal** (provider / model / thinking level / whether they participate in the discussion); "
                + "it takes effect only after the user taps 「✔ 允许」(Allow). One proposal can carry multiple changes for multiple experts.");
        JSONObject p = new JSONObject();
        p.put("changes", new JSONObject().put("type", "string")
                .put("description", "Change list, one per line, format: expertName|field|newValue. "
                        + "Allowed fields: provider (the provider name, see the provider list), "
                        + "model (model name), think (thinking level 0-4: 0=off 1=low 2=medium 3=high 4=highest), "
                        + "active (participates in discussion=1, does not=0). Example:\n"
                        + "需求分析师|model|deepseek-v4-flash-0731\n"
                        + "创意专家|think|4\n"
                        + "法务顾问|active|0"));
        p.put("summary", new JSONObject().put("type", "string")
                .put("description", "One sentence explaining why you're making these changes (shown to the user, within 30 characters)"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p)
                .put("required", new JSONArray().put("changes")));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadRoleLibrary(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_role_library");
        f.put("description", "Read the **role library**. "
                + "**Calling it with no parameters returns the complete list of every role at once** (name + one-line summary; "
                + "about 140 roles, all included, not batched or abridged — and it costs very little context). "
                + "☠️ **Correct workflow: first read the full list with no parameters** → shortlist candidates → "
                + "use name=<role name> to read a candidate's full prompt text → then decide whom to add. "
                + "**Do not start by guessing with keyword**: a missed keyword makes you wrongly conclude \"the library has no such role\" "
                + "when the role may well be sitting in the list — use keyword to narrow down only when the user has explicitly named a category. "
                + "Custom roles already in this group can also be looked up by name (their prompt is returned along with it).");
        JSONObject p = new JSONObject();
        p.put("keyword", new JSONObject().put("type", "string")
                .put("description", "Optional. Use it to narrow down only when the user has explicitly named a direction; "
                        + "**never use it in place of reading the full list first** (a wrong guess silently misses roles)."));
        p.put("name", new JSONObject().put("type", "string")
                .put("description", "Optional: look up one specific role's **full prompt** (built-in library or this group's custom roles alike). "
                        + "After shortlisting from the full list, use this to see what the role actually does."));
        p.put("withPrompt", new JSONObject().put("type", "boolean")
                .put("description", "Optional: whether the list also includes each role's full prompt (default false; it is very long)."));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p));
        t.put("function", f);
        arr.put(t);
    }

    private static void addProposeAddMember(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "propose_add_member");
        f.put("description", "Submit a proposal to **add a role** (takes effect after the user taps 「✔ 允许」(Allow)). "
                + "To add from the role library: fill in name only (the exact name from read_role_library) — "
                + "the avatar, role summary and prompt are taken from the library entry automatically, you don't handle them. "
                + "To add a custom role: fill in all three of name + roleDesc + prompt. "
                + "You can propose one role at a time, or put several into members and propose them together (use your judgment). "
                + "Optional: thinking level, model, provider, whether web access is allowed "
                + "(defaults when omitted: level 2 / follows the main chat model / web access on). "
                + "⚠️ For provider, use the exact name from the global provider table (the provider parameter); never invent an address.");
        JSONObject p = new JSONObject();
        p.put("name", new JSONObject().put("type", "string")
                .put("description", "Role name (the exact name returned by read_role_library)"));
        p.put("roleDesc", new JSONObject().put("type", "string")
                .put("description", "Role summary (required for custom roles; may be omitted when adding from the library)"));
        p.put("prompt", new JSONObject().put("type", "string")
                .put("description", "Full role prompt (required for custom roles; may be omitted when adding from the library)"));
        p.put("members", new JSONObject().put("type", "array")
                .put("description", "Optional: add **multiple** roles at once, one object per item (same fields as the top level). "
                        + "For a single role the top-level name suffices; for several, this saves round trips.")
                .put("items", new JSONObject().put("type", "object")));
        p.put("thinkLevel", new JSONObject().put("type", "integer")
                .put("description", "Optional. Thinking level: 0=off 1=lowest 2=low 3=medium 4=high (default 2)"));
        p.put("model", new JSONObject().put("type", "string")
                .put("description", "Optional. Model name. If omitted, it follows the main chat model"));
        p.put("provider", new JSONObject().put("type", "string")
                .put("description", "Optional. Provider name (use the provider names shown by list_experts). When set, the address and API key come along automatically"));
        p.put("canSearch", new JSONObject().put("type", "boolean")
                .put("description", "Optional. Whether web search is allowed (default true)"));
        p.put("summary", new JSONObject().put("type", "string")
                .put("description", "One sentence explaining why you're adding it (shown to the user)"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p));

        t.put("function", f);
        arr.put(t);
    }

    private static void addProposeRemoveMember(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "propose_remove_member");
        f.put("description", "Submit a proposal to **remove a role** (takes effect after the user taps 「✔ 允许」(Allow)). "
                + "List the roles to remove in names (this group's member names — get the exact names from list_experts); "
                + "several at once are supported (separate with newlines or commas). "
                + "⚠️ **Built-in roles cannot be removed** (the ones that came with the template/default group — the role library itself is fixed) — "
                + "passing a built-in role's name is explicitly rejected, and you'll be told which ones cannot be removed. "
                + "Use this only when the user has said they no longer want someone / want a role dropped; never trim the roster on your own initiative.");
        JSONObject p = new JSONObject();
        p.put("names", new JSONObject().put("type", "string")
                .put("description", "Names of the roles to remove; separate multiple names with newlines or commas"));
        p.put("summary", new JSONObject().put("type", "string")
                .put("description", "One sentence explaining why you're removing them (shown to the user)"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadQuestions(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_questions");
        f.put("description", "Read the **question ledger**: the authoritative list of real questions this group's experts have submitted to the user via ask_user "
                + "(including who asked, the question text, the current status — 待答 (pending) / 已进询问稿 (rolled into the inquiry draft) / 已回答 (answered) — and the user's verbatim answers). "
                + "⚠️ This is the **authoritative data** in the system. When experts claim in their speeches \"I raised N questions\", that is their subjective account "
                + "and often disagrees with one another; **for question counts and answer status, always go by what this tool returns**.");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadExpertDetail(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_expert_detail");
        f.put("description", "Read one expert's **per-message detail**: each message's length (in characters), tokens consumed, "
                + "whether it was a speech or thinking-only, generation time, and whether a generation anomaly is suspected (large stretches of self-repetition in the content). "
                + "Use it to figure out \"why did this expert burn so many tokens — is it malfunctioning?\". "
                + "When name is not passed, it returns a summary for the whole group.");
        JSONObject p = new JSONObject();
        p.put("name", new JSONObject().put("type", "string")
                .put("description", "Expert name (the exact name from list_experts); omit = whole-group summary"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadAnomalies(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_anomalies");
        f.put("description", "Read this group's **anomaly log**: when a given expert hit a generation loop, "
                + "how many times it was rerun, tool-call failures, role-call failures (network/upstream errors), etc. "
                + "Sorted newest first. Use it to investigate \"why is this expert behaving abnormally\" or \"why did this round get stuck\". "
                + "Note: these are **historical traces**, not the current state.");
        JSONObject p = new JSONObject();
        p.put("limit", new JSONObject().put("type", "integer")
                .put("description", "How many recent entries to read. Default 30, max 200"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p));
        t.put("function", f);
        arr.put(t);
    }

    private static void addRetryFailedRole(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "retry_failed_role");
        f.put("description", "**Trigger a retry** — let the expert who just kept failing try once more; the discussion picks back up from them. "
                + "This is a write operation (it actually changes the discussion state), not a proposal. "
                + "☠️ Call this only after you have **investigated first** and judged the failure to be more like a transient blip (rather than a misconfiguration / persistent rate-limiting). "
                + "After calling it you'll receive the result, and then you **must** write the user a message explaining the situation. "
                + "If there is no pending failure to handle, this tool refuses outright (that is normal — don't keep retrying).");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addRequestReenroll(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "request_reenroll");
        f.put("description", "**Let the named experts rejoin the discussion** (write operation). "
                + "When to use: the user sent a **fairly important message** (a new requirement / a change of direction) and wants the experts who had already confirmed "
                + "to **take another look** — revise what needs revising, and if all is well, confirm once more. "
                + "It resets their confirmation status to 未确认 (unconfirmed) and logs a system message explaining why; "
                + "they rejoin once the user next opens 「▶ 讨论」(the Discussion view). "
                + "☠️ **The name list must come from the user's own words** — first hear whom the user wants (or read the discussion to tell who owns the changed parts), "
                + "then call this tool; never decide on your own whom to pull back in for the user. "
                + "☠️ Names must match character for character (use the names returned by list_experts / read_progress).");
        JSONObject p = new JSONObject();
        p.put("names", new JSONObject().put("type", "string")
                .put("description", "Names of the experts to rejoin; separate multiple names with newlines or ideographic commas (must match the member roster exactly)"));
        p.put("reason", new JSONObject().put("type", "string")
                .put("description", "One sentence explaining why they're being brought back (written into a system message in the group for all roles to see, "
                        + "so whoever is pulled back knows why they were triggered — e.g.: the user added a requirement for an operations back-office)"));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p)
                .put("required", new JSONArray().put("names")));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadBasicInfo(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_basic_info");
        f.put("description", "Read the **user basic-info store** and the **user profile store** (read-only).\n"
                + "· basic_info: the user's basic facts (server / domain / ICP filing / business license / qualifications…), "
                + "each with an id and already_injected (whether it has been injected into this group).\n"
                + "· qa_archive: questions the user has already answered **in other groups** (with the asking role and the verbatim answer); "
                + "use it to judge which old Q&As are worth bringing into this group, so experts don't ask them again.\n"
                + "When to use: ① when the user asks you to judge/pick basic info to inject into this group; "
                + "② when you want to see what the user has already answered in other groups while preparing to create a new group or adjust this group's announcement.");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

    private static void addApplyBasicInfo(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "apply_basic_info");
        f.put("description", "Set the selected **basic-info items** as this group's standing announcement (write operation, takes effect immediately; all roles see it from the next round on).\n"
                + "Once injected, these facts appear at the top of every role's context, and roles **won't ask about them again** "
                + "(that's the whole point: to keep even basic questions like \"do you have a business license\" from eating up discussion rounds).\n"
                + "⚠️ **Don't inject everything**: pick only the few items that genuinely steer this group's discussion; items already injected needn't be set again.\n"
                + "After calling it you'll receive the result, and then you **must** write the user a message explaining which items you chose and why.");
        JSONObject p = new JSONObject();
        p.put("ids", new JSONObject().put("type", "string")
                .put("description", "Ids of the basic-info items to inject, separated by commas (e.g. \"1,3,5\"). "
                        + "**Replacement semantics**: the set you pass this time becomes the group's entire final injected set; passing an empty string = clear this group's announcement. "
                        + "Take ids from basic_info returned by read_basic_info."));
        f.put("parameters", new JSONObject().put("type", "object").put("properties", p)
                .put("required", new JSONArray().put("ids")));
        t.put("function", f);
        arr.put(t);
    }

    private static void addReadProgress(JSONArray arr) throws Exception {
        JSONObject t = new JSONObject();
        t.put("type", "function");
        JSONObject f = new JSONObject();
        f.put("name", "read_progress");
        f.put("description", "Read the **authoritative data on this group's convergence-confirmation progress** (read-only). Returns:\n"
                + "· for each participating expert: whether they have confirmed convergence;\n"
                + "· a summary: N of M participants confirmed, plus the names not yet confirmed;\n"
                + "· a stage estimate (探索 exploring / 深化 deepening / 收敛 converging / 定稿 finalizing).\n"
                + "**For any question like \"who's still missing / can we wrap up\", always call this tool first** — "
                + "don't read experts' self-reports from the discussion text (they'll say \"I've delivered\", but that only means they think they did).");
        f.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        t.put("function", f);
        arr.put(t);
    }

}
