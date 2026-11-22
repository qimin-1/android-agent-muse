package com.linyuan.app.groupchat;

/** 定稿按钮、确认清单标题与逐人标签的纯文案规则。 */
final class GmConfirmText {

   private GmConfirmText() { }

   static String button(int confirmed, int active) {
      return "定稿 " + confirmed + "/" + active;
   }

   static String pending(String name) {
      return "\u23f3 " + name + "（还没确认）";
   }

   static String confirmed(String name) {
      return "\u2705 " + name + "（已确认）";
   }

   static String title(int confirmed, int active, int waiting) {
      return button(confirmed, active)
              + (waiting == 0
              ? "（全员已确认，讨论可以结束）"
              : "（还差 " + waiting + " 人）");
   }
}