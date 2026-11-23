package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 子智能体任务状态/回执/回报文案的精确值（r528 收口）。 */
public class SubAgentJobTextTest {

    @Test
    public void statesAreExact() {
        assertEquals("运行中", SubAgentJobText.running());
        assertEquals("等时间到", SubAgentJobText.waiting());
        assertEquals("已叫停", SubAgentJobText.stopped());
        assertEquals("失败", SubAgentJobText.failed());
        assertEquals("跑完了", SubAgentJobText.done());
    }

    @Test
    public void jobsReportIsExact() {
        assertEquals("现在没有子智能体在跑。", SubAgentJobText.jobsNone());
        assertEquals("正在跑的活儿：\n", SubAgentJobText.jobsHeader());
        assertEquals("· 调研（job j1", SubAgentJobText.jobHead("调研", "j1"));
        assertEquals("，还没开始，约 2 分钟后开始，等时间到",
                SubAgentJobText.jobDue(2, "等时间到"));
        assertEquals("，已跑 5 秒，运行中", SubAgentJobText.jobElapsed(5, "运行中"));
        assertEquals("）\n  任务：查资料\n", SubAgentJobText.jobTaskTail("查资料"));
    }

    @Test
    public void dispatchNotesAreExact() {
        assertEquals("已经排好了，它会在约 6 分钟后**自己开始**，"
                        + "现在不会碰手机（不用等它、也别替它写结果）。"
                        + "把这一步告诉用户：到点谁去做什么；它跑完会自己带着结果回来叫醒你。",
                SubAgentJobText.dispatchDueNote(6));
        assertEquals("已经派出去了，它在后台跑（不用等它、也别替它写结果）。"
                        + "把这一步告诉用户：派给了谁、让它做什么，然后正常收尾；"
                        + "它跑完会自己带着结果回来叫醒你，那时你再决定汇报还是接着派。",
                SubAgentJobText.dispatchNowNote());
    }

    @Test
    public void logsAndReportAreExact() {
        assertEquals("执行出错：boom", SubAgentJobText.error("boom"));
        assertEquals("回报后续处理失败: boom", SubAgentJobText.afterJobFailed("boom"));
        assertEquals("叫停 job1（调研）", SubAgentJobText.stopLog("job1", "调研"));
        assertEquals("（它没交出内容，状态：失败）", SubAgentJobText.emptyResult("失败"));
        assertEquals("🧩 【子智能体回报】调研：\nBODY\n\n（job j1，用时 3 秒，状态 跑完了）",
                SubAgentJobText.reportNote("调研", "BODY", "j1", 3, "跑完了"));
        assertEquals("活儿 j1 是叫停的，不唤醒主助手", SubAgentJobText.stoppedNoWake("j1"));
        assertEquals("回报已写进会话，但主助手起不来，没跑后续那一轮",
                SubAgentJobText.hostUnavailable());
        assertEquals("[子智能体回报]", SubAgentJobText.promptTag());
        assertEquals("回报后主助手又跑了一轮：12 字", SubAgentJobText.followupTurn(12));
    }
}