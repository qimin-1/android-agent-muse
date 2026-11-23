package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** scheduled_tasks 表的读写：定时跑主助手的任务。 */
final class ScheduledTaskStore {

    private final AppDatabase db;

    ScheduledTaskStore(AppDatabase db) {
        this.db = db;
    }

    long insert(String title, String prompt, int scheduleType, long timeMillis,
                int dayOfWeek, long conversationStart, boolean onlyIfImportant, boolean notify) {
        db.ensureScheduledTasksTable();
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("prompt", prompt);
        v.put("schedule_type", scheduleType);
        v.put("time_millis", timeMillis);
        v.put("day_of_week", dayOfWeek);
        v.put("conversation_start", conversationStart);
        v.put("enabled", 1);
        v.put("last_run_at", 0);
        v.put("run_count", 0);
        v.put("fail_count", 0);
        v.put("only_if_important", onlyIfImportant ? 1 : 0);
        v.put("notify", notify ? 1 : 0);

        v.put("model", "");
        v.put("base_url", "");
        v.put("api_key", "");
        v.put("think_level", -1);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("scheduled_tasks", null, v);
    }

    List<AppDatabase.ScheduledTask> list(boolean onlyEnabled) {
        db.ensureScheduledTasksTable();
        List<AppDatabase.ScheduledTask> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("scheduled_tasks", null,
                onlyEnabled ? "enabled=1" : null, null, null, null, "id ASC");
        while (c.moveToNext()) out.add(read(c));
        c.close();
        return out;
    }

    AppDatabase.ScheduledTask get(long id) {
        db.ensureScheduledTasksTable();
        Cursor c = db.getReadableDatabase().query("scheduled_tasks", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        AppDatabase.ScheduledTask t = c.moveToFirst() ? read(c) : null;
        c.close();
        return t;
    }

    void update(AppDatabase.ScheduledTask t) {
        db.ensureScheduledTasksTable();
        ContentValues v = new ContentValues();
        v.put("title", t.title);
        v.put("prompt", t.prompt);
        v.put("schedule_type", t.scheduleType);
        v.put("time_millis", t.timeMillis);
        v.put("day_of_week", t.dayOfWeek);
        v.put("only_if_important", t.onlyIfImportant ? 1 : 0);
        v.put("notify", t.notify ? 1 : 0);

        v.put("model", t.model == null ? "" : t.model);
        v.put("base_url", t.baseUrl == null ? "" : t.baseUrl);
        v.put("api_key", t.apiKey == null ? "" : t.apiKey);
        v.put("think_level", t.thinkLevel);
        db.getWritableDatabase().update("scheduled_tasks", v, "id=?", new String[]{String.valueOf(t.id)});
    }

    void setEnabled(long id, boolean enabled) {
        db.ensureScheduledTasksTable();
        ContentValues v = new ContentValues();
        v.put("enabled", enabled ? 1 : 0);
        db.getWritableDatabase().update("scheduled_tasks", v, "id=?", new String[]{String.valueOf(id)});
    }

    void delete(long id) {
        db.ensureScheduledTasksTable();
        db.getWritableDatabase().delete("scheduled_tasks", "id=?", new String[]{String.valueOf(id)});
    }

    void markRun(long id, boolean success) {
        db.ensureScheduledTasksTable();
        try {
            if (success) {
                db.getWritableDatabase().execSQL(
                        "UPDATE scheduled_tasks SET last_run_at=?, run_count=run_count+1, fail_count=0 WHERE id=?",
                        new Object[]{System.currentTimeMillis(), id});
            } else {
                db.getWritableDatabase().execSQL(
                        "UPDATE scheduled_tasks SET last_run_at=?, run_count=run_count+1, fail_count=fail_count+1 WHERE id=?",
                        new Object[]{System.currentTimeMillis(), id});
            }
        } catch (Exception e) {
            android.util.Log.w("VC_TASK", ScheduledTaskStoreText.markRunFailed(e.getMessage()));
        }
    }

    private AppDatabase.ScheduledTask read(Cursor c) {
        AppDatabase.ScheduledTask t = new AppDatabase.ScheduledTask();
        t.id = c.getLong(c.getColumnIndexOrThrow("id"));
        t.title = c.getString(c.getColumnIndex("title"));
        t.prompt = c.getString(c.getColumnIndex("prompt"));
        t.scheduleType = c.getInt(c.getColumnIndex("schedule_type"));
        t.timeMillis = c.getLong(c.getColumnIndex("time_millis"));
        t.dayOfWeek = c.getInt(c.getColumnIndex("day_of_week"));
        t.conversationStart = c.getLong(c.getColumnIndex("conversation_start"));
        t.enabled = c.getInt(c.getColumnIndex("enabled")) == 1;
        t.lastRunAt = c.getLong(c.getColumnIndex("last_run_at"));
        t.runCount = c.getInt(c.getColumnIndex("run_count"));
        t.failCount = c.getInt(c.getColumnIndex("fail_count"));
        t.onlyIfImportant = c.getInt(c.getColumnIndex("only_if_important")) == 1;
        t.notify = c.getInt(c.getColumnIndex("notify")) == 1;

        int mi = c.getColumnIndex("model");
        t.model = mi >= 0 ? c.getString(mi) : null;
        int bi = c.getColumnIndex("base_url");
        t.baseUrl = bi >= 0 ? c.getString(bi) : null;
        int ki = c.getColumnIndex("api_key");
        t.apiKey = ki >= 0 ? c.getString(ki) : null;
        int ti = c.getColumnIndex("think_level");
        t.thinkLevel = ti >= 0 ? c.getInt(ti) : -1;
        if (t.model == null) t.model = "";
        if (t.baseUrl == null) t.baseUrl = "";
        if (t.apiKey == null) t.apiKey = "";
        t.createdAt = c.getLong(c.getColumnIndex("created_at"));
        return t;
    }
}
