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
}