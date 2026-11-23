package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r592：锁定助手「历史对话」弹窗的标题、空态、失败与切换文案。 */
public class AsstHistoryTextTest {

    @Test
    public void titleAndEmpty() {
        assertEquals("历史对话", AsstHistoryText.title());
        assertEquals("还没有历史对话", AsstHistoryText.empty());
    }

    @Test
    public void readFailedCarriesCause() {
        assertEquals("读取历史失败：boom", AsstHistoryText.readFailed("boom"));
        assertTrue(AsstHistoryText.readFailed("x").startsWith("读取历史失败："));
    }

    @Test
    public void busySwitchIsExplicit() {
        assertEquals("正在生成回复，稍后再切对话", AsstHistoryText.busySwitch());
    }

    @Test
    public void switchedKeepsSpaceBeforeNumber() {
        assertEquals("已切换到对话 3", AsstHistoryText.switched(3));
        assertEquals("已切换到对话 12", AsstHistoryText.switched(12));
    }
}