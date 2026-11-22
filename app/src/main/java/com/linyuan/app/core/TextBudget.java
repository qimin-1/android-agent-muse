package com.linyuan.app.core;

/** token 估算与按预算截断（纯字符串逻辑）。 */
public final class TextBudget {

   public static final String TRUNCATED_NOTICE = "\n[内容过长已截断，剩余部分未载入]";

   private TextBudget() { }

   public static int estimateTokens(String text) {
      if (text == null || text.isEmpty()) return 0;
      int ascii = 0;
      for (int i = 0; i < text.length(); i++) {
         if (text.charAt(i) < 128) ascii++;
      }
      int nonAscii = text.length() - ascii;
      return Math.max(1, (int) Math.ceil(ascii / 4.0 + nonAscii * 1.5));
   }

   public static String trimToBudget(String text, int budget) {
      if (text == null || text.isEmpty() || budget <= 0) return "";
      if (estimateTokens(text) <= budget) return text;

      double used = 0;
      int keep = 0;
      for (int i = 0; i < text.length(); i++) {
         char c = text.charAt(i);
         if (c >= '\u4e00' && c <= '\u9fff') used += 1.5;
         else if (c > 32) used += 0.3;
         if (Math.ceil(used) > budget) break;
         keep = i + 1;
      }
      return text.substring(0, keep) + TRUNCATED_NOTICE;
   }
}
