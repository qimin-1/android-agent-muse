package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** perception_nodes / perception_archive 两张表的读写：感知树与删除归档。 */
final class PerceptionTreeStore {

    private final AppDatabase db;

    PerceptionTreeStore(AppDatabase db) {
        this.db = db;
    }

    long insertNode(long parentId, String title, String content) {
        ContentValues v = new ContentValues();
        v.put("parent_id", parentId);
        v.put("title", title == null ? "" : title);
        v.put("content", content == null ? "" : content);
        long now = System.currentTimeMillis();
        v.put("created_at", now);
        v.put("updated_at", now);
        try {
            return db.getWritableDatabase().insert("perception_nodes", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PerceptionTreeStoreText.nodeWriteFailed(e.getMessage()));
            return -1;
        }
    }

    List<AppDatabase.PerceptionNode> listNodes() {
        List<AppDatabase.PerceptionNode> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("perception_nodes", null, null, null, null, null, "id ASC");
            while (c.moveToNext()) out.add(readNode(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PerceptionTreeStoreText.readFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    AppDatabase.PerceptionNode getNode(long id) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("perception_nodes", null, "id=?",
                    new String[]{String.valueOf(id)}, null, null, null, "1");
            return c.moveToFirst() ? readNode(c) : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    void updateNode(long id, String title, String content) {
        ContentValues v = new ContentValues();
        if (title != null) v.put("title", title);
        if (content != null) v.put("content", content);
        v.put("updated_at", System.currentTimeMillis());
        try {
            db.getWritableDatabase().update("perception_nodes", v, "id=?", new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PerceptionTreeStoreText.updateFailed(e.getMessage()));
        }
    }

    void deleteNode(long id) {
        try {
            db.getWritableDatabase().delete("perception_nodes", "id=?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) { }
    }

    long insertArchive(long nodeId, long parentId, String path, String title,
                       String content, String subtreeJson) {
        ContentValues v = new ContentValues();
        v.put("node_id", nodeId);
        v.put("parent_id", parentId);
        v.put("path", path);
        v.put("title", title);
        v.put("content", content);
        v.put("subtree_json", subtreeJson);
        v.put("deleted_at", System.currentTimeMillis());
        try {
            return db.getWritableDatabase().insert("perception_archive", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PerceptionTreeStoreText.archiveWriteFailed(e.getMessage()));
            return -1;
        }
    }

    List<AppDatabase.PerceptionArchiveItem> listArchive(int limit) {
        return listArchive(limit, 0);
    }

    /** offset 用于"载入更早"：归档无上限，界面一次渲染不完，要能往后翻。 */
    List<AppDatabase.PerceptionArchiveItem> listArchive(int limit, int offset) {
        List<AppDatabase.PerceptionArchiveItem> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("perception_archive", null, null, null, null, null,
                    "deleted_at DESC", Math.max(0, offset) + "," + Math.max(1, limit));
            while (c.moveToNext()) out.add(readArchive(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", PerceptionTreeStoreText.archiveReadFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    AppDatabase.PerceptionArchiveItem getArchive(long id) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("perception_archive", null, "id=?",
                    new String[]{String.valueOf(id)}, null, null, null, "1");
            return c.moveToFirst() ? readArchive(c) : null;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    int countArchive() {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM perception_archive", null);
            return c.moveToFirst() ? c.getInt(0) : 0;
        } catch (Exception e) {
            return 0;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    /** 只有用户界面上的手动删除（二次确认后）会调它；助手侧没有这条路径。 */
    void deleteArchiveRow(long id) {
        try {
            db.getWritableDatabase().delete("perception_archive", "id=?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) { }
    }

    private AppDatabase.PerceptionNode readNode(Cursor c) {
        AppDatabase.PerceptionNode n = new AppDatabase.PerceptionNode();
        n.id = c.getLong(c.getColumnIndexOrThrow("id"));
        n.parentId = c.getLong(c.getColumnIndexOrThrow("parent_id"));
        n.title = c.getString(c.getColumnIndexOrThrow("title"));
        n.content = c.getString(c.getColumnIndexOrThrow("content"));
        n.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        n.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return n;
    }

    private AppDatabase.PerceptionArchiveItem readArchive(Cursor c) {
        AppDatabase.PerceptionArchiveItem a = new AppDatabase.PerceptionArchiveItem();
        a.id = c.getLong(c.getColumnIndexOrThrow("id"));
        a.nodeId = c.getLong(c.getColumnIndexOrThrow("node_id"));
        a.parentId = c.getLong(c.getColumnIndexOrThrow("parent_id"));
        a.path = c.getString(c.getColumnIndexOrThrow("path"));
        a.title = c.getString(c.getColumnIndexOrThrow("title"));
        a.content = c.getString(c.getColumnIndexOrThrow("content"));
        a.subtreeJson = c.getString(c.getColumnIndexOrThrow("subtree_json"));
        a.deletedAt = c.getLong(c.getColumnIndexOrThrow("deleted_at"));
        return a;
    }
}
