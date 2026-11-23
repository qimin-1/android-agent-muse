package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 子智能体运行日志文案与汇报标记的精确值（r527 收口）。 */
public class SubAgentRunTextTest {

    @Test
    public void firstPassCopyIsExact() {
        assertEquals("「调研」第一轮只调工具没写结论（工具日志 120 字）"
                        + "→ 去掉工具，带着资料要一次结论",
                SubAgentRunText.toolOnlyLog("调研", "120"));
        assertEquals("「调研」第一轮只调工具没写结论（工具日志 无 字）"
                        + "→ 去掉工具，带着资料要一次结论",
                SubAgentRunText.toolOnlyLog("调研", null));
        assertEquals("发现它只查不写，判断不能就这么交", SubAgentRunText.judgeOnlyResearch());
        assertEquals("撤掉工具，把已查到的资料塞回去再要一次结论",
                SubAgentRunText.actionRetryWithoutTools());
        assertEquals("重试一次", SubAgentRunText.resultRetried());
    }

    @Test
    public void startNodesAreExact() {
        assertEquals("接到任务，按职责判断该怎么做", SubAgentRunText.judgeReceived());
        assertEquals("职责：查资料", SubAgentRunText.actionDuty("查资料"));
        assertEquals("已受理", SubAgentRunText.resultAccepted());
        assertEquals("看清自己手上有什么工具", SubAgentRunText.judgeToolsSeen());
        assertEquals("本任务可用工具：web_search、fetch_url",
                SubAgentRunText.actionTools("web_search、fetch_url"));
        assertEquals("已确认", SubAgentRunText.resultConfirmed());
    }

    @Test
    public void failureNodesAreExact() {
        assertEquals("只查资料没写出结论，且没拿到任何内容", SubAgentRunText.summaryNoConclusion());
        assertEquals("没有再查下去，因为查到的资料为空", SubAgentRunText.judgeNoMoreResearch());
        assertEquals("停止并回报委托方", SubAgentRunText.actionStopAndReport());
        assertEquals("失败", SubAgentRunText.resultFail());
        assertEquals("空转无产出", SubAgentRunText.remarkIdleNoOutput());
        assertEquals("没有产出内容", SubAgentRunText.summaryNoContent());
        assertEquals("两次都没拿到正文", SubAgentRunText.judgeNoBodyTwice());
        assertEquals("模型未产出", SubAgentRunText.remarkModelNoOutput());
        assertEquals("执行出错：boom", SubAgentRunText.summaryError("boom"));
        assertEquals("上游/网络出错，无法继续", SubAgentRunText.judgeUpstreamError());
    }

    @Test
    public void outcomeNodesAreExact() {
        assertEquals("交回来的是过程碎碎念，不是汇报", SubAgentRunText.judgeNarration());
        assertEquals("拿到结果，判断可以交付", SubAgentRunText.judgeDeliverable());
        assertEquals("交出 120 字", SubAgentRunText.actionDelivered(120));
        assertEquals("不合格", SubAgentRunText.resultNotQualified());
        assertEquals("成功", SubAgentRunText.resultSuccess());
        assertEquals("要求按 做了什么/结果/证据/没做到 四段交，它没做到",
                SubAgentRunText.remarkFourPartFormat());
        assertEquals("交回来的是过程碎碎念，不是汇报（已作废标 ok）",
                SubAgentRunText.lessonNarration());
        assertEquals("⚠️ 这一份不是按汇报格式交的（下面可能是它的过程原文，别当成已验证的结论）：\n",
                SubAgentRunText.narrationPrefix());
        assertEquals("这次没用工具就直接答了；时效性内容应至少查一次再下结论",
                SubAgentRunText.lessonNoTools());
        assertEquals("输出被上游截断，交付内容可能不完整", SubAgentRunText.lessonTruncated());
        assertEquals("写子智能体记录失败: boom", SubAgentRunText.writeRunLogFailed("boom"));
    }

    @Test
    public void toolNodeCopyIsExact() {
        assertEquals("没做成：", SubAgentRunText.failedToolPrefix());
        assertEquals("按题意判断该用哪个工具", SubAgentRunText.judgeToolChoice());
        assertEquals("这一步没做成", SubAgentRunText.remarkStepFailed());
        assertEquals("有步骤没做成，判断要在交付里说明", SubAgentRunText.judgeSomeStepsFailed());
        assertEquals("共 2 步失败", SubAgentRunText.actionStepsFailed(2));
        assertEquals("已如实记录", SubAgentRunText.resultRecordedHonestly());
        assertEquals("不许当成做成了", SubAgentRunText.remarkNotPretend());
        assertEquals("还需要读页面正文", SubAgentRunText.judgeNeedPageText());
        assertEquals("又调了 3 次工具", SubAgentRunText.actionMoreToolCalls(3));
    }

    @Test
    public void reportMarkersAreExact() {
        assertEquals("做了什么", SubAgentRunText.reportMarkerDo());
        assertEquals("结果：", SubAgentRunText.reportMarkerResultFull());
        assertEquals("结果:", SubAgentRunText.reportMarkerResultHalf());
    }
}