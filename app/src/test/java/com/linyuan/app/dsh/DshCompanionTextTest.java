package com.linyuan.app.dsh;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r589：锁定电脑连接服务的标题与三条提示。 */
public class DshCompanionTextTest {

    @Test
    public void serviceStart() {
        assertEquals("lin渊 · 电脑连接", DshCompanionText.channelTitle());
        assertEquals("准备连接…", DshCompanionText.preparing());
        assertEquals("startForeground 失败: boom", DshCompanionText.foregroundFailed("boom"));
    }

    @Test
    public void actionFailures() {
        assertEquals("审批没发出去：电脑连接已断开", DshCompanionText.approvalNotSent());
        assertEquals("取消失败：任务还没到电脑端或连接已断开", DshCompanionText.cancelFailed());
    }

    @Test
    public void stateTitlesAllSharePrefix() {
        String[] titles = {
                DshCompanionText.titleConnected(), DshCompanionText.titleConnecting(),
                DshCompanionText.titleReconnecting(), DshCompanionText.titleRevoked(),
                DshCompanionText.titleNoPair(), DshCompanionText.titleClosed(),
                DshCompanionText.titleDefault(),
        };
        for (String t : titles) {
            assertEquals(true, t.startsWith("lin渊 · "));
        }
        assertEquals("lin渊 · 电脑已连接", titles[0]);
        assertEquals("lin渊 · 电脑连接", titles[6]);
    }
}