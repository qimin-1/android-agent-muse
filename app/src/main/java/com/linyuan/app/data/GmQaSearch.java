package com.linyuan.app.data;

import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** 用户信息库的房间检索与问答分页（V3-017 从 GmQaStore 外提，SQL 逐字不变）。 */
final class GmQaSearch {

    private GmQaSearch() { }

    static List<AppDatabase.GmQaRoomBrief> searchRooms(AppDatabase db, String keyword, int limit) {
        List<AppDatabase.GmQaRoomBrief> out = new ArrayList<>();
        Cursor c = null;
        try {
            String kw = keyword == null ? "" : keyword.trim();
            String sql = "SELECT room_id, room_title, room_goal,"
                    + " COUNT(*) AS cnt,"
                    + " SUM(CASE WHEN answered=1 THEN 1 ELSE 0 END) AS ans,"
                    + " MAX(created_at) AS lastAt"
                    + " FROM gm_qa_archive";
            String[] args = null;
            if (!kw.isEmpty()) {
                sql += " WHERE room_title LIKE ? OR room_goal LIKE ?";
                String like = "%" + kw + "%";
                args = new String[]{like, like};
            }
            sql += " GROUP BY room_id, room_title, room_goal"
                 + " ORDER BY lastAt DESC LIMIT " + Math.max(1, Math.min(limit, 200));
            c = db.getReadableDatabase().rawQuery(sql, args);
            while (c.moveToNext()) {
                AppDatabase.GmQaRoomBrief b = new AppDatabase.GmQaRoomBrief();
                b.roomId = c.getLong(0);
                b.roomTitle = c.getString(1);
                b.roomGoal = c.getString(2);
                b.pairCount = c.getInt(3);
                b.answeredCount = c.getInt(4);
                b.lastAt = c.getLong(5);
                out.add(b);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("searchGmQaRooms", e.getMessage()));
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

    static List<AppDatabase.GmQaPair> fetchPairs(AppDatabase db, long roomId, String keyword,
                                                int offset, int limit) {
        List<AppDatabase.GmQaPair> out = new ArrayList<>();
        Cursor c = null;
        try {
            String sql = "SELECT id, room_id, room_title, room_goal, asker, question,"
                    + " answer, answered, created_at, answered_at FROM gm_qa_archive WHERE room_id=?";
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(roomId));
            String kw = keyword == null ? "" : keyword.trim();
            if (!kw.isEmpty()) {
                sql += " AND (question LIKE ? OR answer LIKE ?)";
                String like = "%" + kw + "%";
                args.add(like);
                args.add(like);
            }
            sql += " ORDER BY id ASC LIMIT " + Math.max(1, Math.min(limit, 100))
                 + " OFFSET " + Math.max(0, offset);
            c = db.getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
            while (c.moveToNext()) {
                AppDatabase.GmQaPair p = new AppDatabase.GmQaPair();
                p.id = c.getLong(0);
                p.roomId = c.getLong(1);
                p.roomTitle = c.getString(2);
                p.roomGoal = c.getString(3);
                p.asker = c.getString(4);
                p.question = c.getString(5);
                p.answer = c.getString(6);
                p.answered = c.getInt(7) == 1;
                p.createdAt = c.getLong(8);
                p.answeredAt = c.getLong(9);
                out.add(p);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("fetchGmQaPairs", e.getMessage()));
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

    static int countPairs(AppDatabase db, long roomId, String keyword) {
        Cursor c = null;
        try {
            String sql = "SELECT COUNT(*) FROM gm_qa_archive WHERE room_id=?";
            List<String> args = new ArrayList<>();
            args.add(String.valueOf(roomId));
            String kw = keyword == null ? "" : keyword.trim();
            if (!kw.isEmpty()) {
                sql += " AND (question LIKE ? OR answer LIKE ?)";
                String like = "%" + kw + "%";
                args.add(like);
                args.add(like);
            }
            c = db.getReadableDatabase().rawQuery(sql, args.toArray(new String[0]));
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
}