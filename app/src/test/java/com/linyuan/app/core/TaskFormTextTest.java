package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 任务/时段表单标签、校验与保存反馈文案的行为测试。 */
public class TaskFormTextTest {

    @Test
    public void dayValidationAndDefaultName() {
        assertEquals("至少选一天", TaskFormText.atLeastOneDay());
        assertEquals("微信自动回复", TaskFormText.defaultRuleName());
    }

    @Test
    public void ruleSaveFeedback() {
        assertEquals("已创建时段：每天 08:00-18:00", TaskFormText.ruleCreated("每天 08:00-18:00"));
        assertEquals("已创建时段：", TaskFormText.ruleCreated(""));
        assertEquals("已保存", TaskFormText.saved());
    }

    @Test
    public void emptyStatesAreExact() {
        assertEquals("还没有设定时段。", TaskFormText.ruleEmpty());
        assertEquals("还没有任务。", TaskFormText.taskEmpty());
    }

    @Test
    public void promptValidationAndTaskCreated() {
        assertEquals("请填「到点要做什么」", TaskFormText.promptRequired());
        assertEquals("已创建：每天 09:00", TaskFormText.created("每天 09:00"));
        assertEquals("已创建：", TaskFormText.created(""));
    }

    @Test
    public void followGlobalAndButtonLabels() {
        assertEquals("跟随全局设置", TaskFormText.followGlobal());
        assertEquals("模型：跟随全局设置  ▾", TaskFormText.modelButton(TaskFormText.followGlobal()));
        assertEquals("思考深度：高  ▾", TaskFormText.thinkButton("高"));
        assertEquals("模型：  ▾", TaskFormText.modelButton(""));
    }

    @Test
    public void taskFieldLabelsAreExact() {
        assertEquals("任务名称", TaskFormText.taskTitleLabel());
        assertEquals("如：AI新闻早报", TaskFormText.taskTitleHint());
        assertEquals("到点要做什么", TaskFormText.taskPromptLabel());
    }

    @Test
    public void taskPromptHintIsExact() {
        assertEquals("写给 AI 的指令，如：搜一下 AI短剧 和 可灵AI 的最新消息，各3条，写回这个对话",
                TaskFormText.taskPromptHint());
    }

    @Test
    public void ruleNameFieldsAreExact() {
        assertEquals("名称（随便起，方便你自己认）", TaskFormText.ruleNameLabel());
        assertEquals("如：晚上回消息", TaskFormText.ruleNameHint());
    }

    @Test
    public void typeRowsAndSwitchLabelsAreExact() {
        assertEquals("📱 微信自动回复", TaskFormText.typeAutoReply());
        assertEquals("⏰ 定时任务", TaskFormText.typeScheduledTask());
        assertEquals("只在该结果值得提醒时才通知", TaskFormText.importantOnlySwitch());
        assertEquals("执行后发通知", TaskFormText.notifySwitch());
    }
}