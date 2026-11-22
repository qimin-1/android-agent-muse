package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** 拼装单个角色本轮看到的房间上下文：目标、用户事实、资料池、发言顺序、进度与历史记录。 */
final class GmContextBuilder {

   interface Host {
      Source source();
      String firstUserAskFull(long roomId, List<AppDatabase.GmMessage> msgs);
      String buildQuestionBoard(long roomId, boolean forTool);
      List<AppDatabase.GmMember> orderMembersForRound(List<AppDatabase.GmMember> members);
      Map<Long, RoomRun> roomRuns();
      Convergence computeConvergence(long roomId, RoomRun run);
      long estimateRoomTokens(long roomId);
      Map<Long, Long> memStoreTokOf();
      String selfToolsOnly(long roomId, String name, long stashMemberId, boolean onlyCalls, long memStoreTok);
   }

   /** 本类只用到这些读接口；收窄成接口后可以用假数据做单测。 */
   interface Source {
      AppDatabase.GmRoom getGmRoom(long roomId);
      List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit);
      AppDatabase.GmMember getGmMember(long memberId);
      List<AppDatabase.GmMessage> listGmUserMessages(long roomId);
      List<AppDatabase.GmBasicInfo> listInjectedBasicInfo(long roomId);
      int countGmQaArchive();
      int countGmQaArchiveRooms();
      long[] poolStats(long roomId);
      List<AppDatabase.GmMember> listGmMembers(long roomId);
      long lastGmRoundBoundaryId(long roomId);
      java.util.Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought);
      AppDatabase.GmAgentMemory getGmAgentMemory(long roomId, long memberId);
   }

   static Source of(AppDatabase db) {
      return new Source() {
         public AppDatabase.GmRoom getGmRoom(long roomId) { return db.getGmRoom(roomId); }
         public List<AppDatabase.GmMessage> listGmMessages(long roomId, int limit) { return db.listGmMessages(roomId, limit); }
         public AppDatabase.GmMember getGmMember(long memberId) { return db.getGmMember(memberId); }
         public List<AppDatabase.GmMessage> listGmUserMessages(long roomId) { return db.listGmUserMessages(roomId); }
         public List<AppDatabase.GmBasicInfo> listInjectedBasicInfo(long roomId) { return db.listInjectedBasicInfo(roomId); }
         public int countGmQaArchive() { return db.countGmQaArchive(); }
         public int countGmQaArchiveRooms() { return db.countGmQaArchiveRooms(); }
         public long[] poolStats(long roomId) { return db.poolStats(roomId); }
         public List<AppDatabase.GmMember> listGmMembers(long roomId) { return db.listGmMembers(roomId); }
         public long lastGmRoundBoundaryId(long roomId) { return db.lastGmRoundBoundaryId(roomId); }
         public java.util.Set<Long> gmRoundMemberIds(long roomId, long afterMsgId, boolean isThought) {
            return db.gmRoundMemberIds(roomId, afterMsgId, isThought);
         }
         public AppDatabase.GmAgentMemory getGmAgentMemory(long roomId, long memberId) {
            return db.getGmAgentMemory(roomId, memberId);
         }
      };
   }

   private final Host h;

   GmContextBuilder(Host h) {
      this.h = h;
   }

   String buildRoomContext(long roomId, int contextLimit, long forMemberId, int round) {
      AppDatabase.GmRoom room = this.h.source().getGmRoom(roomId);
      StringBuilder sb = new StringBuilder();
      appendGlobalPrompt(sb, room);

      List<AppDatabase.GmMessage> msgs = this.h.source().listGmMessages(roomId, 1500);

      AppDatabase.GmMember self = forMemberId > 0L ? this.h.source().getGmMember(forMemberId) : null;
      if (self != null) {
         appendGoalAnchor(sb, roomId, room, msgs, self);
         appendUserFacts(sb, roomId);
         appendInjectedBasicInfo(sb, roomId);
         appendQaArchiveNote(sb);
         appendPoolNote(sb, roomId);
         appendSpeakingBoard(sb, roomId, self);
         appendRoundProgress(sb, roomId, room, self, round);
         appendSelfMemoryAndTools(sb, roomId, self);
         sb.append("\n───── 以下是本群全过程记录（所有人的发言，含你自己的）─────\n");
      }

      int budget = Math.max(2000, contextLimit);

      int headerCost = AiClient.estimateTokensText(sb.toString());

      int discussBudget = Math.max(2000, budget - headerCost);
      GmContextText.History history = GmContextText.history(msgs, discussBudget);

      for(String l : history.lines) {
         sb.append(l).append("\n");
      }

      if (history.lines.isEmpty()) {
         sb.append(GmContextText.emptyHistoryNote(history.anySpeech));
      }

      return sb.toString();
   }

   private void appendGlobalPrompt(StringBuilder sb, AppDatabase.GmRoom room) {
      if (room != null && room.globalPrompt != null && !room.globalPrompt.trim().isEmpty()) {
         sb.append(room.globalPrompt.trim()).append("\n\n");
      }
   }

   private void appendGoalAnchor(StringBuilder sb, long roomId, AppDatabase.GmRoom room, List<AppDatabase.GmMessage> msgs, AppDatabase.GmMember self) {
      String anchor = room != null && room.goalText != null && !room.goalText.trim().isEmpty()
              ? room.goalText.trim() : this.h.firstUserAskFull(roomId, msgs);
      if (anchor != null && !anchor.isEmpty()) {

         sb.append("【本群讨论目标（始终围绕它，不要跑题）】").append(anchor).append("\n");
      }
   }

   private void appendUserFacts(StringBuilder sb, long roomId) {
      List<AppDatabase.GmMessage> userMsgs = null;
      try { userMsgs = this.h.source().listGmUserMessages(roomId); } catch (Exception ignored) { }
      if (userMsgs != null && !userMsgs.isEmpty()) {
         sb.append("【用户的需求与回答（全部，按时间；这是最高优先级的事实依据）】\n");
         for (AppDatabase.GmMessage um : userMsgs) {
            String s = AiClient.stripMarkersPublic(um.content).trim();
            if (s.isEmpty()) continue;
            sb.append("- (#").append(um.seq).append(") ").append(s).append("\n");
         }
      }
   }

   private void appendInjectedBasicInfo(StringBuilder sb, long roomId) {
      List<AppDatabase.GmBasicInfo> injected = null;
      try { injected = this.h.source().listInjectedBasicInfo(roomId); } catch (Exception ignored) { }
      if (injected != null && !injected.isEmpty()) {

         sb.append("【用户基础信息（系统公告 · 事实依据）】\n");
         for (AppDatabase.GmBasicInfo b : injected) {

            String bc = b.content == null ? "" : b.content.trim();
            if (bc.isEmpty()) continue;
            sb.append("- ").append(bc).append("\n");
         }
      }
   }

   private void appendQaArchiveNote(StringBuilder sb) {
      try {
         int totalPairs = this.h.source().countGmQaArchive();
         if (totalPairs > 0) {
            int totalRooms = this.h.source().countGmQaArchiveRooms();
            sb.append("【用户信息库】现有 ").append(totalRooms).append(" 个需求、")
              .append(totalPairs).append(" 组「用户回答过的」问答，"
                      + "来自他以往各群聊的历史提问。\n")

              .append("（那些回答是**过去某个时间点**的记录，只能作参考、不是当前事实；"
                      + "情况会变。用 search_user_archive 列需求、"
                      + "fetch_user_archive 取某个需求下的问答。）\n");
         }
      } catch (Exception ignored) { }
   }

   private void appendPoolNote(StringBuilder sb, long roomId) {
      try {
         long[] st = this.h.source().poolStats(roomId);
         if (st[0] > 0) {
            sb.append("【共享资料池】全群已有 ").append(st[0]).append(" 份资料被移出各自上下文"
                    + "（换下场/压缩掉的都在这里，合计约 ").append(st[1]).append(" token）。\n")
              .append("（用 search_material_pool 搜、fetch_material_pool 按需分段取回。）\n");
         }
      } catch (Exception ignored) { }
   }

   private void appendSpeakingBoard(StringBuilder sb, long roomId, AppDatabase.GmMember self) {
      sb.append(this.h.buildQuestionBoard(roomId, false));

      List<AppDatabase.GmMember> orderedForBoard = this.h.orderMembersForRound(this.h.source().listGmMembers(roomId));
      long boardRoundStartId = 0L;
      java.util.Set<Long> boardSpoke = java.util.Collections.emptySet();
      java.util.Set<Long> boardPassed = java.util.Collections.emptySet();

      RoomRun boardRun = this.h.roomRuns().get(roomId);
      boolean boardMinority = boardRun != null && boardRun.minorityPhase;
      java.util.Set<Long> boardLeft = new java.util.HashSet<>();
      try {
         boardRoundStartId = this.h.source().lastGmRoundBoundaryId(roomId);
         boardSpoke = this.h.source().gmRoundMemberIds(roomId, boardRoundStartId, false);
         boardPassed = this.h.source().gmRoundMemberIds(roomId, boardRoundStartId, true);
         if (boardMinority) {
            Convergence bc = this.h.computeConvergence(roomId, boardRun);
            for (AppDatabase.GmMember mm : orderedForBoard) {
               if (mm.active && bc.notConfirmed.indexOf(mm.name) < 0
                       && !boardRun.pulledMemberIds.contains(mm.id)) {
                  boardLeft.add(mm.id);
               }
            }
         }
      } catch (Exception ignored) { }
      if (!orderedForBoard.isEmpty()) {
         GmContextText.Board board = GmContextText.board(
                 orderedForBoard, boardLeft, boardSpoke, boardPassed, self.id, boardMinority);
         sb.append(board.text);
      }
   }

   private void appendRoundProgress(StringBuilder sb, long roomId, AppDatabase.GmRoom room, AppDatabase.GmMember self, int round) {
      if (round > 0) {
         int budgetAll = room == null || room.contextLimit <= 0 ? 1000000 : room.contextLimit;
         int usedPct = (int) Math.min(100L, this.h.estimateRoomTokens(roomId) * 100L / Math.max(1, budgetAll));
         Convergence conv = this.h.computeConvergence(roomId, this.h.roomRuns().get(roomId));
         int ph = conv.phase(usedPct);
         RoomRun selfRun = this.h.roomRuns().get(roomId);
         boolean pulledBack = selfRun != null && selfRun.minorityPhase
                 && selfRun.pulledMemberIds.contains(self.id);
         sb.append(GmContextText.progress(round, ph, conv, self.name, self.confirmedRound, pulledBack));
      }
   }

   private void appendSelfMemoryAndTools(StringBuilder sb, long roomId, AppDatabase.GmMember self) {
      boolean memDropRaw = false;
      String memContent = "";
      long memStoreTok = 0L;
      try {
         AppDatabase.GmAgentMemory m = this.h.source().getGmAgentMemory(roomId, self.id);
         if (m != null) {
            memContent = m.content;
            memDropRaw = m.dropRaw;
            memStoreTok = AiClient.estimateTokensText(m.content);
         }
      } catch (Exception ignored) { }

      this.h.memStoreTokOf().put(self.id, memStoreTok);

      String selfTools = this.h.selfToolsOnly(roomId, self.name, self.id, memDropRaw, memStoreTok);
      if (!selfTools.isEmpty()) {

         sb.append(memDropRaw
                 ? "【你之前调用过的工具（记录；资料正文已按你的压缩省掉，"
                   + "需要时用 search_material_pool / fetch_material_pool 从共享池取回）】\n"
                 : "【你之前调用的工具与查到的资料（从早到晚；别人看不到这些，需要的事实请写进发言）】\n")
           .append(selfTools);
      }

      if (memContent != null && !memContent.trim().isEmpty()) {
         sb.append("【你自己整理的资料结论（你压缩后存下来的）】\n")
           .append(memContent.trim()).append("\n");
         if (memDropRaw) {

            sb.append("（原始长文已按你的压缩省掉；需要细节时重新搜索/抓取即可取回。）\n");
         }
      }
   }
}
