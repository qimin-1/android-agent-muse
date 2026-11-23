package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

import com.linyuan.app.ai.AiClient;

/** gm_agent_memory（角色结论记忆）与 gm_material_pool（群资料池）的读写。 */
final class GmPoolStore {

    private final AppDatabase db;

    GmPoolStore(AppDatabase db) {
        this.db = db;
    }

    AppDatabase.GmAgentMemory getGmAgentMemory(long roomId, long memberId) {
        AppDatabase.GmAgentMemory out = new AppDatabase.GmAgentMemory();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT content, drop_raw FROM gm_agent_memory WHERE room_id=? AND member_id=?",
                    new String[]{String.valueOf(roomId), String.valueOf(memberId)});
            if (c.moveToFirst()) {
                String s = c.getString(0);
                out.content = s == null ? "" : s;
                out.dropRaw = c.getInt(1) == 1;
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmPoolStoreText.agentMemoryGetFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    boolean setGmAgentMemory(long roomId, long memberId, String content, boolean dropRaw) {
        try {
            String c = content == null ? "" : content;
            int tok = AiClient.estimateTokensText(c);
            if (tok > AiClient.TOOLS_DETAIL_TOKEN_CAP) {
                android.util.Log.w("VC_DB", GmPoolStoreText.overQuota(tok,
                        AiClient.TOOLS_DETAIL_TOKEN_CAP));
                return false;
            }
            ContentValues v = new ContentValues();
            v.put("room_id", roomId);
            v.put("member_id", memberId);
            v.put("content", c);
            v.put("drop_raw", dropRaw ? 1 : 0);
            v.put("updated_at", System.currentTimeMillis());
            db.getWritableDatabase().insertWithOnConflict("gm_agent_memory", null, v,
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
            return true;
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmPoolStoreText.agentMemorySetFailed(e.getMessage()));
            return false;
        }
    }

    long insertGmPoolItem(long roomId, String owner, String sourceTag, String content) {
        if (content == null || content.trim().isEmpty()) return -1L;
        String c = content.trim();
        try {
            Cursor chk = null;
            try {
                chk = db.getReadableDatabase().rawQuery(
                        "SELECT id FROM gm_material_pool WHERE room_id=? AND content=? LIMIT 1",
                        new String[]{String.valueOf(roomId), c});
                if (chk.moveToFirst()) return chk.getLong(0);
            } finally {
                if (chk != null) try { chk.close(); } catch (Exception ignored) { }
            }
            ContentValues v = new ContentValues();
            v.put("room_id", roomId);
            v.put("owner", owner == null ? "" : owner);
            v.put("source_tag", sourceTag == null ? "" : sourceTag);
            v.put("content", c);
            v.put("content_len", c.length());
            v.put("tokens", AiClient.estimateTokensText(c));
            v.put("created_at", System.currentTimeMillis());
            long newId = db.getWritableDatabase().insert("gm_material_pool", null, v);

            try {
                db.getWritableDatabase().execSQL(
                        "DELETE FROM gm_material_pool WHERE room_id=? AND id NOT IN"
                                + " (SELECT id FROM gm_material_pool WHERE room_id=?"
                                + "  ORDER BY id DESC LIMIT " + AppDatabase.MATERIAL_POOL_MAX_ITEMS + ")",
                        new Object[]{roomId, roomId});
            } catch (Exception ignored) { }
            return newId;
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmPoolStoreText.insertFailed(e.getMessage()));
            return -1L;
        }
    }

    long[] poolStats(long roomId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*), COALESCE(SUM(tokens),0) FROM gm_material_pool WHERE room_id=?",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) return new long[]{c.getLong(0), c.getLong(1)};
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return new long[]{0L, 0L};
    }

    List<AppDatabase.GmPoolItem> searchGmPool(long roomId, String keyword, int limit) {
        List<AppDatabase.GmPoolItem> out = new ArrayList<>();
        Cursor c = null;
        try {
            String kw = keyword == null ? "" : keyword.trim();
            String sql = "SELECT id, room_id, owner, source_tag,"
                    + " substr(content,1,240) AS head, content_len, tokens, created_at"
                    + " FROM gm_material_pool WHERE room_id=?";
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(roomId));
            if (!kw.isEmpty()) {
                sql += " AND content LIKE ?";
                args.add("%" + kw + "%");
            }
            sql += " ORDER BY id DESC LIMIT " + Math.max(1, Math.min(limit, 200));
            c = db.getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
            while (c.moveToNext()) {
                AppDatabase.GmPoolItem it = new AppDatabase.GmPoolItem();
                it.id = c.getLong(0);
                it.roomId = c.getLong(1);
                it.owner = c.getString(2);
                it.sourceTag = c.getString(3);
                it.content = c.getString(4);
                it.contentLen = c.getLong(5);
                it.tokens = c.getInt(6);
                it.createdAt = c.getLong(7);
                out.add(it);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmPoolStoreText.searchFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    String fetchGmPoolContent(long roomId, long id, int offsetChars, int maxChars) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT content FROM gm_material_pool WHERE id=? AND room_id=?",
                    new String[]{String.valueOf(id), String.valueOf(roomId)});
            if (!c.moveToFirst()) return null;
            String all = c.getString(0);
            if (all == null) return "";
            int off = Math.max(0, offsetChars);
            if (off >= all.length()) return "";
            int len = Math.max(1, Math.min(maxChars <= 0 ? 6000 : maxChars, all.length() - off));
            return all.substring(off, off + len);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmPoolStoreText.fetchContentFailed(e.getMessage()));
            return null;
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }

    long gmPoolContentLen(long roomId, long id) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT content_len FROM gm_material_pool WHERE id=? AND room_id=?",
                    new String[]{String.valueOf(id), String.valueOf(roomId)});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }
}
