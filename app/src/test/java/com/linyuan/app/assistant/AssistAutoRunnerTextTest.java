package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r569：锁定定时激活的日志、开场白、会话回写头与总开关提示。 */
public class AssistAutoRunnerTextTest {

    @Test
    public void runLogs() {
        assertEquals("定时激活：总开关关着，跳过", AssistAutoRunnerText.switchOffSkip());
        assertEquals("定时激活完成（第 2 次尝试）", AssistAutoRunnerText.completedAttempt(2));
        assertEquals("本轮没有产出内容", AssistAutoRunnerText.emptyReply());
        assertEquals("定时激活第 2 次失败: boom", AssistAutoRunnerText.attemptFailed(2, "boom"));
        assertEquals("定时激活重试 3 次全失败：boom", AssistAutoRunnerText.allAttemptsFailed(3, "boom"));
        assertEquals("定时激活调度异常: boom", AssistAutoRunnerText.scheduleFailed("boom"));
    }

    @Test
    public void failures() {
        assertEquals("没选服务商和模型（去面板设置里选）", AssistAutoRunnerText.noProvider());
        assertEquals("主助手起不来（后台拉 Activity 被拦），这一轮没跑",
                AssistAutoRunnerText.assistantUnavailable());
        assertEquals("定时激活：主助手不在，拉起它", AssistAutoRunnerText.assistantMissing());
    }

    @Test
    public void promptsAndHead() {
        assertEquals("【自我激活】现在是你自己定下的时间到了。按上面说的做这一步。",
                AssistAutoRunnerText.selfActivationPrompt());
        assertEquals("【定时激活】", AssistAutoRunnerText.timerPromptHead());
        assertEquals("⏰ 【定时激活】\n", AssistAutoRunnerText.replyHead());
        assertEquals("定时激活走主助手完整工具集（12 个工具）", AssistAutoRunnerText.fullToolsRun(12));
    }

    @Test
    public void switchOffExplanation() {
        assertEquals("定时激活总开关关着（用户还没在助手面板的「定时」里打开并保存），"
                        + "现在排了也不会触发。先跟用户说清楚，让他去打开那个开关。",
                AssistAutoRunnerText.switchOffExplanation());
    }

    @Test
    public void replyHeadEndsWithNewline() {
        assertEquals(true, AssistAutoRunnerText.replyHead().endsWith("\n"));
    }
}