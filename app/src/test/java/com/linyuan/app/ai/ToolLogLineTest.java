package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class ToolLogLineTest {

   @Test
   public void prefixesBySource() {
      assertEquals("[WS] ", ToolLogLine.prefixFor("websearch"));
      assertEquals("[API] ", ToolLogLine.prefixFor("custom"));
      assertEquals("[FB] ", ToolLogLine.prefixFor("bing-rss"));
      assertEquals("", ToolLogLine.prefixFor("other"));
      assertEquals("", ToolLogLine.prefixFor(null));
   }

   @Test
   public void appendsLineWithResult() {
      String out = ToolLogLine.append(null, "web_search", "q=OpenAI", " 8 条 ", "bing-rss", null, 100);
      assertEquals("[FB] 🔧 web_search(q=OpenAI) → 8 条", out);
   }

   @Test
   public void appendsToExistingWithNewline() {
      String out = ToolLogLine.append("第一行", "fetch_url", "u", "", "websearch", null, 100);
      assertEquals("第一行\n[WS] 🔧 fetch_url(u)", out);
   }

   @Test
   public void truncatesLineTo300Chars() {
      StringBuilder args = new StringBuilder();
      for (int i = 0; i < 400; i++) args.append('x');
      String out = ToolLogLine.append(null, "t", args.toString(), null, null, null, 100);
      assertEquals(300, out.length());
   }

   @Test
   public void detailIsAppendedAndNewlinesCollapsed() {
      String out = ToolLogLine.append(null, "search", "q", "ok", "custom", "第一行\n第二行", 100);
      assertEquals("[API] 🔧 search(q) → ok\n   └ 资料内容：第一行 第二行", out);
   }

   @Test
   public void detailBeyondCapIsTruncated() {
      String out = ToolLogLine.append(null, "search", "q", "ok", null, "abcdefghij", 4);
      assertTrue(out.contains("资料内容：abcd…（内容过长已截断）"));
   }

   @Test
   public void blankDetailIsIgnored() {
      String out = ToolLogLine.append(null, "search", "q", "ok", null, "   ", 100);
      assertEquals("🔧 search(q) → ok", out);
   }
}