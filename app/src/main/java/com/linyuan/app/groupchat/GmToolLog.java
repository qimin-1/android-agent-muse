package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** 把某位成员自己调过的工具记录拼成上下文片段，并按资料额度裁掉过长的正文。 */
final class GmToolLog {
   private GmToolLog() { }

   static final class Result {
      final String text;
      final List<String> dropped;
      final int droppedCount;
      final long retainedTok;

      Result(String text, List<String> dropped, int droppedCount, long retainedTok) {
         this.text = text;
         this.dropped = dropped;
         this.droppedCount = droppedCount;
         this.retainedTok = retainedTok;
      }

      static Result empty() {
         return new Result("", Collections.<String>emptyList(), 0, 0L);
      }
   }

   /** onlyCalls 时只给调用记录；否则按 digestTok 剩下的资料额度保留正文，超出的进 dropped。 */
   static Result build(List<AppDatabase.GmMessage> own, boolean onlyCalls, long digestTok) {
      if (own == null) return Result.empty();
      StringBuilder calls = new StringBuilder();
      StringBuilder details = new StringBuilder();
      collectToolLines(own, calls, details);
      if (calls.length() == 0 && details.length() == 0) return Result.empty();
      if (details.length() == 0) return new Result(calls.toString(), Collections.<String>emptyList(), 0, 0L);
      if (onlyCalls) return new Result(calls.toString(), Collections.<String>emptyList(), 0, 0L);

      long cap = AiClient.TOOLS_DETAIL_TOKEN_CAP - Math.max(0L, digestTok);
      if (cap <= 0L) return new Result(calls.toString(), Collections.<String>emptyList(), 0, 0L);

      return capToolDetails(calls, details, cap);
   }

   private static void collectToolLines(List<AppDatabase.GmMessage> own, StringBuilder calls,
                                        StringBuilder details) {
      for (AppDatabase.GmMessage m : own) {
         if ("system".equals(m.kind) || m.content == null) continue;
         int oi = m.content.indexOf("@@TOOLS:");
         if (oi < 0) continue;
         String tools = m.content.substring(oi + "@@TOOLS:".length());
         tools = AiClient.stripFinalMarkers(tools).trim();
         int lateTi = tools.indexOf("@@THINKING:");
         if (lateTi >= 0) tools = tools.substring(0, lateTi).trim();
         if (tools.isEmpty()) continue;
         for (String raw : tools.split("\n")) {
            String line = raw.trim();
            if (line.isEmpty()) continue;
            if (line.startsWith("└")) {
               details.append("- (#").append(m.seq).append(") ").append(line).append("\n");
            } else {
               calls.append("- (#").append(m.seq).append(") ").append(line).append("\n");
            }
         }
      }
   }

   private static Result capToolDetails(StringBuilder calls, StringBuilder details, long cap) {
      StringBuilder kept = new StringBuilder();
      List<String> dropped = new ArrayList<>();
      int keptLines = 0;
      int droppedCount = 0;
      boolean full = false;
      long retainedTok = 0L;
      for (String ln : details.toString().split("\n")) {
         if (ln.isEmpty()) continue;
         int cost = AiClient.estimateTokensText(ln);
         if (!full && kept.length() == 0 && cost > cap) {
            int keepChars = (int) (cap / 2);
            String head = ln.length() > keepChars ? ln.substring(0, keepChars) : ln;
            kept.append(head).append("…（这条资料单条超预算，已截断）\n");
            retainedTok = AiClient.estimateTokensText(kept.toString());
            ++keptLines;
            full = true;
            ++droppedCount;
            continue;
         }
         if (!full && retainedTok + cost <= cap) {
            kept.append(ln).append("\n");
            retainedTok += cost;
            ++keptLines;
         } else {
            full = true;
            ++droppedCount;
            dropped.add(ln);
         }
      }
      StringBuilder out = new StringBuilder(calls).append(kept);
      if (droppedCount > 0) {
         appendDroppedNotice(out, cap, keptLines, retainedTok, droppedCount);
      }
      return new Result(out.toString(), dropped, droppedCount, retainedTok);
   }

   private static void appendDroppedNotice(StringBuilder out, long cap, int keptLines, long retainedTok,
                                          int droppedCount) {
      out.append("…（你自己查到的资料正文累计超过 ").append(cap / 10000)
         .append(" 万 token 预算，此处保留最早的 ").append(keptLines)
         .append(" 条 ≈ ").append(retainedTok).append(" token；后面的 ").append(droppedCount)
         .append(" 条已**移入共享资料池**（不是丢弃）——"
         + "需要时用 search_material_pool 搜、fetch_material_pool 按需取回。"
         + "上面每条调用记录都完整保留，也可按记录里的链接重新抓取。）\n");
   }
}