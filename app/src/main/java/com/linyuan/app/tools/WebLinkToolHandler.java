package com.linyuan.app.tools;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.List;

/**
 * 我做的网页（2026-10-17 用户需求）：save = 存地址 / list = 列已存的 / remove = 按名字删。
 *
 * <p>存进去的会出现在主对话「＋」弹窗的「我做的网页」那一页，点一下直接在内置浏览器打开。
 * 存完顺手重画那一页（如果弹窗正开着，用户能立刻看到新的那条）。
 */
public final class WebLinkToolHandler {

    public interface Host {
        AppDatabase db();

        void onWebLinksChanged();
    }

    public static final String NAME = "web_link";

    public static boolean handles(String name) {
        return NAME.equals(name);
    }

    public static String handle(Host host, JSONObject args) throws Exception {
        String action = args == null ? "" : args.optString("action", "").trim();
        if (action.isEmpty()) action = "save";
        AppDatabase db = host.db();

        if ("save".equals(action)) {
            String url = args.optString("url", "").trim();
            if (url.isEmpty()) return err(WebLinkToolText.urlRequired());
            String title = args.optString("title", "").trim();
            if (title.isEmpty()) title = url;
            long exist = db.findWebLinkByUrl(url);
            if (exist > 0) {
                db.updateWebLink(exist, title, url);
                host.onWebLinksChanged();
                return new JSONObject().put("success", true).put("updated", true)
                        .put("message", WebLinkToolText.updated(title)).toString();
            }
            long id = db.insertWebLink(title, url);
            if (id <= 0) return err(WebLinkToolText.writeFailed());
            host.onWebLinksChanged();
            return new JSONObject().put("success", true).put("id", id)
                    .put("message", WebLinkToolText.saved(title)).toString();
        }

        if ("list".equals(action)) {
            List<AppDatabase.WebLink> list = db.listWebLinks();
            JSONArray arr = new JSONArray();
            for (AppDatabase.WebLink w : list) {
                arr.put(new JSONObject().put("title", w.title).put("url", w.url));
            }
            return new JSONObject().put("success", true).put("count", list.size()).put("pages", arr).toString();
        }

        if ("remove".equals(action)) {
            String title = args.optString("title", "").trim();
            if (title.isEmpty()) return err(WebLinkToolText.removeNeedsTitle());
            List<AppDatabase.WebLink> list = db.listWebLinks();
            for (AppDatabase.WebLink w : list) {
                if (w.title.equals(title)) {
                    db.deleteWebLink(w.id);
                    host.onWebLinksChanged();
                    return new JSONObject().put("success", true)
                            .put("message", WebLinkToolText.removed(title)).toString();
                }
            }
            return err(WebLinkToolText.missing(title));
        }
        return err(WebLinkToolText.actionInvalid());
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}
