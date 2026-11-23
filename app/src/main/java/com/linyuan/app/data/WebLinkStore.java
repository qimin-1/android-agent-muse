package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** web_links 表的读写：用户自己做的网页快捷入口。 */
final class WebLinkStore {

    private final AppDatabase db;

    WebLinkStore(AppDatabase db) {
        this.db = db;
    }

    List<AppDatabase.WebLink> list() {
        List<AppDatabase.WebLink> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, title, url, created_at FROM web_links"
                            + " ORDER BY COALESCE(sort_order,0) ASC, id ASC", null);
            while (c.moveToNext()) {
                AppDatabase.WebLink w = new AppDatabase.WebLink();
                w.id = c.getLong(0);
                String t = c.getString(1);
                w.title = (t == null || t.trim().isEmpty()) ? WebLinkStoreText.untitled() : t;
                w.url = c.getString(2);
                w.createdAt = c.getLong(3);
                out.add(w);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLINK", WebLinkStoreText.listFailed(e.getMessage()));
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return out;
    }

    long findByUrl(String url) {
        if (url == null || url.trim().isEmpty()) return 0;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id FROM web_links WHERE url = ? LIMIT 1", new String[]{url.trim()});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return 0;
    }

    long insert(String title, String url) {
        if (url == null || url.trim().isEmpty()) return 0;
        ContentValues v = new ContentValues();
        v.put("title", title == null ? "" : title.trim());
        v.put("url", url.trim());
        v.put("created_at", System.currentTimeMillis());
        try {
            return db.getWritableDatabase().insert("web_links", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLINK", WebLinkStoreText.saveFailed(e.getMessage()));
            return 0;
        }
    }

    int update(long id, String title, String url) {
        if (id <= 0) return 0;
        ContentValues v = new ContentValues();
        if (title != null) v.put("title", title.trim());
        if (url != null && !url.trim().isEmpty()) v.put("url", url.trim());
        if (v.size() == 0) return 0;
        try {
            return db.getWritableDatabase().update("web_links", v, "id = ?",
                    new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLINK", WebLinkStoreText.updateFailed(e.getMessage()));
            return 0;
        }
    }

    int delete(long id) {
        try {
            return db.getWritableDatabase().delete("web_links", "id = ?",
                    new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLINK", WebLinkStoreText.deleteFailed(e.getMessage()));
            return 0;
        }
    }
}
