package com.linyuan.app.groupchat;

/** 群聊壳层的固定文案：按钮、标题、管理员徽标与询问稿通知。 */
final class GmShellText {

   private GmShellText() { }

   static String adminBadge(int unread) {
      return unread > 0 ? "🧑‍✈️ 管理员 " + unread : "🧑‍✈️ 管理员";
   }

   static String startStop(boolean started) {
      return started ? "\u23f9 停止" : "\u25b6 讨论";
   }

   static String waitingTitle(String name, long waitMs) {
      return "群聊（" + name + " " + waitMs / 1000L + " 秒后发言）";
   }

   /** 原实现末尾没有右括号，这里原样保留。 */
   static String speakingTitle(String name, boolean retrying) {
      return "群聊（" + name + (retrying ? " 重试中…" : " 思考中…");
   }

   static String roomTitle(String title) {
      return title == null ? "群聊" : title;
   }

   static String memberName(String name) {
      return name == null ? "成员" : name;
   }

   static String systemRole() {
      return "系统";
   }

   static String selfRole() {
      return "我";
   }

   static String settingsTitle() {
      return "群聊设置";
   }

   static String[] hubTabs() {
      return new String[]{"\ud83d\udc65 成员", "\ud83d\udcc4 方案",
              "\ud83d\udcca 用量", "\u2699 参数"};
   }

   static String expertFallback() {
      return "某个专家";
   }

   static String poolBudgetReason() {
      return "预算超限移出";
   }

   /** 历史探针：角色名含该标记时放宽工具轮次上限（仅用于内部压测角色）。 */
   static String roleProbeMarker() {
      return "阈值";
   }

   static String cancelLabel() {
      return com.linyuan.app.core.CommonLabels.cancel();
   }

   static String deleteLabel() {
      return com.linyuan.app.core.CommonLabels.delete();
   }

   static String closeLabel() {
      return com.linyuan.app.core.CommonLabels.close();
   }

   static String doneLabel() {
      return com.linyuan.app.core.CommonLabels.done();
   }

   static String saveLabel() {
      return com.linyuan.app.core.CommonLabels.save();
   }

   static String editLabel() {
      return com.linyuan.app.core.CommonLabels.edit();
   }

   static String editMessageTitle() {
      return "编辑消息";
   }

   static String inquiryBody(int count) {
      return "有 " + count + " 个问题需要你确认，点开填写后继续讨论";
   }
}