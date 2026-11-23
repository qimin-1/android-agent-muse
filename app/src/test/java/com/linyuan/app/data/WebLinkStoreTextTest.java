package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r601：锁定网页收藏库的默认标题与四条日志。 */
public class WebLinkStoreTextTest {

    @Test
    public void untitledAndListFailure() {
        assertEquals("未命名网页", WebLinkStoreText.untitled());
        assertEquals("列网页失败: boom", WebLinkStoreText.listFailed("boom"));
    }

    @Test
    public void writeFailures() {
        assertEquals("存网页失败: boom", WebLinkStoreText.saveFailed("boom"));
        assertEquals("改网页失败: boom", WebLinkStoreText.updateFailed("boom"));
        assertEquals("删网页失败: boom", WebLinkStoreText.deleteFailed("boom"));
    }
}