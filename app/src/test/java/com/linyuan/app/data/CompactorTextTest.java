package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r597：锁定对话压缩的四条日志。 */
public class CompactorTextTest {

    @Test
    public void startedCarriesTokensAndUptoId() {
        assertEquals("开始压缩：新增老消息约 1234 token（断点 upto=88）",
                CompactorText.started(1234, 88));
    }

    @Test
    public void emptyResultIsExplicit() {
        assertEquals("压缩失败（空结果），保留原样", CompactorText.emptyResult());
    }

    @Test
    public void finishedCarriesCharsAndCutId() {
        assertEquals("压缩完成，摘要 260 字，断点推进到 99", CompactorText.finished(260, 99));
        assertTrue(CompactorText.finished(1, 2).contains("断点推进到 2"));
    }

    @Test
    public void failedPrefix() {
        assertEquals("压缩异常：boom", CompactorText.failed() + "boom");
    }
}