package com.linyuan.app.ai;

/** 工具调用记录的一行格式：[来源前缀] 🔧 名称(参数) → 结果，可附资料正文。 */
final class ToolLogLine {
   private ToolLogLine() { }

   static final String MARK_WEBSEARCH = "[WS] ";
   static final String MARK_FALLBACK = "[FB] ";
   static final String MARK_API = "[API] ";

   /** 来源标记：websearch / custom / bing* / 其它（无前缀）。 */
   static String prefixFor(String source) {
      if ("websearch".equals(source)) return MARK_WEBSEARCH;
      if ("custom".equals(source)) return MARK_API;
      if (source != null && source.startsWith("bing")) return MARK_FALLBACK;
      return "";
   }

   /** 追加一行调用记录；resultDetail 非空时再附一行「资料内容」。 */
   static String append(String existing, String name, String argSummary, String resultSummary,
                        String source, String resultDetail, int detailCap) {
      String line = prefixFor(source) + "🔧 " + name + "(" + argSummary + ")";
      if (resultSummary != null && !resultSummary.trim().isEmpty()) {
         line += " → " + resultSummary.trim();
      }
      if (line.length() > 300) line = line.substring(0, 300);

      StringBuilder out = new StringBuilder(existing == null ? "" : existing);
      if (out.length() > 0) out.append("\n");
      out.append(line);

      if (resultDetail != null && !resultDetail.trim().isEmpty()) {
         String detail = resultDetail.trim();
         if (detail.length() > detailCap) detail = detail.substring(0, detailCap) + "…（内容过长已截断）";
         out.append("\n   └ 资料内容：").append(detail.replace("\n", " "));
      }
      return out.toString();
   }
}