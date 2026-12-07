package com.linyuan.app.assistant;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.tools.SubAgentToolCatalog;
import com.linyuan.app.ui.SubAgentLog;

import org.json.JSONObject;

import java.util.List;

/** 子智能体运行的小工具：上下文/日志节点/文案兜底/失败判定（V3-021 从 SubAgentRunner 外提）。 */
final class SubAgentBits {

    private SubAgentBits() { }

    static int ctxOf(SubAgentStore.Sub sub) {
        return sub != null && sub.ctxTokens > 0 ? sub.ctxTokens : SubAgentRunner.DEFAULT_CTX_TOKENS;
    }

    static int maxIters(android.content.Context c) {
        int v = c.getSharedPreferences("voice_companion", android.content.Context.MODE_PRIVATE)
                .getInt("maxToolIterations", 500);
        if (v <= 0) { v = 500; }
        return v;
    }

    static boolean usesScreenTools(SubAgentStore.Sub sub) {
        if (sub == null) { return false; }
        return SubAgentToolCatalog.usesScreenTools(sub.toolList());
    }

    static String jobsText() {
        List<SubAgentRunner.Job> list = SubAgentRunner.jobs();
        if (list.isEmpty()) { return SubAgentJobText.jobsNone(); }
        StringBuilder sb = new StringBuilder(SubAgentJobText.jobsHeader());
        for (SubAgentRunner.Job j : list) {
            long sec = (System.currentTimeMillis() - j.startedAt) / 1000;
            sb.append(SubAgentJobText.jobHead(j.sub == null ? "?" : j.sub.name, j.id));
            if (j.dueAt > 0) {
                long leftMin = Math.max(0, (j.dueAt - System.currentTimeMillis() + 59_999L) / 60_000L);
                sb.append(SubAgentJobText.jobDue(leftMin, j.state));
            } else {
                sb.append(SubAgentJobText.jobElapsed(sec, j.state));
            }
            sb.append(SubAgentJobText.jobTaskTail(brief(j.task, 80)));
        }
        return sb.toString();
    }

    static String reportFraming() {
        return "\n[A sub-agent you dispatched has just reported back - the user did NOT just speak to you]\n"
                + "Below is its report. This is your next turn: decide what to do and answer the user in your normal voice\n"
                + "(what came back, what it means for him, whether anything needs a follow-up dispatch).\n"
                + "If it failed or came back incomplete, say so plainly and say what you will do differently - do not dress it up as success.\n"
                + "If there is genuinely nothing worth telling the user, write one short line and stop.\n";
    }

    /** 交回来的是不是"过程碎碎念"（不是汇报）——这种不许标 ok（用户 2026-10-16 定）。 */
    static boolean looksLikeNarration(String out) {
        if (out == null) { return false; }
        String s = out.trim();
        if (s.length() < 80) { return false; }
        String head = s.length() > 240 ? s.substring(0, 240) : s;
        if (head.contains(SubAgentRunText.reportMarkerDo())
                || head.contains(SubAgentRunText.reportMarkerResultFull())
                || head.contains(SubAgentRunText.reportMarkerResultHalf())) {
            return false;
        }
        String[] openers = {"I'll ", "I will ", "Let me ", "Sure, ", "Okay, ", "OK, ", "First, ", "Let's "};
        for (String o : openers) {
            if (head.startsWith(o)) { return true; }
        }
        return false;
    }

    static void finish(SubAgentHost act, SubAgentStore.Sub sub, SubAgentLog.Run log,
                       long startAt, String out, boolean cut) {
        log.costMs = System.currentTimeMillis() - startAt;
        log.nodes = log.steps.size();
        if (cut && log.lesson.isEmpty()) {
            log.lesson = SubAgentRunText.lessonTruncated();
        }
        try {
            SubAgentLog.add(act.context(), sub.id, log);
        } catch (Throwable t) {
            android.util.Log.w("VC_SUBAGENT", SubAgentRunText.writeRunLogFailed(t.getMessage()));
        }
    }

    static void appendToolNodes(SubAgentLog.Run log, AgentToolHandler handler,
                                AiClient.ChatResult r) {
        List<String> hits = handler.searchDigests();
        int failed = handler.failedCount();
        for (String h : hits) {
            boolean bad = h.startsWith(SubAgentRunText.failedToolPrefix());
            log.steps.add(node(bad ? "EXCEPTION" : "ACT", SubAgentRunText.judgeToolChoice(),
                    h, bad ? SubAgentRunText.resultFail() : SubAgentRunText.resultSuccess(),
                    bad ? SubAgentRunText.remarkStepFailed() : ""));
        }
        if (failed > 0) {
            log.steps.add(node("EXCEPTION", SubAgentRunText.judgeSomeStepsFailed(),
                    SubAgentRunText.actionStepsFailed(failed),
                    SubAgentRunText.resultRecordedHonestly(), SubAgentRunText.remarkNotPretend()));
        }
        if (r != null && r.toolLog != null && !r.toolLog.trim().isEmpty()) {
            int n = countLines(r.toolLog);
            if (n > hits.size()) {
                log.steps.add(node("ACT", SubAgentRunText.judgeNeedPageText(),
                        SubAgentRunText.actionMoreToolCalls(n - hits.size()),
                        SubAgentRunText.resultSuccess(), ""));
            }
        }
    }

    static int countLines(String s) {
        if (s == null || s.trim().isEmpty()) { return 0; }
        int n = 0;
        for (String line : s.split("\n")) {
            if (line.trim().startsWith("🔧") || line.contains("🔧 ")) { n++; }
        }
        return n;
    }

    static SubAgentLog.Node node(String type, String judge, String action,
                                 String result, String remark) {
        SubAgentLog.Node n = new SubAgentLog.Node();
        n.type = type;
        n.judge = judge;
        n.action = action;
        n.result = result;
        n.remark = remark;
        return n;
    }

    static String brief(String s, int max) {
        if (s == null) { return ""; }
        String t = s.replace('\n', ' ').trim();
        return t.length() <= max ? t : t.substring(0, max) + "…";
    }

    static String err(String msg) {
        try {
            return new JSONObject().put("success", false).put("error", msg).toString();
        } catch (Exception e) {
            return "{\"success\":false,\"error\":\"" + msg + "\"}";
        }
    }
}