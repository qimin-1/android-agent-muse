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
            if (docs.isEmpty()) return ok(DocumentToolText.libraryEmpty());
            StringBuilder sb = new StringBuilder(DocumentToolText.listHeader(docs.size()));
            for (AppDatabase.UserDoc d : docs) {
                sb.append("· id=").append(d.id).append("　").append(d.title)
                        .append(DocumentToolText.lengthNote(d.contentLength)).append("\n");
            }
            sb.append(DocumentToolText.listFooter());
            return ok(sb.toString());
        }
        if ("read".equals(action)) return read(db, args, title);
        if ("update".equals(action)) return update(db, args, title, content);

        if (content.trim().isEmpty()) {
            return err(DocumentToolText.createEmptyContent());
        }
        if (title.isEmpty()) title = DocumentToolText.untitled();
        long id = db.insertUserDoc(title, content, DocumentToolText.createdByMainChat());
        if (id <= 0) return err(DocumentToolText.saveFailed());
        return ok(DocumentToolText.saved(title, content.length())
                + DocumentToolText.savedWhere()
                + DocumentToolText.savedUpdateHint(id));
    }

    private static String read(AppDatabase db, JSONObject args, String title) throws Exception {
        long wantId = args.optLong("doc_id", 0);
        AppDatabase.UserDoc doc;
        if (wantId > 0) {
            doc = db.getUserDoc(wantId);
            if (doc == null) return err(DocumentToolText.idNotFound(wantId));
        } else {
            if (title.isEmpty()) {
                return err(DocumentToolText.readNeedId());
            }
            List<AppDatabase.UserDoc> hits = db.findUserDocsByTitle(title);
            if (hits.isEmpty()) {
                return err(DocumentToolText.readNotFound(title));
            }
            if (hits.size() > 1) return err(listHits(title, hits, DocumentToolText.hitsReadTail()));
            doc = hits.get(0);
        }
        String body = doc.content == null ? "" : doc.content;
        if (body.length() > MAX_READ_CHARS) {
            body = body.substring(0, MAX_READ_CHARS) + DocumentToolText.truncatedSuffix();
        }
        return ok(DocumentToolText.readHeader(doc.title, doc.id, doc.contentLength)
                + DocumentToolText.readBodyIntro()
                + DocumentToolText.bodyStart() + body + DocumentToolText.bodyEnd()
                + DocumentToolText.readUpdateHint(doc.id)
                + DocumentToolText.readUpdateTail());
    }

    private static String update(AppDatabase db, JSONObject args, String title, String content) throws Exception {
        if (content.trim().isEmpty()) {
            return err(DocumentToolText.updateEmptyContent());
        }
        AppDatabase.UserDoc target;
        long wantId = args.optLong("doc_id", 0);
        if (wantId > 0) {
            target = db.getUserDoc(wantId);
            if (target == null) return err(DocumentToolText.idNotFound(wantId));
        } else {
            if (title.isEmpty()) {
                return err(DocumentToolText.updateNeedId());
            }
            List<AppDatabase.UserDoc> hits = db.findUserDocsByTitle(title);
            if (hits.isEmpty()) {
                return err(DocumentToolText.updateNotFoundTitle(title)
                        + DocumentToolText.updateNotFoundTail());
            }
            if (hits.size() > 1) return err(listHits(title, hits, DocumentToolText.hitsUpdateTail()));
            target = hits.get(0);
        }
        db.updateUserDoc(target.id, title.isEmpty() ? null : title, content);
        return ok(DocumentToolText.updated(title.isEmpty() ? target.title : title, content.length())
                + DocumentToolText.updatedWhere());
    }

    private static String listHits(String title, List<AppDatabase.UserDoc> hits, String tail) {
        StringBuilder sb = new StringBuilder(DocumentToolText.hitsHeader(title, hits.size(), tail));
        for (AppDatabase.UserDoc d : hits) {
            sb.append("· id=").append(d.id).append("　").append(d.title)
                    .append(DocumentToolText.lengthNote(d.contentLength)).append("\n");
        }
        return sb.toString();
    }

    private static String ok(String msg) { return ToolJson.ok(msg); }

    private static String err(String msg) { return ToolJson.err(msg); }
}