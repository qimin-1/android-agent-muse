package com.linyuan.app.groupchat;

/** 讨论生命周期（开始/续跑/上限/回答后恢复）的系统文案。 */
final class GmDiscussionText {

   private GmDiscussionText() { }

   static String startedBanner() {
      return "\ud83e\udd16 讨论开始（自由发言，可沉默；一直讨论到全员确认最终方案为止）";
   }

   static String resumedFrom(int round) {
      return "从上次中断处继续：第 " + round + " 轮（本轮已发言的角色不重复）。";
   }

   static String messageLimit() {
      return "已达全群消息上限，讨论结束。";
   }

   static String inquiryResumed(boolean started) {
      return started ? "已收到你的确认，继续讨论。"
              : "已保存你的回答。重新打开「▶ 讨论」开关后继续讨论。";
   }

   static String noActiveRoles() {
      return "这个群还没有参战角色";
   }

   static String inquiryTitle(int round) {
      return "第 " + round + " 轮 · 需要你确认的问题";
   }

   static String inquiryFallbackTitle() {
      return "需要你确认的问题";
   }
}