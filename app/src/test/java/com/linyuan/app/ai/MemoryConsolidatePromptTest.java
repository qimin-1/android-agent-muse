package com.linyuan.app.ai;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class MemoryConsolidatePromptTest {

   @Test public void emptyMemoryUsesPlaceholder() {
      String text = MemoryConsolidatePrompt.build(null, "conversation-dump");
      assertTrue(text.contains("(empty at the moment)"));
      assertTrue(text.contains("【The new conversation to be filed】\nconversation-dump"));

      String blank = MemoryConsolidatePrompt.build(Collections.<String>emptyList(), "");
      assertTrue(blank.contains("(empty at the moment)"));
   }

   @Test public void existingLinesKeepOrder() {
      String text = MemoryConsolidatePrompt.build(
              Arrays.asList("1|称呼|阿明", "2|偏好|简洁"), "conv");
      assertTrue(text.indexOf("1|称呼|阿明") < text.indexOf("2|偏好|简洁"));
      assertFalse(text.contains("(empty at the moment)"));
      assertTrue(text.contains("1|称呼|阿明\n"));
   }

   @Test public void listsBothDimensionFamiliesAndJsonSchema() {
      String text = MemoryConsolidatePrompt.build(Collections.<String>emptyList(), "conv");
      assertTrue(text.contains("About the user (13 kinds)"));
      assertTrue(text.contains("About **yourself** (10 kinds"));
      assertTrue(text.contains("称呼"));
      assertTrue(text.contains("成长"));
      assertTrue(text.contains("\"ops\""));
      assertTrue(text.contains("\"entities\""));
      assertTrue(text.contains("Never delete a memory"));
   }
}
