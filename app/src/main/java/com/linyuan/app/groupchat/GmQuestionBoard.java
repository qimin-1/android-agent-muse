package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/**
 * 问题板与待处理消息：第 328 轮从 GroupChatManager 原样搬出的三个方法。
 *
 * <p>buildQuestionBoard 把「未回答问题 + 已回答问题」整理成给模型看的板子（分节、带来源与轮次，按需含已答）；
 * firstUserAsk 取用户的第一句有效发言（去掉标记）；findPendingVisionMessage 在最近 100 条里找最后一条带图还没
 * 被识别的用户消息。前两个只读库，第三个也只读库。
 *
 * <p>读库失败不抛：问题板与待识别消息都是「有就用、没有就空」，不能因为它们把一轮讨论卡死。
 */
final class GmQuestionBoard {

   private final AppDatabase db;

   GmQuestionBoard(AppDatabase db) {
      this.db = db;
   }

   String buildQuestionBoard(long roomId, boolean forTool) {
      List<AppDatabase.GmInquiryItem> unanswered = null;
      try { unanswered = this.db.listGmUnansweredQuestions(roomId); } catch (Exception ignored) { }
      List<AppDatabase.GmInquiryItem> answeredList = new ArrayList<>();
      try {
         for (AppDatabase.GmInquiry inq : this.db.listGmInquiries(roomId)) {
            if (inq == null || inq.items == null) continue;
            for (AppDatabase.GmInquiryItem it : inq.items) {
               if (it == null || it.question == null || it.question.trim().isEmpty()) continue;
               if (it.answer == null || it.answer.trim().isEmpty()) continue;
               answeredList.add(it);
            }
         }
      } catch (Exception ignored) { }
      int pendingCount = unanswered == null ? 0 : unanswered.size();
      StringBuilder bb = new StringBuilder();
      bb.append("【提问公告栏（官方，唯一权威）｜待答 ").append(pendingCount)
        .append(" 条，已回答 ").append(answeredList.size()).append(" 条】\n");

      bb.append("（**只有本栏列出的问题才是真实存在的提问**——它们是各角色调用 ask_user 工具"
              + "正式提交、系统登记在案的，这就是'官方认证'。\n"
              + "  某个角色在发言正文里说「我要提一个问题」「我提了一题」「这个要用户拍板」"
              + "但没真的调工具，**那不算提问**，不会出现在本栏——"
              + "不要为它等待、不要引它当理由推迟你的结论与确认。\n"
              + "  拿不准就用 read_questions 工具随时核对，本栏与它一致。）\n");
      if (pendingCount > 0) {
         bb.append("待答：\n");
         for (AppDatabase.GmInquiryItem q : unanswered) {
            bb.append("  - ").append(q.asker == null ? "成员" : q.asker).append(" 问：")
              .append(q.question == null ? "" : q.question.trim()).append("\n");
         }
         bb.append("（这些已正式提交、等用户作答；用户答完答案会进入你们上下文。**别人问过的不要重复问**。）\n");
      } else {
         bb.append("待答：（无）——所有已正式提交的提问都已得到用户回答，没有悬空的问题。\n");
      }
      if (!answeredList.isEmpty()) {
         bb.append("已回答（这些题已经拿到用户答复，不要再重复问）：\n");
         for (AppDatabase.GmInquiryItem it : answeredList) {
            bb.append("  - ✔ ").append(it.asker == null ? "成员" : it.asker).append(" 问：")
              .append(it.question == null ? "" : it.question.trim()).append("\n");
         }
         bb.append("（上列各题的**用户回答原文**见上方【用户的需求与回答】；判断方案走向时以那些回答为准。）\n");
      }
      return bb.toString();
   }

   static String firstUserAsk(List<AppDatabase.GmMessage> msgs) {
      if (msgs == null) return "";
      for (AppDatabase.GmMessage m : msgs) {
         if (GmShellText.selfRole().equals(m.speaker)) {
            String s = AiClient.stripMarkersPublic(m.content).trim();
            if (!s.isEmpty()) return s;
         }
      }
      return "";
   }

   AppDatabase.GmMessage findPendingVisionMessage(long roomId) {
      List<AppDatabase.GmMessage> msgs = this.db.listGmMessages(roomId, 100);
      List<String> speakers = new java.util.ArrayList<>(msgs.size());
      List<String> contents = new java.util.ArrayList<>(msgs.size());
      for (AppDatabase.GmMessage m : msgs) {
         speakers.add(m.speaker);
         contents.add(m.content == null ? "" : m.content);
      }
      int idx = GmImageVision.pendingVisionIndex(speakers, contents);
      return idx < 0 ? null : msgs.get(idx);
   }
}
