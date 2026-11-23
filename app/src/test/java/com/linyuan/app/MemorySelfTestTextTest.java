package com.linyuan.app;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r567：锁定长期记忆自检的分段标题、统计与查询日志。 */
public class MemorySelfTestTextTest {

    @Test
    public void chrome() {
        assertEquals("自检只在 debug 构建可用，已忽略", MemorySelfTestText.debugOnly());
        assertEquals("自检失败: boom", MemorySelfTestText.failed("boom"));
        assertEquals("===== 长期记忆注入自检 =====", MemorySelfTestText.header());
        assertEquals("---- search_memory 实测 ----", MemorySelfTestText.searchHeader());
        assertEquals("---- 前 1500 字 ----\n", MemorySelfTestText.previewHeader());
    }

    @Test
    public void sectionTitlesKeepFour() {
        String[] t = MemorySelfTestText.sectionTitles();
        assertEquals(4, t.length);
        assertEquals("【长期记忆】", t[0]);
        assertEquals("【你自己的笔记】", t[1]);
        assertEquals("【实体记忆（你认识的人 / 地点 / 项目等）】", t[2]);
        assertEquals("【知识库片段", t[3]);
    }

    @Test
    public void sectionLines() {
        assertEquals("✗ 没注入 【长期记忆】", MemorySelfTestText.missingSection("【长期记忆】"));
        assertEquals("✔ 【长期记忆】 → **3 条**，42 字符",
                MemorySelfTestText.sectionFound("【长期记忆】", 3, 42));
        assertEquals("总长度=120 字符", MemorySelfTestText.totalLength(120));
    }

    @Test
    public void coverage() {
        assertEquals("记忆向量覆盖率： 8/10", MemorySelfTestText.vectorCoverage(8, 10));
        assertEquals("统计覆盖率失败: boom", MemorySelfTestText.coverageFailed("boom"));
    }

    @Test
    public void queriesAndTruncation() {
        assertEquals(2, MemorySelfTestText.defaultQueries().length);
        assertEquals("用户", MemorySelfTestText.defaultQueries()[0]);
        assertEquals("手机", MemorySelfTestText.defaultQueries()[1]);
        assertEquals("查「用户」→ 12ms：命中", MemorySelfTestText.queryResult("用户", 12L, "命中"));
        StringBuilder longText = new StringBuilder();
        for (int i = 0; i < 800; i++) longText.append('x');
        String out = MemorySelfTestText.queryResult("手机", 5L, longText.toString());
        assertEquals("查「手机」→ 5ms：".length() + 700 + 1, out.length());
        assertEquals('…', out.charAt(out.length() - 1));
        assertEquals("查「用户」失败: boom", MemorySelfTestText.queryFailed("用户", "boom"));
    }
}