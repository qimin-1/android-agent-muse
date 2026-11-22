package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;
import com.linyuan.app.data.AppDatabase;

import java.util.ArrayList;
import java.util.List;

/** 从一次发言里挑出需要登记的新问题，跳过重复和过短的。 */
final class GmQuestionCollector {
   private GmQuestionCollector() { }

   /** 返回要新增的问题；existing 会同步追加，避免同一轮内自我重复。 */
   static List<AppDatabase.GmInquiryItem> collect(List<AppDatabase.GmInquiryItem> existing,
                                                  List<AiClient.GmQuestion> questions,
                                                  String single, List<String> singleOptions,
                                                  boolean singleMulti, String asker) {
      List<AppDatabase.GmInquiryItem> added = new ArrayList<>();
      if (single == null || single.trim().isEmpty()) return added;
      if (questions != null && !questions.isEmpty()) {
         for (AiClient.GmQuestion gq : questions) {
            if (gq == null || gq.text == null || gq.text.trim().isEmpty()) continue;
            if (GmRoundPlan.shouldSkipQuestion(existing, gq.text)) continue;
            AppDatabase.GmInquiryItem item =
                    new AppDatabase.GmInquiryItem(asker, gq.text.trim(), gq.options, gq.multi);
            existing.add(item);
            added.add(item);
         }
      } else {
         if (!GmRoundPlan.shouldSkipQuestion(existing, single)) {
            added.add(new AppDatabase.GmInquiryItem(asker, single.trim(), singleOptions, singleMulti));
         }
      }
      return added;
   }
}