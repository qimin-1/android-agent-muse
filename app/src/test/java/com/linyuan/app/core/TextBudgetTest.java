package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class TextBudgetTest {

   @Test public void estimateTokensHandlesEmpty() {
      assertEquals(0, TextBudget.estimateTokens(null));
      assertEquals(0, TextBudget.estimateTokens(""));
   }

   @Test public void estimateTokensCountsAsciiAtQuarterRate() {
      assertEquals(1, TextBudget.estimateTokens("a"));
      assertEquals(1, TextBudget.estimateTokens("abcd"));
      assertEquals(3, TextBudget.estimateTokens("abcdefghij"));
      assertEquals(1, TextBudget.estimateTokens("    "));
   }

   @Test public void estimateTokensCountsCjkAtOneAndHalf() {
      assertEquals(3, TextBudget.estimateTokens("你好"));
      assertEquals(9, TextBudget.estimateTokens("你好世界你好"));
   }

   @Test public void estimateTokensMixesAsciiAndCjk() {
      // 4 个 ASCII = 1，2 个汉字 = 3，合计 4
      assertEquals(4, TextBudget.estimateTokens("abcd你好"));
   }

   @Test public void trimReturnsEmptyForInvalidInput() {
      assertEquals("", TextBudget.trimToBudget(null, 10));
      assertEquals("", TextBudget.trimToBudget("", 10));
      assertEquals("", TextBudget.trimToBudget("内容", 0));
      assertEquals("", TextBudget.trimToBudget("内容", -5));
   }

   @Test public void trimKeepsTextWithinBudget() {
      String text = "短文本";
      assertEquals(text, TextBudget.trimToBudget(text, 100));
   }

   @Test public void trimCutsAsciiAndAppendsNotice() {
      String text = "abcdefghijabcdefghij";
      String cut = TextBudget.trimToBudget(text, 2);
      assertEquals("abcdef" + TextBudget.TRUNCATED_NOTICE, cut);
   }

   @Test public void trimCutsCjkEarlierThanAscii() {
      String text = "一二三四五六七八九十";
      String cut = TextBudget.trimToBudget(text, 3);
      assertTrue(cut.startsWith("一二"));
      assertTrue(cut.endsWith(TextBudget.TRUNCATED_NOTICE));
      assertEquals("一二" + TextBudget.TRUNCATED_NOTICE, cut);
   }
}
