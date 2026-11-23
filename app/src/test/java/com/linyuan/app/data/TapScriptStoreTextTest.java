package com.linyuan.app.data;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

/** r605：锁定点击脚本仓库的两条失败日志。 */
public class TapScriptStoreTextTest {

    @Test
    public void insertFailureCarriesCause() {
        assertEquals("insertTapScript 失败: boom", TapScriptStoreText.insertFailed("boom"));
    }

    @Test
    public void listFailureCarriesCause() {
        assertEquals("listTapScripts 失败: boom", TapScriptStoreText.listFailed("boom"));
    }
}