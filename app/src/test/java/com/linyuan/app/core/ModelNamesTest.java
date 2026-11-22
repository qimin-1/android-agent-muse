package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class ModelNamesTest {

   @Test public void stripsVendorPrefix() {
      assertEquals("deepseek-v4-flash", ModelNames.shortName("deepseek/deepseek-v4-flash"));
      assertEquals("qwen-plus", ModelNames.shortName("openai/qwen-plus"));
   }

   @Test public void lowercasesAndTrims() {
      assertEquals("gpt-4o", ModelNames.shortName("  GPT-4o "));
   }

   @Test public void truncatesLongNames() {
      String longName = "averyveryverylongmodelnamethatkeepsgoing";
      assertEquals("averyveryverylongm…", ModelNames.shortName(longName));
   }

   @Test public void handlesNullAndEmpty() {
      assertEquals("", ModelNames.shortName(null));
      assertEquals("", ModelNames.shortName("   "));
      assertEquals("/", ModelNames.shortName("/"));
   }
}
