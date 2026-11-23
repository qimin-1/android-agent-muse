package com.linyuan.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r603：锁定悬浮球保活服务的通知与渠道文案。 */
public class FloatBallServiceTextTest {

    @Test
    public void notificationTexts() {
        assertEquals("lin渊正在后台运行", FloatBallServiceText.runningTitle());
        assertEquals("通话中退出软件也能继续听和说；点这条通知可回到 App",
                FloatBallServiceText.runningText());
    }

    @Test
    public void channelTexts() {
        assertEquals("后台运行", FloatBallServiceText.channelName());
        assertEquals("后台保持运行（通话不中断）", FloatBallServiceText.channelDescription());
    }
}