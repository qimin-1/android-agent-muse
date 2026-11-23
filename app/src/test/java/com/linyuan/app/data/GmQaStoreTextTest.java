package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r568：锁定用户信息库的 DAO 失败日志、需求前缀与补档回执。 */
public class GmQaStoreTextTest {

    @Test
    public void failedKeepsMethodNameAndSpacing() {
        assertEquals("listGmInquiries 失败: boom",
                GmQaStoreText.failed("listGmInquiries", "boom"));
        assertEquals("markGmCitationsRead 失败: boom",
                GmQaStoreText.failed("markGmCitationsRead", "boom"));
    }

    @Test
    public void backfillHasNoSpaceBeforeFailure() {
        assertEquals("补档用户信息库失败: boom", GmQaStoreText.backfillFailed("boom"));
    }

    @Test
    public void requirementPrefixes() {
        assertEquals("需求：", GmQaStoreText.requirementPrefixFull());
        assertEquals("需求:", GmQaStoreText.requirementPrefixAscii());
    }

    @Test
    public void backfillAdded() {
        assertEquals("补档用户信息库：新增 3 组历史问答", GmQaStoreText.backfillAdded(3));
    }

    @Test
    public void prefixesAreDistinct() {
        assertEquals(false,
                GmQaStoreText.requirementPrefixFull().equals(GmQaStoreText.requirementPrefixAscii()));
    }
}