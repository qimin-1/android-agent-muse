package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class GmAdminPromptsTest {

   private static AppDatabase.GmFeedback fb(String author, String context, String title, String detail) {
      AppDatabase.GmFeedback f = new AppDatabase.GmFeedback();
      f.author = author;
      f.context = context;
      f.title = title;
      f.detail = detail;
      return f;
   }

   @Test
   public void failureTakeoverDescribesRateLimit() {
      String s = GmAdminPrompts.failureTakeover("架构师", 3, 4, true, 90, "429 too many");
      assertTrue(s.contains("专家「架构师」在第 3 轮连续 4 次请求失败"));
      assertTrue(s.contains("上游限流"));
      assertTrue(s.contains("1分30秒"));
      assertTrue(s.contains("429 too many"));
      assertTrue(s.contains("read_anomalies"));
      assertTrue(s.contains("retry_failed_role"));
   }

   @Test
   public void failureTakeoverHandlesPlainFailureAndNullError() {
      String s = GmAdminPrompts.failureTakeover("成员", 1, 3, false, 0, null);
      assertTrue(s.contains("不是限流，是普通失败"));
      assertTrue(s.contains("最后一次的错误信息：—"));
      assertFalse(s.contains("限流，最后一次冷却"));
   }

   @Test
   public void orderReviewListsEachSuggestion() {
      List<AppDatabase.GmFeedback> list = Arrays.asList(
              fb("架构师", "第 2 轮", "把架构师排前面", "先定结构再谈创意"),
              fb(null, "", null, null));
      String s = GmAdminPrompts.orderReview(2, list);
      assertTrue(s.contains("第 2 轮结束"));
      assertTrue(s.contains("· 架构师（第 2 轮）：把架构师排前面 —— 先定结构再谈创意"));
      assertTrue(s.contains("· 成员："));
      assertTrue(s.contains("propose_order"));
   }

   @Test
   public void orderReviewWorksWithEmptyList() {
      String s = GmAdminPrompts.orderReview(5, new ArrayList<AppDatabase.GmFeedback>());
      assertTrue(s.contains("专家们的原话：\n"));
      assertFalse(s.contains("·"));
   }

   @Test
   public void repeatReviewSystemDescribesLoop() {
      String s = GmAdminPrompts.repeatReviewSystem("BASE", "架构师", 3, "重复\n片段", 5);
      assertTrue(s.startsWith("BASE\n\n【本次请你处理的突发事件】\n"));
      assertTrue(s.contains("群里的「架构师」在第 3 轮的生成里检测到**退化重复**"));
      assertTrue(s.contains("同一段内容重复了约 5 次"));
      assertTrue(s.contains("重复片段开头是「重复 片段」"));
      assertTrue(s.contains("propose_member_config"));
   }

   @Test
   public void repeatReviewHandlesNullSample() {
      String s = GmAdminPrompts.repeatReviewSystem("BASE", "成员", 1, null, 2);
      assertTrue(s.contains("重复片段开头是「—」"));
   }

   @Test
   public void repeatReviewUserNamesRole() {
      assertTrue(GmAdminPrompts.repeatReviewUser("架构师").contains("专家「架构师」连续生成循环"));
   }
}