package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;

import com.linyuan.app.ai.ReasoningNegotiator;

import org.junit.Test;

/** 「子智能体」管理面板固定文案的精确值（r509 收口）。 */
public class SubAgentManagerTextTest {

    @Test
    public void listAndDeleteCopyIsExact() {
        assertEquals("…", SubAgentManagerText.ellipsis());
        assertEquals("、", SubAgentManagerText.listSep());
        assertEquals(" 等", SubAgentManagerText.andMore());
        assertEquals("🧩 子智能体", SubAgentManagerText.title());
        assertEquals("＋ 新建", SubAgentManagerText.newButton());
        assertEquals("还没有", SubAgentManagerText.empty());
        assertEquals("🤖 搜索员", SubAgentManagerText.cardName("搜索员", true));
        assertEquals("🤖 搜索员（还没配好）", SubAgentManagerText.cardName("搜索员", false));
        assertEquals("记录", SubAgentManagerText.logButton());
        assertEquals("删除子智能体", SubAgentManagerText.deleteTitle());
        assertEquals("「搜索员」会从「主助手」手下移除，不可恢复。",
                SubAgentManagerText.deleteMessage("搜索员", "主助手"));
        assertEquals("已删除", SubAgentManagerText.deletedToast());
    }

    @Test
    public void editorTitlesAndSaveCopyIsExact() {
        assertEquals("新建子智能体", SubAgentManagerText.editorTitleNew());
        assertEquals("编辑：搜索员", SubAgentManagerText.editorTitleEdit("搜索员", false));
        assertEquals("编辑：搜索员（提示词正文只读）", SubAgentManagerText.editorTitleEdit("搜索员", true));
        assertEquals("先给它起个名字", SubAgentManagerText.nameRequired());
        assertEquals("已经有一个叫「搜索员」的了，换个名字", SubAgentManagerText.nameDuplicate("搜索员"));
        assertEquals("这个模型没带服务商地址，重新选一次", SubAgentManagerText.modelNeedsBaseUrl());
        assertEquals("已保存：搜索员", SubAgentManagerText.saveToast("搜索员", true, false));
        assertEquals("已保存「搜索员」（提示词正文没动）", SubAgentManagerText.saveToast("搜索员", true, true));
        assertEquals("已保存 搜索员（还没选模型，它暂时不能干活）",
                SubAgentManagerText.saveToast("搜索员", false, false));
    }

    @Test
    public void formLabelsAreExact() {
        assertEquals("名字", SubAgentManagerText.nameLabel());
        assertEquals("比如：新闻搜索员", SubAgentManagerText.nameHint());
        assertEquals("用途", SubAgentManagerText.purposeLabel());
        assertEquals("比如：查最新的科技/财经新闻，只要最近三天的", SubAgentManagerText.purposeHint());
        assertEquals("服务商 / 模型", SubAgentManagerText.modelLabel());
        assertEquals("gpt-5  ▾", SubAgentManagerText.modelValue("gpt-5"));
        assertEquals("选服务商和模型  ▾", SubAgentManagerText.modelPlaceholder());
        assertEquals("思考档位", SubAgentManagerText.thinkLabel());
        assertEquals("medium  ▾", SubAgentManagerText.thinkValue("medium"));
        assertEquals("跟服务商默认", SubAgentManagerText.providerDefault());
        assertEquals("不指定，由服务商决定怎么思考", SubAgentManagerText.providerDefaultSub());
        assertEquals("不思考，最快最省", SubAgentManagerText.thinkLevelSub(ReasoningNegotiator.LEVEL_OFF));
        assertEquals("Ultra：最深，最慢但最稳", SubAgentManagerText.thinkLevelSub(ReasoningNegotiator.LEVEL_MAX));
        assertEquals("越深越慢", SubAgentManagerText.thinkLevelSub(2));
        assertEquals("子智能体的思考档位", SubAgentManagerText.thinkPickerTitle());
        assertEquals("上下文（token）", SubAgentManagerText.ctxLabel());
        assertEquals("工具权限", SubAgentManagerText.toolsLabel());
        assertEquals("没给工具  ▾", SubAgentManagerText.toolsNone());
        assertEquals("2 个：联网、搜索  ▾", SubAgentManagerText.toolsValue(2, "联网、搜索"));
        assertEquals("提示词", SubAgentManagerText.promptLabel(false));
        assertEquals("提示词正文（代码内置 · 只读）", SubAgentManagerText.promptLabel(true));
        assertEquals("比如：只找最近三天内的新闻；每条给出标题、发布时间、链接和一句话摘要；"
                + "找不到就直说，不要编。", SubAgentManagerText.promptHint());
        assertEquals("⤢ 放大", SubAgentManagerText.promptToggle(false));
        assertEquals("⤢ 查看", SubAgentManagerText.promptToggle(true));
        assertEquals("放大编辑", SubAgentManagerText.promptToggleDesc(false));
        assertEquals("查看全文", SubAgentManagerText.promptToggleDesc(true));
        assertEquals("追加要求", SubAgentManagerText.appendLabel());
    }

    @Test
    public void promptEditorAndToolPickerCopyIsExact() {
        assertEquals("0 字", SubAgentManagerText.charCount(0));
        assertEquals("123 字", SubAgentManagerText.charCount(123));
        assertEquals("编辑提示词", SubAgentManagerText.promptEditorTitle(false));
        assertEquals("查看提示词（只读）", SubAgentManagerText.promptEditorTitle(true));
        assertEquals("工具授权", SubAgentManagerText.toolsTitle());
        assertEquals("只要联网", SubAgentManagerText.onlyWeb());
    }

    @Test
    public void logDialogCopyIsExact() {
        assertEquals("📒 搜索员", SubAgentManagerText.logTitle("搜索员"));
        assertEquals("清空", SubAgentManagerText.clearButton());
        assertEquals("清空记录", SubAgentManagerText.clearTitle());
        assertEquals("「搜索员」的全部任务记录会被删掉，不可恢复。",
                SubAgentManagerText.clearMessage("搜索员"));
        assertEquals("已清空", SubAgentManagerText.clearedToast());
        assertEquals("委托方", SubAgentManagerText.logCaller());
        assertEquals("任务", SubAgentManagerText.logTask());
        assertEquals("结果", SubAgentManagerText.logResult());
        assertEquals("成功", SubAgentManagerText.outcome("ok"));
        assertEquals("部分完成", SubAgentManagerText.outcome("part"));
        assertEquals("失败", SubAgentManagerText.outcome("error"));
        assertEquals("失败", SubAgentManagerText.outcome(null));
        assertEquals("交付", SubAgentManagerText.logSummary());
        assertEquals("教训", SubAgentManagerText.logLesson());
        assertEquals("节点 2 · 推理", SubAgentManagerText.logNode(2, "推理"));
        assertEquals("任务：查新闻", SubAgentManagerText.logLine("任务", "查新闻"));
        assertEquals("任务：", SubAgentManagerText.logLine("任务", null));
    }
}