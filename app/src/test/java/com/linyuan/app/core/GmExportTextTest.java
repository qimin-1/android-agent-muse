package com.linyuan.app.core;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class GmExportTextTest {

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
