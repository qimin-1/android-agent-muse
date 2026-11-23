package com.linyuan.app.tools;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotEquals;

import org.junit.Test;

/** r599：锁定联网工具的参数校验与日期兜底。 */
public class WebToolTextTest {

    @Test
    public void parameterErrors() {
        assertEquals("query 不能为空", WebToolText.queryRequired());
        assertEquals("url 不能为空", WebToolText.urlRequired());
    }

    @Test
    public void toolDispatchErrors() {
        assertEquals("未知工具", WebToolText.unknownTool());
        assertEquals("未知", WebToolText.unknownDate());
    }

    @Test
    public void queryAndUrlErrorsDiffer() {
        assertNotEquals(WebToolText.queryRequired(), WebToolText.urlRequired());
        assertNotEquals(WebToolText.unknownTool(), WebToolText.unknownDate());
    }
}