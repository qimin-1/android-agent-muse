package com.linyuan.app.groupchat;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class AutoReplyFlowTextTest {

    @Test
    public void permissionHintsCopy() {
        assertEquals("还缺两个授权，缺一个都不行：\n\n"
                        + "① 通知使用权 —— 这是「门铃」，没有它我收不到微信来消息的信号。\n"
                        + "② 无障碍服务 —— 这是「我的手和眼睛」，没有它我进不去微信、点不了、打不了字。\n\n"
                        + "点确定后我会依次带你过去打开。",
                AutoReplyFlowText.missingBothPermissions());
        assertEquals("还缺「通知使用权」。\n\n"
                        + "它是这个功能的**门铃**：没有它，微信来消息时我根本收不到信号，"
                        + "也就无从谈起自动回复。\n\n"
                        + "点确定后我带你过去打开。",
                AutoReplyFlowText.missingNotifPermission());
        assertEquals("还缺「无障碍服务」。\n\n"
                        + "它是我的**手和眼睛**：没有它，我进不去微信、读不了消息、也打不了字。\n\n"
                        + "点确定后我带你过去打开。",
                AutoReplyFlowText.missingAccessibilityPermission());
    }

    @Test
    public void acquireLogsCopy() {
        assertEquals("激活 AI（触发源：微信消息）", AutoReplyFlowText.acquiredLog("微信消息"));
        assertEquals("AI 收工，重新允许激活（完成，本轮触发源：微信消息）",
                AutoReplyFlowText.releasedLog("完成", "微信消息"));
    }

    @Test
    public void windowAndBusyCopy() {
        assertEquals("不在允许回复的时段内，忽略", AutoReplyFlowText.outOfWindowLog());
        assertEquals("没动：不在你设定的时段内", AutoReplyFlowText.outOfWindowEvent());
        assertEquals("AI 正在干活，本次通知忽略（不排队）", AutoReplyFlowText.busyLog());
        assertEquals("通知入口异常: java.lang.RuntimeException: oops",
                AutoReplyFlowText.notificationError(new RuntimeException("oops")));
    }

    @Test
    public void mainChatAndCallCopy() {
        assertEquals("用户正在主对话，本次不抢手机", AutoReplyFlowText.inMainChatLog());
        assertEquals("没动：你正在用主对话（这是你要求的保护，退到桌面就会自动回复）",
                AutoReplyFlowText.inMainChatEvent());
        assertEquals("微信来了消息，但你正在用主对话 —— 按你的设置没有抢手机。\n"
                        + "（退到桌面后，新消息才会自动回复）",
                AutoReplyFlowText.inMainChatToast());
        assertEquals("用户正在通话中，本次不抢手机", AutoReplyFlowText.inCallLog());
        assertEquals("没动：你正在通话", AutoReplyFlowText.inCallEvent());
        assertEquals("微信来了消息，但你正在通话中 —— 没有抢手机。", AutoReplyFlowText.inCallToast());
    }

    @Test
    public void permissionsRevokedCopy() {
        assertEquals("无障碍服务没开", AutoReplyFlowText.blockedNoAccessibility());
        assertEquals("没动：无障碍服务被系统撤销了（重装 App 会这样）",
                AutoReplyFlowText.accessibilityRevokedEvent());
        assertEquals("微信来了消息，但「无障碍服务」被系统关掉了，我进不去微信。\n"
                        + "重装 App 后 ColorOS 会静默撤销它 —— 去把它重新打开。",
                AutoReplyFlowText.accessibilityRevokedToast());
        assertEquals("通知使用权没了", AutoReplyFlowText.blockedNoNotif());
        assertEquals("没动：通知使用权没了", AutoReplyFlowText.noNotifEvent());
    }

    @Test
    public void serviceStartCopy() {
        assertEquals("微信消息", AutoReplyFlowText.triggerWeChat());
        assertEquals("已触发：正在进微信帮你看消息…", AutoReplyFlowText.triggeredEvent());
        assertEquals("服务启动失败：boom", AutoReplyFlowText.serviceFailRelease("boom"));
        assertEquals("起服务失败: java.lang.IllegalStateException: boom",
                AutoReplyFlowText.serviceFailLog(new IllegalStateException("boom")));
        assertEquals("没动：服务起不来（boom）", AutoReplyFlowText.serviceFailEvent("boom"));
    }
}