package com.linyuan.app.groupchat;

/** 群成员请求失败时的两段固定文案：聊天系统消息与异常摘要。 */
final class GmFailureText {

   private GmFailureText() { }

   static String systemNotice(String role, String err) {
      return "⚠️ " + role + " 请求失败：" + err;
   }

   static String anomalySummary(boolean rateLimited, int cooldownSec,
                                int retryCount, boolean canAutoRetry) {
      return "请求失败"
              + (rateLimited ? "（限流，冷却 " + cooldownSec + "s）" : "（非限流）")
              + "，第 " + (retryCount + 1) + " 次失败"
              + (canAutoRetry ? "，将自动重试" : "，自动重试已用完，转管理员");
   }
}