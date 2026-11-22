package com.linyuan.app.groupchat;

/**
 * User-facing system messages and alert text for administrator escalation.
 *
 * <p>These strings used to be assembled inline inside {@code GroupChatManager}.
 * Keeping them here makes the wording testable on the JVM and prevents the
 * three call sites (repeat loop, failed requests, admin fallback) from drifting
 * apart.
 */
final class GmAdminNotices {

   private GmAdminNotices() {
   }

   static String repeatPausedBody(String who, int count, String sample) {
      return who + " 连续 " + (count > 0 ? count : 0) + " 次出现生成循环（重复片段："
              + oneLine(sample) + "），已暂停等管理员核验。";
   }

   static String repeatAlertTitle(String who) {
      return "⚠️ " + who + " 生成循环，讨论已暂停等你判断";
   }

   static String repeatAlertBody(String sample) {
      return "重复内容：" + oneLine(sample);
   }

   static String failurePausedBody(String who, int attempts, boolean rateLimited) {
      return who + " 连续 " + attempts + " 次请求失败"
              + (rateLimited ? "（上游限流）" : "") + "，已交给管理员判断下一步。";
   }

   static String failureAlertTitle(String who) {
      return "⚠️ " + who + " 反复请求失败，已交管理员判断";
   }

   static String failureAlertBody(String errShown) {
      return (errShown == null ? "" : errShown) + "\n（管理员会给你发消息说明情况）";
   }

   static String failureAnswerFallback(String who, String errShown) {
      return "我收到了「" + who + "」反复请求失败的通知，但这次我没能给出判断"
              + "（我的模型请求可能也受到了同一问题影响）。\n"
              + "错误信息：" + (errShown == null ? "—" : errShown);
   }

   static String basicInfoNote(int requested, int matched, String names, int added, int removed) {
      String unknownNote = requested > matched
              ? "（其中 " + (requested - matched) + " 个 id 在基础信息库里不存在，已忽略，"
              + "请用 read_basic_info 核对后重传）"
              : "";
      if (requested == 0) {
         return "管理员已清空本群的基础信息公告。";
      }
      return "管理员把 " + matched + " 条基础信息设为本群公告（" + names + "）"
              + (added > 0 || removed > 0
              ? "；本次新增 " + added + " 条、移除 " + removed + " 条。"
              : "。")
              + unknownNote;
   }

   static String orderReviewFallback() {
      return "（管理员分析了顺序建议，但没有给出结论）";
   }

   static String orderReviewMessage(int round, String answer) {
      return "【第 " + round + " 轮顺序评估】\n" + answer;
   }

   static String alertPreview(String answer) {
      return answer.length() > 80 ? answer.substring(0, 80) + "…" : answer;
   }

   static String adminAlertTitle() {
      return "🧑‍✈️ 管理员有话要说";
   }

   static String adminAlertOpenHint() {
      return "\n（点群聊卡片的「🧑‍✈️」查看）";
   }

   private static String oneLine(String text) {
      return text == null ? "—" : text.replace("\n", " ");
   }
}