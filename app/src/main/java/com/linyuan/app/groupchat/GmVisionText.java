package com.linyuan.app.groupchat;

/** 图片重新识别的用户提示。 */
final class GmVisionText {

   private GmVisionText() { }

   static String retrying() {
      return "正在重新识别图片…";
   }

   static String retryResult(int stillFailed) {
      return stillFailed == 0
              ? "图片识别完成，内容已交给群里讨论"
              : "识别还是失败，可以过会儿再试";
   }

   static String retryError(String message) {
      return "重新识别失败：" + message;
   }
}