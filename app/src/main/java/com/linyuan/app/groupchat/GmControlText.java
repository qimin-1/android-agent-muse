package com.linyuan.app.groupchat;

/** 群聊启停与重试的直接操作文案。 */
final class GmControlText {

   private GmControlText() { }

   static String pausedNotice() {
      return "已暂停讨论（重新打开「▶ 讨论」后才能继续）。";
   }

   /** 点开讨论时的系统提示：有无提问 × 是否已讨论过。 */
   static String startedNotice(boolean hasAsk, boolean alreadyDiscussed) {
      if (!hasAsk) {
         return "已开启讨论：说出你的需求，成员们就会开始讨论。";
      }
      return alreadyDiscussed
              ? "已开启讨论：接着之前的内容继续。"
              : "已开启讨论：开始讨论你说的需求。";
   }

   static String startedToast() {
      return "已开启讨论：说出你的需求，他们就会开始";
   }

   static String retryNeedsStart() {
      return "先打开「▶ 讨论」开关，再点重试";
   }

   static String retryRestart() {
      return "重新开始讨论（从断掉的角色继续）";
   }

   static String seqNotFound(int seq) {
      return "找不到 #" + seq;
   }
}