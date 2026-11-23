package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.json.JSONObject;

import java.util.List;

/** 成员可用的群聊工具：提问板、收敛确认、需求档案、资料池、资料压缩。 */
final class GmGroupToolHandler {

   /** 群聊工具真正用到的那几个数据库方法：收窄成接口后，用假实现就能在 JVM 单测里跑遍所有分支。 */
   interface Db {
      List<AppDatabase.GmQaRoomBrief> searchGmQaRooms(String keyword, int limit);
      int countGmQaArchiveRooms();
      int countGmQaPairs(long demandId, String keyword);
      List<AppDatabase.GmQaPair> fetchGmQaPairs(long demandId, String keyword, int offset, int limit);
      void insertGmCitation(long roomId, String memberName, long demandRoomId, String demandTitle, String demandGoal,
                            long qaArchiveId, String asker, String question, String answer);
      AppDatabase.GmMember getGmMember(long memberId);
      List<AppDatabase.GmMessage> listGmMessagesBySpeaker(long roomId, String speaker);
      long insertGmPoolItem(long roomId, String owner, String sourceTag, String content);
      boolean setGmAgentMemory(long roomId, long memberId, String content, boolean dropRaw);
      List<AppDatabase.GmPoolItem> searchGmPool(long roomId, String keyword, int limit);
      long[] poolStats(long roomId);
      long gmPoolContentLen(long roomId, long id);
      String fetchGmPoolContent(long roomId, long id, int offsetChars, int maxChars);
   }

   interface Host {
      Db db();

      long speakingMemberId(long roomId);

      String currentSpeakerName(long roomId);

      String buildQuestionBoard(long roomId, boolean includeAnswered);

      AiClient.ToolHandler webToolHandler();

      void logWarn(String tag, String msg);
   }

   private final Host h;

   GmGroupToolHandler(Host h) {
      this.h = h;
   }

   private static String errorJson(String msg) {
      return "{\"success\":false,\"error\":\"" + msg + "\"}";
   }

   private static String messageJson(String msg) {
      return "{\"success\":true,\"message\":\"" + msg + "\"}";
   }

   String handle(long roomId, String name, JSONObject args, String citeOwnerOverride) throws Exception {
      Db db = this.h.db();
      if ("read_questions".equals(name)) {
         return handleReadQuestions(roomId);
      }
      if ("confirm_convergence".equals(name)) {
         return handleConfirmConvergence(roomId, citeOwnerOverride);
      }
      if ("search_user_archive".equals(name)) {
         return handleSearchUserArchive(roomId, args, db);
      }
      if ("fetch_user_archive".equals(name)) {
         return handleFetchUserArchive(roomId, args, citeOwnerOverride, db);
      }
      if ("remember_research".equals(name)) {
         return handleRememberResearch(roomId, args, db);
      }
      if ("search_material_pool".equals(name)) {
         return handleSearchMaterialPool(roomId, args, db);
      }
      if ("fetch_material_pool".equals(name)) {
         return handleFetchMaterialPool(roomId, args, db);
      }

      AiClient.ToolHandler web = h.webToolHandler();
      return web == null
              ? errorJson(GmGroupToolText.toolNotConfigured())
              : web.handle(name, args);
   }

   private String handleReadQuestions(long roomId) throws Exception {
      return new JSONObject()
              .put("success", true)
              .put("board", h.buildQuestionBoard(roomId, true))
              .toString();
   }

   private String handleConfirmConvergence(long roomId, String citeOwnerOverride) {
      if (citeOwnerOverride != null) {
         return errorJson(GmGroupToolText.adminNoConvergence());
      }
      long mid = h.speakingMemberId(roomId);
      if (mid <= 0L) {
         return errorJson(GmGroupToolText.noSpeakerForConvergence());
      }
      return messageJson(GmGroupToolText.convergenceConfirmed());
   }

   private String handleSearchUserArchive(long roomId, org.json.JSONObject args, Db db) throws Exception {
      String kw = args == null ? "" : args.optString("keyword", "").trim();
      int limit = args == null ? 30 : args.optInt("limit", 30);
      if (limit <= 0) limit = 30;
      List<AppDatabase.GmQaRoomBrief> rooms = db.searchGmQaRooms(kw, limit);
      int totalRooms = 0;
      try { totalRooms = db.countGmQaArchiveRooms(); } catch (Exception ignored) { }
      return new JSONObject().put("success", true)
              .put("list", GmToolText.archiveList(rooms, totalRooms, kw)).toString();
   }

   private String handleFetchUserArchive(long roomId, org.json.JSONObject args, String citeOwnerOverride, Db db) throws Exception {
      long demandId = args == null ? 0L : args.optLong("demand_id", 0L);
      if (demandId <= 0L) {
         return errorJson(GmGroupToolText.demandIdRequired());
      }
      String kw = args.optString("keyword", "").trim();
      int offset = Math.max(0, args.optInt("offset", 0));
      int limit = args.optInt("limit", 20);
      if (limit <= 0) limit = 20;
      int total = db.countGmQaPairs(demandId, kw);
      if (total == 0) {
         return errorJson(GmGroupToolText.noMatchedPairs(kw));
      }
      List<AppDatabase.GmQaPair> pairs = db.fetchGmQaPairs(demandId, kw, offset, limit);
      if (citeOwnerOverride == null) {
         String who = h.currentSpeakerName(roomId);
         if (who != null && !who.trim().isEmpty()) {
            try {
               String dTitle = pairs.isEmpty() ? null : pairs.get(0).roomTitle;
               String dGoal = pairs.isEmpty() ? null : pairs.get(0).roomGoal;
               for (AppDatabase.GmQaPair p : pairs) {
                  db.insertGmCitation(roomId, who, demandId, dTitle, dGoal, p.id,
                          p.asker, p.question, p.answer);
               }
            } catch (Exception ignored) { }
         }
      }
      return new JSONObject().put("success", true)
              .put("content", GmToolText.archivePairs(pairs, total, kw, offset, demandId)).toString();
   }

   private String handleRememberResearch(long roomId, org.json.JSONObject args, Db db) throws Exception {
      String content = args == null ? "" : args.optString("content", "").trim();
      if (content.isEmpty()) {
         return errorJson(GmGroupToolText.contentRequired());
      }
      long mid = h.speakingMemberId(roomId);
      if (mid <= 0L) {
         return errorJson(GmGroupToolText.noSpeakerForMemory());
      }
      boolean dropRaw = args != null && args.optBoolean("drop_raw_materials", false);

      int pooled = dropRaw ? poolOwnMaterials(roomId, mid, db) : 0;
      int tok = AiClient.estimateTokensText(content);
      boolean ok = db.setGmAgentMemory(roomId, mid, content, dropRaw);

      if (!ok) {
         return overBudgetResponse(tok);
      }
      return memorySavedResponse(content, tok, dropRaw, pooled);
   }

   private int poolOwnMaterials(long roomId, long mid, Db db) {
      int pooled = 0;
      AppDatabase.GmMember me = null;
      try { me = db.getGmMember(mid); } catch (Exception ignored) { }
      String myName = me == null ? null : me.name;
      try {
         List<AppDatabase.GmMessage> own = db.listGmMessagesBySpeaker(roomId, myName);
         if (own != null) {
            for (AppDatabase.GmMessage m : own) {
               if ("system".equals(m.kind) || m.content == null) continue;
               String bag = GmToolText.materialBodyOf(m.content);
               if (!bag.isEmpty()) {
                  long pid = db.insertGmPoolItem(roomId, myName,
                          GmGroupToolText.pooledTag(m.seq), bag);
                  if (pid > 0) ++pooled;
               }
            }
         }
      } catch (Exception e) {
         this.h.logWarn("VC_GM", GmGroupToolText.poolFailed(e.getMessage()));
      }
      return pooled;
   }

   private String overBudgetResponse(int tok) throws Exception {
         return new JSONObject().put("success", false)
                 .put("error", GmGroupToolText.overBudget(tok))
                 .toString();
   }

   private String memorySavedResponse(String content, int tok, boolean dropRaw, int pooled) throws Exception {
      return new JSONObject().put("success", true)
              .put("message", GmGroupToolText.memorySaved(content.length(), tok, dropRaw, pooled))
              .toString();
   }

   private String handleSearchMaterialPool(long roomId, org.json.JSONObject args, Db db) throws Exception {
      String kw = args == null ? "" : args.optString("keyword", "").trim();
      int limit = args == null ? 30 : args.optInt("limit", 30);
      if (limit <= 0) limit = 30;
      List<AppDatabase.GmPoolItem> items = db.searchGmPool(roomId, kw, limit);
      long[] st = db.poolStats(roomId);
      return new JSONObject().put("success", true)
              .put("list", GmToolText.poolList(items, st[0], st[1], kw)).toString();
   }

   private String handleFetchMaterialPool(long roomId, org.json.JSONObject args, Db db) throws Exception {
      long pid = args == null ? 0L : args.optLong("pool_id", 0L);
      if (pid <= 0L) {
         return errorJson(GmGroupToolText.poolIdRequired());
      }
      int offset = Math.max(0, args.optInt("offset_chars", 0));
      int maxChars = args.optInt("max_chars", 6000);
      if (maxChars <= 0) maxChars = 6000;
      if (maxChars > 20000) maxChars = 20000;

      long total = db.gmPoolContentLen(roomId, pid);
      if (total <= 0L) {
         return errorJson(GmGroupToolText.poolNotFound(pid));
      }
      String part = db.fetchGmPoolContent(roomId, pid, offset, maxChars);
      if (part == null || part.isEmpty()) {
         return errorJson(GmGroupToolText.poolEnd(pid, total, offset));
      }
      return new JSONObject().put("success", true)
              .put("content", GmToolText.poolContent(pid, part, offset, total)).toString();
   }

}