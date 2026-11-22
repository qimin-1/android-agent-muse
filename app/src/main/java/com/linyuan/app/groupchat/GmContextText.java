package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/** 角色上下文里的三段纯文本：本轮发言顺序板、当前进度、按预算裁过的历史记录。 */
final class GmContextText {

   private GmContextText() { }

   static final class Board {
      final String text;
      final int selfPos;
      final int totalPos;
      final List<String> silent;

      Board(String text, int selfPos, int totalPos, List<String> silent) {
         this.text = text;
         this.selfPos = selfPos;
         this.totalPos = totalPos;
         this.silent = silent;
      }
   }

   /** 发言顺序板；left=本轮不参与的已确认角色，spoke/passed=本轮已发言/已选择不发言。 */
   static Board board(List<AppDatabase.GmMember> ordered,
                      Set<Long> left,
                      Set<Long> spoke,
                      Set<Long> passed,
                      long selfId,
                      boolean minorityPhase) {
      if (ordered == null || ordered.isEmpty()) return new Board("", 0, 0, new ArrayList<>());

      int selfPos = selfBoardPos(ordered, left, selfId);
      int boardPos = 0;
      List<String> silent = new ArrayList<>();
      StringBuilder board = new StringBuilder();
      for (AppDatabase.GmMember mm : ordered) {
         if (!mm.active) continue;
         if (left.contains(mm.id)) continue;
         ++boardPos;
         appendBoardEntry(board, boardPos, mm, selfId);
         String state = boardState(mm, passed, spoke, selfId, selfPos, boardPos);
         if (passed.contains(mm.id)) silent.add(mm.name);
         board.append(" —— ").append(state).append("\n");
      }

      StringBuilder sb = new StringBuilder();
      sb.append("【在场角色 · 本轮发言顺序】\n").append(board);
      appendBoardNotes(sb, selfPos, boardPos, silent, left, minorityPhase);
      return new Board(sb.toString(), Math.max(selfPos, 0), boardPos, silent);
   }

   private static int selfBoardPos(List<AppDatabase.GmMember> ordered, Set<Long> left, long selfId) {
      int selfPos = -1;
      int counted = 0;
      for (AppDatabase.GmMember mm : ordered) {
         if (!mm.active) continue;
         if (left.contains(mm.id)) continue;
         ++counted;
         if (mm.id == selfId) { selfPos = counted; break; }
      }
      return selfPos;
   }

   private static void appendBoardEntry(StringBuilder board, int boardPos, AppDatabase.GmMember mm,
                                     long selfId) {
         board.append(boardPos).append(". ").append(mm.avatar == null ? "" : mm.avatar).append(mm.name);
         if (mm.roleDesc != null && !mm.roleDesc.trim().isEmpty()) {
            board.append("(").append(mm.roleDesc.trim()).append(")");
         }
         if (mm.id == selfId) board.append(" ←就是你");
   }

   private static String boardState(AppDatabase.GmMember mm, Set<Long> passed, Set<Long> spoke,
                                    long selfId, int selfPos, int boardPos) {
      String state;
      if (passed.contains(mm.id)) {
         state = "本轮不发言";
      } else if (spoke.contains(mm.id)) {
         state = "已发言";
      } else if (mm.id == selfId) {
         state = "现在轮到你";
      } else if (selfPos > 0 && boardPos < selfPos) {
         state = "本轮未发言";
      } else {
         state = "还没轮到";
      }
      return state;
   }

   private static void appendBoardNotes(StringBuilder sb, int selfPos, int boardPos, List<String> silent,
                                      Set<Long> left, boolean minorityPhase) {
      if (selfPos > 0 && selfPos < boardPos) {
         sb.append("（你排第 ").append(selfPos).append(" 位；你后面还有 ")
                 .append(boardPos - selfPos).append(" 位**还没轮到**——"
                         + "他们不是没发言，只是次序在你之后。）\n");
      }
      if (!silent.isEmpty()) {
         sb.append("（本轮已选择不发言：").append(GmText.joinNames(silent, 12)).append("）\n");
      }
      sb.append("（发言前先看别人负责什么，只补充你专业范围内、别人还没说到的点；不要重复、不要越俎代庖。"
              + "序号就是本轮的发言次序——排在你后面的人**还没轮到**，不是没发言；"
              + "要请谁补充，在你的正式发言里直接说，他下一轮会看到。）\n");
      if (minorityPhase && !left.isEmpty()) {
         sb.append("（另有 ").append(left.size())
                 .append(" 位已确认的角色本轮不参与——他们的结论在下面的讨论记录里，"
                         + "需要谁回来补充可以用 pull_expert。）\n");
      }
   }

   /** 当前进度段（第几轮、阶段、已确认人数、自己的状态）。 */
   static String progress(int round, int phase, Convergence conv, String selfName,
                          int selfConfirmedRound, boolean pulledBack) {
      StringBuilder sb = new StringBuilder();
      sb.append("【当前进度】第 ").append(round).append(" 轮 · 阶段：").append(Convergence.phaseName(phase))
              .append(" · 已确认 ").append(conv.confirmed).append(" 人\n");
      sb.append("  ").append(Convergence.phaseHint(phase)).append("\n");
      if (!conv.notConfirmed.isEmpty()) {
         sb.append("  还没确认：").append(GmText.joinNames(conv.notConfirmed, 12)).append("\n");
      }
      boolean selfConfirmed = conv.notConfirmed.indexOf(selfName) < 0;
      sb.append("  你自己：").append(selfConfirmed ? "已确认" : "还没确认")
              .append(selfConfirmed ? ("（第 " + selfConfirmedRound + " 轮确认的）") : "")
              .append("\n");
      sb.append("  （验收状态由系统登记：你调 confirm_convergence 就记为已确认；"
              + "之后若再发实质发言，会自动变回未确认——那表示你还有要改的地方，"
              + "改完了再确认一次即可。只沉默、不发言不会改变这个状态。）\n");
      if (selfConfirmed) {
         sb.append("  （已确认是**当前状态**、不是封稿：");
         if (pulledBack) {
            sb.append("你是被同伴用 pull_expert 拉回讨论的——");
         }
         sb.append("后面的讨论如果动到你负责的部分，你照样可以发言修改或补充；"
                 + "发言会被视为收回确认，之后再确认一次即可。）\n");
      }
      return sb.toString();
   }

   static final class History {
      final List<String> lines;
      final boolean anySpeech;

      History(List<String> lines, boolean anySpeech) {
         this.lines = lines;
         this.anySpeech = anySpeech;
      }
   }

   /** 从最近往前挑发言，超出预算就停；单条超过预算 1/4 的直接跳过而不是截断。 */
   static History history(List<AppDatabase.GmMessage> msgs, int discussBudget) {
      int used = 0;
      List<String> lines = new ArrayList<>();
      boolean anySpeech = false;
      for (int i = msgs.size() - 1; i >= 0; --i) {
         AppDatabase.GmMessage m = msgs.get(i);
         if ("system".equals(m.kind)) continue;
         String shown = AiClient.stripMarkersPublic(m.content).trim();
         if (shown.isEmpty() || "（本轮不发言）".equals(shown)) continue;
         anySpeech = true;
         String line = "#" + m.seq + " [" + (m.speaker == null ? "成员" : m.speaker) + "] " + shown;
         int cost = AiClient.estimateTokensText(line);
         if (used + cost > discussBudget) {
            if (cost >= discussBudget / 4) continue;
            break;
         }
         used += cost;
         lines.add(0, line);
      }
      return new History(lines, anySpeech);
   }

   static String emptyHistoryNote(boolean anySpeech) {
      return anySpeech
              ? "（本群上下文预算已被占满，更早的发言本轮无法载入。如需引用早期结论，"
                + "请基于你能看到的最新记录讨论，或请用户查看完整讨论记录。）"
              : "（群里还没有人发言，你是第一个。）";
   }

   static String capNote(int tokens) {
      return "\n\n【你能装载的上下文上限】约 " + tokens + " token。超出时更早的内容会被裁掉。";
   }
}