package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** gm_custom_templates（用户自存群聊模板）的读写。 */
final class GmTemplateStore {

    private final AppDatabase db;

    GmTemplateStore(AppDatabase db) {
        this.db = db;
    }

    private void ensureTable(SQLiteDatabase d) {
        try {
            d.execSQL("CREATE TABLE IF NOT EXISTS gm_custom_templates ("
                    + "id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "title TEXT NOT NULL,"
                    + "avatar TEXT,"
                    + "members_json TEXT NOT NULL,"
                    + "room_prompt TEXT,"
                    + "created_at INTEGER NOT NULL)");
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmTemplateStoreText.ensureTableFailed(e.getMessage()));
        }
    }

    private void ensureTable() {
        ensureTable(db.getWritableDatabase());
    }

    long insert(String title, String avatar, String membersJson, String roomPrompt) {
        ensureTable();
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("avatar", avatar);
        v.put("members_json", membersJson);
        v.put("room_prompt", roomPrompt);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_custom_templates", null, v);
    }

    List<AppDatabase.GmCustomTemplate> list() {
        ensureTable();
        List<AppDatabase.GmCustomTemplate> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("gm_custom_templates", null, null, null, null, null, "id DESC");
        while (c.moveToNext()) {
            AppDatabase.GmCustomTemplate t = new AppDatabase.GmCustomTemplate();
            t.id = c.getLong(c.getColumnIndexOrThrow("id"));
            t.title = c.getString(c.getColumnIndexOrThrow("title"));
            t.avatar = c.getString(c.getColumnIndexOrThrow("avatar"));
            t.membersJson = c.getString(c.getColumnIndexOrThrow("members_json"));
            int pi = c.getColumnIndex("room_prompt");
            t.roomPrompt = pi >= 0 ? c.getString(pi) : "";
            t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
            out.add(t);
        }
        c.close();
        return out;
    }

    void delete(long id) {
        db.getWritableDatabase().delete("gm_custom_templates", "id=?", new String[]{String.valueOf(id)});
    }
}
