package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/** gm_admin_* / gm_anomalies / gm_feedback / gm_pending_questions 的读写。 */
final class GmAdminStore {

    private final AppDatabase db;

    GmAdminStore(AppDatabase db) {
        this.db = db;
    }

    long insertGmAdminMessage(long roomId, String role, String content, String reasoning) {
        return insertGmAdminMessage(roomId, role, content, reasoning, false, null);
    }

    long insertGmAdminMessage(long roomId, String role, String content, String reasoning, boolean unread) {
        return insertGmAdminMessage(roomId, role, content, reasoning, unread, null);
    }

    long insertGmAdminMessage(long roomId, String role, String content, String reasoning,
                                     boolean unread, String toolLog) {
        db.ensureAdminTables();
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("role", role == null ? "user" : role);
        v.put("content", content == null ? "" : content);
        v.put("reasoning", reasoning == null ? "" : reasoning);
        v.put("tool_log", toolLog == null ? "" : toolLog);
        v.put("read_by_user", unread ? 0 : 1);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_admin_messages", null, v);
    }

    AppDatabase.GmAdminConfig getGmAdminConfig(long roomId) {
        db.ensureAdminTables();
        AppDatabase.GmAdminConfig cfg = new AppDatabase.GmAdminConfig();
        cfg.roomId = roomId;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_admin_config", null, "room_id=?",
                    new String[]{String.valueOf(roomId)}, null, null, null, "1");
            if (c.moveToNext()) {
                int bi = c.getColumnIndex("base_url");
                int ki = c.getColumnIndex("api_key");
                int mi = c.getColumnIndex("model");
                int ci = c.getColumnIndex("context_limit");
                int ti = c.getColumnIndex("think_level");
                cfg.baseUrl = bi >= 0 && c.getString(bi) != null ? c.getString(bi) : "";
                cfg.apiKey = ki >= 0 && c.getString(ki) != null ? c.getString(ki) : "";
                cfg.model = mi >= 0 && c.getString(mi) != null ? c.getString(mi) : "";
                cfg.contextLimit = ci >= 0 ? c.getInt(ci) : 0;
                cfg.thinkLevel = ti >= 0 ? c.getInt(ti) : -1;

                int rm = c.getColumnIndex("repeat_min_chars");
                if (rm >= 0) cfg.repeatMinChars = c.getInt(rm);
                int rl = c.getColumnIndex("repeat_len");
                if (rl >= 0) cfg.repeatLen = c.getInt(rl);
                int rw = c.getColumnIndex("repeat_window");
                if (rw >= 0) cfg.repeatWindow = c.getInt(rw);
                int rx = c.getColumnIndex("repeat_max");
                if (rx >= 0) cfg.repeatMax = c.getInt(rx);
                int tm = c.getColumnIndex("tool_max_iter");
                if (tm >= 0) cfg.toolMaxIter = c.getInt(tm);
                int rr = c.getColumnIndex("repeat_retry");
                if (rr >= 0) cfg.repeatRetry = c.getInt(rr);

                if (normalizeRepeat(cfg)) {
                    try { db.getWritableDatabase().update("gm_admin_config", cfgValues(cfg),
                            "room_id=?", new String[]{String.valueOf(roomId)}); }
                    catch (Exception ignored) { }
                }
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.getConfigFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return cfg;
    }

    static boolean normalizeRepeat(AppDatabase.GmAdminConfig cfg) {
        if (cfg == null) return false;
        int minC = Math.max(500, Math.min(200000, cfg.repeatMinChars));
        int rl = Math.max(100, Math.min(20000, cfg.repeatLen));

        int rw = Math.max(rl * 3, Math.min(200000, cfg.repeatWindow));
        int rx = Math.max(2, Math.min(100, cfg.repeatMax));
        int tm = Math.max(1, Math.min(100, cfg.toolMaxIter));
        int rr = Math.max(0, Math.min(10, cfg.repeatRetry));
        boolean changed = (minC != cfg.repeatMinChars) || (rl != cfg.repeatLen)
                || (rw != cfg.repeatWindow) || (rx != cfg.repeatMax)
                || (tm != cfg.toolMaxIter) || (rr != cfg.repeatRetry);
        cfg.repeatMinChars = minC;
        cfg.repeatLen = rl;
        cfg.repeatWindow = rw;
        cfg.repeatMax = rx;
        cfg.toolMaxIter = tm;
        cfg.repeatRetry = rr;
        return changed;
    }

    static ContentValues cfgValues(AppDatabase.GmAdminConfig cfg) {
        ContentValues v = new ContentValues();
        v.put("base_url", cfg.baseUrl == null ? "" : cfg.baseUrl);
        v.put("api_key", cfg.apiKey == null ? "" : cfg.apiKey);
        v.put("model", cfg.model == null ? "" : cfg.model);
        v.put("context_limit", cfg.contextLimit);
        v.put("think_level", cfg.thinkLevel);
        v.put("repeat_min_chars", cfg.repeatMinChars);
        v.put("repeat_len", cfg.repeatLen);
        v.put("repeat_window", cfg.repeatWindow);
        v.put("repeat_max", cfg.repeatMax);
        v.put("tool_max_iter", cfg.toolMaxIter);
        v.put("repeat_retry", cfg.repeatRetry);
        return v;
    }

    void setGmAdminConfig(AppDatabase.GmAdminConfig cfg) {
        if (cfg == null || cfg.roomId <= 0L) return;
        db.ensureAdminTables();
        normalizeRepeat(cfg);
        ContentValues v = cfgValues(cfg);
        v.put("room_id", cfg.roomId);
        try {
            db.getWritableDatabase().insertWithOnConflict("gm_admin_config", null, v,
                    android.database.sqlite.SQLiteDatabase.CONFLICT_REPLACE);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.setConfigFailed(e.getMessage()));
        }
    }

    void insertGmAnomaly(long roomId, int round, long memberId, String memberName,
                                String kind, String detail, String sample) {
        try {
            db.ensureAdminTables();
            ContentValues v = new ContentValues();
            v.put("room_id", roomId);
            v.put("round", round);
            v.put("member_id", memberId);
            v.put("member_name", memberName == null ? "" : memberName);
            v.put("kind", kind == null ? "" : kind);
            v.put("detail", detail == null ? "" : detail);

            String s = sample == null ? "" : sample;
            if (s.length() > 500) s = s.substring(0, 500);
            v.put("sample", s);
            v.put("created_at", System.currentTimeMillis());
            db.getWritableDatabase().insert("gm_anomalies", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.insertAnomalyFailed(e.getMessage()));
        }
    }

    List<AppDatabase.GmAnomaly> listGmAnomalies(long roomId, int limit) {
        List<AppDatabase.GmAnomaly> out = new ArrayList<>();
        Cursor c = null;
        try {
            db.ensureAdminTables();
            c = limit > 0
                    ? db.getReadableDatabase().query("gm_anomalies", null, "room_id=?",
                            new String[]{String.valueOf(roomId)}, null, null, "id DESC", String.valueOf(limit))
                    : db.getReadableDatabase().query("gm_anomalies", null, "room_id=?",
                            new String[]{String.valueOf(roomId)}, null, null, "id DESC");
            while (c.moveToNext()) {
                AppDatabase.GmAnomaly a = new AppDatabase.GmAnomaly();
                a.id = c.getLong(c.getColumnIndexOrThrow("id"));
                a.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
                a.round = c.getInt(c.getColumnIndexOrThrow("round"));
                a.memberId = c.getLong(c.getColumnIndexOrThrow("member_id"));
                a.memberName = c.getString(c.getColumnIndexOrThrow("member_name"));
                a.kind = c.getString(c.getColumnIndexOrThrow("kind"));
                a.detail = c.getString(c.getColumnIndexOrThrow("detail"));
                a.sample = c.getString(c.getColumnIndexOrThrow("sample"));
                a.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
                out.add(a);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.listAnomaliesFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    int countGmAnomalies(long roomId) {
        try {
            db.ensureAdminTables();
            Cursor c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM gm_anomalies WHERE room_id=?",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) { int n = c.getInt(0); c.close(); return n; }
            c.close();
        } catch (Exception ignored) { }
        return 0;
    }

    int countUnreadGmAdminMessages(long roomId) {
        db.ensureAdminTables();
        return DbCount.query(db,
                "SELECT COUNT(*) FROM gm_admin_messages WHERE room_id=? AND role='assistant' AND read_by_user=0",
                new String[]{String.valueOf(roomId)});
    }

    java.util.HashMap<Long, Integer> mapUnreadGmAdminMessages() {
        db.ensureAdminTables();
        java.util.HashMap<Long, Integer> out = new java.util.HashMap<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT room_id, COUNT(*) FROM gm_admin_messages "
                            + "WHERE role='assistant' AND read_by_user=0 GROUP BY room_id", null);
            while (c.moveToNext()) out.put(c.getLong(0), c.getInt(1));
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void markGmAdminMessagesRead(long roomId) {
        db.ensureAdminTables();
        try {
            ContentValues v = new ContentValues();
            v.put("read_by_user", 1);
            db.getWritableDatabase().update("gm_admin_messages", v,
                    "room_id=? AND role='assistant' AND read_by_user=0", new String[]{String.valueOf(roomId)});
        } catch (Exception ignored) { }
    }

    List<AppDatabase.GmAdminMessage> listGmAdminMessages(long roomId, int limit) {
        db.ensureAdminTables();
        List<AppDatabase.GmAdminMessage> out = new ArrayList<>();
        Cursor c = null;
        try {
            if (limit > 0) {
                c = db.getReadableDatabase().query("gm_admin_messages", null, "room_id=?",
                        new String[]{String.valueOf(roomId)}, null, null, "id DESC", String.valueOf(limit));
                while (c.moveToNext()) out.add(0, cursorToAdminMsg(c));
            } else {
                c = db.getReadableDatabase().query("gm_admin_messages", null, "room_id=?",
                        new String[]{String.valueOf(roomId)}, null, null, "id ASC");
                while (c.moveToNext()) out.add(cursorToAdminMsg(c));
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.listMessagesFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    AppDatabase.GmAdminMessage cursorToAdminMsg(Cursor c) {
        AppDatabase.GmAdminMessage m = new AppDatabase.GmAdminMessage();
        m.id = c.getLong(c.getColumnIndexOrThrow("id"));
        m.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
        m.role = c.getString(c.getColumnIndexOrThrow("role"));
        m.content = c.getString(c.getColumnIndexOrThrow("content"));
        int ri = c.getColumnIndex("reasoning");
        m.reasoning = ri >= 0 ? c.getString(ri) : "";
        int tli = c.getColumnIndex("tool_log");
        m.toolLog = tli >= 0 && c.getString(tli) != null ? c.getString(tli) : "";
        m.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return m;
    }

    void clearGmAdminMessages(long roomId) {
        db.ensureAdminTables();
        try { db.getWritableDatabase().delete("gm_admin_messages", "room_id=?", new String[]{String.valueOf(roomId)}); }
        catch (Exception ignored) { }
    }

    long insertGmAdminProposal(long roomId, String kind, String payload, String summary) {
        db.ensureAdminTables();
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("kind", kind == null ? "order" : kind);
        v.put("payload", payload == null ? "" : payload);
        v.put("summary", summary == null ? "" : summary);
        v.put("status", "pending");
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_admin_proposals", null, v);
    }

    List<AppDatabase.GmAdminProposal> listPendingGmAdminProposals(long roomId) {
        db.ensureAdminTables();
        List<AppDatabase.GmAdminProposal> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_admin_proposals", null,
                    "room_id=? AND status='pending'", new String[]{String.valueOf(roomId)},
                    null, null, "id ASC");
            while (c.moveToNext()) out.add(cursorToProposal(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.listPendingProposalsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    int countPendingGmAdminProposals(long roomId) {
        db.ensureAdminTables();
        return DbCount.query(db,
                "SELECT COUNT(*) FROM gm_admin_proposals WHERE room_id=? AND status='pending'",
                new String[]{String.valueOf(roomId)});
    }

    void setGmAdminProposalStatus(long proposalId, String status) {
        db.ensureAdminTables();
        try {
            ContentValues v = new ContentValues();
            v.put("status", status);
            db.getWritableDatabase().update("gm_admin_proposals", v, "id=?", new String[]{String.valueOf(proposalId)});
        } catch (Exception ignored) { }
    }

    AppDatabase.GmAdminProposal cursorToProposal(Cursor c) {
        AppDatabase.GmAdminProposal p = new AppDatabase.GmAdminProposal();
        p.id = c.getLong(c.getColumnIndexOrThrow("id"));
        p.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
        p.kind = c.getString(c.getColumnIndexOrThrow("kind"));
        p.payload = c.getString(c.getColumnIndexOrThrow("payload"));
        p.summary = c.getString(c.getColumnIndexOrThrow("summary"));
        p.status = c.getString(c.getColumnIndexOrThrow("status"));
        p.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return p;
    }

    void setGmMemberSortOrder(long roomId, List<Long> orderedIds) {
        db.ensureAdminTables();

        SQLiteDatabase wdb = db.getWritableDatabase();
        wdb.beginTransaction();
        try {

            ContentValues zero = new ContentValues();
            zero.put("sort_order", 0);
            wdb.update("gm_members", zero, "room_id=?",
                    new String[]{String.valueOf(roomId)});
            for (int i = 0; i < orderedIds.size(); i++) {
                ContentValues v = new ContentValues();
                v.put("sort_order", i + 1);
                wdb.update("gm_members", v, "id=? AND room_id=?",
                        new String[]{String.valueOf(orderedIds.get(i)), String.valueOf(roomId)});
            }
            wdb.setTransactionSuccessful();
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.setMemberSortFailed(e.getMessage()));
        } finally {
            wdb.endTransaction();
        }
    }

    long insertGmFeedback(long roomId, long memberId, String author, String avatar,
                                 String category, String title, String detail, String context) {
        db.ensureGmFeedbackTable();
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("member_id", memberId);
        v.put("author", author == null ? "" : author);
        v.put("avatar", avatar == null ? "" : avatar);
        v.put("category", category == null || category.trim().isEmpty() ? "issue" : category.trim());
        v.put("title", title == null ? "" : title.trim());
        v.put("detail", detail == null ? "" : detail.trim());
        v.put("context", context == null ? "" : context.trim());
        v.put("status", "unread");
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_feedback", null, v);
    }

    List<AppDatabase.GmFeedback> listGmFeedback(long roomId) {
        db.ensureGmFeedbackTable();
        List<AppDatabase.GmFeedback> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_feedback", null, "room_id=?",
                    new String[]{String.valueOf(roomId)}, null, null,
                    "CASE WHEN status='unread' THEN 0 ELSE 1 END, id DESC");
            while (c.moveToNext()) out.add(cursorToGmFeedback(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.listFeedbackFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    int countUnreadGmFeedback(long roomId) {
        db.ensureGmFeedbackTable();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM gm_feedback WHERE room_id=? AND status='unread'",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0;
    }

    void markGmFeedbackRead(long roomId) {
        db.ensureGmFeedbackTable();
        try {
            ContentValues v = new ContentValues();
            v.put("status", "read");
            db.getWritableDatabase().update("gm_feedback", v, "room_id=? AND status='unread'",
                    new String[]{String.valueOf(roomId)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.markFeedbackReadFailed(e.getMessage()));
        }
    }

    AppDatabase.GmFeedback cursorToGmFeedback(Cursor c) {
        AppDatabase.GmFeedback f = new AppDatabase.GmFeedback();
        f.id = c.getLong(c.getColumnIndexOrThrow("id"));
        f.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
        f.memberId = c.getLong(c.getColumnIndexOrThrow("member_id"));
        f.author = c.getString(c.getColumnIndexOrThrow("author"));
        f.avatar = c.getString(c.getColumnIndexOrThrow("avatar"));
        f.category = c.getString(c.getColumnIndexOrThrow("category"));
        f.title = c.getString(c.getColumnIndexOrThrow("title"));
        f.detail = c.getString(c.getColumnIndexOrThrow("detail"));
        int ci = c.getColumnIndex("context");
        f.context = ci >= 0 ? c.getString(ci) : "";
        f.status = c.getString(c.getColumnIndexOrThrow("status"));
        f.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        return f;
    }

    void addGmPendingQuestion(long roomId, long memberId, String asker, String question,
                                     List<String> options, boolean multi) {
        db.ensureGmPendingQuestionsTable();

        String q = question == null ? "" : question.trim();
        if (q.isEmpty() || q.length() > AppDatabase.MAX_QUESTION_CHARS) {
            android.util.Log.w("VC_DB", GmAdminStoreText.droppedQuestion(q.length(),
                    AppDatabase.MAX_QUESTION_CHARS,
                    q.length() > 80 ? q.substring(0, 80) + "…" : q));
            return;
        }
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("member_id", memberId);
        v.put("asker", asker == null ? "" : asker);
        v.put("question", q);
        v.put("options", AppDatabase.optionsToJson(options));
        v.put("multi", multi ? 1 : 0);
        v.put("status", "pending");
        v.put("created_at", System.currentTimeMillis());
        db.getWritableDatabase().insert("gm_pending_questions", null, v);
    }

    List<AppDatabase.GmInquiryItem> queryPendingQuestions(long roomId, String where, String[] args) {
        db.ensureGmPendingQuestionsTable();
        List<AppDatabase.GmInquiryItem> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_pending_questions",
                    new String[]{"asker", "question", "options", "multi"},
                    where, args, null, null, "id ASC");
            while (c.moveToNext()) {
                AppDatabase.GmInquiryItem it = new AppDatabase.GmInquiryItem();
                it.asker = c.getString(0);
                it.question = c.getString(1);
                it.options = AppDatabase.optionsFromJson(c.getString(2));
                it.multi = c.getInt(3) == 1;
                out.add(it);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.queryPendingQuestionsFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    List<AppDatabase.GmInquiryItem> listGmPendingQuestions(long roomId) {
        return queryPendingQuestions(roomId, "room_id=? AND status='pending'", new String[]{String.valueOf(roomId)});
    }

    List<AppDatabase.GmInquiryItem> listGmUnansweredQuestions(long roomId) {
        return queryPendingQuestions(roomId, "room_id=? AND status<>'answered'", new String[]{String.valueOf(roomId)});
    }

    int countGmUnansweredQuestions(long roomId) {
        db.ensureGmPendingQuestionsTable();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM gm_pending_questions WHERE room_id=? AND status<>'answered'",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0;
    }

    long sumGmRoomTokens(long roomId) {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COALESCE(SUM(tokens),0) FROM gm_messages"
                            + " WHERE room_id=? AND (kind IS NULL OR kind <> 'system')",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) return c.getLong(0);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmAdminStoreText.sumRoomTokensFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0L;
    }

    void markGmPendingQuestionsAsked(long roomId) {
        db.ensureGmPendingQuestionsTable();
        ContentValues v = new ContentValues();
        v.put("status", "asked");
        db.getWritableDatabase().update("gm_pending_questions", v,
                "room_id=? AND status='pending'", new String[]{String.valueOf(roomId)});
    }

    void markGmQuestionsAnswered(long roomId) {
        db.ensureGmPendingQuestionsTable();
        ContentValues v = new ContentValues();
        v.put("status", "answered");
        db.getWritableDatabase().update("gm_pending_questions", v,
                "room_id=? AND status<>'answered'", new String[]{String.valueOf(roomId)});
    }

    void clearGmPendingQuestions(long roomId) {
        db.ensureGmPendingQuestionsTable();
        try {
            db.getWritableDatabase().delete("gm_pending_questions", "room_id=?", new String[]{String.valueOf(roomId)});
        } catch (Exception ignored) { }
    }}
