package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import org.junit.Test;

import java.util.Random;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class GmSpeakPacingTest {

   private static AppDatabase.GmRoom room(int min, int max, boolean noInterval) {
      AppDatabase.GmRoom r = new AppDatabase.GmRoom();
      r.speakIntervalSec = min;
      r.speakIntervalMaxSec = max;
      r.noInterval = noInterval;
      return r;
   }

   /** 固定返回值的 Random，方便断言随机区间内的确定结果。 */
   private static Random fixed(final int value) {
      return new Random() {
         public int nextInt(int bound) {
            return Math.min(value, bound - 1);
         }
      };
   }

   @Test
   public void nullRoomFallsBackToThirtySeconds() {
      assertEquals(30, GmSpeakPacing.minSec(null));
      assertEquals(0, GmSpeakPacing.maxSec(null));
      assertEquals(30, GmSpeakPacing.targetSec(null, new Random(1)));
   }

   @Test
   public void noIntervalMeansZero() {
      AppDatabase.GmRoom r = room(30, 60, true);
      assertEquals(0, GmSpeakPacing.minSec(r));
      assertEquals(0, GmSpeakPacing.maxSec(r));
      assertEquals(0, GmSpeakPacing.targetSec(r, new Random(1)));
      assertEquals(0L, GmSpeakPacing.waitMs(r, 1L, 2L, new Random(1)));
   }

   @Test
   public void minIsClampedToOneAndMaxBelowMinIsIgnored() {
      AppDatabase.GmRoom r = room(0, 0, false);
      assertEquals(1, GmSpeakPacing.minSec(r));
      assertEquals(1, GmSpeakPacing.targetSec(r, new Random(1)));
      AppDatabase.GmRoom r2 = room(5, 3, false);
      assertEquals(5, GmSpeakPacing.targetSec(r2, new Random(1)));
   }

   @Test
   public void randomRangeStaysWithinMinAndMax() {
      AppDatabase.GmRoom r = room(5, 9, false);
      for (int i = 0; i < 50; i++) {
         int v = GmSpeakPacing.targetSec(r, new Random(i));
         assertTrue(v >= 5 && v <= 9);
      }
      assertEquals(7, GmSpeakPacing.targetSec(r, fixed(2)));
   }

   @Test
   public void waitCountsDownRemainingTime() {
      AppDatabase.GmRoom r = room(5, 5, false);
      assertEquals(3000L, GmSpeakPacing.waitMs(r, 1000L, 3000L, new Random(1)));
   }

   @Test
   public void noWaitWhenElapsedOrNoPreviousTurn() {
      AppDatabase.GmRoom r = room(5, 5, false);
      assertEquals(0L, GmSpeakPacing.waitMs(r, 1000L, 7000L, new Random(1)));
      assertEquals(0L, GmSpeakPacing.waitMs(r, 0L, 7000L, new Random(1)));
   }
}