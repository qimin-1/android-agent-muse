package com.linyuan.app.tools;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONArray;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** 日记工具（2026-10-17）：save = 整理成文后存入 / list = 列有哪些 / read = 读一篇全文。 */
public final class DiaryToolHandler {

    public interface Host {
        AppDatabase db();
    }

    public static final String NAME = "diary";

    public static boolean handles(String name) {
        return NAME.equals(name);
    }

    public static String handle(Host host, JSONObject args) throws Exception {
        String action = args == null ? "" : args.optString("action", "").trim();
        if (action.isEmpty()) action = "save";
        AppDatabase db = host.db();
        if ("save".equals(action)) return saveDiary(db, args);
        if ("list".equals(action)) return listDiaries(db);
        if ("read".equals(action)) return readDiary(db, args);
        return err("action 只能是 save / list / read");
    }

    /** save：同名就接在后面，否则新建；标题为空时用今天的日期。 */
    private static String saveDiary(AppDatabase db, JSONObject args) throws Exception {
        String content = args.optString("content", "").trim();
        if (content.isEmpty()) {
            return err("content 是空的 —— 先把用户讲的事整理成一段正文，放进 content 再存");
        }
        String title = args.optString("title", "").trim();
        if (title.isEmpty()) {
            title = new SimpleDateFormat("yyyy年M月d日", Locale.CHINA).format(new Date());
        }
        long exist = db.findDiaryIdByTitle(title);
        if (exist > 0) {
            db.appendDiaryEntry(exist, content);
            String full = db.getDiaryContent(exist);
            return new JSONObject().put("success", true)
                    .put("appended", true)
                    .put("message", "已接在日记「" + title + "」后面（这篇现在共 "
                            + (full == null ? 0 : full.length()) + " 字）").toString();
        }
        long id = db.insertDiaryEntry(title, content);
        if (id <= 0) return err("写入失败");
        return new JSONObject().put("success", true)
                .put("id", id)
                .put("message", "已存成日记「" + title + "」（" + content.length()
                        + " 字，文档库 → 日记 里能看到）").toString();
    }

    /** list：标题 + 时间 + 字数。 */
    private static String listDiaries(AppDatabase db) throws Exception {
        List<AppDatabase.DiaryEntry> list = db.listDiaryEntries();
        JSONArray arr = new JSONArray();
        SimpleDateFormat fmt = new SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA);
        for (AppDatabase.DiaryEntry e : list) {
            arr.put(new JSONObject().put("title", e.title)
                    .put("time", fmt.format(new Date(e.createdAt)))
                    .put("chars", e.chars));
        }
        return new JSONObject().put("success", true).put("count", list.size())
                .put("entries", arr).toString();
    }

    /** read：按标题读一篇全文；找不到就提示先 list。 */
    private static String readDiary(AppDatabase db, JSONObject args) throws Exception {
        String title = args.optString("title", "").trim();
        if (title.isEmpty()) {
            return err("read 要带上标题（先用 list 看看有哪些）");
        }
        long id = db.findDiaryIdByTitle(title);
        if (id <= 0) {
            return err("没有标题正好叫「" + title + "」的日记；先 list 看看标题");
        }
        String full = db.getDiaryContent(id);
        return new JSONObject().put("success", true).put("title", title)
                .put("content", full == null ? "" : full).toString();
    }

    private static String err(String msg) { return ToolJson.err(msg); }
}
