package com.linyuan.app.groupchat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class GmPhantomClaimTest {

   @Test
   public void ignoresAnswersWithoutDoneWords() {
      assertNull(GmPhantomClaim.detect("我看看", null, false, false, false));
      assertNull(GmPhantomClaim.detect(null, null, false, false, false));
      assertNull(GmPhantomClaim.detect("", null, false, false, false));
   }

   @Test
   public void ignoresWhenProposalToolWasCalled() {
      assertNull(GmPhantomClaim.detect("已提交提案", "🔧 propose_member_config()", false, false, false));
   }

   @Test
   public void ignoresWhenMatchingPendingProposalExists() {
      assertNull(GmPhantomClaim.detect("已排好发言顺序", null, true, true, false));
      assertNull(GmPhantomClaim.detect("已切换服务商", null, true, false, true));
   }

   @Test
   public void detectsProposalClaimWithoutPending() {
      assertEquals("提案", GmPhantomClaim.detect("我已经提交提案了", null, false, false, false));
   }

   @Test
   public void detectsOrderClaimWithoutOrderProposal() {
      assertEquals("发言顺序", GmPhantomClaim.detect("发言顺序已调整", null, true, false, false));
   }

   @Test
   public void detectsConfigClaimWithoutConfigProposal() {
      assertEquals("服务商/配置", GmPhantomClaim.detect("服务商已切换", null, false, false, false));
   }

   @Test
   public void orderClaimIsSilentWhenOrderProposalExists() {
      assertNull(GmPhantomClaim.detect("发言顺序已调整", null, true, true, false));
   }

    @Test
    public void repairPromptKeepsAccusationAndNoRepeat() {
        String prompt = GmPhantomClaim.repairPrompt("发言顺序");
        assertTrue(prompt.startsWith("【系统核对】你刚才的回答里说已经完成了「发言顺序」"));
        assertTrue(prompt.contains("查不到对应记录"));
        assertTrue(prompt.contains("请立刻调用相应工具把它提交"));
        assertTrue(prompt.endsWith("就直接说明清楚，不要重复提交。"));
    }

}
