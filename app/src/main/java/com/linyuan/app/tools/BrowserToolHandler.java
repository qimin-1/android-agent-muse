package com.linyuan.app.tools;

import com.linyuan.app.ui.BrowserPanel;

import org.json.JSONObject;

import java.net.URLEncoder;

/** 内置浏览器的 8 个工具：打开、搜索、读正文、点文字、列链接、输入、后退、关闭。 */
public final class BrowserToolHandler {

    public interface Host {
        /** 惰性创建并返回内置浏览器面板。 */
        BrowserPanel browserPanel();

        /** 已存在的面板，没有就返回 null（关闭时不能顺手创建一个）。 */
        BrowserPanel existingBrowserPanel();

        /** 面板打开网页后把浏览器小窗同步到界面上。 */
        void onBrowserOpened();
    }

    static final String SEARCH_ENGINE = "https://www.bing.com/search?q=";

    private BrowserToolHandler() { }

    public static boolean handles(String name) {
        return name != null && name.startsWith("browser_");
    }

    public static String handle(Host host, String name, JSONObject args) throws Exception {
        if ("browser_open".equals(name)) return open(host, args);
        if ("browser_search".equals(name)) return search(host, args);
        if ("browser_read".equals(name)) return read(host, args);
        if ("browser_click".equals(name)) return click(host, args);
        if ("browser_links".equals(name)) return links(host, args);
        if ("browser_type".equals(name)) return type(host, args);
        if ("browser_back".equals(name)) return back(host);
        if ("browser_close".equals(name)) return close(host);
        return err(BrowserToolText.unknownTool());
    }

    private static String open(Host host, JSONObject args) {
        String url = args.optString("url", "").trim();
        if (url.isEmpty()) return err(BrowserToolText.urlRequired());
        String r = host.browserPanel().openUrlAndWait(url, 20000);
        host.onBrowserOpened();
        return r;
    }

    private static String search(Host host, JSONObject args) {
        String q = args.optString("query", "").trim();
        if (q.isEmpty()) return err(BrowserToolText.queryRequired());
        String r = host.browserPanel().openUrlAndWait(searchUrl(q), 20000);
        host.onBrowserOpened();
        return r;
    }

    private static String read(Host host, JSONObject args) throws Exception {
        BrowserPanel panel = host.browserPanel();
        if (!panel.hasPage()) return err(BrowserToolText.noPage());
        String text = panel.readText(args.optInt("max_chars", 6000));
        if (text == null) return err(BrowserToolText.readFailed());
        return new JSONObject().put("info", panel.currentInfo())
                .put("text", text)
                .put("loading", panel.isLoading())
                .put("note", panel.isLoading()
                        ? BrowserToolText.readNoteLoading()
                        : BrowserToolText.readNoteDone()).toString();
    }

    private static String click(Host host, JSONObject args) throws Exception {
        BrowserPanel panel = host.browserPanel();
        if (!panel.hasPage()) return err(BrowserToolText.noPage());
        String target = args.optString("text", "").trim();
        if (target.isEmpty()) return err(BrowserToolText.clickTextRequired());
        String r = panel.clickByText(target);
        if (r == null) return err(BrowserToolText.clickFailed());
        return new JSONObject().put("result", r)
                .put("note", BrowserToolText.clickNote()).toString();
    }

    private static String links(Host host, JSONObject args) throws Exception {
        BrowserPanel panel = host.browserPanel();
        if (!panel.hasPage()) return err(BrowserToolText.noPage());
        String links = panel.listLinks(args.optInt("limit", 40));
        if (links == null || links.trim().isEmpty()) {
            return ok(BrowserToolText.noLinks());
        }
        return new JSONObject().put("links", links)
                .put("note", BrowserToolText.linksNote()).toString();
    }

    private static String type(Host host, JSONObject args) throws Exception {
        BrowserPanel panel = host.browserPanel();
        if (!panel.hasPage()) return err(BrowserToolText.noPage());
        String t = args.optString("text", "");
        if (t.isEmpty()) return err(BrowserToolText.textRequired());
        boolean submit = !args.has("submit") || args.optBoolean("submit", true);
        String r = panel.typeInto(t, args.optString("into", ""), submit);
        if (r == null) return err(BrowserToolText.typeFailed());
        return new JSONObject().put("result", r).toString();
    }

    private static String back(Host host) throws Exception {
        BrowserPanel panel = host.browserPanel();
        if (!panel.hasPage()) return err(BrowserToolText.noPageShort());
        if (panel.goBackInPage()) {
            return new JSONObject().put("ok", true)
                    .put("info", panel.currentInfo())
                    .put("note", BrowserToolText.backDone()).toString();
        }
        return ok(BrowserToolText.firstPage());
    }

    private static String close(Host host) {
        BrowserPanel panel = host.existingBrowserPanel();
        if (panel != null) panel.close();
        return ok(BrowserToolText.closed());
    }

    /** 搜索词转成 Bing 地址；编码失败时退回原文。 */
    static String searchUrl(String query) {
        String q = query == null ? "" : query.trim();
        try {
            return SEARCH_ENGINE + URLEncoder.encode(q, "UTF-8");
        } catch (Throwable t) {
            return SEARCH_ENGINE + q;
        }
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}