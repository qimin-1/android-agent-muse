package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** knowledge 表的读写：知识库切块、文档元信息与检索。 */
final class KnowledgeStore {

    private final AppDatabase db;

    KnowledgeStore(AppDatabase db) {
        this.db = db;
    }

    long insertKnowledgeChunk(String title, String chunk, String source, int chunkIndex, byte[] embedding) {
        return insertKnowledgeChunk(title, chunk, source, chunkIndex, embedding, 0L);
    }

    /** sentAt = 用户发送这份文档的时间（0 = 没给，退回入库时间）。 */
    long insertKnowledgeChunk(String title, String chunk, String source, int chunkIndex,
                                     byte[] embedding, long sentAt) {
        ContentValues values = new ContentValues();
        values.put("title", title);
        values.put("chunk", chunk);
        values.put("source", source);
        values.put("chunk_index", chunkIndex);
        values.put("embedding", embedding);
        values.put("created_at", System.currentTimeMillis());
        if (sentAt > 0) values.put("sent_at", sentAt);
        long id = db.getWritableDatabase().insert("knowledge", null, values);
        if (id > 0 && db.ftsReady()) {
            try {
                ContentValues fts = new ContentValues();
                fts.put("rowid", id);
                fts.put("chunk", chunk);
                db.getWritableDatabase().insert("knowledge_fts", null, fts);
            } catch (Exception ignored) {}
        }
        return id;
    }

    /**
     * 回填某份文档的"发送时间"（2026-10-17）。
     *
     * <p>只动 sent_at 还是 0 的行；已经有值的不覆盖（同一份文档被助手回显过时，
     * 早的那条会先命中，正好是用户真正发送的那次）。由 MainActivity 的后台一次性任务驱动。
     */
    int setKnowledgeSentAtByTitle(String title, long sentAt) {
        if (title == null || title.trim().isEmpty() || sentAt <= 0) return 0;
        ContentValues cv = new ContentValues();
        cv.put("sent_at", sentAt);
        try {
            return db.getWritableDatabase().update("knowledge", cv,
                    "title = ? AND COALESCE(sent_at,0) = 0", new String[]{title});
        } catch (Exception e) {
            android.util.Log.w("VC_DOC", KnowledgeStoreText.backfillSentAtFailed(e.getMessage()));
            return 0;
        }
    }

    /**
     * 列名固定，**不 SELECT embedding**（2026-10-17 修）。
     *
     * <p>原来传 null = SELECT 所有列，会把 4096 字节的向量 blob 一起拖出来：
     * 1000 行 ≈ 4.42 MB，超过 CursorWindow 的 2 MB 上限 → 抛异常 → 文档库页签显示"还没有文档"。
     */
    private static final String[] KNOWLEDGE_LIST_COLS = {
            "id", "title", "chunk", "source", "chunk_index", "created_at"};

    List<AppDatabase.KnowledgeItem> listKnowledgeChunks(int limit) {
        List<AppDatabase.KnowledgeItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "knowledge", KNOWLEDGE_LIST_COLS, null, null, null, null,
                "created_at DESC, id DESC", String.valueOf(limit));
        while (cursor.moveToNext()) {
            result.add(cursorToKnowledgeItem(cursor));
        }
        cursor.close();
        return result;
    }

    // ================= 日记（2026-10-17 用户需求）=================
    // 用户自己讲述的经历 → 主对话整理成文 → 存在这里，文档库「日记」页签里看。

    /** 日记列表用得上的元信息（不拖正文）。 */
    /** 一份文档在列表里需要的元信息：标题 + 块数 + 最早入库时间。 */
    /**
     * 知识库文档列表（按标题聚合，2026-10-17 新增）。
     *
     * <p>为什么不用 {@link #listKnowledgeChunks}：那个是"取最近 N 块"，块数一多（1077 块）
     * 就会把最早的文档整份切掉（实测 9-25 那份 15 块 + 病情咨询组 62 块被截掉）。
     * 列表只要"每份文档几块、什么时候入库"，交给 SQL 聚合，多少块都不会漏。
     */
    List<AppDatabase.KnowledgeDocMeta> listKnowledgeDocs() {
        List<AppDatabase.KnowledgeDocMeta> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT title, COUNT(*) AS n, MIN(created_at) AS t,"
                            + " MIN(CASE WHEN COALESCE(sent_at,0) > 0 THEN sent_at ELSE created_at END) AS s"
                            + " FROM knowledge GROUP BY title"
                            + " ORDER BY s DESC, title ASC", null);
            while (c.moveToNext()) {
                AppDatabase.KnowledgeDocMeta m = new AppDatabase.KnowledgeDocMeta();
                String t = c.getString(0);
                m.title = (t == null || t.trim().isEmpty()) ? com.linyuan.app.core.ImportStatusText.unnamedDocument() : t;
                m.chunks = c.getInt(1);
                m.createdAt = c.getLong(2);
                m.sentAt = c.getLong(3);
                out.add(m);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DOC", KnowledgeStoreText.listFailed(e.getMessage()));
        } finally {
            if (c != null) { try { c.close(); } catch (Exception ignored) { } }
        }
        return out;
    }

    /** 同一张表同一类坑：导出全文用，同样不拖 embedding（2026-10-17 修）。 */
    List<AppDatabase.KnowledgeItem> listKnowledgeByTitle(String title) {
        List<AppDatabase.KnowledgeItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "knowledge", KNOWLEDGE_LIST_COLS, "title = ?", new String[]{title == null ? "" : title},
                null, null, "chunk_index ASC", null);
        while (cursor.moveToNext()) {
            result.add(cursorToKnowledgeItem(cursor));
        }
        cursor.close();
        return result;
    }

    List<AppDatabase.KnowledgeItem> listKnowledgeWithEmbeddings(int limit) {
        List<AppDatabase.KnowledgeItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "knowledge", null, null, null, null, null, "created_at DESC, id DESC", String.valueOf(limit));
        while (cursor.moveToNext()) {
            result.add(cursorToKnowledgeItem(cursor));
        }
        cursor.close();
        return result;
    }

    List<AppDatabase.KnowledgeItem> searchKnowledgeLike(String query, int limit) {
        List<AppDatabase.KnowledgeItem> result = new ArrayList<>();
        String q = query == null ? "" : query.trim();
        if (q.isEmpty()) return result;

        java.util.LinkedHashSet<String> terms = new java.util.LinkedHashSet<>();
        terms.add(q);

        String clean = q.replaceAll("[\\p{P}\\p{S}\\s]+", "");
        for (int n = 4; n >= 2; n--) {
            for (int i = 0; i + n <= clean.length(); i++) {
                terms.add(clean.substring(i, i + n));
            }
        }

        java.util.List<String> termList = new ArrayList<>();
        int max = 60;
        for (String t : terms) {
            if (t.length() < 2) continue;
            termList.add(t);
            if (termList.size() >= max) break;
        }
        if (termList.isEmpty()) return result;

        java.util.LinkedHashMap<Long, Integer> score = new java.util.LinkedHashMap<>();
        java.util.HashMap<Long, AppDatabase.KnowledgeItem> byId = new java.util.HashMap<>();
        for (String t : termList) {
            Cursor c = db.getReadableDatabase().query(
                    "knowledge", null, "chunk LIKE ?",
                    new String[]{"%" + t + "%"}, null, null, "created_at DESC, id DESC", "20");
            while (c.moveToNext()) {
                AppDatabase.KnowledgeItem it = cursorToKnowledgeItem(c);
                byId.put(it.id, it);
                Integer old = score.get(it.id);

                score.put(it.id, (old == null ? 0 : old) + t.length() * t.length());
            }
            c.close();
        }
        if (byId.isEmpty()) return result;

        java.util.List<Long> ids = new ArrayList<>(score.keySet());
        ids.sort((a, b) -> Integer.compare(score.get(b), score.get(a)));
        for (int i = 0; i < Math.min(limit, ids.size()); i++) {
            result.add(byId.get(ids.get(i)));
        }
        return result;
    }

    int countKnowledge() {
        Cursor cursor = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM knowledge", null);
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    List<AppDatabase.MessageItem> listMessagesWithDocMarker(int limit) {
        List<AppDatabase.MessageItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "messages", null, "content LIKE ?",
                new String[]{"%@@DOC:%"}, null, null, "id ASC", String.valueOf(limit));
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

    int countKnowledgeTitles() {
        Cursor cursor = db.getReadableDatabase().rawQuery("SELECT COUNT(DISTINCT title) FROM knowledge", null);
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    void deleteKnowledgeByTitle(String title) {
        List<Long> ids = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "knowledge", new String[]{"id"}, "title = ?", new String[]{title == null ? "" : title},
                null, null, null, null);
        while (cursor.moveToNext()) ids.add(cursor.getLong(0));
        cursor.close();
        for (Long id : ids) {
            db.getWritableDatabase().delete("knowledge", "id=?", new String[]{String.valueOf(id)});
            try { db.getWritableDatabase().delete("knowledge_fts", "rowid=?", new String[]{String.valueOf(id)}); } catch (Exception ignored) {}
        }
    }

    void clearKnowledge() {
        db.getWritableDatabase().delete("knowledge", null, null);
        try { db.getWritableDatabase().delete("knowledge_fts", null, null); } catch (Exception ignored) {}
    }

    private AppDatabase.KnowledgeItem cursorToKnowledgeItem(Cursor cursor) {
        int embIdx = cursor.getColumnIndex("embedding");
        return new AppDatabase.KnowledgeItem(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("title")),
                cursor.getString(cursor.getColumnIndexOrThrow("chunk")),
                cursor.getString(cursor.getColumnIndexOrThrow("source")),
                cursor.getInt(cursor.getColumnIndexOrThrow("chunk_index")),
                embIdx >= 0 && !cursor.isNull(embIdx) ? cursor.getBlob(embIdx) : null,
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")));
    }


}
