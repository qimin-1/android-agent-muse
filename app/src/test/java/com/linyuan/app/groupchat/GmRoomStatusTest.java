package com.linyuan.app.groupchat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GmRoomStatusTest {

   @Test
   public void exportDoneWinsEvenWhileRunning() {
      assertEquals(GmRoomStatus.DELIVERED, GmRoomStatus.of(true, true, 3, false));
   }

   @Test
   public void pendingQuestionsBeatRunningState() {
      assertEquals(GmRoomStatus.NEED_ANSWER, GmRoomStatus.of(false, true, 1, true));
      assertEquals(GmRoomStatus.NEED_ANSWER, GmRoomStatus.of(false, false, 2, false));
   }

   @Test
   public void idleWhenNotRunningAndNoQuestions() {
      assertEquals(GmRoomStatus.NONE, GmRoomStatus.of(false, false, 0, false));
   }

   @Test
   public void allConfirmedOnlyWhenRunning() {
      assertEquals(GmRoomStatus.ALL_SUBMITTED, GmRoomStatus.of(false, true, 0, true));
      assertEquals(GmRoomStatus.RUNNING, GmRoomStatus.of(false, true, 0, false));
   }
}