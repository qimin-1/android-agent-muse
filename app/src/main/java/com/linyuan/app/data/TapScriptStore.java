package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** tap_scripts 表的读写：用户/助手记下来的"点屏幕某处"脚本。 */
final class TapScriptStore {

    private final AppDatabase db;

    TapScriptStore(AppDatabase db) {
        this.db = db;
    }

    long insert(String label, String pkg, String activity, String screenHint,
                double xPercent, double yPercent, int stepIndex,
                String flowName, String description) {
        try {
            db.ensureTapScriptsTable();
            ContentValues v = new ContentValues();
            v.put("label", label == null ? "" : label);
            v.put("package_name", pkg);
            v.put("activity_name", activity);
            v.put("screen_hint", screenHint);
            v.put("x_percent", xPercent);
            v.put("y_percent", yPercent);
            v.put("step_index", stepIndex);
            v.put("flow_name", flowName);
            v.put("description", description);
            v.put("created_at", System.currentTimeMillis());
            return db.getWritableDatabase().insert("tap_scripts", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", TapScriptStoreText.insertFailed(e.getMessage()));
            return -1L;
        }
    }

    List<AppDatabase.TapScript> list(String pkg, int limit) {
        List<AppDatabase.TapScript> out = new ArrayList<>();
        Cursor c = null;
        try {
            db.ensureTapScriptsTable();
            int lim = limit <= 0 ? 50 : Math.min(limit, 300);
            if (pkg == null || pkg.trim().isEmpty()) {
                c = db.getReadableDatabase().rawQuery(
                        "SELECT * FROM tap_scripts ORDER BY id DESC LIMIT " + lim, null);
            } else {
                c = db.getReadableDatabase().rawQuery(
                        "SELECT * FROM tap_scripts WHERE package_name = ? ORDER BY id DESC LIMIT " + lim,
                        new String[]{pkg.trim()});
            }
            while (c.moveToNext()) out.add(read(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", TapScriptStoreText.listFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    AppDatabase.TapScript get(long id) {
        Cursor c = null;
        try {
            db.ensureTapScriptsTable();
            c = db.getReadableDatabase().query("tap_scripts", null, "id = ?",
                    new String[]{String.valueOf(id)}, null, null, null, "1");
            if (c.moveToFirst()) return read(c);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    List<AppDatabase.TapScript> listByFlow(String flowName) {
        List<AppDatabase.TapScript> out = new ArrayList<>();
        Cursor c = null;
        try {
            db.ensureTapScriptsTable();
            c = db.getReadableDatabase().query("tap_scripts", null, "flow_name = ?",
                    new String[]{flowName}, null, null, "step_index ASC, id ASC", null);
            while (c.moveToNext()) out.add(read(c));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void update(long id, String label, String description) {
        try {
            db.ensureTapScriptsTable();
            ContentValues v = new ContentValues();
            if (label != null) v.put("label", label);
            if (description != null) v.put("description", description);
            if (v.size() == 0) return;
            db.getWritableDatabase().update("tap_scripts", v, "id = ?",
                    new String[]{String.valueOf(id)});
        } catch (Exception ignored) {
        }
    }

    void updatePos(long id, double xPercent, double yPercent) {
        try {
            db.ensureTapScriptsTable();
            ContentValues v = new ContentValues();
            v.put("x_percent", xPercent);
            v.put("y_percent", yPercent);
            db.getWritableDatabase().update("tap_scripts", v, "id = ?",
                    new String[]{String.valueOf(id)});
        } catch (Exception ignored) {
        }
    }

    void touch(long id) {
        try {
            db.getWritableDatabase().execSQL(
                    "UPDATE tap_scripts SET used_count = used_count + 1 WHERE id = ?",
                    new Object[]{id});
        } catch (Exception ignored) {
        }
    }

    void delete(long id) {
        try {
            db.ensureTapScriptsTable();
            db.getWritableDatabase().delete("tap_scripts", "id = ?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) {
        }
    }

    void deleteFlow(String flowName) {
        if (flowName == null || flowName.trim().isEmpty()) return;
        try {
            db.ensureTapScriptsTable();
            db.getWritableDatabase().delete("tap_scripts", "flow_name = ?",
                    new String[]{flowName.trim()});
        } catch (Exception ignored) {
        }
    }

    private AppDatabase.TapScript read(Cursor c) {
        AppDatabase.TapScript t = new AppDatabase.TapScript();
        t.id = c.getLong(c.getColumnIndexOrThrow("id"));
        t.label = c.getString(c.getColumnIndexOrThrow("label"));
        t.packageName = c.getString(c.getColumnIndex("package_name"));
        t.activityName = c.getString(c.getColumnIndex("activity_name"));
        t.screenHint = c.getString(c.getColumnIndex("screen_hint"));
        t.xPercent = c.getDouble(c.getColumnIndexOrThrow("x_percent"));
        t.yPercent = c.getDouble(c.getColumnIndexOrThrow("y_percent"));
        t.stepIndex = c.getInt(c.getColumnIndex("step_index"));
        t.flowName = c.getString(c.getColumnIndex("flow_name"));
        t.description = c.getString(c.getColumnIndex("description"));
        t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        t.usedCount = c.getInt(c.getColumnIndex("used_count"));
        return t;
    }
}
