package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/**
 * 群聊收敛度与少数派名单的取数层（V3-070 从 GroupChatManager 外提）。
 *
 * <p>这里只做「读成员 + 数确认/沉默」这一件事，不碰 UI、不启动讨论。管理器保留同名
 * 包内方法做一行委托，调用点不变；单独成类后可以在 Robolectric 里用真实 SQLite
 * 直接验证「活跃/确认/尾部连续思考」的口径，不必构造整个群聊页面。
 */
final class GmConvergenceOps {

   private GmConvergenceOps() { }

   /**
    * 统计一个房间的收敛度：只算 active 成员；confirmedRound > 0 记为已确认；
    * 未确认且尾部连续思考 >= 2 条记为「沉默但可默认同意」。
    *
    * @param run 当前房间运行态；保留参数是为了让管理器调用点保持原样，本方法不读它
    */
   static Convergence compute(AppDatabase db, long roomId, RoomRun run) {
      Convergence c = new Convergence();
      for (AppDatabase.GmMember m : db.listGmMembers(roomId)) {
         if (!m.active) {
            continue;
         }
         c.active++;
         if (m.confirmedRound > 0) {
            c.confirmed++;
         } else {
            c.notConfirmed.add(m.name);
            if (db.countGmTrailingThoughts(roomId, m.id) >= 2) {
               c.notConfirmedButSilent2++;
            }
         }
      }
      return c;
   }

   /** 少数派阶段还能被拉回席的成员名（换行分隔）；不在少数派阶段时返回 null。 */
   static String pullableNames(AppDatabase db, long roomId, RoomRun run) {
      if (run == null || !run.minorityPhase) {
         return null;
      }
      List<AppDatabase.GmMember> all = GmRoundPlan.orderMembers(db.listGmMembers(roomId));
      Convergence c = compute(db, roomId, run);
      return GmRoundPlan.pullableNames(all, c.notConfirmed, run.pulledMemberIds);
   }
}