package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GmToolLogTest {

   private static AppDatabase.GmMessage msg(int seq, String kind, String content) {
      AppDatabase.GmMessage m = new AppDatabase.GmMessage();
      m.seq = seq;
      m.kind = kind;
      m.content = content;
      return m;
   }

   private static String repeat(char c, int n) {
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < n; i++) sb.append(c);
      return sb.toString();
   }

   @Test
   public void splitsCallsAndDetailLinesWithSequence() {
      List<AppDatabase.GmMessage> msgs = new ArrayList<>();
      msgs.add(msg(5, "chat", "发言\n@@TOOLS:🔧 search(x)\n   └ 资料内容：AAA\n@@CONFIRM:1"));
      GmToolLog.Result r = GmToolLog.build(msgs, false, 0L);
      assertTrue(r.text.contains("- (#5) 🔧 search(x)"));
      assertTrue(r.text.contains("- (#5) └ 资料内容：AAA"));
      assertTrue(r.retainedTok > 0L);
      assertTrue(r.dropped.isEmpty());
      assertEquals(0, r.droppedCount);
   }

   @Test
   public void onlyCallsDropsDetails() {
      List<AppDatabase.GmMessage> msgs = Arrays.asList(
              msg(1, "chat", "@@TOOLS:🔧 a()\n└ 资料内容：正文"));
      GmToolLog.Result r = GmToolLog.build(msgs, true, 0L);
      assertTrue(r.text.contains("🔧 a()"));
      assertFalse(r.text.contains("正文"));
      assertEquals(0L, r.retainedTok);
   }

   @Test
   public void nullEmptyAndNoToolsGiveEmptyResult() {
      assertEquals("", GmToolLog.build(null, false, 0L).text);
      assertEquals("", GmToolLog.build(new ArrayList<AppDatabase.GmMessage>(), false, 0L).text);
      assertEquals("", GmToolLog.build(Arrays.asList(msg(1, "system", "@@TOOLS:x")), false, 0L).text);
      assertEquals("", GmToolLog.build(Arrays.asList(msg(1, "chat", "没有工具")), false, 0L).text);
   }

   @Test
   public void exhaustedBudgetKeepsCallsOnly() {
      List<AppDatabase.GmMessage> msgs = Arrays.asList(
              msg(2, "chat", "@@TOOLS:🔧 a()\n└ 资料内容：正文"));
      GmToolLog.Result r = GmToolLog.build(msgs, false, AiClient.TOOLS_DETAIL_TOKEN_CAP);
      assertTrue(r.text.contains("🔧 a()"));
      assertFalse(r.text.contains("正文"));
      assertEquals(0L, r.retainedTok);
   }

   @Test
   public void overflowMovesLaterLinesToDropped() {
      List<AppDatabase.GmMessage> msgs = Arrays.asList(
              msg(3, "chat", "@@TOOLS:🔧 a()\n└ 短\n└ " + repeat('长', 800)));
      long digest = AiClient.TOOLS_DETAIL_TOKEN_CAP - 20L;
      GmToolLog.Result r = GmToolLog.build(msgs, false, digest);
      assertEquals(1, r.dropped.size());
      assertEquals(1, r.droppedCount);
      assertTrue(r.dropped.get(0).contains("长"));
      assertTrue(r.text.contains("移入共享资料池"));
      assertTrue(r.text.contains("保留最早的 1 条"));
   }

   @Test
   public void singleOversizedLineIsTruncatedNotPooled() {
      List<AppDatabase.GmMessage> msgs = Arrays.asList(
              msg(4, "chat", "@@TOOLS:🔧 a()\n└ " + repeat('x', 400)));
      long digest = AiClient.TOOLS_DETAIL_TOKEN_CAP - 4L;
      GmToolLog.Result r = GmToolLog.build(msgs, false, digest);
      assertTrue(r.text.contains("单条超预算，已截断"));
      assertTrue(r.dropped.isEmpty());
      assertEquals(1, r.droppedCount);
   }
}