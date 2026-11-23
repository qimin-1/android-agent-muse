package com.linyuan.app.tools;

import com.linyuan.app.ai.AiWebSearchText;

import org.json.JSONArray;
import org.json.JSONObject;

/** web_search / fetch_url：模型侧的联网入口，网络实现由宿主注入（AiClient）。 */
public final class WebToolHandler {

    public interface Host {
        JSONArray searchWeb(String query, String freshness) throws Exception;

        String fetchUrl(String url, int offset, int maxChars) throws Exception;

        String nowText();
    }

    public static boolean handles(String name) {
        return "web_search".equals(name) || "fetch_url".equals(name);
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        try {
            if ("web_search".equals(name)) {
                String query = args.optString("query", "").trim();
                if (query.isEmpty()) return err(WebToolText.queryRequired());

                String freshness = args.optString("freshness", "").trim();
                JSONArray results = host.searchWeb(query, freshness);
                JSONArray out = new JSONArray();
                for (int i = 0; i < results.length(); i++) {
                    JSONObject r = results.optJSONObject(i);
                    if (r == null) continue;
                    String snippet = trimSnippet(r.optString("snippet", ""), 8000);
                    String date = r.optString("date", "").trim();
                    out.put(new JSONObject().put("title", r.optString("title", "")).put("url", r.optString("url", ""))
                            .put("snippet", snippet)
                            .put("date", date.isEmpty() ? WebToolText.unknownDate() : date));
                }

                return new JSONObject().put("results", out)
                        .put("now", host.nowText())
                        .put("note", "date 是该网页的发布时间，「未知」表示搜索源没提供。"
                                + "判断时效请与 now 对比；会过期的信息只用最近的，不过期的旧资料照样可用。").toString();
            }
            if ("fetch_url".equals(name)) {
                String url = args.optString("url", "").trim();
                if (url.isEmpty()) return err(WebToolText.urlRequired());

                int offset = args.optInt("offset", 0);
                int maxChars = args.optInt("maxChars", 0);
                String text = host.fetchUrl(url, offset, maxChars);
                return new JSONObject().put("url", url).put("text", text).toString();
            }
            return err(WebToolText.unknownTool());
        } catch (Exception e) {
            return err(e.getMessage() == null ? AiWebSearchText.searchFailed() : e.getMessage());
        }
    }

    static String trimSnippet(String snippet, int max) {
        if (snippet.length() > max) return snippet.substring(0, max) + "…";
        return snippet;
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}
