package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** dsh_tasks / conversation_bindings 两张表的读写：派给电脑端的任务与手机会话绑定。 */
final class DshTaskStore {

    private final AppDatabase db;

    DshTaskStore(AppDatabase db) {
        this.db = db;
    }

    long insertTaskMessage(long conversationId, String requestId, String title) {
        ContentValues values = new ContentValues();
        values.put("role", "assistant");
        values.put("content", title == null ? "" : title);
        values.put("model", "dsh");
        values.put("conversation_id", conversationId);
        values.put("asst", 0);
        values.put("kind", AppDatabase.MSG_KIND_DSH_TASK);
        values.put("task_id", requestId);
        values.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("messages", null, values);
    }

    long findTaskMessageId(String requestId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("messages", new String[]{"id"},
                    "kind = ? AND task_id = ?",
                    new String[]{String.valueOf(AppDatabase.MSG_KIND_DSH_TASK), requestId},
                    null, null, "id ASC", "1");
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return -1L;
    }

    void createTask(String requestId, long conversationId, String title, String prompt) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("request_id", requestId);
        values.put("conversation_id", conversationId);
        values.put("title", title);
        values.put("prompt", prompt);
        values.put("status", "queued");
        values.put("created_at", now);
        values.put("updated_at", now);
        db.getWritableDatabase().insertWithOnConflict("dsh_tasks", null, values, SQLiteDatabase.CONFLICT_REPLACE);
    }

    void updateAccepted(String requestId, String dshTaskId, String sessionId) {
        ContentValues values = new ContentValues();
        values.put("dsh_task_id", dshTaskId);
        values.put("dsh_session_id", sessionId);
        values.put("status", "running");
        values.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("dsh_tasks", values, "request_id = ?", new String[]{requestId});
    }

    void updateProgress(String requestId, String preview) {
        ContentValues values = new ContentValues();
        values.put("status", "running");
        if (preview != null && !preview.trim().isEmpty()) values.put("result", preview);
        values.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("dsh_tasks", values,
                "request_id = ? AND status IN ('queued','running')", new String[]{requestId});
    }

    void finish(String requestId, String status, String text) {
        ContentValues values = new ContentValues();
        values.put("status", status);
        if ("error".equals(status)) values.put("error", text);
        else values.put("result", text);
        values.put("updated_at", System.currentTimeMillis());
        db.getWritableDatabase().update("dsh_tasks", values, "request_id = ?", new String[]{requestId});
    }

    AppDatabase.DshTask get(String requestId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("dsh_tasks", null, "request_id = ?",
                    new String[]{requestId}, null, null, null, "1");
            if (c.moveToNext()) return read(c);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    AppDatabase.DshTask latest(long conversationId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("dsh_tasks", null, "conversation_id = ?",
                    new String[]{String.valueOf(conversationId)}, null, null, "created_at DESC", "1");
            if (c.moveToNext()) return read(c);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    /** 进程重启后能补齐结果的任务（本机记录尚未结束的）。 */
    List<AppDatabase.DshTask> listUnfinished() {
        List<AppDatabase.DshTask> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("dsh_tasks", null,
                    "status IN ('queued','running')", null, null, null, "created_at ASC");
            while (c.moveToNext()) out.add(read(c));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    /** 断线重连后，用电脑端的 task.list 校准（能对上 dsh_task_id 的优先）。 */
    AppDatabase.DshTask findByServerId(String dshTaskId) {
        if (dshTaskId == null || dshTaskId.isEmpty()) return null;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("dsh_tasks", null, "dsh_task_id = ?",
                    new String[]{dshTaskId}, null, null, null, "1");
            if (c.moveToNext()) return read(c);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    void bindConversation(long conversationId, String sessionId, String title) {
        long now = System.currentTimeMillis();
        ContentValues values = new ContentValues();
        values.put("conversation_id", conversationId);
        values.put("dsh_session_id", sessionId);
        values.put("title", title);
        values.put("updated_at", now);
        if (getBinding(conversationId) == null) values.put("created_at", now);
        db.getWritableDatabase().insertWithOnConflict("conversation_bindings", null, values,
                SQLiteDatabase.CONFLICT_REPLACE);
    }

    AppDatabase.DshBinding getBinding(long conversationId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("conversation_bindings", null, "conversation_id = ?",
                    new String[]{String.valueOf(conversationId)}, null, null, null, "1");
            if (c.moveToNext()) {
                AppDatabase.DshBinding b = new AppDatabase.DshBinding();
                b.conversationId = c.getLong(c.getColumnIndexOrThrow("conversation_id"));
                b.sessionId = c.getString(c.getColumnIndexOrThrow("dsh_session_id"));
                int i = c.getColumnIndex("title");
                b.title = i >= 0 && !c.isNull(i) ? c.getString(i) : "";
                b.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                b.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
                return b;
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }

    void deleteConversationData(long conversationId) {
        String[] args = new String[]{String.valueOf(conversationId)};
        db.getWritableDatabase().delete("dsh_tasks", "conversation_id = ?", args);
        db.getWritableDatabase().delete("conversation_bindings", "conversation_id = ?", args);
    }

    private AppDatabase.DshTask read(Cursor c) {
        AppDatabase.DshTask t = new AppDatabase.DshTask();
        t.requestId = c.getString(c.getColumnIndexOrThrow("request_id"));
        int i = c.getColumnIndex("dsh_task_id");
        t.dshTaskId = i >= 0 && !c.isNull(i) ? c.getString(i) : null;
        i = c.getColumnIndex("dsh_session_id");
        t.sessionId = i >= 0 && !c.isNull(i) ? c.getString(i) : null;
        t.conversationId = c.getLong(c.getColumnIndexOrThrow("conversation_id"));
        i = c.getColumnIndex("title");
        t.title = i >= 0 && !c.isNull(i) ? c.getString(i) : "";
        i = c.getColumnIndex("prompt");
        t.prompt = i >= 0 && !c.isNull(i) ? c.getString(i) : "";
        t.status = c.getString(c.getColumnIndexOrThrow("status"));
        i = c.getColumnIndex("result");
        t.result = i >= 0 && !c.isNull(i) ? c.getString(i) : "";
        i = c.getColumnIndex("error");
        t.error = i >= 0 && !c.isNull(i) ? c.getString(i) : "";
        t.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        t.updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"));
        return t;
    }
}
