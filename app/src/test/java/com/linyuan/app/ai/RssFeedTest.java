package com.linyuan.app.ai;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class RssFeedTest {

   private static final String XML =
           "<rss><channel>"
           + "<item><title>标题一</title><link>https://a.example/1</link>"
           + "<description>&lt;p&gt;第一段  摘要&lt;/p&gt;</description>"
           + "<pubDate>Mon, 05 Oct 2026 08:00:00 GMT</pubDate></item>"
           + "<item><title>标题二</title><link>https://a.example/2</link>"
           + "<description>纯文本</description></item>"
           + "<item><title>没有链接</title></item>"
           + "</channel></rss>";

   @Test
   public void parsesItemsAndSkipsEntriesWithoutLink() {
      List<RssFeed.Item> items = RssFeed.parse(XML, 10);
      assertEquals(2, items.size());
      assertEquals("标题一", items.get(0).title);
      assertEquals("https://a.example/1", items.get(0).url);
      assertTrue(items.get(0).snippet.contains("第一段"));
      assertEquals("2026-10-05", items.get(0).date);
      assertEquals("标题二", items.get(1).title);
      assertEquals("纯文本", items.get(1).snippet);
      assertEquals("", items.get(1).date);
   }

   @Test
   public void respectsMaxAndGuard() {
      assertEquals(1, RssFeed.parse(XML, 1).size());
      assertEquals(0, RssFeed.parse(XML, 0).size());
      assertEquals(0, RssFeed.parse(null, 5).size());
      assertEquals(0, RssFeed.parse("没有条目", 5).size());
   }

   @Test
   public void normalizesDates() {
      assertEquals("2026-10-05", RssFeed.normalizeDate("Mon, 05 Oct 2026 08:00:00 GMT"));
      assertEquals("", RssFeed.normalizeDate("  "));
      assertEquals("", RssFeed.normalizeDate(null));
      assertEquals("2026-10-05T08:00:00.000Z", RssFeed.normalizeDate("2026-10-05T08:00:00.000Z"));
      String longRaw = "这是一个非常长的无法解析的日期字符串超过二十四个字符";
      assertEquals(24, RssFeed.normalizeDate(longRaw).length());
   }

   @Test
   public void betweenExtractsInnerText() {
      assertEquals("abc", RssFeed.between("x<tag>abc</tag>y", "<tag>", "</tag>"));
      assertNull(RssFeed.between("x<tag>abc</tag>y", "<missing>", "</tag>"));
      assertNull(RssFeed.between("x<tag>abc", "<tag>", "</tag>"));
      assertNull(RssFeed.between(null, "<tag>", "</tag>"));
   }

   @Test
   public void stripTagsCollapsesWhitespace() {
      assertEquals("a b", RssFeed.stripTags("<p>a</p>\n  <b>b</b>"));
      assertEquals("", RssFeed.stripTags(null));
   }
}