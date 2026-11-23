package com.linyuan.app.groupchat;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r552：锁定群管理员对话页的标题、提案回执、待确认列表与输入行文案。 */
public class GmAdminPageTextTest {

    @Test
    public void headerAndClear() {
        assertEquals("群聊 · 管理员页", GmAdminPageText.pageStep());
        assertEquals("🧑‍✈️ 群管理员 · 群聊", GmAdminPageText.pageTitle(null));
        assertEquals("🧑‍✈️ 群管理员 · 产品组", GmAdminPageText.pageTitle("产品组"));
        assertEquals("🗑 清空对话", GmAdminPageText.clearButton());
        assertEquals("清空管理员对话", GmAdminPageText.clearConfirmTitle());
        assertEquals("只清空你和管理员之间的对话记录，不影响群聊讨论内容。确定吗？",
                GmAdminPageText.clearConfirmBody());
        assertEquals("⚙ 管理员设置", GmAdminPageText.settingsButton());
    }

    @Test
    public void proposalEmptyResults() {
        assertEquals("提案内容为空", GmAdminPageText.emptyProposal());
        assertEquals("这些角色已经在本群里了（跳过 3 位），没有新增。",
                GmAdminPageText.allDuplicates(3));
        assertEquals("没有可添加的角色（提案里的名字都是空的）", GmAdminPageText.noAddableMembers());
        assertEquals("没有可移除的角色（内置角色不可删除）", GmAdminPageText.noRemovableMembers());
        assertEquals("没有匹配到任何专家名字", GmAdminPageText.noMatchingExperts());
        assertEquals("没有可应用的改动", GmAdminPageText.noApplicableChanges());
        assertEquals("角色「小明」提示词为空（assets 读不到），已回落身份定位",
                GmAdminPageText.promptFallbackLog("小明"));
        assertEquals("应用失败：超时", GmAdminPageText.applyFailedToast("超时"));
        assertEquals("已应用", GmAdminPageText.appliedToast());
    }

    @Test
    public void pendingList() {
        assertEquals("2. 【新增成员】加了小明\n  模型 x",
                GmAdminPageText.pendingEntry(2, "新增成员", "加了小明", "模型 x"));
        assertEquals("1. 【调整顺序】\n  明细",
                GmAdminPageText.pendingEntry(1, "调整顺序", null, "明细"));
        assertEquals("⚠️ 有 4 项改动等你确认", GmAdminPageText.pendingBanner(4));
        assertEquals("✔ 全部按此顺序确认（4 项）", GmAdminPageText.applyAllButton(4));
        assertEquals("拒绝", GmAdminPageText.rejectButton());
        assertEquals("✔ 允许", GmAdminPageText.allowButton());
    }

    @Test
    public void chatAndInput() {
        assertEquals("还没有对话。", GmAdminPageText.emptyChat());
        assertEquals("跟管理员说点什么…", GmAdminPageText.inputHint());
        assertEquals("发送", GmAdminPageText.sendButton());
    }

    @Test
    public void pauseLabels() {
        assertEquals("暂停生成", GmAdminPageText.pauseDescription());
        assertEquals("已暂停生成（已生成的部分会保留）", GmAdminPageText.pausedToast());
        assertEquals("暂停中…", GmAdminPageText.pausingLabel());
    }
}