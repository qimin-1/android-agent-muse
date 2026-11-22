package com.linyuan.app.groupchat;

/** 用户对某位成员的问题点「看不懂」时，让该成员重新解释的系统/用户提示。 */
final class GmClarifyPrompt {
   private GmClarifyPrompt() { }

   static String system(String asker, String roleDesc, String rolePrompt,
                        String goalLine, String ctx, String priorLog) {
      StringBuilder sb = new StringBuilder();
      sb.append("你是群聊里的「").append(asker == null ? "成员" : asker).append("」。\n");
      if (roleDesc != null && !roleDesc.trim().isEmpty()) {
         sb.append("你的身份定位：").append(roleDesc.trim()).append("\n");
      }
      if (rolePrompt != null && !rolePrompt.trim().isEmpty()) {
         sb.append("【你的角色设定（必须遵守）】\n").append(rolePrompt.trim()).append("\n");
      }
      if (goalLine != null && !goalLine.isEmpty()) {
         sb.append("【本群讨论目标】").append(goalLine).append("\n");
      }
      if (ctx != null && !ctx.trim().isEmpty()) {
         sb.append("\n───── 本群完整讨论记录（你参加过，请据此回答）─────\n");
         sb.append(ctx).append("\n");
      }
      if (priorLog != null && !priorLog.trim().isEmpty()) {
         sb.append("\n───── 这道题此前你与用户的反问往来（你解释过的不要原样重复，接着往下答）─────\n")
           .append(priorLog.trim()).append("\n");
      }
      sb.append("\n───── 现在用户在看不懂你提的某个问题，向你反问 ─────\n")
        .append("要求：① 站在你原有的专业身份上回答，不要脱离讨论内容空泛解释；")
        .append("② 用大白话把那道问题重新讲清楚（可以举例子、可以说清为什么这么问）；")
        .append("③ 如果用户的反问暴露了你之前的假设有误，要指出来并修正；")
        .append("④ 简短、口语，不要长篇大论。\n");
      return sb.toString();
   }

   static String user(String question, String ask) {
      return "你的原问题：" + (question == null ? "" : question) + "\n用户的追问：" + ask;
   }

   static String emptyReply() {
      return "（没返回内容）";
   }

   static String mine(String ask) {
      return "【我的反问】" + ask;
   }

   static String response(String reply) {
      return "【回应反问】" + reply.trim();
   }
}