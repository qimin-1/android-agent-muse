package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GmExportTextTest {

    @org.junit.Test
    public void docGeneratedKeepsIdAndTitle() {
        org.junit.Assert.assertEquals("文档已生成 id=7 title=方案A",
                GmExportText.docGenerated(7L, "方案A"));
        org.junit.Assert.assertEquals("文档已生成 id=7 title=?",
                GmExportText.docGenerated(7L, null));
    }

    @org.junit.Test
    public void finalizeLabelIsExact() {
        org.junit.Assert.assertEquals("定稿", GmExportText.finalizeLabel());
    }


    @Test
    public void roleLabelMapsUserAndAssistant() {
        assertEquals("我", GmExportText.roleLabel(true));
        assertEquals("AI", GmExportText.roleLabel(false));
    }

    @Test
    public void groupHeaderKeepsSurroundingNewlines() {
        assertEquals("\n=== 群聊记录（多人讨论）===\n", GmExportText.groupHeader());
    }

    @Test
    public void memberFallbackIsExact() {
        assertEquals("成员", GmExportText.memberFallback());
    }
}
