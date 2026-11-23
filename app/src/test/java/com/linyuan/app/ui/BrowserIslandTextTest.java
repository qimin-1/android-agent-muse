package com.linyuan.app.ui;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import org.junit.Test;

/** r587：锁定灵动岛的中缝日志、量字样本、工具返回与两态文案。 */
public class BrowserIslandTextTest {

    @Test
    public void splitLogListsAllThreeLobeWidths() {
        assertEquals("灵动岛已开中缝：让位 120px，瓣宽 桌面待命40/通话待命60/干活80px",
                BrowserIslandText.splitLog(120, 40, 60, 80));
    }

    @Test
    public void measureSampleIsSingleHanChar() {
        assertEquals("汉", BrowserIslandText.measureSample());
        assertEquals(1, BrowserIslandText.measureSample().length());
    }

    @Test
    public void toolReturnedHandlesNullAndName() {
        assertEquals(" 已返回", BrowserIslandText.toolReturned(null));
        assertEquals("web_search 已返回", BrowserIslandText.toolReturned("web_search"));
    }

    @Test
    public void failureLogsCarryCause() {
        assertEquals("双击动作失败: boom", BrowserIslandText.doubleTapFailed("boom"));
        assertEquals("三连点动作失败: boom", BrowserIslandText.tripleTapFailed("boom"));
    }

    @Test
    public void statusTexts() {
        assertEquals("💭 正在思考", BrowserIslandText.thinking());
        assertEquals("✅ 完成", BrowserIslandText.done());
        assertTrue(BrowserIslandText.thinking().endsWith("思考"));
    }
}