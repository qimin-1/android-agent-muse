package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class ReplyGuardTest {

   @Test public void continueDoneToleratesPunctuation() {
      assertEquals("<END>", ReplyGuard.CONTINUE_DONE);
      assertTrue(ReplyGuard.isContinueDone("<END>"));
      assertTrue(ReplyGuard.isContinueDone(" <END "));
      assertTrue(ReplyGuard.isContinueDone("<END>."));
      assertTrue(ReplyGuard.isContinueDone("「<END>」"));
      assertFalse(ReplyGuard.isContinueDone("OK"));
      assertFalse(ReplyGuard.isContinueDone(""));
      assertFalse(ReplyGuard.isContinueDone(null));
   }

   @Test public void stripContinueMarkersRemovesBothForms() {
      assertEquals("你好", ReplyGuard.stripContinueMarkers("你好<END>"));
      assertEquals("hi", ReplyGuard.stripContinueMarkers("hi <END"));
      assertNull(ReplyGuard.stripContinueMarkers(null));
      assertEquals("", ReplyGuard.stripContinueMarkers(""));
   }

   @Test public void stripOverlapPrefixDropsRepeatedTail() {
      String existing = "今天天气很好我们去公园散步吧";
      assertEquals("然后回家", ReplyGuard.stripOverlapPrefix(existing, "去公园散步吧然后回家"));
      assertEquals("cdefXYZ", ReplyGuard.stripOverlapPrefix("abcdef", "cdefXYZ"));
      assertEquals("新内容", ReplyGuard.stripOverlapPrefix(null, "新内容"));
      assertNull(ReplyGuard.stripOverlapPrefix("abc", null));
   }

   @Test public void tailForPromptKeepsLast24Chars() {
      assertEquals("…cdefghijklmnopqrstuvwxyz", ReplyGuard.tailForPrompt("abcdefghijklmnopqrstuvwxyz"));
      assertEquals("短句", ReplyGuard.tailForPrompt(" 短句 "));
      assertEquals("", ReplyGuard.tailForPrompt(null));
   }

   @Test public void looksFinishedChecksSentenceEnd() {
      assertTrue(ReplyGuard.looksFinished("写完了。"));
      assertTrue(ReplyGuard.looksFinished("done!"));
      assertTrue(ReplyGuard.looksFinished("下一行）"));
      assertFalse(ReplyGuard.looksFinished("话没说完"));
      assertFalse(ReplyGuard.looksFinished("  "));
      assertFalse(ReplyGuard.looksFinished(null));
   }

   @Test public void fabricatedLinesCoverLogsAndJsonLeaks() {
      assertTrue(ReplyGuard.isFabricatedLine("[WS] browser_open(url)"));
      assertTrue(ReplyGuard.isFabricatedLine("[FB] web_search({\"q\":1})"));
      assertTrue(ReplyGuard.isFabricatedLine("🔧 take_screenshot()"));
      assertTrue(ReplyGuard.isFabricatedLine("〔我当时查到的资料〕"));
      assertTrue(ReplyGuard.isFabricatedLine("结果 {\"saved\":true}"));
      assertTrue(ReplyGuard.isFabricatedLine("（我当时查到的资料）"));
      assertFalse(ReplyGuard.isFabricatedLine("看这个 browser_open 怎么用"));
      assertFalse(ReplyGuard.isFabricatedLine("普通一句话"));
      assertFalse(ReplyGuard.isFabricatedLine("  "));
   }

   @Test public void findFabricatedToolLineNamesTheTool() {
      assertEquals("browser_open",
              ReplyGuard.findFabricatedToolLine("好的\n[WS] browser_open(url)\n结束"));
      assertEquals("工具记录", ReplyGuard.findFabricatedToolLine("（我当时查到的资料）"));
      assertNull(ReplyGuard.findFabricatedToolLine("浏览器打开了，你自己看吧"));
      assertNull(ReplyGuard.findFabricatedToolLine(""));
      assertNull(ReplyGuard.findFabricatedToolLine(null));
   }

   @Test public void stripFabricatedToolLinesOnlyActsWhenFound() {
      String cleaned = ReplyGuard.stripFabricatedToolLines("好的\n[WS] browser_open(url)\n结束");
      assertEquals("好的\n结束", cleaned);
      String plain = "好的\n结束";
      assertEquals(plain, ReplyGuard.stripFabricatedToolLines(plain));
      assertNull(ReplyGuard.stripFabricatedToolLines(null));
   }

   @Test public void sentClaimsNeedNoTypingLog() {
      assertTrue(ReplyGuard.claimsSentButNeverTyped("已经发送给你的朋友了", null));
      assertTrue(ReplyGuard.claimsSentButNeverTyped("消息已发", ""));
      assertFalse(ReplyGuard.claimsSentButNeverTyped("已经发送", "input type 文本框"));
      assertFalse(ReplyGuard.claimsSentButNeverTyped("已经发送", "set_text 成功"));
      assertFalse(ReplyGuard.claimsSentButNeverTyped("我看了一眼消息", null));
      assertFalse(ReplyGuard.claimsSentButNeverTyped(null, null));
   }

   @Test public void actionClaimsRequireDoneTone() {
      assertTrue(ReplyGuard.looksLikeActionClaim("我已经打开了网页。"));
      assertTrue(ReplyGuard.looksLikeActionClaim("刚才截屏了，在屏幕上"));
      assertTrue(ReplyGuard.looksLikeActionClaim("已经存进文档库了"));
      assertFalse(ReplyGuard.looksLikeActionClaim("要我打开网页吗"));
      assertFalse(ReplyGuard.looksLikeActionClaim("我可以帮你打开网页"));
      assertFalse(ReplyGuard.looksLikeActionClaim("好的"));
   }

   @Test public void announcementsCatchChineseAndEnglish() {
      assertTrue(ReplyGuard.looksLikeAnnouncement("我先帮你查一下。"));
      assertTrue(ReplyGuard.looksLikeAnnouncement("Let me check the page."));
      assertTrue(ReplyGuard.looksLikeAnnouncement("已经存进长期记忆了"));
      assertTrue(ReplyGuard.looksLikeAnnouncement("准备添加以下角色"));
      assertFalse(ReplyGuard.looksLikeAnnouncement("今天天气不错，出去走走。"));
      assertFalse(ReplyGuard.looksLikeAnnouncement(null));
   }
}
