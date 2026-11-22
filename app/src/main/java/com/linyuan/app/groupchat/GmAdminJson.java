package com.linyuan.app.groupchat;

import org.json.JSONObject;

/** 管理员基础信息工具的 JSON 片段：两条记录 + 使用说明。 */
final class GmAdminJson {

   static final String HINT = "basic_info = 用户的基础事实（服务器/域名/营业执照…）。"
           + "你判断当前这个群需不需要哪几条，然后用 apply_basic_info 传 ids 注入；"
           + "已注入过的（already_injected=true）不用重复注入。\n"
           + "user_archive_demands = 用户在**其它群**提过的需求清单（demand_id + 该需求下有多少组问答）。"
           + "要看某个需求下具体「谁问了什么、用户怎么答的」，用 fetch_user_archive 传 demand_id 抓取"
           + "（可加 keyword 只看相关的，或加 offset/limit 分页）。\n"
           + "⚠️ 不要把所有需求都抓一遍——先看清单判断哪些与当前群相关，再抓那几个。";

   private GmAdminJson() { }

   static String basicInfo(long id, String title, String content, String category, boolean injected) {
      return "{\"id\":" + id
              + ",\"title\":" + JSONObject.quote(title == null ? "" : title)
              + ",\"content\":" + JSONObject.quote(content == null ? "" : content)
              + ",\"category\":" + JSONObject.quote(category == null ? "" : category)
              + ",\"already_injected\":" + injected
              + "}";
   }

   static String demand(long demandId, String title, int pairs, int answered) {
      String name = title == null ? ("需求#" + demandId) : title;
      return "{\"demand_id\":" + demandId
              + ",\"demand\":" + JSONObject.quote(name)
              + ",\"pairs\":" + pairs
              + ",\"answered\":" + answered
              + "}";
   }

   static String hintField() {
      return "\"hint\":" + JSONObject.quote(HINT);
   }

   static String missingIdsError() {
      return "{\"success\":false,\"error\":\"缺少 ids 参数。要注入哪几条基础信息，请用 read_basic_info "
              + "拿到的 id 以逗号分隔传给 ids（例如 ids=\\\"3,7\\\"）。"
              + "确实想清空本群公告时，请显式传 ids=\\\"\\\"（空字符串）。\"}";
   }

   static String applyBasicInfoError(String message) {
      return "{\"success\":false,\"error\":\"注入基础信息时出错：" + message + "\"}";
   }

   static String appliedMessage(String note) {
      return note + " 下一轮起，所有角色都会在上下文顶部看到这些事实，"
              + "不会再为它们提问。你应该给用户写一条说明：你选了哪几条、为什么。";
   }
}