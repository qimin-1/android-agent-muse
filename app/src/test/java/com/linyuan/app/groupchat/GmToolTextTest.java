package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GmToolTextTest {

   private static AppDatabase.GmQaRoomBrief brief(long id, String title, String goal, int pairs) {
      AppDatabase.GmQaRoomBrief b = new AppDatabase.GmQaRoomBrief();
      b.roomId = id;
      b.roomTitle = title;
      b.roomGoal = goal;
      b.pairCount = pairs;
      return b;
   }

   private static AppDatabase.GmQaPair pair(String asker, String q, String a, boolean answered) {
      AppDatabase.GmQaPair p = new AppDatabase.GmQaPair();
      p.asker = asker;
      p.question = q;
      p.answer = a;
      p.answered = answered;
      p.roomTitle = "旧需求";
      return p;
   }

   private static AppDatabase.GmPoolItem item(long id, String owner, String tag, String content, int tokens) {
      AppDatabase.GmPoolItem it = new AppDatabase.GmPoolItem();
      it.id = id;
      it.owner = owner;
      it.sourceTag = tag;
      it.content = content;
      it.contentLen = content == null ? 0 : content.length();
      it.tokens = tokens;
      return it;
   }

   @Test
   public void archiveListPrefersGoalThenTitleThenId() {
      List<AppDatabase.GmQaRoomBrief> rooms = new ArrayList<>();
      rooms.add(brief(7, "标题A", "目标A", 3));
      rooms.add(brief(8, "标题B", "  ", 1));
      rooms.add(brief(9, "", "", 0));
      String s = GmToolText.archiveList(rooms, 12, " 电池 ");
      assertTrue(s.contains("（关键词： 电池 ）"));
      assertTrue(s.contains("命中 3 套（库里一共 12 套）"));
      assertTrue(s.contains("1. demand_id=7（一整套）"));
      assertTrue(s.contains("【该群需求】目标A"));
      assertTrue(s.contains("2. demand_id=8（一整套）"));
      assertTrue(s.contains("【该群需求】标题B"));
      assertTrue(s.contains("3. demand_id=9（一整套）"));
      assertTrue(s.contains("【该群需求】需求 #9"));
      assertTrue(s.contains("共 3 组"));
      assertTrue(s.endsWith("那才是深入。）"));
   }

   @Test
   public void archiveListTruncatesAfterThirtyRooms() {
      List<AppDatabase.GmQaRoomBrief> rooms = new ArrayList<>();
      StringBuilder longGoal = new StringBuilder();
      for (int i = 0; i < 200; i++) longGoal.append('长');
      for (int i = 1; i <= 31; i++) rooms.add(brief(i, "T" + i, "G" + i, 1));
      rooms.set(30, brief(31, "T31", longGoal.toString(), 1));
      String s = GmToolText.archiveList(rooms, 31, "");
      assertTrue(s.contains("【该群需求】G30"));
      assertTrue(s.contains("【该群需求（开头）】长"));
      assertTrue(s.contains("…"));
      assertFalse(s.contains("【该群需求】" + longGoal));
   }

   @Test
   public void archivePairsMarksAnsweredAndSkipped() {
      List<AppDatabase.GmQaPair> pairs = new ArrayList<>();
      pairs.add(pair("架构师", "要不要缓存？", "要", true));
      pairs.add(pair("", "预算多少？", null, false));
      String s = GmToolText.archivePairs(pairs, 5, "缓存", 2, 42L);
      assertTrue(s.contains("需求「旧需求」的问答（关键词：缓存）"));
      assertTrue(s.contains("本次取第 3~4 组，该需求下共 5 组匹配"));
      assertTrue(s.contains("【架构师 提问】要不要缓存？"));
      assertTrue(s.contains("【用户当时的回答】要"));
      assertTrue(s.contains("【成员 提问】预算多少？"));
      assertTrue(s.contains("【用户当时没有回答（跳过了这题）】"));
      assertTrue(s.contains("还有 1 组没取"));
      assertTrue(s.contains("offset=4"));
   }

   @Test
   public void archivePairsFallsBackToIdAndOmitsTailNoteOnLastPage() {
      List<AppDatabase.GmQaPair> pairs = new ArrayList<>();
      AppDatabase.GmQaPair p = pair("A", "Q", "A1", true);
      p.roomTitle = null;
      pairs.add(p);
      String s = GmToolText.archivePairs(pairs, 1, "", 0, 42L);
      assertTrue(s.startsWith("用户信息库 · 需求「#42」的问答"));
      assertFalse(s.contains("组没取"));
      assertTrue(s.endsWith("由你自己判断。）"));
   }

   @Test
   public void poolListShowsOwnerFallbackTagAndHead() {
      List<AppDatabase.GmPoolItem> items = new ArrayList<>();
      StringBuilder body = new StringBuilder();
      for (int i = 0; i < 200; i++) body.append('x');
      items.add(item(3, "架构师", "搜索", body.toString(), 50));
      items.add(item(4, "", null, "短", 2));
      String s = GmToolText.poolList(items, 9, 1234, "x");
      assertTrue(s.contains("（关键词：x）"));
      assertTrue(s.contains("池中共 9 份资料（合计约 1234 token）；本次列出 2 份"));
      assertTrue(s.contains("- pool_id=3 ｜ 来自：架构师（搜索） ｜ 200 字 ≈ 50 token"));
      assertTrue(s.contains("开头：xxx"));
      assertTrue(s.contains("…"));
      assertTrue(s.contains("- pool_id=4 ｜ 来自：成员 ｜ 1 字 ≈ 2 token"));
   }

   @Test
   public void poolListNotesEmptyResult() {
      String s = GmToolText.poolList(new ArrayList<AppDatabase.GmPoolItem>(), 0, 0, "");
      assertTrue(s.contains("（没有匹配的资料）"));
   }

   @Test
   public void poolContentAddsPaginationHintOnlyWhenMoreLeft() {
      String more = GmToolText.poolContent(5, "abcdef", 10, 100);
      assertTrue(more.contains("本次取第 11~16 字，该资料共 100 字"));
      assertTrue(more.contains("后面还有 84 字没取"));
      assertTrue(more.contains("offset_chars=16"));
      String done = GmToolText.poolContent(5, "abcdef", 94, 100);
      assertFalse(done.contains("没取"));
   }

   @Test
   public void materialBodyExtractsToolDetailsAndIgnoresThinking() {
      String content = "发言\n@@THINKING:想一下\n@@TOOLS:🔧 search(x)\n   └ 资料内容：正文一\n└ 普通行\n@@CONFIRM:1";
      assertEquals("正文一\n└ 普通行", GmToolText.materialBodyOf(content));
   }

   @Test
   public void materialBodyStopsAtLateThinkingMarker() {
      String content = "@@TOOLS:└ 资料内容：前半\n@@THINKING:后面的都不算\n└ 资料内容：后半";
      assertEquals("前半", GmToolText.materialBodyOf(content));
   }

   @Test
   public void materialBodyEmptyWithoutToolsSection() {
      assertEquals("", GmToolText.materialBodyOf(null));
      assertEquals("", GmToolText.materialBodyOf("只有发言"));
      assertEquals("", GmToolText.materialBodyOf("@@TOOLS:🔧 x()"));
   }
}