package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** 设置反馈文案的行为测试。 */
public class SettingsFeedbackTextTest {

    @Test
    public void savedIsExact() {
        assertEquals("设置已保存", SettingsFeedbackText.saved());
    }

    @Test
    public void needSearchKeyIsExact() {
        assertEquals("请先填写搜索服务密钥", SettingsFeedbackText.needSearchKey());
    }

    @Test
    public void testingSearchIsExact() {
        assertEquals("正在测试搜索服务…", SettingsFeedbackText.testingSearch());
    }

    @Test
    public void searchOkCountsResults() {
        assertEquals("✅ 搜索服务可用（返回 3 条结果）", SettingsFeedbackText.searchOk(3));
    }

    @Test
    public void searchOkCountsZero() {
        assertEquals("✅ 搜索服务可用（返回 0 条结果）", SettingsFeedbackText.searchOk(0));
    }

    @Test
    public void searchFailedKeepsMessage() {
        assertEquals("❌ 搜索服务不可用：boom", SettingsFeedbackText.searchFailed("boom"));
    }

    @Test
    public void searchFailedKeepsNullAsText() {
        assertEquals("❌ 搜索服务不可用：null", SettingsFeedbackText.searchFailed(null));
    }

    @Test
    public void promptUpdatedIsExact() {
        assertEquals("已更新系统提示词，点「保存设置」生效", SettingsFeedbackText.promptUpdated());
    }

    @Test
    public void memoryRepairedCountsEntries() {
        assertEquals("已恢复 2 条被误归档的记忆", SettingsFeedbackText.memoryRepaired(2));
    }

    @Test
    public void searchProbeKeywordIsExact() {
        assertEquals("测试", SettingsFeedbackText.searchProbeKeyword());
    }

    @Test
    public void searchPoolActiveCountsKeysAndCooldown() {
        assertEquals("池子状态：已启用 3 个密钥（轮询 + 冷却 30 秒）",
                SettingsFeedbackText.searchPoolActive(3, 30));
    }

    @Test
    public void searchPoolActiveClampsNegativeCooldown() {
        assertEquals("池子状态：已启用 1 个密钥（轮询 + 冷却 0 秒）",
                SettingsFeedbackText.searchPoolActive(1, -5));
    }

    @Test
    public void searchPoolInactiveIsExact() {
        assertEquals("池子状态：未启用（用上面的单密钥）",
                SettingsFeedbackText.searchPoolInactive());
    }
}
