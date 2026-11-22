package com.linyuan.app.tools;

import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;

import java.util.List;

/** 文档库工具：create / list / read / update 一份长文档。 */
public final class DocumentToolHandler {

    public interface Host {
        AppDatabase db();
    }

    private static final int MAX_READ_CHARS = 60000;

    private DocumentToolHandler() { }

    public static String handle(Host host, JSONObject args) throws Exception {
        AppDatabase db = host.db();
        String action = args.optString("action", "create").trim();
        String title = args.optString("title", "").trim();
        String content = args.optString("content", "");

        if ("list".equals(action)) {
            List<AppDatabase.UserDoc> docs = db.listUserDocs();
            if (docs.isEmpty()) return ok("文档库里还没有文档。");
            StringBuilder sb = new StringBuilder("文档库里有 " + docs.size() + " 份：\n");
            for (AppDatabase.UserDoc d : docs) {
                sb.append("· id=").append(d.id).append("　").append(d.title)
                        .append("（").append(d.contentLength).append(" 字）\n");
            }
            sb.append("要看某一份的全文用 action=read + doc_id；要改就用 action=update + doc_id。");
            return ok(sb.toString());
        }
        if ("read".equals(action)) return read(db, args, title);
        if ("update".equals(action)) return update(db, args, title, content);

        if (content.trim().isEmpty()) {
            return err("content 不能为空——要把整理好的完整正文写进来");
        }
        if (title.isEmpty()) title = "未命名文档";
        long id = db.insertUserDoc(title, content, "主对话整理");
        if (id <= 0) return err("存入文档库失败，请重试");
        return ok("已存入文档库：「" + title + "」（" + content.length() + " 字）。"
                + "用户可以在 设置 → 📚 文档库 里查看、导出成 TXT、发送给微信或删除。"
                + "以后要改这一份，用 action=update + doc_id=" + id + "。");
    }

    private static String read(AppDatabase db, JSONObject args, String title) throws Exception {
        long wantId = args.optLong("doc_id", 0);
        AppDatabase.UserDoc doc;
        if (wantId > 0) {
            doc = db.getUserDoc(wantId);
            if (doc == null) return err("没有 id=" + wantId + " 的文档，先 action=list 看看");
        } else {
            if (title.isEmpty()) {
                return err("read 要指定读哪一份：传 doc_id，或者用 title 按名字找");
            }
            List<AppDatabase.UserDoc> hits = db.findUserDocsByTitle(title);
            if (hits.isEmpty()) {
                return err("文档库里没有标题含「" + title + "」的文档，先 action=list 看看");
            }
            if (hits.size() > 1) return err(listHits(title, hits, "请改用 doc_id："));
            doc = hits.get(0);
        }
        String body = doc.content == null ? "" : doc.content;
        if (body.length() > MAX_READ_CHARS) body = body.substring(0, MAX_READ_CHARS) + "\n…（已截断）";
        return ok("《" + doc.title + "》（id=" + doc.id + "，" + doc.contentLength + " 字）"
                + "全文如下，**下面分隔线之间的内容才是文档正文，更新时不要把它外面的提示文字写进去**：\n"
                + "=== 正文开始 ===\n" + body + "\n=== 正文结束 ===\n"
                + "要改这一份，用 action=update + doc_id=" + doc.id
                + "，content 写改完之后的**全文**（只写正文，不要把本提示或分隔线带上）。");
    }

    private static String update(AppDatabase db, JSONObject args, String title, String content) throws Exception {
        if (content.trim().isEmpty()) {
            return err("content 不能为空——update 要把改完之后的**全文**写进来");
        }
        AppDatabase.UserDoc target;
        long wantId = args.optLong("doc_id", 0);
        if (wantId > 0) {
            target = db.getUserDoc(wantId);
            if (target == null) return err("没有 id=" + wantId + " 的文档，先 action=list 看看");
        } else {
            if (title.isEmpty()) {
                return err("update 要指定是哪一份：传 doc_id，或者用 title 按名字找");
            }
            List<AppDatabase.UserDoc> hits = db.findUserDocsByTitle(title);
            if (hits.isEmpty()) {
                return err("文档库里没有标题含「" + title + "」的文档。"
                        + "先 action=list 看看有哪些，或者用 action=create 新建一份");
            }
            if (hits.size() > 1) return err(listHits(title, hits, "请改用 doc_id 指定："));
            target = hits.get(0);
        }
        db.updateUserDoc(target.id, title.isEmpty() ? null : title, content);
        return ok("已更新文档库里的《" + (title.isEmpty() ? target.title : title)
                + "》（现在 " + content.length() + " 字）。用户可以在 设置 → 📚 文档库 里看到。");
    }

    private static String listHits(String title, List<AppDatabase.UserDoc> hits, String tail) {
        StringBuilder sb = new StringBuilder("标题含「" + title + "」的有 " + hits.size() + " 份，" + tail + "\n");
        for (AppDatabase.UserDoc d : hits) {
            sb.append("· id=").append(d.id).append("　").append(d.title)
                    .append("（").append(d.contentLength).append(" 字）\n");
        }
        return sb.toString();
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}