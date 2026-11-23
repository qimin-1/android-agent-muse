package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定群成员确认轮次回写的失败日志。 */
public class GmMemberStoreTextTest {

    @Test
    public void confirmRoundFailureCarriesCause() {
        assertEquals("setGmMemberConfirmedRound 失败: boom",
                GmMemberStoreText.confirmRoundFailed("boom"));
    }
}