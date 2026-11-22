package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** gm_providers（模型服务商）的读写。 */
final class GmProviderStore {

    private final AppDatabase db;

    GmProviderStore(AppDatabase db) {
        this.db = db;
    }

    long insert(String name, String baseUrl, String apiKey, String models) {
        ContentValues v = new ContentValues();
        v.put("name", name);
        v.put("base_url", baseUrl);
        v.put("api_key", apiKey);
        v.put("models", models);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_providers", null, v);
    }

    void update(AppDatabase.GmProvider p) {
        ContentValues v = new ContentValues();
        v.put("name", p.name);
        v.put("base_url", p.baseUrl);
        v.put("api_key", p.apiKey);
        v.put("models", p.models);
        db.getWritableDatabase().update("gm_providers", v, "id=?", new String[]{String.valueOf(p.id)});
    }

    void delete(long id) {
        db.getWritableDatabase().delete("gm_providers", "id=?", new String[]{String.valueOf(id)});
    }

    List<AppDatabase.GmProvider> list() {
        List<AppDatabase.GmProvider> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("gm_providers", null, null, null, null, null, "id ASC");
        while (c.moveToNext()) {
            AppDatabase.GmProvider p = new AppDatabase.GmProvider();
            p.id = c.getLong(c.getColumnIndexOrThrow("id"));
            p.name = c.getString(c.getColumnIndexOrThrow("name"));
            p.baseUrl = c.getString(c.getColumnIndexOrThrow("base_url"));
            p.apiKey = c.getString(c.getColumnIndexOrThrow("api_key"));
            p.models = c.getString(c.getColumnIndexOrThrow("models"));
            p.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
            out.add(p);
        }
        c.close();
        return out;
    }
}
