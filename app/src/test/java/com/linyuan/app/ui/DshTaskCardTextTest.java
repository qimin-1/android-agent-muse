package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r584：锁定电脑任务卡片的兜底、占位与按钮文案。 */
public class DshTaskCardTextTest {

    @Test
    public void titleFallbacks() {
        assertEquals("任务信息缺失", DshTaskCardText.missingInfo());
        assertEquals("未命名任务", DshTaskCardText.untitled());
    }

    @Test
    public void statusPlaceholders() {
        assertEquals("正在交给电脑…", DshTaskCardText.handingOver());
        assertEquals("电脑正在执行…", DshTaskCardText.runningOnPc());
        assertEquals("电脑会话 ", DshTaskCardText.sessionPrefix());
    }

    @Test
    public void actions() {
        assertEquals("取消任务", DshTaskCardText.cancel());
        assertEquals("已发送取消", DshTaskCardText.cancelSent());
        assertEquals("取消失败：连接已断开或任务还没到电脑", DshTaskCardText.cancelFailed());
        assertEquals("任务详情", DshTaskCardText.detail());
        assertEquals("重发", DshTaskCardText.resend());
        assertEquals("已重新发送", DshTaskCardText.resent());
    }
}