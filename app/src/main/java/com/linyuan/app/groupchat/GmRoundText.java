package com.linyuan.app.groupchat;

/** 轮末与拉回席的系统消息文案。 */
final class GmRoundText {

   private GmRoundText() { }

   static String resumeSkipped(int count, int nextRound) {
      return "本轮的 " + count + " 位角色上次已发言，直接进入第 " + nextRound + " 轮。";
   }

   static String roundSummary(int round, int confirmed, int active) {
      return "第 " + round + " 轮结束 · 已确认 " + confirmed + "/" + active + "。";
   }

   static String inquirySummary(int questions, boolean urgent) {
      return "有 " + questions + " 个问题需要向你确认，已汇总成询问稿。"
              + "（你方便时回答即可；他们不会因为你还没答就停下讨论。）"
              + (urgent ? "（含紧急提问）" : "");
   }

   static String done(int active) {
      return "全员（" + active + " 位）都确认了最终方案，讨论完成。"
              + "需要文档就在底部「\ud83d\udcc4 导出」里选一种。";
   }

   static String doneByDefault(int confirmed, int active, int notConfirmedCount, String namesJoined) {
      return confirmed + "/" + active + " 位已确认，其余 "
              + notConfirmedCount + " 位（" + namesJoined
              + "）连续两轮无新意见，视为默认同意，讨论完成。";
   }

   static String allSilent(String notConfirmedJoined) {
      return "连续两轮所有角色都选择了不发言，讨论结束。"
              + (notConfirmedJoined == null ? "" : " 未确认：" + notConfirmedJoined + "。");
   }

   static String pulledBack(String puller, String target, String reason) {
      return puller + " 把「" + target + "」拉回了讨论"
              + (reason == null || reason.trim().isEmpty() ? "。" : "：" + reason.trim());
   }
}