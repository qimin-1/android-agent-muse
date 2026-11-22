package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 群聊工具返回给模型的文本拼装（需求档案/资料池/资料入池），纯函数便于单测。 */
final class GmToolText {
   private GmToolText() { }

   /** 需求档案一览：每套需求一行，前 30 套给全需求，之后只给开头。 */
   static String archiveList(List<AppDatabase.GmQaRoomBrief> rooms, int totalRooms, String kw) {
      StringBuilder sb = new StringBuilder();
      sb.append("用户信息库 · 需求一览（每一项 = 一整套：那个群的需求 + 它绑定的问答）");
      if (kw != null && !kw.isEmpty()) sb.append("（关键词：").append(kw).append("）");
      sb.append("\n命中 ").append(rooms.size()).append(" 套（库里一共 ")
        .append(totalRooms).append(" 套）。\n\n");
      int idx = 0;
      for (AppDatabase.GmQaRoomBrief b : rooms) {
         ++idx;
         String demand = b.roomGoal != null && !b.roomGoal.trim().isEmpty()
                 ? b.roomGoal.trim() : (b.roomTitle == null ? "" : b.roomTitle.trim());
         if (demand.isEmpty()) demand = "需求 #" + b.roomId;
         sb.append(idx).append(". demand_id=").append(b.roomId).append("（一整套）\n");
         if (idx <= 30) {
            sb.append("   【该群需求】").append(demand.replace("\n", " ")).append("\n");
         } else {
            String head = demand.replace("\n", " ");
            if (head.length() > 100) head = head.substring(0, 100) + "…";
            sb.append("   【该群需求（开头）】").append(head).append("\n");
         }
         sb.append("   【这套里的问答】共 ").append(b.pairCount)
           .append(" 组（哪位专家问了什么 + 用户怎么答的，"
                   + "用 fetch_user_archive 传 demand_id=").append(b.roomId).append(" 取回）\n");
      }
      sb.append("\n（上面只给了需求层面。要看某一套里**具体每个专家问了什么、"
              + "用户当时怎么回答的**，用 fetch_user_archive 传对应的 demand_id —— 那才是深入。）");
      return sb.toString();
   }

   /** 某个需求下的一页问答（offset 起 limit 条）。 */
   static String archivePairs(List<AppDatabase.GmQaPair> pairs, int total, String kw,
                              int offset, long demandId) {
      String title = pairs.isEmpty() ? null : pairs.get(0).roomTitle;
      StringBuilder sb = new StringBuilder();
      sb.append("用户信息库 · 需求「")
        .append(title == null || title.trim().isEmpty() ? ("#" + demandId) : title.trim())
        .append("」的问答");
      if (kw != null && !kw.isEmpty()) sb.append("（关键词：").append(kw).append("）");
      sb.append("\n本次取第 ").append(offset + 1).append("~").append(offset + pairs.size())
        .append(" 组，该需求下共 ").append(total).append(" 组匹配。\n\n");
      for (AppDatabase.GmQaPair p : pairs) {
         sb.append("【").append(p.asker == null || p.asker.trim().isEmpty() ? "成员" : p.asker.trim())
           .append(" 提问】").append(p.question == null ? "" : p.question.trim()).append("\n");
         if (p.answered && p.answer != null && !p.answer.trim().isEmpty()) {
            sb.append("【用户当时的回答】").append(p.answer.trim()).append("\n\n");
         } else {
            sb.append("【用户当时没有回答（跳过了这题）】\n\n");
         }
      }
      if (offset + pairs.size() < total) {
         sb.append("（还有 ").append(total - offset - pairs.size())
           .append(" 组没取。接着取就传 offset=").append(offset + pairs.size())
           .append("，或加 keyword 只取你要的。）\n");
      }
      sb.append("（以上是用户在其它群里、**过去某个时间点**的回答，只能作为参考——"
              + "情况会变，是否仍然成立由你自己判断。）");
      return sb.toString();
   }

   /** 共享资料池清单：每份一行摘要，正文用 fetch_material_pool 按需取。 */
   static String poolList(List<AppDatabase.GmPoolItem> items, long count, long tokens, String kw) {
      StringBuilder sb = new StringBuilder();
      sb.append("共享资料池 · 资料清单");
      if (kw != null && !kw.isEmpty()) sb.append("（关键词：").append(kw).append("）");
      sb.append("\n池中共 ").append(count).append(" 份资料（合计约 ")
        .append(tokens).append(" token）；本次列出 ").append(items.size()).append(" 份。\n\n");
      for (AppDatabase.GmPoolItem it : items) {
         sb.append("- pool_id=").append(it.id)
           .append(" ｜ 来自：").append(it.owner == null || it.owner.trim().isEmpty() ? "成员" : it.owner.trim());
         if (it.sourceTag != null && !it.sourceTag.trim().isEmpty()) {
            sb.append("（").append(it.sourceTag.trim()).append("）");
         }
         sb.append(" ｜ ").append(it.contentLen).append(" 字 ≈ ").append(it.tokens).append(" token\n");
         String head = it.content == null ? "" : it.content.replace("\n", " ").trim();
         if (head.length() > 160) head = head.substring(0, 160) + "…";
         if (!head.isEmpty()) sb.append("    开头：").append(head).append("\n");
      }
      if (items.isEmpty()) sb.append("（没有匹配的资料）\n");
      sb.append("\n（要看某份资料的正文，用 fetch_material_pool 传 pool_id —— 可分段只取你需要的那部分，"
              + "不必整份取回。）");
      return sb.toString();
   }

   /** 池中一份资料的分段正文。 */
   static String poolContent(long pid, String part, int offset, long total) {
      StringBuilder sb = new StringBuilder();
      sb.append("共享资料池 · pool_id=").append(pid).append(" 的正文\n")
        .append("本次取第 ").append(offset + 1).append("~").append(offset + part.length())
        .append(" 字，该资料共 ").append(total).append(" 字。\n\n")
        .append(part);
      long nextOff = (long) offset + part.length();
      if (nextOff < total) {
         sb.append("\n\n（后面还有 ").append(total - nextOff)
           .append(" 字没取。要接着取就传 offset_chars=").append(nextOff).append("。）");
      }
      return sb.toString();
   }

   /** 从一条已存消息的 @@TOOLS 段里抽出「资料内容：」正文，拼成入池材料；没有则返回空串。 */
   static String materialBodyOf(String content) {
      if (content == null) return "";
      int oi = content.indexOf("@@TOOLS:");
      if (oi < 0) return "";
      String tools = AiClient.stripFinalMarkers(
              content.substring(oi + "@@TOOLS:".length())).trim();
      int lateTi = tools.indexOf("@@THINKING:");
      if (lateTi >= 0) tools = tools.substring(0, lateTi).trim();
      if (tools.isEmpty()) return "";
      StringBuilder bag = new StringBuilder();
      for (String raw : tools.split("\n")) {
         String line = raw.trim();
         if (!line.startsWith("└")) continue;
         int ci = line.indexOf("资料内容：");
         String body = ci >= 0 ? line.substring(ci + "资料内容：".length()).trim() : line;
         if (body.isEmpty()) continue;
         if (bag.length() > 0) bag.append("\n");
         bag.append(body);
      }
      return bag.toString();
   }
}