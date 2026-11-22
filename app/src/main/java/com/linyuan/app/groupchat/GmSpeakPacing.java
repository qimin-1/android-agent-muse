package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.Random;

/** 两位成员发言之间的间隔：按房间配置取随机秒数，再减去上一轮结束到现在的时间。 */
final class GmSpeakPacing {
   private GmSpeakPacing() { }

   static int minSec(AppDatabase.GmRoom room) {
      if (room != null && room.noInterval) return 0;
      return room == null ? 30 : Math.max(1, room.speakIntervalSec);
   }

   static int maxSec(AppDatabase.GmRoom room) {
      if (room == null || room.noInterval) return 0;
      return room.speakIntervalMaxSec;
   }

   static int targetSec(AppDatabase.GmRoom room, Random rnd) {
      int min = minSec(room);
      int max = maxSec(room);
      return max > min ? min + rnd.nextInt(max - min + 1) : min;
   }

   /** 还需要等多久；0 表示立刻可以发言。 */
   static long waitMs(AppDatabase.GmRoom room, long lastTurnEndAt, long now, Random rnd) {
      if (lastTurnEndAt <= 0L) return 0L;
      long needMs = (long) targetSec(room, rnd) * 1000L;
      long since = now - lastTurnEndAt;
      return since < needMs ? needMs - since : 0L;
   }
}