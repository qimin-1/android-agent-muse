package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;

/** 群聊成员工具的固定文案（r531 收口）：提问板/收敛确认/需求档案/资料池/资料压缩。 */
final class GmGroupToolText {
   private GmGroupToolText() { }

   static String toolNotConfigured() {
      return "工具未配置";
   }

   static String adminNoConvergence() {
      return "管理员不参与讨论，无需做收敛确认";
   }

   static String noSpeakerForConvergence() {
      return "当前没有正在发言的角色，无法确认收敛";
   }

   static String convergenceConfirmed() {
      return "已记录你的最终确认（跨轮有效，之后不必每轮重复）。";
   }

   static String demandIdRequired() {
      return "demand_id 必填（用 search_user_archive 拿到的 demand_id）";
   }

   static String noMatchedPairs(String kw) {
      return "这个需求下没有匹配的问答"
              + (kw.isEmpty() ? "" : "（关键词：" + kw + "）")
              + "。换个关键词，或用 search_user_archive 换一个需求。";
   }

   static String contentRequired() {
      return "content 不能为空（要存下来的压缩结论）";
   }

   static String noSpeakerForMemory() {
      return "当前没有正在发言的角色，无法写入压缩结论";
   }

   static String pooledTag(long seq) {
      return "#" + seq + " 的资料";
   }

   static String overBudget(int tok) {
      return "你压缩出的结论 " + tok + " token，超过资料额度 "
              + AiClient.TOOLS_DETAIL_TOKEN_CAP + " token（超出 "
              + (tok - AiClient.TOOLS_DETAIL_TOKEN_CAP) + "），没有写入。"
              + "资料额度是原文和结论合起来的那一份；"
              + "你可以改小后重新调用；原始资料仍在共享资料池里，"
              + "需要细节时用 search_material_pool / fetch_material_pool 取回。";
   }

   static String memorySaved(int chars, int tok, boolean dropRaw, int pooled) {
      return "已存下你的压缩结论（" + chars + " 字 ≈ " + tok
              + " token；资料额度共 " + AiClient.TOOLS_DETAIL_TOKEN_CAP + "，"
              + "原文和结论合起来算）。"
              + "它和你抓回的原文一样，会随你之后每轮发言注入上下文，"
              + "所以被压掉的原文不会让你丢失这些结论。"
              + (dropRaw
                 ? ("已把 " + pooled + " 份原始资料移出你的上下文并放进**共享资料池**"
                    + "（你自己或别人以后都能用 search_material_pool 搜到、"
                    + "fetch_material_pool 按需取回）。")
                 : "原始资料目前仍留在你的上下文里；"
                   + "想让它们不再占位，下次调用时传 drop_raw_materials=true。");
   }

   static String poolIdRequired() {
      return "pool_id 必填（从 search_material_pool 得到）";
   }

   static String poolNotFound(long pid) {
      return "池子里没有 pool_id=" + pid + " 的资料（它可能是别的群的编号，"
              + "只有本群池子里的资料能取）";
   }

   static String poolEnd(long pid, long total, int offset) {
      return "pool_id=" + pid + " 已在末尾（该资料共 "
              + total + " 字，offset=" + offset + " 超出）";
   }

   static String poolFailed(String reason) {
      return "资料入池失败: " + reason;
   }
}