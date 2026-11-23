package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.core.SecretBox;

import java.util.ArrayList;
import java.util.List;

/** web_logins 表的读写：按站点记一套登录账号，密码用 SecretBox 加密落库。 */
final class WebLoginStore {

    private final AppDatabase db;

    WebLoginStore(AppDatabase db) {
        this.db = db;
    }

    AppDatabase.WebLogin findByHost(String host) {
        if (host == null || host.trim().isEmpty()) return null;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, host, username, password, created_at, COALESCE(use_count,0)"
                            + " FROM web_logins WHERE host = ? LIMIT 1",
                    new String[]{host.trim().toLowerCase()});
            if (c.moveToFirst()) return read(c);
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLOGIN", WebLoginStoreText.readFailed(e.getMessage()));
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return null;
    }

    List<AppDatabase.WebLogin> list() {
        List<AppDatabase.WebLogin> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, host, username, password, created_at, COALESCE(use_count,0)"
                            + " FROM web_logins ORDER BY created_at DESC", null);
            while (c.moveToNext()) out.add(read(c));
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLOGIN", WebLoginStoreText.listFailed(e.getMessage()));
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return out;
    }

    private AppDatabase.WebLogin read(Cursor c) {
        AppDatabase.WebLogin w = new AppDatabase.WebLogin();
        w.id = c.getLong(0);
        w.host = c.getString(1);
        w.username = c.getString(2);
        w.password = SecretBox.open(db.context(), c.getString(3));
        w.createdAt = c.getLong(4);
        w.useCount = c.getInt(5);
        return w;
    }

    /** 存/更新某站点的登录账号（同一站点只留最新一条）。密码加密后落库。 */
    long save(String host, String username, String password) {
        if (host == null || host.trim().isEmpty()) return 0;
        if (password == null || password.isEmpty()) return 0;
        ContentValues v = new ContentValues();
        v.put("host", host.trim().toLowerCase());
        v.put("username", username == null ? "" : username);
        v.put("password", SecretBox.seal(db.context(), password));
        v.put("created_at", System.currentTimeMillis());
        // 保留原来的使用次数：CONFLICT_REPLACE 是"删了重插"，
        // 不显式带上就会把 use_count 重置成 0（2026-10-18 实测踩到）。
        // 注意 REPLACE 还会换掉 id —— 所以界面上"删除"用的是 host 或查出来的 id，
        // 而这里每次登录都会重新写一遍，id 变大不影响功能。
        v.put("use_count", currentUseCount(host));
        try {
            // 唯一索引 + CONFLICT_REPLACE：同站点覆盖，不会堆重复
            return db.getWritableDatabase().insertWithOnConflict(
                    "web_logins", null, v, SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLOGIN", WebLoginStoreText.saveFailed(e.getMessage()));
            return 0;
        }
    }

    private int currentUseCount(String host) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(use_count,0) FROM web_logins WHERE host = ? LIMIT 1",
                    new String[]{host.trim().toLowerCase()});
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return 0;
    }

    int bumpUse(String host) {
        if (host == null || host.trim().isEmpty()) return 0;
        try {
            db.getWritableDatabase().execSQL(
                    "UPDATE web_logins SET use_count = COALESCE(use_count,0) + 1 WHERE host = ?",
                    new Object[]{host.trim().toLowerCase()});
            return 1;
        } catch (Exception ignored) { return 0; }
    }

    int delete(long id) {
        try {
            return db.getWritableDatabase().delete("web_logins", "id = ?",
                    new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_WEBLOGIN", WebLoginStoreText.deleteFailed(e.getMessage()));
            return 0;
        }
    }

    int deleteByHost(String host) {
        if (host == null || host.trim().isEmpty()) return 0;
        try {
            return db.getWritableDatabase().delete("web_logins", "host = ?",
                    new String[]{host.trim().toLowerCase()});
        } catch (Exception e) {
            return 0;
        }
    }
}
