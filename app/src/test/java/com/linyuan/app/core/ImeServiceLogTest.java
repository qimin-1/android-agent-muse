package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 打字通道日志行的精确值（r523 收口）。 */
public class ImeServiceLogTest {

    @Test
    public void holdAndSwitchLogsAreExact() {
        assertEquals("保持状态: ✅ 用户手动持有（打完不切回）", ImeServiceLog.holdState(true));
        assertEquals("保持状态: AI 临时使用（打完切回）", ImeServiceLog.holdState(false));
        assertEquals("AI 主动切换（10 秒内不视为用户持有）", ImeServiceLog.aiSwitch());
        assertEquals("已记住用户输入法: com.x/.Y", ImeServiceLog.rememberedIme("com.x/.Y"));
        assertEquals("lin渊输入法已就绪（无界面打字通道）", ImeServiceLog.ready());
    }

    @Test
    public void dispatchLogsAreExact() {
        assertEquals("发送失败：没有输入连接（输入框已失焦？）", ImeServiceLog.sendNoConnection());
        assertEquals("尝试触发发送动作: SEND(发送)", ImeServiceLog.sendAttempt("SEND(发送)"));
        assertEquals("performEditorAction 抛异常: java.lang.IllegalStateException: x",
                ImeServiceLog.performThrew(new IllegalStateException("x")));
        assertEquals("sendKeyEvent 失败: java.lang.IllegalStateException: x",
                ImeServiceLog.keyEventFailed(new IllegalStateException("x")));
        assertEquals("动作已投递=true，接下来核实是否真的发出去了", ImeServiceLog.actedDispatched(true));
        assertEquals("动作已投递=false，接下来核实是否真的发出去了", ImeServiceLog.actedDispatched(false));
    }

    @Test
    public void readbackLogsAreExact() {
        assertEquals("读回能力检测：读到 3 字 → readback=true",
                ImeServiceLog.readback(3, true, null));
        assertEquals("读回能力检测：读到 3 字 → readback=false 期望包含「你好」",
                ImeServiceLog.readback(3, false, "你好"));
        assertEquals("核实：这个输入框读不回内容，无法判断是否已发出", ImeServiceLog.unreadable());
    }

    @Test
    public void verifyLogsAreExact() {
        assertEquals("核实发送结果: 已发出", ImeServiceLog.verifyResult(true));
        assertEquals("核实发送结果: 没发出去（文字还在输入框里）", ImeServiceLog.verifyResult(false));
        assertEquals("核实：输入连接已消失 → 判定为已发出", ImeServiceLog.connectionGone());
        assertEquals("核实：输入框残留 2 字（前 1 / 后 1）→ 没发出去",
                ImeServiceLog.residue(2, 1, 1, true));
        assertEquals("核实：输入框残留 0 字（前 0 / 后 0）→ 已发出",
                ImeServiceLog.residue(0, 0, 0, false));
        assertEquals("核实发送结果失败: java.lang.RuntimeException: x",
                ImeServiceLog.verifyFailed(new RuntimeException("x")));
    }

    @Test
    public void typingAndRestoreLogsAreExact() {
        assertEquals("打字结果: done=3/3 reason=null 需要发送=true",
                ImeServiceLog.typingResult(3, 3, null, true));
        assertEquals("打字结果: done=0/3 reason=超时 需要发送=false",
                ImeServiceLog.typingResult(0, 3, "超时", false));
        assertEquals("用户手动持有输入法 → 打完不切回（要切回请对我说「切回我的输入法」）",
                ImeServiceLog.userHoldsNoSwitch());
        assertEquals("设置要求保留打字通道输入法，不切回", ImeServiceLog.keepBecauseSetting());
        assertEquals("未能自动切回（未记录用户输入法）", ImeServiceLog.autoSwitchBackFailed());
        assertEquals("已切回用户输入法: com.a/.B", ImeServiceLog.switchedBack("com.a/.B"));
        assertEquals("切回输入法失败: java.lang.IllegalStateException: x",
                ImeServiceLog.switchBackFailed(new IllegalStateException("x")));
        assertEquals("列出已启用输入法失败: denied", ImeServiceLog.listImeFailed("denied"));
    }

    @Test
    public void switcherLogsAreExact() {
        assertEquals("本输入法尚未在系统里启用，无法切换", ImeServiceLog.switchNotEnabled());
        assertEquals("静默切换到 lin渊输入法: true", ImeServiceLog.switchedToOurs(true));
        assertEquals("静默切换失败: boom", ImeServiceLog.switchToOursFailed() + "boom");
        assertEquals("已切回用户输入法 com.a/.B: false",
                ImeServiceLog.restoredToUser("com.a/.B", false));
        assertEquals("切回失败: boom", ImeServiceLog.restoreFailed() + "boom");
        assertEquals("弹输入法选择器失败: boom", ImeServiceLog.pickerFailed() + "boom");
        assertEquals("打开输入法设置失败: boom", ImeServiceLog.settingsOpenFailed() + "boom");
    }
}