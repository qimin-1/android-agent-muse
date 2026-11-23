package com.linyuan.app.assistant;

/**
 * 定时激活（自我唤醒）的日志、开场白与总开关提示（r569 收口）。
 *
 * <p>跳过/完成/逐次失败/全失败/调度异常五条日志、没选服务商与主助手拉不起来的失败、
 * 两种开场白、会话回写头与「总开关关着」的解释都在这里；改字只改一处。
 */
public final class AssistAutoRunnerText {

    private AssistAutoRunnerText() {
    }

    public static String switchOffSkip() {
        return "定时激活：总开关关着，跳过";
    }

    public static String completedAttempt(int attempt) {
        return "定时激活完成（第 " + attempt + " 次尝试）";
    }

    public static String emptyReply() {
        return "本轮没有产出内容";
    }

    public static String attemptFailed(int attempt, Object error) {
        return "定时激活第 " + attempt + " 次失败: " + error;
    }

    public static String allAttemptsFailed(int retries, Object error) {
        return "定时激活重试 " + retries + " 次全失败：" + error;
    }

    public static String scheduleFailed(Object error) {
        return "定时激活调度异常: " + error;
    }

    public static String noProvider() {
        return "没选服务商和模型（去面板设置里选）";
    }

    public static String fullToolsRun(int toolCount) {
        return "定时激活走主助手完整工具集（" + toolCount + " 个工具）";
    }

    public static String replyHead() {
        return "⏰ 【定时激活】\n";
    }

    public static String assistantMissing() {
        return "定时激活：主助手不在，拉起它";
    }

    public static String assistantUnavailable() {
        return "主助手起不来（后台拉 Activity 被拦），这一轮没跑";
    }

    public static String selfActivationPrompt() {
        return "【自我激活】现在是你自己定下的时间到了。按上面说的做这一步。";
    }

    public static String timerPromptHead() {
        return "【定时激活】";
    }

    public static String switchOffExplanation() {
        return "定时激活总开关关着（用户还没在助手面板的「定时」里打开并保存），"
                + "现在排了也不会触发。先跟用户说清楚，让他去打开那个开关。";
    }
}