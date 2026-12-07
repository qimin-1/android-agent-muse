package com.linyuan.app.tools;

import org.json.JSONArray;
import org.json.JSONObject;

/** 内置浏览器导航/页面操作的工具 schema（V3-021 从 ToolRegistry 外提，字段与文案不变）。 */
final class BrowserToolCatalog {

    private BrowserToolCatalog() { }

    static void addBrowserNavTools(JSONArray tools) throws Exception {
            JSONObject bOpen = new JSONObject();
            bOpen.put("name", "browser_open");
            bOpen.put("description", "Open a URL in the app's **built-in browser**. The UI automatically switches to the browser page,"
                    + "so the user sees the web content directly. Use it when the user asks to open a website or check out an address."
                    + "The URL may omit https:// (it is added automatically).");
            JSONObject boP = new JSONObject();
            boP.put("url", new JSONObject().put("type", "string").put("description", "The URL to open, e.g. example.com or https://…"));
            bOpen.put("parameters", new JSONObject().put("type", "object").put("properties", boP)
                    .put("required", new JSONArray().put("url")));
            tools.put(new JSONObject().put("type", "function").put("function", bOpen));

            JSONObject bSearch = new JSONObject();
            bSearch.put("name", "browser_search");
            bSearch.put("description", "Search a keyword in the built-in browser (opens a Bing results page; the UI switches to the browser)."
                    + "Use it when the user asks \"帮我搜一下 xxx\" or to look something up in the browser — the difference from web_search:"
                    + "web_search pulls results into your context so you can answer, while browser_search **opens the results for the human to see**."
                    + "The two can be combined: browser_search first so the user sees it, then web_search/fetch_url when you need details.");
            JSONObject bsP = new JSONObject();
            bsP.put("query", new JSONObject().put("type", "string").put("description", "Search keywords"));
            bSearch.put("parameters", new JSONObject().put("type", "object").put("properties", bsP)
                    .put("required", new JSONArray().put("query")));
            tools.put(new JSONObject().put("type", "function").put("function", bSearch));
    }

    static void addBrowserPageTools(JSONArray tools) throws Exception {
        addBrowserReadTool(tools);
        addBrowserClickTool(tools);
        addBrowserLinksTool(tools);
        addBrowserTypeTool(tools);
        addBrowserBackCloseTools(tools);
    }

    /** browser_read：读当前页正文。 */
    private static void addBrowserReadTool(JSONArray tools) throws Exception {
        JSONObject bRead = new JSONObject();
        bRead.put("name", "browser_read");
        bRead.put("description", "Read the body text of the **current page in the built-in browser** (the one the user is looking at)."
                + "Use it when the user asks what this page says or to summarize the current web page."
                + "Read-only on visible text; performs no actions.");
        JSONObject brP = new JSONObject();
        brP.put("max_chars", new JSONObject().put("type", "integer")
                .put("description", "Maximum characters to read; default 6000, max 30000"));
        bRead.put("parameters", new JSONObject().put("type", "object").put("properties", brP));
        tools.put(new JSONObject().put("type", "function").put("function", bRead));
    }

    /** browser_click：按可见文字点击当前页元素。 */
    private static void addBrowserClickTool(JSONArray tools) throws Exception {
        JSONObject bClick = new JSONObject();
        bClick.put("name", "browser_click");
        bClick.put("description", "**Click something on the current page** of the built-in browser (a link, a button, a search-result title — anything)."
                + "Just give the **visible text** of what to click (write what you see on the page; no coordinates, no selectors needed);"
                + "it finds the best-matching element, clicks it, and the page navigates."
                + "Good for: the user says \"open the third one\", \"tap that login\", \"go into this product\";"
                + "on a search-results page, clicking a result directly matches how the user thinks better than browser_open-ing a new address."
                + "After clicking, use browser_read to see the new page."
                + "If you don't know what's clickable on the page, list it first with browser_links."
                + "**The system leaves a few seconds between clicks** (operating like a real human so sites don't flag it as a bot)."
                + "That is normal, not a hang: don't retry, don't rephrase — just continue with your plan.");
        JSONObject bcP = new JSONObject();
        bcP.put("text", new JSONObject().put("type", "string")
                .put("description", "Visible text of the element to click, e.g. \"登录\" (Login), \"下一页\" (Next page), or the first news headline"));
        bClick.put("parameters", new JSONObject().put("type", "object").put("properties", bcP)
                .put("required", new JSONArray().put("text")));
        tools.put(new JSONObject().put("type", "function").put("function", bClick));
    }

    /** browser_links：列当前页可点元素。 */
    private static void addBrowserLinksTool(JSONArray tools) throws Exception {
        JSONObject bLinks = new JSONObject();
        bLinks.put("name", "browser_links");
        bLinks.put("description", "List **everything clickable on the current page** of the built-in browser (visible link/button text,"
                + "with target URLs). Use it to take a look when you don't know what's on the page, then click with browser_click."
                + "Also use it to figure out what entry points a page offers.");
        JSONObject blP = new JSONObject();
        blP.put("limit", new JSONObject().put("type", "integer")
                .put("description", "Maximum entries to list; default 40, max 120"));
        bLinks.put("parameters", new JSONObject().put("type", "object").put("properties", blP));
        tools.put(new JSONObject().put("type", "function").put("function", bLinks));
    }

    /** browser_type：往当前页输入框打字（可回车提交）。 */
    private static void addBrowserTypeTool(JSONArray tools) throws Exception {
        JSONObject bType = new JSONObject();
        bType.put("name", "browser_type");
        bType.put("description", "Type into the **current web page's own input field** in the built-in browser (optionally submitting right after)."
                + "Use it for on-site search and filling forms: e.g. searching via the site's own search box on 淘宝 (Taobao) / 知乎 (Zhihu) / B站 (Bilibili) pages"
                + "(browser_search searches Bing; for on-site search use this)."
                + "**Never fills password fields**: if the only input on the page is a password box it refuses and leaves it to the user."
                + "When the page has multiple inputs and it's unclear which to fill, spell it out in into (e.g. \"搜索\" (Search), \"手机号\" (Phone number)).");
        JSONObject btP = new JSONObject();
        btP.put("text", new JSONObject().put("type", "string").put("description", "The text to type"));
        btP.put("into", new JSONObject().put("type", "string")
                .put("description", "Optional: which input to fill (write the label or placeholder next to it, e.g. \"搜索\" (Search), \"用户名\" (Username))"));
        btP.put("submit", new JSONObject().put("type", "boolean")
                .put("description", "true=press Enter to submit right after typing (default true)"));
        bType.put("parameters", new JSONObject().put("type", "object").put("properties", btP)
                .put("required", new JSONArray().put("text")));
        tools.put(new JSONObject().put("type", "function").put("function", bType));
    }

    /** browser_back / browser_close：历史后退与关闭浏览器。 */
    private static void addBrowserBackCloseTools(JSONArray tools) throws Exception {
        JSONObject bBack = new JSONObject();
        bBack.put("name", "browser_back");
        bBack.put("description", "Go **back one page** in the built-in browser (web-history back — not closing the browser)."
                + "Use it when the user asks to go back / return to the previous page. At the first page it explicitly tells you there is no earlier history."
                + "Closing the browser is a different tool: browser_close.");
        bBack.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        tools.put(new JSONObject().put("type", "function").put("function", bBack));

        JSONObject bClose = new JSONObject();
        bClose.put("name", "browser_close");
        bClose.put("description", "Close the built-in browser and return to the chat page. Use it when the user asks to close the browser or leave the web page.");
        bClose.put("parameters", new JSONObject().put("type", "object").put("properties", new JSONObject()));
        tools.put(new JSONObject().put("type", "function").put("function", bClose));
    }
}