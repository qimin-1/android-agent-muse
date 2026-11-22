package com.linyuan.app.groupchat;

/** 群聊运行期诊断日志：唤醒锁、讨论线程与线程池状态（只给 Logcat，不面向用户）。 */
final class GmRunLog {

   private GmRunLog() { }

   static String wakeAcquired() {
      return "已申请唤醒锁（熄屏后讨论继续）";
   }

   static String wakeAcquireFailed(String msg) {
      return "申请唤醒锁失败: " + msg;
   }

   static String wakeReleased() {
      return "已释放唤醒锁";
   }

   static String wakeReleaseFailed(String msg) {
      return "释放唤醒锁失败: " + msg;
   }

   static String threadStarted(long roomId, String poolStat) {
      return "讨论线程启动 room=" + roomId + " | " + poolStat;
   }

   static String threadDied(long roomId, Throwable t) {
      return "讨论线程异常退出 room=" + roomId + " : " + t;
   }

   static String poolStat(int discussActive, int discussMax, int queued,
                          int bgActive, int bgMax, int rooms) {
      return "讨论池 active=" + discussActive + "/" + discussMax
              + " queued=" + queued
              + " | 后台池 active=" + bgActive + "/" + bgMax
              + " | 在跑房间=" + rooms;
   }

   static String poolUnavailable() {
      return "讨论池状态不可用";
   }

   static String apiFail(String err) {
      return "角色调用失败：" + (err == null ? "未知" : err);
   }

   static String repeatDrift(String role, int count, String sample, int next, int max) {
      return "「" + role + "」本轮生成循环（" + count + " 次 × " + sample + "），"
              + "丢弃并原参数重跑第 " + next + "/" + max + " 次";
   }

   static String repeatAdminReview(String role, int attempts) {
      return "「" + role + "」连续 " + attempts + " 次生成循环，转管理员校验";
   }

   static String toolFailAnomaly(int count) {
      return "本轮有 " + count + " 次工具调用失败";
   }

   static String toolFailRetry(String role, int count, int next, int max) {
      return "「" + role + "」本轮有 " + count + " 次工具调用失败，丢弃产出重跑第 "
              + next + "/" + max + " 次";
   }

   static String toolFailAdopted(String role) {
      return "「" + role + "」工具反复失败且重跑用尽，照常采信本轮产出（不阻塞讨论）";
   }

   static String adminApprovedRetry(String role) {
      return "管理员/用户已批准重试「" + role + "」，重新发起请求";
   }

   static String takeoverExhausted(String role, int count) {
      return "「" + role + "」本轮已让管理员接管 " + count + " 次，不再重复，跳过该角色";
   }

   static String skipUnapproved(String role) {
      return "「" + role + "」反复失败且管理员未批准重试，跳过该角色";
   }

   static String archiveBackfillFailed(String msg) {
      return "补档用户信息库失败: " + msg;
   }

   static String inquiryReminderFailed(String msg) {
      return "询问稿提醒失败: " + msg;
   }

   static String assetsPromptMissing(String name, String file) {
      return "读不到角色「" + name + "」的 assets 提示词: " + file;
   }

   static String phantomHit(String what) {
      return "假完成复检命中（" + what + "）：正文说做了，库里没有对应记录";
   }

   static String phantomCheckFailed(String msg) {
      return "假完成复检失败（保留原回答）: " + msg;
   }

   static String failureNotifyFailed(String msg) {
      return "失败通知发送异常: " + msg;
   }

   static String feedbackNotifyFailed(String msg) {
      return "反馈通知发送异常: " + msg;
   }

   static String endNotifyFailed(String msg) {
      return "讨论结束通知失败: " + msg;
   }

   static String adminReadBasicInfoFailed(String msg) {
      return "adminReadBasicInfo 读基础信息失败: " + msg;
   }

   static String adminReadArchiveFailed(String msg) {
      return "adminReadBasicInfo 读信息库失败: " + msg;
   }

   static String orderEvalFailed(String msg) {
      return "管理员顺序评估失败: " + msg;
   }

   static String repeatReviewFailed(String msg) {
      return "管理员核验生成循环失败: " + msg;
   }

   static String takeoverEventFailed(String msg) {
      return "管理员接管失败事件出错: " + msg;
   }

   static String failedRoleScanFailed(String msg) {
      return "判定失败角色异常: " + msg;
   }

   static String resumePointFailed(String msg) {
      return "推断续跑点失败: " + msg;
   }

   static String visionFailed(String msg) {
      return "群聊图片识别失败: " + msg;
   }

   static String minorityRestored(long roomId, int startRound, int minority) {
      return "续跑恢复少数派续议 room=" + roomId + " round=" + startRound + " minority=" + minority;
   }

   static String autoResumed(long roomId, int lastRound) {
      return "自动续跑被中断的讨论 room=" + roomId + " round=" + lastRound;
   }

   static String resumeAnchorRetry(long roomId, String name, long id, long anchor) {
      return "续跑锚点=重试失败角色 room=" + roomId + " failed=" + name
              + "(id=" + id + ") anchor=" + anchor;
   }

   static String forcedRestart(long roomId) {
      return "room=" + roomId + " 上一场讨论迟迟未收尾，强制接管重启";
   }

   static String minorityActivated(long roomId, int round, int minority, int total) {
      return "少数派续议激活 room=" + roomId + " round=" + round + " minority=" + minority + "/" + total;
   }

   static String breakpointInferred(long roomId, long anchor) {
      return "断点由消息历史推断 room=" + roomId + " anchor=" + anchor + "（本次之前跑的讨论没有断点字段）";
   }

   static String breakpointResumed(long roomId, int round, long afterMember) {
      return "断点续跑 room=" + roomId + " round=" + round + " afterMember=" + afterMember;
   }

   static String bgTaskDiscarded(String msg) {
      return "后台任务在 shutdown 后到达，已丢弃: " + msg;
   }

   static String orderFeedbackDiscovered(int count, long roomId) {
      return "轮末发现 " + count + " 条顺序类反馈，交给管理员分析 room=" + roomId;
   }

   static String speakFailed(long roomId, String role, int cooldownSec, boolean rateLimited,
                             boolean canAutoRetry, int retry, String errShown) {
      return "角色请求失败 room=" + roomId + " role=" + role
              + " cooldown=" + cooldownSec + "s rateLimited=" + rateLimited
              + " canAutoRetry=" + canAutoRetry + " retry=" + retry
              + " : " + errShown;
   }
}