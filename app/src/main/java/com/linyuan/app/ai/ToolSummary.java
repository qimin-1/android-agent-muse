package com.linyuan.app.ai;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Iterator;

/** 工具调用的一行摘要与资料正文（纯 JSON 文本处理）。 */
public final class ToolSummary {

   private ToolSummary() { }

   public static String argSummary(String name, JSONObject args) {
      try {
         StringBuilder sb = new StringBuilder();
         Iterator<String> keys = args.keys();
         while (keys.hasNext()) {
            String k = keys.next();
            String v = args.optString(k, "");

            if (k.startsWith("__")) continue;
            if (v.length() > 40) v = v.substring(0, 40) + "…";
            if (sb.length() > 0) sb.append(", ");
            sb.append(k).append("=").append(v);
         }
         return sb.length() == 0 ? "" : sb.toString();
      } catch (Exception e) {
         return "";
      }
   }

   public static String resultSummary(String name, String resultJson) {
      if (resultJson == null) return "";
      try {
         JSONObject obj = new JSONObject(resultJson);
         if ("search_sessions".equals(name)) {
            JSONArray arr = obj.optJSONArray("results");
            return ToolSummaryText.searchSessions(arr == null ? 0 : arr.length());
         }
         if ("web_search".equals(name)) {
            JSONArray arr = obj.optJSONArray("results");
            return ToolSummaryText.webSearch(arr == null ? 0 : arr.length());
         }
         if ("fetch_url".equals(name)) {
            String t = obj.optString("text", "");
            return ToolSummaryText.fetchUrl(t.length());
         }

         if ("search_user_archive".equals(name)) {
            String list = obj.optString("list", "");
            int n = 0;
            for (int i = 0; i < list.length(); i++) if (list.charAt(i) == '\n') ++n;
            return ToolSummaryText.searchArchive(Math.max(0, n - 2));
         }
         if ("fetch_user_archive".equals(name)) {
            String c = obj.optString("content", "");
            return ToolSummaryText.fetchArchive(c.length());
         }

         if ("confirm_convergence".equals(name)) {
            return obj.optBoolean("success", false) ? ToolSummaryText.convergenceConfirmed()
                    : ToolSummaryText.convergenceRejected(obj.optString("error", ""));
         }
         if ("pass_round".equals(name)) {

            return obj.optBoolean("success", true) ? ToolSummaryText.passRound()
                    : ToolSummaryText.passRoundRejected(obj.optString("error", ""));
         }
         if (obj.has("success")) {
            return obj.optBoolean("success", false) ? obj.optString("message", ToolSummaryText.success())
                    : ToolSummaryText.failurePrefix(obj.optString("error", ""));
         }

         if (obj.has("ok") && !obj.optBoolean("ok", true)) {
            String err = obj.optString("error", "");
            return ToolSummaryText.failureOrPlain(err);
         }
         String s = resultJson.length() > 80 ? resultJson.substring(0, 80) : resultJson;
         return s;
      } catch (Exception e) {
         String s = resultJson.length() > 80 ? resultJson.substring(0, 80) : resultJson;
         return s;
      }
   }

   public static String webDetail(String name, String resultJson, int cap) {
      if (resultJson == null || resultJson.isEmpty()) return null;
      try {
         if ("web_search".equals(name)) {
            JSONObject obj = new JSONObject(resultJson);
            JSONArray arr = obj.optJSONArray("results");
            if (arr == null || arr.length() == 0) return null;
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < arr.length(); i++) {
               JSONObject it = arr.optJSONObject(i);
               if (it == null) continue;
               String title = it.optString("title", "");
               String url = it.optString("url", "");
               String snippet = it.optString("snippet", "");
               if (snippet.isEmpty()) snippet = it.optString("content", "");
               if (title.isEmpty() && snippet.isEmpty()) continue;
               if (sb.length() > 0) sb.append(" ｜ ");
               sb.append(title);
               if (!url.isEmpty()) sb.append(" <").append(url).append(">");
               if (!snippet.isEmpty()) sb.append("：").append(snippet);

               if (sb.length() > cap) break;
            }
            return sb.length() == 0 ? null : sb.toString();
         }
         if ("fetch_url".equals(name)) {
            JSONObject obj = new JSONObject(resultJson);
            String text = obj.optString("text", "");
            if (text.isEmpty()) text = obj.optString("content", "");
            return text.isEmpty() ? null : text;
         }

         if ("search_user_archive".equals(name)) {
            JSONObject obj = new JSONObject(resultJson);
            String list = obj.optString("list", "");
            return list.isEmpty() ? null : list;
         }
         if ("fetch_user_archive".equals(name)) {
            JSONObject obj = new JSONObject(resultJson);
            String content = obj.optString("content", "");
            return content.isEmpty() ? null : content;
         }
      } catch (Exception ignored) { }
      return null;
   }
}
