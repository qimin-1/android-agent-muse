package com.linyuan.app.tools;

import com.linyuan.app.core.AppSettings;

import org.json.JSONArray;
import org.json.JSONObject;

/** 联网搜索/取网页的工具 schema（V3-021 从 ToolRegistry 外提，字段与文案不变）。 */
final class WebToolCatalog {

    private WebToolCatalog() { }

    static void addWebTools(JSONArray tools, AppSettings settings) {
        if (settings.webSearchEnabled) {
            try {
                JSONObject wsf = new JSONObject();
                wsf.put("name", "web_search");
                wsf.put("description", "Search the web for up-to-date information (news, real-time data, facts you don't know). Call it when the user's question needs time-sensitive content or goes beyond your knowledge;"
                        + "returns 8 web results (title/link/snippet/publish date). Check the date field first to judge whether a result is still fresh. Combine with fetch_url to pull full page text.");
                JSONObject wsProps = new JSONObject();
                wsProps.put("query", new JSONObject().put("type", "string").put("description", "Search keywords (concise, stripped of conversational filler)"));
                wsProps.put("freshness", new JSONObject().put("type", "string")
                        .put("description", "Optional: restrict the time range of sources. Format: dN=last N days (d1~d30), mN=last N months (m1~m12), yN=last N years (y1~y5); omit = no limit."
                                + "Use d7 or m1 for news, market conditions, latest prices and platform rules;"
                                + "leave it off for timeless topics like principles, methods, history or case studies (default: no limit)."));
                wsf.put("parameters", new JSONObject().put("type", "object").put("properties", wsProps)
                        .put("required", new JSONArray().put("query")));
                tools.put(new JSONObject().put("type", "function").put("function", wsf));

                JSONObject ff = new JSONObject();
                ff.put("name", "fetch_url");
                ff.put("description", "Fetch the body text of a web page (ads/navigation stripped), for digging into the content of a search result. Returns up to 4000 characters of plain text.");
                JSONObject fProps = new JSONObject();
                fProps.put("url", new JSONObject().put("type", "string").put("description", "Full page URL (http/https)"));
                ff.put("parameters", new JSONObject().put("type", "object").put("properties", fProps)
                        .put("required", new JSONArray().put("url")));
                tools.put(new JSONObject().put("type", "function").put("function", ff));
            } catch (Exception ignored) {}
        }
    }
}