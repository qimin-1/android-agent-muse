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
              ? "{\"success\":false,\"error\":\"工具未配置\"}"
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
         return "{\"success\":false,\"error\":\"管理员不参与讨论，无需做收敛确认\"}";
      }
      long mid = h.speakingMemberId(roomId);
      if (mid <= 0L) {
         return "{\"success\":false,\"error\":\"当前没有正在发言的角色，无法确认收敛\"}";
      }
      return "{\"success\":true,\"message\":\"已记录你的最终确认（跨轮有效，之后不必每轮重复）。\"}";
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
         return "{\"success\":false,\"error\":\"demand_id 必填（用 search_user_archive 拿到的 demand_id）\"}";
      }
      String kw = args.optString("keyword", "").trim();
      int offset = Math.max(0, args.optInt("offset", 0));
      int limit = args.optInt("limit", 20);
      if (limit <= 0) limit = 20;
      int total = db.countGmQaPairs(demandId, kw);
      if (total == 0) {
         return "{\"success\":false,\"error\":\"这个需求下没有匹配的问答"
                 + (kw.isEmpty() ? "" : "（关键词：" + kw + "）")
                 + "。换个关键词，或用 search_user_archive 换一个需求。\"}";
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
         return "{\"success\":false,\"error\":\"content 不能为空（要存下来的压缩结论）\"}";
      }
      long mid = h.speakingMemberId(roomId);
      if (mid <= 0L) {
         return "{\"success\":false,\"error\":\"当前没有正在发言的角色，无法写入压缩结论\"}";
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
                          "#" + m.seq + " 的资料", bag);
                  if (pid > 0) ++pooled;
               }
            }
         }
      } catch (Exception e) {
         this.h.logWarn("VC_GM", "资料入池失败: " + e.getMessage());
      }
      return pooled;
   }

   private String overBudgetResponse(int tok) throws Exception {
         return new JSONObject().put("success", false)
                 .put("error", "你压缩出的结论 " + tok + " token，超过资料额度 "
                         + AiClient.TOOLS_DETAIL_TOKEN_CAP + " token（超出 "
                         + (tok - AiClient.TOOLS_DETAIL_TOKEN_CAP) + "），没有写入。"
                         + "资料额度是原文和结论合起来的那一份；"
                         + "你可以改小后重新调用；原始资料仍在共享资料池里，"
                         + "需要细节时用 search_material_pool / fetch_material_pool 取回。")
                 .toString();
   }

   private String memorySavedResponse(String content, int tok, boolean dropRaw, int pooled) throws Exception {
      return new JSONObject().put("success", true)
              .put("message", "已存下你的压缩结论（" + content.length() + " 字 ≈ " + tok
                      + " token；资料额度共 " + AiClient.TOOLS_DETAIL_TOKEN_CAP + "，"
                      + "原文和结论合起来算）。"
                      + "它和你抓回的原文一样，会随你之后每轮发言注入上下文，"
                      + "所以被压掉的原文不会让你丢失这些结论。"
                      + (dropRaw
                         ? ("已把 " + pooled + " 份原始资料移出你的上下文并放进**共享资料池**"
                            + "（你自己或别人以后都能用 search_material_pool 搜到、"
                            + "fetch_material_pool 按需取回）。")
                         : "原始资料目前仍留在你的上下文里；"
                           + "想让它们不再占位，下次调用时传 drop_raw_materials=true。"))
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
         return "{\"success\":false,\"error\":\"pool_id 必填（从 search_material_pool 得到）\"}";
      }
      int offset = Math.max(0, args.optInt("offset_chars", 0));
      int maxChars = args.optInt("max_chars", 6000);
      if (maxChars <= 0) maxChars = 6000;
      if (maxChars > 20000) maxChars = 20000;

      long total = db.gmPoolContentLen(roomId, pid);
      if (total <= 0L) {
         return "{\"success\":false,\"error\":\"池子里没有 pool_id=" + pid + " 的资料（它可能是别的群的编号，"
                 + "只有本群池子里的资料能取）\"}";
      }
      String part = db.fetchGmPoolContent(roomId, pid, offset, maxChars);
      if (part == null || part.isEmpty()) {
         return "{\"success\":false,\"error\":\"pool_id=" + pid + " 已在末尾（该资料共 "
                 + total + " 字，offset=" + offset + " 超出）\"}";
      }
      return new JSONObject().put("success", true)
              .put("content", GmToolText.poolContent(pid, part, offset, total)).toString();
   }

}