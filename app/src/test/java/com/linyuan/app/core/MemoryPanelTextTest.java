package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import java.util.Arrays;

import org.junit.Test;

public class MemoryPanelTextTest {

    @Test
    public void archivedTitleAndMetaKeepOwnerAndCounts() {
        assertEquals("📦 已归档的记忆（3 条）", MemoryPanelText.archivedTitle(3));
        assertEquals("🤖 助手·工作 · 11-01 08:00 · 召回 4 次",
                MemoryPanelText.archivedMeta(true, "工作", "11-01 08:00", 4));
        assertEquals("👤 用户·其他 · 11-01 08:00 · 召回 0 次",
                MemoryPanelText.archivedMeta(false, null, "11-01 08:00", 0));
    }

    @Test
    public void storeTagsKeepTheirPrefixes() {
        assertEquals("", MemoryPanelText.assistantStoreTag(""));
        assertEquals("序 · ", MemoryPanelText.assistantStoreTag("序"));
        assertEquals("🪞 它的 · ", MemoryPanelText.selfStoreTag());
        assertEquals("👤 用户 · ", MemoryPanelText.userStoreTag());
        assertEquals("其他", MemoryPanelText.categoryOrOther(null));
        assertEquals("偏好", MemoryPanelText.categoryOrOther("偏好"));
    }

    @Test
    public void cardMetaFormatsScoreImportanceAndRecall() {
        assertEquals("👤 用户 · 偏好 · 11-01 08:00 · 已置顶 · ⭐ 1.20（重要 0.8 · 召回 5 次）",
                MemoryPanelText.cardMeta("👤 用户 · ", "偏好", "11-01 08:00", true,
                        1.2, 0.8, 5));
        assertEquals("其他 · 11-01 08:00 · ⭐ 0.00（重要 0.0 · 召回 0 次）",
                MemoryPanelText.cardMeta("", null, "11-01 08:00", false,
                        0.0, 0.0, 0));
    }

    @Test
    public void userFilterMenuKeepsFixedRowsAndDims() {
        String[] dims = {"称呼", "身份"};
        assertEquals(Arrays.asList("📋 全部", "📌 只看置顶", "🪞 它的记忆（自述）",
                        "· 称呼", "· 身份", "📦 已归档"),
                Arrays.asList(MemoryPanelText.userFilterItems(dims)));
        assertEquals(Arrays.asList("不筛选，把所有记忆都列出来",
                        "只列出我标记为置顶的记忆",
                        "AI 给自己写的私人笔记，按十维归类",
                        "该叫他什么、他让你怎么自称",
                        "他是谁：职业、背景、本事、经历",
                        "很久没用、已被自动归档的记忆（可恢复）"),
                Arrays.asList(MemoryPanelText.userFilterSubs(dims)));
    }

    @Test
    public void assistantFilterMenuIsExact() {
        assertEquals(Arrays.asList("📋 全部", "📌 只看置顶", "🗂 序", "📋 事",
                        "⚖️ 判", "🪞 自述", "📦 已归档"),
                Arrays.asList(MemoryPanelText.assistantFilterItems()));
        assertEquals(7, MemoryPanelText.assistantFilterSubs().length);
        assertEquals("偏好 / 惯例 / 规则 / 技能——长期成立、每次开工必读",
                MemoryPanelText.assistantFilterSubs()[2]);
        assertEquals("记忆（筛选）", MemoryPanelText.memoryFilterTitle());
        assertEquals("助手记忆（筛选）", MemoryPanelText.assistantFilterTitle());
    }

    @Test
    public void userDimHintCoversKnownDimsAndFallback() {
        assertEquals("他纠正过你的事（最重要）", MemoryPanelText.userDimHint("纠正"));
        assertEquals("他强调过的安全底线、不能碰的东西", MemoryPanelText.userDimHint("安全"));
        assertEquals("你替他记下的结论", MemoryPanelText.userDimHint("未知"));
    }
}