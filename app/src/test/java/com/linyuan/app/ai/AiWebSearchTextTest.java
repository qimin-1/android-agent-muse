package com.linyuan.app.ai;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r556：锁定联网搜索的日志、来源标记、异常与时间范围关键词。 */
public class AiWebSearchTextTest {

    @Test
    public void poolLogs() {
        assertEquals("搜索池：用户自有 2 个，内置补齐 3 个 → 共 5 个",
                AiWebSearchText.poolSources(2, 3, 5));
        assertEquals("searchKeyPool 为空 → 使用内置池 13 个密钥",
                AiWebSearchText.poolFallback(13));
        assertEquals("搜索密钥池已加载 13 个密钥，冷却 10 秒",
                AiWebSearchText.poolLoaded(13, 10));
        assertEquals("websearch 搜索失败，降级 Bing RSS: timeout",
                AiWebSearchText.fallbackLog("websearch", "timeout"));
    }

    @Test
    public void sourcesAndErrors() {
        assertEquals("pool(3/5 可用)", AiWebSearchText.poolSource(3, 5));
        assertEquals("搜索无结果", AiWebSearchText.noResults());
        assertEquals("搜索失败", AiWebSearchText.searchFailed());
        assertEquals("搜索结果", AiWebSearchText.apiResultTitle());
        assertEquals("搜索 API 未返回内容", AiWebSearchText.apiEmpty());
    }

    @Test
    public void unlimitedAndToday() {
        assertTrue(AiWebSearchText.isUnlimited("不限"));
        assertFalse(AiWebSearchText.isUnlimited("none"));
        assertTrue(AiWebSearchText.isToday("今天"));
        assertTrue(AiWebSearchText.isToday("最近24小时"));
        assertTrue(AiWebSearchText.isToday("一天内"));
        assertFalse(AiWebSearchText.isToday("本周"));
    }

    @Test
    public void weekAndMonth() {
        assertTrue(AiWebSearchText.isThisWeek("本周"));
        assertTrue(AiWebSearchText.isThisWeek("七天"));
        assertTrue(AiWebSearchText.isThisWeek("一周"));
        assertFalse(AiWebSearchText.isThisWeek("本月"));
        assertTrue(AiWebSearchText.isThisMonth("本月"));
        assertTrue(AiWebSearchText.isThisMonth("一个月"));
        assertFalse(AiWebSearchText.isThisMonth("今年"));
    }

    @Test
    public void year() {
        assertTrue(AiWebSearchText.isThisYear("今年"));
        assertTrue(AiWebSearchText.isThisYear("一年"));
        assertFalse(AiWebSearchText.isThisYear("一天"));
    }
}