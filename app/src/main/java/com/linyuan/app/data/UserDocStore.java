package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** user_docs 表的读写：用户文档库（正文分块读，避免大文档一次进内存）。 */
final class UserDocStore {

    private final AppDatabase db;

    UserDocStore(AppDatabase db) {
        this.db = db;
    }

    long insert(String title, String content, String source) {
        db.ensureUserDocsTable();
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("content", content == null ? "" : content);
        v.put("source", source);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("user_docs", null, v);
    }

    AppDatabase.UserDoc get(long id) {
        db.ensureUserDocsTable();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, title, source, created_at, LENGTH(content), substr(content,1,150000)"
                            + " FROM user_docs WHERE id=?", new String[]{String.valueOf(id)});
            if (!c.moveToFirst()) return null;
            AppDatabase.UserDoc d = new AppDatabase.UserDoc();
            d.id = c.getLong(0);
            d.title = c.getString(1);
            d.source = c.getString(2);
            d.createdAt = c.getLong(3);
            d.contentLength = c.getLong(4);
            d.content = c.getString(5);
            return d;
        } catch (Exception e) {
            android.util.Log.w("VC_DB", UserDocStoreText.getFailed(e.getMessage()));
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    List<AppDatabase.UserDoc> list() {
        db.ensureUserDocsTable();
        List<AppDatabase.UserDoc> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, title, source, created_at, LENGTH(content), substr(content,1,120)"
                            + " FROM user_docs ORDER BY id DESC", null);
            while (c.moveToNext()) {
                AppDatabase.UserDoc d = new AppDatabase.UserDoc();
                d.id = c.getLong(0);
                d.title = c.getString(1);
                d.source = c.getString(2);
                d.createdAt = c.getLong(3);
                d.contentLength = c.getLong(4);
                d.preview = c.getString(5);
                d.content = null;
                out.add(d);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", UserDocStoreText.listFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    String content(long id) {
        db.ensureUserDocsTable();
        final int CHUNK = 150000;
        StringBuilder sb = new StringBuilder();
        long total = 0L;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT LENGTH(content) FROM user_docs WHERE id=?", new String[]{String.valueOf(id)});
            if (c.moveToFirst()) total = c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        if (total <= 0L) return "";
        for (long off = 1; off <= total; off += CHUNK) {
            Cursor cc = null;
            try {
                cc = db.getReadableDatabase().rawQuery(
                        "SELECT substr(content," + off + "," + CHUNK + ") FROM user_docs WHERE id=?",
                        new String[]{String.valueOf(id)});
                if (cc.moveToFirst()) {
                    String part = cc.getString(0);
                    if (part != null) sb.append(part);
                }
            } catch (Exception e) {
                android.util.Log.w("VC_DB", UserDocStoreText.contentChunkFailed(off, e.getMessage()));
                break;
            } finally {
                if (cc != null) try { cc.close(); } catch (Exception ignored) { }
            }
        }
        return sb.toString();
    }

    void delete(long id) {
        db.ensureUserDocsTable();
        try {
            db.getWritableDatabase().delete("user_docs", "id=?", new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", UserDocStoreText.deleteFailed(e.getMessage()));
        }
    }

    void update(long id, String title, String content) {
        db.ensureUserDocsTable();
        try {
            ContentValues v = new ContentValues();
            if (title != null && !title.trim().isEmpty()) v.put("title", title.trim());
            if (content != null) v.put("content", content);
            db.getWritableDatabase().update("user_docs", v, "id=?", new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", UserDocStoreText.updateFailed(e.getMessage()));
        }
    }

    List<AppDatabase.UserDoc> findByTitle(String title) {
        db.ensureUserDocsTable();
        List<AppDatabase.UserDoc> out = new ArrayList<>();
        if (title == null || title.trim().isEmpty()) return out;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, title, source, created_at, LENGTH(content), substr(content,1,120)"
                            + " FROM user_docs WHERE title LIKE ? ORDER BY id DESC",
                    new String[]{"%" + title.trim() + "%"});
            while (c.moveToNext()) {
                AppDatabase.UserDoc d = new AppDatabase.UserDoc();
                d.id = c.getLong(0);
                d.title = c.getString(1);
                d.source = c.getString(2);
                d.createdAt = c.getLong(3);
                d.contentLength = c.getLong(4);
                d.preview = c.getString(5);
                out.add(d);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", UserDocStoreText.findByTitleFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
}
