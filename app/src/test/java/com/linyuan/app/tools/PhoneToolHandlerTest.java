package com.linyuan.app.tools;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class PhoneToolHandlerTest {

   @Test
   public void clampPercentBounds() {
      assertEquals(0, PhoneToolHandler.clampPercent(-10));
      assertEquals(100, PhoneToolHandler.clampPercent(150));
      assertEquals(42, PhoneToolHandler.clampPercent(42));
   }

   @Test
   public void volumeIndexRoundsToNearestStep() {
      assertEquals(8, PhoneToolHandler.volumeIndex(15, 50));
      assertEquals(0, PhoneToolHandler.volumeIndex(15, 0));
      assertEquals(15, PhoneToolHandler.volumeIndex(15, 100));
      assertEquals(2, PhoneToolHandler.volumeIndex(15, 15));
   }

   @Test
   public void volumeIndexHandlesZeroMax() {
      assertEquals(0, PhoneToolHandler.volumeIndex(0, 80));
      assertEquals(0, PhoneToolHandler.volumeIndex(-3, 80));
   }

   @Test
   public void handlesOnlyKnownPhonesTools() {
      assertTrue(PhoneToolHandler.handles("set_volume"));
      assertTrue(PhoneToolHandler.handles("list_apps"));
      assertTrue(PhoneToolHandler.handles("add_calendar_event"));
      assertFalse(PhoneToolHandler.handles("open_maps_app"));
      assertFalse(PhoneToolHandler.handles("browser_open"));
      assertFalse(PhoneToolHandler.handles(null));
   }
}