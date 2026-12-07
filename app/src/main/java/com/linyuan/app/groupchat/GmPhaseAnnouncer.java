package com.linyuan.app.groupchat;

import com.linyuan.app.data.AppDatabase;

import java.util.List;

/**
 * 群聊阶段提示的落库（V3-073 从 GroupChatManager 外提）。
 *
 * <p>职责：按当前收敛度与预算算阶段，若该阶段还没播报过，就写一条 system 消息。
 * 管理器只提供两个回调：本轮 token 估算与房间运行态。这样本类不依赖 Activity/UI，
 * 可以在 Robolectric 里用真实 SQLite 验证「只播一次 / 已有标记不重播 / 0 阶段不播」。
 */
final class GmPhaseAnnouncer {

   interface TokenEstimator {
      int estimate(long roomId);
   }

   interface RunLookup {
      RoomRun runOf(long roomId);
   }

   private GmPhaseAnnouncer() { }

   static void announceIfNeeded(AppDatabase db, long roomId,
                                TokenEstimator tokens, RunLookup runs) {
      AppDatabase.GmRoom room = db.getGmRoom(roomId);
      int budget = room == null || room.contextLimit <= 0 ? 1000000 : room.contextLimit;
      int usedPct = (int) Math.min(100L, tokens.estimate(roomId) * 100L / Math.max(1, budget));
      RoomRun run = runs.runOf(roomId);
      Convergence conv = GmConvergenceOps.compute(db, roomId, run);
      int wantPhase = conv.phase(usedPct);
      if (wantPhase == 0) {
         return;
      }

      if (run.announcedPhases.contains(wantPhase)) {
         return;
      }

      int memberPhaseNow = GmPhaseNotice.memberPhaseFor(wantPhase);
      List<AppDatabase.GmMember> members = db.listGmMembers(roomId);
      List<String> pending = GmPhaseNotice.pendingNames(members, memberPhaseNow);

      String stageName = Convergence.phaseName(wantPhase);
      String marker = GmPhaseNotice.marker(stageName);

      try {
         for (AppDatabase.GmMessage gm : db.listGmMessages(roomId, 400)) {
            if ("system".equals(gm.kind) && gm.content != null && gm.content.contains(marker)) {
               run.announcedPhases.add(wantPhase);
               return;
            }
         }
      } catch (Exception ignored) {
         // 读不到旧消息就按未播报处理，下面照常插一条
      }
      run.announcedPhases.add(wantPhase);

      db.insertGmMessage(roomId, 0L, GmShellText.systemRole(), GmIcons.pin(),
              GmPhaseNotice.text(stageName, conv.confirmed, conv.active, pending),
              false, "system", 0);
   }
}