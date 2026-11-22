package com.linyuan.app.groupchat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GmClarifyPromptTest {

   @Test
   public void includesRoleGoalContextAndPriorLog() {
      String s = GmClarifyPrompt.system("架构师", "负责系统结构", "你的设定", "做个记账 App",
              "讨论记录正文", "上一轮问答");
      assertTrue(s.startsWith("你是群聊里的「架构师」。"));
      assertTrue(s.contains("你的身份定位：负责系统结构"));
      assertTrue(s.contains("【你的角色设定（必须遵守）】\n你的设定"));
      assertTrue(s.contains("【本群讨论目标】做个记账 App"));
      assertTrue(s.contains("───── 本群完整讨论记录（你参加过，请据此回答）─────\n讨论记录正文"));
      assertTrue(s.contains("───── 这道题此前你与用户的反问往来"));
      assertTrue(s.contains("上一轮问答"));
      assertTrue(s.endsWith("④ 简短、口语，不要长篇大论。\n"));
   }

   @Test
   public void skipsEmptyOptionalSections() {
      String s = GmClarifyPrompt.system(null, "  ", null, "", "  ", null);
      assertTrue(s.startsWith("你是群聊里的「成员」。"));
      assertFalse(s.contains("身份定位"));
      assertFalse(s.contains("角色设定"));
      assertFalse(s.contains("讨论目标"));
      assertFalse(s.contains("完整讨论记录"));
      assertFalse(s.contains("反问往来"));
      assertTrue(s.contains("向你反问"));
   }

   @Test
   public void userMessageCombinesQuestionAndFollowUp() {
      assertEquals("你的原问题：要不要缓存？\n用户的追问：缓存是什么",
              GmClarifyPrompt.user("要不要缓存？", "缓存是什么"));
      assertEquals("你的原问题：\n用户的追问：解释一下", GmClarifyPrompt.user(null, "解释一下"));
   }

   @Test
   public void emptyReplyAndChatLabelsAreExact() {
      assertEquals("（没返回内容）", GmClarifyPrompt.emptyReply());
      assertEquals("【我的反问】缓存是什么", GmClarifyPrompt.mine("缓存是什么"));
      assertEquals("【我的反问】", GmClarifyPrompt.mine(""));
   }

   @Test
   public void responseLabelTrimsTheReply() {
      assertEquals("【回应反问】缓存就是…", GmClarifyPrompt.response("  缓存就是…  "));
      assertEquals("【回应反问】", GmClarifyPrompt.response("   "));
   }
}