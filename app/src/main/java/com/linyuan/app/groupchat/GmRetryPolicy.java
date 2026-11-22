package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.ai.HttpErrorRules;

/** 角色请求失败后的重试判定：限流冷却、普通失败等待、给用户的提示文案。纯函数。 */
final class GmRetryPolicy {

   static final int MAX_AUTO_RETRY = 3;
   static final int MAX_PLAIN_RETRY = 2;
   static final long PLAIN_RETRY_WAIT_MS = 30000L;

   private GmRetryPolicy() { }

   static final class Decision {
      final boolean canAutoRetry;
      final boolean rateLimited;
      final int cooldownSec;
      final long waitMs;
      final String tip;

      Decision(boolean canAutoRetry, boolean rateLimited, int cooldownSec, long waitMs, String tip) {
         this.canAutoRetry = canAutoRetry;
         this.rateLimited = rateLimited;
         this.cooldownSec = cooldownSec;
         this.waitMs = waitMs;
         this.tip = tip;
      }
   }

   static Decision decide(int retryCount, String error, String memberName) {
      int cooldownSec = parseCooldownFromError(error);
      boolean rateLimited = cooldownSec > 0;
      boolean canAutoRetry = rateLimited
              ? retryCount < MAX_AUTO_RETRY
              : retryCount < MAX_PLAIN_RETRY;
      long waitMs = canAutoRetry
              ? (rateLimited ? (long) cooldownSec * 1000L + 5000L : PLAIN_RETRY_WAIT_MS)
              : 0L;

      String who = memberName == null || memberName.isEmpty() ? "该角色" : memberName;
      String tip;
      if (rateLimited && canAutoRetry) {
         tip = "上游限流：约 " + fmtDuration(cooldownSec) + " 后可再请求，"
                 + "会自动重试（第 " + (retryCount + 1) + "/" + MAX_AUTO_RETRY + " 次）。"
                 + "想更快可先换服务商（「👥 成员」或批量面板「🔁 统一设置模型」）。";
      } else if (rateLimited) {
         tip = "上游限流：约 " + fmtDuration(cooldownSec) + " 后可再请求，自动重试已用完。"
                 + "已交给管理员判断下一步（他会给你发消息）。";
      } else if (canAutoRetry) {
         tip = "请求没成功（非限流）。约 " + fmtDuration((int) (PLAIN_RETRY_WAIT_MS / 1000L))
                 + "后自动重试（第 " + (retryCount + 1) + "/" + MAX_PLAIN_RETRY + " 次）。"
                 + "若一直失败，可到「👥 成员」给 " + who + " 换模型/服务商。";
      } else {
         tip = "已自动重试 " + MAX_PLAIN_RETRY + " 次仍未成功，已交给管理员判断下一步"
                 + "（他会给你发消息）。也可到「👥 成员」给 " + who + " 换模型/服务商。";
      }
      return new Decision(canAutoRetry, rateLimited, cooldownSec, waitMs, tip);
   }

   static int parseCooldownFromError(String err) {
      if (err == null) return 0;
      try {
         java.util.regex.Matcher m = java.util.regex.Pattern.compile("@@CD:(\\d{1,5})").matcher(err);
         if (m.find()) return Integer.parseInt(m.group(1));
      } catch (Exception ignored) { }
      return HttpErrorRules.parseCooldownSeconds(err);
   }

   static String stripCooldownMarker(String err) {
      if (err == null) return "";
      return err.replaceAll("@@CD:\\d{1,5}\\s*", "").trim();
   }

   static String fmtDuration(int seconds) {
      return com.linyuan.app.core.DurationText.cooldown(seconds);
   }
}
