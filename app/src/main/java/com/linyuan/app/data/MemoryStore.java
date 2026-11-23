package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.linyuan.app.perception.MemoryDim;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** memories / entities 两张表的读写：记忆条目、嵌入、归档、迁移与实体。 */
final class MemoryStore {

    private final AppDatabase db;

    MemoryStore(AppDatabase db) {
        this.db = db;
    }

    java.util.Map<Long, AppDatabase.MemoryItem> getMemoriesByIds(java.util.Collection<Long> ids) {
        java.util.Map<Long, AppDatabase.MemoryItem> out = new java.util.HashMap<>();
        if (ids == null || ids.isEmpty()) return out;
        StringBuilder ph = new StringBuilder();
        java.util.List<String> args = new ArrayList<>();
        for (Long id : ids) {
            if (id == null) continue;
            if (ph.length() > 0) ph.append(',');
            ph.append('?');
            args.add(String.valueOf(id));
        }
        if (ph.length() == 0) return out;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("memories", null, "id IN (" + ph + ")",
                    args.toArray(new String[0]), null, null, null, null);
            while (c.moveToNext()) {
                AppDatabase.MemoryItem m = cursorToMemoryItem(c);
                if (m != null) out.put(m.id, m);
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    long insertMemory(String content, String category) {
        return insertMemory(content, category, null, 0.5);
    }

    long insertMemory(String content, String category, byte[] embedding, double importance) {
        return insertMemory(content, category, embedding, importance, null);
    }

    long insertMemory(String content, String category, byte[] embedding, double importance, String store) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        values.put("category", category == null ? "其他" : category);
        values.put("pinned", 0);
        values.put("created_at", System.currentTimeMillis());
        if (embedding != null) values.put("embedding", embedding);
        values.put("importance", importance);
        values.put("store", store == null ? autoStoreFor(category) : store);
        long id = db.getWritableDatabase().insert("memories", null, values);
        if (id > 0 && db.ftsReady()) {
            ContentValues fts = new ContentValues();
            fts.put("rowid", id);
            fts.put("content", content);
            fts.put("category", category == null ? "其他" : category);
            try { db.getWritableDatabase().insert("memories_fts", null, fts); } catch (Exception ignored) {}
        }
        return id;
    }

    private static String autoStoreFor(String category) {
        return "memory";
    }

    void updateMemoryEmbedding(long id, byte[] embedding) {
        ContentValues values = new ContentValues();
        values.put("embedding", embedding);
        db.getWritableDatabase().update("memories", values, "id=?", new String[]{String.valueOf(id)});
    }

    List<AppDatabase.MemoryItem> listMemoriesWithoutEmbedding(int limit) {
        List<AppDatabase.MemoryItem> result = new ArrayList<>();
        Cursor cursor = null;
        try {
            cursor = db.getReadableDatabase().query("memories", null,
                    "COALESCE(archived,0)=0 AND embedding IS NULL",
                    null, null, null, "created_at DESC",
                    String.valueOf(Math.max(1, limit)));
            while (cursor.moveToNext()) result.add(cursorToMemoryItem(cursor));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", MemoryStoreText.embeddingListFailed(e.getMessage()));
        } finally {
            if (cursor != null) try { cursor.close(); } catch (Exception ignored) { }
        }
        return result;
    }

    int countMemoriesWithoutEmbedding() {
        Cursor cursor = null;
        try {
            cursor = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM memories WHERE COALESCE(archived,0)=0 AND embedding IS NULL", null);
            if (cursor.moveToFirst()) return cursor.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (cursor != null) try { cursor.close(); } catch (Exception ignored) { }
        }
        return 0;
    }

    private AppDatabase.MemoryItem cursorToMemoryItem(Cursor cursor) {
        int embIdx = cursor.getColumnIndex("embedding");
        int impIdx = cursor.getColumnIndex("importance");
        int storeIdx = cursor.getColumnIndex("store");
        return new AppDatabase.MemoryItem(
                cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                cursor.getString(cursor.getColumnIndexOrThrow("content")),
                cursor.getString(cursor.getColumnIndexOrThrow("category")),
                cursor.getInt(cursor.getColumnIndexOrThrow("pinned")) == 1,
                cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                cursor.getLong(cursor.getColumnIndexOrThrow("last_used_at")),
                cursor.getInt(cursor.getColumnIndexOrThrow("use_count")),
                embIdx >= 0 && !cursor.isNull(embIdx) ? cursor.getBlob(embIdx) : null,
                impIdx >= 0 && !cursor.isNull(impIdx) ? cursor.getDouble(impIdx) : 0.5,
                storeIdx >= 0 && !cursor.isNull(storeIdx) ? cursor.getString(storeIdx) : null);
    }

    List<AppDatabase.MemoryItem> listMemories(String query, boolean pinnedOnly, int limit) {
        return listMemoriesFiltered(query, pinnedOnly, null, limit);
    }

    int migrateUserDimToLongTerm() {
        SQLiteDatabase d = db.getWritableDatabase();
        int moved = 0;
        d.beginTransaction();
        try {
            Cursor c = d.rawQuery(
                    "SELECT id, COALESCE(category,'') FROM memories "
                            + "WHERE COALESCE(store,'memory')='user' OR (COALESCE(store,'memory')='memory' "
                            + "AND COALESCE(category,'') IN ('画像','工作','经验'))", null);
            List<long[]> ids = new ArrayList<>();
            List<String> cats = new ArrayList<>();
            while (c.moveToNext()) {
                ids.add(new long[]{c.getLong(0)});
                cats.add(c.getString(1));
            }
            c.close();
            for (int i = 0; i < ids.size(); i++) {
                ContentValues v = new ContentValues();
                v.put("store", "memory");
                v.put("category", MemoryDim.normalizeUser(cats.get(i)));
                d.update("memories", v, "id=?", new String[]{String.valueOf(ids.get(i)[0])});
                moved++;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return moved;
    }

    int migrateSelfDim() {
        SQLiteDatabase d = db.getWritableDatabase();
        int moved = 0;
        d.beginTransaction();
        try {
            Cursor c = d.rawQuery(
                    "SELECT id FROM memories WHERE COALESCE(category,'')='自述'", null);
            List<Long> ids = new ArrayList<>();
            while (c.moveToNext()) ids.add(c.getLong(0));
            c.close();
            for (Long id : ids) {
                ContentValues v = new ContentValues();
                v.put("category", "身份");
                d.update("memories", v, "id=?", new String[]{String.valueOf(id)});
                moved++;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return moved;
    }

    /**
     * 把**错落进用户记忆的自述条目**归位到 store='self'。
     *
     * <p>成因：MemoryConsolidator 落库时漏传模型的 store 判定，4 参 insertMemory 走
     * autoStoreFor() 兜底恒定返回 "memory"，于是"关于你自己"的内容全进了用户记忆池，
     * 提示词里那块"你自己的笔记"永远是空的（2026-10-13 修复代码，这里补历史数据）。
     *
     * <p>判据只认**无歧义**的自述维度名：成长/关系/世界观/好奇/创意/价值/情感/预测/存在。
     * 这 9 个在用户侧不可达 —— normalizeUser() 会把它们全部映射成"笔记"，不可能被写成 category；
     * "身份"两边同名（既可能是用户身份也可能是它自己的身份），无法判断，**不动**。
     * 只动 store='memory' 的行，asst:* 与 user 一概不碰。
     */
    int migrateMisstoredSelfMemories() {
        int moved = 0;
        SQLiteDatabase d = db.getWritableDatabase();
        String[] selfOnly = {"成长", "关系", "世界观", "好奇", "创意", "价值", "情感", "预测", "存在"};
        StringBuilder ph = new StringBuilder();
        for (String s : selfOnly) {
            if (ph.length() > 0) ph.append(',');
            ph.append('?');
        }
        d.beginTransaction();
        try {
            List<Long> ids = new ArrayList<>();
            Cursor c = d.rawQuery(
                    "SELECT id FROM memories WHERE COALESCE(store,'memory')='memory'"
                            + " AND COALESCE(category,'') IN (" + ph + ")", selfOnly);
            while (c.moveToNext()) ids.add(c.getLong(0));
            c.close();
            for (Long id : ids) {
                ContentValues v = new ContentValues();
                v.put("store", "self");
                d.update("memories", v, "id=?", new String[]{String.valueOf(id)});
                moved++;
            }
            d.setTransactionSuccessful();
        } finally {
            d.endTransaction();
        }
        return moved;
    }

    List<AppDatabase.MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store, int limit) {
        return listMemoriesFiltered(query, pinnedOnly, store, limit, false);
    }

    List<AppDatabase.MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store,
                                                 int limit, boolean assistantOnly) {
        return listMemoriesFiltered(query, pinnedOnly, store, null, limit, assistantOnly);
    }

    List<AppDatabase.MemoryItem> listMemoriesFiltered(String query, boolean pinnedOnly, String store,
                                                 String category, int limit, boolean assistantOnly) {
        List<AppDatabase.MemoryItem> result = new ArrayList<>();
        boolean useFts = query != null && !query.trim().isEmpty() && db.ftsReady();
        if (useFts) {
            try {
                String ftsQuery = query.trim();
                StringBuilder sql = new StringBuilder(
                        "SELECT m.* FROM memories m JOIN memories_fts f ON m.id = f.rowid WHERE memories_fts MATCH ?");
                List<String> args = new ArrayList<>();
                args.add(ftsQuery + "*");
                sql.append(" AND COALESCE(m.archived,0)=0");
                sql.append(storeClassWhere("m", assistantOnly));
                if (store != null) { sql.append(" AND COALESCE(m.store,'memory') = ?"); args.add(store); }
                if (category != null) { sql.append(" AND COALESCE(m.category,'') = ?"); args.add(category); }
                if (pinnedOnly) { sql.append(" AND m.pinned = 1"); }
                sql.append(" ORDER BY m.created_at DESC LIMIT ?");
                args.add(String.valueOf(limit));
                Cursor cursor = db.getReadableDatabase().rawQuery(sql.toString(), args.toArray(new String[0]));
                while (cursor.moveToNext()) result.add(cursorToMemoryItem(cursor));
                cursor.close();
                return result;
            } catch (Exception e) {

            }
        }
        StringBuilder where = new StringBuilder("COALESCE(archived,0)=0");
        List<String> args = new ArrayList<>();
        where.append(storeClassWhere("", assistantOnly));
        if (query != null && !query.trim().isEmpty()) {
            where.append(" AND content LIKE ?");
            args.add("%" + query.trim() + "%");
        }
        if (store != null) {
            where.append(" AND COALESCE(store,'memory') = ?");
            args.add(store);
        }
        if (category != null) {
            where.append(" AND COALESCE(category,'') = ?");
            args.add(category);
        }
        if (pinnedOnly) {
            where.append(" AND pinned = 1");
        }
        Cursor cursor = db.getReadableDatabase().query(
                "memories", null, where.toString(),
                args.toArray(new String[0]),
                null, null, "created_at DESC", String.valueOf(limit));
        while (cursor.moveToNext()) {
            result.add(cursorToMemoryItem(cursor));
        }
        cursor.close();
        return result;
    }

    private static String storeClassWhere(String alias, boolean assistantOnly) {
        String col = "COALESCE(" + (alias == null || alias.isEmpty() ? "" : alias + ".") + "store,'memory')";

        return assistantOnly
                ? " AND " + col + " LIKE 'asst:%'"
                : " AND " + col + " NOT LIKE 'asst:%'";
    }

    List<AppDatabase.MemoryItem> listAllMemoriesWithEmbeddings(int limit) {
        return listAllMemoriesWithEmbeddings(limit, false);
    }

    List<AppDatabase.MemoryItem> listAllMemoriesWithEmbeddings(int limit, boolean assistantOnly) {
        List<AppDatabase.MemoryItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "memories", null,
                "COALESCE(archived,0)=0" + storeClassWhere("", assistantOnly), null, null, null,
                "created_at DESC", String.valueOf(limit));
        while (cursor.moveToNext()) {
            result.add(cursorToMemoryItem(cursor));
        }
        cursor.close();
        return result;
    }

    AppDatabase.MemoryItem getMemory(long id) {
        Cursor c = db.getReadableDatabase().query("memories", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null);
        AppDatabase.MemoryItem m = c.moveToFirst() ? cursorToMemoryItem(c) : null;
        c.close();
        return m;
    }

    void touchMemory(long id) {
        SQLiteDatabase wdb = db.getWritableDatabase();
        wdb.execSQL("UPDATE memories SET last_used_at = ?, use_count = use_count + 1 WHERE id = ?",
                new Object[]{System.currentTimeMillis(), id});
    }

    List<AppDatabase.MemoryItem> listOldestMemories(int count) {
        List<AppDatabase.MemoryItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "memories", null, "pinned = 0", null, null, null,
                "last_used_at ASC, created_at ASC", String.valueOf(count));
        while (cursor.moveToNext()) {
            result.add(cursorToMemoryItem(cursor));
        }
        cursor.close();
        return result;
    }

    int countMemories() {
        Cursor cursor = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM memories", null);
        int count = 0;
        if (cursor.moveToFirst()) count = cursor.getInt(0);
        cursor.close();
        return count;
    }

    void togglePin(long id, boolean pinned) {
        ContentValues values = new ContentValues();
        values.put("pinned", pinned ? 1 : 0);
        db.getWritableDatabase().update("memories", values, "id=?", new String[]{String.valueOf(id)});
    }

    void deleteMemory(long id) {
        db.getWritableDatabase().delete("memories", "id=?", new String[]{String.valueOf(id)});
        try { db.getWritableDatabase().delete("memories_fts", "rowid=?", new String[]{String.valueOf(id)}); } catch (Exception ignored) {}
    }

    long upsertEntity(String name, String type, String attributes) {
        Cursor cursor = db.getReadableDatabase().query(
                "entities", null, "name = ?", new String[]{name}, null, null, null);
        long existingId = -1;
        if (cursor.moveToFirst()) {
            existingId = cursor.getLong(cursor.getColumnIndexOrThrow("id"));
        }
        cursor.close();
        ContentValues values = new ContentValues();
        values.put("name", name);
        values.put("type", type);
        values.put("attributes", attributes);
        if (existingId > 0) {
            db.getWritableDatabase().update("entities", values, "id=?", new String[]{String.valueOf(existingId)});
            return existingId;
        } else {
            values.put("created_at", System.currentTimeMillis());
            return db.getWritableDatabase().insert("entities", null, values);
        }
    }

    List<AppDatabase.EntityItem> listEntities(int limit) {
        List<AppDatabase.EntityItem> result = new ArrayList<>();

        Cursor cursor = db.getReadableDatabase().rawQuery(
                "SELECT * FROM entities ORDER BY MAX(created_at, COALESCE(last_used_at, 0)) DESC LIMIT ?",
                new String[]{String.valueOf(limit)});
        while (cursor.moveToNext()) {
            result.add(new AppDatabase.EntityItem(
                    cursor.getLong(cursor.getColumnIndexOrThrow("id")),
                    cursor.getString(cursor.getColumnIndexOrThrow("name")),
                    cursor.getString(cursor.getColumnIndexOrThrow("type")),
                    cursor.getString(cursor.getColumnIndexOrThrow("attributes")),
                    cursor.getLong(cursor.getColumnIndexOrThrow("created_at")),
                    cursor.getLong(cursor.getColumnIndexOrThrow("last_used_at")),
                    cursor.getInt(cursor.getColumnIndexOrThrow("use_count"))));
        }
        cursor.close();
        return result;
    }

    void touchEntity(long id) {
        db.getWritableDatabase().execSQL("UPDATE entities SET last_used_at = ?, use_count = use_count + 1 WHERE id = ?",
                new Object[]{System.currentTimeMillis(), id});
    }

    List<AppDatabase.MemoryItem> listMemoriesByStore(String store) {
        List<AppDatabase.MemoryItem> result = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "memories", null, "COALESCE(store,'memory') = ? AND COALESCE(archived,0)=0",
                new String[]{store}, null, null, "pinned DESC, created_at DESC", null);
        while (cursor.moveToNext()) result.add(cursorToMemoryItem(cursor));
        cursor.close();
        return result;
    }

    void setMemoryArchived(long id, boolean archived) {
        ContentValues v = new ContentValues();
        v.put("archived", archived ? 1 : 0);
        db.getWritableDatabase().update("memories", v, "id=?", new String[]{String.valueOf(id)});
    }

    void reassignMemoryStore(long id, String store, String category) {
        ContentValues v = new ContentValues();
        v.put("store", store);
        if (category != null && !category.trim().isEmpty()) v.put("category", category.trim());
        db.getWritableDatabase().update("memories", v, "id=?", new String[]{String.valueOf(id)});
    }

    int restoreRecentlyArchived(long newerThanMs) {
        try {
            int before = countArchivedMemories();
            db.getWritableDatabase().execSQL(
                    "UPDATE memories SET archived=0 "
                            + "WHERE COALESCE(archived,0)=1 "
                            + "AND MAX(created_at, COALESCE(last_used_at,0)) >= ?",
                    new Object[]{newerThanMs});
            return before - countArchivedMemories();
        } catch (Exception e) {
            android.util.Log.w("VC_MEM", MemoryStoreText.restoreArchivedFailed(e.getMessage()));
            return 0;
        }
    }

    List<AppDatabase.MemoryItem> listArchivedMemories(int limit) {
        return listArchivedMemories(limit, false);
    }

    List<AppDatabase.MemoryItem> listArchivedMemories(int limit, boolean assistantOnly) {
        List<AppDatabase.MemoryItem> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("memories", null,
                "COALESCE(archived,0)=1" + storeClassWhere("", assistantOnly),
                null, null, null, "created_at DESC", String.valueOf(limit));
        while (c.moveToNext()) out.add(cursorToMemoryItem(c));
        c.close();
        return out;
    }

    int countArchivedMemories() {
        return countArchivedMemories(false);
    }

    int countArchivedMemories(boolean assistantOnly) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM memories WHERE COALESCE(archived,0)=1" + storeClassWhere("", assistantOnly), null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }

    List<AppDatabase.MemoryItem> findArchiveCandidates(long olderThanMs, int minUseCount, int limit) {
        return findArchiveCandidates(olderThanMs, minUseCount, limit, false);
    }

    List<AppDatabase.MemoryItem> findArchiveCandidates(long olderThanMs, int minUseCount, int limit,
                                                 boolean assistantOnly) {
        List<AppDatabase.MemoryItem> out = new ArrayList<>();
        long cutoff = System.currentTimeMillis() - olderThanMs;

        Cursor c = db.getReadableDatabase().query("memories", null,
                "COALESCE(pinned,0)=0 AND COALESCE(archived,0)=0 AND COALESCE(use_count,0)<=? "
                        + "AND COALESCE(store,'memory') <> ? "
                        + storeClassWhere("", assistantOnly)
                        + " AND MAX(created_at, COALESCE(last_used_at,0)) < ?",
                new String[]{String.valueOf(minUseCount), assistantOnly ? "asst:self" : "self", String.valueOf(cutoff)},
                null, null, "MAX(created_at, COALESCE(last_used_at,0)) ASC", String.valueOf(limit));
        while (c.moveToNext()) out.add(cursorToMemoryItem(c));
        c.close();
        return out;
    }

    long insertMemoryStore(String content, String category, String store) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        values.put("category", category == null ? "其他" : category);
        values.put("pinned", 0);
        values.put("created_at", System.currentTimeMillis());
        values.put("importance", 0.5);
        values.put("store", store == null ? "memory" : store);
        long id = db.getWritableDatabase().insert("memories", null, values);
        if (id > 0 && db.ftsReady()) {
            ContentValues fts = new ContentValues();
            fts.put("rowid", id);
            fts.put("content", content);
            fts.put("category", category == null ? "其他" : category);
            try { db.getWritableDatabase().insert("memories_fts", null, fts); } catch (Exception ignored) {}
        }
        return id;
    }

    List<Long> findMemoryIdsBySubstring(String store, String sub) {
        List<Long> ids = new ArrayList<>();
        Cursor cursor = db.getReadableDatabase().query(
                "memories", new String[]{"id"}, "COALESCE(store,'memory') = ? AND content LIKE ?",
                new String[]{store, "%" + sub + "%"}, null, null, "created_at DESC", null);
        while (cursor.moveToNext()) ids.add(cursor.getLong(0));
        cursor.close();
        return ids;
    }

    void updateMemoryContent(long id, String content) {
        ContentValues values = new ContentValues();
        values.put("content", content);
        db.getWritableDatabase().update("memories", values, "id=?", new String[]{String.valueOf(id)});
        try {
            ContentValues fts = new ContentValues();
            fts.put("content", content);
            if (db.ftsReady()) db.getWritableDatabase().update("memories_fts", fts, "rowid=?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) {}
    }

}
