package com.linyuan.app.tools;

import org.json.JSONObject;
import org.junit.Test;

import java.lang.reflect.Method;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** 每个工具处理器里的 ok/err 都必须是能正常工作的委托，不能有漏改或自递归。 */
public class ToolHandlerJsonDelegatesTest {

    private static final String[] HANDLERS = {
            "AccessibilityToolHandler", "AppControlToolHandler", "BrowserToolHandler",
            "DiaryToolHandler", "DocumentToolHandler", "FileManagerToolHandler",
            "GroupReadToolHandler", "ImageToolHandler", "IntentToolHandler",
            "MapToolHandler", "MemoryToolHandler", "PhoneToolHandler",
            "ScreenshotToolHandler", "SystemToolHandler", "TapScriptToolHandler",
            "TaskToolHandler", "WebLinkToolHandler", "WebToolHandler",
    };

    private static String invoke(String simpleName, String method) throws Exception {
        Class<?> c = Class.forName("com.linyuan.app.tools." + simpleName);
        Method m;
        try {
            m = c.getDeclaredMethod(method, String.class);
        } catch (NoSuchMethodException e) {
            return null;
        }
        m.setAccessible(true);
        return (String) m.invoke(null, "探测文本");
    }

    @Test public void everyHandlerOkReturnsSuccessJson() throws Exception {
        int checked = 0;
        for (String h : HANDLERS) {
            String json = invoke(h, "ok");
            if (json == null) continue;
            checked++;
            JSONObject o = new JSONObject(json);
            assertTrue(h + " ok 应带 success=true", o.getBoolean("success"));
            assertEquals(h + " ok 应原样带 message", "探测文本", o.getString("message"));
        }
        assertTrue("至少要覆盖到多数处理器", checked >= 10);
    }

    @Test public void everyHandlerErrReturnsFailureJson() throws Exception {
        for (String h : HANDLERS) {
            JSONObject o = new JSONObject(invoke(h, "err"));
            assertEquals(h + " err 应带 success=false", false, o.getBoolean("success"));
            assertEquals(h + " err 应原样带 error", "探测文本", o.getString("error"));
        }
    }
}
