package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class ImplementationDocPromptTest {

   @Test public void timeLineEnglishRuleTitleAndSections() {
      String text = ImplementationDocPrompt.build("【当前时间】2026-10-22\n", "登录页", null);
      assertTrue(text.startsWith("【当前时间】2026-10-22\n【Output language: ENGLISH"));
      assertTrue(text.contains("# 登录页 · Delivery Plan"));
      assertTrue(text.contains("## 3. Details by Topic"));
      assertTrue(text.contains("## 9. Open Questions"));
      assertTrue(text.contains("[Full discussion transcript]"));
   }

   @Test public void nullTitleFallsBackToPlan() {
      String text = ImplementationDocPrompt.build("T\n", null, null);
      assertTrue(text.contains("# Plan · Delivery Plan"));
      assertFalse(text.contains("[A draft summary"));
   }

   @Test public void draftSpeechIsTrimmedAndIncluded() {
      String text = ImplementationDocPrompt.build("T\n", "项目", "  技术文档师草稿  ");
      assertTrue(text.contains("[A draft summary"));
      assertTrue(text.contains("技术文档师草稿\n\n"));
      assertFalse(text.contains("  技术文档师草稿  "));

      String blank = ImplementationDocPrompt.build("T\n", "项目", "   ");
      assertFalse(blank.contains("[A draft summary"));
   }
}
