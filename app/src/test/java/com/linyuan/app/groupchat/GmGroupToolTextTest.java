package com.linyuan.app.groupchat;

import com.linyuan.app.ai.AiClient;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class GmGroupToolTextTest {

   @Test
   public void simpleErrorsCopy() {
      assertEquals("工具未配置", GmGroupToolText.toolNotConfigured());
      assertEquals("管理员不参与讨论，无需做收敛确认", GmGroupToolText.adminNoConvergence());
      assertEquals("当前没有正在发言的角色，无法确认收敛", GmGroupToolText.noSpeakerForConvergence());
      assertEquals("demand_id 必填（用 search_user_archive 拿到的 demand_id）",
              GmGroupToolText.demandIdRequired());
      assertEquals("content 不能为空（要存下来的压缩结论）", GmGroupToolText.contentRequired());
      assertEquals("当前没有正在发言的角色，无法写入压缩结论", GmGroupToolText.noSpeakerForMemory());
      assertEquals("pool_id 必填（从 search_material_pool 得到）", GmGroupToolText.poolIdRequired());
   }

   @Test
   public void convergenceConfirmedCopy() {
      assertEquals("已记录你的最终确认（跨轮有效，之后不必每轮重复）。",
              GmGroupToolText.convergenceConfirmed());
   }

   @Test
   public void noMatchedPairsKeepsKeyword() {
      assertEquals("这个需求下没有匹配的问答。换个关键词，或用 search_user_archive 换一个需求。",
              GmGroupToolText.noMatchedPairs(""));
      assertEquals("这个需求下没有匹配的问答（关键词：报价）。换个关键词，或用 search_user_archive 换一个需求。",
              GmGroupToolText.noMatchedPairs("报价"));
   }

   @Test
   public void pooledTagUsesSeq() {
      assertEquals("#12 的资料", GmGroupToolText.pooledTag(12));
   }

   @Test
   public void overBudgetCopy() {
      int cap = AiClient.TOOLS_DETAIL_TOKEN_CAP;
      assertEquals("你压缩出的结论 " + (cap + 50) + " token，超过资料额度 " + cap
                      + " token（超出 50），没有写入。"
                      + "资料额度是原文和结论合起来的那一份；"
                      + "你可以改小后重新调用；原始资料仍在共享资料池里，"
                      + "需要细节时用 search_material_pool / fetch_material_pool 取回。",
              GmGroupToolText.overBudget(cap + 50));
   }

   @Test
   public void memorySavedDropRawCopy() {
      int cap = AiClient.TOOLS_DETAIL_TOKEN_CAP;
      assertEquals("已存下你的压缩结论（120 字 ≈ 90 token；资料额度共 " + cap + "，"
                      + "原文和结论合起来算）。"
                      + "它和你抓回的原文一样，会随你之后每轮发言注入上下文，"
                      + "所以被压掉的原文不会让你丢失这些结论。"
                      + "已把 3 份原始资料移出你的上下文并放进**共享资料池**"
                      + "（你自己或别人以后都能用 search_material_pool 搜到、"
                      + "fetch_material_pool 按需取回）。",
              GmGroupToolText.memorySaved(120, 90, true, 3));
   }

   @Test
   public void memorySavedKeepRawCopy() {
      int cap = AiClient.TOOLS_DETAIL_TOKEN_CAP;
      assertEquals("已存下你的压缩结论（120 字 ≈ 90 token；资料额度共 " + cap + "，"
                      + "原文和结论合起来算）。"
                      + "它和你抓回的原文一样，会随你之后每轮发言注入上下文，"
                      + "所以被压掉的原文不会让你丢失这些结论。"
                      + "原始资料目前仍留在你的上下文里；"
                      + "想让它们不再占位，下次调用时传 drop_raw_materials=true。",
              GmGroupToolText.memorySaved(120, 90, false, 0));
   }

   @Test
   public void poolErrorsCopy() {
      assertEquals("池子里没有 pool_id=7 的资料（它可能是别的群的编号，只有本群池子里的资料能取）",
              GmGroupToolText.poolNotFound(7));
      assertEquals("pool_id=7 已在末尾（该资料共 300 字，offset=300 超出）",
              GmGroupToolText.poolEnd(7, 300, 300));
      assertEquals("资料入池失败: timeout", GmGroupToolText.poolFailed("timeout"));
   }
}