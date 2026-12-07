package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** messages 表与"会话"视图的读写：主对话、助手会话、分页、备注、FTS 同步。 */
final class MessageStore {

    private final AppDatabase db;

    MessageStore(AppDatabase db) {
        this.db = db;
    }

    List<AppDatabase.MessageItem> listRecentMessagesSince(long sinceId, int limit) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();

        Cursor cursor = db.getReadableDatabase().query(
                "messages", null, "id >= ?", new String[]{String.valueOf(sinceId)},
                null, null, "id DESC", String.valueOf(limit));
        while (cursor.moveToNext()) {
            result.add(new AppDatabase.MessageItem(
                    cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("role")),
                    cursor.getString(cursor.getColumnIndexOrThrow("content")),
                    cursor.getString(cursor.getColumnIndexOrThrow("audio_path")),
                    cursor.getLong(cursor.getColumnIndexOrThrow("created_at"))));
        }
        cursor.close();
        Collections.reverse(result);
        return result;
    }

    long insertMessage(String role, String content, String audioPath, String model,
                              int totalTokens, long conversationId) {
        return insertMessage(role, content, audioPath, model, totalTokens, conversationId, false);
    }

    long insertMessage(String role, String content, String audioPath, String model,
                              int totalTokens, long conversationId, boolean asst) {
        ContentValues values = new ContentValues();
        values.put("role", role);
        values.put("content", content);
        values.put("audio_path", audioPath);
        if (model != null && !model.trim().isEmpty()) values.put("model", model.trim());
        if (totalTokens > 0) values.put("total_tokens", totalTokens);
        values.put("conversation_id", conversationId);
        values.put("asst", asst ? 1 : 0);
        values.put("created_at", System.currentTimeMillis());
        long mid = db.getWritableDatabase().insert("messages", null, values);
        if (mid > 0 && db.ftsReady()) {
            ContentValues fts = new ContentValues();
            fts.put("rowid", mid);
            fts.put("content", content);
            try { db.getWritableDatabase().insert("messages_fts", null, fts); } catch (Exception ignored) {}
        }
        return mid;
    }

    void updateAudioPath(long id, String path) {
        ContentValues values = new ContentValues();
        values.put("audio_path", path);
        db.getWritableDatabase().update("messages", values, "id=?", new String[]{String.valueOf(id)});
    }

    void updateMessageContent(long id, String content) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        db.getWritableDatabase().update("messages", values, "id=?", new String[]{String.valueOf(id)});
        if (!db.ftsReady()) return;
        try {
            db.getWritableDatabase().delete("messages_fts", "rowid=?", new String[]{String.valueOf(id)});
            ContentValues fts = new ContentValues();
            fts.put("rowid", id);
            fts.put("content", content);
            db.getWritableDatabase().insert("messages_fts", null, fts);
        } catch (Exception ignored) {}
    }
    List<AppDatabase.MessageItem> listMessages(int limit) {
        return listMessagesOrdered(limit, "id ASC");
    }

    List<AppDatabase.MessageItem> listRecentMessages(int limit) {
        return listMessagesOrdered(limit, "id DESC");
    }

    private List<AppDatabase.MessageItem> listMessagesOrdered(int limit, String order) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "messages", null, null, null, null, null, order, String.valueOf(limit));
        while (cursor.moveToNext()) {
            result.add(new AppDatabase.MessageItem(
                    cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("role")),
                    cursor.getString(cursor.getColumnIndexOrThrow("content")),
                    cursor.getString(cursor.getColumnIndexOrThrow("audio_path")),
                    cursor.getLong(cursor.getColumnIndexOrThrow("created_at"))));

            int mdlIdx = cursor.getColumnIndex("model");
            if (mdlIdx >= 0) result.get(result.size() - 1).model = cursor.getString(mdlIdx);
        }
        cursor.close();
        return result;
    }

    long getMaxMessageId() {
        Cursor cursor = db.getReadableDatabase().rawQuery("SELECT MAX(id) FROM messages", null);
        long maxId = 0;
        if (cursor.moveToFirst() && !cursor.isNull(0)) {
            maxId = cursor.getLong(0);
        }
        cursor.close();
        return maxId;
    }

    String getMessageRole(long id) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT role FROM messages WHERE id=?", new String[]{String.valueOf(id)});
        String role = null;
        if (c.moveToFirst()) role = c.getString(0);
        c.close();
        return role;
    }

    /**
     * 会话归属过滤。主对话与主动式助手可能共用同一个 conversation_id
     * （历史上主对话的 id 分配没有上限，长进了助手的 90 万号段），
     * 所以凡是按会话号读写的地方都必须带上这一条，否则两边互相看得见。
     */
    static String asstWhere(boolean assistant) {
        return assistant ? "COALESCE(asst,0)=1" : "COALESCE(asst,0)=0";
    }

    List<AppDatabase.MessageItem> listMessagesInConversation(long conversationId) {
        return listMessagesInConversation(conversationId, false);
    }

    List<AppDatabase.MessageItem> listMessagesInConversation(long conversationId, boolean assistant) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "messages", null, "conversation_id = ? AND " + asstWhere(assistant),
                new String[]{String.valueOf(conversationId)},
                null, null, "id ASC", null);
        while (cursor.moveToNext()) result.add(readMessageItem(cursor));
        cursor.close();
        return result;
    }

    List<AppDatabase.MessageItem> listRecentMessagesInConversation(long conversationId, int limit) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "messages", null, "conversation_id = ? AND " + asstWhere(false)
                        + " AND COALESCE(kind,0) = 0",
                new String[]{String.valueOf(conversationId)},
                null, null, "id DESC", String.valueOf(limit));
        while (cursor.moveToNext()) result.add(readMessageItem(cursor));
        cursor.close();
        Collections.reverse(result);
        return result;
    }

    List<AppDatabase.MessageItem> listMessagesInConversationBefore(long conversationId, long beforeId, int limit) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        if (limit <= 0) return result;
        String sel = "conversation_id = ? AND " + asstWhere(false);
        String[] args;
        if (beforeId > 0) {
            sel += " AND id < ?";
            args = new String[]{String.valueOf(conversationId), String.valueOf(beforeId)};
        } else {
            args = new String[]{String.valueOf(conversationId)};
        }
        Cursor cursor = db.getReadableDatabase().query(
                "messages", null, sel, args, null, null, "id DESC", String.valueOf(limit));
        while (cursor.moveToNext()) result.add(readMessageItem(cursor));
        cursor.close();
        Collections.reverse(result);
        return result;
    }

    int countMessagesInConversationBefore(long conversationId, long beforeId) {
        Cursor c = null;
        try {
            String sel = "conversation_id = ? AND " + asstWhere(false);
            String[] args;
            if (beforeId > 0) {
                sel += " AND id < ?";
                args = new String[]{String.valueOf(conversationId), String.valueOf(beforeId)};
            } else {
                args = new String[]{String.valueOf(conversationId)};
            }
            c = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM messages WHERE " + sel, args);
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0;
    }

    long lastUserMessageIdInConversation(long conversationId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("messages", new String[]{"id"},
                    "conversation_id = ? AND role = ? AND " + asstWhere(false),
                    new String[]{String.valueOf(conversationId), "user"},
                    null, null, "id DESC", "1");
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return -1L;
    }
    private AppDatabase.MessageItem readMessageItem(Cursor cursor) {
        AppDatabase.MessageItem item = new AppDatabase.MessageItem(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("role")),
                cursor.getString(cursor.getColumnIndexOrThrow("content")),
                cursor.getString(cursor.getColumnIndexOrThrow("audio_path")),
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")));
        int noteIdx = cursor.getColumnIndex("note");
        if (noteIdx >= 0 && !cursor.isNull(noteIdx)) item.note = cursor.getString(noteIdx);

        int modelIdx = cursor.getColumnIndex("model");
        if (modelIdx >= 0 && !cursor.isNull(modelIdx)) item.model = cursor.getString(modelIdx);

        int tokIdx = cursor.getColumnIndex("total_tokens");
        if (tokIdx >= 0 && !cursor.isNull(tokIdx)) item.totalTokens = cursor.getInt(tokIdx);

        int kindIdx = cursor.getColumnIndex("kind");
        if (kindIdx >= 0 && !cursor.isNull(kindIdx)) item.kind = cursor.getInt(kindIdx);
        int taskIdx = cursor.getColumnIndex("task_id");
        if (taskIdx >= 0 && !cursor.isNull(taskIdx)) item.taskId = cursor.getString(taskIdx);
        return item;
    }

    List<AppDatabase.ConversationSummary> listConversations() {
        return MessageConversations.listConversations(db);
    }

    // ===== 记忆整理（mem_done）=====

    /**
     * 某对话里"还没被记忆整理模型看过"的消息，按时间正序。
     * 只取用户和 AI 的正文，跳过 @@ 标记之类由调用方自己清洗。
     * 只取主对话侧（asst=0）—— 整理模型只负责主对话；助手面板的记忆由它自己的
     * 工具写 asst:* 三本，不进这条链路（用户 2026-10-13 定案）。
     */
    List<AppDatabase.MessageItem> listUnprocessedMessages(long conversationId, int limit) {
        List<AppDatabase.MessageItem> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, role, content, audio_path, created_at FROM messages"
                            + " WHERE conversation_id = ? AND " + asstWhere(false)
                            + " AND COALESCE(mem_done,0) = 0"
                            + " ORDER BY id ASC LIMIT ?",
                    new String[]{String.valueOf(conversationId), String.valueOf(limit)});
            while (c.moveToNext()) {
                out.add(new AppDatabase.MessageItem(c.getLong(0), c.getString(1), c.getString(2),
                        c.getString(3), c.getLong(4)));
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    /** 把一批消息标记为"已被记忆模型处理过"。整理成功后调用，失败不要调用（下次重扫）。 */
    void markMessagesProcessed(List<Long> ids) {
        if (ids == null || ids.isEmpty()) return;
        StringBuilder in = new StringBuilder();
        for (Long id : ids) {
            if (in.length() > 0) in.append(",");
            in.append(id);
        }
        try {
            db.getWritableDatabase().execSQL(
                    "UPDATE messages SET mem_done = 1 WHERE id IN (" + in + ")");
        } catch (Exception ignored) { }
    }

    /**
     * 某个对话**最新一条主对话消息**是否已被记忆模型处理过。
     * 历史列表的「记忆」小徽章用它决定显不显示。
     * 只看主对话侧：整理模型只处理主对话，助手面板的消息永远不会被打标。
     */
    boolean isLatestMessageProcessed(long conversationId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(mem_done,0) FROM messages WHERE conversation_id = ?"
                            + " AND " + asstWhere(false)
                            + " ORDER BY id DESC LIMIT 1",
                    new String[]{String.valueOf(conversationId)});
            return c.moveToFirst() && c.getInt(0) == 1;
        } catch (Exception ignored) {
            return false;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    /**
     * 还有未处理消息的对话 id 列表（给"全量扫描"和定时整理用）。
     * 只列主对话侧：助手面板的会话不进这个清单，全量扫描碰不到它（用户 2026-10-13 定案）。
     */
    List<Long> conversationsWithUnprocessed() {
        List<Long> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT DISTINCT conversation_id FROM messages"
                            + " WHERE conversation_id IS NOT NULL AND " + asstWhere(false)
                            + " AND COALESCE(mem_done,0) = 0"
                            + " ORDER BY conversation_id ASC", null);
            while (c.moveToNext()) out.add(c.getLong(0));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void deleteConversation(long conversationId) {
        String[] args = new String[]{String.valueOf(conversationId)};
        try {
            db.getWritableDatabase().execSQL(
                    "DELETE FROM messages_fts WHERE rowid IN (SELECT id FROM messages"
                            + " WHERE conversation_id = ? AND " + asstWhere(false) + ")",
                    args);
        } catch (Exception ignored) {}
        db.getWritableDatabase().delete("messages",
                "conversation_id = ? AND " + asstWhere(false), args);
        db.deleteDshConversationData(conversationId);
    }

    /** 主动式助手的会话列表（只含 asst=1 的对话），最新的在前。 */
    List<AppDatabase.ConversationSummary> listAssistantConversations() {
        return MessageConversations.listAssistantConversations(db);
    }

    /**
     * 助手的会话 id 分配：从 900001 起，避开主对话的 id 空间。
     * 这里取的是 90 万号段里**所有**已用过的会话号（不看 asst）：主对话历史上曾经
     * 分配进这个号段，只按 asst=1 取 MAX 会撞上已被主对话占用的会话号，
     * 表现就是"新建对话没反应，还是旧对话"。
     */
    long getFreshAssistantConversationId() {
        long next = 900001L;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT MAX(conversation_id) FROM messages WHERE conversation_id >= 900000", null);
            if (c.moveToFirst() && !c.isNull(0)) next = Math.max(next, c.getLong(0) + 1);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return next;
    }

    void deleteAssistantConversation(long conversationId) {
        String[] args = new String[]{String.valueOf(conversationId)};
        try {
            db.getWritableDatabase().execSQL(
                    "DELETE FROM messages_fts WHERE rowid IN (SELECT id FROM messages"
                            + " WHERE conversation_id = ? AND " + asstWhere(true) + ")",
                    args);
        } catch (Exception ignored) {}
        db.getWritableDatabase().delete("messages",
                "conversation_id = ? AND " + asstWhere(true), args);
    }

    void deleteMessagesInConversationFrom(long conversationId, long fromId) {
        deleteMessagesInConversationFrom(conversationId, fromId, false);
    }

    void deleteMessagesInConversationFrom(long conversationId, long fromId, boolean assistant) {
        Object[] args = new Object[]{conversationId, fromId};
        try {
            db.getWritableDatabase().execSQL(
                    "DELETE FROM messages_fts WHERE rowid IN"
                            + " (SELECT id FROM messages WHERE conversation_id = ? AND id >= ?"
                            + " AND " + asstWhere(assistant) + ")", args);
        } catch (Exception ignored) {}
        db.getWritableDatabase().delete("messages",
                "conversation_id = ? AND id >= ? AND " + asstWhere(assistant),
                new String[]{String.valueOf(conversationId), String.valueOf(fromId)});
    }

    void updateConversationNote(long conversationId, String note) {
        updateConversationNote(conversationId, note, false);
    }

    void updateConversationNote(long conversationId, String note, boolean assistant) {
        try {
            db.getWritableDatabase().execSQL(
                    "UPDATE messages SET note = ? WHERE id ="
                            + " (SELECT MIN(id) FROM messages WHERE conversation_id = ?"
                            + " AND " + asstWhere(assistant) + ")",
                    new Object[]{note, conversationId});
        } catch (Exception ignored) {}
    }

    /** 主对话的会话号：只在 90 万以下分配，90 万起是主动式助手的号段。 */
    long getFreshConversationId() {
        long next = 1;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT MAX(v) FROM (SELECT MAX(id) AS v FROM messages WHERE " + asstWhere(false)
                            + " UNION ALL SELECT MAX(conversation_id) AS v FROM messages WHERE "
                            + asstWhere(false) + " AND conversation_id < 900000)", null);
            if (c.moveToFirst() && !c.isNull(0)) next = c.getLong(0) + 1;
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        if (next >= 900000L) {
            // 消息行数逼近 90 万时 MAX(id) 会顶进助手号段，退回只用会话号推导
            next = 1;
            Cursor c2 = null;
            try {
                c2 = db.getReadableDatabase().rawQuery(
                        "SELECT MAX(conversation_id) FROM messages WHERE " + asstWhere(false)
                                + " AND conversation_id < 900000", null);
                if (c2.moveToFirst() && !c2.isNull(0)) next = c2.getLong(0) + 1;
            } catch (Exception ignored) {
            } finally {
                if (c2 != null) try { c2.close(); } catch (Exception ignored) { }
            }
        }
        return next;
    }

    int backfillConversationIds(List<long[]> ranges) {
        int total = 0;
        SQLiteDatabase d = db.getWritableDatabase();
        d.beginTransaction();
        try {
            if (ranges != null) {
                for (long[] r : ranges) {
                    if (r == null || r.length < 3) continue;
                    ContentValues v = new ContentValues();
                    v.put("conversation_id", r[0]);
                    total += d.update("messages", v, "conversation_id IS NULL AND id >= ? AND id <= ?",
                            new String[]{String.valueOf(r[1]), String.valueOf(r[2])});
                }
            }

            ContentValues v0 = new ContentValues();
            v0.put("conversation_id", 0L);
            total += d.update("messages", v0, "conversation_id IS NULL", null);
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return total;
    }

    int backfillProfileStore() {
        return 0;
    }

    int countMessagesWithoutConversation() {
        return DbCount.query(db,
                "SELECT COUNT(*) FROM messages WHERE conversation_id IS NULL AND COALESCE(asst,0)=0", null);
    }

    List<AppDatabase.MessageItem> searchMessages(String query, int limit) {
        return MessageSearch.search(db, query, limit, false);
    }

    List<AppDatabase.MessageItem> searchMessages(String query, int limit, boolean includeAssistantSide) {
        return MessageSearch.search(db, query, limit, includeAssistantSide);
    }
}
