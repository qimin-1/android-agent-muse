package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** Behavior tests for batch-proposal confirmation and result texts. */
public class GmProposalNoticesTest {

    @org.junit.Test
    public void applyAllLabelIsExact() {
        org.junit.Assert.assertEquals("应用全部", GmProposalNotices.applyAllLabel());
    }


    @Test
    public void confirmTitleCarriesTotal() {
        assertEquals("确认应用全部 3 项？", GmProposalNotices.confirmTitle(3));
    }

    @Test
    public void confirmBodyStatesOrderAndFailFast() {
        String body = GmProposalNotices.confirmBody();
        assertTrue(body.startsWith("将按这个顺序依次生效：先添加角色 → 再排发言顺序 → 最后改配置。"));
        assertTrue(body.contains("中途某一项失败会停下并告诉你停在哪一项，后面的不会继续。"));
    }

    @Test
    public void failedAtUsesOneBasedNumberAndReason() {
        assertEquals("第 2 项失败：模型为空（后面的没有应用）",
                GmProposalNotices.failedAt(2, "模型为空"));
    }

    @Test
    public void appliedAllCarriesTotal() {
        assertEquals("已应用全部 5 项", GmProposalNotices.appliedAll(5));
    }

    @Test
    public void addedRoleSummaries() {
        assertEquals("添加 2 位角色：甲、乙", GmProposalNotices.addedRoles(2, "甲、乙"));
        assertEquals("添加角色「分析员」", GmProposalNotices.addedRole("分析员"));
    }
}