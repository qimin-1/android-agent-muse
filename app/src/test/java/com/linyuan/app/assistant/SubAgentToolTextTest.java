package com.linyuan.app.assistant;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** manage_sub_agent 固定回执与错误文案的精确值（r522 收口）。 */
public class SubAgentToolTextTest {

    @Test
    public void genericCopyIsExact() {
        assertEquals("未知 action（只支持 create / update / delete）", SubAgentToolText.unknownAction());
        assertEquals("管子智能体时出错：boom", SubAgentToolText.handleError("boom"));
    }

    @Test
    public void providerCopyIsExact() {
        assertEquals("助手的服务商里没有「x」。有的：a、b",
                SubAgentToolText.providerMissing("x", "a、b"));
        assertEquals("要指定 provider 才能用子智能体服务商里的模型。可选的：a、b",
                SubAgentToolText.providerRequiredForModel("a、b"));
        assertEquals("「主服务商」还没有模型列表，让用户先到「子智能体服务商」里补上，"
                        + "你不能自己编一个模型名",
                SubAgentToolText.modelListEmpty("主服务商"));
        assertEquals("「主服务商」还没有模型列表，让用户先补上",
                SubAgentToolText.modelListEmptyShort("主服务商"));
        assertEquals("「主服务商」里没有模型「gpt-x」。它有：a、b",
                SubAgentToolText.modelMissing("主服务商", "gpt-x", "a、b"));
    }

    @Test
    public void stopCopyIsExact() {
        assertEquals("没有匹配的活儿可以叫停", SubAgentToolText.noMatchedJobToStop());
        assertEquals("已发出叫停（2 个）", SubAgentToolText.stopIssued(2));
        assertEquals("，筛选：小A", SubAgentToolText.filterNote("小A"));
        assertEquals("。实际状态：\n", SubAgentToolText.actualStateHeader());
        assertEquals("· 小A job j1 → running\n", SubAgentToolText.jobLine("小A", "j1", "running"));
        assertEquals("（没有匹配的活儿）\n", SubAgentToolText.noMatchedJob());
        assertEquals("现在系统里的活儿：\n", SubAgentToolText.currentJobsHeader());
    }

    @Test
    public void createCopyIsExact() {
        assertEquals("name 不能为空（要给它起个名字）", SubAgentToolText.nameRequired());
        assertEquals("已经有一个叫「调研」的子智能体了，换个名字，或者用 action=update 改它",
                SubAgentToolText.nameTaken("调研"));
        assertEquals("现在这个助手还没选服务商和模型，先让用户去「设置」里选一个，"
                        + "子智能体跟它用同一个服务商",
                SubAgentToolText.panelModelMissing());
        assertEquals("（没写）", SubAgentToolText.noPurpose());
        assertEquals("不能再建带屏幕操作工具的子智能体：「小B」已经在管这块屏幕了。"
                        + "一台手机同一时刻只能有一个无障碍操作者，两个会互相抢焦点和输入框，谁都干不成。"
                        + "要加要求就用它的「追加要求」，要换人就先删掉它或改它的工具。",
                SubAgentToolText.screenBusyCreate("小B"));
        assertEquals("已创建子智能体「调研」。职责：查资料；工具：web_search、take_screenshot；"
                        + "上下文：32000 token。现在可以用 call_subagent 派活给它。",
                SubAgentToolText.created("调研", "查资料", "web_search、take_screenshot", 32000));
        assertEquals("已创建子智能体「调研」。职责：（没写）；工具：x；上下文：1000 token。"
                        + "现在可以用 call_subagent 派活给它。",
                SubAgentToolText.created("调研", "", "x", 1000));
    }

    @Test
    public void lookupAndDeleteCopyIsExact() {
        assertEquals("要指定 agent（改/删哪个子智能体）", SubAgentToolText.agentRequired());
        assertEquals("没有叫「x」的子智能体。可用的有：\n- a\n",
                SubAgentToolText.agentNotFound("x", "- a\n"));
        assertEquals("「固定助手」是用户固定下来的，你改不了 —— "
                        + "它的职责、提示词、工具都由用户自己管。要调整，请让用户到「子智能体」里改。",
                SubAgentToolText.fixedCannotEdit("固定助手"));
        assertEquals("「固定助手」是用户固定下来的子智能体，不能删。",
                SubAgentToolText.fixedCannotDelete("固定助手"));
        assertEquals("已删除子智能体「调研」", SubAgentToolText.deleted("调研"));
    }

    @Test
    public void updateCopyIsExact() {
        assertEquals("已更新子智能体「调研」（名字=新 职责 ）",
                SubAgentToolText.updated("调研", "名字=新 职责 "));
        assertEquals("已更新子智能体「调研」（没有要改的字段）",
                SubAgentToolText.updated("调研", ""));
        assertEquals("已更新子智能体「调研」（没有要改的字段）",
                SubAgentToolText.updated("调研", null));
        assertEquals("没有要改的字段", SubAgentToolText.noFieldsChanged());
        assertEquals("name 不能改成空", SubAgentToolText.nameCannotBeEmpty());
        assertEquals("已经有一个叫「调研」的了，换个名字", SubAgentToolText.nameTakenShort("调研"));
    }

    @Test
    public void changeNotesAreExact() {
        assertEquals("名字=调研 ", SubAgentToolText.changedName("调研"));
        assertEquals("职责 ", SubAgentToolText.fieldPurpose());
        assertEquals("提示词 ", SubAgentToolText.fieldPrompt());
        assertEquals("思考档=2 ", SubAgentToolText.changedThink(2));
        assertEquals("上下文=32000 ", SubAgentToolText.changedCtx(32000));
        assertEquals("工具=web_search ", SubAgentToolText.changedTools("web_search"));
        assertEquals("「小A」不能拿屏幕操作工具：「小B」已经在管这块屏幕了。"
                        + "一台手机同一时刻只能有一个无障碍操作者。",
                SubAgentToolText.screenBusyUpdate("小A", "小B"));
        assertEquals("服务商=主服务商 ", SubAgentToolText.changedProvider("主服务商"));
        assertEquals("模型=gpt-x ", SubAgentToolText.changedModel("gpt-x"));
    }
}