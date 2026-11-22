package com.linyuan.app.ai;

import java.util.Locale;

/** 回复质量启发式：伪造工具行、假装做过动作、只说不做、续写标记与重叠。 */
public final class ReplyGuard {

   public static final String CONTINUE_DONE = "<END>";

   private static final String SENTENCE_ENDS = "。！？…!?；;」』）)】]\"'”’*`~|";

   private static final String[] KNOWN_TOOLS = {
       "accessibility", "add_calendar_event", "app_control", "browser_back", "browser_click",
       "browser_close", "browser_links", "browser_open", "browser_read", "browser_search",
       "browser_type", "contacts", "create_task", "fetch_url", "file_manager", "flashlight",
       "get_device_status", "get_system_info", "list_apps", "list_contacts", "list_group_rooms",
       "list_tasks", "make_call", "manage_memory", "manage_task", "media_control", "open_maps_app",
       "open_app", "phone_status", "read_calendar", "read_group_chat", "read_phone_history",
       "map_close", "map_locate", "map_navigate", "map_open", "map_route", "map_search", "map_stop",
       "read_photos", "read_sms", "save_document", "search_sessions", "self_note", "send_sms",
       "read_memory_library",
       "perception",
       "set_alarm", "set_brightness",
       "set_dnd", "set_volume", "take_screenshot", "web_search", "web_link", "diary",
       "generate_image", "list_image_models", "map_layer", "map_weather", "tap_script"
   };

   private static final String[] TOOL_RETURN_LITERALS = {
       "\"note\":\"已在内置浏览器打开",
       "\"saved\":true",
       "{\"ok\":true,\"note\""
   };

   private static final String[][] ACTION_CLAIMS = {

       {"打开", "网页"}, {"打开", "浏览器"}, {"打开", "网站"}, {"打开", "页面"},
       {"打开", "首页"}, {"打开", "网址"}, {"打开", "链接"}, {"打开", "它"},
       {"搜", "网页"}, {"搜", "结果页"}, {"搜索", "页面"},
       {"截图", "屏幕"}, {"截图", "好"}, {"截", "屏"},
       {"读到", "页面"}, {"读到", "网页"}, {"读了", "页面"}, {"读了", "网页"},

       {"存", "文档库"}, {"保存", "文档库"}, {"存入", "文档库"}, {"存进", "文档库"}
   };

   private ReplyGuard() { }

   /**
    * 判定"模型说它已经写完了"。
    * 容错：去空白、去包裹标点后，<_END 或 <END> 都算 ——
    * 实测模型会回 <END（缺右尖括号）、或带句号/引号，
    * 用严格相等会让标记漏进正文。
    */
   public static boolean isContinueDone(String text) {
      if (text == null) return false;
      String s = text.trim();
      if (s.isEmpty()) return false;
      // 只保留尖括号和字母，忽略标点与引号
      StringBuilder sb = new StringBuilder();
      for (int i = 0; i < s.length(); i++) {
         char c = s.charAt(i);
         if (c == '<' || c == '>' || Character.isLetter(c)) sb.append(c);
      }
      String bare = sb.toString().toUpperCase(Locale.ROOT);
      return bare.equals("<END>") || bare.equals("<END");
   }

   /** 剥掉续写内容里残留的 <END 标记（双保险）。*/
   public static String stripContinueMarkers(String text) {
      if (text == null || text.isEmpty()) return text;
      return text.replace(CONTINUE_DONE, "")
              .replace("<END", "")
              .trim();
   }

   public static String stripOverlapPrefix(String existing, String cont) {
      if (existing == null || existing.isEmpty() || cont == null || cont.isEmpty()) return cont;
      int max = Math.min(120, Math.min(existing.length(), cont.length()));
      for (int len = max; len >= 6; len--) {
         if (existing.regionMatches(existing.length() - len, cont, 0, len)) {
            return cont.substring(len);
         }
      }
      return cont;
   }

   public static String tailForPrompt(String text) {
      String t = text == null ? "" : text.trim();
      if (t.length() <= 24) return t;
      return "…" + t.substring(t.length() - 24);
   }

   public static boolean looksFinished(String text) {
      String t = text == null ? "" : text.trim();
      if (t.isEmpty()) return false;
      return SENTENCE_ENDS.indexOf(t.charAt(t.length() - 1)) >= 0;
   }

   public static boolean isFabricatedLine(String line) {
      if (line == null) return false;
      String t = line.trim();
      if (t.isEmpty()) return false;

      if (t.equals("〔我当时查到的资料〕") || t.equals("（我当时查到的资料）")) return true;

      for (String lit : TOOL_RETURN_LITERALS) {
         if (t.contains(lit)) return true;
      }

      String body = t;
      if (body.startsWith("[WS] ")) body = body.substring(5).trim();
      else if (body.startsWith("[FB] ")) body = body.substring(5).trim();
      else if (body.startsWith("🔧")) body = body.substring("🔧".length()).trim();
      for (String n : KNOWN_TOOLS) {
         if (body.startsWith(n + "(")) return true;
      }
      return false;
   }

   public static boolean claimsSentButNeverTyped(String content, String toolLog) {
      if (content == null || content.isEmpty()) return false;

      if (toolLog != null && (toolLog.contains("type") || toolLog.contains("set_text"))) return false;

      String[] claimWords = {
          "已发送", "发送成功", "发出去了", "已发出", "发过去了", "已回复", "回复成功",
          "已把消息", "消息已发", "已经发送", "成功发送"
      };
      for (String w : claimWords) {
         if (content.contains(w)) return true;
      }
      return false;
   }

   public static String findFabricatedToolLine(String content) {
      if (content == null || content.isEmpty()) return null;
      for (String ln : content.split("\n", -1)) {
         if (!isFabricatedLine(ln)) continue;
         String t = ln.trim();
         for (String n : KNOWN_TOOLS) {
            if (t.contains(n)) return n;
         }
         return "工具记录";
      }
      return null;
   }

   public static String stripFabricatedToolLines(String content) {
      if (content == null || content.isEmpty()) return content;
      StringBuilder out = new StringBuilder();
      boolean dropped = false;
      for (String ln : content.split("\n", -1)) {
         if (isFabricatedLine(ln)) { dropped = true; continue; }
         if (out.length() > 0) out.append("\n");
         out.append(ln);
      }
      if (!dropped) return content;
      String r = out.toString();
      while (r.contains("\n\n\n")) r = r.replace("\n\n\n", "\n\n");
      return r.trim();
   }

   public static boolean looksLikeActionClaim(String content) {
      if (content == null || content.isEmpty()) return false;
      String head = content.length() > 200 ? content.substring(0, 200) : content;
      for (String sent : head.split("[。！？!?\n]")) {
         String t = sent.trim();
         if (t.isEmpty()) continue;
         boolean done = t.contains("已经") || t.contains("已") || t.contains("好了")
                 || t.contains("成功") || t.contains("刚才") || t.contains("现在屏幕上")
                 || t.contains("屏幕上就是") || t.contains("切过去了") || t.contains("在屏幕上");
         if (!done) continue;

         if (t.endsWith("吗") || t.endsWith("呢") || t.contains("要我") || t.contains("需要我")) continue;
         for (String[] pair : ACTION_CLAIMS) {
            if (t.contains(pair[0]) && t.contains(pair[1])) return true;
         }
      }
      return false;
   }

   public static boolean looksLikeAnnouncement(String content) {
      if (content == null) return false;
      String head = content.length() > 80 ? content.substring(0, 80) : content;

      String[] patterns = {
          "我先", "我来", "让我", "我这就", "我马上", "正在", "稍等", "接下来我",
          "我准备", "我帮你", "我这就帮", "先帮", "先去", "先把", "先给你",
          "已经存", "已存", "已记录", "已保存", "记录一下", "保存一下", "存一下", "记一下",

          "准备添加", "准备把", "准备给", "准备为", "即将添加", "打算添加", "打算把",
          "接下来", "下面我", "我现在把", "我现在就", "这就为你", "这就把",
          "添加以下", "加入以下", "把以下", "以下专家", "以下角色"
      };
      for (String p : patterns) {
         if (head.startsWith(p) || head.contains(p + "把") || head.contains(p + "先")) return true;
      }

      if (content.length() < 160) {
         String[] shortPre = {"我准备", "准备添加", "即将", "打算", "接下来我", "下面我"};
         for (String p : shortPre) {
            if (head.contains(p)) return true;
         }
      }

      if (content.length() < 120 && (content.contains("存进长期记忆") || content.contains("存入记忆")
              || content.contains("保存到记忆") || content.contains("记到记忆") || content.contains("存到记忆"))) {
         return true;
      }

      String lower = head.toLowerCase(Locale.ROOT)
              .replace('\u2019', '\'').replace('\u2018', '\'')
              .replace('\u201c', '"').replace('\u201d', '"');
      String[] enPatterns = {
          "i'll ", "i will ", "let me ", "i'm going to ", "i am going to ",
          "first, i", "first i", "i'll start", "let me start", "starting by",
          "i'll begin", "let me begin", "i need to ", "now i'll", "next, i",
          "i'm about to", "i am about to", "let me check", "i'll check",
          "i will check", "let me open", "i'll open", "i will open"
      };

      if (content.length() < 200) {
         for (String p : enPatterns) {
            if (lower.startsWith(p) || lower.contains(p)) return true;
         }
      }
      return false;
   }
}
