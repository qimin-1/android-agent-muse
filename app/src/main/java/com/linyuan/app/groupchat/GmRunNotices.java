package com.linyuan.app.groupchat;

import com.linyuan.app.core.DurationText;

/** 群聊运行期通知：顺序建议、重试 toast、跳过调用与退化重复。 */
final class GmRunNotices {

   private GmRunNotices() { }

   static String orderNotice(int count, String names) {
      return "本轮有 " + count + " 位专家对发言顺序提出了建议（" + names + "），已交给管理员评估。";
   }

   static String retryToast(String failedName, long leftMs) {
      String tail = leftMs > 5000L
              ? "（原冷却还剩 " + DurationText.cooldown((int) (leftMs / 1000L)) + "）" : "";
      return "已重试：" + (failedName == null ? "继续讨论" : "接着 " + failedName + " 继续") + tail;
   }

   static String callSkipped(String role, String err) {
      return role + " 调用失败，已按「停止」跳过：" + err;
   }

   static String repeatSummary(int repeatCount) {
      return "生成退化重复：同一片段重复约 " + repeatCount + " 次";
   }

   static String repeatRetry(int next, int max) {
      return "第 " + next + "/" + max + " 次重跑（参数不变）";
   }

   /** 估算 token 是否已到硬停线。 */
   static boolean hitsContextLimit(int usedTokens, int hardStop) {
      return usedTokens >= hardStop;
   }

   static String contextLimitNotice(int ctxBudget) {
      return "上下文已接近上限（约 " + (ctxBudget / 10000) + " 万 token 预算），为安全起见结束讨论。"
              + "若还需继续，请导出方案后另开新群继续。";
   }

   static String crashNotice(String message) {
      return "讨论异常结束：" + message;
   }
}