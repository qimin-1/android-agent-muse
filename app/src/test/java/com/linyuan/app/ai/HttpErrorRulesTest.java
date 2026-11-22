package com.linyuan.app.ai;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class HttpErrorRulesTest {

   @Test public void parsesChineseCooldown() {
      assertEquals(30, HttpErrorRules.parseCooldownSeconds("请求过快，请 30 秒后再试"));
      assertEquals(1, HttpErrorRules.parseCooldownSeconds("大约 1 秒"));
      assertEquals(3600, HttpErrorRules.parseCooldownSeconds("99999 秒"));
   }

   @Test public void parsesRetryAfterAndChineseHeader() {
      assertEquals(120, HttpErrorRules.parseCooldownSeconds("{\"retry_after\": 120}"));
      assertEquals(15, HttpErrorRules.parseCooldownSeconds("retry-after: 15"));
      assertEquals(60, HttpErrorRules.parseCooldownSeconds("冷却时间：60"));
   }

   @Test public void ignoresZeroAndMissingHints() {
      assertEquals(0, HttpErrorRules.parseCooldownSeconds("0 秒"));
      assertEquals(0, HttpErrorRules.parseCooldownSeconds("no hint here"));
      assertEquals(0, HttpErrorRules.parseCooldownSeconds(""));
      assertEquals(0, HttpErrorRules.parseCooldownSeconds(null));
   }

   @Test public void rateLimitByStatusAndWords() {
      assertTrue(HttpErrorRules.isRateLimited(429, ""));
      assertTrue(HttpErrorRules.isRateLimited(503, "system overloaded"));
      assertTrue(HttpErrorRules.isRateLimited(503, "at capacity"));
      assertTrue(HttpErrorRules.isRateLimited(500, "busy"));
      assertTrue(HttpErrorRules.isRateLimited(502, "Too Many Requests"));
      assertFalse(HttpErrorRules.isRateLimited(503, "boom"));
      assertFalse(HttpErrorRules.isRateLimited(400, "rate limit"));
      assertFalse(HttpErrorRules.isRateLimited(200, "rate"));
   }

   @Test public void toolsRejectionNeedsToolMention() {
      assertTrue(HttpErrorRules.isToolsRejection(400, "tools are not supported"));
      assertTrue(HttpErrorRules.isToolsRejection(422, "unknown field functions"));
      assertTrue(HttpErrorRules.isToolsRejection(400, "tool 参数不支持"));
      assertFalse(HttpErrorRules.isToolsRejection(400, "bad request"));
      assertFalse(HttpErrorRules.isToolsRejection(500, "tool failed"));
      assertFalse(HttpErrorRules.isToolsRejection(500, "工具调用超时"));
   }
}
