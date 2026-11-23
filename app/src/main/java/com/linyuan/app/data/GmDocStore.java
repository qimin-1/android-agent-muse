package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** gm_docs（群导出的长文档）的读写，正文按块读取以免一次撑爆内存。 */
final class GmDocStore {

    private static final int CHUNK = 150000;

    private final AppDatabase db;

    GmDocStore(AppDatabase db) {
        this.db = db;
    }

    static void ensureTable(SQLiteDatabase d) {
        try {
            d.execSQL("CREATE TABLE IF NOT EXISTS gm_docs ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "room_id INTEGER NOT NULL,"
                    + "title TEXT,"
                    + "content TEXT NOT NULL,"
                    + "model_name TEXT,"
                    + "created_at INTEGER NOT NULL)");
            d.execSQL("CREATE INDEX IF NOT EXISTS idx_gm_docs_room ON gm_docs(room_id, id)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmDocStoreText.ensureTableFailed() + e.getMessage());
        }
    }

    private void ensureTable() {
        ensureTable(db.getWritableDatabase());
    }

    long insert(long roomId, String title, String content, String modelName) {
        ensureTable();
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("title", title);
        v.put("content", content);
        v.put("model_name", modelName);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_docs", null, v);
    }

    List<AppDatabase.GmDocGroup> listAllGrouped() {
        ensureTable();
        List<AppDatabase.GmDocGroup> out = new ArrayList<>();
        Map<Long, AppDatabase.GmDocGroup> byRoom = new LinkedHashMap<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT d.id, d.room_id, d.title, d.model_name, d.created_at, LENGTH(d.content),"
                            + " COALESCE(r.title,'（已删除的群）')"
                            + " FROM gm_docs d LEFT JOIN gm_rooms r ON r.id = d.room_id"
                            + " ORDER BY d.room_id DESC, d.id DESC", null);
            while (c.moveToNext()) {
                long roomId = c.getLong(1);
                AppDatabase.GmDocGroup g = byRoom.get(roomId);
                if (g == null) {
                    g = new AppDatabase.GmDocGroup();
                    g.roomId = roomId;
                    g.roomTitle = c.getString(6);
                    byRoom.put(roomId, g);
                    out.add(g);
                }
                AppDatabase.GmDoc d = new AppDatabase.GmDoc();
                d.id = c.getLong(0);
                d.roomId = roomId;
                d.title = c.getString(2);
                d.modelName = c.getString(3);
                d.createdAt = c.getLong(4);
                d.contentLength = c.getLong(5);
                d.content = null;
                g.docs.add(d);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmDocStoreText.listAllFailed() + e.getMessage());
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    List<AppDatabase.GmDoc> list(long roomId) {
        ensureTable();
        List<AppDatabase.GmDoc> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, room_id, title, model_name, created_at, LENGTH(content)"
                            + " FROM gm_docs WHERE room_id=? ORDER BY id DESC",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                AppDatabase.GmDoc d = new AppDatabase.GmDoc();
                d.id = c.getLong(0);
                d.roomId = c.getLong(1);
                d.title = c.getString(2);
                d.modelName = c.getString(3);
                d.createdAt = c.getLong(4);
                d.contentLength = c.getLong(5);
                d.content = null;
                out.add(d);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmDocStoreText.listFailed() + e.getMessage());
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    AppDatabase.GmDoc get(long id) {
        ensureTable();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, room_id, title, model_name, created_at, LENGTH(content), substr(content,1,150000)"
                            + " FROM gm_docs WHERE id=?", new String[]{String.valueOf(id)});
            if (!c.moveToFirst()) return null;
            AppDatabase.GmDoc d = new AppDatabase.GmDoc();
            d.id = c.getLong(0);
            d.roomId = c.getLong(1);
            d.title = c.getString(2);
            d.modelName = c.getString(3);
            d.createdAt = c.getLong(4);
            d.contentLength = c.getLong(5);
            d.content = c.getString(6);
            return d;
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmDocStoreText.getFailed() + e.getMessage());
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    String getContent(long id) {
        ensureTable();
        StringBuilder sb = new StringBuilder();
        long total = 0L;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT LENGTH(content) FROM gm_docs WHERE id=?", new String[]{String.valueOf(id)});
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
                        "SELECT substr(content," + off + "," + CHUNK + ") FROM gm_docs WHERE id=?",
                        new String[]{String.valueOf(id)});
                if (cc.moveToFirst()) {
                    String part = cc.getString(0);
                    if (part != null) sb.append(part);
                }
            } catch (Exception e) {
                android.util.Log.w("VC_DB", GmDocStoreText.contentChunkFailed() + off + ": " + e.getMessage());
                break;
            } finally {
                if (cc != null) try { cc.close(); } catch (Exception ignored) { }
            }
        }
        return sb.toString();
    }

    String getPreview(long id, int maxChars) {
        ensureTable();
        int n = maxChars <= 0 ? 160 : Math.min(maxChars, 200000);
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT substr(content,1," + n + ") FROM gm_docs WHERE id=?",
                    new String[]{String.valueOf(id)});
            if (c.moveToFirst()) {
                String s = c.getString(0);
                return s == null ? "" : s;
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmDocStoreText.previewFailed() + e.getMessage());
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return "";
    }

    void delete(long id) {
        db.getWritableDatabase().delete("gm_docs", "id=?", new String[]{String.valueOf(id)});
    }
}
