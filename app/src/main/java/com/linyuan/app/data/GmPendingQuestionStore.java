package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** gm_pending_questions 的读写（V3-017 从 GmAdminStore 外提，SQL 与限额逐字不变）。 */
final class GmPendingQuestionStore {

    private GmPendingQuestionStore() { }

    static void add(AppDatabase db, long roomId, long memberId, String asker, String question,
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

    static List<AppDatabase.GmInquiryItem> query(AppDatabase db, long roomId, String where, String[] args) {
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
            if (c != null) {
                try {
                    c.close();
                } catch (Exception ignored) {
                    // 关闭失败不影响结果
                }
            }
        }
        return out;
    }

    static List<AppDatabase.GmInquiryItem> listPending(AppDatabase db, long roomId) {
        return query(db, roomId, "room_id=? AND status='pending'",
                new String[]{String.valueOf(roomId)});
    }

    static List<AppDatabase.GmInquiryItem> listUnanswered(AppDatabase db, long roomId) {
        return query(db, roomId, "room_id=? AND status<>'answered'",
                new String[]{String.valueOf(roomId)});
    }

    static int countUnanswered(AppDatabase db, long roomId) {
        db.ensureGmPendingQuestionsTable();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM gm_pending_questions WHERE room_id=? AND status<>'answered'",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) {
                return c.getInt(0);
            }
        } catch (Exception ignored) {
            // 查询失败返回 0
        } finally {
            if (c != null) {
                try {
                    c.close();
                } catch (Exception ignored) {
                    // 关闭失败不影响结果
                }
            }
        }
        return 0;
    }

    static void markAsked(AppDatabase db, long roomId) {
        db.ensureGmPendingQuestionsTable();
        ContentValues v = new ContentValues();
        v.put("status", "asked");
        db.getWritableDatabase().update("gm_pending_questions", v,
                "room_id=? AND status='pending'", new String[]{String.valueOf(roomId)});
    }

    static void markAnswered(AppDatabase db, long roomId) {
        db.ensureGmPendingQuestionsTable();
        ContentValues v = new ContentValues();
        v.put("status", "answered");
        db.getWritableDatabase().update("gm_pending_questions", v,
                "room_id=? AND status<>'answered'", new String[]{String.valueOf(roomId)});
    }

    static void clear(AppDatabase db, long roomId) {
        db.ensureGmPendingQuestionsTable();
        try {
            db.getWritableDatabase().delete("gm_pending_questions", "room_id=?",
                    new String[]{String.valueOf(roomId)});
        } catch (Exception ignored) {
            // 清理失败不影响调用方
        }
    }
}