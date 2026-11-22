package com.linyuan.app.core;

import java.util.ArrayList;
import java.util.List;

/** 聊天消息内容里的 @@TOOLS/@@THINKING/@@IMG/@@DOC 等标记解析（纯字符串）。 */
public final class MessageContentParts {

   public String content = "";
   public String toolLog = "";
   public String thinkingContent = "";
   public String imagePath;
   public String docName;
   public String docBody;
   public String genImgModel = "";
   public final List<String> imgPaths = new ArrayList<>();

   public static MessageContentParts parse(String raw) {
      MessageContentParts p = new MessageContentParts();
      String displayContent = raw == null ? "" : raw;

      displayContent = extractToolLog(p, displayContent);

      displayContent = extractThinking(p, displayContent);

      displayContent = cutBefore(displayContent, "@@MEMUSE:");

      displayContent = extractImagePath(p, displayContent);

      displayContent = cutBefore(displayContent, "@@DUR:");

      displayContent = cutBefore(displayContent, "@@UPTO:");

      displayContent = stripMarkerLines(displayContent, "@@ERR:");
      displayContent = stripMarkerLines(displayContent, "@@MEMORY:");

      displayContent = extractDoc(p, displayContent);

      collectImageLines(p, raw);
      p.content = displayContent;

      cleanToolLog(p);
      return p;
   }

   private static String extractToolLog(MessageContentParts p, String displayContent) {
      int toolsIdx = displayContent.indexOf("@@TOOLS:");
      if (toolsIdx >= 0) {
         p.toolLog = displayContent.substring(toolsIdx + "@@TOOLS:".length()).trim();
         displayContent = displayContent.substring(0, toolsIdx).trim();
      }
      return displayContent;
   }

   private static String extractThinking(MessageContentParts p, String displayContent) {
      int thinkingIdx = displayContent.indexOf("@@THINKING:");
      if (thinkingIdx >= 0) {
         p.thinkingContent = displayContent.substring(thinkingIdx + "@@THINKING:".length()).trim();
         displayContent = displayContent.substring(0, thinkingIdx).trim();
      }
      return displayContent;
   }

   /** 把 marker 之后的内容整段切掉（@@MEMUSE / @@DUR / @@UPTO 三处原本是同一段写法）。 */
   private static String cutBefore(String displayContent, String marker) {
      int idx = displayContent.indexOf(marker);
      if (idx >= 0) {
         displayContent = displayContent.substring(0, idx).trim();
      }
      return displayContent;
   }

   private static String extractImagePath(MessageContentParts p, String displayContent) {
      int imgIdx = displayContent.indexOf("@@IMG:");
      if (imgIdx >= 0) {
         String after = displayContent.substring(imgIdx + "@@IMG:".length()).trim();
         int nl = after.indexOf('\n');
         p.imagePath = (nl >= 0 ? after.substring(0, nl) : after).trim();
         displayContent = displayContent.substring(0, imgIdx).trim();
      }
      return displayContent;
   }

   private static String extractDoc(MessageContentParts p, String displayContent) {
      int docIdx = displayContent.indexOf("@@DOC:");
      if (docIdx >= 0) {
         String after = displayContent.substring(docIdx + "@@DOC:".length());
         int nl = after.indexOf('\n');
         p.docName = (nl >= 0 ? after.substring(0, nl) : after).trim();
         p.docBody = (nl >= 0 ? after.substring(nl + 1) : "").trim();
         p.docBody = p.docBody.replace("（文档过长已截断）", "").trim();
         displayContent = displayContent.substring(0, docIdx).trim();
      }
      return displayContent;
   }

   private static void collectImageLines(MessageContentParts p, String raw) {
      String rawLines = raw == null ? "" : raw;
      for (String ln : rawLines.split("\n")) {
         String t = ln.trim();
         if (t.startsWith("@@IMG:")) {
            String pp = t.substring("@@IMG:".length()).trim();
            if (!pp.isEmpty()) p.imgPaths.add(pp);
         } else if (t.startsWith("@@IMGMODEL:")) {
            p.genImgModel = t.substring("@@IMGMODEL:".length()).trim();
         }
      }
   }

   private static void cleanToolLog(MessageContentParts p) {
      if (!p.toolLog.isEmpty()) {
         StringBuilder cleanLog = new StringBuilder();
         for (String ln : p.toolLog.split("\n", -1)) {
            String t = ln.trim();
            if (t.startsWith("@@IMG:") || t.startsWith("@@IMGMODEL:")) continue;
            if (cleanLog.length() > 0) cleanLog.append("\n");
            cleanLog.append(ln);
         }
         p.toolLog = cleanLog.toString().trim();
      }
   }

   private static String stripMarkerLines(String text, String prefix) {
      if (!text.contains(prefix)) return text;
      StringBuilder out = new StringBuilder();
      for (String ln : text.split("\n", -1)) {
         if (ln.trim().startsWith(prefix)) continue;
         if (out.length() > 0) out.append("\n");
         out.append(ln);
      }
      return out.toString().trim();
   }
}
