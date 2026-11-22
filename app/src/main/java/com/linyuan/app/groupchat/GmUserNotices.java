package com.linyuan.app.groupchat;

/**
 * User-facing toasts for the group-chat entry flow.
 *
 * <p>Kept out of GroupChatManager so the blocked-state wording and the
 * image-recognition warning count stay testable on the JVM.
 */
final class GmUserNotices {

   private GmUserNotices() {
   }

   static String roomBusy() {
      return "这个群正在讨论中…可先暂停";
   }

   static String noMembers() {
      return "先添加成员（点右上角「👥 成员」）";
   }

   static boolean shouldWarnVision(int failedCount) {
      return failedCount > 0;
   }

   static String visionFailed(int failedCount) {
      return "有 " + failedCount + " 张图片没识别成功，可以点聊天区的「重新识别」再试";
   }

   static String requirementsRecorded() {
      return "已记下你的需求。点下面「▶ 讨论」开启，他们就会开始讨论";
   }
}