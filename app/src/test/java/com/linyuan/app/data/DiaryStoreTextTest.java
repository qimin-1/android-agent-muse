package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r602：锁定日记仓库的默认标题与四条日志。 */
public class DiaryStoreTextTest {

    @Test
    public void untitledAndListFailure() {
        assertEquals("未命名日记", DiaryStoreText.untitled());
        assertEquals("列日记失败: boom", DiaryStoreText.listFailed("boom"));
    }

    @Test
    public void writeFailures() {
        assertEquals("写日记失败: boom", DiaryStoreText.saveFailed("boom"));
        assertEquals("追加日记失败: boom", DiaryStoreText.appendFailed("boom"));
        assertEquals("删日记失败: boom", DiaryStoreText.deleteFailed("boom"));
    }
}