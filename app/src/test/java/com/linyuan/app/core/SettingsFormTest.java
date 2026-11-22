package com.linyuan.app.core;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class SettingsFormTest {

   @Test public void textOrKeepsFallbackOnlyWhenBlank() {
      assertEquals("旧值", SettingsForm.textOr(null, "旧值"));
      assertEquals("旧值", SettingsForm.textOr("   ", "旧值"));
      assertEquals("新值", SettingsForm.textOr("  新值 ", "旧值"));
   }

   @Test public void baseUrlFallsBackToProviderDefault() {
      assertEquals("https://api.example.com/v1", SettingsForm.baseUrlOr("", "https://api.example.com/v1"));
      assertEquals("https://api.example.com/v1", SettingsForm.baseUrlOr(null, "https://api.example.com/v1"));
      assertEquals("https://mine/v1", SettingsForm.baseUrlOr(" https://mine/v1 ", "https://api.example.com/v1"));
   }

   @Test public void languageFallsBackToOldValueThenZhCn() {
      assertEquals("en-US", SettingsForm.languageOr("", "en-US"));
      assertEquals("en-US", SettingsForm.languageOr("  ", "en-US"));
      assertEquals("zh-CN", SettingsForm.languageOr("", ""));
      assertEquals("zh-CN", SettingsForm.languageOr(null, null));
      assertEquals("ja-JP", SettingsForm.languageOr(" ja-JP ", "en-US"));
   }

   @Test public void rateFallsBackToOne() {
      assertEquals("1.0", SettingsForm.rateOr(""));
      assertEquals("1.0", SettingsForm.rateOr("  "));
      assertEquals("1.3", SettingsForm.rateOr(" 1.3 "));
   }

   @Test public void searchMinGapClampsToZeroAnd120() {
      assertEquals(5, SettingsForm.searchMinGapSec("5", 9));
      assertEquals(9, SettingsForm.searchMinGapSec("abc", 9));
      assertEquals(9, SettingsForm.searchMinGapSec("", 9));
      assertEquals(0, SettingsForm.searchMinGapSec("0", 9));
      assertEquals(0, SettingsForm.searchMinGapSec("-3", 9));
      assertEquals(120, SettingsForm.searchMinGapSec("999", 9));
   }

   @Test public void searchPerMinuteClampsToZeroAnd60() {
      assertEquals(12, SettingsForm.searchPerMinute("12", 3));
      assertEquals(3, SettingsForm.searchPerMinute("x", 3));
      assertEquals(0, SettingsForm.searchPerMinute("0", 3));
      assertEquals(0, SettingsForm.searchPerMinute("-1", 3));
      assertEquals(60, SettingsForm.searchPerMinute("120", 3));
   }

   @Test public void poolCooldownKeepsZeroButNotNegative() {
      assertEquals(1, SettingsForm.poolCooldownSec("abc"));
      assertEquals(1, SettingsForm.poolCooldownSec(""));
      assertEquals(1, SettingsForm.poolCooldownSec("-5"));
      assertEquals(0, SettingsForm.poolCooldownSec("0"));
      assertEquals(30, SettingsForm.poolCooldownSec(" 30 "));
   }

   @Test public void visionBaseUrlFallsBackToBuiltin() {
      assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1", SettingsForm.visionBaseUrlOr(""));
      assertEquals("https://dashscope.aliyuncs.com/compatible-mode/v1", SettingsForm.visionBaseUrlOr(null));
      assertEquals("https://vision/v1", SettingsForm.visionBaseUrlOr(" https://vision/v1 "));
   }

   @Test public void thinkingOffForcesOffLevel() {
      SettingsForm.ThinkingChoice c = SettingsForm.thinkingLevel(false, 3, 0, 2, 3);
      assertEquals(0, c.level);
      assertFalse(c.deep);
   }

   @Test public void thinkingOnKeepsStoredLevel() {
      SettingsForm.ThinkingChoice c = SettingsForm.thinkingLevel(true, 3, 0, 2, 3);
      assertEquals(3, c.level);
      assertTrue(c.deep);
   }

   @Test public void thinkingOnWithStoredOffFallsBackToMedium() {
      SettingsForm.ThinkingChoice c = SettingsForm.thinkingLevel(true, 0, 0, 2, 3);
      assertEquals(2, c.level);
      assertFalse(c.deep);
   }
}
