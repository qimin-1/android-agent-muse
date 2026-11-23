package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;

import java.util.ArrayList;
import java.util.List;

/** gm_inquiries / gm_basic_info / gm_qa_archive / gm_citations 的读写。 */
final class GmQaStore {

    private final AppDatabase db;

    GmQaStore(AppDatabase db) {
        this.db = db;
    }

    long insertGmInquiry(long roomId, String title, List<AppDatabase.GmInquiryItem> items) {
        ContentValues v = new ContentValues();
        v.put("room_id", roomId);
        v.put("title", title);
        v.put("items", inquiryItemsToJson(items));
        v.put("status", "pending");
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_inquiries", null, v);
    }

    AppDatabase.GmInquiry latestGmInquiry(long roomId) {
        Cursor c = db.getReadableDatabase().query("gm_inquiries", null, "room_id=?",
                new String[]{String.valueOf(roomId)}, null, null, "id DESC", "1");
        AppDatabase.GmInquiry out = null;
        if (c.moveToNext()) out = cursorToInquiry(c);
        c.close();
        return out;
    }

    AppDatabase.GmInquiry getGmInquiry(long id) {
        Cursor c = db.getReadableDatabase().query("gm_inquiries", null, "id=?",
                new String[]{String.valueOf(id)}, null, null, null, "1");
        AppDatabase.GmInquiry out = null;
        if (c.moveToNext()) out = cursorToInquiry(c);
        c.close();
        return out;
    }

    List<AppDatabase.GmInquiry> listGmInquiries(long roomId) {
        List<AppDatabase.GmInquiry> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().query("gm_inquiries", null, "room_id=?",
                    new String[]{String.valueOf(roomId)}, null, null, "id ASC");
            while (c.moveToNext()) out.add(cursorToInquiry(c));
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("listGmInquiries", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void updateGmInquiryAnswers(long inquiryId, List<AppDatabase.GmInquiryItem> items, String status) {
        ContentValues v = new ContentValues();
        v.put("items", inquiryItemsToJson(items));
        if (status != null) v.put("status", status);
        db.getWritableDatabase().update("gm_inquiries", v, "id=?", new String[]{String.valueOf(inquiryId)});
    }

    AppDatabase.GmInquiry cursorToInquiry(Cursor c) {
        AppDatabase.GmInquiry q = new AppDatabase.GmInquiry();
        q.id = c.getLong(c.getColumnIndexOrThrow("id"));
        q.roomId = c.getLong(c.getColumnIndexOrThrow("room_id"));
        q.title = c.getString(c.getColumnIndexOrThrow("title"));
        q.status = c.getString(c.getColumnIndexOrThrow("status"));
        q.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        q.items = inquiryItemsFromJson(c.getString(c.getColumnIndexOrThrow("items")));
        return q;
    }

    String inquiryItemsToJson(List<AppDatabase.GmInquiryItem> items) {
        org.json.JSONArray arr = new org.json.JSONArray();
        if (items != null) {
            for (AppDatabase.GmInquiryItem it : items) {
                try {
                    org.json.JSONArray opts = new org.json.JSONArray();
                    if (it.options != null) {
                        for (String o : it.options) if (o != null && !o.trim().isEmpty()) opts.put(o.trim());
                    }
                    arr.put(new org.json.JSONObject()
                            .put("asker", it.asker == null ? "" : it.asker)
                            .put("question", it.question == null ? "" : it.question)
                            .put("answer", it.answer == null ? "" : it.answer)
                            .put("options", opts)
                            .put("clarify", it.clarifyLog == null ? "" : it.clarifyLog)
                            .put("multi", it.multi));
                } catch (Exception ignored) { }
            }
        }
        return arr.toString();
    }

    List<AppDatabase.GmInquiryItem> inquiryItemsFromJson(String json) {
        List<AppDatabase.GmInquiryItem> out = new ArrayList<>();
        if (json == null || json.trim().isEmpty()) return out;
        try {
            org.json.JSONArray arr = new org.json.JSONArray(json);
            for (int i = 0; i < arr.length(); i++) {
                org.json.JSONObject o = arr.optJSONObject(i);
                if (o == null) continue;
                AppDatabase.GmInquiryItem it = new AppDatabase.GmInquiryItem();
                it.asker = o.optString("asker", "");
                it.question = o.optString("question", "");
                it.answer = o.optString("answer", "");
                it.multi = o.optBoolean("multi", false);
                it.clarifyLog = o.optString("clarify", "");
                org.json.JSONArray opts = o.optJSONArray("options");
                if (opts != null) {
                    for (int k = 0; k < opts.length(); k++) {
                        String s = opts.optString(k, "");
                        if (!s.trim().isEmpty()) it.options.add(s.trim());
                    }
                }
                out.add(it);
            }
        } catch (Exception ignored) { }
        return out;
    }

    List<AppDatabase.GmBasicInfo> listGmBasicInfo() {
        List<AppDatabase.GmBasicInfo> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, title, content, category, sort_order, created_at, updated_at"
                            + " FROM gm_basic_info ORDER BY sort_order ASC, id ASC", null);
            while (c.moveToNext()) {
                AppDatabase.GmBasicInfo b = new AppDatabase.GmBasicInfo();
                b.id = c.getLong(0);
                b.title = c.getString(1);
                b.content = c.getString(2);
                b.category = c.getString(3);
                b.sortOrder = c.getInt(4);
                b.createdAt = c.getLong(5);
                b.updatedAt = c.getLong(6);
                out.add(b);
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("listGmBasicInfo", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    long insertGmBasicInfo(String title, String content, String category) {
        try {
            ContentValues v = new ContentValues();
            v.put("title", title == null ? "" : title.trim());
            v.put("content", content == null ? "" : content.trim());
            v.put("category", category == null ? "" : category.trim());
            v.put("created_at", System.currentTimeMillis());
            v.put("updated_at", System.currentTimeMillis());
            return db.getWritableDatabase().insert("gm_basic_info", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("insertGmBasicInfo", e.getMessage()));
            return -1L;
        }
    }

    void updateGmBasicInfo(long id, String title, String content, String category) {
        try {
            ContentValues v = new ContentValues();
            v.put("title", title == null ? "" : title.trim());
            v.put("content", content == null ? "" : content.trim());
            v.put("category", category == null ? "" : category.trim());
            v.put("updated_at", System.currentTimeMillis());
            db.getWritableDatabase().update("gm_basic_info", v, "id=?", new String[]{String.valueOf(id)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("updateGmBasicInfo", e.getMessage()));
        }
    }

    void deleteGmBasicInfo(long id) {
        try {
            db.getWritableDatabase().delete("gm_basic_info", "id=?", new String[]{String.valueOf(id)});
        } catch (Exception ignored) { }
    }

    java.util.Set<Long> getInjectedBasicInfoIds(long roomId) {
        java.util.Set<Long> out = new java.util.HashSet<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT injected_basic_info FROM gm_rooms WHERE id=?",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) {
                String s = c.getString(0);
                if (s != null) {
                    for (String p : s.split(",")) {
                        try { long v = Long.parseLong(p.trim()); if (v > 0) out.add(v); }
                        catch (Exception ignored) { }
                    }
                }
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("getInjectedBasicInfoIds", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    void setInjectedBasicInfoIds(long roomId, java.util.Set<Long> ids) {
        StringBuilder sb = new StringBuilder();
        if (ids != null) {
            for (Long id : ids) {
                if (id == null || id <= 0) continue;
                if (sb.length() > 0) sb.append(",");
                sb.append(id);
            }
        }
        try {
            ContentValues v = new ContentValues();
            v.put("injected_basic_info", sb.length() == 0 ? null : sb.toString());
            db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("setInjectedBasicInfoIds", e.getMessage()));
        }
    }

    List<AppDatabase.GmBasicInfo> listInjectedBasicInfo(long roomId) {
        java.util.Set<Long> ids = getInjectedBasicInfoIds(roomId);
        List<AppDatabase.GmBasicInfo> out = new ArrayList<>();
        if (ids.isEmpty()) return out;
        for (AppDatabase.GmBasicInfo b : listGmBasicInfo()) {
            if (ids.contains(b.id)) out.add(b);
        }
        return out;
    }

    long insertGmQaArchive(long roomId, String roomTitle, String roomGoal,
                                  String asker, String question, List<String> options,
                                  String answer, long askedAt) {
        if (question == null || question.trim().isEmpty()) return -1L;

        if (answer == null || answer.trim().isEmpty()) return -1L;
        String q = question.trim();
        try {
            boolean hasAns = answer != null && !answer.trim().isEmpty();

            if (gmQaArchiveExists(roomId, q)) {
               updateGmQaArchiveAnswer(roomId, q, answer);
               return 0L;
            }
            ContentValues v = new ContentValues();
            v.put("room_id", roomId);
            v.put("room_title", roomTitle == null ? "" : roomTitle);
            v.put("room_goal", roomGoal == null ? "" : roomGoal);
            v.put("asker", asker == null ? "" : asker);
            v.put("question", q);
            v.put("options", AppDatabase.optionsToJson(options));
            v.put("answer", hasAns ? answer.trim() : "");
            v.put("answered", hasAns ? 1 : 0);
            v.put("created_at", askedAt > 0 ? askedAt : System.currentTimeMillis());
            v.put("answered_at", hasAns ? System.currentTimeMillis() : 0L);
            return db.getWritableDatabase().insert("gm_qa_archive", null, v);
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("insertGmQaArchive", e.getMessage()));
            return -1L;
        }
    }

    boolean gmQaArchiveExists(long roomId, String question) {
        if (question == null || question.trim().isEmpty()) return false;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT COUNT(*) FROM gm_qa_archive WHERE room_id=? AND question=?",
                    new String[]{String.valueOf(roomId), question.trim()});
            if (c.moveToFirst()) return c.getInt(0) > 0;
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return false;
    }

    void updateGmQaArchiveAnswer(long roomId, String question, String answer) {
        if (question == null || question.trim().isEmpty()) return;
        try {
            ContentValues v = new ContentValues();
            boolean hasAns = answer != null && !answer.trim().isEmpty();
            v.put("answer", hasAns ? answer.trim() : "");
            v.put("answered", hasAns ? 1 : 0);
            v.put("answered_at", hasAns ? System.currentTimeMillis() : 0L);
            db.getWritableDatabase().update("gm_qa_archive", v,
                    "room_id=? AND question=?",
                    new String[]{String.valueOf(roomId), question.trim()});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("updateGmQaArchiveAnswer", e.getMessage()));
        }
    }

    List<AppDatabase.GmQaPair> listGmQaArchive() {
        return queryGmQaArchive("SELECT id, room_id, room_title, room_goal, asker, question,"
                + " answer, answered, created_at, answered_at FROM gm_qa_archive"
                + " ORDER BY room_id DESC, id ASC", null);
    }

    List<AppDatabase.GmQaPair> listGmQaArchiveByRoom(long roomId) {
        return queryGmQaArchive("SELECT id, room_id, room_title, room_goal, asker, question,"
                + " answer, answered, created_at, answered_at FROM gm_qa_archive"
                + " WHERE room_id=? ORDER BY id ASC", new String[]{String.valueOf(roomId)});
    }

    List<AppDatabase.GmQaPair> queryGmQaArchive(String sql, String[] args) {
        List<AppDatabase.GmQaPair> out = new ArrayList<>();
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(sql, args);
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
            android.util.Log.w("VC_DB", GmQaStoreText.failed("queryGmQaArchive", e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    int countGmQaArchive() {
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery("SELECT COUNT(*) FROM gm_qa_archive", null);
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0;
    }

    int countGmQaArchiveRooms() {
        return DbCount.query(db,
                "SELECT COUNT(DISTINCT room_id) FROM gm_qa_archive", null);
    }

    List<AppDatabase.GmQaRoomBrief> searchGmQaRooms(String keyword, int limit) {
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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    List<AppDatabase.GmQaPair> fetchGmQaPairs(long roomId, String keyword, int offset, int limit) {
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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    int countGmQaPairs(long roomId, String keyword) {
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
            if (c.moveToFirst()) return c.getInt(0);
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return 0;
    }

    String demandTextOfRoom(long roomId) {
        try {
            AppDatabase.GmRoom r = db.getGmRoom(roomId);
            if (r != null && r.goalText != null && !r.goalText.trim().isEmpty()) {
                return r.goalText.trim();
            }
        } catch (Exception ignored) { }
        Cursor c = null;
        try {

            c = db.getReadableDatabase().rawQuery(
                    "SELECT content FROM gm_messages WHERE room_id=? AND (member_id=0 OR speaker='我')"
                            + " AND kind='chat' ORDER BY id ASC LIMIT 1",
                    new String[]{String.valueOf(roomId)});
            if (c.moveToFirst()) {
                String s = c.getString(0);
                if (s != null) {
                    s = s.trim();
                    if (s.startsWith(GmQaStoreText.requirementPrefixFull())) s = s.substring(3).trim();
                    else if (s.startsWith(GmQaStoreText.requirementPrefixAscii())) s = s.substring(3).trim();
                    return s;
                }
            }
        } catch (Exception ignored) {
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return "";
    }

    int backfillGmQaArchiveFromInquiries() {
        int inserted = 0;
        Cursor c = null;
        try {
            c = db.getReadableDatabase().rawQuery(
                    "SELECT id, room_id FROM gm_inquiries WHERE status='answered' ORDER BY room_id ASC, id ASC", null);
            List<long[]> rows = new ArrayList<>();
            while (c.moveToNext()) rows.add(new long[]{c.getLong(0), c.getLong(1)});
            c.close();
            c = null;

            java.util.HashMap<Long, String> demandCache = new java.util.HashMap<>();
            java.util.HashMap<Long, String> titleCache = new java.util.HashMap<>();
            for (long[] row : rows) {
                long inqId = row[0], roomId = row[1];
                AppDatabase.GmInquiry inq = getGmInquiry(inqId);
                if (inq == null || inq.items == null) continue;
                String title = titleCache.get(roomId);
                if (title == null) {
                    AppDatabase.GmRoom r = db.getGmRoom(roomId);
                    title = (r == null || r.title == null) ? "" : r.title;
                    titleCache.put(roomId, title);
                    demandCache.put(roomId, demandTextOfRoom(roomId));
                }
                String demand = demandCache.get(roomId);
                for (AppDatabase.GmInquiryItem x : inq.items) {
                    if (x == null || x.question == null || x.question.trim().isEmpty()) continue;
                    if (x.answer == null || x.answer.trim().isEmpty()) continue;
                    String q = x.question.trim();
                    if (gmQaArchiveExists(roomId, q)) continue;
                    long id = insertGmQaArchive(roomId, title, demand, x.asker, q,
                            x.options, x.answer, inq.createdAt);
                    if (id > 0L) ++inserted;
                }
            }
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.backfillFailed(e.getMessage()));
        } finally {
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        if (inserted > 0) {
            android.util.Log.i("VC_DB", GmQaStoreText.backfillAdded(inserted));
        }
        return inserted;
    }

    void insertGmCitation(long roomId, String memberName, long demandRoomId,
                                 String demandTitle, String demandGoal, long qaArchiveId,
                                 String asker, String question, String answer) {
        if (roomId <= 0L || question == null || question.trim().isEmpty()) return;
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

    int countUnreadGmCitations(long roomId) {
        return DbCount.query(db,
                "SELECT COUNT(*) FROM gm_citations WHERE room_id=? AND is_read=0",
                new String[]{String.valueOf(roomId)});
    }

    List<AppDatabase.GmCitation> listGmCitations(long roomId) {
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
            if (c != null) try { c.close(); } catch (Exception ignored) { }
        }
        return out;
    }

    int countGmCitationDemands(long roomId) {
        return DbCount.query(db,
                "SELECT COUNT(DISTINCT demand_room_id) FROM gm_citations WHERE room_id=?",
                new String[]{String.valueOf(roomId)});
    }

    void markGmCitationsRead(long roomId) {
        try {
            ContentValues v = new ContentValues();
            v.put("is_read", 1);
            db.getWritableDatabase().update("gm_citations", v, "room_id=?",
                    new String[]{String.valueOf(roomId)});
        } catch (Exception e) {
            android.util.Log.w("VC_DB", GmQaStoreText.failed("markGmCitationsRead", e.getMessage()));
        }
    }}
