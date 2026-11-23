package com.linyuan.app.assistant;

/**
 * Run-log copy and report markers for the sub-agent runner (r527).
 *
 * <p>The step log is what the user reads on the sub-agent page: each node has a
 * judgement, an action, a result and a remark. Keeping the wording here means
 * the whole lifecycle wording can be asserted on the JVM, and the markers that
 * decide "is this a report or just narration" live next to their test.
 */
public final class SubAgentRunText {

    private SubAgentRunText() { }

    public static String toolOnlyLog(String name, String toolLogLength) {
        return "「" + name + "」第一轮只调工具没写结论（工具日志 "
                + (toolLogLength == null ? "无" : toolLogLength)
                + " 字）→ 去掉工具，带着资料要一次结论";
    }

    public static String judgeOnlyResearch() {
        return "发现它只查不写，判断不能就这么交";
    }

    public static String actionRetryWithoutTools() {
        return "撤掉工具，把已查到的资料塞回去再要一次结论";
    }

    public static String resultRetried() {
        return "重试一次";
    }

    public static String judgeReceived() {
        return "接到任务，按职责判断该怎么做";
    }

    public static String actionDuty(String briefPurpose) {
        return "职责：" + briefPurpose;
    }

    public static String resultAccepted() {
        return "已受理";
    }

    public static String judgeToolsSeen() {
        return "看清自己手上有什么工具";
    }

    public static String actionTools(String toolNames) {
        return "本任务可用工具：" + toolNames;
    }

    public static String resultConfirmed() {
        return "已确认";
    }

    public static String summaryNoConclusion() {
        return "只查资料没写出结论，且没拿到任何内容";
    }

    public static String judgeNoMoreResearch() {
        return "没有再查下去，因为查到的资料为空";
    }

    public static String actionStopAndReport() {
        return "停止并回报委托方";
    }

    public static String resultFail() {
        return "失败";
    }

    public static String resultSuccess() {
        return "成功";
    }

    public static String remarkIdleNoOutput() {
        return "空转无产出";
    }

    public static String summaryNoContent() {
        return "没有产出内容";
    }

    public static String judgeNoBodyTwice() {
        return "两次都没拿到正文";
    }

    public static String remarkModelNoOutput() {
        return "模型未产出";
    }

    public static String judgeNarration() {
        return "交回来的是过程碎碎念，不是汇报";
    }

    public static String judgeDeliverable() {
        return "拿到结果，判断可以交付";
    }

    public static String actionDelivered(int length) {
        return "交出 " + length + " 字";
    }

    public static String resultNotQualified() {
        return "不合格";
    }

    public static String remarkFourPartFormat() {
        return "要求按 做了什么/结果/证据/没做到 四段交，它没做到";
    }

    public static String lessonNarration() {
        return "交回来的是过程碎碎念，不是汇报（已作废标 ok）";
    }

    public static String narrationPrefix() {
        return "⚠️ 这一份不是按汇报格式交的（下面可能是它的过程原文，别当成已验证的结论）：\n";
    }

    public static String lessonNoTools() {
        return "这次没用工具就直接答了；时效性内容应至少查一次再下结论";
    }

    public static String summaryError(String briefMessage) {
        return "执行出错：" + briefMessage;
    }

    public static String judgeUpstreamError() {
        return "上游/网络出错，无法继续";
    }

    public static String lessonTruncated() {
        return "输出被上游截断，交付内容可能不完整";
    }

    public static String writeRunLogFailed(String message) {
        return "写子智能体记录失败: " + message;
    }

    public static String failedToolPrefix() {
        return "没做成：";
    }

    public static String judgeToolChoice() {
        return "按题意判断该用哪个工具";
    }

    public static String remarkStepFailed() {
        return "这一步没做成";
    }

    public static String judgeSomeStepsFailed() {
        return "有步骤没做成，判断要在交付里说明";
    }

    public static String actionStepsFailed(int count) {
        return "共 " + count + " 步失败";
    }

    public static String resultRecordedHonestly() {
        return "已如实记录";
    }

    public static String remarkNotPretend() {
        return "不许当成做成了";
    }

    public static String judgeNeedPageText() {
        return "还需要读页面正文";
    }

    public static String actionMoreToolCalls(int count) {
        return "又调了 " + count + " 次工具";
    }

    public static String reportMarkerDo() {
        return "做了什么";
    }

    public static String reportMarkerResultFull() {
        return "结果：";
    }

    public static String reportMarkerResultHalf() {
        return "结果:";
    }
}