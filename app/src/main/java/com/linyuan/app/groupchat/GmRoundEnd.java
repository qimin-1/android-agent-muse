package com.linyuan.app.groupchat;

/** 每轮结束后的去向判定：整轮跳过、全员确认、默认同意、全员沉默、继续。纯规则。 */
final class GmRoundEnd {

   enum Kind {
      /** 本轮发言的人上次都发过言，直接进下一轮。 */
      RESUME_ONLY_SKIPPED,
      /** 全员都确认了。 */
      DONE,
      /** 确认过半且其余连续两轮无新意见，视为默认同意。 */
      DONE_BY_DEFAULT,
      /** 连续两轮所有角色都没发言。 */
      ALL_SILENT,
      /** 正常结束本轮，进入下一轮。 */
      CONTINUE
   }

   private GmRoundEnd() { }

   static boolean onlyResumeSkipped(boolean anySpoke, int resumeSkipped, boolean brokeForQuestion) {
      return !anySpoke && resumeSkipped > 0 && !brokeForQuestion;
   }

   /** allSilentRoundsAfter 是本轮计数更新后的值（有发言时已归零）。 */
   static Kind decide(Convergence conv, boolean anySpoke, int allSilentRoundsAfter) {
      if (conv.done()) return Kind.DONE;
      if (conv.doneByDefault()) return Kind.DONE_BY_DEFAULT;
      if (!anySpoke && allSilentRoundsAfter >= 2) return Kind.ALL_SILENT;
      return Kind.CONTINUE;
   }
}