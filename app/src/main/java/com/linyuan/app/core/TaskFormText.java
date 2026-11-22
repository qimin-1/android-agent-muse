package com.linyuan.app.core;

/** 定时任务与自动回复表单的字段标签、校验提示与保存反馈文案。 */
public final class TaskFormText {

    private TaskFormText() { }

    public static String atLeastOneDay() {
        return "至少选一天";
    }

    public static String defaultRuleName() {
        return "微信自动回复";
    }

    public static String ruleCreated(String desc) {
        return "已创建时段：" + desc;
    }

    public static String saved() {
        return "已保存";
    }

    public static String ruleEmpty() {
        return "还没有设定时段。";
    }

    public static String taskEmpty() {
        return "还没有任务。";
    }

    public static String promptRequired() {
        return "请填「到点要做什么」";
    }

    public static String created(String schedule) {
        return "已创建：" + schedule;
    }

    public static String followGlobal() {
        return "跟随全局设置";
    }

    public static String modelButton(String show) {
        return "模型：" + show + "  ▾";
    }

    public static String thinkButton(String show) {
        return "思考深度：" + show + "  ▾";
    }

    public static String taskTitleLabel() {
        return "任务名称";
    }

    public static String taskTitleHint() {
        return "如：AI新闻早报";
    }

    public static String taskPromptLabel() {
        return "到点要做什么";
    }

    public static String taskPromptHint() {
        return "写给 AI 的指令，如：搜一下 AI短剧 和 可灵AI 的最新消息，各3条，写回这个对话";
    }

    public static String ruleNameLabel() {
        return "名称（随便起，方便你自己认）";
    }

    public static String ruleNameHint() {
        return "如：晚上回消息";
    }

    public static String typeAutoReply() {
        return "📱 微信自动回复";
    }

    public static String typeScheduledTask() {
        return "⏰ 定时任务";
    }

    public static String importantOnlySwitch() {
        return "只在该结果值得提醒时才通知";
    }

    public static String notifySwitch() {
        return "执行后发通知";
    }
}