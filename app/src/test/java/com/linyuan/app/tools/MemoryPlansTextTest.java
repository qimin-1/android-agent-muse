package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r591：锁定 manage_memory / self_note 的回执与两条超限模板。 */
public class MemoryPlansTextTest {

    @Test
    public void savedToWrapsTarget() {
        assertEquals("已保存到「judge」区", MemoryPlansText.savedTo("judge"));
        assertEquals("已保存到「memory」区", MemoryPlansText.savedTo("memory"));
    }

    @Test
    public void fullErrorFormatCarriesBothTokenCounts() {
        assertEquals("本区记忆已满（500/400 token），请先用 replace 合并相近条目或 remove 删除不重要的旧条目，再重试本次 add。",
                String.format(MemoryPlansText.fullErrorFormat(), 500, 400));
        assertTrue(MemoryPlansText.fullErrorFormat().contains("%d/%d"));
    }

    @Test
    public void selfFullErrorFormatCarriesBothTokenCounts() {
        assertEquals("你自己的笔记写满了（12/34 token）。用 replace 合并、或 remove 删掉你不再需要的，再重试。",
                String.format(MemoryPlansText.selfFullErrorFormat(), 12, 34));
    }

    @Test
    public void selfSavedWrapsCategory() {
        assertEquals("已写入你自己的笔记（身份）", MemoryPlansText.selfSaved("身份"));
        assertEquals("已写入你自己的笔记（判）", MemoryPlansText.selfSaved("判"));
    }
}