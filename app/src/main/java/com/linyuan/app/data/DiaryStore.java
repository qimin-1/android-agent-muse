package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** diary 表的读写：用户日记，整篇存放，不进检索。 */
final class DiaryStore {

    private final AppDatabase db;

    DiaryStore(AppDatabase db) {
        this.db = db;
    }

    List<AppDatabase.DiaryEntry> listDiaryEntries() {
        List<AppDatabase.DiaryEntry> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, title, created_at, COALESCE(updated_at,0), length(content),"
                            + " substr(content,1,140) FROM diary ORDER BY created_at DESC, id DESC", null);
            while (c.moveToNext()) {
                AppDatabase.DiaryEntry e = new AppDatabase.DiaryEntry();
                e.id = c.getLong(0);
                String t = c.getString(1);
                e.title = (t == null || t.trim().isEmpty()) ? DiaryStoreText.untitled() : t;
                e.createdAt = c.getLong(2);
                e.updatedAt = c.getLong(3);
                e.chars = c.getInt(4);
                e.preview = c.getString(5);
                out.add(e);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DIARY", DiaryStoreText.listFailed(e.getMessage()));
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return out;
    }

    /** 标题完全相同的日记 id（0 = 没有）。给"接着在今天那篇后面写"用。 */
    long findDiaryIdByTitle(String title) {
        if (title == null || title.trim().isEmpty()) return 0;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id FROM diary WHERE title = ? ORDER BY id DESC LIMIT 1",
                    new String[]{title.trim()});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return 0;
    }

    long insertDiaryEntry(String title, String content) {
        if (content == null || content.trim().isEmpty()) return 0;
        long now = System.currentTimeMillis();
        ContentValues v = new ContentValues();
        v.put("title", title == null ? "" : title.trim());
        v.put("content", content.trim());
        v.put("created_at", now);
        v.put("updated_at", now);
        try {
            return db.getWritableDatabase().insert("diary", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DIARY", DiaryStoreText.saveFailed(e.getMessage()));
            return 0;
        }
    }

    /** 追加到已有日记后面（用户接着讲同一件事、或助手整理出后续时）。 */
    int appendDiaryEntry(long id, String extra) {
        if (id <= 0 || extra == null || extra.trim().isEmpty()) return 0;
        try {
            db.getWritableDatabase().execSQL(
                    "UPDATE diary SET content = content || ?, updated_at = ? WHERE id = ?",
                    new Object[]{"\n\n" + extra.trim(), System.currentTimeMillis(), id});
            return 1;
        } catch (Exception e) {
            android.util.Log.w("VC_DIARY", DiaryStoreText.appendFailed(e.getMessage()));
            return 0;
        }
    }

    String getDiaryContent(long id) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery("SELECT content FROM diary WHERE id = ?",
                    new String[]{String.valueOf(id)});
            if (c.moveToFirst()) return c.getString(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return null;
    }

    int deleteDiaryEntry(long id) {
        try {
            return db.getWritableDatabase().delete("diary", "id = ?", new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_DIARY", DiaryStoreText.deleteFailed(e.getMessage()));
            return 0;
        }
    }

}
