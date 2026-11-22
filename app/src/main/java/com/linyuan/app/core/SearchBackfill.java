package com.linyuan.app.core;

import org.json.JSONArray;
import org.json.JSONObject;

/**
 * Builds the optional "historical conversation recall" block that is appended
 * after an assistant reply.
 *
 * <p>This used to live inside {@code MainActivity}.  It is pure string/JSON
 * logic: given the reply and the last search-session snapshot, decide whether
 * the reply refers to an older conversation and, if so, render at most three
 * matching snippets.  Keeping it here makes the rule testable on the JVM and
 * keeps the Activity focused on UI/orchestration.
 */
public final class SearchBackfill {

    private SearchBackfill() {
    }

    /**
     * @param reply                     assistant reply text, may be null/empty
     * @param lastSearchSessionResults  JSON snapshot with a {@code results} array
     * @return the block to store/display, or {@code null} when nothing matches
     */
    public static String build(String reply, String lastSearchSessionResults) {
        if (reply == null || reply.isEmpty() || lastSearchSessionResults == null) {
            return null;
        }
        try {
            JSONArray results = new JSONObject(lastSearchSessionResults)
                    .optJSONArray("results");
            if (results == null || results.length() == 0) {
                return null;
            }
            if (!refersToPast(reply) && !hasContentHit(results, reply)) {
                return null;
            }
            return render(results);
        } catch (Exception e) {
            return null;
        }
    }

    private static boolean refersToPast(String reply) {
        return reply.contains("记得") || reply.contains("之前")
                || reply.contains("上次") || reply.contains("以前")
                || reply.contains("我们聊过") || reply.contains("你提到过")
                || reply.contains("你说过");
    }

    private static boolean hasContentHit(JSONArray results, String reply) {
        for (int i = 0; i < results.length(); i++) {
            JSONObject r = results.optJSONObject(i);
            if (r == null) {
                continue;
            }
            String text = r.optString("text", "").trim();
            if (text.length() < 4) {
                continue;
            }
            String probe = text.length() > 12 ? text.substring(0, 12) : text;
            if (reply.contains(probe)) {
                return true;
            }
            String[] words = probe.split("[，。！？、\\s:：]");
            for (String w : words) {
                if (w.length() >= 2 && reply.contains(w)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static String render(JSONArray results) {
        StringBuilder sb = new StringBuilder();
        sb.append("📎 历史对话回忆\n");
        sb.append("用户提到了相关旧话题，AI 从历史对话中检索到以下内容：\n");
        int shown = 0;
        for (int i = 0; i < results.length() && shown < 3; i++) {
            JSONObject r = results.optJSONObject(i);
            if (r == null) {
                continue;
            }
            String text = r.optString("text", "").trim();
            if (text.isEmpty() || text.startsWith("📎")) {
                continue;
            }
            sb.append("- ").append(text).append("\n");
            shown++;
        }
        return shown == 0 ? null : sb.toString().trim();
    }
}