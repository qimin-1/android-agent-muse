package com.linyuan.app.data;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import java.util.ArrayList;
import java.util.List;

/** gm_rooms 的读写，以及整房删除/复制/孤儿清理。 */
final class GmRoomStore {

    private final AppDatabase db;

    GmRoomStore(AppDatabase db) {
        this.db = db;
    }

    long insertGmRoom(String title, int contextLimit, int maxTotalMsgs, int speakIntervalSec) {
        return insertGmRoom(title, contextLimit, maxTotalMsgs, speakIntervalSec, null);
    }
    long insertGmRoom(String title, int contextLimit, int maxTotalMsgs, int speakIntervalSec, String globalPrompt) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        v.put("context_limit", contextLimit);
        v.put("max_output_tokens", 110000);
        v.put("max_total_msgs", maxTotalMsgs);
        v.put("speak_interval_sec", speakIntervalSec);

        v.put("speak_interval_max_sec", 60);
        v.put("blocked_until", 0);
        v.put("global_prompt", globalPrompt);

        v.put("goal_mode", 1);
        v.put("created_at", System.currentTimeMillis());
        return db.getWritableDatabase().insert("gm_rooms", null, v);
    }
    void setGmRoomGlobalPrompt(long roomId, String globalPrompt) {
        ContentValues v = new ContentValues();
        v.put("global_prompt", globalPrompt);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    AppDatabase.GmRoom getGmRoom(long roomId) {
        Cursor c = db.getReadableDatabase().query("gm_rooms", null, "id=?",
                new String[]{String.valueOf(roomId)}, null, null, null);
        AppDatabase.GmRoom r = null;
        if (c.moveToFirst()) {
            r = new AppDatabase.GmRoom();
            r.id = c.getLong(c.getColumnIndexOrThrow("id"));
            r.title = c.getString(c.getColumnIndexOrThrow("title"));
            r.contextLimit = c.getInt(c.getColumnIndexOrThrow("context_limit"));
            int moIdx = c.getColumnIndex("max_output_tokens");
            r.maxOutputTokens = moIdx >= 0 ? c.getInt(moIdx) : 110000;
            r.maxTotalMsgs = c.getInt(c.getColumnIndexOrThrow("max_total_msgs"));
            r.speakIntervalSec = c.getInt(c.getColumnIndexOrThrow("speak_interval_sec"));
            r.blockedUntil = c.getLong(c.getColumnIndexOrThrow("blocked_until"));
            int gpIdx = c.getColumnIndex("global_prompt");
            r.globalPrompt = gpIdx >= 0 ? c.getString(gpIdx) : null;
            int stIdx = c.getColumnIndex("started");
            r.started = stIdx >= 0 && c.getInt(stIdx) == 1;
            int gmIdx = c.getColumnIndex("goal_mode");
            r.goalMode = gmIdx >= 0 && c.getInt(gmIdx) == 1;
            int gtIdx = c.getColumnIndex("goal_text");
            r.goalText = gtIdx >= 0 ? c.getString(gtIdx) : null;
            int esIdx = c.getColumnIndex("export_state");
            r.exportState = esIdx >= 0 && c.getString(esIdx) != null ? c.getString(esIdx) : "idle";
            int enIdx = c.getColumnIndex("export_note");
            r.exportNote = enIdx >= 0 ? c.getString(enIdx) : null;
            int lrIdx = c.getColumnIndex("last_round");
            r.lastRound = lrIdx >= 0 ? c.getInt(lrIdx) : 0;
            int lmIdx = c.getColumnIndex("last_member_id");
            r.lastMemberId = lmIdx >= 0 ? c.getLong(lmIdx) : 0L;
            int simIdx = c.getColumnIndex("speak_interval_max_sec");
            r.speakIntervalMaxSec = simIdx >= 0 ? c.getInt(simIdx) : 0;
            int ninIdx = c.getColumnIndex("no_interval");
            r.noInterval = ninIdx >= 0 && c.getInt(ninIdx) == 1;
            int lmIdx2 = c.getColumnIndex("lang_mode");
            r.langMode = lmIdx2 >= 0 ? c.getInt(lmIdx2) : 1;
            r.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
        }
        c.close();
        return r;
    }
    void setGmRoomGoalMode(long roomId, boolean on, String goalText) {
        ContentValues v = new ContentValues();
        v.put("goal_mode", on ? 1 : 0);
        if (goalText != null) v.put("goal_text", goalText);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomExportState(long roomId, String state, String note) {
        ContentValues v = new ContentValues();
        v.put("export_state", state == null ? "idle" : state);
        v.put("export_note", note);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    List<AppDatabase.GmRoom> listGmRooms() {
        List<AppDatabase.GmRoom> out = new ArrayList<>();
        Cursor c = db.getReadableDatabase().query("gm_rooms", null, null, null, null, null, "id DESC");
        while (c.moveToNext()) {
            AppDatabase.GmRoom r = new AppDatabase.GmRoom();
            r.id = c.getLong(c.getColumnIndexOrThrow("id"));
            r.title = c.getString(c.getColumnIndexOrThrow("title"));
            r.contextLimit = c.getInt(c.getColumnIndexOrThrow("context_limit"));
            int moIdx = c.getColumnIndex("max_output_tokens");
            r.maxOutputTokens = moIdx >= 0 ? c.getInt(moIdx) : 110000;
            r.maxTotalMsgs = c.getInt(c.getColumnIndexOrThrow("max_total_msgs"));
            r.speakIntervalSec = c.getInt(c.getColumnIndexOrThrow("speak_interval_sec"));
            r.blockedUntil = c.getLong(c.getColumnIndexOrThrow("blocked_until"));
            int gpIdx = c.getColumnIndex("global_prompt");
            r.globalPrompt = gpIdx >= 0 ? c.getString(gpIdx) : null;
            int stIdx = c.getColumnIndex("started");
            r.started = stIdx >= 0 && c.getInt(stIdx) == 1;
            int lrIdx = c.getColumnIndex("last_round");
            r.lastRound = lrIdx >= 0 ? c.getInt(lrIdx) : 0;
            int lmIdx = c.getColumnIndex("last_member_id");
            r.lastMemberId = lmIdx >= 0 ? c.getLong(lmIdx) : 0L;
            int simIdx = c.getColumnIndex("speak_interval_max_sec");
            r.speakIntervalMaxSec = simIdx >= 0 ? c.getInt(simIdx) : 0;
            int ninIdx = c.getColumnIndex("no_interval");
            r.noInterval = ninIdx >= 0 && c.getInt(ninIdx) == 1;
            int lmIdx2 = c.getColumnIndex("lang_mode");
            r.langMode = lmIdx2 >= 0 ? c.getInt(lmIdx2) : 1;
            r.createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"));
            out.add(r);
        }
        c.close();
        return out;
    }
    void updateGmRoomSettings(long roomId, int contextLimit, int maxTotalMsgs, int speakIntervalSec) {
        updateGmRoomSettings(roomId, contextLimit, maxTotalMsgs, speakIntervalSec, 110000);
    }
    void updateGmRoomSettings(long roomId, int contextLimit, int maxTotalMsgs, int speakIntervalSec, int maxOutputTokens) {
        ContentValues v = new ContentValues();
        v.put("max_output_tokens", maxOutputTokens);
        v.put("context_limit", contextLimit);
        v.put("max_total_msgs", maxTotalMsgs);
        v.put("speak_interval_sec", speakIntervalSec);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomNoInterval(long roomId, boolean on) {
        ContentValues v = new ContentValues();
        v.put("no_interval", on ? 1 : 0);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomIntervalRange(long roomId, int minSec, int maxSec) {
        ContentValues v = new ContentValues();
        v.put("speak_interval_sec", Math.max(1, minSec));
        v.put("speak_interval_max_sec", Math.max(0, maxSec));
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomBlockedUntil(long roomId, long until) {
        ContentValues v = new ContentValues();
        v.put("blocked_until", until);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomLangMode(long roomId, int mode) {
        ContentValues v = new ContentValues();
        v.put("lang_mode", Math.max(0, Math.min(3, mode)));
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomTitle(long roomId, String title) {
        ContentValues v = new ContentValues();
        v.put("title", title);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomStarted(long roomId, boolean started) {
        ContentValues v = new ContentValues();
        v.put("started", started ? 1 : 0);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void setGmRoomProgress(long roomId, int round, long memberId) {
        ContentValues v = new ContentValues();
        v.put("last_round", round);
        v.put("last_member_id", memberId);
        db.getWritableDatabase().update("gm_rooms", v, "id=?", new String[]{String.valueOf(roomId)});
    }
    void clearGmRoomProgress(long roomId) {
        setGmRoomProgress(roomId, 0, 0L);
    }
    void deleteGmRoom(long roomId) {

      SQLiteDatabase wdb = db.getWritableDatabase();
      wdb.beginTransaction();
      try {
         wdb.delete("gm_messages", "room_id=?", new String[]{String.valueOf(roomId)});
         wdb.delete("gm_members", "room_id=?", new String[]{String.valueOf(roomId)});

         wdb.delete("gm_inquiries", "room_id=?", new String[]{String.valueOf(roomId)});
         wdb.delete("gm_docs", "room_id=?", new String[]{String.valueOf(roomId)});
         db.clearGmPendingQuestions(roomId);

         deleteScoped(wdb, "gm_feedback", roomId);
         deleteScoped(wdb, "gm_admin_messages", roomId);
         deleteScoped(wdb, "gm_anomalies", roomId);
         deleteScoped(wdb, "gm_admin_proposals", roomId);
         deleteScoped(wdb, "gm_admin_config", roomId);

         deleteScoped(wdb, "gm_agent_memory", roomId);
         deleteScoped(wdb, "gm_material_pool", roomId);

         deleteScoped(wdb, "gm_citations", roomId);
         wdb.delete("gm_rooms", "id=?", new String[]{String.valueOf(roomId)});
         wdb.setTransactionSuccessful();
      } finally {
         wdb.endTransaction();
      }
   }

   /**
    * 删房间时的可选表清理：这些表是懒建的（gm_feedback / gm_admin_* / gm_citations 等），
    * 全新库里可能还没有；缺表只跳过这一张，不能让整笔删除回滚、房间留着删不掉。
    */
   private static void deleteScoped(SQLiteDatabase wdb, String table, long roomId) {
      try {
         wdb.delete(table, "room_id=?", new String[]{String.valueOf(roomId)});
      } catch (Exception ignored) {
         // 表还没建 = 这段数据本来就不存在。
      }
   }
    int cleanupOrphanGmData() {
      int total = 0;
      try {

         java.util.HashSet<Long> alive = new java.util.HashSet<>();
         Cursor c = null;
         try {
            c = db.getReadableDatabase().rawQuery("SELECT id FROM gm_rooms", null);
            while (c.moveToNext()) alive.add(c.getLong(0));
         } finally { if (c != null) try { c.close(); } catch (Exception ignored) { } }

         String[] tables = {"gm_messages", "gm_members", "gm_inquiries", "gm_docs",
                 "gm_pending_questions", "gm_feedback", "gm_admin_messages",
                 "gm_anomalies", "gm_admin_proposals", "gm_admin_config",

                 "gm_agent_memory", "gm_material_pool", "gm_citations"};
         java.util.HashSet<Long> orphans = new java.util.HashSet<>();
         for (String t : tables) {
            Cursor cur = null;
            try {
               cur = db.getReadableDatabase().rawQuery("SELECT DISTINCT room_id FROM " + t, null);
               while (cur.moveToNext()) {
                  long rid = cur.getLong(0);
                  if (!alive.contains(rid)) orphans.add(rid);
               }
            } catch (Exception ignored) {

            } finally { if (cur != null) try { cur.close(); } catch (Exception ignored) { } }
         }
         if (orphans.isEmpty()) return 0;

         android.database.sqlite.SQLiteDatabase wdb = db.getWritableDatabase();
         wdb.beginTransaction();
         try {
            for (long rid : orphans) {
               String[] arg = new String[]{String.valueOf(rid)};
               for (String t : tables) {
                  try { total += wdb.delete(t, "room_id=?", arg); } catch (Exception ignored) { }
               }
            }
            wdb.setTransactionSuccessful();
         } finally {
            try { wdb.endTransaction(); } catch (Exception ignored) { }
         }
         android.util.Log.i("VC_DB", GmRoomStoreText.cleanupDone(orphans.size(), total));
      } catch (Exception e) {
         android.util.Log.w("VC_DB", GmRoomStoreText.cleanupFailed(e.getMessage()));
      }
      return total;
   }
    long duplicateGmRoom(long srcRoomId, String newTitle) {
        AppDatabase.GmRoom src = getGmRoom(srcRoomId);
        if (src == null) return -1;

        SQLiteDatabase wdb = db.getWritableDatabase();
        wdb.beginTransaction();
        try {
            long newId = insertGmRoom(newTitle, src.contextLimit, src.maxTotalMsgs,
                    src.speakIntervalSec, src.globalPrompt);

            for (AppDatabase.GmMember m : db.listGmMembers(srcRoomId)) {
                long mid = db.insertGmMember(newId, m.name, m.avatar, m.roleDesc, m.prompt,
                        m.model, m.baseUrl, m.apiKey, m.canSearch, m.maxMsgs, m.isDefault);

                wdb.execSQL(
                        "UPDATE gm_members SET think_level = ?, active = ?, phase = ?, manual_standby = ?, sort_order = ? WHERE id = ?",
                        new Object[]{m.thinkLevel, m.active ? 1 : 0, m.phase, m.manualStandby ? 1 : 0, m.sortOrder, mid});
            }
            wdb.setTransactionSuccessful();
            return newId;
        } finally {
            wdb.endTransaction();
        }
    }}
