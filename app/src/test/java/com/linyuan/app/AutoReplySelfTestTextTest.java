package com.linyuan.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r595：锁定自动回复自检的横幅、权限行、锁名与跳过/失败文案。 */
public class AutoReplySelfTestTextTest {

    @Test
    public void debugOnlyAndBanner() {
        assertEquals("自动回复自检只在 debug 构建可用，已忽略", AutoReplySelfTestText.debugOnlyIgnored());
        assertEquals("===== 自动回复链路自检（绕过时段/主对话/总开关）=====", AutoReplySelfTestText.banner());
    }

    @Test
    public void permissionLineCarriesBothStates() {
        assertEquals("无障碍=true  通知使用权=false", AutoReplySelfTestText.permissionLine(true, false));
        assertTrue(AutoReplySelfTestText.permissionLine(false, true).contains("通知使用权=true"));
    }

    @Test
    public void busySkipAndServiceStarted() {
        assertEquals("自检", AutoReplySelfTestText.lockName());
        assertEquals("已有 AI 在跑（或锁被占），本次自检跳过 —— 不复用不抢占",
                AutoReplySelfTestText.skippedBusy());
        assertEquals("已启动 AutoReplyService，接着看 VC_AUTOREPLY / VC_AGENT 日志",
                AutoReplySelfTestText.serviceStarted());
    }

    @Test
    public void failureTexts() {
        assertEquals("自检启动失败：boom", AutoReplySelfTestText.startFailed() + "boom");
        assertEquals("启动失败: boom", AutoReplySelfTestText.launchFailed() + "boom");
    }
}