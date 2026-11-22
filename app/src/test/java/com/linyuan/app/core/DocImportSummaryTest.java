package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.Arrays;
import java.util.Collections;

import org.junit.Test;

public class DocImportSummaryTest {

    @Test
    public void successOnlyMessage() {
        assertEquals("已导入 2 个文档 / 7 块",
                DocImportSummary.message(2, 7, Collections.emptyList()));
    }

    @Test
    public void allFailedMessage() {
        assertEquals("导入失败", DocImportSummary.message(0, 0, Collections.emptyList()));
    }

    @Test
    public void failEntriesAreListedUpToThree() {
        String m = DocImportSummary.message(1, 3, Arrays.asList(
                "a.pdf（打不开）", "b.pdf（无有效内容）", "c.pdf（坏文件）", "d.pdf（打不开）"));
        assertTrue(m.startsWith("已导入 1 个文档 / 3 块"));
        assertTrue(m.contains("a.pdf（打不开）"));
        assertTrue(m.contains("c.pdf（坏文件）"));
        assertTrue(m.endsWith("等 4 个"));
        // 第 4 条不逐个列出
        assertTrue(!m.contains("d.pdf"));
    }

    @Test
    public void exactlyThreeFailsHasNoTailCount() {
        String m = DocImportSummary.message(0, 0, Arrays.asList("a", "b", "c"));
        assertTrue(m.endsWith("；"));
        assertTrue(!m.contains("等 "));
    }

    @Test
    public void failEntryUsesPlaceholderForBlankTitle() {
        assertEquals("未命名文档（打不开）",
                DocImportSummary.failEntry("   ", DocImportSummary.unreadable()));
        assertEquals("未命名文档（打不开）",
                DocImportSummary.failEntry(null, DocImportSummary.unreadable()));
    }

    @Test
    public void failEntryTrimsTitleAndReason() {
        assertEquals("a.pdf（坏文件）", DocImportSummary.failEntry("  a.pdf ", "  坏文件  "));
    }

    @Test
    public void blankReasonFallsBackToUnknown() {
        assertEquals("x（未知原因）", DocImportSummary.failEntry("x", "  "));
        assertEquals("x（未知原因）", DocImportSummary.failEntry("x", null));
    }

    @Test
    public void tallyAccumulates() {
        DocImportSummary.Tally t = new DocImportSummary.Tally();
        t.ok(3);
        t.ok(4);
        t.fail("bad.pdf", "打不开");
        assertEquals(2, t.okDocs);
        assertEquals(7, t.okChunks);
        assertEquals(1, t.fails.size());
        assertEquals("已导入 2 个文档 / 7 块；失败：bad.pdf（打不开）；", t.message());
    }

    @Test
    public void tallyIgnoresNegativeChunkCount() {
        DocImportSummary.Tally t = new DocImportSummary.Tally();
        t.ok(-5);
        assertEquals(0, t.okChunks);
    }

    @Test
    public void tallyWithOnlyFailures() {
        DocImportSummary.Tally t = new DocImportSummary.Tally();
        t.fail("x", DocImportSummary.emptyContent());
        assertTrue(t.message().startsWith("导入失败"));
        assertTrue(t.message().contains("x（无有效内容）"));
    }
}
