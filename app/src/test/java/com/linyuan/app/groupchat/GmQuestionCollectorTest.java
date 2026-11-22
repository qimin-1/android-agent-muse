package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GmQuestionCollectorTest {

   private static AppDatabase.GmInquiryItem existing(String q) {
      return new AppDatabase.GmInquiryItem("架构师", q);
   }

   private static AiClient.GmQuestion q(String text) {
      AiClient.GmQuestion g = new AiClient.GmQuestion(text);
      g.options = Arrays.asList("A", "B");
      g.multi = true;
      return g;
   }

   @Test
   public void noQuestionMeansNothingCollected() {
      List<AppDatabase.GmInquiryItem> out = GmQuestionCollector.collect(
              new ArrayList<AppDatabase.GmInquiryItem>(), null, null, null, false, "架构师");
      assertTrue(out.isEmpty());
      out = GmQuestionCollector.collect(
              new ArrayList<AppDatabase.GmInquiryItem>(), null, "   ", null, false, "架构师");
      assertTrue(out.isEmpty());
   }

   @Test
   public void multiQuestionsAreTrimmedAndCarryOptions() {
      List<AiClient.GmQuestion> qs = Arrays.asList(q("  要不要缓存？  "), q("预算上限多少？"));
      List<AppDatabase.GmInquiryItem> out = GmQuestionCollector.collect(
              new ArrayList<AppDatabase.GmInquiryItem>(), qs, "占位", null, false, "架构师");
      assertEquals(2, out.size());
      assertEquals("要不要缓存？", out.get(0).question);
      assertEquals("架构师", out.get(0).asker);
      assertEquals(Arrays.asList("A", "B"), out.get(0).options);
      assertTrue(out.get(0).multi);
   }

   @Test
   public void duplicatesAgainstExistingAreSkipped() {
      List<AppDatabase.GmInquiryItem> existing = new ArrayList<>();
      existing.add(existing("要不要缓存？"));
      List<AppDatabase.GmInquiryItem> out = GmQuestionCollector.collect(
              existing, Arrays.asList(q("要不要缓存"), q("预算上限多少？")),
              "占位", null, false, "架构师");
      assertEquals(1, out.size());
      assertEquals("预算上限多少？", out.get(0).question);
   }

   @Test
   public void duplicatesWithinSameResponseAreSkipped() {
      List<AppDatabase.GmInquiryItem> out = GmQuestionCollector.collect(
              new ArrayList<AppDatabase.GmInquiryItem>(),
              Arrays.asList(q("要不要缓存？"), q("要不要缓存？")),
              "占位", null, false, "架构师");
      assertEquals(1, out.size());
   }

   @Test
   public void singleQuestionFallsBackWhenNoList() {
      List<String> opts = Arrays.asList("是", "否");
      List<AppDatabase.GmInquiryItem> out = GmQuestionCollector.collect(
              new ArrayList<AppDatabase.GmInquiryItem>(), null,
              "  预算大概多少？ ", opts, false, "成本核算师");
      assertEquals(1, out.size());
      assertEquals("预算大概多少？", out.get(0).question);
      assertEquals(opts, out.get(0).options);
      assertEquals("成本核算师", out.get(0).asker);
   }

   @Test
   public void tooShortSingleQuestionIsDropped() {
      List<AppDatabase.GmInquiryItem> out = GmQuestionCollector.collect(
              new ArrayList<AppDatabase.GmInquiryItem>(), null, "用啥", null, false, "架构师");
      assertTrue(out.isEmpty());
   }
}