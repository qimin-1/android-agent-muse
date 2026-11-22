package com.linyuan.app.ai;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/** Bing RSS 搜索结果解析：条目提取、日期归一、去标签。纯字符串处理。 */
final class RssFeed {
   private RssFeed() { }

   static final class Item {
      final String title;
      final String url;
      final String snippet;
      final String date;

      Item(String title, String url, String snippet, String date) {
         this.title = title;
         this.url = url;
         this.snippet = snippet;
         this.date = date;
      }
   }

   /** 最多取 max 条带链接的条目；xml 不合法时尽量返回已解析的部分。 */
   static List<Item> parse(String xml, int max) {
      List<Item> out = new ArrayList<>();
      if (xml == null) return out;
      try {
         int idx = 0;
         int guard = 0;
         while (out.size() < max && guard++ < 60) {
            int start = xml.indexOf("<item>", idx);
            if (start < 0) break;
            int end = xml.indexOf("</item>", start);
            if (end < 0) break;
            String item = xml.substring(start + 6, end);
            idx = end + 7;
            String title = between(item, "<title>", "</title>");
            String link = between(item, "<link>", "</link>");
            String desc = between(item, "<description>", "</description>");
            String pub = between(item, "<pubDate>", "</pubDate>");
            if (link != null && !link.isEmpty()) {
               out.add(new Item(title == null ? "" : title, link.trim(),
                       desc == null ? "" : stripTags(desc), normalizeDate(pub)));
            }
         }
      } catch (Exception ignored) { }
      return out;
   }

   static String normalizeDate(String raw) {
      if (raw == null || raw.trim().isEmpty()) return "";
      String s = raw.trim();
      try {
         SimpleDateFormat in = new SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US);
         Date d = in.parse(s);
         if (d != null) {
            return new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(d);
         }
      } catch (Exception ignored) { }
      return s.length() > 24 ? s.substring(0, 24) : s;
   }

   static String between(String text, String open, String close) {
      if (text == null) return null;
      int s = text.indexOf(open);
      if (s < 0) return null;
      s += open.length();
      int e = text.indexOf(close, s);
      if (e < 0) return null;
      return text.substring(s, e).trim();
   }

   static String stripTags(String text) {
      if (text == null) return "";
      return text.replaceAll("(?s)<[^>]+>", " ").replaceAll("\\s+", " ").trim();
   }
}