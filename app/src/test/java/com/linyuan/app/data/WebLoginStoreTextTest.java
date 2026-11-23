package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r602：锁定浏览器登录记录仓库的四条日志。 */
public class WebLoginStoreTextTest {

    @Test
    public void readAndListFailures() {
        assertEquals("读登录记录失败: boom", WebLoginStoreText.readFailed("boom"));
        assertEquals("列登录记录失败: boom", WebLoginStoreText.listFailed("boom"));
    }

    @Test
    public void saveAndDeleteFailures() {
        assertEquals("存登录记录失败: boom", WebLoginStoreText.saveFailed("boom"));
        assertEquals("删登录记录失败: boom", WebLoginStoreText.deleteFailed("boom"));
    }
}