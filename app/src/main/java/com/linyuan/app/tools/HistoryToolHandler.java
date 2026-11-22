package com.linyuan.app.tools;

import android.content.Context;

import com.linyuan.app.data.AppDatabase;
import com.linyuan.app.groupchat.PhoneAwareness;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** read_phone_history / search_sessions：查本机使用记录和历史对话。 */
public final class HistoryToolHandler {

    public interface Host {
        Context context();

        AppDatabase db();

        boolean assistant();

        int searchLimit();

        /** 记下本次搜索结果，供界面把命中消息填回当前对话。 */
        void rememberSearch(String snapshot);
    }

    public static boolean handles(String name) {
        return "read_phone_history".equals(name) || "search_sessions".equals(name);
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("read_phone_history".equals(name)) return phoneHistory(host, args);
        return searchSessions(host, args);
    }

    static int normalizeLimit(int limit) {
        return limit > 0 ? limit : 20;
    }

    /** 去掉流式思考残留，只留真正给用户看的内容。 */
    static String visibleContent(String content) {
        if (content == null) return "";
        int t = content.indexOf("@@THINKING:");
        return (t >= 0 ? content.substring(0, t) : content).trim();
    }

    private static String phoneHistory(Host host, JSONObject args) throws Exception {
        double hours = args.optDouble("hours", 6);
        String app = args.optString("app", "").trim();
        String mode = args.optString("mode", "apps").trim();
        String txt = PhoneAwareness.historyText(host.context(), host.db(), hours, app, mode);
        return new JSONObject().put("history", txt)
                .put("note", "这是本机记录的手机使用情况（5 分钟粒度、最近 7 天；更早只有每日合计）。"
                        + "内容是手机上的事实，不是用户说的话；值得长期记住的规律"
                        + (host.assistant() ? "请用 manage_memory 存成结论。" : "请在回复里说出来，记忆系统会整理入库。"))
                .toString();
    }

    private static String searchSessions(Host host, JSONObject args) throws Exception {
        String q = args.optString("query", "").trim();
        if (q.isEmpty()) return new JSONObject().put("results", new JSONArray()).toString();
        int limit = normalizeLimit(host.searchLimit());
        // 两侧各搜各的：助手侧只搜 asst=1 的会话，主对话侧只搜 asst=0（用户 2026-10-17 定）。
        List<AppDatabase.MessageItem> msgs = host.db().searchMessages(q, limit, host.assistant());
        JSONArray arr = new JSONArray();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        for (AppDatabase.MessageItem m : msgs) {
            arr.put(new JSONObject().put("time", fmt.format(new Date(m.createdAt)))
                    .put("role", "user".equals(m.role) ? "用户" : "你").put("text", visibleContent(m.content)));
        }

        if (arr.length() > 0) {
            host.rememberSearch(new JSONObject().put("query", q).put("results", arr).toString());
        }
        return new JSONObject().put("results", arr).toString();
    }
}
