package com.linyuan.app.groupchat;

/** 轮末「少数派续议」的状态机：该不该激活、该不该收尾。纯判定，不碰数据库与界面。 */
final class GmMinorityPhase {

   enum Step {
      /** 维持现状，继续常规轮末判定。 */
      NONE,
      /** 本轮起进入少数派续议。 */
      ACTIVATE,
      /** 续议结束，整场讨论到此为止。 */
      END
   }

   private GmMinorityPhase() { }

   /**
    * @param inPhase        当前是否已在续议阶段
    * @param round          刚结束的这一轮（从 1 开始）
    * @param splitFromRound 允许开始续议的最早轮次
    * @param minoritySize   未确认且仍在参与的角色数
    * @param converged      全员是否都已确认
    */
   static Step decide(boolean inPhase, int round, int splitFromRound,
                      int minoritySize, boolean converged) {
      if (!inPhase) {
         if (round < splitFromRound) return Step.NONE;
         return minoritySize > 0 ? Step.ACTIVATE : Step.NONE;
      }
      if (minoritySize > 0) return Step.NONE;
      return converged ? Step.END : Step.NONE;
   }
}
