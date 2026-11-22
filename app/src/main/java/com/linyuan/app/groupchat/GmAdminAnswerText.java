package com.linyuan.app.groupchat;

/** 管理员回合正文的纯文案规则：正文优先、流式兜底、暂停提示不重复。 */
final class GmAdminAnswerText {

   static final String EMPTY = "（管理员没有返回内容）";

   static final String PAUSED_EMPTY = "（已暂停：本轮只生成了思考，还没有正文）";

   static final String PAUSED_SUFFIX = "\n\n⏸ （已暂停，内容未生成完）";

   private GmAdminAnswerText() { }

   static String choose(String content, String streamed, boolean paused) {
      String answer = content != null && !content.trim().isEmpty()
              ? content.trim()
              : streamed == null ? "" : streamed.trim();
      if (answer.isEmpty()) {
         return paused ? PAUSED_EMPTY : EMPTY;
      }
      if (paused && !answer.startsWith("（已暂停")) {
         return answer + PAUSED_SUFFIX;
      }
      return answer;
   }
}