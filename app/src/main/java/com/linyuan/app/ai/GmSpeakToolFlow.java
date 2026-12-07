package com.linyuan.app.ai;

import org.json.JSONObject;

/** 群聊发言的工具分支：计数、提问/收敛/沉默/反馈与选项清洗（V3-020 从 GmSpeakSupport 外提）。 */
final class GmSpeakToolFlow {

    private GmSpeakToolFlow() { }

    /** 抓取类工具（fetch_url 与用户档案）单独计数，其余工具算「本轮用过别的工具」。 */
    static void countFetchTool(String name, AiClient.SpeakToolState st) {
        if ("fetch_url".equals(name) || "search_user_archive".equals(name)
                || "fetch_user_archive".equals(name)) {
            ++st.fetchToolCount;
            ++st.fetchInThisRound;
        } else {
            st.roundHadOtherTool = true;
        }
    }

    /** ask_user：记一条待用户拍板的问题（汇总进询问稿）。 */
    static String handleAskUser(JSONObject args, AiClient.SpeakToolState st) {
        String qText = stripAsides(AiClient.safeOptString(args, "question"));
        String opts = AiClient.safeOptString(args, "options");
        boolean multi = args.optBoolean("multi", false);
        if (qText.isEmpty()) {
            return GmToolReplies.askEmpty();
        }
        if (st.questions.size() >= 8) {
            return GmToolReplies.askLimit();
        }
        AiClient.GmQuestion gq = new AiClient.GmQuestion(qText);
        if (!opts.isEmpty()) {
            applyOptions(gq, multi, opts);
        }
        st.questions.add(gq);
        return GmToolReplies.askRecorded();
    }

    /** confirm_convergence：走群工具通道确认收敛。 */
    static String handleConfirmConvergence(String name, JSONObject args, AiClient.SpeakToolState st,
                                           AiClient.ToolHandler handler) {
        String rr;
        try {
            rr = (handler == null) ? AiClient.toolErrorJson(GmToolReplies.confirmUnsupported())
                    : handler.handle(name, args);
        } catch (Exception e) {
            rr = AiClient.toolErrorJson(e.getMessage());
        }
        if (rr == null || rr.trim().isEmpty()) {
            rr = AiClient.toolErrorJson(GmToolReplies.confirmNoResult());
        }
        boolean okConf = false;
        try {
            okConf = new JSONObject(rr).optBoolean("success", false);
        } catch (Exception ignored) {
            /* 回执不是 JSON 时按未确认处理 */
        }
        if (okConf) {
            st.confirmed = true;
        }
        return rr;
    }

    /** pass_round：这一轮我沉默。 */
    static String handlePassRound(JSONObject args, AiClient.SpeakToolState st) {
        st.passedRound = true;
        String prReason = stripAsides(AiClient.safeOptString(args, "reason")).trim();
        if (!prReason.isEmpty()) {
            st.passReason = prReason;
        }
        return GmToolReplies.passRecorded();
    }

    /** report_to_user：给用户提一条反馈（不打断讨论）。 */
    static String handleReportToUser(JSONObject args, AiClient.SpeakToolState st) {
        String cat = GmToolRules.feedbackCategory(AiClient.safeOptString(args, "category"));
        String title = stripAsides(AiClient.safeOptString(args, "title")).trim();
        String detail = stripAsides(AiClient.safeOptString(args, "detail")).trim();
        String ctxTag = AiClient.safeOptString(args, "context").trim();
        if (title.isEmpty() && detail.isEmpty()) {
            return GmToolReplies.reportEmpty();
        }
        if (st.feedback.size() >= 5) {
            return GmToolReplies.reportLimit();
        }
        if (title.isEmpty()) {
            title = detail.length() > 30 ? detail.substring(0, 30) + "…" : detail;
        }
        st.feedback.add(new AiClient.GmFeedbackItem(cat, title, detail, ctxTag));
        return GmToolReplies.reportRecorded();
    }

    static boolean nameInList(String list, String name) {
        if (list == null || list.isEmpty() || name == null || name.isEmpty()) {
            return false;
        }
        for (String ln : list.split("\n")) {
            if (ln.trim().equals(name)) {
                return true;
            }
        }
        return false;
    }

    static void applyOptions(AiClient.GmQuestion g, boolean multi, String raw) {
        if (g == null || raw == null) {
            return;
        }
        String body = raw.trim();
        if (body.isEmpty()) {
            return;
        }

        String[] parts = body.contains("|") ? body.split("\\|")
                : (body.split("[A-Za-z]\\s*[\\u3001\\.]").length >= 3
                        ? body.split("(?=[A-Za-z]\\s*[\\u3001\\.])")
                        : body.split("[\\uff0c,\\uff1b;]"));
        for (String part : parts) {
            String s = part == null ? "" : part.trim();

            s = s.replaceFirst("^[A-Za-z0-9]\\s*[\\u3001.\\u3002\\)\\uff09]\\s*", "").trim();
            s = s.replaceAll("[\\uff0c,\\uff1b;]+$", "").trim();
            if (!s.isEmpty() && !g.options.contains(s)) {
                g.options.add(s);
            }
        }
        g.multi = multi;
        if (g.options.size() < 2) {
            g.options.clear();
            g.multi = false;
        }
    }

    static String stripAsides(String text) {
        if (text == null) {
            return "";
        }
        String t = text;

        t = t.replaceAll("[（(][^）)\\n]*(?:其他人|其他角色|别让用户|别轮着打扰|一次问清|一并提出|攒一波)[^）)\\n]*[）)]", "");

        t = t.replaceAll("(?m)^\\s*[^\\n？?]*(?:其他人如有疑问|其他角色如还有疑问|别轮着打扰用户)[^\\n]*$", "");

        t = t.replace("**", "");
        return t.trim();
    }
}