package com.linyuan.app.dsh;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class DshToolHandlerTest {

   @Test
   public void truncateKeepsShortText() {
      assertEquals("abc", DshToolHandler.truncate("abc", 10));
      assertEquals("", DshToolHandler.truncate(null, 10));
   }

   @Test
   public void truncateCutsLongText() {
      String s = DshToolHandler.truncate("0123456789", 4);
      assertTrue(s.startsWith("0123"));
      assertTrue(s.endsWith("…（已截断）"));
   }
}