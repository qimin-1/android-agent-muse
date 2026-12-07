package com.linyuan.app.data;

import android.database.Cursor;


/** gm_messages 的 token/字数统计与成员用量核对（V3-017 从 GmMessageStore 外提，SQL 逐字不变）。 */
final class GmMessageUsage {

    private GmMessageUsage() { }

static long sumGmPublicTokens(AppDatabase db, long roomId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(

                    "SELECT COALESCE(SUM((5*(pub_bytes+sp_bytes) - 3*(pub_chars+sp_chars) + 4)/8),0)"
                    + " FROM (SELECT CASE WHEN MIN("
                    + "   COALESCE(NULLIF(instr(content,'@@THINKING:'),0),2147483647),"
                    + "   COALESCE(NULLIF(instr(content,'@@TOOLS:'),0),2147483647)"
                    + " ) >= 2147483647 THEN LENGTH(COALESCE(content,'')) ELSE MIN("
                    + "   COALESCE(NULLIF(instr(content,'@@THINKING:'),0),2147483647),"
                    + "   COALESCE(NULLIF(instr(content,'@@TOOLS:'),0),2147483647)"
                    + " ) - 1 END AS pub_chars,"
                    + " LENGTH(COALESCE(speaker,'')) AS sp_chars,"
                    + " LENGTH(CAST(CASE WHEN MIN("
                    + "   COALESCE(NULLIF(instr(content,'@@THINKING:'),0),2147483647),"
                    + "   COALESCE(NULLIF(instr(content,'@@TOOLS:'),0),2147483647)"
                    + " ) >= 2147483647 THEN COALESCE(content,'') ELSE SUBSTR(content,1,MIN("
                    + "   COALESCE(NULLIF(instr(content,'@@THINKING:'),0),2147483647),"
                    + "   COALESCE(NULLIF(instr(content,'@@TOOLS:'),0),2147483647)"
                    + " ) - 1) END AS BLOB)) AS pub_bytes,"
                    + " LENGTH(CAST(COALESCE(speaker,'') AS BLOB)) AS sp_bytes"
                    + " FROM gm_messages WHERE room_id=? AND (kind IS NULL OR kind <> 'system'))",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) {
                return c.getLong(0);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmPublicTokens", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return 0L;
    }
    static long sumGmPublicChars(AppDatabase db, long roomId) {
        Cursor c = null;
        try {

            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(pub),0) + COALESCE(SUM(sp),0) + COUNT(*)*4 FROM ("
                    + " SELECT CASE WHEN MIN("
                    + "   COALESCE(NULLIF(instr(content,'@@THINKING:'),0),2147483647),"
                    + "   COALESCE(NULLIF(instr(content,'@@TOOLS:'),0),2147483647)"
                    + " ) >= 2147483647 THEN LENGTH(COALESCE(content,'')) ELSE MIN("
                    + "   COALESCE(NULLIF(instr(content,'@@THINKING:'),0),2147483647),"
                    + "   COALESCE(NULLIF(instr(content,'@@TOOLS:'),0),2147483647)"
                    + " ) - 1 END AS pub, LENGTH(COALESCE(speaker,'')) AS sp"
                    + " FROM gm_messages WHERE room_id=? AND (kind IS NULL OR kind <> 'system'))",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) {
                return c.getLong(0);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmPublicChars", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return 0L;
    }
    static long sumGmMemberChars(AppDatabase db, long roomId, long memberId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(LENGTH(content)),0) + COALESCE(SUM(LENGTH(speaker)),0) + COUNT(*)*4"
                            + " FROM gm_messages WHERE room_id=? AND member_id=? AND (kind IS NULL OR kind <> 'system')",
                    new String[]{String.valueOf(roomId), String.valueOf(memberId)});
            if (c.moveToFirst()) {
                return c.getLong(0);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmMemberChars", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return 0L;
    }
    static java.util.HashMap<Long, Integer> mapGmMemberLastPromptTokens(AppDatabase db, long roomId) {
        java.util.HashMap<Long, Integer> out = new java.util.HashMap<>();
        Cursor c = null;
        try {

            GmMessageStore.ensureGmMsgDurationCol(db.getWritableDatabase());

            c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id, prompt_tokens FROM gm_messages m"
                            + " WHERE room_id=? AND prompt_tokens > 0"
                            + "   AND id = (SELECT MAX(id) FROM gm_messages"
                            + "             WHERE room_id=m.room_id AND member_id=m.member_id AND prompt_tokens > 0)",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                out.put(c.getLong(0), c.getInt(1));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("mapGmMemberLastPromptTokens", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return out;
    }
    static java.util.HashMap<Long, Long> mapGmMemberToolTokens(AppDatabase db, long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            GmMessageStore.ensureGmMsgDurationCol(db.getWritableDatabase());

            c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id, COALESCE(SUM(CASE WHEN instr(content,'@@TOOLS:')=0 THEN 0"
                    + "   ELSE (5*LENGTH(CAST(SUBSTR(content,instr(content,'@@TOOLS:')) AS BLOB))"
                    + "         - 3*LENGTH(SUBSTR(content,instr(content,'@@TOOLS:'))) + 4)/8 END),0)"
                    + " FROM gm_messages WHERE room_id=? AND member_id>0"
                    + "   AND (kind IS NULL OR kind <> 'system')"
                    + " GROUP BY member_id",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                out.put(c.getLong(0), c.getLong(1));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("mapGmMemberToolTokens", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return out;
    }
    static java.util.HashMap<Long, Long> mapGmMemberPrivateTokens(AppDatabase db, long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            GmMessageStore.ensureGmMsgDurationCol(db.getWritableDatabase());

            try {
                Cursor mc = db.getReadableDatabase().rawQuery(
                        "SELECT id,"
                        + " (5*LENGTH(CAST(COALESCE(prompt,'') AS BLOB))"
                        + "  - 3*LENGTH(COALESCE(prompt,'')) + 4)/8"
                        + " FROM gm_members WHERE room_id=?",
                        new String[]{String.valueOf(roomId)});
                while (mc.moveToNext()) {
                    out.put(mc.getLong(0), mc.getLong(1));
                }
                mc.close();
            } catch (Exception ignored) { /* 忽略 */ }

            c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id, COALESCE(SUM(CASE WHEN instr(content,'@@TOOLS:')=0 THEN 0"
                    + "   ELSE (5*LENGTH(CAST(SUBSTR(content,instr(content,'@@TOOLS:')) AS BLOB))"
                    + "         - 3*LENGTH(SUBSTR(content,instr(content,'@@TOOLS:'))) + 4)/8 END),0)"
                    + " FROM gm_messages WHERE room_id=? AND member_id>0"
                    + "   AND (kind IS NULL OR kind <> 'system')"
                    + " GROUP BY member_id",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                long mid = c.getLong(0);
                Long base = out.get(mid);
                out.put(mid, (base == null ? 0L : base) + c.getLong(1));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("mapGmMemberPrivateTokens", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return out;
    }
    static java.util.HashMap<Long, Long> mapGmMemberPrivateChars(AppDatabase db, long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            GmMessageStore.ensureGmMsgDurationCol(db.getWritableDatabase());

            try {
                Cursor mc = db.getReadableDatabase().rawQuery(
                        "SELECT id, LENGTH(COALESCE(prompt,'')) FROM gm_members WHERE room_id=?",
                        new String[]{String.valueOf(roomId)});
                while (mc.moveToNext()) {
                    out.put(mc.getLong(0), mc.getLong(1));
                }
                mc.close();
            } catch (Exception ignored) { /* 忽略 */ }

            c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id, COALESCE(SUM("
                    + "  CASE WHEN instr(content,'@@TOOLS:')=0 THEN 0"
                    + "       ELSE LENGTH(content) - instr(content,'@@TOOLS:') + 1 END),0)"
                    + " FROM gm_messages WHERE room_id=? AND member_id>0"
                    + "   AND (kind IS NULL OR kind <> 'system')"
                    + " GROUP BY member_id",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                long mid = c.getLong(0);
                Long base = out.get(mid);
                out.put(mid, (base == null ? 0L : base) + c.getLong(1));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("mapGmMemberPrivateChars", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return out;
    }
    static java.util.HashMap<Long, Long> mapGmMemberOwnTokens(AppDatabase db, long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            GmMessageStore.ensureGmMsgDurationCol(db.getWritableDatabase());
            c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id, COALESCE(SUM(tokens),0) FROM gm_messages"
                            + " WHERE room_id=? AND member_id>0 AND (kind IS NULL OR kind <> 'system')"
                            + " GROUP BY member_id",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                out.put(c.getLong(0), c.getLong(1));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("mapGmMemberOwnTokens", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
        return out;
    }
    static void reconcileGmMemberUsage(AppDatabase db, long roomId) {
        Cursor c = null;
        try {

            c = db.getReadableDatabase().rawQuery(
                    "SELECT member_id, COUNT(*), COALESCE(SUM(tokens),0) FROM gm_messages"
                            + " WHERE room_id=? AND member_id>0 AND (kind IS NULL OR kind <> 'system')"
                            + " GROUP BY member_id",
                    new String[]{String.valueOf(roomId)});
            java.util.List<long[]> facts = new java.util.ArrayList<>();
            while (c.moveToNext()) {
                facts.add(new long[]{c.getLong(0), c.getLong(1), c.getLong(2)});
            }
            c.close();
            c = null;
            for (long[] f : facts) {

                db.getWritableDatabase().execSQL(
                        "UPDATE gm_members SET used_msgs=?, used_tokens=?"
                                + " WHERE id=? AND (used_msgs<>? OR used_tokens<>?)",
                        new Object[]{f[1], f[2], f[0], f[1], f[2]});
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("reconcileGmMemberUsage", e.getMessage()));
        } finally {
            if (c != null) {
                try { c.close(); } catch (Exception ignored) { /* 忽略 */ }
            }
        }
    }
}
