package com.linyuan.app.assistant;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.SubAgentStore;
import com.linyuan.app.tools.SubAgentToolCatalog;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

import static com.linyuan.app.assistant.SubAgentRunner.DEFAULT_CTX_TOKENS;
import static com.linyuan.app.assistant.SubAgentRunner.brief;

/**
 * 子 Agent 一轮里给模型的工具集合：执行代理 + 结果摘要，以及这一轮的系统提示词
 * （L-010 从 SubAgentRunner 的嵌套类与私有方法外提，类型名保持不变）。
 */
final class AgentToolHandler implements AiClient.ToolHandler {
    private final SubAgentHost act;
    private final StringBuilder digest = new StringBuilder();
    private final List<String> searched = new ArrayList<>();
    private int failed = 0;
    int digestCap = DEFAULT_CTX_TOKENS * 2;

    AgentToolHandler(SubAgentHost act) { this.act = act; }

    @Override
    public String handle(String name, JSONObject args) throws Exception {
        String result = act.handleAllToolForAssistant(name, args);
        collect(name, args, result);
        return result;
    }

    int failedCount() {
        return failed;
    }

    List<String> searchDigests() {
        return searched;
    }

    String digest() {
        String s = digest.toString().trim();
        if (s.length() > digestCap) s = s.substring(0, digestCap) + "…(more follows, truncated)";
        return s;
    }

    private void collect(String name, JSONObject args, String result) {
        if (result == null || result.isEmpty()) return;

        String argText = firstArgBrief(args);
        boolean ok = recordCall(name, result, argText);
        if (!ok) return;
        appendDigest(name, args, result);
    }

    /** 取第一个非空参数值，截到 40 字（用于摘要行）。 */
    private String firstArgBrief(JSONObject args) {
        String argText = "";
        if (args != null) {
            java.util.Iterator<String> it = args.keys();
            while (it.hasNext()) {
                String k = it.next();
                String v = args.optString(k, "");
                if (v != null && !v.trim().isEmpty()) {
                    argText = brief(v, 40);
                    break;
                }
            }
        }
        return argText;
    }

    /** 记一条工具调用：失败计数 + 摘要行；返回是否成功。 */
    private boolean recordCall(String name, String result, String argText) {
        boolean ok = !result.contains("\"success\":false");
        if (!ok) failed++;
        searched.add((ok ? "" : SubAgentRunText.failedToolPrefix()) + SubAgentToolCatalog.toolLabel(name)
                + (argText.isEmpty() ? "" : "（" + argText + "）"));
        return ok;
    }

    /** 按工具类型把结果截断写进 digest（搜索/抓网页/读浏览器/其它）。 */
    private void appendDigest(String name, JSONObject args, String result) {
        try {
            if ("web_search".equals(name)) {
                JSONObject o = new JSONObject(result);
                JSONArray arr = o.optJSONArray("results");
                if (arr == null) return;
                String q = args == null ? "" : args.optString("query", "");
                digest.append("[Search: ").append(q).append("]\n");
                for (int i = 0; i < arr.length(); i++) {
                    JSONObject r = arr.optJSONObject(i);
                    if (r == null) continue;
                    digest.append("- ").append(r.optString("title", "")).append("\n");
                    digest.append("  ").append(r.optString("date", "")).append(" ")
                            .append(r.optString("url", "")).append("\n");
                    String sn = r.optString("snippet", "");
                    if (!sn.isEmpty()) {
                        if (sn.length() > 600) sn = sn.substring(0, 600) + "…";
                        digest.append("  ").append(sn).append("\n");
                    }
                }
                digest.append("\n");
            } else if ("fetch_url".equals(name)) {
                JSONObject o = new JSONObject(result);
                String txt = o.optString("text", "");
                if (txt.isEmpty()) return;
                String u = o.optString("url", "");
                if (u.isEmpty() && args != null) u = args.optString("url", "");
                if (txt.length() > 3000) txt = txt.substring(0, 3000) + "…";
                digest.append("[Fetched: ").append(u).append("]\n").append(txt).append("\n\n");
            } else if ("browser_read".equals(name)) {
                JSONObject o = new JSONObject(result);
                String txt = o.optString("text", "");
                if (txt.isEmpty()) txt = o.optString("content", "");
                if (txt.isEmpty()) return;
                if (txt.length() > 3000) txt = txt.substring(0, 3000) + "…";
                digest.append("[Page content]\n").append(txt).append("\n\n");
            } else {
                String body = result;
                String msg = "";
                try {
                    JSONObject o = new JSONObject(result);
                    msg = o.optString("message", "");
                    if (msg.isEmpty()) msg = o.optString("text", "");
                    if (msg.isEmpty()) body = o.toString();
                    else body = msg;
                } catch (Exception ignored) { }
                if (body.length() > 1500) body = body.substring(0, 1500) + "…";
                digest.append("[").append(SubAgentToolCatalog.toolLabel(name)).append("]\n")
                        .append(body).append("\n\n");
            }
        } catch (Exception ignored) { }
    }
static String buildSystemPrompt(SubAgentStore.Sub sub, List<String> granted) {
    StringBuilder sb = new StringBuilder();
    sb.append("You are \"").append(sub.name).append("\", a dedicated sub-agent. "
            + "You handle only the category of tasks described below; when done, hand the result back to the assistant that dispatched you.\n\n");
    if (sub.purpose != null && !sub.purpose.trim().isEmpty()) {
        sb.append("[Your role]\n").append(sub.purpose.trim()).append("\n\n");
    }
    String work = sub.effectivePrompt();
    if (!work.isEmpty()) {
        sb.append("[Work requirements]\n").append(work).append("\n\n");
    }
    sb.append("[How to report back]\n");
    sb.append("Your final result must be a report in these four parts, keep the labels:\n");
    sb.append(SubAgentPromptText.reportLine1());
    sb.append(SubAgentPromptText.reportLine2());
    sb.append(SubAgentPromptText.reportLine3());
    sb.append(SubAgentPromptText.reportLine4());
    sb.append("Never hand back your own process narration (\"I'll start by ...\", \"Let me ...\") as the result - \n");
    sb.append("narration is not a report; the assistant that dispatched you cannot tell what you actually achieved.\n");
    sb.append("[Output requirements]\n");
    sb.append("Deliver the task result itself: no pleasantries, no restating the task, no questions back to the caller.\n");
    sb.append("You **must end with a conclusion**: what you hand back must contain the result you wrote, "
            + "not just a list of what you looked up.\n");
    sb.append("For time-sensitive content, rely on the data you actually retrieved; never make things up from memory.\n");
    sb.append("If background the task needs is neither spelled out in the task nor findable by you, state plainly in the result what is missing - do not guess or fabricate.\n");
    if (granted == null || granted.isEmpty()) {
        sb.append("You have no tools; answer from your own knowledge only.\n");
    }
    return sb.toString();
}
}
