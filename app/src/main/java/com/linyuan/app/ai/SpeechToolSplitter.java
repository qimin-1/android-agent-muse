package com.linyuan.app.ai;

import com.linyuan.app.core.MarkerStripper;

/** 把一条历史消息拆成「正文」和「工具记录」两段，供回放时分别注入。 */
public final class SpeechToolSplitter {

   private SpeechToolSplitter() { }

   public static String[] split(String content) {
      String[] out = new String[]{"", ""};
      if (content == null || content.isEmpty()) return out;
      String c = MarkerStripper.stripFinalMarkers(content);
      if (c.contains("@@MEMORY:")) {
         StringBuilder nb = new StringBuilder();
         for (String ln : c.split("\n", -1)) {
            if (ln.trim().startsWith("@@MEMORY:")) continue;
            if (nb.length() > 0) nb.append("\n");
            nb.append(ln);
         }
         c = nb.toString();
      }
      int mui = c.indexOf("@@MEMUSE:");
      if (mui >= 0) {
         int lineEnd = c.indexOf('\n', mui);
         if (lineEnd >= 0) {
            int idsEnd = c.indexOf('\n', lineEnd + 1);
            c = c.substring(0, mui) + (idsEnd >= 0 ? c.substring(idsEnd) : "");
         } else {
            c = c.substring(0, mui);
         }
      }
      int ti = c.indexOf("@@THINKING:");
      int oi = c.indexOf("@@TOOLS:");
      int firstMarker = -1;
      if (ti >= 0 && oi >= 0) firstMarker = Math.min(ti, oi);
      else if (ti >= 0) firstMarker = ti;
      else if (oi >= 0) firstMarker = oi;
      out[0] = (firstMarker >= 0 ? c.substring(0, firstMarker) : c).trim();
      if (oi >= 0) {
         String tools = c.substring(oi + "@@TOOLS:".length()).trim();
         int lateTi = tools.indexOf("@@THINKING:");
         if (lateTi >= 0) {
            int after = tools.indexOf("@@", lateTi + "@@THINKING:".length());
            tools = (tools.substring(0, lateTi) + (after >= 0 ? tools.substring(after) : "")).trim();
         }
         out[1] = tools;
      }
      return out;
   }
}
