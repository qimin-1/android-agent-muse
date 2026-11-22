package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/** 管理员自动任务（失败接管、顺序评估）的任务描述文本。 */
final class GmAdminPrompts {
   private GmAdminPrompts() { }

   static String failureTakeover(String who, int round, int attempts, boolean rateLimited,
                                 int cooldownSec, String errShown) {
      StringBuilder task = new StringBuilder();
      task.append("【自动任务】群里出事了，系统把处置权交给你，请你判断下一步。\n\n");
      task.append("事件：专家「").append(who).append("」在第 ").append(round)
          .append(" 轮连续 ").append(attempts).append(" 次请求失败")
          .append(rateLimited ? "（上游限流，最后一次冷却提示约 " + GmRetryPolicy.fmtDuration(cooldownSec) + "）"
                              : "（不是限流，是普通失败：网络/服务端错误一类）")
          .append("。系统已按规则自动重试过，现在停了。\n")
          .append("最后一次的错误信息：").append(errShown == null ? "—" : errShown)
          .append("\n\n请你按顺序做：\n")
          .append("① **先调查清楚**：用 read_anomalies 看这个群最近的失败记录（谁、什么类型、什么时候），"
                  + "用 read_discussion 看这位专家最近说了什么、讨论进行到哪，"
                  + "用 list_experts 看它的配置（模型/服务商/是否联网）。\n")
          .append("② 判断性质：像是**偶发抖动**（网络、上游临时故障）→ 值得再试；"
                  + "像是**配置问题**（模型不存在/密钥失效/地址错）或**持续限流** → 不该硬试，"
                  + "该换模型或服务商，那就提提案（propose_member_config）等我点允许。\n")
          .append("③ 如果结论是「值得立刻再试」→ 调用 **retry_failed_role** 自己触发重试"
                  + "（一次只重试一次，别连续猛试）。\n")
          .append("④ **必须**给我写一条消息说明情况——不是只说「我做了 X」，"
                  + "而是讲清楚：出了什么事、你查到了什么、你为什么这么判断、接下来会怎样。\n");
      return task.toString();
   }

   static String orderReview(int round, List<AppDatabase.GmFeedback> orders) {
      StringBuilder task = new StringBuilder();
      task.append("【自动任务】第 ").append(round).append(" 轮结束，以下专家对发言顺序提出了建议。\n");
      task.append("请你：① 用 list_experts 看清当前顺序；② 判断这些建议是否合理（你是专业人士，不是有求必应——"
              + "不合理的要说明为什么不改）；③ 用 propose_order 提交提案（如果确实该调）；"
              + "④ 用一段话向用户汇报：谁提了什么、你的结论是什么。\n\n");
      task.append("专家们的原话：\n");
      for (AppDatabase.GmFeedback f : orders) {
         task.append("· ").append(f.author == null ? "成员" : f.author)
                 .append(f.context == null || f.context.isEmpty() ? "" : "（" + f.context + "）")
                 .append("：").append(f.title == null ? "" : f.title);
         if (f.detail != null && !f.detail.trim().isEmpty()) task.append(" —— ").append(f.detail.trim());
         task.append("\n");
      }
      return task.toString();
   }
}