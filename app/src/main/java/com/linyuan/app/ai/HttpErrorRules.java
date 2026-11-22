package com.linyuan.app.ai;

/** 上游 HTTP 错误的判定规则：冷却秒数、限流、工具参数被拒。 */
public final class HttpErrorRules {

   private HttpErrorRules() { }

   public static int parseCooldownSeconds(String errorText) {
      if (errorText == null || errorText.isEmpty()) return 0;
      try {

         java.util.regex.Matcher m = java.util.regex.Pattern
                 .compile("(?:约|大约)?\\s*(\\d{1,5})\\s*秒").matcher(errorText);
         if (m.find()) {
            int s = Integer.parseInt(m.group(1));
            if (s > 0) return Math.min(s, 3600);
         }

         java.util.regex.Matcher m2 = java.util.regex.Pattern
                 .compile("(?:retry[_-]?after\"?\\s*[:=]?\\s*|冷却时间[:：]?\\s*)(\\d{1,5})",
                         java.util.regex.Pattern.CASE_INSENSITIVE).matcher(errorText);
         if (m2.find()) {
            int s = Integer.parseInt(m2.group(1));
            if (s > 0) return Math.min(s, 3600);
         }
      } catch (Exception ignored) { }
      return 0;
   }

   public static boolean isRateLimited(int code, String errorText) {
      if (code == 429) return true;
      if (code != 503 && code != 502 && code != 500) return false;
      String t = errorText == null ? "" : errorText;
      return t.contains("冷却") || t.contains("限流") || t.contains("rate") || t.contains("Rate")
              || t.contains("overload") || t.contains("Overload") || t.contains("too many")
              || t.contains("Too Many") || t.contains("capacity") || t.contains("busy");
   }

   public static boolean isToolsRejection(int code, String errorText) {
      String t = errorText == null ? "" : errorText.toLowerCase();
      boolean mentionsTools = t.contains("tool") || t.contains("function")
              || t.contains("工具") || t.contains("functions");
      if (!mentionsTools) return false;
      if (code == 400 || code == 422) return true;
      return t.contains("not support") || t.contains("unsupported") || t.contains("不支持")
              || t.contains("unknown") || t.contains("unknown field")
              || t.contains("invalid") || t.contains("参数");
   }
}
