package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** gm_citations 的读写（V3-017 从 GmQaStore 外提，SQL 与去重键逐字不变）。 */
final class GmCitationStore {

    private GmCitationStore() { }

    static void insert(AppDatabase db, long roomId, String memberName, long demandRoomId,
                       String demandTitle, String demandGoal, long qaArchiveId,
                       String asker, String question, String answer) {
        if (roomId <= 0L || question == null || question.trim().isEmpty()) {
            return;
        }
        String q = question.trim();
        try {
            ContentValues v = new ContentValues();
            v.put("room_id", roomId);
            v.put("member_name", memberName == null ? "" : memberName);
            v.put("demand_room_id", demandRoomId);
            v.put("demand_title", demandTitle == null ? "" : demandTitle);
            v.put("demand_goal", demandGoal == null ? "" : demandGoal);
            v.put("qa_archive_id", qaArchiveId);
            v.put("asker", asker == null ? "" : asker);
            v.put("question", q);
            v.put("answer", answer == null ? "" : answer);
            v.put("created_at", System.currentTimeMillis());
            v.put("is_read", 0);
            int n = db.getWritableDatabase().update("gm_citations", v,
                    "room_id=? AND demand_room_id=? AND question=?",
                    new String[]{String.valueOf(roomId), String.valueOf(demandRoomId), q});
            if (n == 0) {
                db.getWritableDatabase().insert("gm_citations", null, v);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("insertGmCitation", e.getMessage()));
        }
    }

    static int countUnread(AppDatabase db, long roomId) {
        return DbCount.query(db,
                "SELECT COUNT(*) FROM gm_citations WHERE room_id=? AND is_read=0",
                new String[]{String.valueOf(roomId)});
    }

    static List<AppDatabase.GmCitation> list(AppDatabase db, long roomId) {
        List<AppDatabase.GmCitation> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, room_id, member_name, demand_room_id, demand_title, demand_goal,"
                            + " qa_archive_id, asker, question, answer, created_at, is_read"
                            + " FROM gm_citations WHERE room_id=?"
                            + " ORDER BY demand_room_id DESC, id ASC",
                    new String[]{String.valueOf(roomId)});
            while (c.moveToNext()) {
                AppDatabase.GmCitation x = new AppDatabase.GmCitation();
                x.id = c.getLong(0);
                x.roomId = c.getLong(1);
                x.memberName = c.getString(2);
                x.demandRoomId = c.getLong(3);
                x.demandTitle = c.getString(4);
                x.demandGoal = c.getString(5);
                x.qaArchiveId = c.getLong(6);
                x.asker = c.getString(7);
                x.question = c.getString(8);
                x.answer = c.getString(9);
                x.createdAt = c.getLong(10);
                x.isRead = c.getInt(11) == 1;
                out.add(x);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("listGmCitations", e.getMessage()));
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

    static int countDemands(AppDatabase db, long roomId) {
        return DbCount.query(db,
                "SELECT COUNT(DISTINCT demand_room_id) FROM gm_citations WHERE room_id=?",
                new String[]{String.valueOf(roomId)});
    }

    static void markRead(AppDatabase db, long roomId) {
        try {
            ContentValues v = new ContentValues();
            v.put("is_read", 1);
            db.getWritableDatabase().update("gm_citations", v, "room_id=?",
                    new String[]{String.valueOf(roomId)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("markGmCitationsRead", e.getMessage()));
        }
    }
}