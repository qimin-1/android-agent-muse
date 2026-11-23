package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** gm_messages 的读写、统计（token/字数）与用量核对。 */
final class GmMessageStore {

    private final AppDatabase db;

    GmMessageStore(AppDatabase db) {
        this.db = db;
    }

    long insertGmMessage(long roomId, long memberId, String speaker, String avatar,
                                String content, boolean isThought, String kind, int tokens) {
        return insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, 0L);
    }
    long insertGmMessage(long roomId, long memberId, String speaker, String avatar,
                                String content, boolean isThought, String kind, int tokens, long durationMs) {
        return insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind, tokens, durationMs, 0);
    }
    long insertGmMessage(long roomId, long memberId, String speaker, String avatar,
                                String content, boolean isThought, String kind, int tokens, long durationMs,
                                int promptTokens) {
        return insertGmMessage(roomId, memberId, speaker, avatar, content, isThought, kind,
                tokens, durationMs, promptTokens, 0, 0L);
    }
    long insertGmMessage(long roomId, long memberId, String speaker, String avatar,
                                String content, boolean isThought, String kind, int tokens, long durationMs,
                                int promptTokens, int completionTokens, long genMs) {
        ensureGmMsgDurationCol(db.getWritableDatabase());
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("member_id", memberId);
        v.put("speaker", speaker);
        v.put("avatar", avatar);
        v.put("content", content);
        v.put("is_thought", isThought ? 1 : 0);
        v.put("kind", kind);
        v.put("tokens", tokens);
        v.put("prompt_tokens", promptTokens);
        v.put("completion_tokens", completionTokens);
        v.put("gen_ms", genMs);
        v.put("duration_ms", durationMs);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_messages", null, v);
    }
    void ensureGmMsgDurationCol(SQLiteDatabase db) {
        try { db.execSQL("ALTER TABLE gm_messages ADD COLUMN duration_ms INTEGER DEFAULT 0"); } catch (Exception ignored) { }

        try { db.execSQL("ALTER TABLE gm_messages ADD COLUMN prompt_tokens INTEGER DEFAULT 0"); } catch (Exception ignored) { }

        try { db.execSQL("ALTER TABLE gm_messages ADD COLUMN completion_tokens INTEGER DEFAULT 0"); } catch (Exception ignored) { }
        try { db.execSQL("ALTER TABLE gm_messages ADD COLUMN gen_ms INTEGER DEFAULT 0"); } catch (Exception ignored) { }
    }
    List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit) {
        List<AppDatabase.GmMessage> out = new ArrayList<>();

        Cursor c = db.getReadableDatabase().query("gm_messages", null, "room_id=?",
                new String[]{String.valueOf(roomId)}, null, null, "id DESC",
                limit > 0 ? String.valueOf(limit) : null);
        while (c.moveToNext()) out.add(0, cursorToGmMessage(c));
        c.close();

        if (!out.isEmpty()) {

            AppDatabase.GmMessage first = out.get(0);
            int base = countGmSpeechesUpTo(roomId, first.id) - (isGmSpeech(first.kind) ? 1 : 0);
            for (int i = 0; i < out.size(); i++) {
               AppDatabase.GmMessage g = out.get(i);
               g.seq = isGmSpeech(g.kind) ? ++base : 0;
            }
        }
        return out;
    }
    static boolean isGmSpeech(String kind) {
        return kind == null || "chat".equals(kind);
    }
    int countGmSpeechesUpTo(long roomId, long msgId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=? AND (kind IS NULL OR kind='chat') AND id<=?",
                new String[]{String.valueOf(roomId), String.valueOf(msgId)});
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }
    int countGmMessagesUpTo(long roomId, long msgId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=? AND id<=?",
                new String[]{String.valueOf(roomId), String.valueOf(msgId)});
        int n = 0;
        if (c.moveToFirst()) n = c.getInt(0);
        c.close();
        return n;
    }
    List<AppDatabase.GmMessage> listGmMessagesBySpeaker(long roomId, String speaker) {
        List<AppDatabase.GmMessage> out = new ArrayList<>();
        if (speaker == null) return out;
        Cursor ids = null;
        Cursor c = null;
        try {

            java.util.HashMap<Long, Integer> seqOf = new java.util.HashMap<>();
            ids = db.getReadableDatabase().rawQuery(
                    "SELECT id, kind FROM gm_messages WHERE room_id=? ORDER BY id ASC",
                    new String[]{String.valueOf(roomId)});
            int seq = 0;
            while (ids.moveToNext()) {
                String kind = ids.isNull(1) ? null : ids.getString(1);
                seqOf.put(ids.getLong(0), isGmSpeech(kind) ? ++seq : 0);
            }
            c = db.getReadableDatabase().query("gm_messages", null, "room_id=? AND speaker=?",
                    new String[]{String.valueOf(roomId), speaker}, null, null, "id ASC", null);
            while (c.moveToNext()) {
                AppDatabase.GmMessage m = cursorToGmMessage(c);
                Integer s = seqOf.get(m.id);
                m.seq = s == null ? 0 : s;
                out.add(m);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("listGmMessagesBySpeaker", e.getMessage()));
        } finally {
            if (ids != null) try { ids.close(); } catch (Exception ignored) { }
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
    long sumGmMessageChars(long roomId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(LENGTH(content)),0) + COALESCE(SUM(LENGTH(speaker)),0) + COUNT(*)*4"
                            + " FROM gm_messages WHERE room_id=? AND (kind IS NULL OR kind <> 'system')",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmMessageChars", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }
    long sumGmPublicTokens(long roomId) {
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
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmPublicTokens", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }
    long sumGmPublicChars(long roomId) {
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
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmPublicChars", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }
    long sumGmMemberChars(long roomId, long memberId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(LENGTH(content)),0) + COALESCE(SUM(LENGTH(speaker)),0) + COUNT(*)*4"
                            + " FROM gm_messages WHERE room_id=? AND member_id=? AND (kind IS NULL OR kind <> 'system')",
                    new String[]{String.valueOf(roomId), String.valueOf(memberId)});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.failed("sumGmMemberChars", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }
    java.util.HashMap<Long, Integer> mapGmMemberLastPromptTokens(long roomId) {
        java.util.HashMap<Long, Integer> out = new java.util.HashMap<>();
        Cursor c = null;
        try {

            ensureGmMsgDurationCol(db.getWritableDatabase());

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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
    java.util.HashMap<Long, Long> mapGmMemberToolTokens(long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            ensureGmMsgDurationCol(db.getWritableDatabase());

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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
    java.util.HashMap<Long, Long> mapGmMemberPrivateTokens(long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            ensureGmMsgDurationCol(db.getWritableDatabase());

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
            } catch (Exception ignored) { }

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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
    java.util.HashMap<Long, Long> mapGmMemberPrivateChars(long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            ensureGmMsgDurationCol(db.getWritableDatabase());

            try {
                Cursor mc = db.getReadableDatabase().rawQuery(
                        "SELECT id, LENGTH(COALESCE(prompt,'')) FROM gm_members WHERE room_id=?",
                        new String[]{String.valueOf(roomId)});
                while (mc.moveToNext()) {
                    out.put(mc.getLong(0), mc.getLong(1));
                }
                mc.close();
            } catch (Exception ignored) { }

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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
    java.util.HashMap<Long, Long> mapGmMemberOwnTokens(long roomId) {
        java.util.HashMap<Long, Long> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            ensureGmMsgDurationCol(db.getWritableDatabase());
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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }
    void reconcileGmMemberUsage(long roomId) {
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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
    }
    AppDatabase.GmMessage getFirstGmUserMessage(long roomId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_messages", null, "room_id=? AND speaker=?",
                    new String[]{String.valueOf(roomId), "我"}, null, null, "id ASC", "1");
            if (c.moveToFirst()) return cursorToGmMessage(c);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }
    AppDatabase.GmMessage cursorToGmMessage(Cursor c) {
        AppDatabase.GmMessage m = new AppDatabase.GmMessage();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
        m.memberId = c.getLong(c.getColumnIndexOrThrow("member_id"));
        m.speaker = c.getString(c.getColumnIndexOrThrow("speaker"));
        m.avatar = c.getString(c.getColumnIndexOrThrow("avatar"));
        m.content = c.getString(c.getColumnIndexOrThrow("content"));
        m.isThought = c.getInt(c.getColumnIndexOrThrow("is_thought")) == 1;
        m.kind = c.getString(c.getColumnIndexOrThrow("kind"));
        m.tokens = c.getInt(c.getColumnIndexOrThrow("tokens"));
        int ptIdx = c.getColumnIndex("prompt_tokens");
        m.promptTokens = ptIdx >= 0 ? c.getInt(ptIdx) : 0;
        int ctIdx2 = c.getColumnIndex("completion_tokens");
        m.completionTokens = ctIdx2 >= 0 ? c.getInt(ctIdx2) : 0;
        int gmIdx = c.getColumnIndex("gen_ms");
        m.genMs = gmIdx >= 0 ? c.getLong(gmIdx) : 0L;
        int durIdx = c.getColumnIndex("duration_ms");
        m.durationMs = durIdx >= 0 ? c.getLong(durIdx) : 0L;
        m.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return m;
    }
    List<AppDatabase.GmMessage> listGmUserMessages(long roomId) {
        return listGmMessagesBySpeaker(roomId, "我");
    }
    long getLastGmUserMessageId(long roomId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(MAX(id),0) FROM gm_messages WHERE room_id=? AND speaker=?",
                    new String[]{String.valueOf(roomId), "我"});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }
    AppDatabase.GmMessage getLastGmSpeech(long roomId, long memberId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_messages", null,
                    "room_id=? AND member_id=? AND is_thought=0 AND (kind IS NULL OR kind='chat')",
                    new String[]{String.valueOf(roomId), String.valueOf(memberId)}, null, null, "id DESC", "1");
            if (c.moveToFirst()) return cursorToGmMessage(c);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return null;
    }
    int countGmTrailingThoughts(long roomId, long memberId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_messages", new String[]{"is_thought"},
                    "room_id=? AND member_id=? AND (kind IS NULL OR kind='chat')",
                    new String[]{String.valueOf(roomId), String.valueOf(memberId)}, null, null, "id DESC", "8");
            int n = 0;
            while (c.moveToNext()) {
                if (c.getInt(0) == 1) n++; else break;
            }
            return n;
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0;
    }
    void updateGmMessageContent(long msgId, String content) {
        ContentValues v = new ContentValues();
        v.put("content", content);
        db.getWritableDatabase().update("gm_messages", v, "id=?", new String[]{String.valueOf(msgId)});
    }
    List<Long> listGmMessageIdsWithThinking() {
        List<Long> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id FROM gm_messages WHERE content LIKE '%@@THINKING:%'", null);
            while (c.moveToNext()) out.add(c.getLong(0));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.loadWithThinkingFailed(e.getMessage()));
        } finally {
            if (c != null) c.close();
        }
        return out;
    }
    String getGmMessageContent(long msgId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT content FROM gm_messages WHERE id=?", new String[]{String.valueOf(msgId)});
            if (c.moveToNext()) return c.isNull(0) ? null : c.getString(0);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmMessageStoreText.loadMessagesFailed(e.getMessage()));
        } finally {
            if (c != null) c.close();
        }
        return null;
    }
    List<AppDatabase.GmMessage> listRecentGmMessages(int limit) {
        List<AppDatabase.GmMessage> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("gm_messages", null, null, null, null, null,
                "id DESC", String.valueOf(Math.max(1, limit)));
        while (c.moveToNext()) out.add(0, cursorToGmMessage(c));
        c.close();
        return out;
    }
    int countAllGmMessages() {
        Cursor c = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM gm_messages", null);
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    int countGmMessages(long roomId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=?", new String[]{String.valueOf(roomId)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    int countGmMemberSpeeches(long roomId, long memberId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=? AND member_id=? AND (is_thought IS NULL OR is_thought=0)",
                new String[]{String.valueOf(roomId), String.valueOf(memberId)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    int countGmSpeeches(long roomId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=? AND (kind IS NULL OR kind='chat')",
                new String[]{String.valueOf(roomId)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    long lastGmRoundBoundaryId(long roomId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COALESCE(MAX(id),0) FROM gm_messages WHERE room_id=? AND kind='system' AND ("
                        + "content LIKE '%轮结束%' OR content LIKE '%直接进入第%')",
                new String[]{String.valueOf(roomId)});
        long id = c.moveToFirst() ? c.getLong(0) : 0L;
        c.close();
        return id;
    }
    java.util.Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought) {
        java.util.Set<Long> out = new java.util.HashSet<>();
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT DISTINCT member_id FROM gm_messages WHERE room_id=? AND id>? AND member_id>0 AND is_thought=?",
                new String[]{String.valueOf(roomId), String.valueOf(afterMsgId), isThought ? "1" : "0"});
        while (c.moveToNext()) out.add(c.getLong(0));
        c.close();
        return out;
    }
    int countGmUserMessages(long roomId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=? AND speaker=?",
                new String[]{String.valueOf(roomId), "我"});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    int countGmMemberMessages(long roomId) {
        Cursor c = db.getReadableDatabase().rawQuery(
                "SELECT COUNT(*) FROM gm_messages WHERE room_id=? AND member_id>0",
                new String[]{String.valueOf(roomId)});
        int n = c.moveToFirst() ? c.getInt(0) : 0;
        c.close();
        return n;
    }
    void clearGmMessages(long roomId) {
        db.getWritableDatabase().delete("gm_messages", "room_id=?", new String[]{String.valueOf(roomId)});
    }}
