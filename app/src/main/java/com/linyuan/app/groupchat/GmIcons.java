package com.linyuan.app.groupchat;

/** 群聊系统消息与头像用的图标：避免 GroupChatManager 里散落 emoji 字面量。 */
final class GmIcons {

   private GmIcons() { }

   static String pin() {
      return "\ud83d\udccc";
   }

   static String numbered() {
      return "\ud83d\udd22";
   }

   static String warn() {
      return "\u26a0\ufe0f";
   }

   static String play() {
      return "\u25b6\ufe0f";
   }

   static String gear() {
      return "\u2699\ufe0f";
   }

   static String hand() {
      return "\ud83d\ude4b";
   }

   static String link() {
      return "\ud83d\udd17";
   }

   static String question() {
      return "\u2753";
   }

   static String check() {
      return "\u2705";
   }

   static String handshake() {
      return "\ud83e\udd1d";
   }

   static String fastForward() {
      return "\u23e9";
   }

   static String robot() {
      return "\ud83e\udd16";
   }

   static String separator() {
      return "\u3001";
   }
}
