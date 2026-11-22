package com.linyuan.app.groupchat;

/** 群房间的展示状态判定：已交付 / 待回答 / 全员确认 / 讨论中 / 空闲。纯计算。 */
final class GmRoomStatus {

   static final int NONE = 0;
   static final int RUNNING = 1;
   static final int ALL_SUBMITTED = 2;
   static final int NEED_ANSWER = 3;
   static final int DELIVERED = 4;

   private GmRoomStatus() { }

   /**
    * 优先级：已导出 > 有未答提问 > 未在跑（空闲）> 全员确认 > 讨论中。
    * 已导出的房间即使仍在跑也显示为已交付。
    */
   static int of(boolean exportDone, boolean running, int pendingQuestions, boolean allConfirmed) {
      if (exportDone) return DELIVERED;
      if (pendingQuestions > 0) return NEED_ANSWER;
      if (!running) return NONE;
      if (allConfirmed) return ALL_SUBMITTED;
      return RUNNING;
   }
}