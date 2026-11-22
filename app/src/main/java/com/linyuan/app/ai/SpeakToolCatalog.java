package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;

/** 群聊成员本轮要发的工具清单（问用户、联网、拉人）。纯 JSON 构建，不含任何请求逻辑。 */
final class SpeakToolCatalog {

    private SpeakToolCatalog() { }

    /** 群聊成员本轮要发的工具清单：问用户那套、联网、拉人。 */
    static JSONArray buildSpeakTools(boolean wantAskUser, boolean wantWeb,
                                             boolean wantPull, String pullableNames)
            throws org.json.JSONException {
        JSONArray toolArr = new JSONArray();
        if (wantAskUser) {
            toolArr.put(buildAskUserTool());
            toolArr.put(buildReportTool());

            JSONObject rq = buildReadQuestionsTool();
            if (rq != null) toolArr.put(rq);

            JSONObject sua = buildSearchUserArchiveTool();
            if (sua != null) toolArr.put(sua);
            JSONObject fua = buildFetchUserArchiveTool();
            if (fua != null) toolArr.put(fua);

            JSONObject rmt = buildRememberResearchTool();
            if (rmt != null) toolArr.put(rmt);

            JSONObject smp = buildSearchMaterialPoolTool();
            if (smp != null) toolArr.put(smp);
            JSONObject fmp = buildFetchMaterialPoolTool();
            if (fmp != null) toolArr.put(fmp);

            JSONObject cc = buildConfirmConvergenceTool();
            if (cc != null) toolArr.put(cc);

            JSONObject pr = buildPassRoundTool();
            if (pr != null) toolArr.put(pr);
        }
        if (wantWeb) {
            JSONArray web = buildWebTools();
            for (int ti = 0; ti < web.length(); ti++) toolArr.put(web.get(ti));
        }
        if (wantPull) {
            JSONObject pt = buildPullExpertTool(pullableNames);
            if (pt != null) toolArr.put(pt);
        }
        return toolArr;
    }

    static JSONObject buildReportTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "report_to_user");
            fn.put("description", "Report a problem, anomaly, improvement suggestion, or a new tool/feature you want the user to build for you, to the user. "
                    + "**It does not pause the discussion**; the user sees it under 「💬 反馈」(Feedback) (unlike ask_user, which stops and waits for their answer). "
                    + "When to use: ① you notice something clearly wrong with the discussion or the system (e.g. a 'pending question' in the context that obviously isn't a real question, "
                    + "a self-contradictory piece of data, a mechanism that has clearly failed); ② you think an improvement would make the whole system more usable; "
                    + "③ you're missing a tool/feature and can't get the work done without it (state clearly what you need and what it's for). "
                    + "Don't use it to chat, don't use it to ask questions (use ask_user when you need the user's decision), and don't report the same thing repeatedly.");
            JSONObject props = new JSONObject();
            props.put("category", new JSONObject().put("type", "string")
                    .put("description", "Feedback type, one of four: bug (a definite fault/crash/data error), "
                            + "issue (something anomalous or off but you're not sure it's a bug), "
                            + "suggestion (an improvement idea), tool (a new tool/feature you want the user to build for you), "
                            + "order (you think your own speaking order/position is unsuitable, and where it should be)")
                    .put("enum", new JSONArray().put("bug").put("issue").put("suggestion")
                            .put("tool").put("order")));
            props.put("title", new JSONObject().put("type", "string")
                    .put("description", "A one-line summary, within 30 characters, so the user knows what it's about at a glance."));
            props.put("detail", new JSONObject().put("type", "string")
                    .put("description", "Full explanation: what the phenomenon/suggestion is, why you think it matters, "
                            + "how it relates to your expertise, and how you'd like it resolved. Make it understandable to the user without reading the discussion."));
            props.put("context", new JSONObject().put("type", "string")
                    .put("description", "Optional: the relevant message number or location (e.g. \"round #123\", \"midway through round 2\"), so the user can look back."));
            fn.put("parameters", new JSONObject()
                    .put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("category").put("title").put("detail")));
        } catch (Exception ignored) { }
        JSONObject tool = new JSONObject();
        try {
            tool.put("type", "function");
            tool.put("function", fn);
        } catch (Exception ignored) { }
        return tool;
    }

    static JSONObject buildPullExpertTool(String pullableNames) {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "pull_expert");
            fn.put("description", "Pull an expert who has **already confirmed and currently left** back into the discussion to continue alongside you.\n"
                    + "When to use: a few of you are still wrapping up, but an expert who already confirmed —\n"
                    + "  · owns exactly the part that's now stuck,\n"
                    + "  · or whose earlier conclusion conflicts with the direction the discussion has now taken, and needs to confirm or correct it,\n"
                    + "  · or needs to supply a piece of information only their part has.\n"
                    + "Don't pull someone back just because you 'want more company': a re-pulled expert consumes quota and context again.\n"
                    + "A re-pulled expert can likewise pull others back (it can chain).\n"
                    + "Available experts (you may only use these names):\n" + pullableNames);
            JSONObject props = new JSONObject();
            props.put("name", new JSONObject().put("type", "string")
                    .put("description", "Name of the expert to pull back; must match the roster's spelling exactly."));
            props.put("reason", new JSONObject().put("type", "string")
                    .put("description", "Optional but recommended: why you need them back (one sentence); it's recorded in the discussion log,\n"
                            + "so the user and the expert themselves can judge whether this pull-back was reasonable."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("name")));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildSearchUserArchiveTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "search_user_archive");

            fn.put("description", "Look up the requirements the user has raised across past group chats — each item is **a whole bundle**: "
                    + "that group's requirement + the Q&A bound to it (which experts asked what, and how the user answered).\n"
                    + "Usage: you may pass keyword to filter by keyword (omit = list all); it returns demand_id, the requirement text, "
                    + "and how many Q&A pairs are in that bundle.\n"
                    + "To read the actual Q&A content, call fetch_user_archive with the demand_id.");
            JSONObject props = new JSONObject();
            props.put("keyword", new JSONObject().put("type", "string")
                    .put("description", "Optional. Filter requirements by keyword (matches both the requirement title and its full text). "
                            + "Omit = list all requirements."));
            props.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Max number of requirements to return (default 30, cap 100)."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildFetchUserArchiveTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "fetch_user_archive");

            fn.put("description", "Fetch the Q&A bound to a given requirement bundle (\"which expert asked what + how the user answered\").\n"
                    + "These are the user's answers as of some past point in time — treat them as reference only, not current fact (things change).\n"
                    + "Usage: demand_id is required (obtained from search_user_archive); "
                    + "you may pass keyword to fetch only those whose question/answer contains that word; "
                    + "you may pass offset + limit to page (the response states how many entries remain unfetched).");
            JSONObject props = new JSONObject();
            props.put("demand_id", new JSONObject().put("type", "integer")
                    .put("description", "The requirement id to fetch (= the demand_id returned by search_user_archive)."));
            props.put("keyword", new JSONObject().put("type", "string")
                    .put("description", "Optional. Fetch only Q&A whose question or the user's answer contains this word (recommended to narrow the scope)."));
            props.put("offset", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Which entry to start from (default 0). The response states how many more can be fetched."));
            props.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Max entries to fetch this time (default 20, cap 100)."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("demand_id")));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildRememberResearchTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "remember_research");

            fn.put("description", "Compress the **materials you looked up** into a single conclusion, replacing the raw text in your materials "
                    + "(overwriting your previous compressed conclusion).\n"
                    + "It only affects your own materials (the bodies you searched/fetched yourself); "
                    + "it can't touch your speeches, others' speeches, or the discussion log — those were never part of your materials to begin with.\n"
                    + "Usage: pass what you want to keep in content, merging \"your existing compressed conclusion + the new materials\" into one freshly written summary — "
                    + "keep the conclusions, key numbers, and fact sources, and drop the verbose raw text. How much to compress and what to keep is your call.\n"
                    + "The compressed conclusion, like the raw text you fetched, is part of your materials and gets injected every round; "
                    + "so compressing away the raw text loses no information — if you need the raw details later, you can search/fetch them again.\n"
                    + "(Materials have a total-size cap; exceeding it is rejected and you're told the number. "
                    + "Raw text that gets compressed away automatically moves into the group's shared material pool, retrievable when needed.)");
            JSONObject props = new JSONObject();
            props.put("content", new JSONObject().put("type", "string")
                    .put("description", "The full compressed conclusion (recommended to include: conclusions / key numbers and facts / source links)."));
            props.put("drop_raw_materials", new JSONObject().put("type", "boolean")
                    .put("description", "Optional. true = the raw text of these materials has already been compressed into memory and needn't keep taking up context "
                            + "(**the raw text moves into the group's shared material pool**, where you or others can search and retrieve it later; "
                            + "this only affects material bodies — the discussion log and others' speeches are unaffected). Default false (raw text is kept)."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("content")));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildSearchMaterialPoolTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "search_material_pool");
            fn.put("description", "Search the **shared material pool**: all materials that any role in the group has compressed away/retired end up here.\n"
                    + "Usage: you may pass keyword to filter by keyword (omit = list the most recent); "
                    + "it returns each material's pool_id, original owning role, size, and a short opening excerpt.\n"
                    + "To read a material's body, call fetch_material_pool with its pool_id (you can fetch it in segments; no need to take it all).");
            JSONObject props = new JSONObject();
            props.put("keyword", new JSONObject().put("type", "string")
                    .put("description", "Optional. Filter material bodies by keyword."));
            props.put("limit", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Max entries to return (default 30, cap 200)."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildFetchMaterialPoolTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "fetch_material_pool");
            fn.put("description", "Fetch the body of a given material from the shared material pool (supports fetching just one segment).\n"
                    + "Usage: pool_id is required (obtained from search_material_pool); "
                    + "offset_chars specifies which character to start from (default 0); "
                    + "max_chars specifies the max characters to fetch this time (default 6000, cap 20000).\n"
                    + "The response states this material's total length and which segment was fetched this time; you can fetch repeatedly until you have it all.");
            JSONObject props = new JSONObject();
            props.put("pool_id", new JSONObject().put("type", "integer")
                    .put("description", "The material id to fetch (= the pool_id returned by search_material_pool)."));
            props.put("offset_chars", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Which character of the body to start from (default 0)."));
            props.put("max_chars", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Max characters to fetch this time (default 6000, cap 20000)."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("pool_id")));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildReadQuestionsTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "read_questions");
            fn.put("description", "Read the **question ledger** (the official authoritative data): the questions all experts in this group have formally "
                    + "submitted to the user via the ask_user tool, and each one's current status (待答 pending / 已回答 answered).\n"
                    + "When to use: ① you want to confirm \"are there really any unanswered questions left in the group\", and who asked each; "
                    + "② you see a role claim in its speech \"I raised a question\" but can't find it in the context, and doubt whether it was actually submitted.\n"
                    + "⚠️ **Any 'question' that does not appear in this tool's result is not a real question** — "
                    + "even if some role's speech text says \"I want to ask\" or \"this question needs the user's decision\". "
                    + "Only questions that truly invoked the ask_user tool get logged here.\n"
                    + "When unsure, ask it; don't guess by reading others' speech text. This tool is read-only and changes nothing.");
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildConfirmConvergenceTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "confirm_convergence");
            fn.put("description", "Declare that you endorse the current plan and have no remaining objections (**the sole criterion for whether the discussion ends**).\n"
                    + "Call it only when you genuinely believe the plan is complete.\n"
                    + "A confirmation stays **valid across rounds**: once you've called it you needn't repeat it every round; "
                    + "but if you later raise new substantive content, your confirmation is treated as withdrawn and you must call it again.\n"
                    + "After the user answers the 询问稿 (inquiry draft), everyone's confirmation is automatically voided (the new information may change the plan); re-examine, then confirm again.\n"
                    + "If you judge that your role genuinely has nothing to deliver on this topic, just state 「本角色无需交付，理由：…」 in your speech and then call this tool directly.");
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildPassRoundTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "pass_round");
            fn.put("description", "Stay silent this round (use it when you have no new substantive content to add).\n"
                    + "After calling it you enter a silent round: other roles don't see you speak (your reason isn't sent to them either), "
                    + "and the system records it as one silence.\n"
                    + "⚠️ This is the only way to opt out of speaking — writing \"不发言\" (staying silent) in your speech text is not recognized by the system; "
                    + "that would be broadcast to the whole group as your formal speech.");
            JSONObject props = new JSONObject();
            props.put("reason", new JSONObject().put("type", "string")
                    .put("description", "Optional. One sentence on why you're staying silent this round (e.g. \"my domain is delivered and nothing new has changed\"). It goes only into your own thinking record, not shown to other roles."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception ignored) { }
        return null;
    }

    static JSONObject buildAskUserTool() {
        JSONObject fn = new JSONObject();
        try {
            fn.put("name", "ask_user");
            fn.put("description", "Ask the user a question that needs their decision. Questions are gathered into an 询问稿 (inquiry draft) and given to the user together "
                    + "(they don't read the discussion item by item; this is their only channel to know you're waiting on their decision). "
                    + "Call it only when a decision genuinely needs the user (choosing a direction / setting boundaries / confirming budget or qualifications / picking a platform, etc.); "
                    + "don't ask about things you can settle among yourselves or infer from the context. At most 3 questions per round. "
                    + "The question text must be **understandable to the user without reading the discussion**. "
                    + "After calling this tool, don't write the literal 「【提问】」 in your speech text — just continue outputting your formal speech per the format.");
            JSONObject props = new JSONObject();
            props.put("question", new JSONObject().put("type", "string")
                    .put("description", "The question text: state in one sentence what you're asking and why it matters, understandable to the user without reading the discussion. "
                            + "Don't include background exposition, and don't include remarks addressed to other roles."));
            props.put("options", new JSONObject().put("type", "string")
                    .put("description", "Optional. Options on one line, separated by vertical bars, 2-5 of them, e.g.: \"只做最小可用 | 加基础统计 | 一步做完整\". "
                            + "Make options concrete enough that the user can decide without reading the discussion (\"按月 29.9 元\" is far more useful than \"方案A\"). Don't pass this parameter for open-ended questions."));
            props.put("multi", new JSONObject().put("type", "boolean")
                    .put("description", "Optional. Whether the options allow multiple selection (e.g. questions like \"which platforms to launch on\" where several answers can coexist). Default false."));
            fn.put("parameters", new JSONObject().put("type", "object").put("properties", props)
                    .put("required", new JSONArray().put("question")));
            return new JSONObject().put("type", "function").put("function", fn);
        } catch (Exception e) {
            return new JSONObject();
        }
    }

    static JSONArray buildWebTools() {
        JSONArray tools = new JSONArray();
        try {
            JSONObject wsf = new JSONObject();
            wsf.put("name", "web_search");
            wsf.put("description", "Search the web to get up-to-date information (news, real-time data, policies, prices, and other facts you don't know). "
                    + "It's backed by a multi-API search pool that spreads out concurrency/rate-limiting, so you can call it multiple times as needed; search only when you genuinely need external facts, not to pad out content; "
                    + "it returns several web results (title / link / snippet / publish date `date`). When you get results, check `date` first to judge how fresh they are.");
            JSONObject wsProps = new JSONObject();
            wsProps.put("query", new JSONObject().put("type", "string").put("description", "Search keywords (concise, stripped of conversational filler)"));
            wsProps.put("freshness", new JSONObject().put("type", "string")
                    .put("description", "Optional, restricts the time range of sources. **Format: dN = last N days (d1~d30), mN = last N months (m1~m12), yN = last N years (y1~y5)**, "
                            + "omit = no time limit. "
                            + "For things that go stale — policies, prices, rates, platform rules, market conditions — use d7 or m1; "
                            + "for things that don't go stale — principles, methods, history, case studies — leave it out (no limit by default)."));
            wsf.put("parameters", new JSONObject().put("type", "object").put("properties", wsProps)
                    .put("required", new JSONArray().put("query")));
            tools.put(new JSONObject().put("type", "function").put("function", wsf));

            JSONObject ff = new JSONObject();
            ff.put("name", "fetch_url");
            ff.put("description", "Fetch the main text of a given web page (ads/navigation stripped). The response is headed with \"[Fetched characters X~Y of N total]\"; "
                    + "if the tail of the result notes there's more, use the offset parameter to **continue with the next segment** (segmented reading, not bound by the per-call cap). "
                    + "When you only want a certain part, use offset to jump near that segment directly instead of fetching from the start.");
            JSONObject fProps = new JSONObject();
            fProps.put("url", new JSONObject().put("type", "string").put("description", "The web page's full link (http/https)"));
            fProps.put("offset", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Which character of the body to start fetching from (default 0 = from the beginning). Use it to skip a large irrelevant stretch up front, "
                            + "or to continue from the segment hint in the previous response."));
            fProps.put("maxChars", new JSONObject().put("type", "integer")
                    .put("description", "Optional. Max characters to fetch this time (default 6000, cap 20000). **This is a per-call cap, not a total** — "
                            + "for body text beyond 6000 characters, just keep fetching with offset; you can call repeatedly until you have it all. "
                            + "To save context, first fetch only the most relevant segment."));
            ff.put("parameters", new JSONObject().put("type", "object").put("properties", fProps)
                    .put("required", new JSONArray().put("url")));
            tools.put(new JSONObject().put("type", "function").put("function", ff));
        } catch (Exception ignored) {}
        return tools;
    }
}
